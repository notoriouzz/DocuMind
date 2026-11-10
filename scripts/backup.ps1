<#
    backup.ps1
    DocuMind - zip-back-up van het project (zonder bouwmappen en AI-modellen).

    Wat dit script doet:
      1. Verzamelt alle projectbestanden, inclusief de Git-geschiedenis (.git)
         Overgeslagen: build, .gradle, .kotlin, .idea, .cxx, captures,
         APK/AAB en AI-modellen (*.litertlm, *.task, *.tflite, *.gguf) - die zijn te groot of opnieuw te maken
      2. Toont hoeveel bestanden en MB, en vraagt om bevestiging
      3. Maakt een nieuw zip-bestand met datum en tijd in de naam (overschrijft nooit iets)
    Standaardmap voor back-ups: Desktop\app\backups (buiten het project, dus niet in Git).
    Let op: de zip kan een keystore (*.jks) bevatten. Deel hem niet.

    Opties:
      -Doelmap <pad>   andere map voor de back-up
      -Ja              niet vragen, gewoon de back-up maken

    Uitvoeren:
      powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\Desktop\app\DocuMind\scripts\backup.ps1"
#>
param([string]$Doelmap, [switch]$Ja)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '_hulp.ps1')

if (-not $Doelmap) { $Doelmap = Join-Path (Split-Path -Parent $ProjectRoot) 'backups' }

$overslaanMappen   = @('build', '.gradle', '.kotlin', '.idea', '.cxx', '.externalNativeBuild', 'captures')
$overslaanPatronen = @('*.apk', '*.aab', '*.litertlm', '*.task', '*.tflite', '*.gguf')

Write-Kop 'DocuMind - back-up'

# 1. Bestanden verzamelen (bouwmappen worden niet doorzocht)
$bestanden = New-Object System.Collections.Generic.List[System.IO.FileInfo]
$teDoen = New-Object System.Collections.Generic.Stack[System.IO.DirectoryInfo]
$teDoen.Push((Get-Item -LiteralPath $ProjectRoot))
while ($teDoen.Count -gt 0) {
    $map = $teDoen.Pop()
    foreach ($item in $map.EnumerateFileSystemInfos()) {
        if ($item -is [System.IO.DirectoryInfo]) {
            if ($overslaanMappen -notcontains $item.Name) { $teDoen.Push($item) }
        } else {
            $overslaan = $false
            foreach ($p in $overslaanPatronen) { if ($item.Name -like $p) { $overslaan = $true; break } }
            if (-not $overslaan) { $bestanden.Add($item) }
        }
    }
}
$totaalMB = [math]::Round((($bestanden | Measure-Object Length -Sum).Sum) / 1MB, 1)
Write-Info "Project:  $ProjectRoot"
Write-Info "Bestanden: $($bestanden.Count) ($totaalMB MB, voor inpakken)"

# 2. Bevestiging
$naam = 'DocuMind-' + (Get-Date -Format 'yyyy-MM-dd_HHmmss') + '.zip'
$zipPad = Join-Path $Doelmap $naam
Write-Info "Doel:     $zipPad"
if (-not $Ja -and -not (Confirm-Step 'Back-up maken?')) { Write-Info 'Niets gedaan.'; exit 0 }

# 3. Zip maken (werkt in PowerShell 5.1 en 7; neemt ook verborgen mappen zoals .git mee)
if (-not (Test-Path $Doelmap)) { New-Item -ItemType Directory -Path $Doelmap | Out-Null }
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$basis = $ProjectRoot.TrimEnd('\') + '\'
$zip = [System.IO.Compression.ZipFile]::Open($zipPad, [System.IO.Compression.ZipArchiveMode]::Create)
try {
    foreach ($f in $bestanden) {
        $relatief = 'DocuMind/' + $f.FullName.Substring($basis.Length).Replace('\', '/')
        [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $f.FullName, $relatief, [System.IO.Compression.CompressionLevel]::Optimal)
    }
} finally {
    $zip.Dispose()
}

$zipMB = [math]::Round((Get-Item $zipPad).Length / 1MB, 1)
Write-Ok "Back-up gemaakt: $naam ($zipMB MB)"
$aantal = @(Get-ChildItem $Doelmap -Filter 'DocuMind-*.zip').Count
Write-Info "Er staan nu $aantal back-up(s) in $Doelmap. Oude back-ups ruim je zelf op."
exit 0
