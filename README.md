# dreamex
Social media and video streaming platform built with Flutter, Spring Boot, MySQL and AI.

See [docs/architecture.md](docs/architecture.md) for the plan and current status.

## Run everything with Docker

```bash
cp .env.example .env        # then edit the passwords
docker compose up --build
```

Check it is running: open http://localhost:8080/api/health

See every API and try it in your browser: http://localhost:8080/swagger-ui.html

## Run the backend on its own

Needs Java 21, Maven and a MySQL 8 database.

```bash
docker compose up -d mysql            # from the repo root, after creating .env; or use your own MySQL
cd backend
DB_USERNAME=dreamex DB_PASSWORD=<your .env password> mvn spring-boot:run
```

Database settings come from the `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` environment variables
(defaults: `localhost:3306/dreamex`, user `dreamex`, password `dreamex`).

## Tests

```bash
cd backend
mvn test
```

Tests use an in-memory H2 database, so MySQL does not need to be running.
