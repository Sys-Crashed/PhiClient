<#
.SYNOPSIS
Normalizes downloaded line SVG icons to the PhiClient stroke weight.

.DESCRIPTION
Converts filled-outline line icons (typically 6.25% stroke) by adding a proportional rounded
stroke, resulting in the same 8.25% visual weight as the existing PhiClient icon family.
Stroke-based SVGs are normalized to 8.25% directly. Output files are written as new SVG files.

.EXAMPLE
.\tools\normalize-icon-svgs.ps1 D:\Downloads\puzzle-line-round.svg `
    src\main\resources\assets\phiclient\images\icon-modules.svg

.EXAMPLE
.\tools\normalize-icon-svgs.ps1 D:\Downloads\icons build\tmp\normalized-icons -Recursive
#>
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$InputPath,

    [Parameter(Mandatory = $true, Position = 1)]
    [string]$Output,

    [Parameter(Position = 2)]
    [string]$Name,

    [switch]$Recursive,

    [switch]$Force
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$propertiesPath = Join-Path $root "gradle.properties"
$configuredJavaHome = $null

if (Test-Path -LiteralPath $propertiesPath) {
    $propertyLine = Get-Content -LiteralPath $propertiesPath -Encoding UTF8 |
        Where-Object { $_ -match '^\s*org\.gradle\.java\.home\s*=' } |
        Select-Object -First 1
    if ($propertyLine) {
        $configuredJavaHome = ($propertyLine -replace '^\s*org\.gradle\.java\.home\s*=\s*', '').Trim()
        $configuredJavaHome = $configuredJavaHome.Replace('\\', '\')
    }
}

function Test-Java8Home([string]$candidate) {
    if ([string]::IsNullOrWhiteSpace($candidate)) {
        return $false
    }
    $candidateJava = Join-Path $candidate "bin\java.exe"
    $candidateJavac = Join-Path $candidate "bin\javac.exe"
    if (-not (Test-Path -LiteralPath $candidateJava) -or
            -not (Test-Path -LiteralPath $candidateJavac)) {
        return $false
    }
    $ErrorActionPreference = "Continue"
    try {
        $versionText = (& $candidateJava -version 2>&1 | Out-String)
        $exitCode = $LASTEXITCODE
    } catch {
        return $false
    }
    return $exitCode -eq 0 -and $versionText -match 'version "1\.8\.'
}

$candidates = New-Object System.Collections.Generic.List[string]
if ($configuredJavaHome) { $candidates.Add($configuredJavaHome) }
if ($env:JAVA_HOME) { $candidates.Add($env:JAVA_HOME) }

$searchRoots = New-Object System.Collections.Generic.List[string]
if ($env:USERPROFILE) {
    $searchRoots.Add((Join-Path $env:USERPROFILE ".jdks"))
}
if ($env:ProgramFiles) {
    $searchRoots.Add((Join-Path $env:ProgramFiles "Java"))
    $searchRoots.Add((Join-Path $env:ProgramFiles "Eclipse Adoptium"))
    $searchRoots.Add((Join-Path $env:ProgramFiles "Zulu"))
}
$programFilesX86 = [Environment]::GetEnvironmentVariable("ProgramFiles(x86)")
if ($programFilesX86) {
    $searchRoots.Add((Join-Path $programFilesX86 "Java"))
}
foreach ($searchRoot in $searchRoots) {
    if (-not $searchRoot -or -not (Test-Path -LiteralPath $searchRoot)) {
        continue
    }
    Get-ChildItem -LiteralPath $searchRoot -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match '(?i)(1\.8|jdk-?8|zulu-?8)' } |
        Sort-Object Name -Descending |
        ForEach-Object { $candidates.Add($_.FullName) }
}

$javaCommand = Get-Command "java.exe" -ErrorAction SilentlyContinue
if ($javaCommand -and $javaCommand.Source) {
    $javaRoot = Split-Path -Parent (Split-Path -Parent $javaCommand.Source)
    $candidates.Add($javaRoot)
}

$javaHome = $null
foreach ($candidate in $candidates) {
    if (Test-Java8Home $candidate) {
        $javaHome = $candidate
        break
    }
}
if (-not $javaHome) {
    throw "Java 8 home not found. Set org.gradle.java.home in gradle.properties or JAVA_HOME."
}

$javac = Join-Path $javaHome "bin\javac.exe"
$java = Join-Path $javaHome "bin\java.exe"

$classes = Join-Path $root "build\tmp\icon-normalize-tool\classes"
New-Item -ItemType Directory -Force -Path $classes | Out-Null

& $javac -encoding UTF-8 -d $classes (Join-Path $PSScriptRoot "NormalizeIconSvgs.java")
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$javaArgs = @($InputPath, $Output)
if ($Name) {
    $javaArgs += @("--name", $Name)
}
if ($Recursive) {
    $javaArgs += "--recursive"
}
if ($Force) {
    $javaArgs += "--force"
}

& $java -cp $classes NormalizeIconSvgs @javaArgs
exit $LASTEXITCODE
