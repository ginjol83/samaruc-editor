# Firma con Authenticode los instaladores de una version (EXE y MSI) para que Windows
# SmartScreen no muestre el aviso de "editor desconocido".
#
# El certificado (.pfx) llega en Base64 por la variable SAMARUC_SIGN_PFX_BASE64 y su
# contrasena por SAMARUC_SIGN_PFX_PASSWORD (secretos del repositorio en CI). Si no estan,
# el script no firma y termina bien: asi el workflow funciona igual sin certificado.
# Con -Required, la falta de certificado es un error.
#
# Uso local:  $env:SAMARUC_SIGN_PFX_BASE64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes('cert.pfx'))
#             $env:SAMARUC_SIGN_PFX_PASSWORD = '...'
#             .\scripts\sign-release.ps1 -Version 1.3.10
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$Version,
    [string]$ReleaseDir = 'release',
    [string]$TimestampUrl = 'http://timestamp.digicert.com',
    [switch]$Required
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Find-SignTool {
    $onPath = Get-Command signtool.exe -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    $kits = Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\10\bin'
    if (Test-Path -LiteralPath $kits) {
        $found = Get-ChildItem -LiteralPath $kits -Recurse -Filter signtool.exe -ErrorAction SilentlyContinue |
            Where-Object { $_.FullName -match '\\x64\\' } |
            Sort-Object FullName -Descending |
            Select-Object -First 1
        if ($found) { return $found.FullName }
    }
    return $null
}

$pfxBase64 = $env:SAMARUC_SIGN_PFX_BASE64
$pfxPassword = $env:SAMARUC_SIGN_PFX_PASSWORD
if ([string]::IsNullOrWhiteSpace($pfxBase64)) {
    if ($Required) { throw 'Falta SAMARUC_SIGN_PFX_BASE64: no se puede firmar.' }
    Write-Host '[sign] Sin certificado (SAMARUC_SIGN_PFX_BASE64 vacio): los instaladores se publican sin firmar.'
    return
}

$root = Split-Path -Parent $PSScriptRoot
$releasePath = if ([System.IO.Path]::IsPathRooted($ReleaseDir)) { $ReleaseDir } else { Join-Path $root $ReleaseDir }
$targets = @(@(
    (Join-Path $releasePath "Samaruc-Setup-$Version.exe"),
    (Join-Path $releasePath "Samaruc-Setup-$Version.msi")
) | Where-Object { Test-Path -LiteralPath $_ })
if ($targets.Count -eq 0) { throw "No hay instaladores de $Version en $releasePath." }

$signTool = Find-SignTool
if (-not $signTool) { throw 'No se encontro signtool.exe (Windows SDK).' }

$pfxFile = Join-Path ([System.IO.Path]::GetTempPath()) ("samaruc-sign-" + [guid]::NewGuid() + '.pfx')
try {
    [System.IO.File]::WriteAllBytes($pfxFile, [Convert]::FromBase64String($pfxBase64))
    foreach ($target in $targets) {
        Write-Host "[sign] Firmando $target"
        $signArgs = @('sign', '/fd', 'SHA256', '/td', 'SHA256', '/tr', $TimestampUrl, '/f', $pfxFile)
        if (-not [string]::IsNullOrEmpty($pfxPassword)) { $signArgs += @('/p', $pfxPassword) }
        & $signTool @($signArgs + @($target))
        if ($LASTEXITCODE -ne 0) { throw "signtool no pudo firmar $target (exit $LASTEXITCODE)." }
        & $signTool verify /pa $target
        if ($LASTEXITCODE -ne 0) { throw "La firma de $target no se verifica (exit $LASTEXITCODE)." }
    }
} finally {
    Remove-Item -LiteralPath $pfxFile -Force -ErrorAction SilentlyContinue
}
Write-Host "[sign] Firmados $($targets.Count) instaladores."
