param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]] $MavenArgs
)

$ErrorActionPreference = 'Stop'
$propertiesFile = Join-Path $PSScriptRoot 'maven-wrapper.properties'
$properties = @{}
Get-Content -LiteralPath $propertiesFile | ForEach-Object {
    if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
        $properties[$matches[1]] = $matches[2]
    }
}

$distributionUrl = $properties['distributionUrl']
$expectedSha512 = $properties['distributionSha512Sum']
if (-not $distributionUrl -or -not $expectedSha512) {
    throw "distributionUrl and distributionSha512Sum must be set in $propertiesFile"
}

$archiveName = [IO.Path]::GetFileName(([Uri]$distributionUrl).AbsolutePath)
$distributionName = $archiveName -replace '-bin\.zip$', ''
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$cacheRoot = Join-Path $projectRoot 'target\maven-bootstrap'
$mavenHome = Join-Path $cacheRoot $distributionName
$mavenCommand = Join-Path $mavenHome 'bin\mvn.cmd'

if (-not (Test-Path -LiteralPath $mavenCommand)) {
    New-Item -ItemType Directory -Force -Path $cacheRoot | Out-Null
    $archivePath = Join-Path $cacheRoot $archiveName
    try {
        Write-Host "Downloading Apache Maven from $distributionUrl"
        Invoke-WebRequest -Uri $distributionUrl -OutFile $archivePath
        $actualSha512 = (Get-FileHash -LiteralPath $archivePath -Algorithm SHA512).Hash.ToLowerInvariant()
        if ($actualSha512 -ne $expectedSha512.ToLowerInvariant()) {
            throw "Maven archive checksum mismatch. Expected $expectedSha512, got $actualSha512"
        }
        Expand-Archive -LiteralPath $archivePath -DestinationPath $cacheRoot -Force
    }
    finally {
        Remove-Item -LiteralPath $archivePath -Force -ErrorAction SilentlyContinue
    }
}

if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $jdkHome = $null
    foreach ($pathEntry in ($env:Path -split ';')) {
        $candidate = $pathEntry.Trim().TrimEnd('\')
        if ((Test-Path -LiteralPath (Join-Path $candidate 'bin\java.exe')) -and
            (Test-Path -LiteralPath (Join-Path $candidate 'bin\javac.exe'))) {
            $jdkHome = $candidate
            break
        }
    }
    if (-not $jdkHome) {
        throw 'A JDK is required. Set JAVA_HOME to a JDK 17 installation before running Maven.'
    }
    $env:JAVA_HOME = $jdkHome
    $env:Path = (Join-Path $jdkHome 'bin') + ';' + $env:Path
}

& $mavenCommand @MavenArgs
exit $LASTEXITCODE
