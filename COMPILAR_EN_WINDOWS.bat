@echo off
setlocal
cd /d "%~dp0"
echo ====================================================
echo TAREMON SHORES 0.7.9 HOTFIX5
 echo Requiere Java 21 e Internet para Gradle/NeoForge.
echo ====================================================
java -version
if errorlevel 1 (
  echo ERROR: No se detecta Java. Instala JDK 21.
  pause
  exit /b 1
)
call gradlew.bat --no-daemon -PwithPsychology clean build
if errorlevel 1 (
  echo ERROR: La compilacion o las pruebas han fallado.
  echo No copies archivos a tu carpeta mods.
  pause
  exit /b 1
)
echo.
echo EXITO: Gradle ha compilado los modulos y ejecutado las pruebas.
echo Busca los JAR dentro de cada modules\NOMBRE_DEL_MODULO\build\libs\
echo Comprueba que sean los JAR normales, no los -sources ni los -javadoc.
pause
