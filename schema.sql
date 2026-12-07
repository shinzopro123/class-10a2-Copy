-- 10A2 community website schema
-- Run this entire file in Supabase Dashboard > SQL Editor > New query.
create table if not exists public.admins (
  user_id uuid primary key references auth.users(id) on delete cascade,
  created_at timestamptz not null default now()
);
create table if not exists public.profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null check (char_length(display_name) between 1 and 40),
  updated_at timestamptz not null default now()
);
create table if not exists public.posts (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  content text not null check (char_length(content) between 1 and 3000),
  created_at timestamptz not null default now()
);
create table if not exists public.comments (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.posts(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  content text not null check (char_length(content) between 1 and 1000),
  created_at timestamptz not null default now()
);
create table if not exists public.likes (
  post_id uuid not null references public.posts(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key(post_id,user_id)
);
create index if not exists posts_created_at_idx on public.posts(created_at desc);
create index if not exists comments_post_id_idx on public.comments(post_id);
alter table public.profiles enable row level security;
alter table public.admins enable row level security;
alter table public.posts enable row level security;
alter table public.comments enable row level security;
alter table public.likes enable row level security;
create or replace function public.is_10a2_admin()
returns boolean language sql stable security definer set search_path = public
as $$ select exists(select 1 from public.admins where user_id = auth.uid()) $$;
revoke all on function public.is_10a2_admin() from public;
grant execute on function public.is_10a2_admin() to authenticated;
drop policy if exists "profiles readable by everyone" on public.profiles;
create policy "profiles readable by everyone" on public.profiles for select to anon, authenticated using (true);
drop policy if exists "users create own profile" on public.profiles;
create policy "users create own profile" on public.profiles for insert to authenticated with check (auth.uid() = user_id);
drop policy if exists "users update own profile" on public.profiles;
create policy "users update own profile" on public.profiles for update to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "admins readable by signed in users" on public.admins;
create policy "admins readable by signed in users" on public.admins for select to authenticated using (true);
drop policy if exists "posts readable by everyone" on public.posts;
create policy "posts readable by everyone" on public.posts for select to anon, authenticated using (true);
drop policy if exists "signed in users create own posts" on public.posts;
create policy "signed in users create own posts" on public.posts for insert to authenticated with check (auth.uid() = user_id);
drop policy if exists "only admins delete posts" on public.posts;
create policy "only admins delete posts" on public.posts for delete to authenticated using (public.is_10a2_admin());
drop policy if exists "comments readable by everyone" on public.comments;
create policy "comments readable by everyone" on public.comments for select to anon, authenticated using (true);
drop policy if exists "signed in users create own comments" on public.comments;
create policy "signed in users create own comments" on public.comments for insert to authenticated with check (auth.uid() = user_id);
drop policy if exists "comment owner or admin delete" on public.comments;
create policy "comment owner or admin delete" on public.comments for delete to authenticated using (auth.uid() = user_id or public.is_10a2_admin());
drop policy if exists "likes readable by everyone" on public.likes;
create policy "likes readable by everyone" on public.likes for select to anon, authenticated using (true);
drop policy if exists "users add own likes" on public.likes;
create policy "users add own likes" on public.likes for insert to authenticated with check (auth.uid() = user_id);
drop policy if exists "users remove own likes" on public.likes;
create policy "users remove own likes" on public.likes for delete to authenticated using (auth.uid() = user_id);
grant select on public.profiles, public.admins, public.posts, public.comments, public.likes to anon, authenticated;
grant insert, update on public.profiles to authenticated;
grant insert, delete on public.posts, public.comments, public.likes to authenticated;
