-- Migration: 20261206235217_uas_ketuk_fix_elders_select_rls_for_upsert
-- Applied to Supabase project Ketuk (Hotfix SELECT RLS elders for UPSERT)

drop policy if exists "elders_select_authorized" on public.elders;
create policy "elders_select_authorized"
on public.elders for select
to authenticated
using (
  wali_id = (select auth.uid())
  or elder_user_id = (select auth.uid())
  or (select private.can_access_elder(id))
);
