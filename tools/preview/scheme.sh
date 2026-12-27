#!/usr/bin/env bash
# The short scenes of the skills (client/scheme) without the game.
# Usage: tools/preview/scheme.sh sheet all out.png
#        tools/preview/scheme.sh film ray:lkey,ray:skey 2 480 46 75 > frames.rgb   (columns, width, gap, frames; raw rgb24)
set -euo pipefail
cd "$(dirname "$0")/../.."
work=${TMPDIR:-/tmp}/fadedworld-scheme; mkdir -p "$work"
javac -nowarn -d "$work" mod/src/main/java/com/snowikss/fadedworld/client/scheme/{SchemePen,Stage,SkillSchemes}.java tools/preview/scheme/SchemePreview.java >&2
java -Djava.awt.headless=true -cp "$work" SchemePreview "$@"
