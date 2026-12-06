-- Migration: 20261206183553_uas_ketuk_security_hardening
-- Applied to Supabase project Ketuk (Tahap 1 UAS IF570L)

alter policy "profil sendiri"
on public.profiles
to authenticated
using ((select auth.uid()) = id)
with check ((select auth.uid()) = id);

revoke all on schema private from public, anon;
revoke execute on function private.is_elder_wali(uuid) from public, anon;
revoke execute on function private.can_access_elder(uuid) from public, anon;
revoke execute on function private.handle_pairing_code_claimed() from public, anon, authenticated;
revoke execute on function public.handle_new_user() from public, anon, authenticated;

revoke all on public.profiles, public.elders, public.circle_members, public.guardians,
  public.pairing_codes, public.activity_logs, public.notifications, public.location_logs
from anon;
