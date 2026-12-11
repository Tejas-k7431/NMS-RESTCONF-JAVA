$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
if (-not (Test-Path "out\RestconfClient.class")) {
    throw "Compiled classes not found. Run .\scripts\compile.ps1 first."
}
java -cp out RestconfClient
