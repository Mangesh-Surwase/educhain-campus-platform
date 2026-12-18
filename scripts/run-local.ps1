$RootDir = Split-Path -Parent $PSScriptRoot
$EnvFile = Join-Path $RootDir ".env"
if (-not (Test-Path $EnvFile)) {
    Copy-Item (Join-Path $RootDir ".env.example") $EnvFile
}

docker compose -p educhain `
    -f (Join-Path $RootDir "infra\docker\docker-compose.yml") `
    -f (Join-Path $RootDir "infra\docker\docker-compose.services.yml") `
    --env-file $EnvFile `
    up -d --build
