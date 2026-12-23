$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$androidDir = Split-Path -Parent $scriptDir
$coreSrcDir = Join-Path $androidDir "src\com\yomihub\defectlist\core"
$outDir = Join-Path $scriptDir "out"

$javac = "D:\yh\tools\jdk\bin\javac.exe"
$java = "D:\yh\tools\jdk\bin\java.exe"

if (-not (Test-Path $javac)) {
    throw "javac not found at $javac"
}

if (Test-Path $outDir) {
    Remove-Item -Recurse -Force $outDir
}
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$sources = @()
$sources += Get-ChildItem -Path $coreSrcDir -Filter "*.java" | ForEach-Object { $_.FullName }
$updaterSrc = Join-Path $androidDir "src\com\yomihub\defectlist\update\Updater.java"
if (Test-Path $updaterSrc) {
    $sources += $updaterSrc
}
$sources += Join-Path $scriptDir "CoreTests.java"

Write-Host "Compiling $($sources.Count) Java source files (source/target 8, UTF-8)..."
& $javac -encoding UTF-8 -source 8 -target 8 -Xlint:deprecation -d $outDir $sources
if ($LASTEXITCODE -ne 0) {
    throw "javac failed with exit code $LASTEXITCODE"
}

Write-Host "Running CoreTests..."
& $java "-Dfile.encoding=UTF-8" -cp $outDir CoreTests
if ($LASTEXITCODE -ne 0) {
    throw "CoreTests failed with exit code $LASTEXITCODE"
}
