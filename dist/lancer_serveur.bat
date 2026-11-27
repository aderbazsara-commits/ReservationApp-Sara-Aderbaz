@echo off
cd /d "%~dp0"
echo Demarrage du serveur de reservation (port 5000)...
java -jar ReservationServer.jar
pause
