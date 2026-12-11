# Self-hosting JobTrack

JobTrack is free and open source. You can run your own private copy, with your own data, on your own accounts. Nobody else (including the JobTrack maintainers) can see what you store in it.

Pick one:

| Option | Cost | Your computer needs to stay on? | Best for |
|---|---|---|---|
| [A. Render + Neon](#option-a-render--neon-recommended) | Free | No | Most people: a private website with a link you can open anywhere |
| [B. Docker Compose](#option-b-docker-compose) | Free | Yes, or run it on a server you rent | People who already have a server or a home lab |
| [C. Run it on your PC](#option-c-run-it-on-your-pc) | Free | Yes | Trying it out, or working on the code |

---

## Option A: Render + Neon (recommended)

About 15 minutes, no credit card needed for the free plans. [Render](https://render.com) runs the app; [Neon](https://neon.com) keeps your data in a PostgreSQL database.

### 1. Create your database on Neon

1. Sign up at [neon.com](https://neon.com) and create a project. Pick the region closest to you.
2. On the project dashboard, click **Connect** and copy the connection string. It looks like:
   ```
   postgresql://neondb_owner:AbC123xyz@ep-something-123456.us-east-2.aws.neon.tech/neondb?sslmode=require
   ```
   Keep it private: it contains your database password.

### 2. Deploy the app on Render

1. **Fork this repository** on GitHub (button at the top right of the repo page). Your fork is your copy; you'll pull in updates from it later.
2. Open **your fork's** README and click **Deploy to Render**. Sign in to Render with GitHub when it asks.
3. Render shows the services it will create. When it asks for **`DATABASE_URL`**, paste the Neon connection string from step 1 exactly as you copied it.
4. Click **Apply**. The first build takes 5 to 10 minutes.
5. When it says **Live**, open the `https://...onrender.com` link, create your account, and start tracking.

Render creates a random `JWT_SECRET` for you, so logins are secure without any setup.

### What to expect on the free plans

- **The first visit after a quiet period is slow.** Free Render services sleep after 15 minutes without visitors and take up to a minute to wake up. After that it's fast.
- **Your data is safe while it sleeps.** It lives in Neon, not on the Render server.
- To keep it awake for free:
  1. In your fork, open the **Actions** tab and click **I understand my workflows, go ahead and enable them**. GitHub turns Actions off in new forks, so nothing runs until you do this.
  2. Add a repository variable named `APP_URL` with your Render link (GitHub **Settings → Secrets and variables → Actions → Variables**).
  3. On the Actions tab, open **Keep Render awake** and click **Run workflow** once to check that it works. From then on it visits the app every 10 minutes.

  An always-awake service uses about 730 of the 750 free hours Render gives each account per month. That's fine for JobTrack alone, but if you already run another free Render service, the hours will run out before the month ends and Render will pause your services until the next month. GitHub also pauses scheduled workflows in repos with no activity for 60 days; it emails you first, and you can turn it back on with one click.
- If you want it always awake, upgrade the Render service to a paid instance in its **Settings**. Nothing else changes.

### Optional: get an email if your site goes down

Use any free uptime monitor and point it at:

```
https://YOUR-APP.onrender.com/actuator/health
```

It returns `{"status":"UP"}` when the app and database are working.

---

## Option B: Docker Compose

Runs the app and a PostgreSQL database together on any machine with [Docker](https://docs.docker.com/get-docker/).

```bash
git clone https://github.com/paulocao89/jobtrack-api.git
cd jobtrack-api
cp .env.example .env      # on Windows PowerShell: copy .env.example .env
```

Open `.env` and set `JWT_SECRET` to a long random value, for example the output of:

```bash
openssl rand -base64 48
```

Then start it:

```bash
docker compose up -d --build
```

Open `http://localhost:8080` (or your server's address). Data is kept in a Docker volume, so it survives restarts.

**On a public server:** also set `SPRING_PROFILES=postgres,prod` in `.env`. The app then refuses to start with a placeholder secret. Put it behind a reverse proxy with HTTPS (Caddy is the simplest).

---

## Option C: Run it on your PC

See [Run it locally](../README.md#run-it-locally) in the README. It uses an in-memory database, so data resets each time the app restarts. Good for trying it out or developing.

---

## Updating your copy

When new versions come out:

1. On **your fork** on GitHub, click **Sync fork → Update branch**.
2. Render redeploys automatically. Docker users run `git pull` and `docker compose up -d --build`.

Your data stays where it is: updates change the app, not your database.

## Backups

- **Neon:** can restore your database to an earlier point in time (how far back depends on your plan). See Neon's docs on restoring a branch.
- **Docker:** back up the database with
  ```bash
  docker compose exec db pg_dump -U jobtrack jobtrack > jobtrack-backup.sql
  ```

## Troubleshooting

| Problem | Fix |
|---|---|
| Render build fails | Open the deploy **Logs** in Render. Paste the first red error into a new [issue](https://github.com/paulocao89/jobtrack-api/issues) if you're stuck. |
| App fails with `DATABASE_URL must start with postgresql://` | Paste the full Neon connection string, starting with `postgresql://` |
| App fails with `JWT secret is still a placeholder` | You're in production mode with the example secret. Set `JWT_SECRET` to a random value. |
| The site takes a minute to load | It was asleep (free plan). It'll be fast after the first load. |
| Everything was lost after a restart | You're on Option C (in-memory database). Use A or B to keep data. |

Still stuck? [Open an issue](https://github.com/paulocao89/jobtrack-api/issues/new/choose).
