[CmdletBinding()]
param(
    [string]$Configuration = 'Release',
    [string]$OutputDir = (Join-Path $PSScriptRoot '..\build\release'),
    [string]$Version = '',
    [string]$SigningKeyPath = (Join-Path $PSScriptRoot '..\.local\feed-private.xml'),
    [string]$PublicKeyPath = (Join-Path $PSScriptRoot '..\keys\feed-public.xml'),
    [string]$DownloadUrl = 'https://github.com/Sys-Crashed/PhiClient/releases/download/launcher-v{version}/PhiLauncher.exe',
    [string]$PublishedAt = '',
    [string]$ReleaseNoteEn = '',
    [string]$ReleaseNoteZh = '',
    [string]$ReleaseNoteJa = ''
)

Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'

function Get-Sha256Hex {
    param([string]$LiteralPath)
    $stream = [IO.File]::OpenRead($LiteralPath)
    try {
        $sha = [Security.Cryptography.SHA256]::Create()
        try {
            return ([BitConverter]::ToString($sha.ComputeHash($stream))).Replace('-', '').ToLowerInvariant()
        } finally { $sha.Dispose() }
    } finally { $stream.Dispose() }
}

function ConvertTo-Base64Text {
    param([AllowNull()][string]$Text)
    if ($null -eq $Text) { $Text = '' }
    return [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($Text))
}

function Write-Utf8NoBom {
    param([string]$Path, [string]$Text)
    $encoding = New-Object System.Text.UTF8Encoding($false)
    [IO.File]::WriteAllText($Path, $Text, $encoding)
}

$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$solution = Join-Path $repo 'launcher\PhiLauncher.sln'
$msbuild = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\MSBuild.exe'
if (-not (Test-Path -LiteralPath $msbuild)) { throw "MSBuild for .NET Framework 4.8 was not found: $msbuild" }
if (-not (Test-Path -LiteralPath $SigningKeyPath)) { throw "Signing key is missing: $SigningKeyPath" }
if (-not (Test-Path -LiteralPath $PublicKeyPath)) { throw "Public key is missing: $PublicKeyPath" }

& $msbuild $solution /t:Rebuild "/p:Configuration=$Configuration" /v:minimal
if ($LASTEXITCODE -ne 0) { throw "Launcher solution build failed." }

$tests = Join-Path $repo "launcher\build\bin\$Configuration\Tests\PhiLauncher.Core.Tests.exe"
& $tests
if ($LASTEXITCODE -ne 0) { throw "Launcher automated checks failed." }

& (Join-Path $PSScriptRoot 'verify-launcher-assets.ps1') -RepositoryRoot $repo
if ($LASTEXITCODE -ne 0) { throw "Launcher asset verification failed." }

if ([string]::IsNullOrWhiteSpace($Version)) {
    $constants = [IO.File]::ReadAllText((Join-Path $repo 'launcher\src\PhiLauncher.Core\CoreContracts.cs'))
    $match = [regex]::Match($constants, 'LauncherVersion\s*=\s*"([^"]+)"')
    if ($match.Success) { $Version = $match.Groups[1].Value }
    if ([string]::IsNullOrWhiteSpace($Version)) { $Version = '0.1.0' }
}

$sourceExe = Join-Path $repo "launcher\build\bin\$Configuration\Launcher\PhiLauncher.exe"
if (-not (Test-Path -LiteralPath $sourceExe)) { throw "Built launcher executable was not found: $sourceExe" }
$size = (Get-Item -LiteralPath $sourceExe).Length
if ($size -gt 15MB) { throw "Launcher executable exceeds the 15 MB target: $size bytes." }

$output = [IO.Path]::GetFullPath($OutputDir)
$feedDirectory = Join-Path $output 'launcher'
[void][IO.Directory]::CreateDirectory($feedDirectory)
$targetExe = Join-Path $output 'PhiLauncher.exe'
Copy-Item -LiteralPath $sourceExe -Destination $targetExe -Force
$exeHash = Get-Sha256Hex $targetExe
$exeSize = (Get-Item -LiteralPath $targetExe).Length

