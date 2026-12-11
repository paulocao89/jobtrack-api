# Security policy

JobTrack stores people's accounts and job search data, so security reports are taken seriously.

## Reporting a vulnerability

**Please don't open a public issue for security problems.** Report them privately instead:

1. Go to the repository's **Security** tab
2. Click **Report a vulnerability**
3. Describe the problem, how to reproduce it, and what an attacker could do with it

You'll get a reply within a week. Once a fix is released, you'll be credited in the release notes unless you'd rather stay anonymous.

## Supported versions

Only the latest version on the `main` branch gets security fixes. If you self-host, keep your copy up to date (see [Updating your copy](docs/self-hosting.md#updating-your-copy)).

## For self-hosters

- Always set your own random `JWT_SECRET`. Never use the example values in this repo.
- Run public servers with the `prod` profile, which refuses to start with a placeholder secret.
- Serve the app over HTTPS. Render does this automatically.
