$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
Set-Location -LiteralPath $root
$jdk = $null
$tools = Join-Path $root '.tools'
if (Test-Path -LiteralPath $tools) {
    $jdk = Get-ChildItem -LiteralPath $tools -Directory -Filter 'jdk-21*' | Select-Object -First 1
}
if ($jdk) { $env:JAVA_HOME = $jdk.FullName; $env:Path = "$($jdk.FullName)\bin;$env:Path" }
& mvn.cmd -q compile exec:java
if ($LASTEXITCODE -ne 0) { throw 'Application failed. Check Java, Maven and your MySQL connection.' }
