-- Migration: 20261207001254_uas_ketuk_fix_notifications_select_rls_and_sapa_oma_fanout
-- Applied to Supabase project Ketuk (Hotfix notifications SELECT RLS + L1/L2 Sapaan fan-out to Oma/Opa)

-- 1. Allow upsert of cross-role notifications within the same elder circle (fetchNotifications still filters by user_id = auth.uid())
drop policy if exists "notifications_select_own" on public.notifications;
create policy "notifications_select_own"
on public.notifications for select
to authenticated
using (
  user_id = (select auth.uid())
  or (elder_id is not null and (select private.can_access_elder(elder_id)))
);

-- 2. Upgrade fan-out trigger so L1 ("Sapa Oma/Opa") from Wali also notifies Oma/Opa!
create or replace function private.fanout_activity_log_notifications()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_wali_id uuid;
  v_elder_user_id uuid;
  v_guardian record;
begin
  if new.is_deleted = true then
    return new;
  end if;

  select e.wali_id, e.elder_user_id
  into v_wali_id, v_elder_user_id
  from public.elders e
  where e.id = new.elder_id;

  if v_wali_id is null then
    return new;
  end if;

  -- A. Notify Wali if actor is NOT Wali (e.g., Oma or Penjaga)
  if new.actor_id is distinct from v_wali_id then
    insert into public.notifications (id, user_id, elder_id, activity_id, title, body, level, is_read, created_at, updated_at, is_deleted)
    values (
      gen_random_uuid(),
      v_wali_id,
      new.elder_id,
      new.id,
      coalesce(new.title, 'Aktivitas Baru'),
      coalesce(new.description, 'Ada pembaruan aktivitas baru.'),
      coalesce(new.escalation_level, 'NORMAL'),
      false,
      now(),
      now(),
      false
    );
  end if;

  -- B. Notify Oma/Opa if Wali/Penjaga sends Sapaan L1 (or L2) and actor is NOT Oma/Opa
  if v_elder_user_id is not null
     and new.actor_id is distinct from v_elder_user_id
     and upper(coalesce(new.escalation_level, '')) in ('L1', 'L2') then
    insert into public.notifications (id, user_id, elder_id, activity_id, title, body, level, is_read, created_at, updated_at, is_deleted)
    values (
      gen_random_uuid(),
      v_elder_user_id,
      new.elder_id,
      new.id,
      coalesce(new.title, 'Sapaan dari Keluarga'),
      'Keluarga menanyakan kabarmu. Ketuk "Saya baik-baik saja" di aplikasi Ketuk ya!',
      coalesce(new.escalation_level, 'L1'),
      false,
      now(),
      now(),
      false
    );
  end if;

  -- C. Notify active Guardians if escalation is L3 (darurat / ketuk pintu) and actor is NOT that Guardian
  if upper(coalesce(new.escalation_level, '')) = 'L3' then
    for v_guardian in
      select distinct g.user_id
      from public.guardians g
      where g.elder_id = new.elder_id
        and g.user_id is not null
        and g.is_active = true
        and g.is_deleted = false
        and g.user_id is distinct from new.actor_id
    loop
      insert into public.notifications (id, user_id, elder_id, activity_id, title, body, level, is_read, created_at, updated_at, is_deleted)
      values (
        gen_random_uuid(),
        v_guardian.user_id,
        new.elder_id,
        new.id,
        coalesce(new.title, 'Permintaan Ketuk Pintu (L3)'),
        coalesce(new.description, 'Segera periksa kondisi lansia.'),
        'L3',
        false,
        now(),
        now(),
        false
      );
    end loop;
  end if;

  return new;
end;
$$;
