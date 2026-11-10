<#
    _hulp.ps1
    DocuMind - gedeelde hulpfuncties voor de scripts in deze map.
    Niet zelf uitvoeren; de andere scripts laden dit bestand.
#>

# Projectmap = de map boven \scripts
$script:ProjectRoot = Split-Path -Parent $PSScriptRoot

function Confirm-Step {
    param([string]$Vraag)
    do { $a = Read-Host "$Vraag [J/N]" } until ($a -match '^[JjNn]$')
    return ($a -match '^[Jj]$')
}

function Write-Kop {
    param([string]$Tekst)
    Write-Host ''
    Write-Host "=== $Tekst ===" -ForegroundColor Cyan
}

function Write-Ok   { param([string]$T) Write-Host "  [OK]       $T" -ForegroundColor Green }
function Write-Fout { param([string]$T) Write-Host "  [PROBLEEM] $T" -ForegroundColor Red }
function Write-Info { param([string]$T) Write-Host "  $T" -ForegroundColor Gray }

# Zet JAVA_HOME en ANDROID_HOME voor deze sessie als ze ontbreken
# (bijvoorbeeld in een venster dat al open stond voordat ze ingesteld werden).
# Verandert niets aan je systeeminstellingen.
function Initialize-Omgeving {
    foreach ($naam in @('JAVA_HOME', 'ANDROID_HOME')) {
        $huidig = [Environment]::GetEnvironmentVariable($naam, 'Process')
        if (-not $huidig) {
            $opgeslagen = [Environment]::GetEnvironmentVariable($naam, 'User')
            if (-not $opgeslagen) { $opgeslagen = [Environment]::GetEnvironmentVariable($naam, 'Machine') }
            if ($opgeslagen) { [Environment]::SetEnvironmentVariable($naam, $opgeslagen, 'Process') }
        }
    }
    if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        Write-Fout 'JAVA_HOME ontbreekt of klopt niet. Zie fase 1, stap 1.4 (03-configureer-sdk.ps1).'
        return $false
    }
    return $true
}

# Geeft het pad naar adb.exe terug, of $null
function Get-Adb {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    if ($env:ANDROID_HOME) {
        $p = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
        if (Test-Path $p) { return $p }
    }
    return $null
}

# Geeft de serienummers van verbonden en toegestane toestellen terug
function Get-Toestellen {
    param([string]$Adb)
    $regels = & $Adb devices 2>$null | Select-Object -Skip 1 | Where-Object { $_.Trim() -ne '' }
    $resultaat = @()
    foreach ($r in $regels) {
        $delen = $r -split '\s+'
        $resultaat += [pscustomobject]@{ Serienummer = $delen[0]; Status = $delen[1] }
    }
    return $resultaat
}

$script:ApkPad = Join-Path $script:ProjectRoot 'app\build\outputs\apk\debug\app-debug.apk'
$script:PackageNaam = 'nl.documind.app'
