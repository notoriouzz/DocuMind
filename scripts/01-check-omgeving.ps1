<#
    01-check-omgeving.ps1
    DocuMind - Fase 1, stap 1.1: inventarisatie van de ontwikkelomgeving.

    ALLEEN-LEZEN: dit script installeert, wijzigt of verwijdert niets.
    Enige bijwerking: het eindrapport wordt naar je klembord gekopieerd.
    Werkt in Windows PowerShell 5.1 en PowerShell 7. Geen administrator nodig.

    Uitvoeren (vanuit je map Downloads):
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\01-check-omgeving.ps1"
#>

$ErrorActionPreference = 'Continue'
$results = New-Object System.Collections.Generic.List[object]

# Voeg een regel toe aan het rapport. Status: OK, LET OP, ONTBREEKT, PROBLEEM, INFO
function Add-Result {
    param([string]$Onderdeel, [string]$Status, [string]$Details)
    $results.Add([pscustomobject]@{ Onderdeel = $Onderdeel; Status = $Status; Details = $Details })
}

# Voer een programma uit en geef de eerste regel uitvoer terug (of $null bij een fout)
function Get-FirstLine {
    param([string]$Exe, [string[]]$Arguments)
    try {
        $out = & $Exe @Arguments 2>&1 | ForEach-Object { "$_" } | Where-Object { $_.Trim() -ne '' } | Select-Object -First 1
        if ($out) { return $out.Trim() }
    } catch { }
    return $null
}

# Lees een omgevingsvariabele op gebruikers- of systeemniveau
function Get-EnvAny {
    param([string]$Name)
    $v = [Environment]::GetEnvironmentVariable($Name, 'User')
    if (-not $v) { $v = [Environment]::GetEnvironmentVariable($Name, 'Machine') }
    return $v
}

Write-Host ''
Write-Host '=== DocuMind - controle ontwikkelomgeving (er wordt niets gewijzigd) ===' -ForegroundColor Cyan
Write-Host ''

# ---------- 1. Systeem ----------
$os  = Get-CimInstance Win32_OperatingSystem
$cs  = Get-CimInstance Win32_ComputerSystem
$cpu = Get-CimInstance Win32_Processor | Select-Object -First 1

Add-Result 'Windows' 'INFO' "$($os.Caption) (build $($os.BuildNumber))"
Add-Result 'PowerShell' 'INFO' "versie $($PSVersionTable.PSVersion)"

$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if ($isAdmin) { Add-Result 'Administrator' 'INFO' 'ja (niet nodig voor dit script)' }
else          { Add-Result 'Administrator' 'INFO' 'nee (prima)' }

Add-Result 'Processor' 'INFO' "$($cpu.Name.Trim()) - $($cpu.NumberOfLogicalProcessors) threads"

$ramGB = [math]::Round($cs.TotalPhysicalMemory / 1GB, 1)
if     ($ramGB -ge 15.5) { Add-Result 'Werkgeheugen' 'OK'       "$ramGB GB" }
elseif ($ramGB -ge 7.5)  { Add-Result 'Werkgeheugen' 'LET OP'   "$ramGB GB - werkbaar, Android Studio wordt traag" }
else                     { Add-Result 'Werkgeheugen' 'PROBLEEM' "$ramGB GB - te weinig voor Android Studio" }

$drive  = Get-PSDrive -Name C
$freeGB = [math]::Round($drive.Free / 1GB, 1)
if     ($freeGB -ge 40) { Add-Result 'Vrije ruimte C:' 'OK'       "$freeGB GB" }
elseif ($freeGB -ge 25) { Add-Result 'Vrije ruimte C:' 'LET OP'   "$freeGB GB - krap (advies 40 GB)" }
else                    { Add-Result 'Vrije ruimte C:' 'PROBLEEM' "$freeGB GB - minimaal 25 GB nodig" }

if ($cs.HypervisorPresent) { Add-Result 'Virtualisatie' 'INFO' 'hypervisor actief (emulator mogelijk)' }
elseif ($cpu.VirtualizationFirmwareEnabled) { Add-Result 'Virtualisatie' 'INFO' 'aan in BIOS (emulator mogelijk)' }
else { Add-Result 'Virtualisatie' 'INFO' 'niet gedetecteerd - geen probleem, we testen op de telefoon' }

# OneDrive-map Documenten geeft problemen met Gradle; we gebruiken C:\Dev
$docs = [Environment]::GetFolderPath('MyDocuments')
if ($docs -match 'OneDrive') { Add-Result 'Documenten-map' 'LET OP' "in OneDrive ($docs) - projectmap komt daarom in C:\Dev" }
else                         { Add-Result 'Documenten-map' 'OK'     $docs }

