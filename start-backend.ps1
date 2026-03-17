<#
.SYNOPSIS
    Starts the Drone Command Center backend (PostgreSQL + Next.js Dashboard).

.DESCRIPTION
    - Starts PostgreSQL via Docker
    - Copies .env if missing
    - Installs npm dependencies
    - Runs Prisma migrations
    - Seeds admin user (admin@mail.com / 12345678)
    - Starts the Next.js dev server
#>

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$DashboardDir = Join-Path $ProjectRoot "dashboard"

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Drone Command Center - Backend Start  " -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# -------------------------------------------
# 1. Start PostgreSQL container
# -------------------------------------------
Write-Host "[1/6] Starting PostgreSQL container..." -ForegroundColor Yellow

$pgRunning = docker ps --filter "name=drone_postgres" --format "{{.Names}}" 2>$null
if ($pgRunning -eq "drone_postgres") {
    Write-Host "  PostgreSQL already running." -ForegroundColor Green
} else {
    # Remove old stopped container if exists (ignore errors)
    $ErrorActionPreference = "SilentlyContinue"
    docker rm -f drone_postgres 2>&1 | Out-Null
    $ErrorActionPreference = "Stop"

    docker run -d `
        --name drone_postgres `
        -e POSTGRES_USER=drone_user `
        -e POSTGRES_PASSWORD=drone_pass `
        -e POSTGRES_DB=drone_db `
        -p 5432:5432 `
        postgres:16-alpine

    if ($LASTEXITCODE -ne 0) {
        Write-Host "  ERROR: Failed to start PostgreSQL. Is Docker running?" -ForegroundColor Red
        exit 1
    }

    # Wait for Postgres to be ready
    Write-Host "  Waiting for PostgreSQL to be ready..." -ForegroundColor Gray
    $retries = 0
    do {
        Start-Sleep -Seconds 2
        $retries++
        $ready = docker exec drone_postgres pg_isready -U drone_user -d drone_db 2>$null
    } while ($LASTEXITCODE -ne 0 -and $retries -lt 15)

    if ($retries -ge 15) {
        Write-Host "  ERROR: PostgreSQL did not become ready in time." -ForegroundColor Red
        exit 1
    }
    Write-Host "  PostgreSQL started and ready." -ForegroundColor Green
}

# -------------------------------------------
# 2. Setup .env file
# -------------------------------------------
Write-Host "[2/6] Checking .env file..." -ForegroundColor Yellow

$envFile = Join-Path $DashboardDir ".env"
$envExample = Join-Path $DashboardDir ".env.example"

if (-not (Test-Path $envFile)) {
    Copy-Item $envExample $envFile
    Write-Host "  .env created from .env.example" -ForegroundColor Green
} else {
    Write-Host "  .env already exists." -ForegroundColor Green
}

# -------------------------------------------
# 3. Install dependencies
# -------------------------------------------
Write-Host "[3/6] Installing npm dependencies..." -ForegroundColor Yellow

Push-Location $DashboardDir
try {
    $nodeModules = Join-Path $DashboardDir "node_modules"
    if (-not (Test-Path $nodeModules)) {
        npm install
        if ($LASTEXITCODE -ne 0) { throw "npm install failed" }
        Write-Host "  Dependencies installed." -ForegroundColor Green
    } else {
        Write-Host "  node_modules exists, skipping install." -ForegroundColor Green
    }

    # -------------------------------------------
    # 4. Generate Prisma client & run migrations
    # -------------------------------------------
    Write-Host "[4/6] Running Prisma migrations..." -ForegroundColor Yellow

    npx prisma generate
    if ($LASTEXITCODE -ne 0) { throw "prisma generate failed" }

    npx prisma db push
    if ($LASTEXITCODE -ne 0) { throw "prisma db push failed" }
    Write-Host "  Database synced." -ForegroundColor Green

    # -------------------------------------------
    # 5. Seed admin user
    # -------------------------------------------
    Write-Host "[5/6] Seeding admin user..." -ForegroundColor Yellow

    node prisma/seed.js
    if ($LASTEXITCODE -ne 0) { throw "seed failed" }
    Write-Host "  Admin seeded: admin@mail.com / 12345678" -ForegroundColor Green

    # -------------------------------------------
    # 6. Start Next.js dev server
    # -------------------------------------------
    Write-Host ""
    Write-Host "[6/6] Starting Next.js dev server..." -ForegroundColor Yellow
    Write-Host ""
    Write-Host "========================================" -ForegroundColor Cyan
    Write-Host "  Dashboard: http://localhost:3000      " -ForegroundColor Cyan
    Write-Host "  Login:     admin@mail.com / 12345678  " -ForegroundColor Cyan
    Write-Host "========================================" -ForegroundColor Cyan
    Write-Host ""

    npm run dev
}
catch {
    Write-Host "ERROR: $_" -ForegroundColor Red
    exit 1
}
finally {
    Pop-Location
}
