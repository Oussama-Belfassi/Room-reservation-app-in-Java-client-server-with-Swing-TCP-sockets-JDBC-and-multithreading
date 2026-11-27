#!/usr/bin/env bash
# Compile les sources et génère dist/ReservationServer.jar et dist/ReservationClient.jar
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out dist
find src -name "*.java" > out/sources.txt
javac --release 17 -encoding UTF-8 -d out @out/sources.txt

printf 'Main-Class: reservation.server.ReservationServer\nClass-Path: ../lib/mariadb-java-client.jar\n' > out/server.mf
printf 'Main-Class: reservation.client.gui.ClientApp\nClass-Path: ../lib/mariadb-java-client.jar\n' > out/client.mf
jar cfm dist/ReservationServer.jar out/server.mf -C out reservation
jar cfm dist/ReservationClient.jar out/client.mf -C out reservation
rm -f out/sources.txt out/*.mf
echo "OK -> dist/ReservationServer.jar et dist/ReservationClient.jar"
