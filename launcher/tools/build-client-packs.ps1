[CmdletBinding()]
param(
    [string]$ReleaseDir = (Join-Path $PSScriptRoot '..\..\build\release\PhiClient'),
    [string]$OutputDir = (Join-Path $PSScriptRoot '..\build\packs'),
    [string]$SigningKeyPath = (Join-Path $PSScriptRoot '..\.local\feed-private.xml'),
    [string]$PublicKeyPath = (Join-Path $PSScriptRoot '..\keys\feed-public.xml'),
    [string]$FeedBaseUrl = 'https://github.com/Sys-Crashed/PhiClient/releases/download/launcher-client-v{version}/',
    [string]$ClientVersion = '',
    [string]$Channel = 'stable',
    [string]$PublishedAt = '',
    [string]$ReleaseNoteEn = '',
    [string]$ReleaseNoteZh = '',
    [string]$ReleaseNoteJa = ''
)

Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'

function Get-Sha256Hex {
    param([Parameter(Mandatory = $true)][string]$LiteralPath)
    $stream = [IO.File]::OpenRead($LiteralPath)
    try {
        $sha = [Security.Cryptography.SHA256]::Create()
        try {
            return ([BitConverter]::ToString($sha.ComputeHash($stream))).Replace('-', '').ToLowerInvariant()
        } finally {
            $sha.Dispose()
        }
    } finally {
        $stream.Dispose()
    }
}

function Get-BytesSha256 {
    param([Parameter(Mandatory = $true)][byte[]]$Data)
    $sha = [Security.Cryptography.SHA256]::Create()
    try {
        return ([BitConverter]::ToString($sha.ComputeHash($Data))).Replace('-', '').ToLowerInvariant()
    } finally {
        $sha.Dispose()
    }
}

function Get-TextSha256 {
    param([Parameter(Mandatory = $true)][string]$Text)
    return Get-BytesSha256 ([Text.Encoding]::UTF8.GetBytes($Text))
}

function ConvertTo-Base64Text {
    param([AllowNull()][string]$Text)
    if ($null -eq $Text) { $Text = '' }
    return [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($Text))
}

