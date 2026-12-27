[CmdletBinding()]
param(
    [ValidateSet('Debug', 'Release')]
    [string]$Configuration = 'Debug'
)

Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$msbuild = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\MSBuild.exe'
if (-not (Test-Path -LiteralPath $msbuild)) { throw "MSBuild for .NET Framework 4.8 was not found: $msbuild" }

& $msbuild (Join-Path $repo 'launcher\PhiLauncher.sln') /t:Build "/p:Configuration=$Configuration" /v:minimal
if ($LASTEXITCODE -ne 0) { throw 'Launcher solution build failed.' }

$tests = Join-Path $repo "launcher\build\bin\$Configuration\Tests\PhiLauncher.Core.Tests.exe"
& $tests
if ($LASTEXITCODE -ne 0) { throw 'Launcher automated checks failed.' }

& (Join-Path $PSScriptRoot 'verify-launcher-assets.ps1') -RepositoryRoot $repo
if ($LASTEXITCODE -ne 0) { throw 'Launcher asset verification failed.' }

$launcher = Join-Path $repo "launcher\build\bin\$Configuration\Launcher\PhiLauncher.exe"
$size = (Get-Item -LiteralPath $launcher).Length
Write-Output "Launcher build passed: $launcher ($size bytes)"
