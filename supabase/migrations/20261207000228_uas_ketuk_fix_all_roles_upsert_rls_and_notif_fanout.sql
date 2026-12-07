-- Migration: 20261207000228_uas_ketuk_fix_all_roles_upsert_rls_and_notif_fanout
-- Applied to Supabase project Ketuk (Hotfix UPSERT RLS all roles + auto fan-out notifications)

-- 1. Fix UPSERT RLS for elders (allow Oma & Penjaga to upsert updates to existing elder they can access)
drop policy if exists "elders_insert_wali" on public.elders;
create policy "elders_insert_wali"
on public.elders for insert
to authenticated
with check (
  wali_id = (select auth.uid())
  or elder_user_id = (select auth.uid())
  or (select private.can_access_elder(id))
);

-- 2. Fix UPSERT RLS for activity_logs (allow Wali/Penjaga to update status of logs originally created by Oma)
drop policy if exists "activity_logs_insert_authorized" on public.activity_logs;
create policy "activity_logs_insert_authorized"
on public.activity_logs for insert
to authenticated
with check ((select private.can_access_elder(elder_id)));

-- 3. Fix UPSERT RLS for guardians
drop policy if exists "guardians_insert_wali" on public.guardians;
create policy "guardians_insert_wali"
on public.guardians for insert
to authenticated
with check (
  (select private.is_elder_wali(elder_id))
  or user_id = (select auth.uid())
);

-- 4. Auto fan-out notifications across roles when a new activity_log is inserted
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

  -- Notify Wali if actor is NOT Wali (e.g., Oma or Penjaga)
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

  -- Notify active Guardians if escalation is L3 (darurat / ketuk pintu) and actor is NOT that Guardian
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

drop trigger if exists trg_activity_log_fanout_notifications on public.activity_logs;
create trigger trg_activity_log_fanout_notifications
after insert on public.activity_logs
for each row
execute function private.fanout_activity_log_notifications();
