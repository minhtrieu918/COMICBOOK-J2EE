@echo off
setlocal
set "TOOLS_DIR=%USERPROFILE%\.j2ee-tools"

if not defined JAVA_HOME (
  for /d %%D in ("%TOOLS_DIR%\jdk\jdk-*") do set "JAVA_HOME=%%D"
)
for /d %%M in ("%TOOLS_DIR%\maven\apache-maven-*") do set "MVN_BIN=%%M\bin\mvn.cmd"

if not defined MVN_BIN (
  where mvn >nul 2>&1 && set "MVN_BIN=mvn"
)

if not defined JAVA_HOME (
  echo [LOI] Khong tim thay JDK 21. Vui long cai dat JDK 21 va thiet lap bien moi truong JAVA_HOME.
  exit /b 1
)
if not defined MVN_BIN (
  echo [LOI] Khong tim thay Apache Maven. Vui long cai dat Maven va them vao PATH.
  exit /b 1
)

set "PATH=%JAVA_HOME%\bin;%PATH%"
echo Using JAVA_HOME=%JAVA_HOME%

if /I "%~1"=="mysql" (
  echo Khoi chay ComicBook J2EE voi MySQL profile...
  call "%MVN_BIN%" spring-boot:run -Dspring-boot.run.profiles=mysql
) else (
  echo Khoi chay ComicBook J2EE voi H2 database mac dinh tai http://localhost:8080 ...
  call "%MVN_BIN%" spring-boot:run
)
