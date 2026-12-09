# MIBYLL Store - Free Hosting Guide (for beginners)

Goal: put your store online for **$0**, with **no credit card**, in a way that lets you
**switch to your own domain later without losing any data or rebuilding anything**.

---

## 1. The plan in one picture

```
 Visitor's browser
      |
      |  (1) loads the website                      (2) calls the API
      v                                                   v
 Render STATIC SITE  "mibyll-web"            Render web service "mibyll-backend"
 (your React app - free, never sleeps)       (Spring Boot - free, sleeps when idle)
                                                   |        |         |
                                                   v        v         v
                                              Neon        Cloudinary   Resend / Google /
                                              Postgres    (images &    Cloudflare Turnstile
                                              (database)   videos)     (email, login, captcha)
```

Why each piece:

| Piece | Service | Why this one |
|---|---|---|
| Website (React) | **Render static site** | Free, never sleeps, free custom domain + HTTPS |
| Backend (Java) | **Render free web service** | Free, runs your existing Dockerfile |
| Database | **Neon Postgres** | Free *forever* (Render's own free database is **deleted after 30 days**) |
| Images / videos | **Cloudinary** | Render's free disk is **wiped on every restart**, so uploads must live elsewhere |
| Rate limiting | in memory | Removed the Redis server - one backend instance does not need it |
| Email | **Resend** | Free tier |
| Captcha | **Cloudflare Turnstile** | Free |

## 2. Be honest about the limits (free is free, not unlimited)

| Service | Free limit | What it means for you |
|---|---|---|
| Render backend | Sleeps after **15 min** without visitors; wakes in ~**1 minute**; 512 MB RAM; ~750 free hours/month | First visitor after a quiet period waits. Fix: Section 9 (free pinger) |
| Neon | **1 GB** data, **100 compute-hours**/month, sleeps after 5 min (wakes in 1-2 s). No expiry, no card | Plenty for a small store |
| Cloudinary | **25 credits/month** (~10 GB storage + bandwidth mix). Images max **10 MB**, videos max **100 MB** | Fine for hundreds of products |
| Resend | Small daily/monthly limit; **can only email other people after you verify a domain** | Until you own a domain, emails go only to *you* (test mode) |
| Static site | 100 GB bandwidth/month | Plenty |

Always re-check each provider's pricing page before relying on a limit - they change.
When the store earns money, upgrading the backend to Render "Starter" (about $7/month) removes the sleeping.

## 3. What I fixed in your code for this deployment

| # | Problem you would have hit | Fix (already in the files I gave you) |
|---|---|---|
| 1 | Render gives the app its own port; your app was fixed to 8080 | `server.port: ${PORT:8080}` |
| 2 | Rate limiter needed a Redis server **with TLS and password** (backend would not even start) | In-memory limiter, Redis removed from `pom.xml` |
| 3 | Everyone looked like the same IP behind the nginx proxy -> one shared login limit | Website now calls the backend **directly**; Render passes the real visitor IP |
| 4 | Uploaded images vanished on every restart | Uploads go to Cloudinary (local disk only used when Cloudinary is not configured) |
| 5 | Google login went through the proxy and its redirect was hard-coded | Login goes straight to the backend; redirect address = `{baseUrl}` (adapts to your future domain automatically) |
| 6 | Tables were never created if `ddl-auto` was forgotten | Defaults to `update` |
| 7 | Neon sleeps; a big connection pool wastes hours | Small Hikari pool that lets idle connections close |
| 8 | Java can use more than 512 MB and get killed | Memory flags in `render.yaml` |
| 9 | Nothing to ping to keep the server awake without waking the database | New `/api/ping` endpoint (no DB query) |
| 10 | `docker-compose.yml` still ran MySQL | Now a local **Postgres** only, for development |

I tested the new upload code against a fake Cloudinary server (signature, multipart format, file integrity,
size limits, delete safety) and the rate limiter. I could **not** run the full Spring Boot build here
(no internet for Maven), so your first Render build is the real test - Section 12 says what to do if it fails.

---

## 4. Step 0 - Prepare your project (10 minutes)

### 4.1 Copy my files into your project
Copy every file from the download into the **same path** in your project (replace when asked):

```
pom.xml
render.yaml
docker-compose.yml
.env.example
.github/dependabot.yml                                   (optional: automatic update reminders)
src/main/resources/application.yaml
src/main/java/online/shop/Config/SecurityConfig.java
src/main/java/online/shop/Security/LoginRateLimitFilter.java
src/main/java/online/shop/Services/FileStorageService.java
src/main/java/online/shop/Controller/UploadController.java
src/main/java/online/shop/Controller/FileController.java
src/main/java/online/shop/Controller/PingController.java      (NEW file)
Frontend/src/api/axios.js
Frontend/src/pages/Login.jsx
Frontend/src/pages/Register.jsx
```
You no longer need `Frontend/Dockerfile` and `Frontend/nginx.conf` on Render. Keep or delete them - they are unused.

### 4.2 Keep junk and secrets out of GitHub
Open a terminal in your project folder:

```bash
git rm -r --cached --ignore-unmatch .idea OnlineShopDB target uploads Frontend/dist
echo "Frontend/dist" >> .gitignore
git status
```
Never commit: `.idea`, `OnlineShopDB`, `.env`, `target`, `uploads`. (Your old `.idea/workspace.xml` contains real passwords -
see Section 11.)

### 4.3 Push to GitHub
```bash
git add -A
git commit -m "Free deployment: Render + Neon + Cloudinary"
git push
```

---

## 5. Step 1 - Create the free accounts and collect the keys

Make a text file on your computer (NOT in the project folder) and paste each value in as you go.
**Do not reuse the old passwords/keys from your IDE - make new ones.**

### 5.1 Neon (database)
1. Go to **neon.com** -> Sign up (GitHub or Google). No card.
2. **Create project** -> name `mibyll` -> region **AWS Asia Pacific (Singapore)**.
3. On the project dashboard click **Connect**. **Switch OFF "Connection pooling"** (you want the direct address).
4. You will see something like
   `postgresql://neondb_owner:PASSWORD@ep-cool-name-123456.ap-southeast-1.aws.neon.tech/neondb?sslmode=require`
   Write down:
   - `DB_HOST` = `ep-cool-name-123456.ap-southeast-1.aws.neon.tech` (if it contains `-pooler`, delete that word)
   - `DB_NAME` = `neondb`
   - `SPRING_DATASOURCE_USERNAME` = `neondb_owner`
   - `SPRING_DATASOURCE_PASSWORD` = the password (click the eye icon to reveal)

### 5.2 Cloudinary (images and videos)
1. **cloudinary.com** -> Sign up free (no card).
2. Open the dashboard -> **API Keys** (or "Programmable Media" -> Dashboard). Write down
   `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`.

### 5.3 Cloudflare Turnstile (captcha)
1. **dash.cloudflare.com** -> create a free account -> left menu **Turnstile** -> **Add widget**.
2. Name `mibyll`. Hostnames: add `mibyll-web.onrender.com` (and `localhost` for testing). Mode: **Managed**.
3. Write down the **Site key** (public) = `VITE_TURNSTILE_SITE_KEY` and the **Secret key** = `CLOUDFLARE_TURNSTILE_SECRET_KEY`.
4. If your final website address turns out different (Render sometimes adds letters), come back and edit the hostnames.

### 5.4 Google login
1. **console.cloud.google.com** -> create a project `mibyll`.
2. **APIs & Services -> OAuth consent screen**: user type **External**, fill app name + your email, save. Then click **Publish app**
   (otherwise only 100 "test users" can log in).
3. **Credentials -> Create credentials -> OAuth client ID -> Web application**.
4. **Authorized redirect URIs** - add **both**:
   - `https://mibyll-backend.onrender.com/login/oauth2/code/google`
   - `http://localhost:8080/login/oauth2/code/google` (for testing on your computer)
   Note this is the **backend** address, not the website address.
5. Copy `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`.

### 5.5 Resend (email)
1. **resend.com** -> sign up -> **API Keys** -> create -> copy `RESEND_API_KEY`.
2. Without your own domain you can only send **to the email you signed up with**. That is why `render.yaml` sets
   `RESEND_TEST_MODE=true` and `RESEND_FROM_EMAIL=onboarding@resend.dev`. Set `RESEND_TEST_RECIPIENT` to your sign-up email.
   (After you buy a domain: Section 10.)

---

## 6. Step 2 - Deploy on Render

1. Sign up at **render.com** (GitHub login, no card needed for free services).
2. If you already created services named `mibyll`, `mibyll-backend` or `mibyll-db` earlier: **delete them**
   (Dashboard -> service -> Settings -> bottom "Delete"). The old Render Postgres would be deleted by Render after 30 days anyway.
   If it holds data you need, export it first (Section 13).
3. **New + -> Blueprint** -> pick your GitHub repo -> **Blueprint Path: `render.yaml`**.
4. Render lists two services: `mibyll-web` and `mibyll-backend`. It asks you for the secret values. Fill them from your notes:

| Render asks for | Put |
|---|---|
| `VITE_TURNSTILE_SITE_KEY` | Turnstile **site** key |
| `DB_HOST`, `DB_NAME` | from Neon |
| `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | from Neon |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | your **admin login** (password 12+ characters, unique) |
| `APP_FRONTEND_URL`, `APP_CORS_ALLOWED_ORIGINS` | `https://mibyll-web.onrender.com` (no `/` at the end, no spaces) |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | from Google |
| `CLOUDFLARE_TURNSTILE_SECRET_KEY` | Turnstile **secret** key |
| `CLOUDINARY_*` (3 values) | from Cloudinary |
| `RESEND_API_KEY`, `RESEND_TEST_RECIPIENT` | from Resend / your email |

5. Click **Apply**. The first backend build takes **5-15 minutes** (Maven downloads everything). Watch **Logs**.
6. Success looks like these lines in the backend log:
   - `File storage mode: Cloudinary (your-cloud-name)`
   - `Started OnlineShopApplication ...`
7. Open the two addresses Render shows. They may have extra letters (e.g. `mibyll-web-x7k2.onrender.com`).
   **If an address differs from what you typed:** fix `APP_FRONTEND_URL` / `APP_CORS_ALLOWED_ORIGINS` (backend -> Environment),
   `VITE_API_URL` (web -> Environment, then **Manual deploy**), the Google redirect URI and the Turnstile hostname - they must all match exactly.

## 7. Step 3 - Test checklist (do all of these)

- [ ] `https://<backend>/api/ping` shows `ok` (may take ~1 minute the first time)
- [ ] Website opens, products/categories load (empty at first - the new database is empty)
- [ ] Captcha appears on the login page
- [ ] Log in with `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` -> admin panel opens
- [ ] In admin: create a category and a product **with an image**. Image shows after saving and **still shows after you restart the backend** (Render -> Manual deploy -> Restart)
- [ ] Register a normal customer, add to cart, place an order
- [ ] "Continue with Google" works and returns you to the website logged in
- [ ] Order email arrives in **your** inbox (test mode)
- [ ] Rate-limit check: on mobile data, fail a login 11 times -> you get "Too many attempts". Then on Wi-Fi (different network) you can still try.
      If the other network is blocked too, Render is not passing visitor IPs the way I expect - tell me.

## 8. After deployment: first-time housekeeping
- Change `SPRING_JPA_HIBERNATE_DDL_AUTO` only if you later add database migrations (Flyway). Leave `update` for now.
- Add your products in the admin panel (your old local data is not copied to Neon).
- Bookmark Render's **Logs** tab: it is where every problem shows up first.

## 9. Keep the backend awake for free (optional)

Without this, the first visitor after 15 idle minutes waits about a minute.

1. Create a free account at **uptimerobot.com** (check its current free limits).
2. **Add New Monitor** -> type **HTTP(s)** -> URL `https://mibyll-backend.onrender.com/api/ping` -> interval **5 minutes**.

Why this is safe for your quotas: `/api/ping` never touches the database, so Neon can still sleep. The static website
does not use Render's instance hours, so the backend alone uses about 744 of the ~750 free hours per month.
Caveat: Render may change its free-tier rules; it can also restart free services occasionally.

---

## 10. Moving to your own domain later (nothing is lost)

Your data lives in Neon and Cloudinary, which do **not** change. You only update addresses.

1. **Buy a domain** (e.g. `mibyll.com`) at any registrar.
2. **Website:** Render -> `mibyll-web` -> Settings -> **Custom Domains** -> add `mibyll.com` and `www.mibyll.com`.
   Render shows the exact DNS records to create at your registrar. HTTPS certificates are automatic.
3. **Backend:** Render -> `mibyll-backend` -> Settings -> Custom Domains -> add `api.mibyll.com` and create the DNS record Render shows.
4. Update these (this is the whole checklist):

| Where | Change |
|---|---|
| Render `mibyll-web` -> Environment | `VITE_API_URL` = `https://api.mibyll.com/api`, then **Manual deploy** |
| `render.yaml` (and Render -> web -> Headers) | in the CSP `connect-src`, add `https://api.mibyll.com` |
| Render `mibyll-backend` -> Environment | `APP_FRONTEND_URL` = `https://mibyll.com`; `APP_CORS_ALLOWED_ORIGINS` = `https://mibyll.com,https://www.mibyll.com` |
| Google Cloud Console | add redirect URI `https://api.mibyll.com/login/oauth2/code/google` |
| Cloudflare Turnstile | add hostnames `mibyll.com` and `www.mibyll.com` |
| Resend | **Domains -> Add domain**, create the DNS records it shows, wait for "Verified" |
| Render backend env | `RESEND_FROM_EMAIL` = `orders@mibyll.com`, `RESEND_TEST_MODE` = `false` |

5. Test again with the Section 7 checklist. Keep the old `onrender.com` address in the Google and CORS lists for a day, then remove it.

---

## 11. Security - do these before you tell anyone the website exists
- **Rotate secrets.** Your old JWT secret, Google secret, Resend key and DB password were stored in `.idea/workspace.xml` and sent around in zip files.
  Create new ones (`APP_JWT_SECRET` is generated for you by Render).
- Admin password: long and unique. Don't reuse it anywhere.
- Never put keys in code, `render.yaml` or Git - only in Render's Environment tab.
- Delete `OnlineShopDB/` (old MySQL data and TLS keys) from your computer's project folder and any shared zips.
- Known open items from my earlier reviews that I did not change here: any logged-in customer can upload files (10 MB image limit now enforced by Cloudinary mode),
  sub-admins can see customer data, and `/admin/audit?size=` has no cap. Ask me when you want these fixed.

## 12. Troubleshooting

| What you see | Likely cause -> fix |
|---|---|
| Browser console: **"blocked by CORS policy"** | `APP_CORS_ALLOWED_ORIGINS` must equal the website address exactly (https, no `/` at the end, no spaces). Redeploy backend. Also happens while the backend is asleep: wait a minute and retry. |
| Login says **"Please complete the security check"** | `VITE_TURNSTILE_SITE_KEY` missing or wrong -> set it on `mibyll-web` and **Manual deploy** (it is baked in at build time). Also check the Turnstile hostname list. |
| Login says captcha failed | Secret key in the backend does not match the site key's widget. |
| Backend log: **`Could not resolve placeholder 'X'`** | You forgot environment variable `X` on `mibyll-backend`. |
| Log: **`password authentication failed`** | Wrong Neon username/password. |
| Log: **`UnknownHostException` / connection refused** | `DB_HOST` is wrong: only the host name, no `postgresql://`, no port, no `-pooler`. |
| Log: **`relation "..." does not exist`** | `SPRING_JPA_HIBERNATE_DDL_AUTO` must be `update`. |
| Backend keeps restarting / "out of memory" | 512 MB is tight. Redeploy; if it persists, upgrade the backend to Starter. |
| Google: **`redirect_uri_mismatch`** | Add exactly the URL shown in that error to Google Console (backend address + `/login/oauth2/code/google`). |
| Google works but says **email already registered** | That email already has a password account. By design you must use the password. |
| Images do not show after upload | Cloudinary values missing (log says `local disk`), or file > 10 MB (image) / 100 MB (video). |
| Everybody gets **"Too many attempts"** | Visitor IPs are not detected correctly (see Section 7 rate-limit check) - tell me the result. |
| First page takes 30-90 seconds | Backend was asleep. Use Section 9. |
| Order emails do not arrive | Test mode sends only to `RESEND_TEST_RECIPIENT`. Real customers need a verified domain (Section 10). Also check the Resend dashboard logs. |
| White page on the website | Open browser console (F12). Usually wrong `VITE_API_URL` or a missing/blocked script (CSP). |
| Render **build fails** at the Maven step | Copy the red error lines and send them to me. This project was upgraded to Spring Boot 4.2 and I could not compile it offline. |

## 13. Backups
Neon free keeps only a short history. Before big changes, back up from your computer
(install PostgreSQL client tools, then):
```bash
pg_dump "postgresql://USER:PASSWORD@HOST/neondb?sslmode=require" > backup.sql
```
Cloudinary keeps your images; export your product list through a database backup like above.

## 14. When you outgrow free
1. Render backend -> **Starter** (no sleeping, ~$7/month) - first upgrade to make.
2. Neon -> **Launch** (pay for what you use).
3. Cloudinary -> paid plan when credits run out.
Everything else stays the same - you only change plans, not code.
4. 