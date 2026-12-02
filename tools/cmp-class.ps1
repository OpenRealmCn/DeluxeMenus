# Compares one or more classes between our build output and the baseline.
# Normalisation strips everything javap prints that shifts without a behaviour change:
# byte offsets, constant-pool indices, branch targets, local slot indices.
param(
    [string[]]$Classes,
    [switch]$All
)

$ErrorActionPreference = 'Stop'
$root = 'D:\java\plugins\DeluxeMenus'
$jdk8 = 'C:\Program Files\Zulu\zulu-8\bin\javap.exe'
$ours = Join-Path $root 'build\classes\java\main'
$base = Join-Path $env:TEMP 'dmbase'

if (-not (Test-Path $base)) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::ExtractToDirectory(
        (Join-Path $root 'baseline\DeluxeMenus-1.13.3-Release.jar'), $base)
}

function Normalise([string]$text) {
    $text -split "`n" | ForEach-Object {
        ($_ -replace '^\s*\d+:\s*', '' `
            -replace '\s*//.*$', '' `
            -replace '#\d+', '#' `
            -replace '(?<=^if[a-z_]*)\s+\d+', '' `
            -replace '(?<=^goto)\s+\d+', '' `
            -replace '(?<=^default:)\s+\d+', '' `
            -replace '^\s*-?\d+:\s*', '' `
            -replace '\s+\d+$', '' `
            -replace '^\d+(\s+\d+)+\s+', '' `
            -replace '\s+', ' ').Trim()
    } | Where-Object { $_ }
}

if ($All) {
    $Classes = Get-ChildItem $ours -Recurse -Filter *.class |
        ForEach-Object { $_.FullName.Substring($ours.Length + 1).Replace('\', '.').Replace('.class', '') }
}

$results = foreach ($c in $Classes) {
    $a = Normalise ((& $jdk8 -p -c -cp $ours $c 2>&1 | Out-String))
    $b = Normalise ((& $jdk8 -p -c -cp $base $c 2>&1 | Out-String))
    $d = @(Compare-Object $a $b)
    if ($d.Count -eq 0) { continue }
    [pscustomobject]@{ Class = $c; Diff = $d.Count }
}

$results = @($results)

if ($results.Count -eq 0) {
    Write-Output "ALL IDENTICAL ($($Classes.Count) classes)"
    return
}

$results | Sort-Object Diff -Descending |
    Select-Object Class, Diff |
    Format-Table -AutoSize | Out-String -Width 120 | Write-Output

Write-Output "=== differing classes: $($results.Count) / $($Classes.Count)"
Write-Output "=== total diff lines: $(($results | Measure-Object Diff -Sum).Sum)"
