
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

This document establishes the initial architecture.

The features listed above are planned. They are not yet implemented.
