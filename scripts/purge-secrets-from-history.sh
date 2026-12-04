#!/bin/bash

# ==============================================================================
# Script to Purge Secrets from Git History
# ==============================================================================
# 
# ⚠️  WARNING: This script rewrites git history!
# 
# Before running:
# 1. Coordinate with entire team - everyone must pull after force-push
# 2. Rotate ALL exposed credentials immediately
# 3. Create a backup: git clone --mirror <repo-url> backup-repo
# 4. Test on a separate clone first
# 5. Notify team before force-pushing
# 
# Usage:
#   ./scripts/purge-secrets-from-history.sh
#
# ==============================================================================

set -e  # Exit on error

# Colors for output
RED='\033[0;31m'
YELLOW='\033[1;33m'
GREEN='\033[0;32m'
NC='\033[0m' # No Color

echo -e "${RED}"
echo "======================================================================"
echo "  ⚠️  WARNING: This script will rewrite git history!  ⚠️"
echo "======================================================================"
echo -e "${NC}"
echo ""
echo "This will:"
echo "  - Remove secret-containing files from ALL commits"
echo "  - Rewrite commit SHAs"
echo "  - Require force-push"
echo "  - Break all existing clones"
echo ""
echo -e "${YELLOW}Before proceeding:${NC}"
echo "  1. ✅ ALL exposed credentials have been rotated"
echo "  2. ✅ Team has been notified"
echo "  3. ✅ Backup has been created"
echo "  4. ✅ Tested on a separate clone"
echo ""
read -p "Have you completed ALL prerequisites above? (yes/NO): " confirm

if [[ "$confirm" != "yes" ]]; then
    echo -e "${RED}Aborted.${NC} Complete prerequisites first."
    exit 1
fi

echo ""
echo -e "${YELLOW}Final confirmation:${NC}"
read -p "Type 'REWRITE HISTORY' to continue: " final_confirm

if [[ "$final_confirm" != "REWRITE HISTORY" ]]; then
    echo -e "${RED}Aborted.${NC}"
    exit 1
fi

echo ""
echo -e "${GREEN}Starting history purge...${NC}"
echo ""

# Check if git-filter-repo is installed
if ! command -v git-filter-repo &> /dev/null; then
    echo "git-filter-repo is not installed."
    echo ""
    echo "Install with:"
    echo "  pip install git-filter-repo"
    echo ""
    echo "Or download from: https://github.com/newren/git-filter-repo"
    exit 1
fi

# Create a fresh clone for safety
echo "Step 1: Creating safety clone..."
BACKUP_DIR="git-history-backup-$(date +%Y%m%d-%H%M%S)"
git clone . "../$BACKUP_DIR"
echo -e "${GREEN}✓${NC} Backup created at ../$BACKUP_DIR"
echo ""

# List of files/patterns to remove from history
FILES_TO_REMOVE=(
    "app/target/classes/application.yml"
    "app/target/classes/application-*.yml"
    ".env"
    ".env.local"
    ".env.*.local"
    "app/src/main/resources/application.yml"
)

echo "Step 2: Removing sensitive files from history..."
echo ""

for file_pattern in "${FILES_TO_REMOVE[@]}"; do
    echo "  Removing: $file_pattern"
    # Remove files matching pattern
    git filter-repo --path "$file_pattern" --invert-paths --force || true
done

echo ""
echo -e "${GREEN}✓${NC} Files removed from history"
echo ""

# Clean up git metadata
echo "Step 3: Cleaning up git metadata..."
git reflog expire --expire=now --all
git gc --prune=now --aggressive
echo -e "${GREEN}✓${NC} Cleanup complete"
echo ""

# Verify no secrets remain
echo "Step 4: Scanning for remaining secrets..."
if command -v gitleaks &> /dev/null; then
    if gitleaks detect --source . --verbose; then
        echo -e "${GREEN}✓${NC} No secrets detected"
    else
        echo -e "${RED}✗${NC} Secrets still detected! Review before pushing."
        exit 1
    fi
else
    echo -e "${YELLOW}⚠${NC}  gitleaks not installed, skipping verification"
fi
echo ""

# Show statistics
echo "======================================================================"
echo -e "${GREEN}History purge complete!${NC}"
echo "======================================================================"
echo ""
echo "Repository statistics:"
git count-objects -vH
echo ""
echo "Next steps:"
echo "  1. Review the changes carefully"
echo "  2. Force-push to origin:"
echo "     ${YELLOW}git push --force --all origin${NC}"
echo "     ${YELLOW}git push --force --tags origin${NC}"
echo ""
echo "  3. Notify all team members to:"
echo "     a. Save any local work"
echo "     b. Delete their local repository"
echo "     c. Fresh clone from origin"
echo ""
echo "  4. Update any CI/CD systems that cache the repo"
echo ""
echo -e "${RED}Remember:${NC} Everyone must delete and re-clone!"
echo ""
