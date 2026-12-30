param(
    [Parameter(Mandatory = $false)]
    [ValidateSet("Tamper", "Restore", "Status")]
    [string]$Action = "Status",

    [string]$ContainerName = "safar-postgres",
    [string]$DbUser = "safar",
    [string]$DbName = "safar"
)

$ErrorActionPreference = "Stop"

$Sql = switch ($Action) {
    "Tamper" {
        "UPDATE tourist_profiles SET full_name = 'Emily Tampered' WHERE tourist_code = 'SAFAR-2026-0001'; SELECT tourist_code, full_name, record_hash FROM tourist_profiles WHERE tourist_code = 'SAFAR-2026-0001';"
    }
    "Restore" {
        "UPDATE tourist_profiles SET full_name = 'Emily Watson' WHERE tourist_code = 'SAFAR-2026-0001'; SELECT tourist_code, full_name, record_hash FROM tourist_profiles WHERE tourist_code = 'SAFAR-2026-0001';"
    }
    "Status" {
        "SELECT tourist_code, full_name, record_hash, chain_sync_status FROM tourist_profiles WHERE tourist_code = 'SAFAR-2026-0001';"
    }
}

Write-Host "Executing P16 Demo Action [$Action] on container '$ContainerName'..." -ForegroundColor Cyan
& docker exec -i $ContainerName psql -U $DbUser -d $DbName -c $Sql
if ($LASTEXITCODE -ne 0) {
    throw "Failed to run psql inside Docker container '$ContainerName'. Ensure 'docker compose up -d' is running."
}

if ($Action -eq "Tamper") {
    Write-Host "Row tampered in PostgreSQL! Refresh /safety/audit -> badge flips RED (CRITICAL DATABASE TAMPER DETECTED)." -ForegroundColor Red
} elseif ($Action -eq "Restore") {
    Write-Host "Row restored to 'Emily Watson'! Refresh /safety/audit -> badge flips GREEN (ON-CHAIN RECORD VERIFIED)." -ForegroundColor Green
}
