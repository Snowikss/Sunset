#!/usr/bin/env bash
# Installs the Forge server next to this script (needs Java 17 and internet).
set -euo pipefail
cd "$(dirname "$0")"
FORGE="1.20.1-47.4.0"
if [ ! -f run.sh ]; then
  curl -fL -o forge-installer.jar "https://maven.minecraftforge.net/net/minecraftforge/forge/${FORGE}/forge-${FORGE}-installer.jar"
  java -jar forge-installer.jar --installServer
  rm -f forge-installer.jar forge-installer.jar.log
fi
echo "eula=true" > eula.txt
echo "Готово. Запуск: ./start.sh"
