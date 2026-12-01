<#
.SYNOPSIS
  Packs the HD textures, WAV audio and World 4 levels from your Steam copy of Cyto into one cyto-upgrade.tar.gz
  for the "Full upgrade (HD, WAV, World 4)" Reseam patch.

.DESCRIPTION
  Reads these folders from the game:
      <Cyto>\hd                  2x textures
      <Cyto>\wav                 sound files
      <Cyto>\Levels\iPad\4       World 4 levels
  and writes <OutDir>\cyto-upgrade.tar.gz. In the patcher, choose OutDir as the "Upgrade folder".
  The game folder is found automatically from your Steam installation. Nothing in the game folder is changed.

.NOTES
  Downloaded scripts are blocked by Windows' default policy. Run it with:
      powershell -NoProfile -ExecutionPolicy Bypass -File .\make-cyto-upgrade.ps1
  The newest copy is attached to every release of the patch bundle.

.PARAMETER GameDir   The Cyto folder, if it is not found automatically (for example D:\SteamLibrary\steamapps\common\Cyto).
.PARAMETER OutDir    Where to write the archive. Default: a cyto-upgrade folder inside the current folder.
.PARAMETER NoHd      Leave out the HD textures.
.PARAMETER NoWav     Leave out the WAV audio.
.PARAMETER NoLevels  Leave out the World 4 levels.

.EXAMPLE
  .\make-cyto-upgrade.ps1
.EXAMPLE
  .\make-cyto-upgrade.ps1 -GameDir "D:\SteamLibrary\steamapps\common\Cyto" -OutDir "$env:USERPROFILE\Desktop\cyto-upgrade"
#>
[CmdletBinding()]
param(
    [string]$GameDir,
    [string]$OutDir = (Join-Path (Get-Location) 'cyto-upgrade'),
    [switch]$NoHd,
    [switch]$NoWav,
    [switch]$NoLevels
)

Set-StrictMode -Version 2
$ErrorActionPreference = 'Stop'

$ArchiveName = 'cyto-upgrade.tar.gz'

# What goes in the archive. Marker is a file that must exist in the folder, so a wrong folder is caught early.
$Parts = @(
    [pscustomobject]@{ Name = 'HD textures';  Skip = [bool]$NoHd;     Path = 'hd';             Marker = 'cyto.png' }
    [pscustomobject]@{ Name = 'WAV audio';    Skip = [bool]$NoWav;    Path = 'wav';            Marker = 'Bonus1.wav' }
    [pscustomobject]@{ Name = 'World 4';      Skip = [bool]$NoLevels; Path = 'Levels/iPad/4';  Marker = 'level_4_1.plist' }
)

