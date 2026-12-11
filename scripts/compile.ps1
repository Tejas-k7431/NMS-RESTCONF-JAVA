$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
New-Item -ItemType Directory -Force "out" | Out-Null
javac -d out src\MockRouter.java src\RestconfClient.java
Write-Host "Compilation successful. Classes are in .\out" -ForegroundColor Green
