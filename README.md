# JobTrack

[![CI](https://github.com/paulocao89/jobtrack-api/actions/workflows/ci.yml/badge.svg)](https://github.com/paulocao89/jobtrack-api/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-2F5D8C)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-3B7D3A)
[![License: MIT](https://img.shields.io/badge/License-MIT-555)](LICENSE)

A full-stack job application tracker. Log every application, move it through the hiring pipeline, and see your response and interview rates update as you go.

Built with **Java 21, Spring Boot, Spring Security (JWT), Spring Data JPA, and PostgreSQL**, with a plain HTML/CSS/JavaScript front end served by the same app.

![JobTrack dashboard showing the pipeline bar, stage filters and the application list](docs/dashboard.png)

<sub>Screenshot uses sample data.</sub>

## Features

- **Pipeline overview**: a bar sized by how many applications sit in each stage, with your response rate and interview rate in plain language
- **One-click stage changes**: move an application from Applied to Interviewing to Offer right from the list
- **Search, filter, sort, and pagination** by company, stage, date applied, or name
- **Accounts with JWT authentication**: passwords hashed with BCrypt, and every user sees only their own data
- **Accessible by design**: keyboard navigable, screen-reader labels, visible focus, color never used as the only signal, checked with axe-core
- **Works on phones**: the table turns into stacked cards on small screens
- **REST API with Swagger docs** for anyone who wants to build their own client

<p>
  <img src="docs/sign-in.png" alt="Sign-in page" width="64%">
  &nbsp;
  <img src="docs/mobile.png" alt="JobTrack on a phone" width="24%">
</p>

## Run it locally

You need **Java 21**. The easiest way is [IntelliJ IDEA](https://www.jetbrains.com/idea/) (free), which includes Maven and can download Java for you.

**IntelliJ**

1. **File → Open** the project folder and let it load the Maven project
2. If asked for a JDK, choose **Download JDK → 21 → Eclipse Temurin**
3. Open `src/main/java/com/paulocao/jobtrack/JobTrackApplication.java` and click ▶ next to `main`
4. Go to **http://localhost:8080**, create an account, and add your first application

**Command line** (needs Maven installed)

```bash
mvn spring-boot:run
```

**Docker** (runs the app with a real PostgreSQL database, no Java needed)

```bash
docker compose up --build
```

By default the app uses an in-memory H2 database, so data resets when it restarts. The Docker setup keeps data in a PostgreSQL volume.

### Deploying

The secrets in this repo (`application.yml`, `docker-compose.yml`) are placeholders for local development. For a real deployment:

1. Run with `SPRING_PROFILES_ACTIVE=postgres,prod`
2. Set `JWT_SECRET` to a random string of at least 32 characters, for example from `openssl rand -base64 48`
3. Set `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` for your database

With the `prod` profile on, the app refuses to start if `JWT_SECRET` is still a placeholder, so an insecure setup can't go live by accident.

## How it's built

```mermaid
flowchart LR
    UI["Web UI<br/>HTML, CSS, JS"] -- "fetch + JWT" --> SEC
    subgraph Spring Boot app
        SEC["Spring Security<br/>validates the JWT"] --> C["Controllers<br/>REST endpoints"]
        C --> S["Services<br/>business rules, transactions"]
        S --> R["Repositories<br/>Spring Data JPA"]
    end
    R --> DB[("PostgreSQL / H2")]
```

| Layer | What lives there |
|---|---|
| `security/` | Security filter chain, JWT signing and verification, BCrypt password hashing |
| `auth/` | Register and login endpoints |
| `application/` | The job application entity, repository, query specifications, service, and controller |
| `common/` | Error handling (RFC 9457 `ProblemDetail`), paging wrapper |
| `resources/static/` | The web interface |

### Design decisions

- **Stateless JWT auth.** No server sessions, so any instance can serve any request. The token's subject identifies the user on every call.
- **404 instead of 403 for other users' data.** The API never confirms that an ID exists for someone else.
- **DTOs separate from entities.** Internal fields (like password hashes) can never leak through the API, and the database can change without breaking clients.
- **JPA Specifications for filters.** Status and company filters combine into one query instead of a separate query for every combination.
- **Consistent errors.** Validation failures return field-level messages, which the UI shows next to the right input.
- **Fails fast on insecure config.** In production mode the app won't start with a placeholder signing secret.
- **No front-end framework.** The UI is about 700 lines of plain JavaScript with no build step, and user text is always inserted with `textContent` to prevent XSS.

## API

Interactive docs are at **http://localhost:8080/swagger-ui.html** while the app is running.

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/register` | Create an account, returns a JWT |
| POST | `/api/auth/login` | Log in, returns a JWT |
| GET | `/api/applications` | List your applications (`status`, `company`, `page`, `size`, `sort`) |
| GET | `/api/applications/{id}` | Get one application |
| POST | `/api/applications` | Add an application |
| PUT | `/api/applications/{id}` | Update an application |
| PATCH | `/api/applications/{id}/status` | Move it to a new stage |
| DELETE | `/api/applications/{id}` | Delete an application |
| GET | `/api/applications/stats` | Counts per stage, response rate, interview rate |

Stages: `WISHLIST`, `APPLIED`, `ONLINE_ASSESSMENT`, `INTERVIEWING`, `OFFER`, `REJECTED`, `WITHDRAWN`.

## Tests

```bash
mvn test
```

- **Unit tests** (JUnit 5, Mockito) cover the service rules and the stats math
- **Integration tests** (MockMvc) run the whole app: sign-up, CRUD, filtering, stats, validation errors, and making sure one user can't see another's data

GitHub Actions runs the full suite on every push.

## Roadmap

- Interview rounds per application (date, type, notes)
- Database migrations with Flyway
- Integration tests against real PostgreSQL with Testcontainers
- Deployment to Azure

## Author

**Paulo Cao**, Computer Engineering, Florida International University
[GitHub](https://github.com/paulocao89)

## License

[MIT](LICENSE)
