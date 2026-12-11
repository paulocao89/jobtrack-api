# JobTrack API

A REST API for tracking job applications: log every application, move it through the hiring pipeline (applied → assessment → interviewing → offer), search and filter, and see your response and interview rates.

Built with **Java 21, Spring Boot 3, Spring Security (JWT), Spring Data JPA, PostgreSQL, Docker, and GitHub Actions**.

## Features

- **JWT authentication**: register and log in to get a token; every other endpoint requires it
- **Per-user data isolation**: each user sees only their own applications (other users' records return 404)
- **Full CRUD** plus a `PATCH` endpoint to move an application to a new stage
- **Filtering, search, and pagination**: `?status=INTERVIEWING&company=ibm&page=0&size=10&sort=appliedDate,desc`
- **Stats endpoint**: counts per status, response rate, and interview rate
- **Validation and consistent errors**: bad input returns RFC 9457 `ProblemDetail` JSON with per-field messages
- **Interactive docs** with Swagger UI
- **Tests**: JUnit 5 + Mockito unit tests and MockMvc integration tests, run by CI on every push

## Endpoints

| Method | Path | What it does |
|---|---|---|
| POST | `/api/auth/register` | Create an account, returns a JWT |
| POST | `/api/auth/login` | Log in, returns a JWT |
| GET | `/api/applications` | List yours (filter by `status`, `company`; paginate) |
| GET | `/api/applications/{id}` | Get one |
| POST | `/api/applications` | Add one |
| PUT | `/api/applications/{id}` | Replace its details |
| PATCH | `/api/applications/{id}/status` | Move it to a new stage |
| DELETE | `/api/applications/{id}` | Delete it |
| GET | `/api/applications/stats` | Counts and rates |

Statuses: `WISHLIST`, `APPLIED`, `ONLINE_ASSESSMENT`, `INTERVIEWING`, `OFFER`, `REJECTED`, `WITHDRAWN`.

## Running it

You need **Java 21** and **Maven** (IntelliJ IDEA bundles Maven, so opening the project there is enough).

### Option A: quick start (in-memory H2 database, no setup)

```bash
mvn spring-boot:run
```

Then open **http://localhost:8080/swagger-ui.html**:

1. Call `POST /api/auth/register` with `{"username":"paulo","password":"supersecret123"}`
2. Copy the `token` from the response
3. Click **Authorize** (top right), paste the token, and try the other endpoints

Data resets every time the app restarts in this mode.

### Option B: with PostgreSQL in Docker

```bash
docker compose up --build
```

This starts PostgreSQL and the API together. Data is kept in a Docker volume between restarts.

### Run the tests

```bash
mvn test
```

## Project structure

```
src/main/java/com/paulocao/jobtrack/
├── JobTrackApplication.java      entry point
├── auth/                         register + login (controller, service, DTOs)
├── application/                  job applications (entity, repository, specs, service, controller, DTOs)
├── user/                         user entity + repository
├── security/                     Spring Security config, JWT encoder/decoder, token service
└── common/                       error handling, paging wrapper, clock
```

Each feature follows the same layers: **Controller** (HTTP) → **Service** (business rules, transactions) → **Repository** (database).

## Ideas for next steps

- Database migrations with Flyway instead of `ddl-auto`
- Interview rounds as a child entity (`Interview` with date, type, notes)
- Deploy to Azure App Service with Azure Database for PostgreSQL
- Testcontainers so integration tests run against real PostgreSQL
- Upgrade to Spring Boot 4
