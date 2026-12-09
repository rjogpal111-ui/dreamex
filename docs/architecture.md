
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

**Phase 4 — User registration and authentication: done.**

- `users` table (Flyway V2): unique email and username, BCrypt password hash.
- `POST /api/auth/register` and `POST /api/auth/login` return a JWT access token plus the user.
- `GET /api/users/me` returns the logged-in user; it needs `Authorization: Bearer <token>`.
- Every API is locked by default except health, auth and the API docs. Missing or bad token → 401 JSON.
- Token secret comes from `JWT_SECRET`; token lifetime from `JWT_EXPIRATION_MINUTES` (default 24 hours).

**Phase 3 — Flutter app: started.** Login, sign-up and home screens in `mobile/`; GitHub Actions builds an APK.

**Deployed:** backend on Render (free), database on TiDB Cloud Starter (see `docs/deploy.md`).

**Phase 5 — Profiles: done.**

- `users` gets `bio` and `avatar_url` (Flyway V3).
- `PATCH /api/users/me` edits display name, bio and photo link; `GET /api/users/{username}` is the public profile (no email);
  `GET /api/users/search?q=` finds up to 20 people by the start of their username or display name.
- App: Home, Search and Profile tabs, edit-profile screen, other people's profiles.
- Photo uploads come with Phase 6 (file storage).

**Phase 6 — Video upload and storage: done.**

