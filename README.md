# Employment Platform

An app for employment agencies to publish jobs, review applications, match candidates to openings, and track referrals and hiring outcomes.

The backend uses Spring Boot, Java 21, and PostgreSQL. The Astro frontend includes the public landing page and the authenticated administration workspace.

[Module documentation](docs/modules/README.md) · [Frontend API](docs/frontend-api.md) · [Changelog](CHANGELOG.md)

## Run locally with Docker Compose

Run `docker compose up --build -d` from the repository root and open
<http://localhost:3000>. The frontend proxies API requests to Spring Boot.
Liquibase prepares the PostgreSQL database on startup. Check startup progress
with `docker compose logs -f backend`.

On first startup with an empty account table, Compose creates a local test
administrator. Sign in at <http://localhost:3000/login> with username
`admin` and password `admin`. Existing accounts keep their credentials.
These shared credentials are for local testing only.

Run `docker compose down` to stop the stack. The named volume preserves accounts
and application data. After changing source files, run
`docker compose up --build -d` again.

## Local configuration and email

Compose reads the root `.env` automatically. For a new setup, copy the
[blank environment template](.env.example) to `.env` and restrict it to your
user with `chmod 600 .env`. Blank fields use the local defaults in
[compose.yaml](compose.yaml). Keep credentials in the Git-ignored `.env`.
The example leaves outbound mail disabled. With SMTP credentials and
`APP_MAIL_FROM` configured, the app sends real email to the addresses entered.
Use controlled test addresses. Apply changes with `docker compose up -d backend`.
Avoid sharing raw `docker compose config` output because it includes secrets.

SMTP handles outgoing mail only. Inbound replies need a separate provider
connection. Links use `APP_PUBLIC_BASE_URL`. Localhost links work only on
the machine running the app. See the [follow-up plan](docs/recruitment-platform-follow-up.md)
for live delivery checks. The local Compose defaults include a test admin
and insecure HTTP cookies and must be changed before deployment.
