<#
    build.ps1
    DocuMind - bouwen + unit tests + lint in een keer.

    Wat dit script doet (verandert niets aan je systeem of telefoon):
      1. Debug-APK bouwen            (gradlew assembleDebug)
      2. Unit tests draaien op de pc (gradlew testDebugUnitTest)
      3. Lint: code-controle          (gradlew lintDebug)
      4. Samenvatting tonen
    Opnieuw uitvoeren is veilig.

    Opties:
      -ZonderLint   lint overslaan (sneller)

    Uitvoeren:
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\build.ps1"
#>
param([switch]$ZonderLint)

$ErrorActionPreference = 'Continue'
. (Join-Path $PSScriptRoot '_hulp.ps1')

Write-Kop 'DocuMind - bouwen en testen'
if (-not (Initialize-Omgeving)) { exit 1 }

$taken = @('assembleDebug', 'testDebugUnitTest')
if (-not $ZonderLint) { $taken += 'lintDebug' }
Write-Info ("Taken: " + ($taken -join ', '))
Write-Info 'Dit kan een paar minuten duren...'
Write-Host ''

$start = Get-Date
& (Join-Path $ProjectRoot 'gradlew.bat') -p $ProjectRoot @taken --console=plain
$gradleCode = $LASTEXITCODE
$duur = [math]::Round(((Get-Date) - $start).TotalSeconds)

Write-Kop 'Samenvatting'

# APK
if ($gradleCode -eq 0 -and (Test-Path $ApkPad)) {
    $apk = Get-Item $ApkPad
    Write-Ok ("APK gebouwd: {0} MB, {1}" -f [math]::Round($apk.Length / 1MB, 1), $apk.LastWriteTime.ToString('dd-MM-yyyy HH:mm'))
} elseif ($gradleCode -ne 0) {
    Write-Fout 'Gradle meldde een fout (zie de tekst hierboven, zoek naar "What went wrong").'
}

# Unit tests
$testMap = Join-Path $ProjectRoot 'app\build\test-results\testDebugUnitTest'
if (Test-Path $testMap) {
    $totaal = 0; $mislukt = 0
    foreach ($f in Get-ChildItem $testMap -Filter '*.xml') {
        $x = [xml](Get-Content $f.FullName -Raw)
        $totaal  += [int]$x.testsuite.tests
        $mislukt += [int]$x.testsuite.failures + [int]$x.testsuite.errors
    }
    if ($mislukt -eq 0) { Write-Ok "Unit tests: $totaal geslaagd" }
    else { Write-Fout "Unit tests: $mislukt van $totaal mislukt. Rapport: app\build\reports\tests\testDebugUnitTest\index.html" }
}

# Lint
if (-not $ZonderLint) {
    $lintXml = Join-Path $ProjectRoot 'app\build\reports\lint-results-debug.xml'
    if (Test-Path $lintXml) {
        $l = [xml](Get-Content $lintXml -Raw)
        $issues = @($l.issues.issue)
        $fouten = @($issues | Where-Object { $_.severity -in @('Error', 'Fatal') }).Count
        $waarsch = @($issues | Where-Object { $_.severity -eq 'Warning' }).Count
        $tekst = "Lint: $fouten fout(en), $waarsch waarschuwing(en). Rapport: app\build\reports\lint-results-debug.html"
        if ($fouten -eq 0) { Write-Ok $tekst } else { Write-Fout $tekst }
    }
}

Write-Info "Duur: $duur s"
Write-Host ''
if ($gradleCode -eq 0) { Write-Host 'Klaar: alles gelukt.' -ForegroundColor Green }
else { Write-Host 'Klaar, maar met problemen.' -ForegroundColor Red }
exit $gradleCode