- Storage: Cloudinary (free plan). Set `CLOUDINARY_URL` (cloudinary://KEY:SECRET@CLOUD) on the server.
- `POST /api/uploads/ticket?type=video|avatar` returns a signed, one-time upload ticket for one file name in the user's own folder.
- The app uploads straight to Cloudinary, then calls `POST /api/videos` (or `PUT /api/users/me/avatar`). The server checks
  the file name belongs to that user's ticket.
- `videos` table (Flyway V4). `GET /api/videos` (newest), `GET /api/videos/{id}`, `GET /api/users/{username}/videos`.
- App: + button to post a video with caption and progress bar, tap profile photo to change it, video thumbnail grids.

**Phase 7 — Video feed and playback: done.**

- App Home tab: full-screen vertical swipe feed of the newest videos (autoplay, loop, tap to pause, pull to refresh,
  loads more near the end, pauses on other tabs or when the app is in the background).
- Profile thumbnails open a full-screen player. Authors can delete their own videos.
- `DELETE /api/videos/{id}` (author only, 403 otherwise) also removes the file from Cloudinary.

**Phase 8 — Likes, comments and following: done.**

- Flyway V5: `video_likes`, `comments`, `follows` (deleting a video or user removes its likes, comments and follows).
- `PUT/DELETE /api/videos/{id}/like`; `GET/POST /api/videos/{id}/comments`; `DELETE /api/comments/{id}`
  (comment writer or video owner); `PUT/DELETE /api/users/{username}/follow`; `GET /api/videos/following`.
- Videos carry `likeCount`, `commentCount`, `likedByMe` (counted with grouped queries, not one per video).
- `GET /api/users/{username}` now includes follower, following and video counts, `followedByMe` and `me`.
- App: heart and comment buttons on videos, comments sheet, Follow button and counts on profiles,
  For you / Following switch on Home.

**Phase 9 — Notifications and messaging: done (in-app).**

- Flyway V6: `notifications` and `messages`.
- Likes (once per person per video), comments and follows (once per person) create notifications for the owner.
- `GET /api/inbox/unread` (badge numbers), `GET /api/notifications`, `POST /api/notifications/read-all`.
- `GET /api/messages` (conversation list), `GET/POST /api/messages/{username}` (chat; opening it marks messages read).
- App: Inbox tab with badge (checked every 30 s), Activity and Messages lists, chat screen (checks every 5 s),
  Message button on profiles.
- Phone push notifications (Firebase) are not set up yet.

**Phase 10 — Safety, security and polish: done (part 1).**

- Flyway V7: `blocks`, `reports`.
- Block (`PUT/DELETE /api/users/{username}/block`): hides the person's videos from your feed and their comments,
  removes follows both ways, and stops messages and follows both ways. Report a video or person (`POST /api/reports`).
- `POST /api/users/me/password` (change password), `POST /api/users/me/delete` (delete account and all its data,
  confirmed by password; also removes video files).
- Login is limited to 10 tries per 5 minutes and sign-up to 5 per hour per network address (HTTP 429).
- Spring's built-in test user is switched off.
- App: Settings (change password, log out, delete account), Block/Report menu on profiles, Report button on videos,
  app icon.

**Phone pop-up notifications and forgot password: done.**

- Flyway V8: `device_tokens`, `password_resets`.
- Push: the app registers its Firebase token (`PUT /api/devices`, removed on logout). Likes, comments, follows and
  messages pop up on the other person's phone through Firebase Cloud Messaging (HTTP v1), sent in the background.
  Needs `FIREBASE_SERVICE_ACCOUNT` on the server and `mobile/android-config/google-services.json` in the repo.
- Forgot password: `POST /api/auth/forgot-password` emails a 6-digit code (15 minutes, 5 tries, stored hashed);
  `POST /api/auth/reset-password` sets the new password. Email goes through Brevo's web API because Render's free plan
  blocks SMTP. Needs `BREVO_API_KEY` and `MAIL_FROM` (a sender verified in Brevo).

**Play Store release: done.** Signed bundle workflow, privacy policy, listing text and store graphics.

**Report review and email confirmation: done.**

- Flyway V9: report `status` (OPEN, RESOLVED, DISMISSED), `action`, `resolved_by`, `resolved_at`; users get
  `banned_at` and `email_verified` (people who signed up earlier count as confirmed); `email_verifications`.
- Moderators are the accounts listed in `ADMIN_EMAILS` (comma-separated, email must be confirmed).
  `GET /api/admin/reports?status=open|closed&page=`, `GET /api/admin/reports/count`,
  `POST /api/admin/reports/{id}/dismiss | remove-video | ban-user`, `POST /api/admin/users/{username}/unban`.
  Everyone else gets 403. Removing a video or banning a person closes every open report about it.
- Banned people cannot log in, their old token stops working (401 "suspended"), and their profile, videos and
  search results are hidden.
- Sign-up emails a 6-digit code (24 hours, 5 tries, one resend a minute). Until it is typed in
  (`POST /api/users/me/verify-email`, resend at `/api/users/me/verify-email/resend`), the account can look around
  but not post, comment, like, follow, message or report (403). A password reset by email also confirms the email.
  Only switched on when Brevo email is set up; `REQUIRE_EMAIL_VERIFICATION=false` turns it off.
- App: confirm-email screen after sign-up, "Review reports" in Settings for moderators (Open and Closed tabs,
  watch the video, Dismiss, Remove video, Ban user, Unban), and the login screen says why you were logged out.

**View counts and ranked "For you" feed: done.**

- Flyway V10: `videos.view_count`, `videos.score`, `video_views` (last time each person watched each video).
- `POST /api/videos/{id}/view`: the app calls it after 2 seconds of playback. Your own videos don't count, and the
  same person counts once per 6 hours, so loops and replays don't inflate the number. Videos carry `viewCount`.
- `GET /api/videos` is now ranked (`sort=top`, the default); `sort=new` still gives newest first.
  Score = (1 + 3·likes + 4·comments + 0.2·views) / (hours old + 2)^1.5, so engagement pushes a video up and age
  pulls it down. Scores are refreshed every 10 minutes (`FEED_RANK_EVERY_MS`) and stored on the video, so the feed
  is one sorted query. Videos older than 30 days get score 0 and come after everything newer.
- App: view count under the author name on each video and on profile grid thumbnails; the feed skips a video it
  already showed if the ranking shifts while you scroll.
