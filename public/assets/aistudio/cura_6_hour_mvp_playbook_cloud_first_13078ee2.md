# CURA — 6-Hour Cloud-First MVP Playbook (100% Free, Zero Localhost)

This is your complete, step-by-step war-room manual to build, deploy, and submit the **CURA** MVP in 6 hours with **₹0 / $0 cost**, **no credit card**, and **zero localhost dependencies**. Your live URL stays online 24/7 even after you close your laptop and submit the form.

---

## 1. 100% Free Cloud-First Tech Stack

| Layer | Tool / Service | Why We Use It | Cost |
| :--- | :--- | :--- | :--- |
| **Cloud IDE (Optional)** | **GitHub Codespaces** (or VS Code) | Full cloud dev environment in browser (60 hrs/mo free). | ₹0 |
| **Hosting & Live URL** | **Vercel (Hobby Tier)** | Permanent `https://cura-mvp.vercel.app` live from Minute 15. | ₹0 |
| **WhatsApp Gateway** | **Twilio Sandbox for WhatsApp** | Live WhatsApp bot in 3 minutes (points straight to Vercel). | ₹0 (Free Trial) |
| **AI Brain (Primary)** | **Gemini 3.8 Flash** (Google AI Studio) | Fast, understands Hinglish, guarantees strict JSON output. | ₹0 (Free Tier) |
| **AI Brain (Fallback)** | **Gemini 3.5 Flash-Lite** (Google AI Studio) | Higher rate limit (RPM). Auto-fallback if 3.8 Flash hits `429`. | ₹0 (Free Tier) |
| **Database + Live Sync** | **Supabase** (PostgreSQL + Realtime) | Stores messages/cards and pushes live updates over WebSockets. | ₹0 (Free Tier) |
| **UI Scaffolding** | **v0.dev (Free)** + **Tailwind CSS** | Generates the dark-mode Operations Board in 5 minutes. | ₹0 |

---

## 2. Full Cloud-First System Architecture

