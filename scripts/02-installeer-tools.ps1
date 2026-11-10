<#
    02-installeer-tools.ps1
    DocuMind - Fase 1, stap 1.2: ontbrekende programma's installeren via winget.

    - Slaat programma's over die al geinstalleerd zijn (veilig om opnieuw te draaien).
    - Vraagt per programma om bevestiging (J/N) voordat er iets wordt geinstalleerd.
    - Windows vraagt per installatie om toestemming (UAC-venster): klik dan op "Ja".
    - Optioneel: "lange paden" inschakelen (vraagt apart om bevestiging en administratorrechten).
    - Verwijdert of overschrijft niets.

    Uitvoeren in een GEWONE PowerShell (niet als administrator):
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\02-installeer-tools.ps1"
#>

$ErrorActionPreference = 'Continue'
$results = New-Object System.Collections.Generic.List[object]

function Add-Result {
    param([string]$Onderdeel, [string]$Status, [string]$Details)
    $results.Add([pscustomobject]@{ Onderdeel = $Onderdeel; Status = $Status; Details = $Details })
}

# Vraag J of N, net zo lang tot er een geldig antwoord komt
function Confirm-Step {
    param([string]$Vraag)
    do { $a = Read-Host "$Vraag [J/N]" } until ($a -match '^[JjNn]$')
    return ($a -match '^[Jj]$')
}

# Ververs PATH in deze sessie, zodat net geinstalleerde programma's gevonden worden
function Update-SessionPath {
    $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')
}

function Get-FirstLine {
    param([string]$Exe, [string[]]$Arguments)
    try {
        $out = & $Exe @Arguments 2>&1 | ForEach-Object { "$_" } | Where-Object { $_.Trim() -ne '' } | Select-Object -First 1
        if ($out) { return $out.Trim() }
    } catch { }
    return $null
}

function Get-StudioDir {
    foreach ($p in @("$env:ProgramFiles\Android\Android Studio", "$env:LOCALAPPDATA\Programs\Android Studio")) {
        if (Test-Path (Join-Path $p 'bin\studio64.exe')) { return $p }
    }
    return $null
}

# Programma's in installatievolgorde (Android Studio als laatste: grootste download, ~1,3 GB)
$tools = @(
    @{ Naam = 'Git';            Id = 'Git.Git';              Paden = @("$env:ProgramFiles\Git\cmd\git.exe") },
    @{ Naam = 'GitHub CLI';     Id = 'GitHub.cli';           Paden = @("$env:ProgramFiles\GitHub CLI\gh.exe") },
    @{ Naam = 'PowerShell 7';   Id = 'Microsoft.PowerShell'; Paden = @("$env:ProgramFiles\PowerShell\7\pwsh.exe") },
    @{ Naam = 'Android Studio'; Id = 'Google.AndroidStudio'; Paden = @("$env:ProgramFiles\Android\Android Studio\bin\studio64.exe", "$env:LOCALAPPDATA\Programs\Android Studio\bin\studio64.exe") }
)

# winget-exitcodes die we als geslaagd beschouwen
$okCodes = @(0, 3010, -1978335189)   # 0 = gelukt, 3010 = herstart nodig, 0x8A15002B = al actueel

Write-Host ''
Write-Host '=== DocuMind - stap 1.2: programma''s installeren ===' -ForegroundColor Cyan

if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
    Write-Host 'winget niet gevonden. Installeer "App Installer" via de Microsoft Store en start dit script opnieuw.' -ForegroundColor Red
    exit 1
}

# Waarschuwing als het Bureaublad door OneDrive wordt gesynchroniseerd (geeft problemen met Gradle)
$desktop = [Environment]::GetFolderPath('Desktop')
if ($desktop -match 'OneDrive') {
    Write-Host "LET OP: je Bureaublad staat in OneDrive ($desktop). Meld dit in de chat; dan kiezen we een andere projectmap." -ForegroundColor Yellow
}

