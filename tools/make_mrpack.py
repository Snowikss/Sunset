#!/usr/bin/env python3
"""Builds dist/fadedworld-client.mrpack: the one file a player opens in Prism Launcher or the Modrinth App.
Other people's mods are only listed by link and checksum (modpack/lock.json); the launcher downloads them from Modrinth."""
import json
import re
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
FORGE = '47.4.0'
LIGHT_SHADER = 'MakeUp'
OPTIONS = {
    'version': '3465',
    'lang': 'ru_ru',
    'graphicsMode': '1',
    'renderDistance': '10',
    'simulationDistance': '8',
    'maxFps': '120',
    'gamma': '0.8',
    'tutorialStep': 'none',
    # Keys that would clash with ours: K is the Rays screen, H is the HUD.
    'key_iris.keybind.toggleShaders': 'key.keyboard.f8',
    'key_key.hide_icons': 'key.keyboard.unknown',
}


def overrides(lock):
    """Settings a new player starts with; the launcher copies them once, later changes are the player's own."""
    shader = next(Path(f['path']).name for f in lock if LIGHT_SHADER in f['path'])
    packs = ['vanilla', 'mod_resources'] + ['file/' + Path(f['path']).name for f in lock if f['path'].startswith('resourcepacks/')]
    options = {**OPTIONS, 'resourcePacks': json.dumps(packs)}
    return {
        'options.txt': ''.join(f'{k}:{v}\n' for k, v in options.items()),
        'config/oculus.properties': f'enableShaders=true\nshaderPack={shader}\ndisableUpdateMessage=true\n',
    }


def main():
    lock = json.loads((ROOT / 'modpack/lock.json').read_text(encoding='utf-8'))
    jar = next(p for p in sorted((ROOT / 'mod/build/libs').glob('fadedworld-*.jar')) if 'sources' not in p.name)
    version = re.sub(r'^fadedworld-|\.jar$', '', jar.name)
    index = {
        'formatVersion': 1, 'game': 'minecraft', 'versionId': version, 'name': 'Угасший мир',
        'summary': 'Кооперативная сборка с сюжетом: вместе разожгите Ядро мира.',
        'files': [{'path': f['path'], 'hashes': {'sha1': f['sha1'], 'sha512': f['sha512']}, 'env': {'client': f['client'], 'server': f['server']},
                   'downloads': [f['url']], 'fileSize': f['size']} for f in lock],
        'dependencies': {'minecraft': '1.20.1', 'forge': FORGE},
    }
    out = ROOT / 'dist/fadedworld-client.mrpack'
    out.parent.mkdir(exist_ok=True)
    with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('modrinth.index.json', json.dumps(index, ensure_ascii=False, indent=2))
        z.write(jar, f'overrides/mods/{jar.name}')
        for name, text in overrides(lock).items():
            z.writestr(f'client-overrides/{name}', text)
    print('Client pack:', out.relative_to(ROOT))


if __name__ == '__main__':
    main()
