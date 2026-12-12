# Windows launcher: loads .env.local (if present) and starts the app.
Set-Location $PSScriptRoot
if (Test-Path .env.local) {
  Get-Content .env.local | Where-Object { $_ -match '^\s*[^#].*=' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    Set-Item -Path "Env:$($name.Trim())" -Value $value.Trim()
  }
}
mvn -DskipTests spring-boot:run
