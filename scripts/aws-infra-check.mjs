// Static safety check for infra/aws/alibooks-prod.yaml.
// It guards the properties that protect real bookkeeping data, so an edit that
// weakens them fails the release gate before anyone deploys it.
import { readFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const scriptDir = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(scriptDir, "..");
const templatePath = path.join(repoRoot, "infra", "aws", "alibooks-prod.yaml");
const deployPath = path.join(repoRoot, "infra", "aws", "deploy-stack.sh");
const template = readFileSync(templatePath, "utf8");
const deploy = readFileSync(deployPath, "utf8");

const checks = [];
function check(name, ok) {
  checks.push({ name, ok: Boolean(ok) });
}

function resourceBlock(logicalId) {
  const start = template.indexOf(`\n  ${logicalId}:\n`);
  if (start < 0) {
    return "";
  }
  const rest = template.slice(start + 1);
  const next = rest.slice(1).search(/\n  [A-Za-z0-9]+:\n/);
  return next < 0 ? rest : rest.slice(0, next + 1);
}

const db = resourceBlock("Database");
check("RDS is encrypted at rest", /StorageEncrypted: true/.test(db));
check("RDS is not publicly accessible", /PubliclyAccessible: false/.test(db));
check("RDS has deletion protection", /DeletionProtection: true/.test(db));
check("RDS keeps 35 days point-in-time backups", /BackupRetentionPeriod: 35/.test(db));
check("RDS leaves a snapshot on delete and replace",
  /DeletionPolicy: Snapshot/.test(db) && /UpdateReplacePolicy: Snapshot/.test(db));
check("RDS password is managed by Secrets Manager", /ManageMasterUserPassword: true/.test(db)
  && !/^\s+MasterUserPassword:/m.test(db));
check("RDS runs PostgreSQL 16 like CI", /DbEngineVersion:[\s\S]*?Default: "16\.\d+"/.test(template)
  && /Family: postgres16/.test(template));
check("RDS requires TLS", /rds\.force_ssl: "1"/.test(template));

const dbSg = resourceBlock("DbSecurityGroup");
check("RDS port is reachable only from the EC2 security group",
  /SourceSecurityGroupId: !Ref WebSecurityGroup/.test(dbSg) && !/CidrIp: 0\.0\.0\.0\/0/.test(dbSg));

const webSg = resourceBlock("WebSecurityGroup");
const ingress = webSg.split("SecurityGroupEgress")[0];
const ingressPorts = [...ingress.matchAll(/FromPort: (\d+)/g)].map((match) => match[1]).sort();
check("EC2 exposes only 80 and 443", JSON.stringify(ingressPorts) === JSON.stringify(["443", "80"]));
check("EC2 has no SSH or backend port open", !/FromPort: (22|3000|5432),[^\n]*0\.0\.0\.0\/0/.test(ingress));

const launch = resourceBlock("LaunchTemplate");
check("EC2 requires IMDSv2", /HttpTokens: required/.test(launch));
check("EC2 root volume is encrypted and kept", /Encrypted: true/.test(launch) && /DeleteOnTermination: false/.test(launch));
check("EC2 has termination protection", /DisableApiTermination: true/.test(resourceBlock("Instance")));
check("EC2 is managed through SSM", /AmazonSSMManagedInstanceCore/.test(resourceBlock("InstanceRole")));

const role = resourceBlock("InstanceRole").replace(/#[^\n]*/g, "");
check("EC2 role cannot delete backups or bypass Object Lock",
  !/s3:DeleteObject|s3:BypassGovernanceRetention|s3:\*/.test(role));

const bucket = resourceBlock("BundleBucket");
check("Backup bucket uses Object Lock with versioning",
  /ObjectLockEnabled: true/.test(bucket) && /Status: Enabled/.test(bucket));
check("Backup bucket retention follows the archive parameter", /Days: !Ref ArchiveRetentionDays/.test(bucket));
check("Backup bucket blocks public access",
  ["BlockPublicAcls", "BlockPublicPolicy", "IgnorePublicAcls", "RestrictPublicBuckets"]
    .every((key) => new RegExp(`${key}: true`).test(bucket)));
check("Backup bucket is retained on stack delete", /DeletionPolicy: Retain/.test(bucket));
check("Backup bucket denies plain HTTP", /aws:SecureTransport: "false"/.test(template));

check("Archive retention is at least 7 years",
  /ArchiveRetentionDays:[\s\S]*?Default: (\d+)[\s\S]*?MinValue: (\d+)/.test(template)
  && Number(template.match(/ArchiveRetentionDays:[\s\S]*?MinValue: (\d+)/)[1]) >= 2557);
check("AWS Backup keeps monthly copies for the archive period",
  /DeleteAfterDays: !Ref ArchiveRetentionDays/.test(resourceBlock("BackupPlan")));
check("AWS Backup selects the database", /db:alibooks-db/.test(resourceBlock("BackupSelection")));
check("Backup failures send an alert", /Backup Job State Change/.test(template));
check("Alarms and budget notify the owner", /AlertTopic:/.test(template) && /AWS::Budgets::Budget/.test(template));
check("Instance auto recovery is configured", /ec2:recover/.test(template));

check("Deploy script reviews a change set by default",
  /EXECUTE="\$\{EXECUTE:-false\}"/.test(deploy) && /--no-execute-changeset/.test(deploy));
check("Deploy script refuses the root user", /Refusing to deploy as the account root user/.test(deploy));
check("Deploy script enables stack termination protection", /--enable-termination-protection/.test(deploy));

const failed = checks.filter((entry) => !entry.ok);
for (const entry of checks) {
  console.log(`${entry.ok ? "PASS" : "FAIL"} ${entry.name}`);
}
if (failed.length > 0) {
  console.error(`AWS infra check failed: ${failed.length} of ${checks.length} checks.`);
  process.exit(1);
}
console.log(`AWS infra check passed: ${checks.length} checks.`);