function Get-RelativeFiles {
    param([Parameter(Mandatory = $true)][string]$Root)
    $fullRoot = [IO.Path]::GetFullPath($Root)
    $items = @()
    foreach ($file in (Get-ChildItem -LiteralPath $fullRoot -Recurse -File | Where-Object {
                ($_.Attributes -band [IO.FileAttributes]::ReparsePoint) -eq 0 })) {
        $relative = $file.FullName.Substring($fullRoot.Length).TrimStart('\', '/').Replace('\', '/')
        $items += [pscustomobject]@{
            path   = $relative
            size   = [int64]$file.Length
            sha256 = (Get-Sha256Hex $file.FullName)
        }
    }
    if ($items.Count -eq 0) {
        throw "Pack source contains no files: $fullRoot"
    }
    return Sort-FilesOrdinal $items
}

function Sort-FilesOrdinal {
    param([object[]]$Files)
    $list = New-Object 'System.Collections.Generic.List[object]'
    foreach ($file in $Files) { $list.Add($file) }
    $comparison = [System.Comparison[object]]{
        param($left, $right)
        return [StringComparer]::Ordinal.Compare([string]$left.path, [string]$right.path)
    }
    $list.Sort($comparison)
    return @($list.ToArray())
}

function Get-FilesDigest {
    param([Parameter(Mandatory = $true)][object[]]$Files)
    $builder = New-Object Text.StringBuilder
    foreach ($file in $Files) {
        [void]$builder.Append($file.path).Append("`n").Append($file.size).Append("`n").Append($file.sha256).Append("`n")
    }
    return Get-TextSha256 $builder.ToString()
}

function New-PackRecord {
    param(
        [string]$Role,
        [string]$Version,
        [string]$ExtractDir,
        [string]$SourceDirectory,
        [string]$ArchivePath,
        [object[]]$Files
    )
    $digest = Get-FilesDigest $Files
    $suffix = if ($Role -eq 'client') { "$Version-$($digest.Substring(0, 12))" }
              else { $digest.Substring(0, 12) }
    $id = "$Role-$suffix"
    if (Test-Path -LiteralPath $ArchivePath) {
        Remove-Item -LiteralPath $ArchivePath -Force
    }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::CreateFromDirectory($SourceDirectory, $ArchivePath,
        [IO.Compression.CompressionLevel]::Optimal, $false)
    return [ordered]@{
        id          = $id
        version     = $Version
        size        = [int64](Get-Item -LiteralPath $ArchivePath).Length
        sha256      = (Get-Sha256Hex $ArchivePath)
        downloadUrl = (Split-Path -Leaf $ArchivePath)
        extractDir  = $ExtractDir
        files       = $Files
    }
}

function New-StageDirectory {
    param([string]$Path)
    $full = [IO.Path]::GetFullPath($Path)
    if (Test-Path -LiteralPath $full) {
        Remove-Item -LiteralPath $full -Recurse -Force
    }
    [void][IO.Directory]::CreateDirectory($full)
    return $full
}

function Write-Utf8NoBom {
    param([string]$Path, [string]$Text)
    $encoding = New-Object System.Text.UTF8Encoding($false)
    [IO.File]::WriteAllText($Path, $Text, $encoding)
}

$release = [IO.Path]::GetFullPath($ReleaseDir)
$output = [IO.Path]::GetFullPath($OutputDir)
$packsOutput = Join-Path $output 'packs'
$clientFeedOutput = Join-Path $output 'client'
$stagingOutput = Join-Path $output '.staging'

if (-not [IO.Directory]::Exists($release)) { throw "Release directory does not exist: $release" }
foreach ($required in @(
        'minecraft\1.8.9.jar', 'minecraft\PhiClient.jar', 'libraries', 'natives', 'assets', 'java')) {
    if (-not (Test-Path -LiteralPath (Join-Path $release $required))) {
        throw "Release directory is missing required item: $required"
    }
}
if (-not (Test-Path -LiteralPath $SigningKeyPath)) {
    throw "Signing key is missing: $SigningKeyPath"
}
if (-not (Test-Path -LiteralPath $PublicKeyPath)) {
    throw "Public key is missing: $PublicKeyPath"
}

if ([string]::IsNullOrWhiteSpace($ClientVersion)) {
    $clientSource = Join-Path $PSScriptRoot '..\..\src\main\java\org\dpdns\syscrashed\phiclient\PhiClient.java'
    if (Test-Path -LiteralPath $clientSource) {
        $match = [regex]::Match((Get-Content -LiteralPath $clientSource -Raw -Encoding UTF8),
            'static final String VERSION = "([^"]+)"')
        if ($match.Success) { $ClientVersion = $match.Groups[1].Value }
    }
    if ([string]::IsNullOrWhiteSpace($ClientVersion)) { $ClientVersion = '0.5.1' }
}
if ($publishedAt -eq '') {
    $PublishedAt = [DateTimeOffset]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ',
        [Globalization.CultureInfo]::InvariantCulture)
}
if ($ReleaseNoteEn -eq '') { $ReleaseNoteEn = "PhiClient $ClientVersion - Minecraft 1.8.9." }
if ($ReleaseNoteZh -eq '') { $ReleaseNoteZh = "PhiClient $ClientVersion - Minecraft 1.8.9." }
if ($ReleaseNoteJa -eq '') { $ReleaseNoteJa = "PhiClient $ClientVersion - Minecraft 1.8.9." }

$resolvedBaseUrl = $FeedBaseUrl.Replace('{version}', $ClientVersion)
if (-not $resolvedBaseUrl.EndsWith('/')) { $resolvedBaseUrl += '/' }

[void][IO.Directory]::CreateDirectory($packsOutput)
[void][IO.Directory]::CreateDirectory($clientFeedOutput)
[void][IO.Directory]::CreateDirectory($stagingOutput)

$baseStage = New-StageDirectory (Join-Path $stagingOutput 'base')
Copy-Item -LiteralPath (Join-Path $release 'minecraft\1.8.9.jar') -Destination (Join-Path $baseStage '1.8.9.jar')

