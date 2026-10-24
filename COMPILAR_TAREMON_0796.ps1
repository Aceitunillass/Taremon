# Taremon Shores 0.7.9.6 - builder Windows (Java 21, Gradle 8.12)
# Does not change the save, Minecraft instance, or mods folder.
[CmdletBinding()]
param([ValidateRange(1,6)][int]$Intentos = 3, [switch]$SinTests)
# Native Gradle and Java tools may legitimately write to stderr; use explicit exit codes.
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$wrapper = Join-Path $root 'gradlew.bat'
$properties = Join-Path $root 'gradle\wrapper\gradle-wrapper.properties'
$logs = Join-Path $root 'COMPILACION_LOGS'
$output = Join-Path $root 'JARS_COMPILADOS'
New-Item -ItemType Directory -Force -Path $logs, $output | Out-Null
if (-not (Test-Path $wrapper) -or -not (Test-Path $properties)) {
  throw 'Coloca este .ps1 en la raiz del source, junto a gradlew.bat y build.gradle.'
}
Push-Location $root
try {
  $javaText = (& java -version 2>&1 | Out-String)
  if ($LASTEXITCODE -ne 0 -or $javaText -notmatch 'version "21[\.]') {
    throw 'No se encontro Java 21. Instala JDK 21 y verifica que java -version muestre version 21.'
  }
  Write-Host "JAVA OK: $($javaText.Split([Environment]::NewLine)[0])"
  $argsBuild = @('--no-daemon', '--stacktrace', '--console=plain', '-PwithPsychology', 'clean', 'assemble')
  $built = $false
  $methods = @('wrapper', 'official-mirror', 'local-zip', 'installed-gradle')
  $originalProperties = [System.IO.File]::ReadAllText($properties)
  function Run-Gradle([string]$method, [int]$attempt) {
    $logName = "compilar_${method}_${attempt}.log"
    $logPath = Join-Path $logs $logName
    Write-Host "Ejecutando: $method intento $attempt. Registro: $logPath"
    if ($method -eq 'installed-gradle') {
      $cmd = Get-Command gradle -ErrorAction SilentlyContinue
      if ($null -eq $cmd) { return 127 }
      $verText = (& gradle --version 2>&1 | Out-String)
      if ($verText -notmatch 'Gradle 8\.12(?:\s|$)') { return 127 }
      & gradle @argsBuild 2>&1 | Tee-Object -FilePath $logPath | Out-Host
    } else {
      & $wrapper @argsBuild 2>&1 | Tee-Object -FilePath $logPath | Out-Host
    }
    return [int]$LASTEXITCODE
  }
  foreach ($method in $methods) {
    if ($built) { break }
    try {
      [System.IO.File]::WriteAllText($properties, $originalProperties)
      if ($method -eq 'official-mirror') {
        $replacement = 'distributionUrl=https\://downloads.gradle.org/distributions/gradle-8.12-bin.zip'
        $changed = [regex]::Replace($originalProperties, '(?m)^distributionUrl=.*$', $replacement)
        [System.IO.File]::WriteAllText($properties, $changed)
      } elseif ($method -eq 'local-zip') {
        $localZip = Join-Path $root 'gradle-8.12-bin.zip'
        if (-not (Test-Path $localZip)) { continue }
        $localUri = ([System.Uri]$localZip).AbsoluteUri
        $changed = [regex]::Replace($originalProperties, '(?m)^distributionUrl=.*$', "distributionUrl=$localUri")
        [System.IO.File]::WriteAllText($properties, $changed)
      }
      for ($i=1; $i -le $Intentos; $i++) {
        if ((Run-Gradle $method $i) -eq 0) { $built = $true; break }
      }
    } finally {
      [System.IO.File]::WriteAllText($properties, $originalProperties)
    }
  }
  if (-not $built) {
    Write-Host 'No se han construido JAR. Revisa COMPILACION_LOGS y comprueba acceso a repositorios NeoForge/Maven/Gradle.' -ForegroundColor Red
    exit 1
  }
  $modules = @('anchorlib','anchorlib-environment','anchorlib-biology','anchorlib-psychology','taremon-shores')
  $collected = @()
  foreach ($module in $modules) {
    $libDir = Join-Path $root "modules\$module\build\libs"
    $jars = @(Get-ChildItem -LiteralPath $libDir -Filter '*.jar' -File -ErrorAction SilentlyContinue |
      Where-Object { $_.Name -notmatch '(?i)(?:-sources|-javadoc|-plain)\.jar$' })
    if ($jars.Count -ne 1) { throw "Esperaba exactamente un JAR para $module, encontre $($jars.Count) en $libDir" }
    Copy-Item -LiteralPath $jars[0].FullName -Destination $output -Force
    $collected += (Join-Path $output $jars[0].Name)
  }
  $testsOkay = 'SIN_EJECUTAR'
  if (-not $SinTests) {
    $testArgs = @('--no-daemon','--stacktrace','--console=plain','-PwithPsychology','architectureCheck','test')
    & $wrapper @testArgs 2>&1 | Tee-Object -FilePath (Join-Path $logs 'pruebas.log') | Out-Host
    $testsOkay = if ($LASTEXITCODE -eq 0) { 'SUPERADOS' } else { 'FALLIDOS' }
  }
  $hashes = foreach ($f in $collected) { Get-FileHash $f -Algorithm SHA256 | Select-Object Hash, Path }
  @($hashes | ForEach-Object { "$($_.Hash.ToLowerInvariant())  $([System.IO.Path]::GetFileName($_.Path))" }) | Set-Content -LiteralPath (Join-Path $output 'SHA256.txt') -Encoding UTF8
  @("Base: Taremon Shores 0.7.9.6 OPT", "Fecha local: $(Get-Date -Format o)", "Java 21 + Gradle 8.12", "Tests: $testsOkay", "JAR: $($collected.Count)") |
    Set-Content -LiteralPath (Join-Path $output 'RESULTADO.txt') -Encoding UTF8
  $zip = Join-Path $root 'TAREMON_0796_OPT_JARS.zip'
  if (Test-Path $zip) { Remove-Item $zip }
  Compress-Archive -Path (Join-Path $output '*') -DestinationPath $zip -Force
  Write-Host "JAR construidos: $zip. Pruebas: $testsOkay" -ForegroundColor Green
  if ($testsOkay -eq 'FALLIDOS') {
    Write-Warning 'No instalar en una partida principal: los tests no han superado la validacion.'
    exit 2  # Fallo real para automatizaciones/CI aun si assemble creo archivos JAR.
  }
} finally {
  Pop-Location
}
