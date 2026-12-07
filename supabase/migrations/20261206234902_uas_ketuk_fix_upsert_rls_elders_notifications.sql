-- Migration: 20261206234902_uas_ketuk_fix_upsert_rls_elders_notifications
-- Applied to Supabase project Ketuk (Hotfix UPSERT RLS elders & notifications)

drop policy if exists "elders_update_authorized" on public.elders;
create policy "elders_update_authorized"
on public.elders for update
to authenticated
using (
  wali_id = (select auth.uid())
  or elder_user_id = (select auth.uid())
  or (select private.can_access_elder(id))
)
with check (
  wali_id = (select auth.uid())
  or elder_user_id = (select auth.uid())
  or (select private.can_access_elder(id))
);

drop policy if exists "notifications_update_own" on public.notifications;
create policy "notifications_update_own"
on public.notifications for update
to authenticated
using (
  user_id = (select auth.uid())
  or (elder_id is not null and (select private.can_access_elder(elder_id)))
)
with check (
  user_id = (select auth.uid())
  or (elder_id is not null and (select private.can_access_elder(elder_id)))
);