if ([string]::IsNullOrWhiteSpace($PublishedAt)) {
    $PublishedAt = [DateTimeOffset]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ',
        [Globalization.CultureInfo]::InvariantCulture)
}
if ([string]::IsNullOrWhiteSpace($ReleaseNoteEn)) { $ReleaseNoteEn = "PhiClient Launcher $Version." }
if ([string]::IsNullOrWhiteSpace($ReleaseNoteZh)) { $ReleaseNoteZh = "PhiClient Launcher $Version." }
if ([string]::IsNullOrWhiteSpace($ReleaseNoteJa)) { $ReleaseNoteJa = "PhiClient Launcher $Version." }
$resolvedDownloadUrl = $DownloadUrl.Replace('{version}', $Version)

$rsa = New-Object Security.Cryptography.RSACryptoServiceProvider 2048
$rsa.PersistKeyInCsp = $false
$rsa.FromXmlString((Get-Content -LiteralPath $SigningKeyPath -Raw))
$derivedPublic = $rsa.ToXmlString($false).Trim()
$publishedPublic = ([IO.File]::ReadAllText($PublicKeyPath)).Trim()
if ($derivedPublic -ne $publishedPublic) {
    $rsa.Dispose()
    throw 'Signing key does not match launcher/keys/feed-public.xml.'
}

$notes = [ordered]@{
    en_US = $ReleaseNoteEn
    zh_CN = $ReleaseNoteZh
    ja_JP = $ReleaseNoteJa
}
$languages = New-Object 'System.Collections.Generic.List[string]'
$languages.Add('en_US'); $languages.Add('zh_CN'); $languages.Add('ja_JP')
$languages.Sort([StringComparer]::Ordinal)
$canonical = New-Object Text.StringBuilder
[void]$canonical.Append("phiclient-feed-v1`n")
[void]$canonical.Append("schemaVersion=1`n")
[void]$canonical.Append("channel=$((ConvertTo-Base64Text 'stable'))`n")
[void]$canonical.Append("launcherVersion=$((ConvertTo-Base64Text $Version))`n")
[void]$canonical.Append("minimumVersion=$((ConvertTo-Base64Text '0.1.0'))`n")
[void]$canonical.Append("publishedAt=$((ConvertTo-Base64Text $PublishedAt))`n")
[void]$canonical.Append("downloadUrl=$((ConvertTo-Base64Text $resolvedDownloadUrl))`n")
[void]$canonical.Append("size=$exeSize`n")
[void]$canonical.Append("sha256=$($exeHash.ToLowerInvariant())`n")
[void]$canonical.Append("releaseNotesCount=$($languages.Count)`n")
foreach ($language in $languages) {
    [void]$canonical.Append("releaseNote.language=$((ConvertTo-Base64Text $language))`n")
    [void]$canonical.Append("releaseNote.text=$((ConvertTo-Base64Text $notes[$language]))`n")
}
$signature = [Convert]::ToBase64String($rsa.SignData(
    [Text.Encoding]::UTF8.GetBytes($canonical.ToString()),
    [Security.Cryptography.CryptoConfig]::MapNameToOID('SHA256')))
$rsa.Dispose()

$feed = [ordered]@{
    schemaVersion = 1
    channel = 'stable'
    launcherVersion = $Version
    minimumVersion = '0.1.0'
    publishedAt = $PublishedAt
    downloadUrl = $resolvedDownloadUrl
    size = [int64]$exeSize
    sha256 = $exeHash
    releaseNotes = $notes
    signature = $signature
}
$feedPath = Join-Path $feedDirectory 'stable.json'
Write-Utf8NoBom $feedPath (($feed | ConvertTo-Json -Depth 10) + "`n")

& $tests --verify-launcher-feed $feedPath $PublicKeyPath
if ($LASTEXITCODE -ne 0) { throw "Generated launcher feed failed signature verification." }

$sums = @(
    "$($exeHash.ToUpperInvariant())  PhiLauncher.exe",
    "$((Get-Sha256Hex $feedPath).ToUpperInvariant())  launcher/stable.json"
)
Write-Utf8NoBom (Join-Path $output 'SHA256SUMS.txt') (($sums -join "`n") + "`n")

Write-Output "Packaged PhiLauncher $Version."
Write-Output "Executable: $targetExe ($exeSize bytes, SHA-256 $exeHash)"
Write-Output "Feed:       $feedPath"
