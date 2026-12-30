<#
    Builds Bolomap (a Fabric map mod forked from squaremap).

    Two things make a plain `gradlew build` in place impossible here:

      1. The project lives on a UNC share. gradlew.bat runs through CMD.EXE,
         which does not support UNC working directories and silently falls back
         to the Windows directory, so Gradle finds no build at all.
      2. Fabric Loom refuses to work in a directory whose path contains a
         space, and this share's path has one.

    So the Gradle project is mirrored to a space-free folder on a local drive,
    built there, and the finished jars are copied back beside the source. This
    is the same approach the mcMMO-Fabric mod next door uses.

    Usage:
        powershell -ExecutionPolicy Bypass -File tools\build-mod.ps1
        powershell -ExecutionPolicy Bypass -File tools\build-mod.ps1 -Task clean,build
#>

[CmdletBinding()]
param(
    [string[]] $Task = @('build'),
    [string]   $StageDir = (Join-Path $env:USERPROFILE 'bolomap-build'),
    [switch]   $NoStage
)

$ErrorActionPreference = 'Stop'

# powershell -File hands every argument over as one string, so "clean,build"
# arrives as a single item. Split it back out.
$Task = @($Task | ForEach-Object { $_ -split ',' } | Where-Object { $_ })
if ($Task.Count -eq 0) { $Task = @('build') }

$projectRoot = Split-Path -Parent $PSScriptRoot

if (-not (Test-Path (Join-Path $projectRoot 'settings.gradle.kts'))) {
    throw "Cannot find a Gradle build at $projectRoot"
}

# Java 25 is required: Minecraft 26.x ships Java 25 bytecode and Loom has to read it.
$jdk25 = Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -ErrorAction SilentlyContinue |
         Where-Object { $_.Name -like 'jdk-25*' } |
         Select-Object -First 1
if ($jdk25) {
    $env:JAVA_HOME = $jdk25.FullName
    Write-Host "Java 25: $($jdk25.FullName)"
} else {
    Write-Warning 'No JDK 25 found under Eclipse Adoptium. The build will fail unless one is on PATH.'
}

if ($NoStage) {
    $buildDir = $projectRoot
} else {
    if ($StageDir -match ' ') {
        throw "The staging directory must not contain a space (Loom refuses): $StageDir"
    }
    Write-Host "Staging the Gradle project in $StageDir"
    $null = New-Item -ItemType Directory -Force -Path $StageDir
    $robocopyArgs = @(
        $projectRoot, $StageDir, '/MIR',
        '/XD', '.git', '.gradle', 'build', 'run', 'node_modules', 'out', 'dist',
        '/NFL', '/NDL', '/NJH', '/NJS', '/NP'
    )
    & robocopy.exe @robocopyArgs | Out-Null
    if ($LASTEXITCODE -ge 8) {
        throw "Staging failed: robocopy exit code $LASTEXITCODE"
    }
    $buildDir = $StageDir

    # A .git left behind by an earlier staging run is never refreshed, because /XD
    # keeps /MIR from touching it. indra-git would then stamp the jar with a commit
    # that is weeks out of date, so remove it and let -PcommitHash be the one source.
    $stagedGit = Join-Path $StageDir '.git'
    if (Test-Path -LiteralPath $stagedGit) {
        Write-Host "Removing a stale .git from the staging folder"
        Remove-Item -LiteralPath $stagedGit -Recurse -Force
    }

    # The frontend task only runs `bun run build`; it does not install first, and
    # node_modules is deliberately not mirrored (it is far too slow over SMB).
    $webDir = Join-Path $StageDir 'web'
    if (Test-Path -LiteralPath $webDir) {
        Write-Host "Installing frontend dependencies in $webDir"
        Push-Location $webDir
        try {
            & bun.exe install
            if ($LASTEXITCODE -ne 0) { throw "bun install failed with exit code $LASTEXITCODE." }
        } finally {
            Pop-Location
        }
    }
}

# The staged copy has no .git, so the commit hash and branch are read here and passed in.
# See the Bolomap note in build-logic/src/main/kotlin/ext.kt.
$commitHash = (& git.exe -C $projectRoot rev-parse --short=7 HEAD 2>$null)
$branchName = (& git.exe -C $projectRoot rev-parse --abbrev-ref HEAD 2>$null)
$gradleArgs = @($Task)
if ($commitHash) { $gradleArgs += "-PcommitHash=$commitHash" }
if ($branchName) { $gradleArgs += "-PbranchName=$branchName" }

Push-Location $buildDir
try {
    Write-Host "Running gradlew $($gradleArgs -join ' ')  (in $buildDir)"
    & (Join-Path $buildDir 'gradlew.bat') @gradleArgs
    $code = $LASTEXITCODE
} finally {
    Pop-Location
}

if ($code -ne 0) {
    throw "Gradle failed with exit code $code."
}

# Copy the finished jars back beside the source.
if (-not $NoStage) {
    Get-ChildItem (Join-Path $StageDir 'fabric\build\libs') -Filter *.jar -ErrorAction SilentlyContinue |
        ForEach-Object {
            $target = Join-Path $projectRoot 'fabric\build\libs'
            $null = New-Item -ItemType Directory -Force -Path $target
            Copy-Item $_.FullName $target -Force
        }
}

Write-Host ''
Write-Host 'Built:' -ForegroundColor Green
Get-ChildItem (Join-Path $projectRoot 'fabric\build\libs') -Filter *.jar -ErrorAction SilentlyContinue |
    ForEach-Object { Write-Host ("  {0}  ({1:N0} bytes)" -f $_.Name, $_.Length) }
