#!/bin/sh
# Runs the game. Examples:
#   ./run.sh                          (graphical mode)
#   ./run.sh --console                (console mode, asks for the settings)
#   ./run.sh --console --cars 4 --quantum 3
cd "$(dirname "$0")"
[ -f RoundRobinRace.jar ] || ./build.sh
java -jar RoundRobinRace.jar "$@"