```text
[ Your Phone (WhatsApp) ]              [ Visible "WhatsApp Simulator" on Board ]
           │                                                │
           ▼ (1. Hinglish Message)                          │ (For Judges clicking
[ Twilio WhatsApp Sandbox ]                                 │  your submission link)
           │                                                │
           ▼ (2. HTTP POST: x-www-form-urlencoded)          ▼ (HTTP POST: JSON)
┌───────────────────────────────────────────────────────────────────────────────┐
│                VERCEL CLOUD: https://cura-mvp.vercel.app                      │
│          POST /api/whatsapp                     POST /api/simulate            │
│                  └──────────────┬────────────────────────┘                    │
│                                 ▼                                             │
│                 SHARED BRAIN: src/lib/processMessage.ts                       │
│                                                                               │
│  Step 3: DETERMINISTIC INTERCEPTOR (0 AI Calls)                               │
│    • Checks if text is "YES", "HAAN", "CONFIRM", or "NO".                     │
│    • If YES/HAAN → Updates latest PENDING_CONFIRM row to ACTIVE.              │
│    • If NO       → Updates latest PENDING_CONFIRM row to DISCARDED.           │
│    • Replies immediately (burns ZERO Gemini quota).                           │
│                                                                               │
│  Step 4: GEMINI 3.8 FLASH (with 3.5 Flash-Lite Auto-Fallback)                 │
│    • Sends raw text + current IST timestamp + last 5 messages.                │
│    • Enforces strict JSON output: ORDER | BLOCKER | RATE_CHANGE | NOISE.      │
│    • If 3.8 Flash returns HTTP 429 → automatically retries Flash-Lite.        │
│                                                                               │
│  Step 5: GUARDRAIL ROUTER → SUPABASE                                          │
│    • NOISE                            → Drop silently (no board clutter).     │
│    • RATE_CHANGE or confidence < 0.85 → Save as PENDING_CONFIRM + ask YES.    │
│    • ORDER / BLOCKER (high conf)      → Save as ACTIVE + send 1-line ack.     │
└───────────────────────────────────────┬───────────────────────────────────────┘
                                        │
                                        ▼ (Postgres Change Event)
                        [ Supabase Realtime WebSockets ]
                                        │
                                        ▼ (Step 6: Zero-Refresh Live Update)
┌───────────────────────────────────────────────────────────────────────────────┐
│               NEXT.JS FRONTEND: CURA LIVE OPERATIONS BOARD                    │
│  • Top KPI Strip (Active Orders | Blockers | Pending Confirm | At Risk)       │
│  • Live Cards (Countdown Timer, Owner, Urgency Pill, Raw Hinglish Toggle)     │
│  • Built-in WhatsApp Simulator Panel (4 one-click Hinglish tests + custom)    │
└───────────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Clean Project Folder Structure

```text
cura-mvp/
├── src/
│   ├── lib/
│   │   ├── supabase.ts         # Supabase client
│   │   ├── gemini.ts           # Gemini 3.8 Flash + 3.5 Flash-Lite fallback
│   │   └── processMessage.ts   # Shared brain (Interceptor + AI + Guardrails)
│   └── app/
│       ├── page.tsx            # CURA Live Operations Board + Judge Simulator
│       └── api/
│           ├── whatsapp/
│           │   └── route.ts    # Twilio webhook (returns TwiML XML)
│           └── simulate/
│               └── route.ts    # JSON endpoint for the built-in Simulator
```

---

## 4. Hour-by-Hour Zero-Localhost Execution Plan

### HOUR 1 (0:00 – 1:00): Cloud Setup, Database & First Vercel Deploy
* [ ] **Create your 4 free accounts (10 mins):**
  1. **Google AI Studio** (`aistudio.google.com`) → **Get API Key** → Save `GEMINI_API_KEY`.
  2. **Supabase** (`supabase.com`) → Create project → Copy `Project URL` and `anon public key` (**Settings → API**).
  3. **Twilio** (`twilio.com`) → Free Trial → **Messaging → Try it out → Send a WhatsApp message** → Send the `join <two-words>` code from your phone.
  4. **Vercel** (`vercel.com`) → Sign in with GitHub.
* [ ] **Run the Database SQL in Supabase (5 mins):**
  Go to **Supabase → SQL Editor**, paste this, and click **Run**:
  ```sql
  CREATE TABLE raw_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sender_phone TEXT NOT NULL,
    body TEXT NOT NULL,
    created_at TIMESTAMPTZ DEFAULT NOW()
  );

  CREATE TABLE ops_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    raw_message_id UUID REFERENCES raw_messages(id),
    sender_phone TEXT NOT NULL,
    type TEXT NOT NULL CHECK (type IN ('ORDER', 'BLOCKER', 'RATE_CHANGE')),
    status TEXT NOT NULL CHECK (status IN ('PENDING_CONFIRM', 'ACTIVE', 'AT_RISK', 'COMPLETED', 'DISCARDED')),
    party_name TEXT,
    summary TEXT NOT NULL,
    quantity TEXT,
    old_rate TEXT,
    new_rate TEXT,
    owner TEXT DEFAULT 'Unassigned',
    due_at TIMESTAMPTZ,
    urgency TEXT DEFAULT 'MEDIUM',
    confidence NUMERIC,
    raw_text TEXT NOT NULL,
    created_at TIMESTAMPTZ DEFAULT NOW()
  );
  ```
* [ ] **Enable Realtime in Supabase (2 mins):**
  Go to **Database → Replication** (or **Publications**) → Toggle **Realtime ON** for `ops_items`.
* [ ] **Initialize Repo & Deploy to Vercel Immediately (15 mins):**
  ```bash
  npx create-next-app@latest cura-mvp --typescript --tailwind --app --src-dir
  cd cura-mvp
  npm install @google/genai @supabase/supabase-js lucide-react
  ```
  Push to a new GitHub repo, import it in **Vercel**, add your 3 environment variables (`GEMINI_API_KEY`, `NEXT_PUBLIC_SUPABASE_URL`, `NEXT_PUBLIC_SUPABASE_ANON_KEY`), and click **Deploy**.
  *Every `git push` now auto-deploys to your live URL in ~45 seconds.*
* [ ] **Point Twilio Straight to Vercel (3 mins):**
  In **Twilio Console → WhatsApp Sandbox Settings**, set **"When a message comes in"** (`HTTP POST`) to:
  `https://your-app-name.vercel.app/api/whatsapp` → Click **Save**.

