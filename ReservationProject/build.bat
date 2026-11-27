@echo off
REM Compile les sources et genere dist\ReservationServer.jar et dist\ReservationClient.jar
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
if not exist dist mkdir dist
dir /s /b src\*.java > out\sources.txt
javac --release 17 -encoding UTF-8 -d out @out\sources.txt
if errorlevel 1 (echo ERREUR de compilation & exit /b 1)

> out\server.mf echo Main-Class: reservation.server.ReservationServer
>> out\server.mf echo Class-Path: ../lib/mariadb-java-client.jar
> out\client.mf echo Main-Class: reservation.client.gui.ClientApp
>> out\client.mf echo Class-Path: ../lib/mariadb-java-client.jar
jar cfm dist\ReservationServer.jar out\server.mf -C out reservation
jar cfm dist\ReservationClient.jar out\client.mf -C out reservation
del out\sources.txt out\server.mf out\client.mf
echo OK : dist\ReservationServer.jar et dist\ReservationClient.jar
