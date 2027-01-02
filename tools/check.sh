#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dest=$(mktemp -d)
trap 'rm -rf "$dest"' EXIT
base=space/calisil/proxboard
python3 -B tools/test_strings.py "$dest"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$dest" \
    "$dest"/{R,Run}.java \
    app/src/main/java/"$base"/{AccessRules,Watch,Address,Cluster,Deck,Fmt,IconNames,Release,Lang,Plan,GuestPlan,Options,NodePlan}.java \
    app/src/test/java/"$base"/CoreChecks.java
java -cp "$dest" space.calisil.proxboard.Run
