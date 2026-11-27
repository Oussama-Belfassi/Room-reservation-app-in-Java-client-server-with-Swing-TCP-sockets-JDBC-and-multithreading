#!/usr/bin/env bash
# Lance l'interface graphique cliente (le serveur doit être démarré).
cd "$(dirname "$0")"
exec java -jar dist/ReservationClient.jar "$@"
