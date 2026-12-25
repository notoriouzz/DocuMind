<#
    03-configureer-sdk.ps1
    DocuMind - Fase 1, stap 1.4: Android SDK aanvullen en omgevingsvariabelen instellen.

    Wat dit script doet (elke wijziging vraagt eerst om bevestiging):
      1. SDK-licenties accepteren (zelfde als "Accept" klikken in Android Studio)
      2. Installeren: platform-tools, Android 17 SDK (platforms;android-37.1), nieuwste Build-Tools
      3. Op GEBRUIKERSNIVEAU instellen: ANDROID_HOME, JAVA_HOME en PATH-aanvulling
         (voor PATH wordt eerst een back-up gemaakt in de map van dit script)
    Niets wordt verwijderd. Opnieuw uitvoeren is veilig: wat al klopt wordt overgeslagen.

    Voorwaarde: stap 1.3 is gedaan (Android Studio gestart + "Android SDK Command-line Tools" geinstalleerd).

    Uitvoeren in een GEWONE PowerShell (niet als administrator):
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\03-configureer-sdk.ps1"
#>

$ErrorActionPreference = 'Continue'
$results = New-Object System.Collections.Generic.List[object]

function Add-Result {
    param([string]$Onderdeel, [string]$Status, [string]$Details)
    $results.Add([pscustomobject]@{ Onderdeel = $Onderdeel; Status = $Status; Details = $Details })
}

function Confirm-Step {
    param([string]$Vraag)
    do { $a = Read-Host "$Vraag [J/N]" } until ($a -match '^[JjNn]$')
    return ($a -match '^[Jj]$')
}

function Get-FirstLine {
    param([string]$Exe, [string[]]$Arguments)
    try {
        $out = & $Exe @Arguments 2>&1 | ForEach-Object { "$_" } | Where-Object { $_.Trim() -ne '' } | Select-Object -First 1
        if ($out) { return $out.Trim() }
    } catch { }
    return $null
}

function Stop-WithReport {
    param([string]$Melding)
    Write-Host $Melding -ForegroundColor Red
    "DocuMind 03-configureer-sdk: GESTOPT - $Melding" | Set-Clipboard
    Write-Host 'Deze melding staat op je klembord; plak hem in de chat.' -ForegroundColor Cyan
    exit 1
}

Write-Host ''
Write-Host '=== DocuMind - stap 1.4: SDK en omgevingsvariabelen ===' -ForegroundColor Cyan

# ---------- 0. Voorwaarden ----------
$studioDir = "$env:ProgramFiles\Android\Android Studio"
$jbr = Join-Path $studioDir 'jbr'
if (-not (Test-Path (Join-Path $jbr 'bin\java.exe'))) { Stop-WithReport "JDK niet gevonden in $jbr. Is Android Studio geinstalleerd?" }

$sdk = [Environment]::GetEnvironmentVariable('ANDROID_HOME', 'User')
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (-not (Test-Path $sdk)) { Stop-WithReport "Android SDK niet gevonden in $sdk. Doe eerst stap 1.3 (Setup Wizard)." }

$sm = Join-Path $sdk 'cmdline-tools\latest\bin\sdkmanager.bat'
if (-not (Test-Path $sm)) { Stop-WithReport 'sdkmanager niet gevonden. Installeer in Android Studio via SDK Manager > SDK Tools: "Android SDK Command-line Tools (latest)".' }

# sdkmanager heeft Java nodig: gebruik de JDK van Android Studio (alleen voor deze sessie)
$env:JAVA_HOME = $jbr
Add-Result 'Android SDK' 'OK' $sdk

# Welke ADB-versies staan nu al op deze pc? (we verwijderen niets)
$adbBefore = @(Get-Command adb -All -ErrorAction SilentlyContinue | ForEach-Object Source)

# ---------- 1. Licenties ----------
if (Confirm-Step 'Android SDK-licenties accepteren? (nodig om onderdelen te installeren)') {
    (1..40 | ForEach-Object { 'y' }) | & $sm --licenses *> $null
    if ($LASTEXITCODE -eq 0) { Add-Result 'Licenties' 'OK' 'geaccepteerd' }
    else { Add-Result 'Licenties' 'FOUT' "sdkmanager exitcode $LASTEXITCODE" }
} else {
    Add-Result 'Licenties' 'OVERGESLAGEN' 'door jou geweigerd'
}

