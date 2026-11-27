#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
SRC=app/src/main/java/io/robokks/dstpdashboard
javac -encoding UTF-8 --release 8 -d "$TMP" "$SRC/Dstp.java" "$SRC/Session.java" "$SRC/Binding.java" "$SRC/DialScale.java" "$SRC/LayoutRules.java" "$SRC/Monitor.java" "$SRC/CsvLog.java" ci/ProtocolSmoke.java
java -cp "$TMP" io.robokks.dstpdashboard.ProtocolSmoke