### HOUR 2 & 3 (1:00 – 3:00): Paste Backend Code & Verify Live WhatsApp
* [ ] Paste the 5 copy-paste files from **Section 5** below into your repo.
* [ ] Push to GitHub → Wait 45 seconds for Vercel to finish deploying.
* [ ] Send a Hinglish order from your physical WhatsApp phone to Twilio Sandbox:
  *"Sharma ji ka 500 peti urgent order hai, parso shaam 5 baje tak dispatch karwana hai, Mehta ji ko bolo"*
* [ ] Verify you get an instant WhatsApp receipt back and the row appears in Supabase's `ops_items` table.

### HOUR 4 (3:00 – 4:00): Build the Live Operations Board + Judge Simulator
* [ ] Scaffold `src/app/page.tsx` using **v0.dev (Free)** or Cursor with a dark Obsidian (`#09090B`) + Electric Vermilion (`#FF3B00`) + Signal Emerald (`#15803D`) theme.
* [ ] Subscribe to Supabase Realtime (`postgres_changes` on `ops_items`) so new cards and `PENDING_CONFIRM → ACTIVE` flips animate live without page refresh.
* [ ] Keep a visible **"Live WhatsApp Simulator"** panel docked on the right side of the dashboard so any judge opening your submitted URL can click 4 preloaded Hinglish buttons (`Order`, `Blocker`, `Rate Change`, `Reply YES`) or type their own Hinglish message and watch the board update live.

### HOUR 5 (4:00 – 5:00): Polish, Seed & Edge-Case Testing
* [ ] Add live ticking countdown timers (`Due in 14h 22m`) that turn pulsing red when `< 6 hours` or overdue.
* [ ] Add a **"View Raw WhatsApp"** toggle on each card to prove raw Hinglish → structured execution.
* [ ] Clear messy test rows from Supabase and seed **3 clean realistic cards** so the board looks immediately alive when a judge clicks your link.

### HOUR 6 (5:00 – 6:00): Form Submission & 90-Second Demo Rehearsal
* [ ] Test your live Vercel URL in an **Incognito browser window** to confirm judges see the board and can run the Simulator without logging in.
* [ ] Submit your form (see **Section 6**).

---

## 5. Copy-Paste Starter Code (Vercel-Ready)

### 1. `src/lib/supabase.ts`
```ts
import { createClient } from '@supabase/supabase-js';

export const supabase = createClient(
  process.env.NEXT_PUBLIC_SUPABASE_URL!,
  process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY!
);
```

### 2. `src/lib/gemini.ts` (3.8 Flash + 3.5 Flash-Lite Auto-Fallback)
```ts
import { GoogleGenAI, Type } from '@google/genai';

const ai = new GoogleGenAI({ apiKey: process.env.GEMINI_API_KEY! });

export interface ExtractedOpsItem {
  type: 'ORDER' | 'BLOCKER' | 'RATE_CHANGE' | 'NOISE';
  party_name: string | null;
  summary: string;
  quantity: string | null;
  old_rate: string | null;
  new_rate: string | null;
  owner: string;
  due_at_iso: string | null;
  urgency: 'HIGH' | 'MEDIUM' | 'LOW';
  confidence: number;
  confirmation_prompt: string;
}

const responseSchema = {
  type: Type.OBJECT,
  properties: {
    type: { type: Type.STRING, enum: ['ORDER', 'BLOCKER', 'RATE_CHANGE', 'NOISE'] },
    party_name: { type: Type.STRING, nullable: true },
    summary: { type: Type.STRING },
    quantity: { type: Type.STRING, nullable: true },
    old_rate: { type: Type.STRING, nullable: true },
    new_rate: { type: Type.STRING, nullable: true },
    owner: { type: Type.STRING },
    due_at_iso: { type: Type.STRING, nullable: true },
    urgency: { type: Type.STRING, enum: ['HIGH', 'MEDIUM', 'LOW'] },
    confidence: { type: Type.NUMBER },
    confirmation_prompt: { type: Type.STRING },
  },
  required: ['type', 'summary', 'owner', 'urgency', 'confidence', 'confirmation_prompt'],
};

async function callModel(modelName: string, prompt: string): Promise<ExtractedOpsItem> {
  const response = await ai.models.generateContent({
    model: modelName,
    contents: prompt,
    config: {
      responseMimeType: 'application/json',
      responseSchema,
      temperature: 0.1,
    },
  });

  return JSON.parse(response.text || '{}') as ExtractedOpsItem;
}

export async function extractOpsFromHinglish(
  rawText: string,
  recentHistory: string[]
): Promise<ExtractedOpsItem> {
  const nowIST = new Date().toLocaleString('en-IN', {
    timeZone: 'Asia/Kolkata',
    dateStyle: 'full',
    timeStyle: 'short',
  });

  const prompt = `You are CURA, an operations AI for Indian B2B factories and wholesalers.
