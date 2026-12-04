# Credential Rotation Guide

This guide provides step-by-step instructions for rotating all credentials in the Talent Flow application.

## Table of Contents

- [When to Rotate Credentials](#when-to-rotate-credentials)
- [Credential Inventory](#credential-inventory)
- [Rotation Procedures](#rotation-procedures)
  - [MongoDB Database](#1-mongodb-database)
  - [JWT Secret](#2-jwt-secret)
  - [Brevo SMTP](#3-brevo-smtp-email)
  - [Cloudinary](#4-cloudinary-media-storage)
  - [AWS S3](#5-aws-s3-optional)
- [Post-Rotation Checklist](#post-rotation-checklist)
- [Emergency Rotation](#emergency-rotation)

## When to Rotate Credentials

Rotate credentials:
- ✅ **Immediately** if compromised or suspected compromise
- ✅ **Every 90 days** as preventive maintenance
- ✅ **When team members leave** who had access
- ✅ **After security incidents** or breaches
- ✅ **When moving to production** (use different creds per environment)

## Credential Inventory

| Credential | Purpose | Location | Rotation Frequency |
|------------|---------|----------|-------------------|
| MongoDB Connection String | Database access | DB_URL | 90 days |
| JWT Secret | Token signing | JWT_SECRET | 90 days |
| Brevo SMTP Username/Password | Email sending | EMAIL_USERNAME, EMAIL_PASSWORD | 90 days |
| Cloudinary API Key/Secret | Media uploads | CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET | 90 days |
| AWS S3 Access Keys | File storage | S3_BUCKET_ACCESS_KEY, S3_BUCKET_SECRET_KEY | 90 days |

## Rotation Procedures

### 1. MongoDB Database

#### If using MongoDB Atlas:

1. **Login to MongoDB Atlas**
   - Go to https://cloud.mongodb.com/
   - Navigate to your cluster

2. **Create New Database User**
   ```
   Database Access → Add New Database User
   - Username: talentflow_user_v2
   - Password: Generate strong password (save to password manager)
   - Role: readWrite on talentflow database
   ```

3. **Update Connection String**
   - Never write the connection string in source code or documentation.
   - Keep it only in the `MONGODB_URI` secret of your local `.env.local` and deployment platform.
   - Build it from your secret manager using these separate values:
     - scheme: `mongodb+srv`
     - user: from `MONGODB_USER`
     - password: from `MONGODB_PASSWORD`
     - host: from `MONGODB_HOST`
     - database: from `MONGODB_DATABASE`
   - Rotate by updating the user/password secrets, not by editing files in the repository.

4. **Update Environment Variables**
   - **Local Dev**: Update `.env.local`
   - **Production**: Update in deployment platform (Vercel/Heroku/etc.)

5. **Test New Connection**
   ```bash
   # Test locally first
   mvn spring-boot:run
   
   # Check application logs for successful database connection
   ```

6. **Delete Old User**
   - Only after confirming new credentials work!
   - Database Access → Find old user → Delete

#### If using Self-Hosted MongoDB:

```bash
# Connect to MongoDB
mongo admin -u admin -p

# Create new user
use talentflow
db.createUser({
  user: "talentflow_user_v2",
  pwd: "<strong password from secret manager>",
  roles: [{ role: "readWrite", db: "talentflow" }]
})

# Test new user
mongo talentflow -u talentflow_user_v2 -p "$MONGODB_PASSWORD"

# Drop old user (after testing)
db.dropUser("old_username")
```

### 2. JWT Secret

The JWT secret is used to sign authentication tokens.

1. **Generate New Secret**
   ```bash
   # Generate 256-bit (32 byte) secret
   openssl rand -base64 32
   
   # Or use
   node -e "console.log(require('crypto').randomBytes(32).toString('base64'))"
   
   # Store the generated value in your secret manager; never commit it.
   ```

2. **Update Environment Variables**
   - **Local**: `.env.local`
     ```env
     JWT_SECRET=<value from secret manager>
     ```
   
   - **Production**: Update in deployment platform

3. **Important Notes**
   - ⚠️ **Active users will be logged out** after JWT secret rotation
   - Consider scheduling during maintenance window
   - Notify users in advance if possible

4. **Verify**
   ```bash
   # Try logging in with the application
   # All new tokens should be generated with new secret
   ```

### 3. Brevo SMTP (Email)

1. **Login to Brevo**
   - Go to https://app.brevo.com/
   - Navigate to SMTP & API

2. **Create New SMTP Key**
   ```
   Settings → SMTP & API → SMTP
   → Create a new SMTP key
   Name: talentflow-production-<rotation-date>
   ```

3. **Get New Credentials**
   - **Host**: `smtp-relay.brevo.com`
   - **Port**: `587`
   - **Username**: your Brevo account email (from secret manager)
   - **Password**: newly generated SMTP key (from secret manager)

4. **Update Environment Variables**
   ```env
   EMAIL_HOST=smtp-relay.brevo.com
   EMAIL_PORT=587
   EMAIL_USERNAME=<value from secret manager>
   EMAIL_PASSWORD=<value from secret manager>
   EMAIL_FROM=<value from secret manager>
   ```

5. **Test Email Sending**
   ```bash
   # Trigger a test email (e.g., password reset)
   # Check application logs for successful email delivery
   ```

6. **Deactivate Old SMTP Key**
   - Only after confirming new key works
   - Settings → SMTP & API → Find old key → Delete

### 4. Cloudinary (Media Storage)

1. **Login to Cloudinary**
   - Go to https://console.cloudinary.com/
   - Navigate to Settings

2. **Rotate API Secret**
   ```
   Settings → Account → Security
   → API Keys → Reset API Secret
   ```

3. **Get New Credentials**
   - Cloud Name: (stays the same)
   - API Key: (stays the same)  
   - API Secret: (newly generated)

4. **Update Environment Variables**
   ```env
   CLOUDINARY_CLOUD_NAME=your-cloud-name
   CLOUDINARY_API_KEY=123456789012345
   CLOUDINARY_API_SECRET=<value from secret manager>
   ```

5. **Test Media Upload**
   ```bash
   # Try uploading a file through the application
   # Check application logs for successful upload
   ```

6. **Notes**
   - Existing media URLs remain valid
   - Only API access is affected

### 5. AWS S3 (Optional)

If using S3 instead of Cloudinary:

1. **Login to AWS Console**
   - Go to IAM service
   - Find the IAM user for TalentFlow

2. **Create New Access Key**
   ```
   IAM → Users → talentflow-app-user
   → Security credentials → Create access key
   Purpose: Application running on external service
   ```

3. **Update Environment Variables**
   ```env
   S3_BUCKET_NAME=talentflow-media
   S3_BUCKET_REGION=us-east-1
   S3_BUCKET_ACCESS_KEY=<value from secret manager>
   S3_BUCKET_SECRET_KEY=<value from secret manager>
   ```

4. **Test S3 Access**
   ```bash
   # Try uploading a file
   # Check AWS CloudWatch logs for access patterns
   ```

5. **Deactivate Old Access Key**
   - IAM → Users → talentflow-app-user
   → Security credentials → Find old key → Deactivate
   - Monitor for 24-48 hours before deleting

## Post-Rotation Checklist

After rotating each credential:

- [ ] **Test in Development**
  - Restart application
  - Test affected functionality
  - Check logs for errors

- [ ] **Update Production**
  - Update environment variables
  - Restart/redeploy application
  - Monitor logs for issues

- [ ] **Update Documentation**
  - Update password manager
  - Note rotation date
  - Update team documentation

- [ ] **Revoke Old Credentials**
  - Only after confirming new ones work
  - Delete/deactivate old credentials
  - Monitor for any remaining usage

- [ ] **Notify Team**
  - Inform team of rotation
  - Update shared documentation
  - Log rotation in security audit log

## Emergency Rotation

If credentials are compromised:

1. **IMMEDIATE ACTION** (within 1 hour)
   - Rotate the compromised credential immediately
   - Follow rotation procedure for affected service
   - Deploy updated credential to production

2. **SHORT TERM** (within 24 hours)
   - Review access logs for unauthorized access
   - Assess impact of potential breach
   - Rotate all related credentials
   - Update incident response documentation

3. **FOLLOW UP** (within 1 week)
   - Conduct security review
   - Update security procedures if needed
   - Train team on prevention
   - Consider security audit

## Automation

Consider automating credential rotation:

```bash
# Example: Schedule rotation reminders
# Add to cron or use a service like

# Every 90 days, send reminder
0 0 1 */3 * echo "Time to rotate credentials!" | mail -s "Credential Rotation Reminder" team@talentflow.com
```

## Support

For questions or issues:
- **Security Team**: security@talentflow.com
- **DevOps**: devops@talentflow.com
- **Documentation**: Check SECURITY.md

## Version History

| Date | Rotated By | Credentials Rotated | Reason |
|------|------------|-------------------|---------|
| 2026-12-04 | Security Team | All | Initial setup post-leak |

---

**Remember**: Document every rotation in your team's internal security log!
