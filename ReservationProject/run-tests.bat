@echo off
REM Lance les tests automatiques (la base ReservationDB doit exister). Resultat : tests\test-results.txt
cd /d "%~dp0"
java -cp "dist\ReservationServer.jar;lib\*" reservation.test.TestRunner
pause