$clientStage = New-StageDirectory (Join-Path $stagingOutput 'client')
Copy-Item -LiteralPath (Join-Path $release 'minecraft\PhiClient.jar') -Destination (Join-Path $clientStage 'PhiClient.jar')
$metadata = [ordered]@{
    schemaVersion = 1
    clientVersion = $ClientVersion
    minecraftVersion = '1.8.9'
}
$metadataJson = ($metadata | ConvertTo-Json -Depth 4) + "`n"
Write-Utf8NoBom (Join-Path $clientStage 'client-metadata.json') $metadataJson

$javaFiles = @(Get-RelativeFiles (Join-Path $release 'java'))
$assetFiles = @(Get-RelativeFiles (Join-Path $release 'assets'))
$nativeFiles = @(Get-RelativeFiles (Join-Path $release 'natives'))
$libraryFiles = @(Get-RelativeFiles (Join-Path $release 'libraries'))
$baseFiles = @(Get-RelativeFiles $baseStage)
$clientFiles = @(Get-RelativeFiles $clientStage)

$javaPack = New-PackRecord 'java8-win64' '1.8.0' 'java' (Join-Path $release 'java') `
    (Join-Path $packsOutput "java8-win64-$((Get-FilesDigest $javaFiles).Substring(0,12)).zip") $javaFiles
$assetsPack = New-PackRecord 'assets-1.8' '1.8' 'assets' (Join-Path $release 'assets') `
    (Join-Path $packsOutput "assets-1.8-$((Get-FilesDigest $assetFiles).Substring(0,12)).zip") $assetFiles
$nativesPack = New-PackRecord 'natives-1.8.9-win64' '1.8.9' 'natives' (Join-Path $release 'natives') `
    (Join-Path $packsOutput "natives-1.8.9-win64-$((Get-FilesDigest $nativeFiles).Substring(0,12)).zip") $nativeFiles
$librariesPack = New-PackRecord 'libraries-1.8.9' '1.8.9' 'libraries' (Join-Path $release 'libraries') `
    (Join-Path $packsOutput "libraries-1.8.9-$((Get-FilesDigest $libraryFiles).Substring(0,12)).zip") $libraryFiles
$basePack = New-PackRecord 'base-1.8.9' '1.8.9' 'minecraft' $baseStage `
    (Join-Path $packsOutput "base-1.8.9-$((Get-FilesDigest $baseFiles).Substring(0,12)).zip") $baseFiles
$clientPack = New-PackRecord 'client' $ClientVersion 'minecraft' $clientStage `
    (Join-Path $packsOutput "client-$ClientVersion-$((Get-FilesDigest $clientFiles).Substring(0,12)).zip") $clientFiles

$packs = @($javaPack, $assetsPack, $nativesPack, $librariesPack, $basePack, $clientPack)
$classpath = @()
foreach ($file in $libraryFiles) {
    $classpath += [ordered]@{ packId = $librariesPack.id; path = $file.path }
}
$classpath += [ordered]@{ packId = $basePack.id; path = '1.8.9.jar' }
$classpath += [ordered]@{ packId = $clientPack.id; path = 'PhiClient.jar' }
$releaseNotes = [ordered]@{
    en_US = $ReleaseNoteEn
    zh_CN = $ReleaseNoteZh
    ja_JP = $ReleaseNoteJa
}

$signingRsa = New-Object Security.Cryptography.RSACryptoServiceProvider 2048
$signingRsa.PersistKeyInCsp = $false
$signingRsa.FromXmlString((Get-Content -LiteralPath $SigningKeyPath -Raw))
$derivedPublic = $signingRsa.ToXmlString($false).Trim()
$publishedPublic = ([IO.File]::ReadAllText($PublicKeyPath)).Trim()
if ($derivedPublic -ne $publishedPublic) {
    $signingRsa.Dispose()
    throw 'Signing key does not match launcher/keys/feed-public.xml.'
}

