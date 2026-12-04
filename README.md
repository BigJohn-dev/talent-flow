# talent-flow

## 🔒 Security Notice

**This repository has implemented comprehensive security measures to prevent credential leaks.**

- ⚠️ **Never commit secrets** - All credentials must be stored as environment variables
- ✅ **Automated secret scanning** - CI/CD blocks commits containing secrets
- 📝 **Use `.env.example`** - Template for required environment variables
- 🔄 **Rotate credentials regularly** - See [Credential Rotation Guide](docs/CREDENTIAL_ROTATION_GUIDE.md)

**For security vulnerabilities, see [SECURITY.md](SECURITY.md)**

## 🚀 Quick Start

### Local Development Setup

1. **Clone the repository**
   ```bash
   git clone https://github.com/akele24/talent-flow.git
   cd talent-flow
   ```

2. **Set up environment variables**
   ```bash
   cp .env.example .env.local
   # Edit .env.local with your development credentials
   # NEVER commit .env.local!
   ```

3. **Run the application**
   ```bash
   cd app
   mvn clean install
   mvn spring-boot:run
   ```

4. **Install pre-commit hooks (recommended)**
   ```bash
   pip install pre-commit
   pre-commit install
   ```

The application will start on `http://localhost:8080`

### Environment Variables

All required environment variables are listed in [`.env.example`](.env.example). Key categories:

- **Database**: MongoDB connection
- **Authentication**: JWT configuration
- **Email**: SMTP credentials (Brevo)
- **Storage**: Cloudinary or AWS S3
- **Application**: Server configuration

**Never commit files containing real credentials!**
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

- Production profile is configured in [application-prod.yml](app/src/main/resources/application-prod.yml).
- Health check endpoint is `/actuator/health`.
- Keep `ADMIN_SEED_ENABLED=false` after initial provisioning.

## 📚 Documentation

- [Security Policy](SECURITY.md) - Security best practices and vulnerability reporting
- [Credential Rotation Guide](docs/CREDENTIAL_ROTATION_GUIDE.md) - How to rotate credentials
- [Documentation Index](docs/README.md) - All documentation

## 🛡️ Security Features

- Automated secret scanning with Gitleaks and TruffleHog
- Pre-commit hooks to prevent credential commits
- CI/CD pipeline blocks on detected secrets
- Comprehensive `.gitignore` for sensitive files
- Multi-tenant data isolation
- JWT-based authentication
- BCrypt password hashing
- CORS and CSRF protection

## 🤝 Contributing

Before submitting a PR:

1. Install pre-commit hooks: `pre-commit install`
2. Ensure no secrets in code
3. Update `.env.example` if adding new variables
4. Run tests: `mvn test`
5. Follow security checklist in [SECURITY.md](SECURITY.md)

## 📄 License

[Add your license here]

## 📞 Support

- **Issues**: [GitHub Issues](https://github.com/akele24/talent-flow/issues)
- **Security**: security@talentflow.com
- **General**: team@talentflow.com
The health endpoint is `/actuator/health`.