function Get-SteamLibraries {
    <# Every Steam library folder this PC knows about (from the Steam install and its libraryfolders.vdf). #>
    $roots = New-Object System.Collections.Generic.List[string]
    $steamPaths = New-Object System.Collections.Generic.List[string]

    if ([Environment]::OSVersion.Platform -eq 'Win32NT') {
        foreach ($key in 'HKCU:\Software\Valve\Steam', 'HKLM:\SOFTWARE\WOW6432Node\Valve\Steam', 'HKLM:\SOFTWARE\Valve\Steam') {
            try {
                $props = Get-ItemProperty -Path $key -ErrorAction Stop
                foreach ($name in 'SteamPath', 'InstallPath') {
                    if ($props.PSObject.Properties.Name -contains $name -and $props.$name) { $steamPaths.Add(($props.$name -replace '/', '\')) }
                }
            } catch { }
        }
        foreach ($base in $env:ProgramFiles, ${env:ProgramFiles(x86)}) {
            if ($base) { $steamPaths.Add((Join-Path $base 'Steam')) }
        }
    }

    foreach ($steam in $steamPaths) {
        if (-not $steam) { continue }
        $roots.Add($steam)
        $vdf = Join-Path $steam 'steamapps\libraryfolders.vdf'
        if (Test-Path -LiteralPath $vdf) {
            foreach ($path in ConvertFrom-LibraryFoldersVdf (Get-Content -LiteralPath $vdf -Raw)) { $roots.Add($path) }
        }
    }
    return $roots | Select-Object -Unique
}

function ConvertFrom-LibraryFoldersVdf {
    <# The "path" entries of a libraryfolders.vdf. Backslashes are escaped in the file. #>
    param([string]$Text)
    foreach ($m in [regex]::Matches($Text, '"path"\s+"([^"]+)"')) { $m.Groups[1].Value -replace '\\\\', '\' }
}

function Find-CytoDir {
    $candidates = New-Object System.Collections.Generic.List[string]
    foreach ($library in Get-SteamLibraries) { $candidates.Add((Join-Path $library 'steamapps\common\Cyto')) }
    if ([Environment]::OSVersion.Platform -eq 'Win32NT') {
        # Libraries Steam does not list any more, such as a plain \SteamLibrary folder on another drive.
        foreach ($drive in [System.IO.DriveInfo]::GetDrives()) {
            if ($drive.DriveType -eq 'Fixed' -and $drive.IsReady) {
                $candidates.Add((Join-Path $drive.RootDirectory.FullName 'SteamLibrary\steamapps\common\Cyto'))
                $candidates.Add((Join-Path $drive.RootDirectory.FullName 'Steam\steamapps\common\Cyto'))
            }
        }
    }
    foreach ($candidate in $candidates | Select-Object -Unique) {
        if (Test-Path -LiteralPath (Join-Path $candidate 'hd')) { return $candidate }
    }
    foreach ($candidate in $candidates | Select-Object -Unique) {
        if (Test-Path -LiteralPath $candidate) { return $candidate }
    }
    return $null
}

# A dot-sourced run (. .\make-cyto-upgrade.ps1) only loads the functions; used by the tests.
if ($MyInvocation.InvocationName -eq '.') { return }

# ---- find the game -------------------------------------------------------------------------------------------------
if (-not $GameDir) {
    $GameDir = Find-CytoDir
    if (-not $GameDir) {
        throw "Could not find Cyto in any Steam library. Run again with -GameDir, for example: -GameDir 'D:\SteamLibrary\steamapps\common\Cyto'"
    }
    Write-Host "Found Cyto: $GameDir"
} elseif (-not (Test-Path -LiteralPath $GameDir)) {
    throw "The folder does not exist: $GameDir"
}
$GameDir = (Resolve-Path -LiteralPath $GameDir).Path

# ---- check which parts are there -----------------------------------------------------------------------------------
$include = New-Object System.Collections.Generic.List[string]
foreach ($part in $Parts) {
    if ($part.Skip) { Write-Host ("  skipped   {0}" -f $part.Name); continue }
    $dir = Join-Path $GameDir ($part.Path -replace '/', [IO.Path]::DirectorySeparatorChar)
    if (-not (Test-Path -LiteralPath $dir)) { Write-Warning ("{0}: folder not found ({1}), leaving it out" -f $part.Name, $dir); continue }
    if (-not (Test-Path -LiteralPath (Join-Path $dir $part.Marker))) {
        Write-Warning ("{0}: {1} has no {2}, so it does not look like the game's folder. Leaving it out." -f $part.Name, $dir, $part.Marker)
        continue
    }
    $count = @(Get-ChildItem -LiteralPath $dir -Recurse -File).Count
    Write-Host ("  included  {0,-13} {1} files   {2}" -f $part.Name, $count, $dir)
    $include.Add($part.Path)
}
if ($include.Count -eq 0) { throw 'Nothing to pack. Check -GameDir, or remove the -No switches.' }

# ---- pack ----------------------------------------------------------------------------------------------------------
$tar = Get-Command tar -ErrorAction SilentlyContinue
if (-not $tar) { throw 'tar was not found. Windows 10 (1803) and newer include it; on older Windows, install it or use 7-Zip.' }

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$OutDir = (Resolve-Path -LiteralPath $OutDir).Path
$archive = Join-Path $OutDir $ArchiveName
$temp = Join-Path $OutDir ($ArchiveName + '.partial')
if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Force }

# ustar keeps the headers plain, and the paths are stored with forward slashes, relative to the game folder.
$tarArgs = @('--format=ustar', '--exclude=Thumbs.db', '--exclude=desktop.ini', '--exclude=.DS_Store', '-czf', $temp, '-C', $GameDir) + $include
Write-Host "Packing..."
& $tar.Source @tarArgs
if ($LASTEXITCODE -ne 0) { throw "tar failed with exit code $LASTEXITCODE" }

# ---- verify what was written ---------------------------------------------------------------------------------------
$entries = @(& $tar.Source -tzf $temp)
if ($LASTEXITCODE -ne 0) { throw 'The archive could not be read back. Try again.' }
foreach ($part in $Parts) {
    if ($include -notcontains $part.Path) { continue }
    $marker = "$($part.Path)/$($part.Marker)"
    if (@($entries | Where-Object { ($_ -replace '^\./', '') -eq $marker }).Count -eq 0) {
        Remove-Item -LiteralPath $temp -Force
        throw "The archive is missing $marker. Nothing was written."
    }
}
Move-Item -LiteralPath $temp -Destination $archive -Force

$sizeMb = [math]::Round((Get-Item -LiteralPath $archive).Length / 1MB, 1)
$hash = (Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLower()
Write-Host ''
Write-Host "Done: $archive  ($sizeMb MB, $($entries.Count) entries)"
Write-Host "SHA-256: $hash"
Write-Host ''
Write-Host 'Next: patch the original Cyto APK. Give the patcher this FOLDER as the Upgrade folder -'
Write-Host '      the folder, not the .tar.gz file inside it:'
Write-Host ('      {0}' -f $OutDir)
Write-Host ''
Write-Host '  reseam patch Cyto.apk --bundle cyto-patches.reseam --trust <public key> `'
Write-Host '    --enable "Full upgrade (HD, WAV, World 4)" `'
Write-Host ('    --option "Full upgrade (HD, WAV, World 4).upgradeFolder={0}" `' -f $OutDir)
Write-Host '    --output Cyto-patched.apk'
Write-Host 'In Reseam Manager, copy this folder to the phone and pick it as the Upgrade folder.'
