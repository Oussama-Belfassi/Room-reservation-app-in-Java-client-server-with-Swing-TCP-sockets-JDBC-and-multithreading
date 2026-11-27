#!/usr/bin/env bash
# Lance les tests automatiques (la base ReservationDB doit exister). Résultat : tests/test-results.txt
cd "$(dirname "$0")"
java -cp "dist/ReservationServer.jar:lib/*" reservation.test.TestRunner
