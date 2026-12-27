#!/bin/bash
# Runs the generator, then puts back files it rewrites with tiny encoder differences: every sound and texture already
# in git that isn't named on the command line (paths under assets/golemgarage).
cd "$(dirname "$0")/../.." || exit 1
A=src/main/resources/assets/golemgarage
python3 tools/golemgen/gen.py > /tmp/gen.log 2>&1 || { tail -20 /tmp/gen.log; exit 1; }
KEEP=/tmp/regen_keep; rm -rf $KEEP; mkdir -p $KEEP
for f in "$@"; do mkdir -p "$KEEP/$(dirname "$f")"; cp "$A/$f" "$KEEP/$f"; done
git checkout -q -- $A/sounds $A/textures
cp -r $KEEP/. $A/
tail -2 /tmp/gen.log
