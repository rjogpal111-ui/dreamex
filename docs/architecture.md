
# Dreamex – Project Architecture

## 1. Project Overview

Dreamex is a cross-platform social media and video-sharing application for Android and iOS.

The goal is to build a platform where users can:
- Create accounts and log in.
- Build personal profiles.
- Upload and share videos.
- Watch and discover videos.
- Follow other users.
- Like and comment on videos.
- Interact with a personalized video feed.

## 2. Technology Stack

### Mobile Application
- Flutter
- Dart
- Android and iOS support

### Backend
- Java 21
- Spring Boot 3
- REST APIs
- JWT authentication

### Database
- MySQL 8

### Video Infrastructure
- Object storage
- CDN delivery
- Video processing
- Adaptive video streaming

## 3. Repository Structure

```text
dreamex/
├── backend/
├── mobile/
├── docs/
│   └── architecture.md
├── docker-compose.yml
├── .env.example
└── README.md
```

## 4. Development Phases

1. Project foundation and configuration.
2. Backend API development.
3. Flutter application development.
4. User registration and authentication.
5. User profiles.
6. Video upload and storage.
7. Video feed and playback.
8. Likes, comments and following.
9. Notifications and messaging.
10. Testing, security and deployment.

## 5. Current Development Status

**Phase 1 — Project foundation and configuration: done.**

- Spring Boot 3.4 backend on Java 21 (`backend/`).
- Configuration in `backend/src/main/resources/application.yml`, driven by environment variables.
- MySQL 8 wired through Spring Data JPA; schema managed by Flyway (`db/migration`).
- `GET /api/health` and `GET /actuator/health` endpoints.
- CORS for `/api/**`, origins set by `CORS_ALLOWED_ORIGINS`.
- Tests run against in-memory H2 (MySQL mode), so no database is needed for `mvn test`.
- `docker-compose.yml` runs MySQL and the backend together; settings come from `.env` (see `.env.example`).

**Phase 2 — Backend API foundation: done.**

- Every error returns one JSON shape (`ApiError`): `timestamp`, `status`, `error`, `message`, `path`, and `fieldErrors` for invalid input.
- `ResourceNotFoundException` → 404, `ConflictException` → 409, invalid input → 400, wrong method → 405, anything unexpected → 500 with no internal details.
- API guidebook (Swagger UI) at `/swagger-ui.html`, raw spec at `/v3/api-docs`.
- GitHub Actions runs `mvn verify` on every pull request and on `main`.

**Next: Phase 4 — User registration and authentication (JWT).** Phase 3 (Flutter app) starts once there are login APIs to call.

The `mobile/` Flutter app has not been created yet.