# ---------- 2. SDK-onderdelen ----------
Write-Host 'Beschikbare SDK-onderdelen ophalen (kan een minuut duren)...' -ForegroundColor Gray
$list = & $sm --list 2>$null | ForEach-Object { "$_" }

# Nieuwste stabiele Build-Tools (geen -rc)
$btVersions = $list | ForEach-Object { if ($_ -match '^\s*build-tools;(\d+\.\d+\.\d+)\s*\|') { $Matches[1] } } | Sort-Object { [version]$_ } -Unique
$btLatest = $btVersions | Select-Object -Last 1

$wanted = @(
    @{ Pakket = 'platform-tools';       Map = 'platform-tools' },
    @{ Pakket = 'platforms;android-37.1'; Map = 'platforms\android-37.1' }
)
if ($btLatest) { $wanted += @{ Pakket = "build-tools;$btLatest"; Map = "build-tools\$btLatest" } }
else { Add-Result 'Build-Tools' 'FOUT' 'kon de lijst met versies niet lezen' }

$toInstall = @()
foreach ($w in $wanted) {
    if (Test-Path (Join-Path $sdk $w.Map)) { Add-Result $w.Pakket 'OK' 'was al aanwezig' }
    else { $toInstall += $w }
}

if ($toInstall.Count -gt 0) {
    $names = ($toInstall | ForEach-Object { $_.Pakket }) -join ', '
    if (Confirm-Step "Installeren: $names ?") {
        # Pakketnamen via een tijdelijk bestand doorgeven (voorkomt problemen met ';' in .bat-bestanden)
        $pkgFile = Join-Path $env:TEMP 'documind-sdk-packages.txt'
        $toInstall | ForEach-Object { $_.Pakket } | Set-Content -Path $pkgFile -Encoding Ascii
        & $sm "--package_file=$pkgFile"
        Remove-Item $pkgFile -ErrorAction SilentlyContinue
        foreach ($w in $toInstall) {
            if (Test-Path (Join-Path $sdk $w.Map)) { Add-Result $w.Pakket 'OK' 'geinstalleerd' }
            else { Add-Result $w.Pakket 'FOUT' 'niet gevonden na installatie' }
        }
    } else {
        foreach ($w in $toInstall) { Add-Result $w.Pakket 'OVERGESLAGEN' 'door jou geweigerd' }
    }
}

# ---------- 3. Omgevingsvariabelen (gebruikersniveau) ----------
foreach ($v in @(@{ Naam = 'ANDROID_HOME'; Waarde = $sdk }, @{ Naam = 'JAVA_HOME'; Waarde = $jbr })) {
    $current = [Environment]::GetEnvironmentVariable($v.Naam, 'User')
    if ($current -eq $v.Waarde) { Add-Result $v.Naam 'OK' "was al $($v.Waarde)"; continue }
    $msg = "$($v.Naam) instellen op $($v.Waarde)?"
    if ($current) { $msg = "$($v.Naam) wijzigen van $current naar $($v.Waarde)?" }
    if (Confirm-Step $msg) {
        [Environment]::SetEnvironmentVariable($v.Naam, $v.Waarde, 'User')
        Add-Result $v.Naam 'OK' "ingesteld: $($v.Waarde)"
    } else {
        Add-Result $v.Naam 'OVERGESLAGEN' 'door jou geweigerd'
    }
}

# PATH: lezen zonder %variabelen% uit te klappen, zodat de bestaande waarde intact blijft
$envKey  = Get-Item 'HKCU:\Environment'
$oldPath = $envKey.GetValue('Path', '', 'DoNotExpandEnvironmentNames')
$entries = @($oldPath -split ';' | Where-Object { $_ -ne '' })
$addDirs = @("$sdk\platform-tools", "$sdk\cmdline-tools\latest\bin")
$missingDirs = @($addDirs | Where-Object { $entries -notcontains $_ })

