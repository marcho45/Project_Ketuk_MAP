-- Migration: 20261206183539_uas_ketuk_rls_and_helpers
-- Applied to Supabase project Ketuk (Tahap 1 UAS IF570L)

create schema if not exists private;
grant usage on schema private to authenticated, service_role;

create or replace function private.is_elder_wali(target_elder_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.elders e
    where e.id = target_elder_id
      and e.wali_id = (select auth.uid())
  );
$$;

create or replace function private.can_access_elder(target_elder_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.elders e
    where e.id = target_elder_id
      and (
        e.wali_id = (select auth.uid())
        or e.elder_user_id = (select auth.uid())
      )
  )
  or exists (
    select 1
    from public.circle_members cm
    where cm.elder_id = target_elder_id
      and cm.user_id = (select auth.uid())
      and cm.is_deleted = false
  )
  or exists (
    select 1
    from public.guardians g
    where g.elder_id = target_elder_id
      and g.user_id = (select auth.uid())
      and g.is_active = true
      and g.is_deleted = false
  );
$$;

create or replace function private.handle_pairing_code_claimed()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if old.claimed_by is null and new.claimed_by is not null then
    update public.elders
    set elder_user_id = new.claimed_by,
        updated_at = now()
    where id = new.elder_id
      and elder_user_id is null;
  end if;
  return new;
end;
$$;

create trigger trg_pairing_code_claimed
after update of claimed_by on public.pairing_codes
for each row
execute function private.handle_pairing_code_claimed();

grant execute on function private.is_elder_wali(uuid) to authenticated;
grant execute on function private.can_access_elder(uuid) to authenticated;

grant select, insert, update, delete on
  public.profiles, public.elders, public.circle_members, public.guardians,
  public.pairing_codes, public.activity_logs, public.notifications, public.location_logs
to authenticated;

alter table public.profiles enable row level security;
alter table public.elders enable row level security;
alter table public.circle_members enable row level security;
alter table public.guardians enable row level security;
alter table public.pairing_codes enable row level security;
alter table public.activity_logs enable row level security;
alter table public.notifications enable row level security;
alter table public.location_logs enable row level security;

-- elders
create policy "elders_select_authorized"
on public.elders for select
to authenticated
using ((select private.can_access_elder(id)));

create policy "elders_insert_wali"
on public.elders for insert
to authenticated
with check (wali_id = (select auth.uid()));

create policy "elders_update_authorized"
on public.elders for update
to authenticated
using ((select private.can_access_elder(id)))
with check ((select private.can_access_elder(id)));

create policy "elders_delete_wali"
on public.elders for delete
to authenticated
using (wali_id = (select auth.uid()));

-- circle_members
create policy "circle_members_select_authorized"
on public.circle_members for select
to authenticated
using ((select private.can_access_elder(elder_id)));

create policy "circle_members_insert_wali"
on public.circle_members for insert
to authenticated
with check ((select private.is_elder_wali(elder_id)));

create policy "circle_members_update_wali"
on public.circle_members for update
to authenticated
using ((select private.is_elder_wali(elder_id)))
with check ((select private.is_elder_wali(elder_id)));

create policy "circle_members_delete_wali"
on public.circle_members for delete
to authenticated
using ((select private.is_elder_wali(elder_id)));

-- guardians
create policy "guardians_select_authorized"
on public.guardians for select
to authenticated
using ((select private.can_access_elder(elder_id)) or user_id = (select auth.uid()));

create policy "guardians_insert_wali"
on public.guardians for insert
to authenticated
with check ((select private.is_elder_wali(elder_id)));

create policy "guardians_update_authorized"
on public.guardians for update
to authenticated
using ((select private.is_elder_wali(elder_id)) or user_id = (select auth.uid()))
with check ((select private.is_elder_wali(elder_id)) or user_id = (select auth.uid()));

create policy "guardians_delete_wali"
on public.guardians for delete
to authenticated
using ((select private.is_elder_wali(elder_id)));

-- pairing_codes
create policy "pairing_codes_select_authenticated"
on public.pairing_codes for select
to authenticated
using (
  created_by = (select auth.uid())
  or claimed_by = (select auth.uid())
  or (claimed_by is null and expires_at > now())
);

create policy "pairing_codes_insert_wali"
on public.pairing_codes for insert
to authenticated
with check (
  created_by = (select auth.uid())
  and (select private.is_elder_wali(elder_id))
);

create policy "pairing_codes_update_claim_or_owner"
on public.pairing_codes for update
to authenticated
using (
  created_by = (select auth.uid())
  or (claimed_by is null and expires_at > now())
)
with check (
  created_by = (select auth.uid())
  or (claimed_by = (select auth.uid()) and claimed_at is not null)
);

create policy "pairing_codes_delete_owner"
on public.pairing_codes for delete
to authenticated
using (created_by = (select auth.uid()));

-- activity_logs
create policy "activity_logs_select_authorized"
on public.activity_logs for select
to authenticated
using ((select private.can_access_elder(elder_id)));

create policy "activity_logs_insert_authorized"
on public.activity_logs for insert
to authenticated
with check (
  (select private.can_access_elder(elder_id))
  and (actor_id is null or actor_id = (select auth.uid()))
);

create policy "activity_logs_update_authorized"
on public.activity_logs for update
to authenticated
using ((select private.can_access_elder(elder_id)))
with check ((select private.can_access_elder(elder_id)));

-- notifications
create policy "notifications_select_own"
on public.notifications for select
to authenticated
using (user_id = (select auth.uid()));

create policy "notifications_insert_authorized"
on public.notifications for insert
to authenticated
with check (
  user_id = (select auth.uid())
  or (elder_id is not null and (select private.can_access_elder(elder_id)))
);

create policy "notifications_update_own"
on public.notifications for update
to authenticated
using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid()));

create policy "notifications_delete_own"
on public.notifications for delete
to authenticated
using (user_id = (select auth.uid()));

-- location_logs
create policy "location_logs_select_authorized"
on public.location_logs for select
to authenticated
using ((select private.can_access_elder(elder_id)));

create policy "location_logs_insert_authorized"
on public.location_logs for insert
to authenticated
with check ((select private.can_access_elder(elder_id)));

create policy "location_logs_update_authorized"
on public.location_logs for update
to authenticated
using ((select private.can_access_elder(elder_id)))
with check ((select private.can_access_elder(elder_id)));
