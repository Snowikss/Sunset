#!/usr/bin/env python3
"""Asks the Modrinth API for the newest releases of the client mods and prints clientpack/lock.json.
Run where api.modrinth.com is reachable (GitHub Actions: the "Refresh client mod lock" workflow)."""
import io
import json
import sys
import urllib.parse
import urllib.request
import zipfile

API = 'https://api.modrinth.com/v2/'
WANT = [  # project, loader, folder, required on the client
    ('embeddium', 'forge', 'mods', True),
    ('oculus', 'forge', 'mods', True),
    ('makeup-ultra-fast-shaders', 'iris', 'shaderpacks', True),
]


def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'modpack-build-script/1.0'})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def main():
    files = []
    for slug, loader, folder, required in WANT:
        q = urllib.parse.urlencode({'loaders': json.dumps([loader]), 'game_versions': json.dumps(['1.20.1'])})
        versions = json.loads(get(f'{API}project/{slug}/version?{q}'))
        versions = [v for v in versions if v['version_type'] == 'release'] or versions
        v = versions[0]
        f = next((x for x in v['files'] if x['primary']), v['files'][0])
        project = json.loads(get(f'{API}project/{slug}'))
        files.append({'project': slug, 'version': v['version_number'], 'license': project['license']['id'],
                      'path': f'{folder}/{f["filename"]}', 'url': f['url'], 'size': f['size'],
                      'sha1': f['hashes']['sha1'], 'sha512': f['hashes']['sha512'], 'required': required})
        if folder == 'mods':
            jar = zipfile.ZipFile(io.BytesIO(get(f['url'])))
            print(slug, jar.read('META-INF/mods.toml').decode('utf-8', 'replace')[-1500:], file=sys.stderr)
            for n in jar.namelist():
                if n.endswith('.class'):
                    b = jar.read(n)
                    for key in (b'iris.keybind.', b'oculus.properties', b'iris.properties'):
                        i = b.find(key)
                        while i >= 0:
                            print('  ', n, b[i:i + 40], file=sys.stderr)
                            i = b.find(key, i + 1)
    print(json.dumps(files, indent=2))


if __name__ == '__main__':
    main()
