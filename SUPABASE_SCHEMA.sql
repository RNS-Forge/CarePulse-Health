-- CarePulse Health — Supabase PostgreSQL Schema
-- Run this script in your Supabase Project -> SQL Editor to create all tables,
-- indexes, and Row-Level Security (RLS) policies for 100% Supabase sync.

-- 1. Account Authentication & OTP-verified Credentials
create table if not exists public.app_accounts (
    email text primary key,
    display_name text not null,
    password_hash text not null,
    is_verified boolean not null default true,
    created_at bigint not null
);

-- 2. User Profile Settings
create table if not exists public.user_profiles (
    email text primary key,
    display_name text not null default 'User',
    date_of_birth bigint,
    updated_at bigint not null
);

-- 3. Medicines & Refill Stock
create table if not exists public.medicines (
    id bigserial primary key,
    owner_email text not null,
    local_id integer not null,
    name text not null,
    dosage text not null,
    frequency text not null,
    scheduled_times text not null,
    start_date bigint not null,
    end_date bigint,
    total_stock integer not null,
    remaining_stock integer not null,
    refill_threshold integer not null default 5,
    notes text,
    color integer not null,
    is_active boolean not null default true,
    created_at bigint not null,
    alarm_tone text not null default 'carepulse_chime',
    constraint medicines_owner_local_unique unique (owner_email, local_id)
);

create index if not exists idx_medicines_owner_email on public.medicines (owner_email);

-- 4. Dose Logs & Adherence History
create table if not exists public.dose_logs (
    id bigserial primary key,
    owner_email text not null,
    local_id integer not null,
    medicine_local_id integer not null,
    medicine_name text not null,
    scheduled_time bigint not null,
    logged_time bigint,
    status text not null,
    notes text,
    constraint dose_logs_owner_med_sched_unique unique (owner_email, medicine_local_id, scheduled_time)
);

create index if not exists idx_dose_logs_owner_email on public.dose_logs (owner_email);

-- 5. CarePulse AI Chat Sessions
create table if not exists public.chat_sessions (
    id bigserial primary key,
    owner_email text not null,
    local_id bigint not null,
    title text not null,
    created_at bigint not null,
    updated_at bigint not null,
    constraint chat_sessions_owner_local_unique unique (owner_email, local_id)
);

create index if not exists idx_chat_sessions_owner_email on public.chat_sessions (owner_email);

-- 6. CarePulse AI Chat Messages (with RAG Sources & Action Cards)
create table if not exists public.chat_messages (
    id bigserial primary key,
    owner_email text not null,
    local_id bigint not null,
    session_local_id bigint not null,
    text text not null,
    is_user boolean not null,
    sources_json text not null default '[]',
    action_summary text,
    created_at bigint not null,
    constraint chat_messages_owner_session_local_unique unique (owner_email, session_local_id, local_id)
);

create index if not exists idx_chat_messages_owner_session on public.chat_messages (owner_email, session_local_id);

-- Enable Row-Level Security (RLS)
alter table public.app_accounts enable row level security;
alter table public.user_profiles enable row level security;
alter table public.medicines enable row level security;
alter table public.dose_logs enable row level security;
alter table public.chat_sessions enable row level security;
alter table public.chat_messages enable row level security;

-- CarePulse Android uses Gmail SMTP OTP + app_accounts authentication via SUPABASE_ANON_KEY.
-- These policies allow the Android app client to read/write synced records cleanly.
-- (If you later switch to Supabase Auth JWT-only login, replace `using (true)` with `auth.email() = email / owner_email`.)
drop policy if exists "carepulse_app_accounts_all" on public.app_accounts;
create policy "carepulse_app_accounts_all" on public.app_accounts
    for all using (true) with check (true);

drop policy if exists "carepulse_user_profiles_all" on public.user_profiles;
create policy "carepulse_user_profiles_all" on public.user_profiles
    for all using (true) with check (true);

drop policy if exists "carepulse_medicines_all" on public.medicines;
create policy "carepulse_medicines_all" on public.medicines
    for all using (true) with check (true);

drop policy if exists "carepulse_dose_logs_all" on public.dose_logs;
create policy "carepulse_dose_logs_all" on public.dose_logs
    for all using (true) with check (true);

drop policy if exists "carepulse_chat_sessions_all" on public.chat_sessions;
create policy "carepulse_chat_sessions_all" on public.chat_sessions
    for all using (true) with check (true);

drop policy if exists "carepulse_chat_messages_all" on public.chat_messages;
create policy "carepulse_chat_messages_all" on public.chat_messages
    for all using (true) with check (true);

-- Explicit Data API table & sequence grants for anon / authenticated roles
grant usage on schema public to anon, authenticated;
grant select, insert, update, delete on
    public.app_accounts,
    public.user_profiles,
    public.medicines,
    public.dose_logs,
    public.chat_sessions,
    public.chat_messages
to anon, authenticated;
grant usage, select on all sequences in schema public to anon, authenticated;
