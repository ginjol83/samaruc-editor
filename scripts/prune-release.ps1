[CmdletBinding()]
param(
    # Carpeta de la app-image (la que contiene libs/), p. ej. release/Samaruc/app.
    [Parameter(Mandatory = $true)][string]$AppDir,
    # Fichero de reglas; por defecto scripts/release-prune.txt junto a este script.
    [string]$RulesFile = '',
    # Solo lista lo que se borraria.
    [switch]$WhatIf
)

# Aplica las reglas de poda de release-prune.txt sobre una app-image ya montada.
# Compatible con Windows PowerShell 5.1.

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Get-NormalizedPath {
    param([string]$Path)
    return [System.IO.Path]::GetFullPath($Path).TrimEnd('\', '/')
}

function Get-ItemSize {
    param([System.IO.FileSystemInfo]$Item)
    if ($Item -is [System.IO.DirectoryInfo]) {
        $sum = (Get-ChildItem -LiteralPath $Item.FullName -Recurse -File -Force -ErrorAction SilentlyContinue |
            Measure-Object -Property Length -Sum).Sum
        if ($null -eq $sum) { return 0 }
        return [long]$sum
    }
    return [long]$Item.Length
}

# En PowerShell 5.1 $PSScriptRoot no esta disponible en los valores por defecto de param().
if ($RulesFile -eq '') { $RulesFile = Join-Path $PSScriptRoot 'release-prune.txt' }

if (!(Test-Path -LiteralPath $AppDir -PathType Container)) { throw "No existe la carpeta de la app: $AppDir" }
if (!(Test-Path -LiteralPath $RulesFile -PathType Leaf))   { throw "No existe el fichero de reglas: $RulesFile" }

$appRoot = Get-NormalizedPath $AppDir
$deleteRules = New-Object System.Collections.Generic.List[object]
$keepPaths   = New-Object System.Collections.Generic.List[string]

foreach ($rawLine in Get-Content -LiteralPath $RulesFile -Encoding UTF8) {
    $line = $rawLine.Trim()
    if ($line -eq '' -or $line.StartsWith('#')) { continue }
    if ($line.Contains('..')) { throw "Regla no permitida (sale de la app): $line" }

    if ($line.StartsWith('!')) {
        $relative = $line.Substring(1).Trim().TrimEnd('/') -replace '/', '\'
        $keepPath = Join-Path $appRoot $relative
        # GetFullPath de .NET Framework rechaza los comodines: esas rutas se dejan tal cual.
        if ($relative.IndexOfAny([char[]]'*?') -lt 0) { $keepPath = Get-NormalizedPath $keepPath }
        $keepPaths.Add($keepPath)
        continue
    }
    $directoriesOnly = $line.EndsWith('/')
    $relative = $line.TrimEnd('/') -replace '/', '\'
    $deleteRules.Add([pscustomobject]@{ Rule = $line; Pattern = (Join-Path $appRoot $relative); DirectoriesOnly = $directoriesOnly })
}

function Test-IsKept {
    param([string]$FullPath, [string]$RulePattern)
    foreach ($keep in $keepPaths) {
        # Una regla de borrado mas especifica que la ruta protegida (que vive dentro de ella)
        # no queda bloqueada: asi "!libsrc/_DEVELOPMENT" + "libsrc/_DEVELOPMENT/*/" poda dentro.
        if ($RulePattern.StartsWith($keep + '\', [System.StringComparison]::OrdinalIgnoreCase)) { continue }
        # Las rutas protegidas admiten comodines (p. ej. lib/c64-*.o).
        if ($keep.IndexOfAny([char[]]'*?') -ge 0) {
            if ($FullPath -like $keep) { return $true }
            continue
        }
        # Se conserva la ruta protegida, lo que cuelga de ella y sus antecesores
        # (borrar un antecesor se llevaria por delante la ruta protegida).
        if ($FullPath -ieq $keep) { return $true }
        if ($FullPath.StartsWith($keep + '\', [System.StringComparison]::OrdinalIgnoreCase)) { return $true }
        if ($keep.StartsWith($FullPath + '\', [System.StringComparison]::OrdinalIgnoreCase)) { return $true }
    }
    return $false
}

[long]$freed = 0
$removed = 0
foreach ($rule in $deleteRules) {
    # Get-Item resuelve los comodines a los propios elementos; Get-ChildItem listaria el
    # contenido de una carpeta en vez de la carpeta.
    $found = @(Get-Item -Path $rule.Pattern -Force -ErrorAction SilentlyContinue)
    if ($rule.DirectoriesOnly) { $found = @($found | Where-Object { $_.PSIsContainer }) }
    if ($found.Count -eq 0) {
        Write-Warning "[prune] La regla no coincide con nada: $($rule.Rule)"
        continue
    }
    foreach ($item in $found) {
        $full = Get-NormalizedPath $item.FullName
        if (-not $full.StartsWith($appRoot + '\', [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "Ruta fuera de la app: $full"
        }
        if (Test-IsKept -FullPath $full -RulePattern $rule.Pattern) { continue }
        if (!(Test-Path -LiteralPath $full)) { continue }

        $size = Get-ItemSize $item
        $freed += $size
        $removed++
        if ($WhatIf) {
            Write-Host ("[prune] (simulado) {0,8:N1} MB  {1}" -f ($size / 1MB), $full.Substring($appRoot.Length + 1))
        } else {
            Remove-Item -LiteralPath $full -Recurse -Force
        }
    }
}

$verb = if ($WhatIf) { 'Se liberarian' } else { 'Liberados' }
Write-Host ("[prune] {0} {1:N1} MB en {2} elementos" -f $verb, ($freed / 1MB), $removed)
