@echo off
cd /d "%~dp0"
echo Tests automatiques (le serveur ne doit PAS etre deja lance sur le port 5000)
java -cp ReservationServer.jar reservation.test.ReservationTests
pause
