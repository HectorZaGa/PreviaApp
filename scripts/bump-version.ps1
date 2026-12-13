<#
.SYNOPSIS
    Sistema de versionado automático para PreviaApp (inspirado en NFC Bridge).
    Incrementa VERSION_CODE y avanza SemVer en version.properties según el tipo de cambio:
      - fix     -> X.Y.(Z+1)
      - feat    -> X.(Y+1).0
      - release -> 1.0.0 (si < 1.0.0) o X.(Y+1).0, y limpia PRE_RELEASE_SUFFIX
      - stamp   -> mantiene VERSION_NAME y solo incrementa VERSION_CODE
#>

param(
    [Parameter(Mandatory = $false)]
    [ValidateSet("fix", "feat", "release", "stamp")]
    [string]$Type = "fix"
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$PropsPath = Join-Path $RepoRoot "version.properties"

if (-not (Test-Path $PropsPath)) {
    throw "No se encontro $PropsPath"
}

$props = @{}
Get-Content $PropsPath -Encoding UTF8 | ForEach-Object {
    $line = $_.Trim()
    if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
        $idx = $line.IndexOf("=")
        $k = $line.Substring(0, $idx).Trim()
        $v = $line.Substring($idx + 1).Trim()
        $props[$k] = $v
    }
}

$currentVersion = if ($props["VERSION_NAME"]) { $props["VERSION_NAME"] } else { "0.1.0" }
$currentCode = if ($props["VERSION_CODE"]) { [int]$props["VERSION_CODE"] } else { 1 }
$suffix = if ($props.ContainsKey("PRE_RELEASE_SUFFIX")) { $props["PRE_RELEASE_SUFFIX"] } else { "dev" }

function Step-SemVer {
    param([string]$Current, [string]$Kind)
    $parts = $Current.Split(".")
    if ($parts.Count -ne 3) {
        throw "Version invalida '$Current', se esperaba X.Y.Z"
    }
    $major = [int]$parts[0]
    $minor = [int]$parts[1]
    $patch = [int]$parts[2]

    switch ($Kind) {
        "fix" { $patch += 1 }
        "feat" {
            $minor += 1
            $patch = 0
        }
        "release" {
            if ($major -lt 1) {
                $major = 1
                $minor = 0
                $patch = 0
            } else {
                $minor += 1
                $patch = 0
            }
        }
        "stamp" { }
    }
    return "$major.$minor.$patch"
}

$newVersion = Step-SemVer -Current $currentVersion -Kind $Type
$newCode = $currentCode + 1
if ($Type -eq "release") {
    $suffix = ""
}

$content = @(
    "# Versionado automático de PreviaApp",
    "VERSION_NAME=$newVersion",
    "VERSION_CODE=$newCode",
    "PRE_RELEASE_SUFFIX=$suffix"
) -join "`n"

[System.IO.File]::WriteAllText($PropsPath, "$content`n", [System.Text.UTF8Encoding]::new($false))

foreach ($dir in @("app\build\outputs\apk\debug", "app\build\outputs\apk\release")) {
    $outDir = Join-Path $RepoRoot $dir
    if (Test-Path $outDir) {
        Get-ChildItem -Path $outDir -File -ErrorAction SilentlyContinue | Where-Object {
            $_.Name -like "previa-app-*" -or $_.Name -eq "SHA256SUMS.txt"
        } | Remove-Item -Force -ErrorAction SilentlyContinue
    }
}

Write-Output "VERSION_BUMPED version=$newVersion code=$newCode suffix='$suffix'"
