# Talent Flow Documentation

## Security Documentation

- **[Credential Rotation Guide](CREDENTIAL_ROTATION_GUIDE.md)** - Step-by-step instructions for rotating all application credentials
- **[SECURITY.md](../SECURITY.md)** - Security policy, best practices, and vulnerability reporting

## Quick Start

### Setting Up Local Development

1. **Clone the repository**
   ```bash
   git clone https://github.com/akele24/talent-flow.git
   cd talent-flow
   ```

2. **Set up environment variables**
   ```bash
   cp .env.example .env.local
   # Edit .env.local with your credentials (NEVER commit this file!)
   ```

3. **Install dependencies and run**
   ```bash
   cd app
   mvn clean install
   mvn spring-boot:run
   ```

### Environment Variables

See [`.env.example`](../.env.example) for a complete list of required environment variables.

**Important**: 
- ✅ Commit `.env.example` with placeholder values
- ❌ Never commit `.env.local` or any file with real secrets

## Security Checklist

Before committing code:

- [ ] No hardcoded secrets or API keys
- [ ] All sensitive data uses environment variables
- [ ] `.env.example` updated if new variables added
- [ ] Pre-commit hooks installed and passing
- [ ] No `.env` or `application.yml` files in git

## Git Workflow

### Never Commit Secrets!

This repository has automated secret scanning that will:
- Block commits containing secrets
- Scan pull requests before merging
- Run daily scans on all branches

If you accidentally commit a secret:
1. **Immediately** rotate the credential
2. **Do not** just remove it in a new commit
3. **Contact** the security team to purge git history
4. See [SECURITY.md](../SECURITY.md) for detailed steps

### Pre-commit Hooks

Install pre-commit hooks to catch issues before committing:

```bash
# Install pre-commit
pip install pre-commit

# Install hooks
pre-commit install

# Test hooks
pre-commit run --all-files
```

## Additional Resources

- [Spring Boot Documentation](https://docs.spring.io/spring-boot/docs/current/reference/html/)
- [Spring Security](https://docs.spring.io/spring-security/reference/)
- [MongoDB Documentation](https://www.mongodb.com/docs/)
- [OWASP Top 10](https://owasp.org/www-project-top-ten/)

## Support

- **Issues**: Create a GitHub issue
- **Security**: security@talentflow.com
- **General**: team@talentflow.com
