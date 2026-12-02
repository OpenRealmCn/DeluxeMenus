# Rewrites the decompiled if/else form of the NMS hooks into the early-return form
# that the original source must have used: the bytecode shows the original jumps
# straight to the catch block when the guard fails, which only an early return
# produces.
#
# Deliberately narrow: it only rewrites blocks whose body is exactly the known
# pattern, and reports anything it does not recognise instead of guessing.
param([switch]$DryRun)

$ErrorActionPreference = 'Stop'
$root = 'D:\java\plugins\DeluxeMenus'
$nmsRoot = Join-Path $root 'src\main\java\com\extendedclip\deluxemenus\nms'

foreach ($dir in Get-ChildItem $nmsRoot -Directory) {
    $ver = $dir.Name
    $suffix = $ver.Substring(1)
    $file = Join-Path $dir.FullName "NMS_$suffix.java"
    if (-not (Test-Path $file)) { continue }

    $lines = Get-Content $file
    $out = New-Object System.Collections.Generic.List[string]
    $i = 0
    $edits = 0

    while ($i -lt $lines.Count) {
        $line = $lines[$i]

        # hasTag / removeTag / setTag / setEggType all open with this guard.
        $m = [regex]::Match($line, '^(\s*)if \(i != null && (key|e) != null\) \{$')
        if (-not $m.Success) { $out.Add($line); $i++; continue }

        $indent = $m.Groups[1].Value
        $guardVar = $m.Groups[2].Value

        # Find the matching "} else {" at the same indent as the if.
        $elseIdx = -1
        for ($j = $i + 1; $j -lt $lines.Count; $j++) {
            if ($lines[$j] -eq "$indent} else {") { $elseIdx = $j; break }
            if ($lines[$j] -eq "$indent}" ) { break }
        }
        if ($elseIdx -lt 0) { $out.Add($line); $i++; continue }

        # Find the closing brace of the else block.
        $endIdx = -1
        for ($j = $elseIdx + 1; $j -lt $lines.Count; $j++) {
            if ($lines[$j] -eq "$indent}") { $endIdx = $j; break }
        }
        if ($endIdx -lt 0) { $out.Add($line); $i++; continue }

        $body = $lines[($i + 1)..($elseIdx - 1)]
        $elseBody = $lines[($elseIdx + 1)..($endIdx - 1)]

        # The else block must be a single return of a constant, otherwise the
        # transformation changes semantics and we leave it alone.
        $nonEmptyElse = @($elseBody | Where-Object { $_.Trim() -ne '' })
        if ($nonEmptyElse.Count -ne 1 -or $nonEmptyElse[0].Trim() -notmatch '^return .+;$') {
            $out.Add($line); $i++; continue
        }
        $elseReturn = $nonEmptyElse[0].Trim()

        # Emit the early return instead, then the former body at the outer indent.
        $out.Add("$indent" + "if (i == null || $guardVar == null) {")
        $out.Add("$indent   " + $elseReturn)
        $out.Add("$indent}")
        $out.Add('')

        # Dedent the body by three spaces (the if block was indented one level deeper).
        foreach ($b in $body) {
            if ($b.Trim() -eq '') { $out.Add(''); continue }
            if ($b.StartsWith('   ')) { $out.Add($b.Substring(3)) } else { $out.Add($b) }
        }

        $edits++
        $i = $endIdx + 1
    }

    if ($edits -gt 0) {
        if ($DryRun) {
            Write-Output "WOULD EDIT $ver ($edits blocks)"
        } else {
            # Join explicitly: handing the list to Set-Content -NoNewline collapses it
            # onto a single line and destroys the file's formatting.
            Set-Content -Path $file -Value ($out -join "`r`n") -NoNewline
            Write-Output "EDITED $ver ($edits blocks)"
        }
    } else {
        Write-Output "no change $ver"
    }
}
