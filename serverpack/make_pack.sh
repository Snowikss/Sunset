#!/usr/bin/env bash
# Builds dist/fadedworld-serverpack.zip from the files in serverpack/ and the built mod jar.
set -euo pipefail
cd "$(dirname "$0")/.."
JAR=$(ls mod/build/libs/fadedworld-*.jar | grep -v sources | head -n1)
rm -rf dist/pack && mkdir -p dist/pack/mods
cp "$JAR" dist/pack/mods/
cp serverpack/install.sh serverpack/install.bat serverpack/start.sh serverpack/start.bat \
   serverpack/server.properties serverpack/user_jvm_args.txt serverpack/README.txt dist/pack/
cp -r serverpack/defaultconfigs dist/pack/
chmod +x dist/pack/*.sh
(cd dist/pack && rm -f ../fadedworld-serverpack.zip && zip -qr ../fadedworld-serverpack.zip .)
echo "Server pack: dist/fadedworld-serverpack.zip"
