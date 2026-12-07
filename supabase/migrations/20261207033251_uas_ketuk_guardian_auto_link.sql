-- Migration: 20261207033251_uas_ketuk_guardian_auto_link
-- Applied to Supabase project Ketuk (Tahap 6 UAS IF570L)
-- Auto-link Penjaga (guardians.user_id) lintas-perangkat via email atau nomor HP

alter table public.guardians
  add column if not exists email text;

create index if not exists idx_guardians_lower_email
  on public.guardians (lower(email))
  where email is not null;

create index if not exists idx_profiles_lower_email
  on public.profiles (lower(email))
  where email is not null;

create or replace function private.auto_link_guardian_user_id()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_matched_id uuid;
  v_clean_email text;
  v_clean_phone text;
begin
  if new.user_id is null then
    v_clean_email := nullif(lower(trim(coalesce(new.email, ''))), '');
    if v_clean_email is not null then
      select p.id
      into v_matched_id
      from public.profiles p
      where p.email is not null
        and lower(trim(p.email)) = v_clean_email
      limit 1;
    end if;

    if v_matched_id is null then
      v_clean_phone := regexp_replace(coalesce(new.phone, ''), '\D', '', 'g');
      if length(v_clean_phone) >= 8 then
        select p.id
        into v_matched_id
        from public.profiles p
        where p.phone is not null
          and regexp_replace(p.phone, '\D', '', 'g') = v_clean_phone
        limit 1;
      end if;
    end if;

    if v_matched_id is not null then
      new.user_id := v_matched_id;
    end if;
  end if;
  return new;
end;
$$;

create or replace function private.backfill_guardian_user_id_from_profile()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_clean_email text;
  v_clean_phone text;
begin
  v_clean_email := nullif(lower(trim(coalesce(new.email, ''))), '');
  v_clean_phone := regexp_replace(coalesce(new.phone, ''), '\D', '', 'g');

  if v_clean_email is not null or length(v_clean_phone) >= 8 then
    update public.guardians g
    set user_id = new.id,
        updated_at = now()
    where g.user_id is null
      and g.is_deleted = false
      and (
        (v_clean_email is not null and g.email is not null and lower(trim(g.email)) = v_clean_email)
        or (length(v_clean_phone) >= 8 and g.phone is not null and regexp_replace(g.phone, '\D', '', 'g') = v_clean_phone)
      );
  end if;

  return new;
end;
$$;

do $$
begin
  if not exists (
    select 1 from pg_trigger where tgname = 'trg_guardians_auto_link_user_id'
  ) then
    create trigger trg_guardians_auto_link_user_id
    before insert or update on public.guardians
    for each row
    execute function private.auto_link_guardian_user_id();
  end if;

  if not exists (
    select 1 from pg_trigger where tgname = 'trg_profiles_backfill_guardian_user_id'
  ) then
    create trigger trg_profiles_backfill_guardian_user_id
    after insert or update of email, phone on public.profiles
    for each row
    execute function private.backfill_guardian_user_id_from_profile();
  end if;
end;
$$;
