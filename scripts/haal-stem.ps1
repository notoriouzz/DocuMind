<#
    haal-stem.ps1
    DocuMind - ingebouwde voorleesstemmen ophalen (stap 5.8).

    Wat dit script doet:
      1. Kijkt per stem of hij al in app\src\main\assets\stem staat (dan overslaan)
      2. Vraagt om bevestiging en downloadt de stemmen nl_NL-alex-medium (CC0) en en_US-kristin-medium
         (publiek domein), allebei Piper, int8, ± 21 MB, van de releases van sherpa-onnx op GitHub
      3. Pakt ze uit en zet stem.onnx, stem-en.onnx, tokens.txt en espeak-ng-data in de assets
         (tokens.txt en espeak-ng-data zijn voor beide stemmen gelijk)
    De stemmen staan niet in Git (te groot). Zonder stem gebruikt de app de voorleesfunctie van Android.
    Opnieuw uitvoeren is veilig.

    Uitvoeren:
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\haal-stem.ps1"
#>
param([switch]$Ja)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '_hulp.ps1')

Write-Kop 'DocuMind - voorleesstem ophalen'
$project = Split-Path $PSScriptRoot -Parent
$doel = Join-Path $project 'app\src\main\assets\stem'
$stemmen = @(
    @{ Naam = 'nl_NL-alex-medium'; Bestand = 'stem.onnx'; Kaart = 'MODEL_CARD' }
    @{ Naam = 'en_US-kristin-medium'; Bestand = 'stem-en.onnx'; Kaart = 'MODEL_CARD-en' }
)

foreach ($stem in $stemmen) {
    if ((Test-Path (Join-Path $doel $stem.Bestand)) -and (Test-Path (Join-Path $doel 'espeak-ng-data'))) {
        Write-Ok "$($stem.Naam) staat er al."
        continue
    }
    $naam = "vits-piper-$($stem.Naam)-int8"
    $url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/$naam.tar.bz2"
    if (-not $Ja -and -not (Confirm-Step "Stem downloaden (21 MB) van $url ?")) { Write-Info 'Overgeslagen.'; continue }

    $tijdelijk = Join-Path $env:TEMP "documind-stem-$([guid]::NewGuid().ToString('N'))"
    New-Item -ItemType Directory -Force $tijdelijk | Out-Null
    try {
        $archief = Join-Path $tijdelijk 'stem.tar.bz2'
        Write-Info 'Downloaden...'
        Invoke-WebRequest -Uri $url -OutFile $archief -UseBasicParsing
        Write-Info 'Uitpakken...'
        # Het tar-programma van Windows zelf: dat van Git snapt paden met C: niet
        & (Join-Path $env:SystemRoot 'System32\tar.exe') -xjf $archief -C $tijdelijk
        if ($LASTEXITCODE -ne 0) { throw 'Uitpakken mislukt (tar).' }
        $bron = Join-Path $tijdelijk $naam
        New-Item -ItemType Directory -Force $doel | Out-Null
        Copy-Item (Join-Path $bron "$($stem.Naam).onnx") (Join-Path $doel $stem.Bestand) -Force
        Copy-Item (Join-Path $bron 'MODEL_CARD') (Join-Path $doel $stem.Kaart) -Force
        Copy-Item (Join-Path $bron 'tokens.txt') $doel -Force
        Copy-Item (Join-Path $bron 'espeak-ng-data') $doel -Recurse -Force
        Write-Ok "$($stem.Naam) klaar in $doel. Bouw de app opnieuw (scripts\build.ps1)."
    } catch {
        Write-Fout $_.Exception.Message
        exit 1
    } finally {
        Remove-Item $tijdelijk -Recurse -Force -ErrorAction SilentlyContinue
    }
}