$canonical = New-Object Text.StringBuilder
[void]$canonical.Append("phiclient-feed-v1`n")
[void]$canonical.Append("schemaVersion=1`n")
[void]$canonical.Append("channel=$((ConvertTo-Base64Text $Channel))`n")
[void]$canonical.Append("clientVersion=$((ConvertTo-Base64Text $ClientVersion))`n")
[void]$canonical.Append("minimumLauncherVersion=$((ConvertTo-Base64Text '0.1.0'))`n")
[void]$canonical.Append("publishedAt=$((ConvertTo-Base64Text $PublishedAt))`n")
[void]$canonical.Append("baseUrl=$((ConvertTo-Base64Text $resolvedBaseUrl))`n")
$noteLanguages = New-Object 'System.Collections.Generic.List[string]'
$noteLanguages.Add('en_US'); $noteLanguages.Add('zh_CN'); $noteLanguages.Add('ja_JP')
$noteLanguages.Sort([StringComparer]::Ordinal)
[void]$canonical.Append("releaseNotesCount=$($noteLanguages.Count)`n")
foreach ($language in $noteLanguages) {
    [void]$canonical.Append("releaseNote.language=$((ConvertTo-Base64Text $language))`n")
    [void]$canonical.Append("releaseNote.text=$((ConvertTo-Base64Text $releaseNotes[$language]))`n")
}
[void]$canonical.Append("classpathCount=$($classpath.Count)`n")
foreach ($entry in $classpath) {
    [void]$canonical.Append("classpath.packId=$((ConvertTo-Base64Text $entry.packId))`n")
    [void]$canonical.Append("classpath.path=$((ConvertTo-Base64Text $entry.path))`n")
}
[void]$canonical.Append("packsCount=$($packs.Count)`n")
foreach ($pack in $packs) {
    $sortedFiles = @(Sort-FilesOrdinal $pack.files)
    [void]$canonical.Append("pack.id=$((ConvertTo-Base64Text $pack.id))`n")
    [void]$canonical.Append("pack.version=$((ConvertTo-Base64Text $pack.version))`n")
    [void]$canonical.Append("pack.size=$($pack.size)`n")
    [void]$canonical.Append("pack.sha256=$($pack.sha256.ToLowerInvariant())`n")
    [void]$canonical.Append("pack.downloadUrl=$((ConvertTo-Base64Text $pack.downloadUrl))`n")
    [void]$canonical.Append("pack.extractDir=$((ConvertTo-Base64Text $pack.extractDir))`n")
    [void]$canonical.Append("pack.filesCount=$($sortedFiles.Count)`n")
    foreach ($file in $sortedFiles) {
        [void]$canonical.Append("file.path=$((ConvertTo-Base64Text $file.path))`n")
        [void]$canonical.Append("file.size=$($file.size)`n")
        [void]$canonical.Append("file.sha256=$($file.sha256.ToLowerInvariant())`n")
    }
}
$canonicalBytes = [Text.Encoding]::UTF8.GetBytes($canonical.ToString())
$signature = [Convert]::ToBase64String($signingRsa.SignData($canonicalBytes,
    [Security.Cryptography.CryptoConfig]::MapNameToOID('SHA256')))
$signingRsa.Dispose()

$feed = [ordered]@{
    schemaVersion = 1
    channel = $Channel
    clientVersion = $ClientVersion
    minimumLauncherVersion = '0.1.0'
    publishedAt = $PublishedAt
    baseUrl = $resolvedBaseUrl
    releaseNotes = $releaseNotes
    packs = $packs
    classpath = $classpath
    signature = $signature
}
$feedPath = Join-Path $clientFeedOutput 'stable.json'
Write-Utf8NoBom $feedPath (($feed | ConvertTo-Json -Depth 16) + "`n")

$sumLines = @()
foreach ($pack in $packs) {
    $sumLines += "$($pack.sha256.ToUpperInvariant())  packs/$($pack.id).zip"
}
$sumLines += "$((Get-Sha256Hex $feedPath).ToUpperInvariant())  client/stable.json"
Write-Utf8NoBom (Join-Path $output 'SHA256SUMS.txt') (($sumLines -join "`n") + "`n")

if (Test-Path -LiteralPath $stagingOutput) {
    Remove-Item -LiteralPath $stagingOutput -Recurse -Force
}

Write-Output "Client packs generated for PhiClient $ClientVersion."
Write-Output "Packs: $packsOutput"
Write-Output "Feed:  $feedPath"
$totalBytes = [int64]0
foreach ($pack in $packs) { $totalBytes += [int64]$pack.size }
Write-Output "Pack count: $($packs.Count); total archive bytes: $totalBytes"
