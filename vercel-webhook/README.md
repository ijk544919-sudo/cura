# CURA Twilio WhatsApp Webhook (Drop-in Update)

Copy `api/webhook.js` into your repo (`https://github.com/ijk544919-sudo/cura-whatsapp-webhook`) and push to `main`. Vercel auto-deploys in ~30 seconds.

## 1. Create Supabase tables
Open Supabase Dashboard → **SQL Editor** → paste and run `schema.sql`.
This creates `public.ops_items` and `public.raw_messages` with RLS enabled and a unique `message_sid` index for retry deduplication.

## 2. Add Vercel Environment Variables
In Vercel → Project Settings → **Environment Variables**:
- `SUPABASE_URL` — your Supabase project URL (`https://<project-ref>.supabase.co`)
- `SUPABASE_SERVICE_ROLE_KEY` — your **Secret (`sb_secret_...`) / `service_role`** key from Supabase → Project Settings → API Keys (do **not** use the `sb_publishable_...` key for this server-side env var, and never commit it or paste it in chat)
- `TWILIO_AUTH_TOKEN` — copy from Twilio Console (optional, keep secret)
- `VERIFY_TWILIO_SIGNATURE` — set to `true` after adding `TWILIO_AUTH_TOKEN`
- `GEMINI_API_KEY` — optional for Gemini structured extraction on the webhook server

Redeploy once after adding environment variables so Vercel picks them up.

## 3. What `api/webhook.js` handles
- Keeps your live Twilio URL unchanged: `https://cura-whatsapp-webhook.vercel.app/api/webhook`
- Parses `application/x-www-form-urlencoded` Twilio payloads even when `req.body` is unparsed
- Deduplicates Twilio retries via `MessageSid` (memory + Supabase)
- Optional HMAC-SHA1 `X-Twilio-Signature` check
- Deterministic `YES`/`HAAN`/`NO` confirmation interceptor (0 AI calls, including cold-start Supabase lookups)
- Persists `ops_items` (including `estimated_amount_inr`) and full inbound/outbound `raw_messages`
- Returns safe HTTP `200` TwiML XML so Twilio never gets 500s
- Exposes `GET /api/webhook` JSON feed consumed by the **CURA Android app's Sync button**
