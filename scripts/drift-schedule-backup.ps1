# Schedules scripts/drift-backup.sh every day on Windows (Task Scheduler).
# Run once in PowerShell from the AliBooks folder:
#   powershell -ExecutionPolicy Bypass -File scripts\drift-schedule-backup.ps1
# Optional: -Time 18:30   (default 17:00). A missed run starts when the PC is next on.
param([string]$Time = "17:00")
$ErrorActionPreference = "Stop"

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$bash = @(
  "$env:ProgramFiles\Git\bin\bash.exe",
  "${env:ProgramFiles(x86)}\Git\bin\bash.exe",
  "$env:LocalAppData\Programs\Git\bin\bash.exe"
) | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $bash) { throw "Git Bash (bash.exe) was not found. Install Git for Windows first." }

$logDir = Join-Path $root "logs"
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$rootUnix = $root -replace "\\", "/"
$command = "cd '$rootUnix' && sh scripts/drift-backup.sh >> logs/drift-backup.log 2>&1"

$action = New-ScheduledTaskAction -Execute $bash -Argument "-lc `"$command`""
$trigger = New-ScheduledTaskTrigger -Daily -At $Time
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -DontStopIfGoingOnBatteries -AllowStartIfOnBatteries -ExecutionTimeLimit (New-TimeSpan -Hours 2)
Register-ScheduledTask -TaskName "AliBooks daily backup" -Action $action -Trigger $trigger -Settings $settings -Description "Verified AliBooks backup (database + receipts)" -Force | Out-Null

Write-Host "Scheduled 'AliBooks daily backup' every day at $Time."
Write-Host "Log: $logDir\drift-backup.log"
Write-Host "Test it now:  Start-ScheduledTask -TaskName 'AliBooks daily backup'"
