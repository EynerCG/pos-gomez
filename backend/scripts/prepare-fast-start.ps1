<#
  Prepares a Spring app (the station or the cloud) to start fast (ADR-007):
    1. Extracts the jar (classes become loose files, which the JVM loads faster).
    2. Runs a training start that exits on its own once loaded (spring.context.exit=onRefresh)
       and stores the Java 26 AOT cache.
  Requires: a previous `mvn package` and, for the cloud, PostgreSQL running
  (the training run connects to the database like a normal start).

  Usage:
    .\scripts\prepare-fast-start.ps1 -App local
    .\scripts\prepare-fast-start.ps1 -App server
  Then start with:
    java -XX:AOTCache=<destination>\app.aot -jar <destination>\<app>-<version>.jar
#>
param(
    [ValidateSet('local', 'server')]
    [string]$App = 'local',
    [string]$Destination = ''
)
$ErrorActionPreference = 'Stop'
$backend = Split-Path -Parent $PSScriptRoot
$jar = Get-ChildItem "$backend\$App\target\$App-*.jar" | Where-Object { $_.Name -notlike '*.original' } | Select-Object -First 1
if (-not $jar) { throw "Missing $App\target\$App-*.jar. Build first with: mvn -f $backend\pom.xml package -DskipTests" }
if (-not $Destination) { $Destination = "$backend\$App\target\fast-start" }

if (Test-Path $Destination) { Remove-Item -Recurse -Force $Destination }
# java writes warnings to stderr; in PowerShell 5.1 that must not stop the script.
# Real failures are detected with $LASTEXITCODE.
$ErrorActionPreference = 'Continue'
java "-Djarmode=tools" -jar $jar.FullName extract --destination $Destination
if ($LASTEXITCODE -ne 0) { throw 'Extracting the jar failed' }

$extracted = Join-Path $Destination $jar.Name
# The sync cycle is pushed far away so the training run does not call the cloud.
java "-XX:AOTCacheOutput=$Destination\app.aot" "-Dspring.context.exit=onRefresh" "-Dpos.sync.interval-ms=3600000" -jar $extracted
if ($LASTEXITCODE -ne 0) { throw 'The training start failed' }

Write-Host "Done. Start with:"
Write-Host "  java -XX:AOTCache=`"$Destination\app.aot`" -jar `"$extracted`""
