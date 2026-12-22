@echo off
rem Kingdoms at War - Dragon Warfare: Server starten (Windows 10 und 11)
rem Einfach doppelt anklicken. Das Fenster bleibt am Ende offen.
setlocal EnableExtensions DisableDelayedExpansion
title Kingdoms at War - Server

set "NEOFORGE=26.3.0.98"
set "LIB=libraries\net\neoforged\neoforge\%NEOFORGE%"
set "ARGS=libraries/net/neoforged/neoforge/%NEOFORGE%/win_args.txt"
set "INSTALLER=neoforge-%NEOFORGE%-installer.jar"
set "URL=https://maven.neoforged.net/releases/net/neoforged/neoforge/%NEOFORGE%/%INSTALLER%"
rem Diese Datei entsteht erst, wenn die Einrichtung ganz geklappt hat:
set "FERTIG=libraries\neoforge-%NEOFORGE%-eingerichtet.txt"
set "ENDE=1"

echo.
echo  Kingdoms at War - Dragon Warfare: Server
echo  ----------------------------------------
echo.

cd /d "%~dp0"
if errorlevel 1 goto kein_ordner
if not exist "server.properties" goto nicht_entpackt
if not exist "mods\" goto nicht_entpackt
if exist "schreibprobe.tmp" del "schreibprobe.tmp"
(echo ok>"schreibprobe.tmp") 2>nul
if not exist "schreibprobe.tmp" goto kein_schreibrecht
del "schreibprobe.tmp"

rem ---- Java 25 suchen: zuerst im Suchpfad, dann in den ueblichen Ordnern ----
set "JAVA="
set "GEFUNDEN="
for /f "delims=" %%P in ('where java.exe 2^>nul') do call :pruefe_java "%%P"
if defined JAVA goto java_da
if not defined JAVA_HOME goto java_ordner
set "HEIM=%JAVA_HOME:"=%"
call :pruefe_java "%HEIM%\bin\java.exe"
:java_ordner
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\*") do call :pruefe_java "%%~fD\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Java\*") do call :pruefe_java "%%~fD\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Microsoft\jdk*") do call :pruefe_java "%%~fD\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Zulu\*") do call :pruefe_java "%%~fD\bin\java.exe"
for /d %%D in ("%LocalAppData%\Programs\Eclipse Adoptium\*") do call :pruefe_java "%%~fD\bin\java.exe"
rem Minecraft bringt sein eigenes Java mit: Wer hier schon gespielt hat, muss nichts installieren.
call :suche_minecraft "%LocalAppData%\Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime"
call :suche_minecraft "%AppData%\.minecraft\runtime"
call :suche_minecraft "%ProgramFiles(x86)%\Minecraft Launcher\runtime"
call :suche_minecraft "%UserProfile%\curseforge\minecraft\Install\runtime"
if defined JAVA goto java_da
if defined GEFUNDEN goto java_zu_alt
goto java_fehlt
:java_da
echo  Java %GEFUNDEN% gefunden.

rem ---- Liegt die Mod im Ordner? ----
if not exist "mods\*.jar" goto mod_fehlt

rem ---- NeoForge einrichten, nur beim ersten Mal ----
if exist "%FERTIG%" goto neoforge_da
if exist "%INSTALLER%" goto einrichten
echo.
echo  Erster Start: Ich lade NeoForge %NEOFORGE% von der offiziellen Seite ...
echo.
if exist "%INSTALLER%.teil" del "%INSTALLER%.teil"
where curl.exe >nul 2>nul
if errorlevel 1 goto laden_powershell
curl.exe -fL --retry 2 -o "%INSTALLER%.teil" "%URL%"
if not errorlevel 1 goto geladen
if exist "%INSTALLER%.teil" del "%INSTALLER%.teil"
:laden_powershell
powershell.exe -NoProfile -Command "$ProgressPreference='SilentlyContinue'; [Net.ServicePointManager]::SecurityProtocol='Tls12'; try { Invoke-WebRequest -UseBasicParsing -Uri '%URL%' -OutFile '%INSTALLER%.teil' } catch { Write-Host $_.Exception.Message; exit 1 }"
if errorlevel 1 goto laden_fehler
:geladen
if not exist "%INSTALLER%.teil" goto laden_fehler
ren "%INSTALLER%.teil" "%INSTALLER%"
if not exist "%INSTALLER%" goto laden_fehler
:einrichten
echo.
echo  Ich richte NeoForge ein. Das dauert ein paar Minuten ...
echo.
if exist "user_jvm_args.txt" copy /y "user_jvm_args.txt" "user_jvm_args.sicherung" >nul
"%JAVA%" -jar "%INSTALLER%" --installServer
set "CODE=%ERRORLEVEL%"
if not exist "user_jvm_args.sicherung" goto eingerichtet
copy /y "user_jvm_args.sicherung" "user_jvm_args.txt" >nul
del "user_jvm_args.sicherung"
:eingerichtet
if not "%CODE%"=="0" goto einrichten_fehler
if exist "%LIB%\win_args.txt" goto einrichten_fertig
if not exist "run.bat" goto einrichten_fehler
:einrichten_fertig
>"%FERTIG%" echo ok
del "%INSTALLER%"
if exist "%INSTALLER%.log" del "%INSTALLER%.log"
if exist "installer.log" del "installer.log"
echo.
echo  NeoForge ist eingerichtet.
:neoforge_da
if exist "user_jvm_args.txt" goto speicher_da
>"user_jvm_args.txt" echo -Xms2G -Xmx4G
:speicher_da

