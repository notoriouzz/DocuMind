<#
    test-alles.ps1
    DocuMind - alles testen: bouwen, unit tests, lint, installeren en een starttest op de telefoon.

    Wat dit script doet:
      1. build.ps1 (bouwen + unit tests + lint)
      2. Vraagt om bevestiging, installeert de app en start hem (installeer-app.ps1)
      3. Starttest: draait de app na 5 seconden nog, en is er geen crash gemeld?
         (Hiervoor wordt het crash-logboek van de telefoon eerst leeggemaakt.)
      4. Tests op de telefoon (androidTest, o.a. de database). Gebruikt een tijdelijke
         testdatabase; de app en je gegevens blijven staan.
      5. Overzicht met OK / PROBLEEM per onderdeel
    Opnieuw uitvoeren is veilig.

    Opties:
      -Ja      niet vragen, gewoon installeren en testen

    Uitvoeren:
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\test-alles.ps1"
#>
param([switch]$Ja)

$ErrorActionPreference = 'Continue'
. (Join-Path $PSScriptRoot '_hulp.ps1')
$results = New-Object System.Collections.Generic.List[object]
function Add-Result { param([string]$Onderdeel, [string]$Status) $results.Add([pscustomobject]@{ Onderdeel = $Onderdeel; Status = $Status }) }

Write-Kop 'DocuMind - alles testen'

# 1. Bouwen + tests + lint
& (Join-Path $PSScriptRoot 'build.ps1')
if ($LASTEXITCODE -eq 0) { Add-Result 'Bouwen, unit tests, lint' 'OK' }
else {
    Add-Result 'Bouwen, unit tests, lint' 'PROBLEEM'
    $results | Format-Table -AutoSize
    Write-Host 'Gestopt: eerst de bouwproblemen oplossen.' -ForegroundColor Red
    exit 1
}

# 2. Installeren (met bevestiging)
Write-Kop 'Telefoon'
if (-not $Ja -and -not (Confirm-Step 'App installeren op de telefoon en een starttest doen?')) {
    Add-Result 'Telefoon' 'OVERGESLAGEN'
    $results | Format-Table -AutoSize
    exit 0
}
$adb = Get-Adb
if ($adb) { & $adb logcat -b crash -c 2>$null }   # crash-logboek leegmaken voor een schone meting
& (Join-Path $PSScriptRoot 'installeer-app.ps1') -Ja
if ($LASTEXITCODE -eq 0) { Add-Result 'Installeren' 'OK' } else { Add-Result 'Installeren' 'PROBLEEM' }

# 3. Starttest
if ($LASTEXITCODE -eq 0) {
    Write-Info 'Wachten (5 s) en controleren of de app draait...'
    Start-Sleep -Seconds 5
    $procesId = (& $adb shell pidof $PackageNaam 2>$null | Out-String).Trim()
    $crashes = (& $adb logcat -b crash -d 2>$null | Out-String)
    if ($procesId -and ($crashes -notmatch $PackageNaam)) { Add-Result 'Starttest op telefoon' 'OK' }
    else {
        Add-Result 'Starttest op telefoon' 'PROBLEEM'
        if ($crashes.Trim()) { Write-Host $crashes }
    }

    # 4. Tests op de telefoon. leaveApksInstalledAfterRun: anders verwijdert Gradle de app (en je gegevens) na afloop.
    Write-Kop 'Tests op de telefoon'
    [void](Initialize-Omgeving)
    & (Join-Path $ProjectRoot 'gradlew.bat') -p $ProjectRoot connectedDebugAndroidTest '-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true' --console=plain -q
    $resultaatMap = Join-Path $ProjectRoot 'app\build\outputs\androidTest-results\connected\debug'
    $xmlBestand = Get-ChildItem -LiteralPath $resultaatMap -Filter 'TEST-*.xml' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($LASTEXITCODE -eq 0 -and $xmlBestand) {
        $t = ([xml](Get-Content -LiteralPath $xmlBestand.FullName -Raw)).testsuites
        Add-Result "Tests op telefoon ($($t.tests))" 'OK'
    } else {
        Add-Result 'Tests op telefoon' 'PROBLEEM'
        Write-Info 'Rapport: app\build\reports\androidTests\connected\debug\index.html'
    }
}

Write-Kop 'Overzicht'
$results | Format-Table -AutoSize
if (@($results | Where-Object { $_.Status -eq 'PROBLEEM' }).Count -gt 0) { exit 1 }
Write-Host 'Alles OK.' -ForegroundColor Green
exit 0
