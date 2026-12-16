$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot
$driver = Join-Path $PSScriptRoot "web\lib\h2-2.3.232.jar"
if (-not (Test-Path -LiteralPath $driver)) {
    throw "Missing H2 driver: $driver"
}
New-Item -ItemType Directory -Force -Path "web\out" | Out-Null
& javac -encoding UTF-8 -cp $driver -d "web\out" "web\PlacementWeb.java"
if ($LASTEXITCODE -ne 0) { throw "Java compilation failed." }
& java -cp "web\out;web\lib\h2-2.3.232.jar" PlacementWeb @args
if ($LASTEXITCODE -ne 0) { throw "Dashboard stopped with an error." }
