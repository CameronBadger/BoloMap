<#
    Starts a throwaway Fabric server with the freshly built Bolomap jar, so the
    mod can be proven to load rather than only to compile.

    The server lives outside the project, in a space-free local folder, because
    Minecraft servers and UNC shares do not mix. Nothing here touches the real
    server.

    Set it up once by placing in <ServerDir>:
        fabric-server-launch.jar   (meta.fabricmc.net server launcher)
        mods\fabric-api-*.jar
        mods\bolomap-fabric-*.jar
        eula.txt with eula=true
        server.properties

    Usage:
        powershell -ExecutionPolicy Bypass -File tools\run-test-server.ps1
#>

[CmdletBinding()]
param(
    [string] $ServerDir = (Join-Path $env:USERPROFILE 'bolomap-test'),
    [string] $Memory    = '2G'
)

$ErrorActionPreference = 'Stop'

if (-not (Test-Path -LiteralPath $ServerDir)) {
    throw "No test server at '$ServerDir'."
}

$launcher = Join-Path $ServerDir 'fabric-server-launch.jar'
if (-not (Test-Path -LiteralPath $launcher)) {
    throw "No fabric-server-launch.jar in '$ServerDir'."
}

$jdk25 = Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -ErrorAction SilentlyContinue |
         Where-Object { $_.Name -like 'jdk-25*' } |
         Select-Object -First 1
if (-not $jdk25) { throw 'No JDK 25 found under Eclipse Adoptium.' }

$java = Join-Path $jdk25.FullName 'bin\java.exe'
Write-Host "Java:   $java"
Write-Host "Server: $ServerDir"
Write-Host 'Mods:'
Get-ChildItem (Join-Path $ServerDir 'mods') -Filter *.jar | ForEach-Object { Write-Host "  $($_.Name)" }
Write-Host ''

Push-Location $ServerDir
try {
    & $java "-Xmx$Memory" -jar 'fabric-server-launch.jar' nogui
} finally {
    Pop-Location
}
