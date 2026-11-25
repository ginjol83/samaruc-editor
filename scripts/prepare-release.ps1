param(
    [Parameter(Mandatory = $true)]
    [string]$Version,

    [string]$PublishDir = "release/publish"
)

$ErrorActionPreference = "Stop"

function Fail([string]$Message) {
    throw $Message
}

if ($Version -notmatch '^\d+\.\d+\.\d+$') {
    Fail "La version '$Version' no tiene formato X.Y.Z."
}

$root = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..")).Path

$pom = Get-Content -LiteralPath (Join-Path $root "pom.xml") -Raw
$pomMatch = [regex]::Match($pom, '<version>\s*(\d+\.\d+\.\d+)\s*</version>')
if (-not $pomMatch.Success) {
    Fail "No se pudo leer la version del proyecto en pom.xml."
}

$versionTxt = (Get-Content -LiteralPath (Join-Path $root "VERSION.txt") -Raw).Trim()

$releaseScript = Get-Content -LiteralPath (Join-Path $root "build-release.ps1") -Raw
$mainJarMatch = [regex]::Match($releaseScript, "\`$MainJar\s*=\s*'samaruc-(\d+\.\d+\.\d+)\.jar'")
$appVersionMatch = [regex]::Match($releaseScript, "--app-version'\s*,\s*'(\d+\.\d+\.\d+)'")
if (-not $mainJarMatch.Success -or -not $appVersionMatch.Success) {
    Fail "No se pudieron leer las versiones de build-release.ps1."
}

$versions = @(
    @{ Source = "pom.xml"; Value = $pomMatch.Groups[1].Value },
    @{ Source = "VERSION.txt"; Value = $versionTxt },
    @{ Source = "build-release.ps1 (`$MainJar)"; Value = $mainJarMatch.Groups[1].Value },
    @{ Source = "build-release.ps1 (--app-version)"; Value = $appVersionMatch.Groups[1].Value }
)

foreach ($entry in $versions) {
    if ($entry.Value -ne $Version) {
        Fail "Version incoherente: $($entry.Source) dice $($entry.Value), se esperaba $Version."
    }
}

$changelogLines = @(Get-Content -LiteralPath (Join-Path $root "CHANGELOG.md") -Encoding UTF8)
$versionPattern = '^##\s+' + [regex]::Escape($Version) + '(\s|$)'
$start = -1
for ($i = 0; $i -lt $changelogLines.Count; $i++) {
    if ($changelogLines[$i] -match $versionPattern) {
        $start = $i
        break
    }
}
if ($start -lt 0) {
    Fail "CHANGELOG.md no contiene una seccion para la version $Version."
}

$end = $changelogLines.Count
for ($i = $start + 1; $i -lt $changelogLines.Count; $i++) {
    if ($changelogLines[$i] -match '^##\s+') {
        $end = $i
        break
    }
}
$notes = ($changelogLines[$start..($end - 1)] -join [Environment]::NewLine).Trim()

$publishPath = Join-Path $root $PublishDir
if (Test-Path -LiteralPath $publishPath) {
    Remove-Item -LiteralPath $publishPath -Recurse -Force
}
New-Item -ItemType Directory -Path $publishPath -Force | Out-Null

$jarCandidates = @(
    (Join-Path $root "release/input/samaruc-$Version.jar"),
    (Join-Path $root "target/samaruc-$Version.jar")
)
$jarSource = $jarCandidates | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
if (-not $jarSource) {
    Fail "No se encontro samaruc-$Version.jar en release/input ni en target."
}
Copy-Item -LiteralPath $jarSource -Destination (Join-Path $publishPath "samaruc-$Version.jar")

$exeSource = Join-Path $root "release/Samaruc-Setup-$Version.exe"
if (-not (Test-Path -LiteralPath $exeSource)) {
    Fail "No se encontro release/Samaruc-Setup-$Version.exe."
}
Copy-Item -LiteralPath $exeSource -Destination (Join-Path $publishPath "Samaruc-Setup-$Version.exe")

$msiCandidates = @(
    (Join-Path $root "release/Samaruc-Setup-$Version.msi"),
    (Join-Path $root "release/Samaruc-$Version.msi")
)
$msiSource = $msiCandidates | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
if (-not $msiSource) {
    Fail "No se encontro el MSI de la version $Version en release."
}
Copy-Item -LiteralPath $msiSource -Destination (Join-Path $publishPath "Samaruc-Setup-$Version.msi")

$notesPath = Join-Path $publishPath "RELEASE_NOTES.md"
[System.IO.File]::WriteAllText(
    $notesPath,
    $notes + [Environment]::NewLine,
    (New-Object System.Text.UTF8Encoding($false))
)

Get-ChildItem -LiteralPath $publishPath -File | Select-Object Name, Length | Format-Table -AutoSize
Write-Output "Artefactos preparados en $PublishDir"
