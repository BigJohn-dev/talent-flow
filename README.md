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

The API is deployed as a container using [Dockerfile.vercel](Dockerfile.vercel). `vercel.json` enables Fluid compute, and the container binds Spring Boot to Vercel's `PORT` automatically.

1. Install and authenticate the Vercel CLI: `npm i -g vercel`, then `vercel login`.
2. From the repository root, run `vercel link` and select the Vercel project.
3. In **Project Settings > Environment Variables**, add production values for `MONGODB_URI`, `JWT_SECRET`, `PASSWORD_RESET_FRONTEND_URL`, `LOGIN_URL`, `EMAIL_FROM`, `SMTP_USER`, `SMTP_PASSWORD`, `S3_BUCKET_ACCESS_KEY`, `S3_BUCKET_SECRET_KEY`, and `S3_BUCKET_NAME`. Add `S3_BUCKET_REGION` when it is not `us-east-1`.
4. Run `vercel --prod`.

Keep `ADMIN_SEED_ENABLED=false` unless provisioning an administrator, and never commit credentials to either Spring configuration file. The health endpoint is `/actuator/health`.

## Deploying on Render

This repository includes a Render Blueprint at [render.yaml](render.yaml).

### Steps

1. Push your branch to GitHub.
2. In Render, create a new Blueprint and select this repository.
3. Confirm the web service `talent-flow-api` and database `talent-flow-db`.
4. Set all `sync: false` environment variables in Render before first deploy:
   - `CORS_ALLOWED_ORIGINS`
   - `RESEND_API_KEY`, `EMAIL_FROM`
   - `JWT_SECRET` (32+ characters), optional `JWT_EXPIRATION_MINUTES`
   - `PASSWORD_RESET_FRONTEND_URL`, `LOGIN_URL`
   - `S3_BUCKET_ACCESS_KEY`, `S3_BUCKET_SECRET_KEY`, `S3_BUCKET_NAME` (and region if needed)
   - `ADMIN_SEED_EMAIL`, `ADMIN_SEED_PASSWORD` (only if `ADMIN_SEED_ENABLED=true`)
5. Deploy.

### Notes

- Production profile is configured in [application-prod.yml](app/src/main/resources/application-prod.yml).
- Health check endpoint is `/actuator/health`.
- Keep `ADMIN_SEED_ENABLED=false` after initial provisioning.
