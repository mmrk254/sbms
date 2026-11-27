# SBMS backend and database setup

SBMS uses its own PostgreSQL database. The existing Jipos database is separate and must not be used for SBMS.

## Local development

1. Copy `.env.example` to `.env` in this folder.
2. Create an empty local database named `sbms_db` in PostgreSQL. Do not run schema scripts against Jipos.
3. Set `SBMS_DB_USERNAME` and `SBMS_DB_PASSWORD` to the local PostgreSQL role.
4. Generate a JWT signing key in PowerShell and put the result in `SBMS_AUTH_JWT_SECRET`:

   ```powershell
   [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
   ```

5. Start the backend from this folder with `./gradlew bootRun` on Unix-like shells or `./gradlew.bat bootRun` in PowerShell.

The first backend start applies Hibernate's current entity mappings to the new database (`SBMS_DDL_MODE=update`). Before a public production launch, replace that automatic schema management with reviewed, versioned migrations.

## Neon PostgreSQL

- Keep the PostgreSQL database named `sbms_db` inside the dedicated SBMS Neon project.
- In Neon Connect, copy the pooled connection host, database, role, and password into the backend host's secret environment variables.
- Use the JDBC form `jdbc:postgresql://<pooled-host>:5432/sbms_db?sslmode=require` for `SBMS_DATABASE_URL`.
- Set `SBMS_DDL_MODE=update` for the first demo deployment, then migrate to versioned migrations before production.
- Never commit `.env`, post credentials into chat, or include them in Android configuration.

## Backend demo deployment

`Dockerfile` packages the Spring Boot service for a container host. Koyeb supports GitHub and Dockerfile based services. For a free demo instance, choose Frankfurt to stay close to the Neon database, expose port `8080`, and configure a health check at `/api/auth/health`.

Set these environment variables as secrets in the host dashboard:

| Variable | Value |
| --- | --- |
| `SBMS_DATABASE_URL` | Neon pooled JDBC URL with `sslmode=require` |
| `SBMS_DB_USERNAME` | Neon role from Connect |
| `SBMS_DB_PASSWORD` | Neon role password |
| `SBMS_AUTH_JWT_SECRET` | A fresh random Base64 key of at least 32 bytes |
| `SBMS_DDL_MODE` | `update` for the demo database |
| `SBMS_CORS_ALLOWED_ORIGINS` | Exact ERP and web origins, comma-separated; no wildcard |
| `MPESA_CALLBACK_BASE_URL` | Public HTTPS backend URL, after deployment |
| `SBMS_GOOGLE_CLIENT_ID` | Google Web OAuth client ID once configured |

Free demo services may scale to zero and can take time to wake after inactivity. Treat that as a demonstration limitation, not production availability. Review the host's current resource limits before relying on a free instance.

## Android demo build

Set `SBMS_API_BASE_URL` to the deployed HTTPS backend URL with a trailing slash when building the app. For example, use a Gradle property or environment variable. The default `http://10.0.2.2:8080/` is for the Android emulator only and will not work on a real phone or a release build.

Set `SBMS_GOOGLE_CLIENT_ID` to the Google Web OAuth client ID when available. Do not put a Google client secret or database password in the Android app.

## Google sign-in

- Create an Android OAuth client for package `com.example.sbms` and debug SHA-1 `65:E5:B4:22:6D:B8:DC:CC:B5:6E:20:F4:C8:16:74:59:94:C0:97:4E`.
- Create a Web OAuth client in the same Google Cloud project. Configure that Web client ID as `SBMS_GOOGLE_CLIENT_ID` on the backend and as the Gradle property for the app.
- Existing owners must register with an email address matching their Google account before Google sign-in can link to that SBMS account.
- The backend accepts verified Gmail or Google Workspace identities and verifies Google's token signature, issuer, expiry, and audience.

## Remaining launch work

The chatbot provider and API key remain intentionally unconfigured until the final integration phase. Production readiness still needs schema migrations, durable media storage, refresh/revocation for access tokens, rate limiting, payment callback verification, monitoring, backups, a custom domain, and device/build testing.
