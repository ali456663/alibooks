#!/bin/sh
# Create or update the AliBooks production stack.
#
# Default is review mode: a CloudFormation change set is created but NOT executed,
# so you can inspect every resource before anything is created or billed.
#
#   ALERT_EMAIL=you@example.com sh infra/aws/deploy-stack.sh            # review
#   ALERT_EMAIL=you@example.com EXECUTE=true sh infra/aws/deploy-stack.sh  # apply
#
# Optional: AWS_REGION (default eu-north-1), STACK_NAME (default alibooks-prod),
# MONTHLY_BUDGET_USD, INSTANCE_TYPE, DB_INSTANCE_CLASS, DB_MULTI_AZ, DB_ENGINE_VERSION,
# ENABLE_BACKUP_VAULT_LOCK (default false).
set -eu

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
TEMPLATE="$SCRIPT_DIR/alibooks-prod.yaml"
AWS_REGION="${AWS_REGION:-eu-north-1}"
STACK_NAME="${STACK_NAME:-alibooks-prod}"
EXECUTE="${EXECUTE:-false}"
ALERT_EMAIL="${ALERT_EMAIL:-}"

if ! command -v aws >/dev/null 2>&1; then
  echo "AWS CLI v2 is required (AWS CloudShell has it)."
  exit 1
fi
if [ -z "$ALERT_EMAIL" ]; then
  echo "Set ALERT_EMAIL to the address that should receive alarms and budget warnings."
  exit 1
fi

caller="$(aws sts get-caller-identity --query Arn --output text)"
case "$caller" in
  *:root) echo "Refusing to deploy as the account root user. Use an IAM Identity Center or IAM user with MFA."; exit 1 ;;
esac
echo "Deploying as: $caller"
echo "Region: $AWS_REGION  Stack: $STACK_NAME  Execute: $EXECUTE"

aws cloudformation validate-template --region "$AWS_REGION" --template-body "file://$TEMPLATE" >/dev/null

set -- \
  "AlertEmail=$ALERT_EMAIL" \
  "MonthlyBudgetUsd=${MONTHLY_BUDGET_USD:-60}" \
  "InstanceType=${INSTANCE_TYPE:-t3.small}" \
  "DbInstanceClass=${DB_INSTANCE_CLASS:-db.t4g.micro}" \
  "DbMultiAz=${DB_MULTI_AZ:-false}" \
  "DbEngineVersion=${DB_ENGINE_VERSION:-16.15}" \
  "EnableBackupVaultLock=${ENABLE_BACKUP_VAULT_LOCK:-false}"

if [ "$EXECUTE" = "true" ]; then
  aws cloudformation deploy --region "$AWS_REGION" --stack-name "$STACK_NAME" \
    --template-file "$TEMPLATE" --capabilities CAPABILITY_IAM \
    --tags app=alibooks env=prod \
    --parameter-overrides "$@"
  aws cloudformation update-termination-protection --region "$AWS_REGION" \
    --stack-name "$STACK_NAME" --enable-termination-protection >/dev/null
  aws cloudformation describe-stacks --region "$AWS_REGION" --stack-name "$STACK_NAME" \
    --query "Stacks[0].Outputs[].[OutputKey,OutputValue]" --output table
else
  aws cloudformation deploy --region "$AWS_REGION" --stack-name "$STACK_NAME" \
    --template-file "$TEMPLATE" --capabilities CAPABILITY_IAM \
    --tags app=alibooks env=prod \
    --parameter-overrides "$@" --no-execute-changeset
  echo
  echo "Change set created, nothing executed. Review it in the CloudFormation console"
  echo "(stack $STACK_NAME, tab Change sets), then rerun with EXECUTE=true."
fi
