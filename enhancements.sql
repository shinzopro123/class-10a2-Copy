-- 10A2 community feature migration
-- Run once in Supabase Dashboard > SQL Editor. This adds private messaging,
-- notifications, bookmarks, reports, and database-side anti-spam limits.
create table if not exists public.notifications(
 id uuid primary key default gen_random_uuid(),
 recipient_id uuid not null references auth.users(id) on delete cascade,
 actor_id uuid not null references auth.users(id) on delete cascade,
 kind text not null check(kind in ('like','comment','message','system')),
 ref_id uuid,
 message text not null check(char_length(message) between 1 and 300),
 is_read boolean not null default false,
 created_at timestamptz not null default now()
);
create table if not exists public.direct_messages(
 id uuid primary key default gen_random_uuid(),
 sender_id uuid not null references auth.users(id) on delete cascade,
 recipient_id uuid not null references auth.users(id) on delete cascade,
 content text not null check(char_length(content) between 1 and 1500),
 read_at timestamptz,
 created_at timestamptz not null default now(),
 constraint dm_no_self check(sender_id <> recipient_id)
);
create table if not exists public.bookmarks(
 user_id uuid not null references auth.users(id) on delete cascade,
 post_id uuid not null references public.posts(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key(user_id,post_id)
);
create table if not exists public.reports(
 id uuid primary key default gen_random_uuid(),
 post_id uuid not null references public.posts(id) on delete cascade,
 reporter_id uuid not null references auth.users(id) on delete cascade,
 reason text not null check(char_length(reason) between 1 and 500),
 created_at timestamptz not null default now()
);
create index if not exists notifications_recipient_created_idx on public.notifications(recipient_id,created_at desc);
create index if not exists dm_pair_created_idx on public.direct_messages(sender_id,recipient_id,created_at);
create index if not exists bookmarks_user_created_idx on public.bookmarks(user_id,created_at desc);
create index if not exists reports_created_idx on public.reports(created_at desc);
alter table public.notifications enable row level security;
alter table public.direct_messages enable row level security;
alter table public.bookmarks enable row level security;
alter table public.reports enable row level security;

create or replace function public.is_10a2_admin()
returns boolean language sql stable security definer set search_path=public
as $$ select exists(select 1 from public.admins where user_id=auth.uid()) $$;
revoke all on function public.is_10a2_admin() from public;
grant execute on function public.is_10a2_admin() to authenticated;

drop policy if exists "users read own notifications" on public.notifications;
create policy "users read own notifications" on public.notifications for select to authenticated using(recipient_id=auth.uid());
drop policy if exists "users receive notifications" on public.notifications;
create policy "users receive notifications" on public.notifications for insert to authenticated with check(actor_id=auth.uid());
drop policy if exists "users mark own notifications read" on public.notifications;
create policy "users mark own notifications read" on public.notifications for update to authenticated using(recipient_id=auth.uid()) with check(recipient_id=auth.uid());

drop policy if exists "dm participants read" on public.direct_messages;
create policy "dm participants read" on public.direct_messages for select to authenticated using(sender_id=auth.uid() or recipient_id=auth.uid());
drop policy if exists "users send own dm" on public.direct_messages;
create policy "users send own dm" on public.direct_messages for insert to authenticated with check(sender_id=auth.uid());
drop policy if exists "recipient marks dm read" on public.direct_messages;
create policy "recipient marks dm read" on public.direct_messages for update to authenticated using(recipient_id=auth.uid()) with check(recipient_id=auth.uid());

drop policy if exists "users read own bookmarks" on public.bookmarks;
create policy "users read own bookmarks" on public.bookmarks for select to authenticated using(user_id=auth.uid());
drop policy if exists "users add own bookmarks" on public.bookmarks;
create policy "users add own bookmarks" on public.bookmarks for insert to authenticated with check(user_id=auth.uid());
drop policy if exists "users remove own bookmarks" on public.bookmarks;
create policy "users remove own bookmarks" on public.bookmarks for delete to authenticated using(user_id=auth.uid());

drop policy if exists "users create own reports" on public.reports;
create policy "users create own reports" on public.reports for insert to authenticated with check(reporter_id=auth.uid());
drop policy if exists "admins read reports" on public.reports;
create policy "admins read reports" on public.reports for select to authenticated using(public.is_10a2_admin());

grant select,insert,update on public.notifications to authenticated;
grant select,insert,update on public.direct_messages to authenticated;
grant select,insert,delete on public.bookmarks to authenticated;
grant insert,select on public.reports to authenticated;

-- Database-side rate limits; these still apply if someone bypasses the website UI.
create or replace function public.limit_10a2_activity()
returns trigger language plpgsql security definer set search_path=public
as $$
declare n integer; max_count integer; window_seconds integer;
begin
 if auth.uid() is null or auth.uid() <> new.user_id then return new; end if;
 if tg_table_name='posts' then max_count:=5; window_seconds:=60;
 elsif tg_table_name='comments' then max_count:=12; window_seconds:=60;
 else return new; end if;
 execute format('select count(*) from public.%I where user_id=$1 and created_at > now() - ($2 * interval ''1 second'')',tg_table_name)
 into n using auth.uid(),window_seconds;
 if n>=max_count then raise exception 'Bạn thao tác quá nhanh. Vui lòng đợi một phút rồi thử lại.'; end if;
 return new;
end $$;
drop trigger if exists limit_10a2_posts on public.posts;
create trigger limit_10a2_posts before insert on public.posts for each row execute function public.limit_10a2_activity();
drop trigger if exists limit_10a2_comments on public.comments;
create trigger limit_10a2_comments before insert on public.comments for each row execute function public.limit_10a2_activity();

create or replace function public.limit_10a2_messages()
returns trigger language plpgsql security definer set search_path=public
as $$
declare n integer;
begin
 if auth.uid() is null or auth.uid()<>new.sender_id then return new; end if;
 select count(*) into n from public.direct_messages where sender_id=auth.uid() and created_at>now()-interval '60 seconds';
 if n>=10 then raise exception 'Bạn gửi tin nhắn quá nhanh. Hãy đợi một phút.'; end if;
 return new;
end $$;
drop trigger if exists limit_10a2_dm on public.direct_messages;
create trigger limit_10a2_dm before insert on public.direct_messages for each row execute function public.limit_10a2_messages();

create or replace function public.limit_10a2_reports()
returns trigger language plpgsql security definer set search_path=public
as $$
declare n integer;
begin
 if auth.uid() is null or auth.uid()<>new.reporter_id then return new; end if;
 select count(*) into n from public.reports where reporter_id=auth.uid() and created_at>now()-interval '60 seconds';
 if n>=3 then raise exception 'Bạn gửi báo cáo quá nhanh. Hãy thử lại sau.'; end if;
 return new;
end $$;
drop trigger if exists limit_10a2_reports on public.reports;
create trigger limit_10a2_reports before insert on public.reports for each row execute function public.limit_10a2_reports();

drop policy if exists "admins delete processed reports" on public.reports;
create policy "admins delete processed reports" on public.reports for delete to authenticated using(public.is_10a2_admin());
grant delete on public.reports to authenticated;

-- Enable live updates for inbox and private messages (if not already published).
do $$ begin
 alter publication supabase_realtime add table public.notifications;
exception when duplicate_object then null; when undefined_object then null;
end $$;
do $$ begin
 alter publication supabase_realtime add table public.direct_messages;
exception when duplicate_object then null; when undefined_object then null;
end $$;
