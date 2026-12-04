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
