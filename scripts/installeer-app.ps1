<#
    installeer-app.ps1
    DocuMind - debug-APK op de telefoon installeren (via USB-ADB).

    Wat dit script doet:
      1. Controleert of de telefoon verbonden en toegestaan is
      2. Controleert of de APK bestaat en of hij nieuwer is dan de broncode
      3. Vraagt om bevestiging en installeert (adb install -r: bijwerken, je gegevens blijven)
      4. Vraagt of de app gestart moet worden
    Opnieuw uitvoeren is veilig.

    Opties:
      -Ja      niet vragen, gewoon installeren en starten (voor test-alles.ps1)

    Uitvoeren:
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\installeer-app.ps1"
#>
param([switch]$Ja)

$ErrorActionPreference = 'Continue'
. (Join-Path $PSScriptRoot '_hulp.ps1')

Write-Kop 'DocuMind - app installeren'
[void](Initialize-Omgeving)

# 1. Telefoon
$adb = Get-Adb
if (-not $adb) { Write-Fout 'adb niet gevonden. Zie fase 1, stap 1.5.'; exit 1 }

$toestellen = @(Get-Toestellen -Adb $adb)
$klaar = @($toestellen | Where-Object { $_.Status -eq 'device' })
if ($klaar.Count -eq 0) {
    if (@($toestellen | Where-Object { $_.Status -eq 'unauthorized' }).Count -gt 0) {
        Write-Fout 'Telefoon gevonden maar niet toegestaan. Ontgrendel hem en tik op "Toestaan" bij USB-foutopsporing.'
    } else {
        Write-Fout 'Geen telefoon gevonden. Controleer de USB-kabel en of USB-foutopsporing aan staat.'
    }
    exit 1
}
if ($klaar.Count -gt 1) {
    # Meer toestellen (bijv. telefoon + emulator): eerst ANDROID_SERIAL, anders het enige echte toestel (geen emulator)
    $keuze = @($klaar | Where-Object { $_.Serienummer -eq $env:ANDROID_SERIAL })
    if ($keuze.Count -eq 0) { $keuze = @($klaar | Where-Object { $_.Serienummer -notlike 'emulator-*' }) }
    if ($keuze.Count -ne 1) { Write-Fout 'Meer dan een toestel verbonden. Koppel er een los of zet ANDROID_SERIAL.'; exit 1 }
    $klaar = $keuze
}
$serie = $klaar[0].Serienummer
# adb en de telefoontests (Gradle) gebruiken voortaan dit toestel
$env:ANDROID_SERIAL = $serie
$model = (& $adb -s $serie shell getprop ro.product.model 2>$null | Out-String).Trim()
Write-Ok "Telefoon: $model ($serie)"

# 2. APK
if (-not (Test-Path $ApkPad)) { Write-Fout 'Geen APK gevonden. Voer eerst build.ps1 uit.'; exit 1 }
$apk = Get-Item $ApkPad
Write-Ok ("APK: {0} MB, gebouwd {1}" -f [math]::Round($apk.Length / 1MB, 1), $apk.LastWriteTime.ToString('dd-MM-yyyy HH:mm'))
$nieuwsteBron = Get-ChildItem (Join-Path $ProjectRoot 'app\src') -Recurse -File |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($nieuwsteBron -and $nieuwsteBron.LastWriteTime -gt $apk.LastWriteTime) {
    Write-Host "  [LET OP]   De broncode is nieuwer dan de APK ($($nieuwsteBron.Name)). Voer eventueel eerst build.ps1 uit." -ForegroundColor Yellow
}

# 3. Installeren
if (-not $Ja) {
    if (-not (Confirm-Step "DocuMind installeren/bijwerken op ${model}?")) { Write-Info 'Niets gedaan.'; exit 0 }
}
$uit = (& $adb -s $serie install -r $ApkPad 2>&1 | Out-String)
if ($uit -match 'Success') {
    Write-Ok 'Geinstalleerd.'
} else {
    Write-Fout 'Installeren mislukt:'
    Write-Host $uit
    exit 1
}

# 4. Starten
if ($Ja -or (Confirm-Step 'App nu starten?')) {
    & $adb -s $serie shell am start -S -n "$PackageNaam/.MainActivity" *> $null
    Write-Ok 'App gestart.'
}
exit 0
