#!/usr/bin/env bash
# Publishes the packs in files/ as the newest GitHub release: the site and its lasting links take them from there.
# Needs GH_TOKEN, GH_REPO, RUN (the green run) and COMMIT. An already published run is left alone, so a rerun is harmless.
set -euo pipefail
cd "$(dirname "$0")/.."
TAG="build-$RUN"
if gh release view "$TAG" >/dev/null 2>&1; then echo "Run $RUN is already released"; exit 0; fi

rm -f files/*-sources.jar
JAR=$(basename "$(ls files/fadedworld-*.jar | head -n1)")
test -s files/fadedworld-serverpack.zip
python3 - <<'PY'
import json, zipfile
z = zipfile.ZipFile('files/fadedworld-client.mrpack')
assert z.testzip() is None
print(len(json.loads(z.read('modrinth.index.json'))['files']), 'mods in the list')
PY
(cd files && sha256sum ./*)

MONTHS=(января февраля марта апреля мая июня июля августа сентября октября ноября декабря)
export TZ=Europe/Moscow
TITLE="Угасший мир, сборка от $(date +%-d) ${MONTHS[$(($(date +%-m) - 1))]} $(date +%Y)"
cat > notes.md <<MD
Сборка для Minecraft 1.20.1 (Forge).

- \`fadedworld-client.mrpack\`: сборка для игрока, открывается в лаунчере.
- \`$JAR\`: только обновление, если сборка уже стоит. Положить в папку \`mods\` вместо старого.
- \`fadedworld-serverpack.zip\`: для того, кто поднимает сервер. Внутри README.txt.
MD
if [ -n "${DRY_RUN:-}" ]; then echo "$TAG | $TITLE"; cat notes.md; exit 0; fi
# A draft first: players never see a release with half of its files. One left by a broken attempt is found by its tag and removed.
for id in $(gh api "repos/$GH_REPO/releases?per_page=100" --jq ".[] | select(.draft and .tag_name == \"$TAG\") | .id"); do gh api -X DELETE "repos/$GH_REPO/releases/$id"; done
gh release create "$TAG" files/* --draft --target "$COMMIT" --title "$TITLE" --notes-file notes.md
gh release edit "$TAG" --draft=false --latest
