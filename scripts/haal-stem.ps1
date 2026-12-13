<#
    haal-stem.ps1
    DocuMind - ingebouwde Nederlandse voorleesstem ophalen (stap 5.8).

    Wat dit script doet:
      1. Kijkt of de stem al in app\src\main\assets\stem staat (dan klaar)
      2. Vraagt om bevestiging en downloadt de stem nl_NL-alex-medium (int8, 21 MB, Piper, licentie CC0)
         van de releases van sherpa-onnx op GitHub
      3. Pakt hem uit en zet stem.onnx, tokens.txt en espeak-ng-data in de assets
    De stem staat niet in Git (te groot). Zonder stem gebruikt de app de voorleesfunctie van Android.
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
$naam = 'vits-piper-nl_NL-alex-medium-int8'
$url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/$naam.tar.bz2"

if ((Test-Path (Join-Path $doel 'stem.onnx')) -and (Test-Path (Join-Path $doel 'espeak-ng-data'))) {
    Write-Ok "De stem staat er al: $doel"
    exit 0
}
if (-not $Ja -and -not (Confirm-Step "Stem downloaden (21 MB) van $url ?")) { Write-Info 'Niets gedaan.'; exit 0 }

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
    Copy-Item (Join-Path $bron 'nl_NL-alex-medium.onnx') (Join-Path $doel 'stem.onnx') -Force
    Copy-Item (Join-Path $bron 'tokens.txt') $doel -Force
    Copy-Item (Join-Path $bron 'MODEL_CARD') $doel -Force
    Copy-Item (Join-Path $bron 'espeak-ng-data') $doel -Recurse -Force
    Write-Ok "Stem klaar in $doel. Bouw de app opnieuw (scripts\build.ps1)."
} catch {
    Write-Fout $_.Exception.Message
    exit 1
} finally {
    Remove-Item $tijdelijk -Recurse -Force -ErrorAction SilentlyContinue
}
