param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$Font,

    [Parameter(Mandatory = $true, Position = 1)]
    [string]$Output,

    [Parameter(Position = 2, ValueFromRemainingArguments = $true)]
    [string[]]$Glyphs = @("all")
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$propertiesPath = Join-Path $root "gradle.properties"
$javaHome = $null

if (Test-Path -LiteralPath $propertiesPath) {
    $propertyLine = Get-Content -LiteralPath $propertiesPath -Encoding UTF8 |
        Where-Object { $_ -match '^\s*org\.gradle\.java\.home\s*=' } |
        Select-Object -First 1
    if ($propertyLine) {
        $javaHome = ($propertyLine -replace '^\s*org\.gradle\.java\.home\s*=\s*', '').Trim()
        $javaHome = $javaHome.Replace('\\', '\')
    }
}

if (-not $javaHome -and $env:JAVA_HOME) {
    $javaHome = $env:JAVA_HOME
}
if (-not $javaHome) {
    throw "Java 8 home not found. Set org.gradle.java.home in gradle.properties or JAVA_HOME."
}

$javac = Join-Path $javaHome "bin\javac.exe"
$java = Join-Path $javaHome "bin\java.exe"
if (-not (Test-Path -LiteralPath $javac) -or -not (Test-Path -LiteralPath $java)) {
    throw "Java 8 executables not found under $javaHome"
}

$classes = Join-Path $root "build\tmp\icon-export-tool\classes"
New-Item -ItemType Directory -Force -Path $classes | Out-Null

& $javac -encoding UTF-8 -d $classes (Join-Path $PSScriptRoot "ExportIconSvgs.java")
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$javaArgs = @($Font, $Output)
if ($Glyphs -and $Glyphs.Count -gt 0) {
    $javaArgs += $Glyphs
}

& $java -cp $classes ExportIconSvgs @javaArgs
exit $LASTEXITCODE
