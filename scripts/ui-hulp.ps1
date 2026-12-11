<#
  Hulpfuncties om de app via adb te bedienen (voor tests op de telefoon). Gebruik:
    . .\scripts\ui-hulp.ps1
    Tik text "Documenten"        # tik op een element met deze tekst
    Teksten                      # alle zichtbare teksten
    Foto "naam"                  # schermafbeelding in %TEMP%\documind-ui\naam.png
  Bij meer toestellen eerst: $env:ANDROID_SERIAL = '<serienummer>'
#>
$script:UiMap = Join-Path $env:TEMP 'documind-ui'
New-Item -ItemType Directory -Force $script:UiMap | Out-Null
function Dump { adb shell uiautomator dump /sdcard/ui.xml | Out-Null; "$(adb shell cat /sdcard/ui.xml)" }
function Midden($xml, $attr, $waarde) {
    $m = [regex]::Match($xml, "$attr=`"$([regex]::Escape($waarde))`"[^>]*bounds=`"\[(\d+),(\d+)\]\[(\d+),(\d+)\]`"")
    if (-not $m.Success) { return $null }
    @((([int]$m.Groups[1].Value + [int]$m.Groups[3].Value) / 2), (([int]$m.Groups[2].Value + [int]$m.Groups[4].Value) / 2))
}
function Tik($attr, $waarde, [double]$wacht = 1.2) {
    $p = Midden (Dump) $attr $waarde
    if (-not $p) { Write-Host "NIET GEVONDEN: $waarde" -ForegroundColor Red; return $false }
    adb shell input tap $p[0] $p[1]; Start-Sleep $wacht; return $true
}
function Teksten { [regex]::Matches((Dump), 'text="([^"]+)"') | ForEach-Object { [System.Net.WebUtility]::HtmlDecode($_.Groups[1].Value) } }
function Foto($naam) { $pad = Join-Path $script:UiMap "$naam.png"; cmd /c "adb exec-out screencap -p > `"$pad`""; $pad }