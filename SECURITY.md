# Security Policy

## Reporting Security Issues

**Please do not report security vulnerabilities through public GitHub issues.**

Instead, please report them via email to [security@talentflow.com](mailto:security@talentflow.com) or through GitHub's private vulnerability reporting feature.

You should receive a response within 48 hours. If for some reason you do not, please follow up via email to ensure we received your original message.

## Secrets Management

### Never Commit Secrets!

This repository has had secrets leaked in the past. We've taken steps to prevent this from happening again:

1. **Automated Secret Scanning**: All commits are automatically scanned for secrets using Gitleaks and TruffleHog
2. **CI/CD Blocks**: Commits containing secrets will be blocked from merging
3. **Comprehensive .gitignore**: All files that might contain secrets are gitignored
4. **Environment Template**: Use `.env.example` as a template for required environment variables

### How to Handle Secrets Properly

#### For Local Development

1. Copy `.env.example` to `.env.local`:
   ```bash
   cp .env.example .env.local
   ```

2. Fill in your local development credentials in `.env.local`

3. **NEVER** commit `.env.local` - it's gitignored for your protection

#### For Production/Staging

**DO NOT** store secrets in code or configuration files. Instead:

1. **Use Environment Variables**: Set secrets as environment variables in your deployment platform:
   - **Vercel**: Project Settings → Environment Variables
   - **Heroku**: Settings → Config Vars
   - **AWS**: Parameter Store or Secrets Manager
   - **Docker**: Use `docker-compose.yml` environment section or `.env` file (not committed)

2. **Use Secret Management Services**:
   - AWS Secrets Manager
   - HashiCorp Vault
   - Azure Key Vault
   - GCP Secret Manager

### Required Environment Variables

See `.env.example` for a complete list of required environment variables. Key categories include:

- **Database**: MongoDB connection string
- **Authentication**: JWT secret and configuration
- **Email**: SMTP credentials (Brevo)
- **Cloud Storage**: Cloudinary or AWS S3 credentials
- **Application**: Server configuration

### Credential Rotation Policy

**All secrets must be rotated:**
- **Immediately** if compromised or suspected of compromise
- **Every 90 days** as a preventive measure
- **When team members leave** who had access to credentials

### What to Do If You Accidentally Commit a Secret

If you accidentally commit a secret:

1. **IMMEDIATELY** rotate the exposed credential
2. **DO NOT** just remove it in a new commit - it's still in git history
3. **Notify** the team lead or security contact
4. **Purge** the secret from git history (requires force-push coordination)

#### Steps to Purge Secrets from History

**⚠️ WARNING: This requires coordination with the entire team as it rewrites history**

```bash
# Install git-filter-repo
pip install git-filter-repo

# Remove specific file from history
git filter-repo --path app/target/classes/application.yml --invert-paths

# Or use BFG for larger operations
# Download from: https://rpo.github.io/bfg-repo-cleaner/
java -jar bfg.jar --delete-files application.yml

# Force push (coordinate with team first!)
git push --force --all
git push --force --tags
```

## Security Best Practices

### Code Security

1. **Input Validation**: Always validate and sanitize user input
2. **SQL/NoSQL Injection**: Use parameterized queries
3. **XSS Prevention**: Escape output, use Content Security Policy
4. **CSRF Protection**: Enabled by default in Spring Security
5. **Authentication**: Use strong password hashing (BCrypt)
6. **Authorization**: Implement principle of least privilege

### API Security

1. **HTTPS Only**: Never transmit sensitive data over HTTP
2. **Rate Limiting**: Implement rate limiting on all endpoints
3. **CORS**: Configure CORS to only allow trusted origins
4. **JWT**: Use short-lived tokens and secure signing algorithms
5. **API Keys**: Rotate regularly and use separate keys per environment

### Database Security

1. **Principle of Least Privilege**: Database users should have minimum required permissions
2. **Network Isolation**: Database should not be publicly accessible
3. **Encryption**: Enable encryption at rest and in transit
4. **Backups**: Regular encrypted backups
5. **Audit Logging**: Log all data access and modifications

### Dependency Security

1. **Regular Updates**: Keep all dependencies up to date
2. **Vulnerability Scanning**: Use Dependabot or similar tools
3. **Dependency Review**: Review dependencies before adding them
4. **Lock Files**: Commit lock files to ensure consistent dependencies

## Security Contacts

- **Security Team**: security@talentflow.com
- **Project Lead**: [Lead's Email]

## Security Tools

This project uses:

- **Gitleaks**: Secret scanning in CI/CD
- **TruffleHog**: Additional secret detection
- **Dependabot**: Automated dependency updates (GitHub)
- **OWASP Dependency Check**: (if applicable)

## Compliance

This project aims to comply with:
- **OWASP Top 10**: Web application security risks
- **CWE Top 25**: Most dangerous software weaknesses  
- **GDPR**: General Data Protection Regulation (EU)
- **SOC 2**: (if applicable)

## Security Checklist for Contributors

Before submitting a PR, ensure:

- [ ] No secrets or credentials in code
- [ ] No hardcoded API keys, passwords, or tokens
- [ ] All user input is validated and sanitized
- [ ] Authentication and authorization checks are in place
- [ ] Error messages don't leak sensitive information
- [ ] Dependencies are up to date and have no known vulnerabilities
- [ ] `.env.example` is updated if new variables are needed
- [ ] Security tests pass

## Version History

| Version | Date | Changes |
|---------|------|---------|
| 1.0.0   | 2026-12-04 | Initial security policy |

## References

- [OWASP Top 10](https://owasp.org/www-project-top-ten/)
- [OWASP Application Security Verification Standard](https://owasp.org/www-project-application-security-verification-standard/)
- [CWE Top 25](https://cwe.mitre.org/top25/)
- [Spring Security Documentation](https://docs.spring.io/spring-security/reference/)
