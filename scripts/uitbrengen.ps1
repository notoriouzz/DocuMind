<#
    uitbrengen.ps1
    DocuMind - een nieuwe versie op GitHub zetten, met het versienummer in de bestandsnaam (DocuMind-v1.4.0.apk).

    Vooraf: versionCode en versionName ophogen in app\build.gradle.kts, testen op de telefoon,
    de tekst voor de release in een bestand zetten, en alles naar main op GitHub sturen.

    Wat dit script doet:
      1. Bouwen (release), unit tests en lint
      2. Controleren: juiste handtekening, geen toestemming voor internet, main gelijk aan GitHub, versie nog niet uitgebracht
      3. Het bestand DocuMind-v<versie>.apk klaarzetten in app\build\uitgave
      4. Na jouw J: een concept-release maken, het bestand terug downloaden en vergelijken, en dan pas openbaar maken
      5. De Download-knop en de installatie-uitleg in README.md en README.nl.md naar de nieuwe versie laten wijzen
    Opnieuw uitvoeren is veilig: een concept van een mislukte poging wordt opnieuw gebruikt.

    Opties:
      -Notities <bestand>   de tekst voor de release (verplicht, behalve met -Proef)
      -Proef                stopt na stap 3; er gaat niets naar GitHub en de README's veranderen niet

    Uitvoeren:
      powershell -ExecutionPolicy Bypass -File scripts\uitbrengen.ps1 -Proef
#>
param([string]$Notities, [switch]$Proef)

$ErrorActionPreference = 'Continue'
. (Join-Path $PSScriptRoot '_hulp.ps1')

$Repo = 'notoriouzz/DocuMind'
# Vingerafdruk van de handtekening (openbaar, zit in elke APK). Een andere sleutel = niemand kan bijwerken.
$Handtekening = 'c38bcae63b3af797fda17d86fe6211e54a22975eded94452c8da96284f264dee'

function Stop-Met { param([string]$T) Write-Fout $T; exit 1 }

Write-Kop 'DocuMind - uitbrengen'
if (-not (Initialize-Omgeving)) { exit 1 }
Set-Location $ProjectRoot

if (-not $Proef) {
    if (-not $Notities -or -not (Test-Path $Notities)) { Stop-Met 'Geef de tekst voor de release mee: -Notities <bestand>.' }
    $Notities = (Resolve-Path $Notities).Path
    if ((git branch --show-current) -ne 'main') { Stop-Met 'Je staat niet op main.' }
    if (git status --porcelain --untracked-files=no) { Stop-Met 'Er zijn wijzigingen die nog niet vastgelegd zijn.' }
    git fetch --quiet origin main
    if ($LASTEXITCODE -ne 0 -or (git rev-parse HEAD) -ne (git rev-parse origin/main)) { Stop-Met 'main is niet gelijk aan GitHub.' }
}

# 1. Bouwen
Write-Info 'Bouwen en testen (een paar minuten)...'
& (Join-Path $ProjectRoot 'gradlew.bat') assembleRelease testDebugUnitTest lintDebug --parallel --console=plain -q
if ($LASTEXITCODE -ne 0) { Stop-Met 'Bouwen, testen of lint is mislukt (zie hierboven).' }
Write-Ok 'Gebouwd, unit tests en lint geslaagd'

# 2. Controleren. De versie komt uit het gebouwde bestand zelf.
$map = Join-Path $ProjectRoot 'app\build\outputs\apk\release'
$gebouwd = (Get-Content (Join-Path $map 'output-metadata.json') -Raw | ConvertFrom-Json).elements[0]
$bron = Join-Path $map $gebouwd.outputFile
$versie = $gebouwd.versionName
$tag = "v$versie"
$naam = "DocuMind-$tag.apk"

$tools = Get-ChildItem (Join-Path $env:ANDROID_HOME 'build-tools') -Directory | Sort-Object { [version]($_.Name -replace '-.*', '') } | Select-Object -Last 1
$certificaat = (& (Join-Path $tools.FullName 'apksigner.bat') verify --print-certs $bron 2>&1 | Out-String)
if ($LASTEXITCODE -ne 0 -or $certificaat -notmatch $Handtekening) { Stop-Met 'Verkeerde handtekening: gebruikers kunnen dit bestand niet over hun app heen installeren.' }
Write-Ok 'Juiste handtekening'
$rechten = (& (Join-Path $tools.FullName 'aapt2.exe') dump permissions $bron 2>&1 | Out-String)
if ($LASTEXITCODE -ne 0 -or $rechten -notmatch 'nl\.documind\.app') { Stop-Met 'De toestemmingen zijn niet te lezen.' }
if ($rechten -match 'android\.permission\.INTERNET') { Stop-Met 'De app vraagt toestemming voor internet!' }
Write-Ok 'Geen toestemming voor internet'

