@echo off
REM Lance l'interface graphique cliente (le serveur doit etre demarre).
cd /d "%~dp0"
start "" javaw -jar dist\ReservationClient.jar
