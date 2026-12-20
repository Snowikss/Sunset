#!/usr/bin/env bash
cd "$(dirname "$0")"
[ -f run.sh ] || ./install.sh
exec ./run.sh nogui
