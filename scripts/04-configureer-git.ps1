<#
    04-configureer-git.ps1
    DocuMind - Fase 1, stap 1.6: Git instellen en inloggen bij GitHub.

    Wat dit script doet (vraagt eerst om bevestiging):
      1. Inloggen bij GitHub via je browser (GitHub CLI)
      2. Git-instellingen op gebruikersniveau: naam, e-mail, standaardbranch "main",
         regeleinden voor Windows, lange paden, GitHub-login gebruiken voor git push
      3. Controle: Build-Tools aanwezig in de Android SDK
    Er wordt nog GEEN repository aangemaakt; dat doen we in fase 2.
    Opnieuw uitvoeren is veilig.

    Voorwaarde: je hebt een GitHub-account (gratis aan te maken op https://github.com/signup).

    Uitvoeren in een NIEUWE, gewone PowerShell:
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\04-configureer-git.ps1"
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

function Get-GitGlobal {
    param([string]$Key)
    $v = & git config --global --get $Key 2>$null
    if ($LASTEXITCODE -eq 0 -and $v) { return "$v".Trim() }
    return $null
}

# Zorg dat net geinstalleerde programma's gevonden worden
$env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')

Write-Host ''
Write-Host '=== DocuMind - stap 1.6: Git en GitHub ===' -ForegroundColor Cyan

if (-not (Get-Command git -ErrorAction SilentlyContinue)) { Write-Host 'Git niet gevonden. Voer eerst 02-installeer-tools.ps1 uit.' -ForegroundColor Red; exit 1 }
if (-not (Get-Command gh  -ErrorAction SilentlyContinue)) { Write-Host 'GitHub CLI niet gevonden. Voer eerst 02-installeer-tools.ps1 uit.' -ForegroundColor Red; exit 1 }

# ---------- 1. GitHub-login ----------
& gh auth status *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host ''
    Write-Host 'Inloggen gaat zo:' -ForegroundColor Gray
    Write-Host '  - Het venster toont een eenmalige code (bijv. ABCD-1234) en vraagt op Enter te drukken.' -ForegroundColor Gray
    Write-Host '  - Je browser opent github.com; log in en vul de code in; klik "Authorize".' -ForegroundColor Gray
    Write-Host '  - Daarna gaat dit script vanzelf verder.' -ForegroundColor Gray
    if (Confirm-Step 'Nu inloggen bij GitHub?') {
        & gh auth login --hostname github.com --git-protocol https --web
    }
}

$login = $null
$ghId  = $null
& gh auth status *> $null
if ($LASTEXITCODE -eq 0) {
    $login = "$(& gh api user --jq .login 2>$null)".Trim()
    $ghId  = "$(& gh api user --jq .id 2>$null)".Trim()
    Add-Result 'GitHub-login' 'OK' "ingelogd als $login"
} else {
    Add-Result 'GitHub-login' 'FOUT' 'niet ingelogd'
}

# ---------- 2. Git-instellingen ----------
$wanted = [ordered]@{}

$name = Get-GitGlobal 'user.name'
if (-not $name) {
    $default = $login
    $name = Read-Host "Naam voor je commits (Enter = $default)"
    if (-not $name) { $name = $default }
}
$wanted['user.name'] = $name

# E-mail: het GitHub-'noreply'-adres houdt je echte e-mailadres uit de commitgeschiedenis
$email = Get-GitGlobal 'user.email'
if (-not $email) {
    if ($login -and $ghId) {
        $noreply = "$ghId+$login@users.noreply.github.com"
        if (Confirm-Step "Privé GitHub-adres $noreply gebruiken voor commits? (aanbevolen)") { $email = $noreply }
    }
    if (-not $email) { $email = Read-Host 'E-mailadres voor je commits' }
}
$wanted['user.email']         = $email
$wanted['init.defaultBranch'] = 'main'   # nieuwe repositories starten op branch "main"
$wanted['core.autocrlf']      = 'true'   # Windows-regeleinden lokaal, Unix-regeleinden op GitHub
$wanted['core.longpaths']     = 'true'   # diepe mappen in Android-projecten

$changes = @()
foreach ($k in $wanted.Keys) {
    $cur = Get-GitGlobal $k
    if ($cur -eq $wanted[$k]) { Add-Result "git $k" 'OK' "was al $cur" }
    else { $changes += $k }
}

if ($changes.Count -gt 0) {
    Write-Host ''
    Write-Host 'Voorgestelde Git-instellingen:' -ForegroundColor Cyan
    foreach ($k in $changes) { Write-Host ("  {0,-20} = {1}" -f $k, $wanted[$k]) }
    if (Confirm-Step 'Deze instellingen toepassen?') {
        foreach ($k in $changes) {
            & git config --global $k $wanted[$k]
            if ($LASTEXITCODE -eq 0) { Add-Result "git $k" 'OK' $wanted[$k] }
            else { Add-Result "git $k" 'FOUT' "exitcode $LASTEXITCODE" }
        }
    } else {
        foreach ($k in $changes) { Add-Result "git $k" 'OVERGESLAGEN' 'door jou geweigerd' }
    }
}

# git push laten inloggen via GitHub CLI (geen wachtwoorden opslaan)
if ($login) {
    & gh auth setup-git 2>$null
    if ($LASTEXITCODE -eq 0) { Add-Result 'git push via gh' 'OK' 'ingesteld' }
    else { Add-Result 'git push via gh' 'FOUT' "exitcode $LASTEXITCODE" }
}

# ---------- 3. Build-Tools controleren ----------
$sdk = [Environment]::GetEnvironmentVariable('ANDROID_HOME', 'User')
$bt = @()
if ($sdk -and (Test-Path "$sdk\build-tools")) { $bt = @(Get-ChildItem "$sdk\build-tools" -Directory -Name) }
if ($bt.Count -gt 0) { Add-Result 'Build-Tools' 'OK' ($bt -join ', ') }
else { Add-Result 'Build-Tools' 'INFO' 'geen; wordt automatisch gedownload bij de eerste build' }

# ---------- Rapport ----------
$colors = @{ 'OK' = 'Green'; 'OVERGESLAGEN' = 'Yellow'; 'FOUT' = 'Red'; 'INFO' = 'Gray' }
$report = New-Object System.Text.StringBuilder
[void]$report.AppendLine('DocuMind 04-configureer-git rapport')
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
Write-Host ''
