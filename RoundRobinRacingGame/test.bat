@echo off
REM Compiles the game plus the tests and runs all test cases.
cd /d "%~dp0"
if exist out-test rmdir /s /q out-test
mkdir out-test
dir /s /b src\*.java test\*.java > sources.txt
javac -encoding UTF-8 -d out-test @sources.txt || exit /b 1
del sources.txt
java -cp out-test racegame.tests.RaceTests
