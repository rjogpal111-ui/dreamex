# Deploying the Dreamex backend (free)

- **Database:** TiDB Cloud Starter (MySQL-compatible, free quota), region Singapore.
- **Server:** Render free web service from `render.yaml`, region Singapore.

Free-tier limits: the Render server sleeps after 15 minutes without traffic, and the first request after that takes about a minute.

## 1. Database (TiDB Cloud)
1. Sign up at https://tidbcloud.com (Google or GitHub login).
2. Create a **Starter** instance, **MySQL-compatible**, region **Singapore (ap-southeast-1)**.
3. Open it, tap **Connect**, choose **General** / **Java**, and tap **Generate password**. Copy the password; it is shown once.
4. Note the **Host** (like `gateway01.ap-southeast-1.prod.aws.tidbcloud.com`) and **User** (like `abc123.root`).

## 2. Server (Render)
1. Sign up at https://render.com with GitHub.
2. **New → Blueprint**, pick the `dreamex` repository. Render reads `render.yaml`.
3. Fill in:
   - `DB_URL`: `jdbc:mysql://HOST:4000/dreamex?createDatabaseIfNotExist=true&sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3` (replace `HOST`)
   - `DB_USERNAME`: the TiDB user
   - `DB_PASSWORD`: the TiDB password
   - `ADMIN_EMAILS`: your own account email (comma-separate several). These accounts see **Review reports** in
     the app's Settings. Leave empty and nobody can review reports.
   (`JWT_SECRET` is generated automatically.)

   New accounts must confirm their email with a 6-digit code once `BREVO_API_KEY` and `MAIL_FROM` are set.
   To turn that off, add `REQUIRE_EMAIL_VERIFICATION` = `false`.
4. **Apply**. The first build takes about 5–10 minutes.
5. Check `https://<your-service>.onrender.com/api/health` shows `"status":"UP"`.

## 3. Point the app at the server
Set the repository variable `API_BASE_URL` to the Render address (Settings → Secrets and variables → Actions → Variables),
then re-run **Mobile CI**. Or enter the address in the app with the gear icon on the login screen.
