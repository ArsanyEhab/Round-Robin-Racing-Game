#!/bin/sh
# Compiles the game into RoundRobinRace.jar (needs JDK 17 or newer).
set -e
cd "$(dirname "$0")"
rm -rf out
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name "*.java")
jar cfe RoundRobinRace.jar racegame.Main -C out .
echo "Built RoundRobinRace.jar"
