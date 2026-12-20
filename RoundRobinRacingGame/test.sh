#!/bin/sh
# Compiles the game plus the tests and runs all test cases.
set -e
cd "$(dirname "$0")"
rm -rf out-test
mkdir -p out-test
javac -encoding UTF-8 -d out-test $(find src test -name "*.java")
java -cp out-test racegame.tests.RaceTests
