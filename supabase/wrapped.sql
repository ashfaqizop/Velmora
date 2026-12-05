-- Velmora Wrapped: the play and watch log behind Wrapped and That's a Wrap,
-- kept per account so a Wrapped covers every PC you sign in on.
--
-- Run this in Supabase's SQL Editor AFTER schema.sql, sync.sql, social.sql and
-- activity.sql. Safe to run again.
--
-- Each row is one sitting (a stretch of watching one title or episode) or one
-- song play. The app writes them on the PC first and pushes them in the
-- background; a sitting grows while it lasts, so a push keeps the longest copy.
-- Only you can read your rows. Nothing here is public or shown on Social.

create table if not exists public.wrapped_events (
  user_id uuid not null references auth.users (id) on delete cascade,
  id text not null check (char_length(id) between 1 and 200),
  kind text not null check (kind in ('watch', 'music')),
  started_at timestamptz not null,
  ended_at timestamptz not null,
  secs integer not null check (secs between 0 and 86400),
  data jsonb not null,
  synced_at timestamptz not null default now(),
  primary key (user_id, id),
  constraint wrapped_events_size check (octet_length(data::text) <= 8000)
);
create index if not exists wrapped_events_synced on public.wrapped_events (user_id, synced_at);

-- "Clear history" on one PC reaches the others through these marks: every
-- event of that kind that ended before `before` is dropped everywhere.
create table if not exists public.wrapped_resets (
  user_id uuid not null references auth.users (id) on delete cascade,
  kind text not null check (kind in ('watch', 'music')),
  before timestamptz not null,
  primary key (user_id, kind)
);

alter table public.wrapped_events enable row level security;
alter table public.wrapped_resets enable row level security;

drop policy if exists "own wrapped events" on public.wrapped_events;
create policy "own wrapped events" on public.wrapped_events for select to authenticated using ((select auth.uid()) = user_id);
drop policy if exists "own wrapped resets" on public.wrapped_resets;
create policy "own wrapped resets" on public.wrapped_resets for select to authenticated using ((select auth.uid()) = user_id);
-- Writes go through the functions below only.

create or replace function public.wrapped_push(rows jsonb)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null then raise exception 'not_signed_in'; end if;
  if jsonb_typeof(rows) <> 'array' or jsonb_array_length(rows) > 500 then raise exception 'too_many_rows'; end if;

  insert into public.wrapped_events (user_id, id, kind, started_at, ended_at, secs, data, synced_at)
  select auth.uid(), r.id, r.kind, r.started_at, r.ended_at, least(greatest(r.secs, 0), 86400), r.data, now()
  from jsonb_to_recordset(rows) as r(id text, kind text, started_at timestamptz, ended_at timestamptz, secs integer, data jsonb)
  where r.id is not null and r.kind in ('watch', 'music') and r.data is not null
    -- Nothing older than a reset comes back.
    and not exists (
      select 1 from public.wrapped_resets x
      where x.user_id = auth.uid() and x.kind = r.kind and r.ended_at < x.before
    )
  on conflict (user_id, id) do update
    set ended_at = greatest(public.wrapped_events.ended_at, excluded.ended_at),
        secs = greatest(public.wrapped_events.secs, excluded.secs),
        data = excluded.data,
        synced_at = now()
    where excluded.secs > public.wrapped_events.secs or excluded.ended_at > public.wrapped_events.ended_at;
end;
$$;

create or replace function public.wrapped_clear(clear_kind text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null then raise exception 'not_signed_in'; end if;
  if clear_kind not in ('watch', 'music') then raise exception 'bad_kind'; end if;
  insert into public.wrapped_resets (user_id, kind, before) values (auth.uid(), clear_kind, now())
  on conflict (user_id, kind) do update set before = now();
  delete from public.wrapped_events where user_id = auth.uid() and kind = clear_kind;
end;
$$;

revoke all on function public.wrapped_push(jsonb) from public, anon;
revoke all on function public.wrapped_clear(text) from public, anon;
grant execute on function public.wrapped_push(jsonb) to authenticated;
grant execute on function public.wrapped_clear(text) to authenticated;

-- ── Exporting my data now includes the Wrapped log ─────────────────────────
-- (activity.sql's version, plus "wrapped".)

create or replace function public.export_my_data()
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
  select jsonb_build_object(
    'exported_at', now(),
    'account', jsonb_build_object(
      'id', u.id,
      'email', u.email,
      'created_at', u.created_at,
      'providers', u.raw_app_meta_data -> 'providers'
    ),
    'profile', to_jsonb(p) - 'username_key',
    'following', coalesce((select jsonb_agg(f.username) from public.follows x join public.profiles f on f.id = x.followee where x.follower = u.id), '[]'::jsonb),
    'my_list', coalesce((select jsonb_agg(l.title order by l.updated_at desc)
                         from public.list_items l where l.user_id = u.id and not l.deleted), '[]'::jsonb),
    'progress', coalesce((select jsonb_agg(g.entry order by g.updated_at desc)
                          from public.progress g where g.user_id = u.id and not g.deleted), '[]'::jsonb),
    'settings', (select s.data from public.user_settings s where s.user_id = u.id),
    'ratings', coalesce((select jsonb_agg(to_jsonb(r) - 'user_id' order by r.updated_at desc) from public.ratings r where r.user_id = u.id), '[]'::jsonb),
    'lists', coalesce((select jsonb_agg(to_jsonb(l) - 'user_id' order by l.updated_at desc) from public.lists l where l.user_id = u.id), '[]'::jsonb),
    'activity', coalesce((select jsonb_agg(to_jsonb(a) - 'user_id' order by a.created_at desc) from public.activity a where a.user_id = u.id), '[]'::jsonb),
    'wrapped', coalesce((select jsonb_agg(to_jsonb(w) - 'user_id' - 'synced_at' order by w.started_at) from public.wrapped_events w where w.user_id = u.id), '[]'::jsonb)
  )
  from auth.users u
  left join public.profiles p on p.id = u.id
  where u.id = auth.uid();
$$;
revoke all on function public.export_my_data() from public, anon;
grant execute on function public.export_my_data() to authenticated;