rem ---- Die Vereinbarung von Minecraft (EULA): nur mit deinem Ja ----
if not exist "eula.txt" goto eula_zeigen
findstr /i /r /c:"^ *eula *= *true" "eula.txt" >nul 2>nul
if not errorlevel 1 goto starten
:eula_zeigen
echo.
echo  Wer einen Minecraft-Server betreibt, muss der Endnutzer-Vereinbarung
echo  (EULA) von Minecraft zustimmen. Hier kannst du sie lesen:
echo.
echo      https://aka.ms/MinecraftEULA
echo.
:eula_fragen
set "ANTWORT="
set /p "ANTWORT=Stimmst du ihr zu? Tippe ja oder nein und druecke Enter: "
if not defined ANTWORT goto eula_nein
set "ANTWORT=%ANTWORT:"=%"
if not defined ANTWORT goto eula_nein
if /i "%ANTWORT%"=="ja" goto eula_ja
if /i "%ANTWORT%"=="nein" goto eula_nein
echo  Bitte tippe ja oder nein.
goto eula_fragen
:eula_ja
>"eula.txt" echo eula=true

:starten
echo.
echo  Der Server startet. Zum Beenden hier stop eintippen und Enter druecken.
echo.
if not exist "%LIB%\win_args.txt" goto starten_run
"%JAVA%" @user_jvm_args.txt @%ARGS% nogui %*
set "ENDE=%ERRORLEVEL%"
goto gelaufen
:starten_run
rem Falls der Installer nur run.bat anlegt: Das ruft "java" auf, also muss das
rem gefundene Java vorn im Suchpfad stehen.
for %%J in ("%JAVA%") do set "PATH=%%~dpJ;%PATH%"
call run.bat nogui %*
set "ENDE=%ERRORLEVEL%"
:gelaufen
echo.
if "%ENDE%"=="0" goto beendet
echo  Der Server wurde mit einem Fehler beendet, Code %ENDE%.
echo  Was los war, steht oben und in der Datei logs\latest.log.
goto schluss
:beendet
echo  Der Server ist beendet.
goto schluss

rem ---- Was schiefgehen kann ----
:kein_ordner
echo  Der Ordner des Servers laesst sich nicht oeffnen.
echo  Liegt er auf einem Netzlaufwerk? Dann kopiere ihn auf diesen PC.
goto schluss
:nicht_entpackt
echo  Hier fehlen Dateien des Server-Pakets.
echo  Bitte entpacke zuerst das ganze ZIP: Rechtsklick auf das ZIP, dann
echo  "Alle extrahieren". Starte danach start.bat in dem entpackten Ordner.
goto schluss
:kein_schreibrecht
echo  In diesen Ordner darf ich nicht schreiben.
echo  Bitte lege ihn an eine andere Stelle, zum Beispiel auf den Desktop.
goto schluss
:java_zu_alt
echo  Dein Java ist zu alt: gefunden wurde Java %GEFUNDEN%.
goto java_holen
:java_fehlt
echo  Auf diesem PC ist kein Java installiert.
:java_holen
echo  Der Server braucht Java 25. Hast du Minecraft 26.3 auf diesem PC noch
echo  nie gestartet? Dann starte es einmal, es bringt Java 25 meist mit.
echo  Sonst bekommst du es kostenlos hier:
echo.
echo      https://adoptium.net
echo.
echo  Lade dort Temurin 25 fuer Windows, installiere es und starte
echo  dann start.bat noch einmal.
goto schluss
:mod_fehlt
echo  Im Ordner mods liegt noch keine Mod. Lege dort die Datei
echo  kingdomsatwar-....jar hinein und starte noch einmal.
goto schluss
:laden_fehler
if exist "%INSTALLER%.teil" del "%INSTALLER%.teil"
echo.
echo  NeoForge liess sich nicht laden. Bitte pruefe das Internet und starte
echo  noch einmal. Oder lade die Datei selbst im Browser und lege sie in
echo  diesen Ordner:
echo  %URL%
goto schluss
:einrichten_fehler
echo.
echo  NeoForge liess sich nicht einrichten. Die Gruende stehen oben.
echo  Bitte pruefe das Internet, loesche die Datei
echo  %INSTALLER%
echo  und starte noch einmal.
goto schluss
:eula_nein
echo.
echo  Ohne deine Zustimmung darf der Server nicht starten.
echo  Du kannst start.bat jederzeit noch einmal anklicken.

:schluss
echo.
pause
exit /b %ENDE%

rem ---- Unterprogramm: das Java, das ein Minecraft-Launcher mitgebracht hat ----
:suche_minecraft
if defined JAVA goto :eof
if not exist "%~1\" goto :eof
for /d %%D in ("%~1\java-runtime-*") do call :pruefe_java "%%~fD\windows-x64\%%~nxD\bin\java.exe"
for /d %%D in ("%~1\java-runtime-*") do call :pruefe_java "%%~fD\windows-arm64\%%~nxD\bin\java.exe"
goto :eof

rem ---- Unterprogramm: taugt dieses Java? Setzt JAVA, wenn es Java 25 oder neuer ist ----
:pruefe_java
if defined JAVA goto :eof
if "%~1"=="" goto :eof
if not exist "%~1" goto :eof
set "FASSUNG="
set "HAUPT="
"%~1" -version >"java_probe.tmp" 2>&1
for /f "tokens=3" %%V in ('findstr /i /c:" version " "java_probe.tmp"') do if not defined FASSUNG set "FASSUNG=%%~V"
if exist "java_probe.tmp" del "java_probe.tmp"
if not defined FASSUNG goto :eof
for /f "tokens=1 delims=.-+_" %%H in ("%FASSUNG%") do set "HAUPT=%%H"
if not defined HAUPT goto :eof
set "GEFUNDEN=%FASSUNG%"
if %HAUPT% LSS 25 goto :eof
set "JAVA=%~1"
goto :eof