if ($missingDirs.Count -eq 0) {
    Add-Result 'PATH' 'OK' 'SDK-mappen stonden er al in'
} elseif (Confirm-Step "Aan je PATH toevoegen (vooraan): $($missingDirs -join ', ') ?") {
    $backup = Join-Path $PSScriptRoot ("backup-user-path-{0}.txt" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
    Set-Content -Path $backup -Value $oldPath -Encoding UTF8
    $newPath = (@($missingDirs) + $entries) -join ';'
    New-ItemProperty -Path 'HKCU:\Environment' -Name Path -Value $newPath -PropertyType ExpandString -Force | Out-Null
    Add-Result 'PATH' 'OK' "aangevuld (back-up: $(Split-Path $backup -Leaf))"
} else {
    Add-Result 'PATH' 'OVERGESLAGEN' 'door jou geweigerd'
}

# Windows laten weten dat omgevingsvariabelen gewijzigd zijn (nieuwe vensters zien het dan direct)
[Environment]::SetEnvironmentVariable('DOCUMIND_REFRESH', '1', 'User')
[Environment]::SetEnvironmentVariable('DOCUMIND_REFRESH', $null, 'User')

# ---------- 4. Controle ----------
$env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')
Write-Host ''
Write-Host '=== Controle ===' -ForegroundColor Cyan

$sdkAdb = Join-Path $sdk 'platform-tools\adb.exe'
if (Test-Path $sdkAdb) { Add-Result 'ADB (SDK)' 'OK' (Get-FirstLine $sdkAdb @('version')) }

$adbFirst = (Get-Command adb -ErrorAction SilentlyContinue).Source
if ($adbFirst -eq $sdkAdb) {
    Add-Result 'ADB die Windows kiest' 'OK' 'die van de SDK'
} elseif ($adbFirst) {
    Add-Result 'ADB die Windows kiest' 'LET OP' "$adbFirst (staat in systeem-PATH en gaat voor)"
}
$others = @($adbBefore | Where-Object { $_ -ne $sdkAdb })
foreach ($o in $others) { Add-Result 'Andere ADB' 'INFO' "$o - $(Get-FirstLine $o @('version'))" }

# Telefoon via de SDK-ADB (eerst een eventuele oude ADB-server stoppen om versieconflicten te voorkomen)
if (Test-Path $sdkAdb) {
    & $sdkAdb kill-server *> $null
    $lines = & $sdkAdb devices 2>$null | Select-Object -Skip 1 | Where-Object { $_ -match '\S' }
    if ($lines) {
        foreach ($l in $lines) {
            $parts = $l -split '\s+'
            if ($parts[1] -eq 'device') { Add-Result 'Telefoon' 'OK' "verbonden ($($parts[0]))" }
            else { Add-Result 'Telefoon' 'LET OP' "status: $($parts[1]) - kijk op je telefoon of je toestemming moet geven" }
        }
    } else {
        Add-Result 'Telefoon' 'LET OP' 'niet gevonden - USB-kabel en USB-foutopsporing controleren'
    }
}

Add-Result 'Java (JAVA_HOME)' 'INFO' (Get-FirstLine (Join-Path $jbr 'bin\java.exe') @('-version'))

# ---------- Rapport ----------
$colors = @{ 'OK' = 'Green'; 'OVERGESLAGEN' = 'Yellow'; 'LET OP' = 'Yellow'; 'FOUT' = 'Red'; 'INFO' = 'Gray' }
$report = New-Object System.Text.StringBuilder
[void]$report.AppendLine('DocuMind 03-configureer-sdk rapport')
Write-Host ''
foreach ($r in $results) {
    $line = '{0,-28} {1,-13} {2}' -f $r.Onderdeel, $r.Status, $r.Details
    Write-Host $line -ForegroundColor $colors[$r.Status]
    [void]$report.AppendLine($line)
}
try {
    $report.ToString() | Set-Clipboard
    Write-Host ''
    Write-Host 'Het rapport staat op je klembord. Plak het (Ctrl+V) in de chat.' -ForegroundColor Cyan
} catch {
    Write-Host 'Kopieren naar klembord lukte niet; kopieer de regels hierboven handmatig.' -ForegroundColor Yellow
}
Write-Host 'Sluit daarna alle PowerShell-vensters en Android Studio, zodat de nieuwe instellingen actief worden.' -ForegroundColor Gray
Write-Host ''
