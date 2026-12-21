@echo off
REM Runs the game. Examples:  run.bat   or   run.bat --console --cars 4 --quantum 3
cd /d "%~dp0"
if not exist RoundRobinRace.jar call build.bat
java -jar RoundRobinRace.jar %*