Current IST Date & Time: ${nowIST}
Recent messages from this sender:
${recentHistory.length ? recentHistory.join('\n') : 'None'}

Incoming WhatsApp message: "${rawText}"

Rules:
1. Classify into ORDER, BLOCKER, RATE_CHANGE, or NOISE (greetings like "Good morning", "ok", "thanks").
2. Understand Hinglish & Indian trade terms (peti, bory, kal, parso, hold pe hai, rate badha diya).
3. Convert relative deadlines (e.g., "kal shaam 5 baje", "parso") into exact ISO-8601 timestamps with +05:30 offset.
4. Set owner to the person mentioned (e.g., "Mehta Ji") or "Unassigned".
5. Return a calibrated confidence score from 0.0 to 1.0.`;

  try {
    return await callModel('gemini-3.8-flash', prompt);
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : String(err);
    if (message.includes('429') || message.includes('RESOURCE_EXHAUSTED')) {
      console.warn('3.8 Flash hit 429 — falling back to gemini-3.5-flash-lite');
      return await callModel('gemini-3.5-flash-lite', prompt);
    }
    throw err;
  }
}
```

### 3. `src/lib/processMessage.ts` (Shared Brain: Interceptor + AI + Guardrails)
```ts
import { supabase } from './supabase';
import { extractOpsFromHinglish } from './gemini';

export async function processMessage(senderPhone: string, body: string): Promise<string> {
  const trimmed = body.trim();
  if (!trimmed) return '';

  // 1. Save Raw Message
  const { data: rawMsg } = await supabase
    .from('raw_messages')
    .insert({ sender_phone: senderPhone, body: trimmed })
    .select('id')
    .single();

  // 2. Deterministic Interceptor (0 AI Calls)
  const upper = trimmed.toUpperCase();
  if (['YES', 'HAAN', 'CONFIRM', 'OK YES'].includes(upper)) {
    const { data: pending } = await supabase
      .from('ops_items')
      .select('id, party_name, summary')
      .eq('sender_phone', senderPhone)
      .eq('status', 'PENDING_CONFIRM')
      .order('created_at', { ascending: false })
      .limit(1)
      .single();

    if (!pending) return 'No pending item found to confirm.';

    await supabase.from('ops_items').update({ status: 'ACTIVE' }).eq('id', pending.id);
    return `✅ Confirmed! "${pending.party_name || 'Item'}: ${pending.summary}" is now LIVE on CURA Board.`;
  }

  if (['NO', 'CANCEL', 'NAHI'].includes(upper)) {
    const { data: pending } = await supabase
      .from('ops_items')
      .select('id')
      .eq('sender_phone', senderPhone)
      .eq('status', 'PENDING_CONFIRM')
      .order('created_at', { ascending: false })
      .limit(1)
      .single();

    if (!pending) return 'No pending item found to cancel.';

    await supabase.from('ops_items').update({ status: 'DISCARDED' }).eq('id', pending.id);
    return '❌ Discarded. Nothing was added to the CURA Board.';
  }

  // 3. Fetch Last 5 Messages for Context
  const { data: historyRows } = await supabase
    .from('raw_messages')
    .select('body')
    .eq('sender_phone', senderPhone)
    .order('created_at', { ascending: false })
    .limit(5);

  const recentHistory = (historyRows || []).map((r) => r.body).reverse();

  // 4. Call Gemini 3.8 Flash (with Flash-Lite Fallback)
  const extracted = await extractOpsFromHinglish(trimmed, recentHistory);

  // 5. Guardrail Router -> Supabase
  if (extracted.type === 'NOISE') {
    return ''; // Silent ignore so bot never spams
  }

  const needsConfirm = extracted.type === 'RATE_CHANGE' || extracted.confidence < 0.85;
  const status = needsConfirm ? 'PENDING_CONFIRM' : 'ACTIVE';

  await supabase.from('ops_items').insert({
    raw_message_id: rawMsg?.id ?? null,
    sender_phone: senderPhone,
    type: extracted.type,
    status,
    party_name: extracted.party_name,
    summary: extracted.summary,
    quantity: extracted.quantity,
    old_rate: extracted.old_rate,
    new_rate: extracted.new_rate,
    owner: extracted.owner || 'Unassigned',
    due_at: extracted.due_at_iso,
    urgency: extracted.urgency || 'MEDIUM',
    confidence: extracted.confidence,
    raw_text: trimmed,
  });

  if (needsConfirm) {
    return `⚠️ Confirmation Needed (${extracted.type}): ${extracted.party_name || ''} — ${extracted.summary}. Reply YES to confirm or NO to cancel.`;
  }

  return `✅ Logged ${extracted.type}: ${extracted.party_name || ''} — ${extracted.summary} (Owner: ${extracted.owner}).`;
}
```