try {
    $lp = (Get-ItemProperty -Path 'HKLM:\SYSTEM\CurrentControlSet\Control\FileSystem' -Name LongPathsEnabled -ErrorAction Stop).LongPathsEnabled
} catch { $lp = 0 }
if ($lp -eq 1) { Add-Result 'Lange paden' 'OK'     'ingeschakeld' }
else           { Add-Result 'Lange paden' 'LET OP' 'uit - later inschakelen (voorkomt fouten bij diepe mappen)' }

$devDir = 'C:\Dev\DocuMind'
if (Test-Path $devDir) { Add-Result 'Projectmap' 'INFO' "$devDir bestaat al" }
else                   { Add-Result 'Projectmap' 'INFO' "$devDir bestaat nog niet (wordt later aangemaakt)" }

# ---------- 2. Programma's ----------
if (Get-Command winget -ErrorAction SilentlyContinue) {
    Add-Result 'winget' 'OK' (Get-FirstLine 'winget' @('--version'))
} else {
    Add-Result 'winget' 'ONTBREEKT' 'installeer "App Installer" via de Microsoft Store'
}

$gitCmd = Get-Command git -ErrorAction SilentlyContinue
if ($gitCmd) {
    Add-Result 'Git' 'OK' (Get-FirstLine 'git' @('--version'))
    $gName  = Get-FirstLine 'git' @('config', '--global', '--get', 'user.name')
    $gEmail = Get-FirstLine 'git' @('config', '--global', '--get', 'user.email')
    if ($gName -and $gEmail) { Add-Result 'Git-config' 'OK' 'naam en e-mail ingesteld' }
    else                     { Add-Result 'Git-config' 'ONTBREEKT' 'naam/e-mail nog niet ingesteld (stap 1.6)' }
} else {
    Add-Result 'Git' 'ONTBREEKT' 'wordt geinstalleerd in stap 1.2'
}

if (Get-Command gh -ErrorAction SilentlyContinue) {
    Add-Result 'GitHub CLI' 'OK' (Get-FirstLine 'gh' @('--version'))
    & gh auth status *> $null
    if ($LASTEXITCODE -eq 0) { Add-Result 'GitHub-login' 'OK' 'ingelogd' }
    else                     { Add-Result 'GitHub-login' 'ONTBREEKT' 'nog niet ingelogd (stap 1.6)' }
} else {
    Add-Result 'GitHub CLI' 'ONTBREEKT' 'wordt geinstalleerd in stap 1.2'
}

if (Get-Command pwsh -ErrorAction SilentlyContinue) {
    Add-Result 'PowerShell 7' 'OK' (Get-FirstLine 'pwsh' @('-NoProfile', '-Command', '$PSVersionTable.PSVersion.ToString()'))
} else {
    Add-Result 'PowerShell 7' 'ONTBREEKT' 'aanbevolen, wordt geinstalleerd in stap 1.2'
}

# Android Studio: standaard installatiemap of JetBrains Toolbox-map
$studioDir = $null
foreach ($p in @("$env:ProgramFiles\Android\Android Studio", "$env:LOCALAPPDATA\Programs\Android Studio")) {
    if (Test-Path (Join-Path $p 'bin\studio64.exe')) { $studioDir = $p; break }
}
if ($studioDir) {
    $ver = 'onbekende versie'
    $info = Join-Path $studioDir 'product-info.json'
    if (Test-Path $info) {
        try { $j = Get-Content $info -Raw | ConvertFrom-Json; $ver = "$($j.version) (build $($j.buildNumber))" } catch { }
    }
    Add-Result 'Android Studio' 'OK' "$ver - $studioDir"
} else {
    Add-Result 'Android Studio' 'ONTBREEKT' 'wordt geinstalleerd in stap 1.2'
}

# JDK: de JBR die met Android Studio meekomt
if ($studioDir -and (Test-Path (Join-Path $studioDir 'jbr\bin\java.exe'))) {
    Add-Result 'JDK (JBR)' 'OK' (Get-FirstLine (Join-Path $studioDir 'jbr\bin\java.exe') @('-version'))
} else {
    Add-Result 'JDK (JBR)' 'ONTBREEKT' 'komt mee met Android Studio'
}
$javaHome = Get-EnvAny 'JAVA_HOME'
if ($javaHome) { Add-Result 'JAVA_HOME' 'INFO' $javaHome }
else           { Add-Result 'JAVA_HOME' 'ONTBREEKT' 'wordt ingesteld in stap 1.4' }

