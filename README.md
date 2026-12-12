# Night Shift · AI Coffee Lab

Pick a mood and a temperature; an AI barista invents a coffee drink for you.
Spring Boot 4 + Spring AI, using Groq's hosted models.

## Run locally

1. Copy `.env.example` to `.env.local` and set `GROQ_API_KEY` (get one at https://console.groq.com/keys).
2. Start the app:
   - Windows: `.\run.ps1`
   - macOS/Linux: `./run.sh`
3. Open http://localhost:8081

## Settings

| Variable | Default | Purpose |
|---|---|---|
| `GROQ_API_KEY` | (required) | Groq API key |
| `GROQ_MODEL` | `openai/gpt-oss-120b` | Default model (users can switch in the UI) |
| `PORT` | `8081` | HTTP port (Render sets this automatically) |

Never commit the API key. `.env.local` is git-ignored.

## Deploy the app on Render

1. Push this folder to a GitHub repository.
2. In Render: **New → Blueprint**, pick the repository. Render reads `render.yaml` and builds the `Dockerfile`.
   (Or **New → Web Service**, Runtime **Docker**. If this folder is not the repo root, set **Root Directory** to it.)
3. When asked, enter `GROQ_API_KEY`.
4. Open `https://<your-service>.onrender.com`. The full app (UI + API) runs there.

The free plan sleeps after inactivity; the first request after that takes about a minute.

## Optional: front end on Vercel

Vercel cannot run the Java server, so Vercel hosts only the page and forwards `/api/*` to Render.

1. In `vercel.json`, replace `night-shift-coffee.onrender.com` with your Render address.
2. Import the repository in Vercel (Root Directory = this folder; Framework Preset = Other). `vercel.json` handles the rest.

No API key is needed on Vercel.
