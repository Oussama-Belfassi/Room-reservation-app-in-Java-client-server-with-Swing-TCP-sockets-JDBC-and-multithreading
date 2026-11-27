#!/usr/bin/env bash
# Lance le serveur (port 5000). Première fois : ./run-server.sh --init-db   (crée ReservationDB)
cd "$(dirname "$0")"
exec java -jar dist/ReservationServer.jar "$@"
