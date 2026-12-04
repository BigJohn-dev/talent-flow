# talent-flow

## Continuous integration

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every pull request, on pushes to `development` and `main`, and on manual dispatch.

| Job | What it checks |
| --- | --- |
| **Build and test** | `mvn -f app/pom.xml -B verify` on JDK 21. This compiles, runs the unit tests and the Testcontainers integration tests (using the runner's Docker), and generates a JaCoCo coverage report. Test reports and coverage are uploaded as the `test-reports` and `coverage-report` artifacts. |
| **Secret scan** | [gitleaks](https://github.com/gitleaks/gitleaks) scans the commits in the PR or push. Rules and the test-only allowlist live in [`.gitleaks.toml`](.gitleaks.toml). |
| **Docker image build** | Builds [Dockerfile.vercel](Dockerfile.vercel) without pushing. |
| **Dependency review** | On pull requests, fails if new dependencies have known high or critical vulnerabilities. |

[Dependabot](.github/dependabot.yml) opens weekly update PRs against `development` for Maven, the Docker base images and GitHub Actions.

Integration tests use the `test` profile in [`application-test.yml`](app/src/test/resources/application-test.yml), which only holds dummy values. To run the same checks locally (Docker must be running):

```sh
mvn -f app/pom.xml -B verify
```

To make a failing test or a committed secret block merges, a repository admin must enable branch protection on `development` and `main` (**Settings > Branches**) and require the **Build and test**, **Secret scan** and **Docker image build** checks.

## Deploying the API on Vercel
## Deployment

The API ships as a single container image built from [Dockerfile.vercel](Dockerfile.vercel). The image:

- builds the Spring Boot jar from `app/` and runs it with the `prod` profile ([application-prod.yml](app/src/main/resources/application-prod.yml));
- listens on port `8080` by default, or on `PORT` when the platform sets it;
- runs as the non-root user `app` (UID `10001`);
- reports container health via a `HEALTHCHECK` against `/actuator/health`.

### Environment variables

These are read by [application-prod.yml](app/src/main/resources/application-prod.yml) and the application code.

**Required** (the application will not start without them):

| Variable | Purpose |
| --- | --- |
| `MONGODB_URI` | MongoDB connection string |
| `JWT_SECRET` | JWT signing secret (32+ characters) |
| `PASSWORD_RESET_FRONTEND_URL` | Frontend URL used in password-reset emails |
| `LOGIN_URL` | Frontend login URL used in emails |
| `EMAIL_FROM` | Sender address for outgoing email |
| `SMTP_USER` | SMTP username |
| `SMTP_PASSWORD` | SMTP password |

**Needed for file uploads** (empty by default; uploads fail without them):

| Variable | Default |
| --- | --- |
| `S3_BUCKET_ACCESS_KEY` | _(empty)_ |
| `S3_BUCKET_SECRET_KEY` | _(empty)_ |
| `S3_BUCKET_NAME` | _(empty)_ |
| `S3_BUCKET_REGION` | `us-east-1` |

**Optional:**

| Variable | Default |
| --- | --- |
| `PORT` | `8080` |
| `SMTP_HOST` | `smtp-relay.brevo.com` |
| `SMTP_PORT` | `2525` |
| `SMTP_FROM_NAME` | `Talent Flow` |
| `JWT_EXPIRATION_MINUTES` | `120` |
| `CORS_ALLOWED_ORIGINS` | built-in list of known frontend origins (comma-separated) |
| `SESSION_COOKIE_SECURE` | `true` |
| `SESSION_COOKIE_SAME_SITE` | `none` |
| `ADMIN_SEED_ENABLED` | `false` |
| `ADMIN_SEED_EMAIL`, `ADMIN_SEED_PASSWORD` | _(empty; required only when `ADMIN_SEED_ENABLED=true`)_ |
| `ADMIN_SEED_FIRST_NAME`, `ADMIN_SEED_LAST_NAME` | `System`, `Admin` |
| `ADMIN_SEED_UPDATE_PASSWORD` | `false` |

Keep `ADMIN_SEED_ENABLED=false` unless you are provisioning an administrator, and never commit credentials to any Spring configuration file.

### Running the container locally

From the repository root of a clean clone:

```sh
docker build -f Dockerfile.vercel -t talent-flow-api .

docker run --rm -p 8080:8080 \
  -e MONGODB_URI=... \
  -e JWT_SECRET=... \
  -e PASSWORD_RESET_FRONTEND_URL=... \
  -e LOGIN_URL=... \
  -e EMAIL_FROM=... \
  -e SMTP_USER=... \
  -e SMTP_PASSWORD=... \
  talent-flow-api
```

Then check `http://localhost:8080/actuator/health`, or run `docker ps` and wait for the container status to show `(healthy)`.

### Deploying on Vercel

`vercel.json` enables Fluid compute, and the container binds Spring Boot to the `PORT` Vercel provides.

1. Install and authenticate the Vercel CLI: `npm i -g vercel`, then `vercel login`.
2. From the repository root, run `vercel link` and select the Vercel project.
3. In **Project Settings > Environment Variables**, add production values for every **required** variable above, plus the S3 variables if file uploads are used.
4. Run `vercel --prod`.

The health endpoint is `/actuator/health`.
