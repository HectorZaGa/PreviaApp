param(
    [switch]$SkipHealthCheck
)

$ErrorActionPreference = "Stop"
$workerDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$wranglerToml = Join-Path $workerDir "wrangler.toml"
$outputJson = Join-Path $workerDir "worker-url.json"

$workerName = ""
if (Test-Path $wranglerToml) {
    $tomlRaw = Get-Content -Path $wranglerToml -Raw -Encoding UTF8
    if ($tomlRaw -match '(?m)^\s*name\s*=\s*"([^"]+)"') {
        $workerName = $Matches[1].Trim()
    }
}

Push-Location $workerDir
try {
    Write-Host "Desplegando Worker '$workerName' con Wrangler..." -ForegroundColor Cyan

    $localWranglerCmd = Join-Path $workerDir "node_modules\.bin\wrangler.cmd"
    $capturedLines = [System.Collections.Generic.List[string]]::new()

    $prevErrorAction = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        if (Test-Path $localWranglerCmd) {
            & $localWranglerCmd deploy 2>&1 | ForEach-Object {
                $line = $_.ToString()
                $capturedLines.Add($line)
                Write-Host $line
            }
        } else {
            & wrangler deploy 2>&1 | ForEach-Object {
                $line = $_.ToString()
                $capturedLines.Add($line)
                Write-Host $line
            }
        }
        $deployExitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prevErrorAction
    }

    if ($deployExitCode -ne 0) {
        throw "wrangler deploy falló con código $deployExitCode."
    }

    $fullOutput = ($capturedLines -join "`n")
    # Quitar códigos ANSI de color si existieran
    $cleanOutput = [regex]::Replace($fullOutput, '\x1B\[[0-9;]*[A-Za-z]', '')

    $urlMatches = [regex]::Matches($cleanOutput, 'https://[a-zA-Z0-9.-]+\.workers\.dev(?:/[^\s"''<>]*)?')
    if ($urlMatches.Count -eq 0) {
        throw "No se pudo extraer la URL *.workers.dev de la salida de Wrangler."
    }

    $selectedUrl = $null
    if (-not [string]::IsNullOrWhiteSpace($workerName)) {
        $prefix = "https://$workerName."
        foreach ($m in $urlMatches) {
            $candidate = $m.Value.TrimEnd('/')
            if ($candidate.StartsWith($prefix, [System.StringComparison]::OrdinalIgnoreCase)) {
                $selectedUrl = $candidate
            }
        }
    }
    if (-not $selectedUrl) {
        $selectedUrl = $urlMatches[$urlMatches.Count - 1].Value.TrimEnd('/')
    }

    $httpUrl = $selectedUrl
    $wsUrl = ($httpUrl -replace '^https://', 'wss://') -replace '^http://', 'ws://'

    $payload = [ordered]@{
        workerName = $workerName
        httpUrl    = $httpUrl
        wsUrl      = $wsUrl
        deployedAt = (Get-Date).ToUniversalTime().ToString("o")
    }
    $jsonText = ($payload | ConvertTo-Json -Depth 4) + "`n"
    [System.IO.File]::WriteAllText($outputJson, $jsonText, (New-Object System.Text.UTF8Encoding($false)))

    Write-Host ""
    Write-Host "worker-url.json actualizado:" -ForegroundColor Green
    Write-Host "  HTTP: $httpUrl"
    Write-Host "  WS:   $wsUrl"

    if (-not $SkipHealthCheck) {
        $healthUrl = "$httpUrl/health"
        Write-Host ""
        Write-Host "Verificando $healthUrl ..." -ForegroundColor Cyan

        $healthOk = $false
        $lastErr = $null
        for ($attempt = 1; $attempt -le 3; $attempt++) {
            try {
                $resp = Invoke-RestMethod -Uri $healthUrl -Method Get -TimeoutSec 15
                if ($resp -and $resp.ok -eq $true) {
                    $healthOk = $true
                    Write-Host "Health OK -> service: $($resp.service)" -ForegroundColor Green
                    break
                } else {
                    $lastErr = "Respuesta inesperada: $($resp | ConvertTo-Json -Compress)"
                }
            } catch {
                $lastErr = $_.Exception.Message
            }
            if ($attempt -lt 3) {
                Start-Sleep -Milliseconds 1500
            }
        }

        if (-not $healthOk) {
            throw "La verificación de /health falló tras 3 intentos: $lastErr"
        }
    }
} finally {
    Pop-Location
}
