# Generic build script for Paper plugins. Every project keeps an identical copy.
#
# Reads the Java release from pom.xml (maven.compiler.release) and builds with a JDK
# that can actually compile the project: the current JAVA_HOME, a JDK bundled next to
# this script or its parent, or a system install.
#
# Paper API 26.x is compiled to Java 25 bytecode, so a project whose pom targets 21
# still needs JDK 25 to resolve that dependency. The minimum is therefore 25, not the
# pom's release; --release still produces Java 21 bytecode when the pom asks for it.

Set-Location -LiteralPath $PSScriptRoot

function Get-JdkMajor {
    param([string]$JdkHome)
    $releaseFile = Join-Path $JdkHome "release"
    if (Test-Path $releaseFile) {
        $match = [regex]::Match((Get-Content $releaseFile -Raw), 'JAVA_VERSION="(?:1\.)?(\d+)')
        if ($match.Success) { return [int]$match.Groups[1].Value }
    }
    $java = Join-Path $JdkHome "bin\java.exe"
    if (-not (Test-Path $java)) { $java = Join-Path $JdkHome "bin\java" }
    if (-not (Test-Path $java)) { return $null }
    $output = & $java -version 2>&1 | Out-String
    $match = [regex]::Match($output, 'version "(?:1\.)?(\d+)')
    if ($match.Success) { return [int]$match.Groups[1].Value }
    return $null
}

# ---- Which Java does this project need? ----
if (-not (Test-Path "pom.xml")) {
    Write-Host "No pom.xml found in $PSScriptRoot." -ForegroundColor Red
    exit 1
}

[xml]$pom = Get-Content "pom.xml" -Raw
$release = 21
$configured = $pom.project.properties.'maven.compiler.release'
if (-not $configured) { $configured = $pom.project.properties.'maven.compiler.target' }
if (-not $configured) { $configured = $pom.project.properties.'java.version' }
if ($configured -match '^\s*(\d+)') { $release = [int]$Matches[1] }

# Paper API 26.x class files are Java 25, so 25 is the floor regardless of the
# pom's release. A future pom asking for a newer release raises the floor.
$minimum = [Math]::Max($release, 25)

# ---- Find a suitable JDK ----
$homes = New-Object System.Collections.Generic.List[string]
$seen = New-Object 'System.Collections.Generic.HashSet[string]' ([System.StringComparer]::OrdinalIgnoreCase)

function Add-Home {
    param([string]$Path)
    if (-not $Path -or -not (Test-Path $Path)) { return }
    $resolved = (Resolve-Path $Path).Path
    if ($seen.Add($resolved)) { $homes.Add($resolved) }
}

$parent = Split-Path $PSScriptRoot -Parent
foreach ($root in @($PSScriptRoot, $parent)) {
    if (-not $root -or -not (Test-Path $root)) { continue }
    Add-Home (Join-Path $root "jdk$minimum")
    Get-ChildItem $root -Directory -Filter "jdk*" -ErrorAction SilentlyContinue |
        ForEach-Object { Add-Home $_.FullName }
}

if ($env:JAVA_HOME) { Add-Home $env:JAVA_HOME }

$javaCommand = Get-Command java -ErrorAction SilentlyContinue
if ($javaCommand) {
    Add-Home (Split-Path (Split-Path $javaCommand.Source -Parent) -Parent)
}

foreach ($pattern in @(
        "C:\Program Files\Java\jdk*",
        "C:\Program Files\Eclipse Adoptium\jdk-*",
        "C:\Program Files\Microsoft\jdk-*",
        "C:\Program Files\Amazon Corretto\jdk*",
        "C:\Program Files\Zulu\zulu-*",
        "C:\Program Files\BellSoft\LibericaJDK-*")) {
    Get-ChildItem $pattern -Directory -ErrorAction SilentlyContinue |
        ForEach-Object { Add-Home $_.FullName }
}

$chosen = $null
$chosenMajor = $null
foreach ($jdkHome in $homes) {
    $major = Get-JdkMajor $jdkHome
    if ($null -eq $major -or $major -lt $minimum) { continue }
    if ($null -eq $chosen -or $major -lt $chosenMajor) {
        $chosen = $jdkHome
        $chosenMajor = $major
    }
}

# CI (GitHub Actions) imports the JDK the workflow chose; trust it over local copies.
if ($env:CI -and $env:JAVA_HOME -and (Test-Path $env:JAVA_HOME)) {
    $chosen = (Resolve-Path $env:JAVA_HOME).Path
    $chosenMajor = Get-JdkMajor $chosen
}

if (-not $chosen) {
    Write-Host "No JDK $minimum or newer was found." -ForegroundColor Red
    Write-Host "Install JDK $minimum+, set JAVA_HOME, or place a JDK in '$PSScriptRoot\jdk$minimum'." -ForegroundColor Red
    exit 1
}

$env:JAVA_HOME = $chosen
$env:Path = (Join-Path $chosen "bin") + ";" + $env:Path
Write-Host "Java: $chosen (Java $chosenMajor; pom release $release, minimum $minimum)" -ForegroundColor Cyan

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Write-Host "Maven (mvn) was not found on PATH." -ForegroundColor Red
    exit 1
}

# ---- Build ----
$mvnArgs = @("clean", "package")

# Suppress download progress bars in CI (GitHub Actions)
if ($env:CI) {
    $mvnArgs += "--no-transfer-progress"
}

# Force delete target folder locally to avoid locked file issues
if (-not $env:CI) {
    Remove-Item -Path "target" -Recurse -Force -ErrorAction SilentlyContinue
}

& mvn @mvnArgs

if ($LASTEXITCODE -ne 0) {
    Write-Host "`nBuild failed!" -ForegroundColor Red
    exit $LASTEXITCODE
}

# ---- Post-build cleanup ----
# Maven shade (configured to replace the original artifact by default) leaves behind
# the unshaded "original-*.jar". We just delete that, then ensure only the canonical
# artifactId-version.jar (the shaded final) remains. The script is a no-op if shade
# is not configured.
$version = $pom.project.version
$artifactId = $pom.project.artifactId
$finalName = "$artifactId-$version.jar"

# Remove the unshaded leftover that maven-shade-plugin creates
Get-ChildItem -Path "target" -Filter "original-*.jar" -ErrorAction SilentlyContinue | ForEach-Object {
    Remove-Item -Path $_.FullName -Force
}

# Remove any leftover *-shaded.jar (in case shade was configured to keep both)
Get-ChildItem -Path "target" -Filter "*-shaded.jar" -ErrorAction SilentlyContinue | ForEach-Object {
    Remove-Item -Path $_.FullName -Force
}

# If only the *-shaded.jar exists (shade configured NOT to replace), rename it
if (-not (Test-Path "target/$finalName") -and (Test-Path "target/$artifactId-$version-shaded.jar")) {
    Rename-Item -Path "target/$artifactId-$version-shaded.jar" -NewName $finalName
}

if (Test-Path "target/$finalName") {
    Write-Host "`nFinal JAR: target/$finalName" -ForegroundColor Cyan
    Write-Host "Build successful!" -ForegroundColor Green
    exit 0
} else {
    Write-Host "`nBuild succeeded but final JAR was not found!" -ForegroundColor Red
    exit 1
}
