# Deployment

Readnest deploys the Spring Boot API to Render, PostgreSQL to Neon, and the static React app to Vercel. Production covers are entered as externally hosted URLs; local file uploads are enabled only by the `dev` profile.

## 1. Create the Neon database

1. Create a Neon project and database in a region near the Render service.
2. Copy the direct PostgreSQL connection details and keep the password private.
3. Use a JDBC URL with credentials in the query string and SSL required:

   ```text
   jdbc:postgresql://<host>/<database>?user=<username>&password=<URL_ENCODED_PASSWORD>&sslmode=require
   ```

   URL-encode password characters such as `&`, `?`, `#`, and `%`. The production profile also requires `sslmode=require` through the PostgreSQL driver properties, so Flyway migrations and application queries use SSL.
4. Do not commit this URL or put it in Vercel. It belongs only in Render's backend environment.

## 2. Create and configure the Render service

1. Connect the GitHub repository to Render and create a Blueprint from `render.yaml`.
2. Set the prompted `DATABASE_URL` to the Neon JDBC URL from step 1.
3. Set `CORS_ALLOWED_ORIGINS` to the expected production Vercel origin (for example `https://readnest.vercel.app`, with no path or trailing slash). If you do not know the final Vercel domain yet, create the Vercel project first so its production origin is known.
4. Keep `SPRING_PROFILES_ACTIVE=prod`; Render generates `JWT_SECRET` from the Blueprint. If setting it yourself, use a unique secret such as the output of `openssl rand -hex 32`.
5. Keep `SEED_DEMO_DATA=false` unless you deliberately want mutable public demo accounts and classroom data. To enable them, set `SEED_DEMO_DATA=true` and set `READNEST_DEMO_USER_PASSWORD` to a strong, private 12–72 character password. Production demo data does not include an ADMIN account. Rotate or disable demo credentials if they become public.
6. Optionally set `GOOGLE_BOOKS_API_KEY`. The key is available to backend configuration but a Google Books integration is not currently implemented.
7. Deploy. Wait for Render's `/actuator/health` health check to report healthy.

The Render service exposes only the actuator health endpoint. Swagger/OpenAPI, environment details, and other actuator endpoints are disabled in production.

## 3. Deploy the frontend to Vercel

1. Import the same repository into Vercel and set **Root Directory** to `frontend`.
2. Use `npm run build` and `dist` as the build command and output directory (also configured in `frontend/vercel.json`).
3. Add `VITE_API_URL` with the full Render service origin, such as `https://readnest-api.onrender.com`, without a trailing slash.
4. Set `VITE_COVER_UPLOAD_ENABLED=false`. Add no database, JWT, or demo password secrets to Vercel.
5. Deploy. The rewrite in `frontend/vercel.json` sends client-side routes to `index.html`.

## 4. Set CORS and verify

1. Confirm the deployed Vercel origin matches `CORS_ALLOWED_ORIGINS` in Render; update the value if needed. For preview deployments, add only the exact trusted origins required, comma-separated.
2. Save the Render environment change and wait for its redeploy.
3. Open the Vercel URL, sign in, switch languages, and visit a nested route directly to confirm SPA routing.
4. Run the smoke test from a machine with `curl` and `jq`:

   ```sh
   BASE_URL=https://readnest-api.onrender.com \
   DEMO_STUDENT_EMAIL=student@readnest.test \
   DEMO_STUDENT_PASSWORD='the-seed-password' \
   ./scripts/smoke-test.sh
   ```

   The script checks health, authenticates the demo student, and verifies that the library returns a book. If demo seeding is disabled, use an existing student account and set its credentials for this one-off check.

## 5. Provision the first production administrator

Production demo seeding is off by default and intentionally does not create an ADMIN account. Public registration only creates STUDENT accounts, so an owner must bootstrap the first administrator once:

1. Register the intended owner email through the deployed frontend.
2. In the Neon SQL editor, verify the exact account, then promote only that account:

   ```sql
   BEGIN;
   UPDATE app_user
   SET role = 'ADMIN'
   WHERE email = 'owner@example.com'
     AND role = 'STUDENT';
   COMMIT;
   ```

3. Confirm the editor reports one updated row, then sign out and sign back in to receive a token with the new role. Replace the example email with the exact registered address.

This one-time database bootstrap bypasses the application audit log; record it in your deployment change log and restrict Neon console access. Do not run broad role updates or share database credentials.

## Troubleshooting

### Cold starts / “Waking up the server”

Some low-cost web instances sleep after inactivity. The frontend displays a localized wake-up message while its first API request waits and offers a retry if the request cannot connect. Allow the instance to start; check Render logs and `/actuator/health` if it does not recover.

### CORS errors

Set `CORS_ALLOWED_ORIGINS` to the exact browser origin, including `https://` and excluding URL paths and trailing slashes. Check that the Render service redeployed after the environment change. Never use `*` with authenticated requests.

### SSL or database connection errors

Check the Neon host, database name, user, and URL-encoded password. Keep `sslmode=require` in the JDBC URL; the production profile also enables it for Hikari connections, including Flyway. Confirm the Neon database is active and that outbound connections are allowed.

### Out of memory

The backend container sets a 256 MB maximum Java heap using `JAVA_TOOL_OPTIONS`, plus bounded metaspace and code cache. Use an instance with enough memory for the JVM's non-heap/native allocations; inspect Render memory and startup logs before increasing the heap. Do not set `-Xmx` above the instance's available memory.
