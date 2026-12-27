#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build
javac --release 17 -encoding UTF-8 -Xlint:all -Werror -cp lib/algs4.jar -d build/classes @sources.txt
case "${1:-}" in
    test) java -cp build/classes:lib/algs4.jar courseplanner.PlannerTests ;;
    *) java -cp build/classes:lib/algs4.jar courseplanner.Main ;;
esac
