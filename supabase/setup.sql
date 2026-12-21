-- Kana Music "Dengarkan Bersama" — setup lengkap.
-- Jalankan sekali di Supabase Dashboard -> SQL Editor -> New query -> Run.
-- Prasyarat: Authentication -> Providers -> Anonymous sign-ins = ON.

create extension if not exists pgcrypto;

create table if not exists public.rooms (
  id uuid primary key default gen_random_uuid(),
  code text not null unique,
  owner_device text not null,
  owner_name text not null default '',
  current_track jsonb,
  position_ms bigint not null default 0,
  is_playing boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.room_members (
  room_id uuid not null references public.rooms(id) on delete cascade,
  device_id text not null,
  display_name text not null default '',
  is_owner boolean not null default false,
  last_seen timestamptz not null default now(),
  primary key (room_id, device_id)
);

create table if not exists public.queue_items (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.rooms(id) on delete cascade,
  track jsonb not null,
  added_by text not null default '',
  position int not null default 0,
  created_at timestamptz not null default now()
);

create table if not exists public.song_requests (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.rooms(id) on delete cascade,
  track jsonb not null,
  requested_by text not null default '',
  status text not null default 'pending',
  created_at timestamptz not null default now()
);

create table if not exists public.room_messages (
  id uuid primary key default gen_random_uuid(),
  room_id uuid references public.rooms(id) on delete cascade,
  sender_id text not null,
  sender_name text not null,
  body text not null,
  created_at timestamptz not null default now()
);

alter table public.rooms enable row level security;
alter table public.room_members enable row level security;
alter table public.queue_items enable row level security;
alter table public.song_requests enable row level security;
alter table public.room_messages enable row level security;

-- Aplikasi login anonim, jadi role-nya "authenticated".
-- Policy permisif untuk pengguna login anonim; data room memang
-- hanya berisi state pemutaran, antrean, request, dan chat room.
do $$
declare t text;
begin
  foreach t in array array['rooms','room_members','queue_items','song_requests','room_messages']
  loop
    execute format('drop policy if exists %I on public.%I', t || '_all_authenticated', t);
    execute format(
      'create policy %I on public.%I for all to authenticated using (true) with check (true)',
      t || '_all_authenticated', t
    );
    execute format('grant select, insert, update, delete on public.%I to authenticated', t);
    execute format('grant select on public.%I to anon', t);
  end loop;
end $$;

-- Realtime untuk semua tabel room.
do $$
declare t text;
begin
  foreach t in array array['rooms','room_members','queue_items','song_requests','room_messages']
  loop
    if not exists (
      select 1 from pg_publication_tables
      where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = t
    ) then
      execute format('alter publication supabase_realtime add table public.%I', t);
    end if;
    execute format('alter table public.%I replica identity full', t);
  end loop;
end $$;