foreach ($t in $tools) {
    Write-Host ''
    Write-Host "--- $($t.Naam) ---" -ForegroundColor Cyan

    # 1. Al aanwezig? Eerst snelle controle op bekende paden, daarna via winget
    $installed = $false
    foreach ($p in $t.Paden) { if (Test-Path $p) { $installed = $true } }
    if (-not $installed) {
        & winget list --id $t.Id -e --accept-source-agreements *> $null
        if ($LASTEXITCODE -eq 0) { $installed = $true }
    }
    if ($installed) {
        Write-Host "$($t.Naam) is al geinstalleerd - overgeslagen." -ForegroundColor Green
        Add-Result $t.Naam 'OK' 'was al geinstalleerd'
        continue
    }

    # 2. Toestemming vragen
    if (-not (Confirm-Step "$($t.Naam) installeren (winget-id $($t.Id))?")) {
        Add-Result $t.Naam 'OVERGESLAGEN' 'door jou geweigerd'
        continue
    }

    # 3. Installeren vanuit de officiele winget-bron
    Write-Host "Bezig met installeren van $($t.Naam)... (klik 'Ja' als Windows om toestemming vraagt)" -ForegroundColor Gray
    & winget install --id $t.Id -e --source winget --silent --accept-package-agreements --accept-source-agreements
    $code = $LASTEXITCODE
    if ($okCodes -contains $code) {
        Add-Result $t.Naam 'OK' 'geinstalleerd'
    } else {
        $hex = '0x{0:X8}' -f $code
        Write-Host "Installatie van $($t.Naam) mislukt (exitcode $hex)." -ForegroundColor Red
        Add-Result $t.Naam 'FOUT' "winget exitcode $hex"
    }
}

# ---------- Lange paden (optioneel, administrator nodig) ----------
Write-Host ''
Write-Host '--- Lange paden ---' -ForegroundColor Cyan
$regPath = 'HKLM:\SYSTEM\CurrentControlSet\Control\FileSystem'
function Get-LongPaths { try { (Get-ItemProperty -Path $regPath -Name LongPathsEnabled -ErrorAction Stop).LongPathsEnabled } catch { 0 } }

if ((Get-LongPaths) -eq 1) {
    Add-Result 'Lange paden' 'OK' 'was al ingeschakeld'
} elseif (Confirm-Step 'Windows-instelling "lange paden" inschakelen? (wijzigt 1 registerwaarde, vraagt om administratorrechten)') {
    $cmd = "Set-ItemProperty -Path '$regPath' -Name LongPathsEnabled -Value 1 -Type DWord"
    try {
        Start-Process powershell -Verb RunAs -Wait -ArgumentList '-NoProfile', '-Command', $cmd
    } catch {
        Write-Host 'Administratorrechten geweigerd of mislukt.' -ForegroundColor Yellow
    }
    if ((Get-LongPaths) -eq 1) { Add-Result 'Lange paden' 'OK' 'ingeschakeld' }
    else                       { Add-Result 'Lange paden' 'FOUT' 'niet ingeschakeld' }
} else {
    Add-Result 'Lange paden' 'OVERGESLAGEN' 'door jou geweigerd'
}

# ---------- Controle na installatie ----------
Update-SessionPath
Write-Host ''
Write-Host '=== Controle ===' -ForegroundColor Cyan

$gitV = Get-FirstLine 'git' @('--version')
if ($gitV) { Add-Result 'Controle Git' 'OK' $gitV } else { Add-Result 'Controle Git' 'FOUT' 'git niet gevonden' }

$ghV = Get-FirstLine 'gh' @('--version')
if ($ghV) { Add-Result 'Controle GitHub CLI' 'OK' $ghV } else { Add-Result 'Controle GitHub CLI' 'FOUT' 'gh niet gevonden' }

$pwshV = Get-FirstLine 'pwsh' @('-NoProfile', '-Command', '$PSVersionTable.PSVersion.ToString()')
if ($pwshV) { Add-Result 'Controle PowerShell 7' 'OK' $pwshV } else { Add-Result 'Controle PowerShell 7' 'FOUT' 'pwsh niet gevonden' }

$studioDir = Get-StudioDir
if ($studioDir) {
    $ver = 'onbekende versie'
    try { $j = Get-Content (Join-Path $studioDir 'product-info.json') -Raw | ConvertFrom-Json; $ver = "$($j.version) (build $($j.buildNumber))" } catch { }
    Add-Result 'Controle Android Studio' 'OK' "$ver - $studioDir"
    $java = Join-Path $studioDir 'jbr\bin\java.exe'
    if (Test-Path $java) { Add-Result 'Controle JDK (JBR)' 'OK' (Get-FirstLine $java @('-version')) }
    else { Add-Result 'Controle JDK (JBR)' 'FOUT' 'jbr\bin\java.exe niet gevonden' }
} else {
    Add-Result 'Controle Android Studio' 'FOUT' 'niet gevonden'
}

# ---------- Rapport ----------
$colors = @{ 'OK' = 'Green'; 'OVERGESLAGEN' = 'Yellow'; 'FOUT' = 'Red' }
$report = New-Object System.Text.StringBuilder
[void]$report.AppendLine('DocuMind 02-installeer-tools rapport')
Write-Host ''
foreach ($r in $results) {
    $line = '{0,-24} {1,-13} {2}' -f $r.Onderdeel, $r.Status, $r.Details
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
Write-Host 'Tip: sluit dit venster en open een nieuw venster, zodat Windows de nieuwe programma''s vindt.' -ForegroundColor Gray
Write-Host ''
