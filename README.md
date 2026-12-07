# 10A2 — Official class community

A simple Supabase-powered class community site.

## Files
- `index.html`: website frontend
- `schema.sql`: database tables and Row Level Security policies

## Setup
1. In Supabase, open SQL Editor → New query.
2. Paste all of `schema.sql` and click Run.
3. Confirm the admin UID is already present in `public.admins`.
4. In GitHub, open Settings → Pages.
5. Under Build and deployment, choose Deploy from a branch, select `main` and folder `/ (root)`, then Save.
6. Wait for GitHub Pages to publish. The address will be `https://shinzopro123.github.io/class-10a2-Copy/`.

## Admin
The existing admin UID must remain in `public.admins`. Only users in this table can delete posts; the rule is enforced by Supabase RLS, not just by the page UI.

## Notes
- Anyone with the website link can create an account.
- Post content is visible publicly.
- This starter site currently supports signup, login, text posts, comments, likes and admin-only post deletion.
- Image uploads, chat, notifications and member profiles are not included yet.
- Never put a Supabase secret/service_role key in frontend code.
