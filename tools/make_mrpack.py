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
    'gamma': '1.0',
    'tutorialStep': 'none',
    # Keys that would clash with ours: K is the Rays screen, H is the HUD, R asks the small light.
    'key_iris.keybind.toggleShaders': 'key.keyboard.f8',
    'key_iris.keybind.reload': 'key.keyboard.unknown',
    'key_key.hide_icons': 'key.keyboard.unknown',
}
# The light shader's own nights are almost black. Scheme 99 is its default palette with colours we may change: ours has blue, readable nights.
SHADER_OPTIONS = {
    'COLOR_SCHEME': '99', 'OMNI_TINT_CUSTOM': '0.25', 'NIGHT_BRIGHT': '0.70', 'AVOID_DARK_LEVEL': '0.045',
    'LIGHT_NIGHT_COLOR_R': '0.1', 'LIGHT_NIGHT_COLOR_G': '0.115', 'LIGHT_NIGHT_COLOR_B': '0.15',
    'ZENITH_NIGHT_COLOR_R': '0.024', 'ZENITH_NIGHT_COLOR_G': '0.034', 'ZENITH_NIGHT_COLOR_B': '0.05',
    'HORIZON_NIGHT_COLOR_R': '0.036', 'HORIZON_NIGHT_COLOR_G': '0.052', 'HORIZON_NIGHT_COLOR_B': '0.07',
}


# Both hands are always seen, held things stay as the game draws them, the body shows when the player looks down.
OWN_BODY = {'configVersion': 2, 'enabledByDefault': True, 'vanillaHandsMode': 'ALL_DOUBLE', 'dynamicMode': True}


def overrides(lock):
    """Settings a new player starts with; the launcher copies them once, later changes are the player's own."""
    shader = next(Path(f['path']).name for f in lock if LIGHT_SHADER in f['path'])
    packs = ['vanilla', 'mod_resources'] + ['file/' + Path(f['path']).name for f in lock if f['path'].startswith('resourcepacks/')]
    options = {**OPTIONS, 'resourcePacks': json.dumps(packs)}
    return {
        'options.txt': ''.join(f'{k}:{v}\n' for k, v in options.items()),
        'config/oculus.properties': f'enableShaders=true\nshaderPack={shader}\ndisableUpdateMessage=true\n',
        'config/firstperson.json': json.dumps(OWN_BODY, indent=2) + '\n',
        f'shaderpacks/{shader}.txt': ''.join(f'{k}={v}\n' for k, v in SHADER_OPTIONS.items()),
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