### 4. `src/app/api/whatsapp/route.ts` (Twilio Webhook)
```ts
import { NextRequest, NextResponse } from 'next/server';
import { processMessage } from '@/lib/processMessage';

function escapeXml(unsafe: string) {
  return unsafe.replace(/[<>&'"]/g, (c) => {
    switch (c) {
      case '<': return '&lt;';
      case '>': return '&gt;';
      case '&': return '&amp;';
      case "'": return '&apos;';
      case '"': return '&quot;';
      default: return c;
    }
  });
}

export async function POST(req: NextRequest) {
  try {
    const formData = await req.formData();
    const body = String(formData.get('Body') || '');
    const from = String(formData.get('From') || 'whatsapp:unknown');

    const replyText = await processMessage(from, body);

    const twiml = replyText
      ? `<?xml version="1.0" encoding="UTF-8"?><Response><Message>${escapeXml(replyText)}</Message></Response>`
      : `<?xml version="1.0" encoding="UTF-8"?><Response></Response>`;

    return new NextResponse(twiml, {
      status: 200,
      headers: { 'Content-Type': 'text/xml' },
    });
  } catch (error) {
    console.error('WhatsApp Webhook Error:', error);
    return new NextResponse(
      `<?xml version="1.0" encoding="UTF-8"?><Response><Message>CURA encountered a temporary issue. Please retry.</Message></Response>`,
      { status: 200, headers: { 'Content-Type': 'text/xml' } }
    );
  }
}
```

### 5. `src/app/api/simulate/route.ts` (Judge-Proof Simulator Endpoint)
```ts
import { NextRequest, NextResponse } from 'next/server';
import { processMessage } from '@/lib/processMessage';

export async function POST(req: NextRequest) {
  try {
    const { text, sender = 'demo-judge' } = await req.json();
    const reply = await processMessage(sender, String(text || ''));
    return NextResponse.json({ ok: true, reply });
  } catch (error) {
    console.error('Simulate Error:', error);
    return NextResponse.json({ ok: false, error: 'Failed to process message' }, { status: 500 });
  }
}
```

---

## 6. Judge-Proof Form Submission Checklist

Before you hit **Submit** on the hackathon form, verify these 4 items:
1. **Live URL:** `https://your-app.vercel.app` (tested in an Incognito tab).
2. **GitHub Repo:** Public repository link (double-check `.env.local` is **NOT** committed).
3. **Judge Instructions (paste into the form's description box):**
   > *"Open the live URL to see CURA's real-time Operations Board. Use the built-in WhatsApp Simulator on the right to send Hinglish Orders, Blockers, Rate Changes, or Noise—and reply `YES` to test the 1-tap confirmation guardrail live. You can also test from your real WhatsApp by messaging our Twilio Sandbox."*
4. **90-Second Live Pitch Flow:**
   * Send a Hinglish **Order** → Card pops onto the board live with countdown.
   * Send a **Blocker** → Red blocker card appears live.
   * Send a **Rate Change** → Lands in Amber `PENDING CONFIRMATION` + WhatsApp asks `Reply YES`.
   * Reply **`YES`** → Flips to Green `ACTIVE` live with zero page refresh.
   * Send **`Good morning bhai`** → Board stays spotless (Noise filtered).