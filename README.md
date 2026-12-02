# Readnest

[![CI](https://github.com/OWNER/REPOSITORY/actions/workflows/ci.yml/badge.svg)](https://github.com/OWNER/REPOSITORY/actions/workflows/ci.yml)

Readnest is a multilingual classroom reading platform for students, teachers, and administrators. It combines an accessible digital library and reader with classroom assignments, quizzes, reading progress, and role-based reporting.

> **Portfolio links**
> - Screenshots: _Add screenshots here._
> - Live application: _Add the deployed Vercel URL here._
> - Demo video: _Add a short walkthrough URL here._
>
> Replace `OWNER/REPOSITORY` in the CI badge after publishing this repository to GitHub.

## Features

- Student registration and sign-in with access and rotating refresh tokens.
- Searchable, paginated book library with reading-level, genre, and language filters.
- Edition-aware reading, saved progress, reading sessions, audio narration, dictionary lookup, and assignment tracking.
- Teacher-owned classes, join codes, book assignments, student progress, reports, and CSV export.
- Translated quizzes with server-side grading, attempt history, streaks, badges, and opt-in class leaderboards.
- Admin tools for accounts, books, editions, pages, imports, language settings, and audit history.
- Responsive layouts, keyboard navigation, visible focus states, and Arabic RTL support.

## Technology

- **Frontend:** React 18, strict TypeScript, Vite, Tailwind CSS, React Router, TanStack Query, Axios, react-i18next, Vitest, and React Testing Library.
- **Backend:** Java 21, Spring Boot 3, Spring Security, Spring Data JPA, Spring JDBC, Spring Actuator, and Springdoc for local API exploration.
- **Data:** PostgreSQL and six Flyway migrations; HikariCP provides a small connection pool in production.
- **Delivery:** Docker Compose for local development; GitHub Actions for tests and image builds; Render, Neon, and Vercel deployment configuration.

## Architecture

```mermaid
flowchart LR
    Browser[Browser]
    UI[React SPA<br/>Vercel or local Nginx]
    API[Spring Boot REST API<br/>Render or local Docker]
    DB[(PostgreSQL<br/>Neon or local Compose)]
    Migrations[Flyway migrations]
    Media[Externally hosted cover and page media URLs]

    Browser --> UI
    UI -->|HTTPS JSON, JWT, Accept-Language| API
    API -->|JDBC with SSL in production| DB
    Migrations -->|Applied at startup| DB
    API -->|Stores and returns URLs| Media
```

The browser stores the selected language and reader preferences locally. Authentication state uses short-lived access tokens and rotating refresh tokens. Production cover images are referenced by URL; local file uploads exist only in the `dev` profile.

## Data model

The diagram shows all **28 distinct application tables** created by the current Flyway migrations. Quiz attempts keep question snapshots so later quiz edits do not rewrite submitted results.

```mermaid
erDiagram
    LANGUAGE {
        string code PK
        string direction
        boolean enabled
    }
    APP_USER {
        uuid id PK
        string email
        string role
        string preferred_language_code FK
    }
    REFRESH_TOKEN {
        uuid id PK
        uuid user_id FK
        string token_hash
    }
    BOOK {
        uuid id PK
    }
    BOOK_EDITION {
        uuid id PK
        uuid book_id FK
        string language_code FK
        string status
    }
    BOOK_PAGE {
        uuid id PK
        uuid edition_id FK
        int page_number
    }
    GENRE {
        uuid id PK
        string code
    }
    GENRE_TRANSLATION {
        uuid genre_id PK, FK
        string language_code PK, FK
    }
    BOOK_GENRE {
        uuid book_id PK, FK
        uuid genre_id PK, FK
    }
    SCHOOL_CLASS {
        uuid id PK
        uuid teacher_id FK
        string join_code
    }
    CLASS_MEMBERSHIP {
        uuid class_id PK, FK
        uuid student_id PK, FK
    }
    ASSIGNMENT {
        uuid id PK
        uuid class_id FK
        uuid teacher_id FK
        uuid edition_id FK
    }
    ASSIGNMENT_STUDENT {
        uuid assignment_id PK, FK
        uuid student_id PK, FK
    }
    READING_PROGRESS {
        uuid id PK
        uuid student_id FK
        uuid book_id FK
    }
    READING_SESSION {
        uuid id PK
        uuid student_id FK
        uuid edition_id FK
    }
    READING_ACTIVITY {
        uuid session_id PK, FK
        uuid student_id FK
        uuid book_id FK
    }
    DICTIONARY_ENTRY {
        uuid id PK
        string language_code FK
    }
    QUIZ {
        uuid id PK
        uuid book_id FK
    }
    QUIZ_QUESTION {
        uuid id PK
        uuid quiz_id FK
        string question_type
    }
    QUIZ_QUESTION_TRANSLATION {
        uuid question_id PK, FK
        string language_code PK, FK
    }
    QUIZ_ATTEMPT {
        uuid id PK
        uuid quiz_id FK
        uuid student_id FK
        uuid assignment_id FK
    }
    QUIZ_ATTEMPT_QUESTION {
        uuid attempt_id PK, FK
        uuid question_id PK
    }
    QUIZ_ATTEMPT_ANSWER {
        uuid attempt_id PK, FK
        uuid question_id PK, FK
    }
    BADGE {
        uuid id PK
        string code
    }
    BADGE_TRANSLATION {
        uuid badge_id PK, FK
        string language_code PK, FK
    }
    USER_BADGE {
        uuid id PK
        uuid user_id FK
        uuid badge_id FK
    }
    READING_STREAK {
        uuid user_id PK, FK
        int current_days
    }
    ADMIN_AUDIT_LOG {
        uuid id PK
        uuid actor_id FK
        string action
    }

    LANGUAGE ||--o{ APP_USER : preferred_language
    APP_USER ||--o{ REFRESH_TOKEN : owns
    BOOK ||--o{ BOOK_EDITION : has
    LANGUAGE ||--o{ BOOK_EDITION : edition_language
    BOOK_EDITION ||--o{ BOOK_PAGE : contains
    BOOK ||--o{ BOOK_GENRE : categorized_by
    GENRE ||--o{ BOOK_GENRE : classifies
    GENRE ||--o{ GENRE_TRANSLATION : translated_as
    LANGUAGE ||--o{ GENRE_TRANSLATION : translation_language
    APP_USER ||--o{ SCHOOL_CLASS : teaches
    SCHOOL_CLASS ||--o{ CLASS_MEMBERSHIP : includes
    APP_USER ||--o{ CLASS_MEMBERSHIP : joins
    SCHOOL_CLASS ||--o{ ASSIGNMENT : receives
    APP_USER ||--o{ ASSIGNMENT : assigns
    BOOK_EDITION ||--o{ ASSIGNMENT : assigned_edition
    ASSIGNMENT ||--o{ ASSIGNMENT_STUDENT : targets
    APP_USER ||--o{ ASSIGNMENT_STUDENT : selected_student
    APP_USER ||--o{ READING_PROGRESS : tracks
    BOOK ||--o{ READING_PROGRESS : progress_for
    APP_USER ||--o{ READING_SESSION : reads
    BOOK_EDITION ||--o{ READING_SESSION : session_edition
    READING_SESSION ||--o{ READING_ACTIVITY : daily_activity
    APP_USER ||--o{ READING_ACTIVITY : activity_for
    BOOK ||--o{ READING_ACTIVITY : activity_book
    LANGUAGE ||--o{ DICTIONARY_ENTRY : dictionary_language
    BOOK ||--o{ QUIZ : assessed_by
    QUIZ ||--o{ QUIZ_QUESTION : contains
    QUIZ_QUESTION ||--o{ QUIZ_QUESTION_TRANSLATION : translated_as
    LANGUAGE ||--o{ QUIZ_QUESTION_TRANSLATION : translation_language
    QUIZ ||--o{ QUIZ_ATTEMPT : attempted
    APP_USER ||--o{ QUIZ_ATTEMPT : takes
    ASSIGNMENT o|--o{ QUIZ_ATTEMPT : limits
    QUIZ_ATTEMPT ||--o{ QUIZ_ATTEMPT_QUESTION : snapshots
    QUIZ_ATTEMPT_QUESTION ||--o{ QUIZ_ATTEMPT_ANSWER : answered
    APP_USER ||--o{ USER_BADGE : earns
    BADGE ||--o{ USER_BADGE : awarded
    BADGE ||--o{ BADGE_TRANSLATION : translated_as
    LANGUAGE ||--o{ BADGE_TRANSLATION : translation_language
    APP_USER ||--o| READING_STREAK : streak
    APP_USER o|--o{ ADMIN_AUDIT_LOG : actor
```

## Multilingual design

- **UI localization:** English (`en`), Hindi (`hi`), Spanish (`es`), French (`fr`), Arabic (`ar`), and Tamil (`ta`) use lazy-loaded react-i18next namespaces.
- **RTL:** Arabic updates the document `lang` and `dir`; layouts use logical spacing/alignment utilities, and reader direction follows the selected book edition independently of the UI language.
- **Content localization:** Book works have separate language editions with their own title, description, license, attribution, pages, and media URLs. Quiz question options and explanations are translated separately. Quiz content falls back to English when needed.
- **Fonts:** Noto Sans font stylesheets are added after the initial page load with optional font display to avoid late-load layout shifts; the browser loads matching character subsets on demand. Atkinson Hyperlegible is available for the reader's dyslexia-friendly setting.

## API overview

The API is rooted at `/api`; send `Authorization: Bearer <access-token>` for protected endpoints and `Accept-Language` for localized responses. Local development exposes Swagger UI at `/swagger-ui.html` and the OpenAPI document at `/v3/api-docs`; both are disabled by the production profile.

| Area | Representative endpoints | Access |
|---|---|---|
| Authentication | `POST /api/auth/register`, `/login`, `/refresh`, `/logout`; `GET /api/auth/me` | Public or signed-in |
| Catalog | `GET /api/books`, `/api/books/{bookId}`, `/api/books/{bookId}/editions` | Signed-in roles |
| Student | `/api/student/home`, `/assignments`, `/reading-sessions`, `/quizzes`, `/badges` | STUDENT |
| Teacher | `/api/teacher/dashboard`, `/classes`, class reports, quiz results, progress CSV | TEACHER; class ownership enforced |
| Admin | `/api/admin/users`, `/books`, `/languages`, `/audit-log`, `/quizzes` | ADMIN |
| Health | `GET /actuator/health` | Public; status only |

## Security and production decisions

- Passwords use BCrypt; public registration can create STUDENT accounts only. Access tokens are signed JWTs and refresh tokens are rotated and stored as hashes.
- Server-side role checks protect every API route; teacher services also verify class ownership. Leaderboards are opt-in and disclose first names only.
- Production CORS is an explicit origin allowlist. Production requires a secret `JWT_SECRET`, uses an SSL-required JDBC URL, and exposes only the health actuator endpoint without component details.
- Request logs contain method, path, status, and duration only—not request bodies, authorization headers, query strings, or credentials.
- Demo data is controlled by `SEED_DEMO_DATA`; it is off by default in production. When deliberately enabled in production, it does not create an ADMIN account. Local development may seed an admin account.
- Cover file uploads and local filesystem serving are `dev`-profile-only. Production catalog editions store externally hosted cover/page URLs.
- `.env` files and local uploads are ignored by Git. `.env.example` contains placeholders, not deployable secrets.

## Tests and CI

- Backend: JUnit/Spring integration tests run against PostgreSQL Testcontainers; the current suite runs 18 tests.
- Frontend: Vitest and React Testing Library currently run 18 tests; a localized-JSX lint check rejects hard-coded visible text.
- Lighthouse 13.6 on the local production SPA scored 100/100 for performance, accessibility, and best practices after removing font-induced layout shift.
- CI runs backend `mvn verify`, frontend lint/typecheck/tests/build, and Docker image build checks for both services. Maven and npm dependencies and Docker layers are cached.

Run the checks locally:

```sh
docker run --rm \
  -v "$PWD/backend:/workspace" \
  -v "$HOME/.m2:/root/.m2" \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -w /workspace \
  -e TESTCONTAINERS_RYUK_DISABLED=true \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  maven:3.9-eclipse-temurin-21 mvn -B verify

npm --prefix frontend ci
npm --prefix frontend run lint
npm --prefix frontend run typecheck
npm --prefix frontend test -- --run
npm --prefix frontend run build
```

The Maven container command is useful on macOS when a local Java 21 installation is unavailable; Testcontainers needs access to Docker.

## Run locally

Requirements: Docker with Compose, OpenSSL, and (for manual checks) a browser.

```sh
cp .env.example .env
openssl rand -hex 32
# Put the output in JWT_SECRET in .env.
# Set READNEST_DEMO_USER_PASSWORD to a local 12–72 character password.
# SEED_DEMO_DATA=true is the local .env.example default; set false to skip demo data.
docker compose up --build
```

- Frontend: <http://localhost:5173>
- Backend: <http://localhost:8080>
- Health: <http://localhost:8080/actuator/health>
- Local OpenAPI: <http://localhost:8080/swagger-ui.html>

The database and local upload data use named Docker volumes. Stop without deleting them using `docker compose down` (do not add `-v`). Direct Vite development is also available with `npm --prefix frontend run dev`; set `VITE_API_URL` to the backend origin.

## Deployment

See [DEPLOYMENT.md](./DEPLOYMENT.md) for step-by-step Neon, Render, Vercel, CORS, initial administrator provisioning, and smoke-test setup. The repository includes [render.yaml](./render.yaml), [frontend/vercel.json](./frontend/vercel.json), and [scripts/smoke-test.sh](./scripts/smoke-test.sh).

## Manual verification

1. In local development, sign in as `admin@readnest.test`, `teacher@readnest.test`, or `student@readnest.test` using the `READNEST_DEMO_USER_PASSWORD` you set in `.env`.
2. Switch to Arabic and verify the whole interface switches to RTL; open an Arabic book edition while the UI is in English and check that only the reader direction changes.
3. As a student, browse/search/filter books, read pages, switch editions, check progress, assignments, quizzes, streaks, and badges.
4. As a teacher, inspect the seeded classes, assign a book, and review student progress and reports. Try accessing a class owned by another teacher in the API tests.
5. As an admin, manage users/books/languages, preview CSV and JSON imports before replacing pages, and review the audit log.
6. In a production deployment, verify the Render health endpoint, direct Vercel nested routes, sign-in, and library access. Keep demo seeding off unless you intentionally publish the shared demo accounts.
7. With demo seeding off, register your owner account and bootstrap the first production ADMIN through the restricted Neon SQL procedure in [DEPLOYMENT.md](./DEPLOYMENT.md#5-provision-the-first-production-administrator).

For the deployed smoke test, follow the command in [DEPLOYMENT.md](./DEPLOYMENT.md).

## Known limitations

- The seeded library contains 8 original stories with English, Spanish, and French editions; enabled UI languages do not imply that every story has every edition.
- There is no cloud object-storage integration. Production covers and page illustrations/audio must use externally hosted URLs; local file upload is for development only.
- Page imports run synchronously. There is no background import-job service or Import Jobs page.
- `GOOGLE_BOOKS_API_KEY` is accepted as optional backend configuration, but Google Books lookup is not implemented.
- Quiz question types are single-answer multiple choice and true/false.
- Demo class data is mutable. Do not enable production demo seeding with a password that should be private or reused elsewhere.

## License and content attribution

This repository does not currently declare a license for the application source. The eight original stories seeded by the catalog migrations are licensed **CC0-1.0**. Each published edition records a license and source URL. When adding third-party text, images, or audio, confirm the right to distribute it, preserve the required attribution/license, and store the source URL on the edition or media record. Do not publish content with unknown rights.
