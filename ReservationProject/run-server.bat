@echo off
REM Lance le serveur (port 5000). Premiere fois : run-server.bat --init-db   (cree ReservationDB)
cd /d "%~dp0"
java -jar dist\ReservationServer.jar %*
pause
