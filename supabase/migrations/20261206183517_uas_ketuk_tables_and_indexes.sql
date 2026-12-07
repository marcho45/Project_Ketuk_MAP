-- Migration: 20261206183517_uas_ketuk_tables_and_indexes
-- Applied to Supabase project Ketuk (Tahap 1 UAS IF570L)

alter table public.profiles
  add column if not exists email text,
  add column if not exists updated_at timestamptz not null default now();

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = 'public'
as $$
begin
  insert into public.profiles (id, full_name, phone, email, updated_at)
  values (
    new.id,
    coalesce(new.raw_user_meta_data->>'full_name', new.raw_user_meta_data->>'name'),
    nullif(new.raw_user_meta_data->>'phone', ''),
    new.email,
    now()
  )
  on conflict (id) do update
  set
    full_name = coalesce(excluded.full_name, public.profiles.full_name),
    phone = coalesce(excluded.phone, public.profiles.phone),
    email = coalesce(excluded.email, public.profiles.email),
    updated_at = now();
  return new;
end;
$$;

create table if not exists public.elders (
  id uuid primary key default gen_random_uuid(),
  wali_id uuid not null references public.profiles(id) on delete cascade,
  elder_user_id uuid references public.profiles(id) on delete set null,
  call_name text not null default 'Oma',
  full_name text not null,
  age integer not null default 65 check (age between 1 and 150),
  address text not null default '',
  battery_level integer not null default 100 check (battery_level between 0 and 100),
  last_status text not null default 'NORMAL',
  last_active_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  is_deleted boolean not null default false
);

create table if not exists public.circle_members (
  id uuid primary key default gen_random_uuid(),
  elder_id uuid not null references public.elders(id) on delete cascade,
  user_id uuid references public.profiles(id) on delete set null,
  name text not null,
  relation text not null default 'Anggota',
  phone text not null default '',
  is_leader boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  is_deleted boolean not null default false
);

create table if not exists public.guardians (
  id uuid primary key default gen_random_uuid(),
  elder_id uuid not null references public.elders(id) on delete cascade,
  user_id uuid references public.profiles(id) on delete set null,
  name text not null,
  phone text not null default '',
  distance_meters integer not null default 150 check (distance_meters >= 0),
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  is_deleted boolean not null default false
);

create table if not exists public.pairing_codes (
  id uuid primary key default gen_random_uuid(),
  elder_id uuid not null references public.elders(id) on delete cascade,
  code text not null unique,
  created_by uuid not null references public.profiles(id) on delete cascade,
  expires_at timestamptz not null,
  claimed_by uuid references public.profiles(id) on delete set null,
  claimed_at timestamptz
);

create table if not exists public.activity_logs (
  id uuid primary key default gen_random_uuid(),
  elder_id uuid not null references public.elders(id) on delete cascade,
  actor_id uuid references public.profiles(id) on delete set null,
  title text not null,
  description text not null default '',
  escalation_level text not null default 'NORMAL',
  status text not null default 'OPEN',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  is_deleted boolean not null default false
);

create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  elder_id uuid references public.elders(id) on delete set null,
  activity_id uuid references public.activity_logs(id) on delete set null,
  title text not null,
  body text not null default '',
  level text not null default 'NORMAL',
  is_read boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  is_deleted boolean not null default false
);

create table if not exists public.location_logs (
  id uuid primary key default gen_random_uuid(),
  elder_id uuid not null references public.elders(id) on delete cascade,
  latitude double precision not null,
  longitude double precision not null,
  address_label text not null default '',
  recorded_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  is_deleted boolean not null default false
);

create index if not exists idx_profiles_updated_at on public.profiles (updated_at);
create index if not exists idx_elders_wali_id on public.elders (wali_id);
create index if not exists idx_elders_elder_user_id on public.elders (elder_user_id);
create index if not exists idx_elders_updated_at on public.elders (updated_at);
create index if not exists idx_circle_members_elder_id on public.circle_members (elder_id);
create index if not exists idx_circle_members_user_id on public.circle_members (user_id);
create index if not exists idx_circle_members_updated_at on public.circle_members (updated_at);
create index if not exists idx_guardians_elder_id on public.guardians (elder_id);
create index if not exists idx_guardians_user_id on public.guardians (user_id);
create index if not exists idx_guardians_updated_at on public.guardians (updated_at);
create index if not exists idx_pairing_codes_elder_id on public.pairing_codes (elder_id);
create index if not exists idx_pairing_codes_created_by on public.pairing_codes (created_by);
create index if not exists idx_pairing_codes_claimed_by on public.pairing_codes (claimed_by);
create index if not exists idx_activity_logs_elder_id on public.activity_logs (elder_id);
create index if not exists idx_activity_logs_actor_id on public.activity_logs (actor_id);
create index if not exists idx_activity_logs_updated_at on public.activity_logs (updated_at);
create index if not exists idx_notifications_user_id on public.notifications (user_id);
create index if not exists idx_notifications_elder_id on public.notifications (elder_id);
create index if not exists idx_notifications_activity_id on public.notifications (activity_id);
create index if not exists idx_notifications_updated_at on public.notifications (updated_at);
create index if not exists idx_location_logs_elder_id on public.location_logs (elder_id);
create index if not exists idx_location_logs_updated_at on public.location_logs (updated_at);
create index if not exists idx_location_logs_elder_recorded_at on public.location_logs (elder_id, recorded_at desc);
