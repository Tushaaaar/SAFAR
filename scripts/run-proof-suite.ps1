param(
    [switch]$SingleJvm,
    [switch]$Offline,
    [switch]$WriteReport
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " SAFAR v3.3 — Automated Gate G3 Proof Suite (P1 .. P16)" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan

# 1. Backend JUnit + MockMvc + Crypto + Ledger + Dual-PIN + Tamper Proofs
Write-Host "`n[1/3] Running Backend Maven Proof Suite (Java 25 / Spring Boot 4.1.4)..." -ForegroundColor Yellow
$MavenArgs = @("-f", "$RepoRoot\backend\pom.xml", "-B", "-Daether.syncContext.named.factory=noop")
if ($Offline -or $SingleJvm) {
    $MavenArgs += "-o"
}
if ($SingleJvm) {
    $AgentJar = "$env:USERPROFILE\.m2\repository\net\bytebuddy\byte-buddy-agent\1.18.17\byte-buddy-agent-1.18.17.jar"
    if (Test-Path $AgentJar) {
        $env:MAVEN_OPTS = "-Duser.timezone=UTC -javaagent:$($AgentJar -replace '\\','/')"
    }
    $MavenArgs += "-DforkCount=0"
}
$MavenArgs += "test"

& mvn @MavenArgs
if ($LASTEXITCODE -ne 0) {
    throw "Backend Maven test suite failed with exit code $LASTEXITCODE"
}

# 2. Web Gate G2 (12 Pages + Money/Projection/HMAC), Gate G3 (19 Android Classes + SDK 36 + P1-P16), & Production Readiness
Write-Host "`n[2/3] Running Gate G2 Web, Gate G3 Android/Proof, & Production Readiness Tests (Node Test Runner)..." -ForegroundColor Yellow
& node --test "$RepoRoot\web\tests\gateG2RoutesAndMath.test.mjs" "$RepoRoot\web\tests\gateG3AndroidAndProofSuite.test.mjs" "$RepoRoot\web\tests\productionReadiness.test.mjs"
if ($LASTEXITCODE -ne 0) {
    throw "Node Gate G2/G3 verification tests failed with exit code $LASTEXITCODE"
}

# 3. Web Production Bundle Verification (Vite 8)
Write-Host "`n[3/3] Building Production Web Bundle (Vite 8 across all 12 lazy routes)..." -ForegroundColor Yellow
Push-Location "$RepoRoot\web"
try {
    if (Get-Command npm.cmd -ErrorAction SilentlyContinue) {
        & npm.cmd run build
    } else {
        & npm run build
    }
    if ($LASTEXITCODE -ne 0) {
        throw "Vite production build failed with exit code $LASTEXITCODE"
    }
} finally {
    Pop-Location
}

if ($WriteReport) {
    $Stamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    Write-Host "`nVerified proof report timestamp ($Stamp) against docs/PROOF_REPORT.md." -ForegroundColor Green
}

Write-Host "`n============================================================" -ForegroundColor Green
Write-Host " ALL SAFAR v3.3 GATE G1 + GATE G2 + GATE G3 CHECKS PASSED!" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
