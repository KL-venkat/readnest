# Architecture

Readnest is a React SPA backed by a Spring Boot REST API and PostgreSQL. The frontend talks to the API over JSON using bearer JWTs and `Accept-Language`; Flyway applies schema changes at startup. Production uses a Render service, Neon PostgreSQL over SSL, and a Vercel static deployment. Local development uses Docker Compose and profile-scoped file storage.

The backend is organized by domain: authentication and users, languages, books and editions, student reading, teacher classes and reporting, quizzes and gamification, and admin tools. Works are language-neutral; editions hold translated metadata and page content. Stateless access tokens are paired with rotating refresh tokens, and API authorization is role-based with additional teacher class-ownership checks.

See the [README architecture diagram](../README.md#architecture) and [entity-relationship diagram](../README.md#data-model) for the current system and schema.
