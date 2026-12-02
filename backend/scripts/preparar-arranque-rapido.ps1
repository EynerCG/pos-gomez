<#
  Prepara una aplicación Spring (la caja o la nube) para que arranque rápido (ADR-007):
    1. Extrae el jar (las clases quedan en archivos sueltos, que la JVM carga más rápido).
    2. Hace un arranque de entrenamiento que se cierra solo al terminar de cargar
       (spring.context.exit=onRefresh) y guarda la caché AOT de Java 26.
  Requiere: haber compilado antes con `mvn package` y, para la nube, PostgreSQL arriba
  (el entrenamiento conecta a la base igual que un arranque normal).

  Uso:
    .\scripts\preparar-arranque-rapido.ps1 -App local
    .\scripts\preparar-arranque-rapido.ps1 -App servidor
  Luego arranca con:
    java -XX:AOTCache=<destino>\app.aot -jar <destino>\<app>-<version>.jar
#>
param(
    [ValidateSet('local', 'servidor')]
    [string]$App = 'local',
    [string]$Destino = ''
)
$ErrorActionPreference = 'Stop'
$backend = Split-Path -Parent $PSScriptRoot
$jar = Get-ChildItem "$backend\$App\target\$App-*.jar" | Where-Object { $_.Name -notlike '*.original' } | Select-Object -First 1
if (-not $jar) { throw "No existe $App\target\$App-*.jar. Compila primero con: mvn -f $backend\pom.xml package -DskipTests" }
if (-not $Destino) { $Destino = "$backend\$App\target\arranque-rapido" }

if (Test-Path $Destino) { Remove-Item -Recurse -Force $Destino }
# java escribe avisos en stderr; en PowerShell 5.1 eso no debe cortar el script.
# Los fallos reales se detectan con $LASTEXITCODE.
$ErrorActionPreference = 'Continue'
java "-Djarmode=tools" -jar $jar.FullName extract --destination $Destino
if ($LASTEXITCODE -ne 0) { throw 'Falló la extracción del jar' }

$extraido = Join-Path $Destino $jar.Name
# El ciclo de sincronización se aleja para que el entrenamiento no llame a la nube.
java "-XX:AOTCacheOutput=$Destino\app.aot" "-Dspring.context.exit=onRefresh" "-Dpos.sync.intervalo-ms=3600000" -jar $extraido
if ($LASTEXITCODE -ne 0) { throw 'Falló el arranque de entrenamiento' }

Write-Host "Listo. Arranca con:"
Write-Host "  java -XX:AOTCache=`"$Destino\app.aot`" -jar `"$extraido`""
