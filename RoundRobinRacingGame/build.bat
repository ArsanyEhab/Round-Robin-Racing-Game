@echo off
REM Compiles the game into RoundRobinRace.jar (needs JDK 17 or newer).
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt || exit /b 1
del sources.txt
jar cfe RoundRobinRace.jar racegame.Main -C out .
echo Built RoundRobinRace.jar