# 3. Klaarzetten
$uitgave = Join-Path $ProjectRoot 'app\build\uitgave'
[void](New-Item -ItemType Directory -Force $uitgave)
$apk = Join-Path $uitgave $naam
Copy-Item $bron $apk -Force
$hash = (Get-FileHash $apk -Algorithm SHA256).Hash.ToLower()
Write-Ok ("{0}: {1} MB, versiecode {2}" -f $naam, [math]::Round((Get-Item $apk).Length / 1MB, 1), $gebouwd.versionCode)
Write-Info "SHA-256: $hash"
if ($Proef) { Write-Host ''; Write-Host 'Proef klaar. Er is niets naar GitHub gestuurd.' -ForegroundColor Green; exit 0 }

$bestaat = gh release view $tag --repo $Repo --json isDraft 2>$null | ConvertFrom-Json
if ($bestaat -and -not $bestaat.isDraft) { Stop-Met "Versie $versie staat al op GitHub. Hoog versionCode en versionName op." }

# 4. Uitbrengen
if (-not (Confirm-Step "$naam openbaar op GitHub zetten?")) { Write-Info 'Niets gedaan.'; exit 0 }
$utf8 = New-Object System.Text.UTF8Encoding($false)
$tekst = Join-Path $uitgave 'notities.md'
[IO.File]::WriteAllText($tekst, [IO.File]::ReadAllText($Notities, $utf8).TrimEnd() + "`n`nSHA-256 of ``$naam``: ``$hash```n", $utf8)
if ($bestaat) {
    gh release edit $tag --repo $Repo --title "DocuMind $versie" --notes-file $tekst --target (git rev-parse HEAD) | Out-Null
    if ($LASTEXITCODE -eq 0) { gh release upload $tag $apk --repo $Repo --clobber }
} else {
    gh release create $tag $apk --repo $Repo --draft --target (git rev-parse HEAD) --title "DocuMind $versie" --notes-file $tekst | Out-Null
}
if ($LASTEXITCODE -ne 0) { Stop-Met 'Het concept maken is mislukt. Er is nog niets openbaar; voer het script opnieuw uit.' }

$terug = Join-Path $uitgave 'terug'
[void](New-Item -ItemType Directory -Force $terug)
gh release download $tag --repo $Repo --pattern $naam --dir $terug --clobber
if ($LASTEXITCODE -ne 0 -or (Get-FileHash (Join-Path $terug $naam) -Algorithm SHA256).Hash.ToLower() -ne $hash) {
    Stop-Met 'Het bestand op GitHub is niet gelijk aan het gebouwde bestand. De release blijft een concept.'
}
Write-Ok 'Het bestand op GitHub is gelijk aan het gebouwde bestand'
gh release edit $tag --repo $Repo --draft=false --latest | Out-Null
if ($LASTEXITCODE -ne 0) { Stop-Met 'Openbaar maken is mislukt. Voer het script opnieuw uit.' }
git fetch --quiet --tags origin
Write-Ok "Uitgebracht: https://github.com/$Repo/releases/tag/$tag"

# 5. README's: pas nu, dan wijst de Download-knop nooit naar een bestand dat er nog niet is
foreach ($r in 'README.md', 'README.nl.md') {
    $pad = Join-Path $ProjectRoot $r
    $oud = [IO.File]::ReadAllText($pad, $utf8)
    $nieuw = $oud -replace 'releases/(latest/download|download/v[\d.]+)/DocuMind(-v[\d.]+\d)?\.apk', "releases/download/$tag/$naam" -replace 'DocuMind(-v[\d.]+\d)?\.apk', $naam
    [IO.File]::WriteAllText($pad, $nieuw, $utf8)
}
git add README.md README.nl.md
git commit --quiet -m "uitgave: Download-knop naar $tag"
git push --quiet origin main
if ($LASTEXITCODE -ne 0) { Stop-Met 'De release staat online, maar de README''s zijn niet naar GitHub gestuurd. Voer uit: git push' }
Write-Ok 'Download-knop bijgewerkt'
Write-Host ''
Write-Host "Klaar: DocuMind $versie is uitgebracht." -ForegroundColor Green
