-- Run this in Supabase Dashboard -> SQL Editor -> New query
-- Creates the two tables used by CURA's Vercel Twilio webhook (api/webhook.js)

create extension if not exists pgcrypto;

create table if not exists public.ops_items (
  id uuid primary key default gen_random_uuid(),
  message_sid text,
  sender_phone text not null,
  type text not null check (type in ('ORDER', 'BLOCKER', 'RATE_CHANGE')),
  status text not null default 'ACTIVE' check (status in ('PENDING_CONFIRM', 'ACTIVE', 'AT_RISK', 'COMPLETED', 'DISCARDED')),
  party_name text,
  summary text not null,
  quantity text,
  old_rate text,
  new_rate text,
  estimated_amount_inr bigint,
  owner text not null default 'Unassigned',
  due_at timestamptz,
  urgency text not null default 'MEDIUM' check (urgency in ('HIGH', 'MEDIUM', 'LOW')),
  confidence double precision not null default 0.85,
  raw_text text not null,
  source text not null default 'Twilio Webhook',
  created_at timestamptz not null default now()
);

create table if not exists public.raw_messages (
  id uuid primary key default gen_random_uuid(),
  message_sid text,
  sender_phone text not null,
  body text not null,
  direction text not null default 'INBOUND' check (direction in ('INBOUND', 'OUTBOUND')),
  route_badge text,
  linked_ops_item_id uuid references public.ops_items(id) on delete set null,
  created_at timestamptz not null default now()
);

create index if not exists idx_ops_items_sender_status
  on public.ops_items (sender_phone, status, created_at desc);

create unique index if not exists idx_raw_messages_sid_unique
  on public.raw_messages (message_sid)
  where message_sid is not null;

-- Keep tables private by default; Vercel accesses them server-side via SUPABASE_SERVICE_ROLE_KEY.
alter table public.ops_items enable row level security;
alter table public.raw_messages enable row level security;