# ---------- 3. Android SDK ----------
$androidHome = Get-EnvAny 'ANDROID_HOME'
if (-not $androidHome) { $androidHome = Get-EnvAny 'ANDROID_SDK_ROOT' }
if ($androidHome) { Add-Result 'ANDROID_HOME' 'OK' $androidHome }
else              { Add-Result 'ANDROID_HOME' 'ONTBREEKT' 'wordt ingesteld in stap 1.4' }

$sdk = $androidHome
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }

if (Test-Path $sdk) {
    Add-Result 'Android SDK' 'OK' $sdk

    $plat = @()
    if (Test-Path "$sdk\platforms") { $plat = Get-ChildItem "$sdk\platforms" -Directory | ForEach-Object Name }
    $has36 = $plat | Where-Object { $_ -match '^android-3[6-9]' }
    if ($has36) { Add-Result 'SDK Platform 36+' 'OK' ($plat -join ', ') }
    else        { Add-Result 'SDK Platform 36+' 'ONTBREEKT' "aanwezig: $(if ($plat) { $plat -join ', ' } else { 'geen' })" }

    $bt = @()
    if (Test-Path "$sdk\build-tools") { $bt = Get-ChildItem "$sdk\build-tools" -Directory | ForEach-Object Name }
    if ($bt) { Add-Result 'Build-Tools' 'OK' ($bt -join ', ') }
    else     { Add-Result 'Build-Tools' 'ONTBREEKT' 'stap 1.4' }

    if (Test-Path "$sdk\cmdline-tools\latest\bin\sdkmanager.bat") { Add-Result 'Command-line Tools' 'OK' 'sdkmanager aanwezig' }
    else { Add-Result 'Command-line Tools' 'ONTBREEKT' 'stap 1.3 (SDK Manager)' }
} else {
    Add-Result 'Android SDK' 'ONTBREEKT' "niet gevonden in $sdk (stap 1.3)"
}

# ---------- 4. ADB en telefoon ----------
$adb = $null
if (Test-Path "$sdk\platform-tools\adb.exe") { $adb = "$sdk\platform-tools\adb.exe" }
elseif (Get-Command adb -ErrorAction SilentlyContinue) { $adb = (Get-Command adb).Source }

if ($adb) {
    Add-Result 'ADB' 'OK' (Get-FirstLine $adb @('version'))
    $userPath = [Environment]::GetEnvironmentVariable('Path', 'User')
    if ($userPath -match 'platform-tools') { Add-Result 'ADB in PATH' 'OK' 'ja' }
    else { Add-Result 'ADB in PATH' 'ONTBREEKT' 'stap 1.4' }

    $lines = & $adb devices 2>$null | Select-Object -Skip 1 | Where-Object { $_ -match '\S' }
    if ($lines) {
        foreach ($l in $lines) {
            $parts = $l -split '\s+'
            switch ($parts[1]) {
                'device'       { Add-Result 'Telefoon' 'OK'     "verbonden ($($parts[0]))" }
                'unauthorized' { Add-Result 'Telefoon' 'LET OP' 'verbonden, maar toestemming op telefoon nog niet gegeven' }
                default        { Add-Result 'Telefoon' 'LET OP' "status: $($parts[1])" }
            }
        }
    } else {
        Add-Result 'Telefoon' 'INFO' 'geen telefoon verbonden (komt in stap 1.5)'
    }
} else {
    Add-Result 'ADB' 'ONTBREEKT' 'komt met de SDK (stap 1.3/1.4)'
}

# ---------- Rapport ----------
$colors = @{ 'OK' = 'Green'; 'LET OP' = 'Yellow'; 'ONTBREEKT' = 'Red'; 'PROBLEEM' = 'Red'; 'INFO' = 'Gray' }
$report = New-Object System.Text.StringBuilder
[void]$report.AppendLine('DocuMind 01-check-omgeving rapport')
foreach ($r in $results) {
    $line = '{0,-20} {1,-10} {2}' -f $r.Onderdeel, $r.Status, $r.Details
    Write-Host $line -ForegroundColor $colors[$r.Status]
    [void]$report.AppendLine($line)
}

$missing = @($results | Where-Object { $_.Status -in @('ONTBREEKT', 'PROBLEEM') }).Count
Write-Host ''
Write-Host "Klaar. Onderdelen die ontbreken of een probleem hebben: $missing" -ForegroundColor Cyan

try {
    $report.ToString() | Set-Clipboard
    Write-Host 'Het rapport staat op je klembord. Plak het (Ctrl+V) in de chat met Claude.' -ForegroundColor Cyan
} catch {
    Write-Host 'Kopieren naar klembord lukte niet. Selecteer de regels hierboven en kopieer ze handmatig.' -ForegroundColor Yellow
}
Write-Host ''
