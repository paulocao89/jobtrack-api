# Contributing to JobTrack

Thanks for helping. JobTrack is built for students and job seekers, and contributions of every size are welcome, from fixing a typo to adding a feature.

## Ways to help

- **Report a bug:** [open an issue](../../issues/new/choose) with the steps to reproduce it
- **Suggest a feature:** open a feature request and describe the problem it solves
- **Improve the docs:** if something in the README or the self-hosting guide confused you, it'll confuse others
- **Write code:** pick an open issue, comment that you're working on it, and open a pull request

## Set up the project

You need **Java 21**. [IntelliJ IDEA](https://www.jetbrains.com/idea/) (free) includes Maven and can download Java for you.

```bash
git clone https://github.com/YOUR-USERNAME/jobtrack-api.git
cd jobtrack-api
mvn spring-boot:run      # or click ▶ on JobTrackApplication in IntelliJ
```

Open http://localhost:8080. The default setup uses an in-memory database, so you don't need to install anything else.

Run the tests before you open a pull request:

```bash
mvn test
```

## Pull requests

1. Fork the repo and create a branch: `git checkout -b fix-stage-filter`
2. Keep each pull request focused on one change
3. Add or update tests for behavior you change
4. Make sure `mvn test` passes. CI runs it on every pull request.
5. Describe **what** changed and **why** in the pull request

## Code guidelines

- **Backend:** follow the existing layers: controller (HTTP only) → service (rules and transactions) → repository (database). Request and response bodies are DTOs, never entities.
- **Frontend:** plain HTML, CSS and JavaScript with no build step. Insert user text with `textContent`, never `innerHTML`.
- **Accessibility:** every input needs a label, everything must work with a keyboard, and color can't be the only way information is shown.
- **Errors:** messages should say what went wrong and how to fix it.

## Code of conduct

By taking part you agree to follow our [Code of Conduct](CODE_OF_CONDUCT.md).
