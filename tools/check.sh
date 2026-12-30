#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dest=$(mktemp -d)
trap 'rm -rf "$dest"' EXIT
base=space/calisil/proxboard
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$dest" \
    app/src/main/java/"$base"/{Address,Cluster,Fmt,IconNames,Release}.java \
    app/src/test/java/"$base"/CoreChecks.java
java -cp "$dest" space.calisil.proxboard.CoreChecks
