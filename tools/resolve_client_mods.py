#!/usr/bin/env python3
"""Asks the Modrinth API for the newest releases of the client mods and prints clientpack/lock.json.
Run where api.modrinth.com is reachable (GitHub Actions: the "Refresh client mod lock" workflow)."""
import io
import json
import sys
import urllib.error
import urllib.parse
import urllib.request
import zipfile

API = 'https://api.modrinth.com/v2/'
WANT = [  # project, loader, folder, installed by default ("optional" files are offered by the launcher)
    ('embeddium', 'forge', 'mods', True),
    ('oculus', 'forge', 'mods', True),
    ('modernfix', 'forge', 'mods', True),
    ('ferrite-core', 'forge', 'mods', True),
    ('entityculling', 'forge', 'mods', True),
    ('immediatelyfast', 'forge', 'mods', True),
    ('sodium-dynamic-lights', 'forge', 'mods', True),
    ('ryoamiclights', 'forge', 'mods', True),
    ('dynamiclights-reforged', 'forge', 'mods', True),
    ('fallingleaves', 'forge', 'mods', True),
    ('fallingleavesforge', 'forge', 'mods', True),
    ('particle-rain', 'forge', 'mods', True),
    ('visuality', 'forge', 'mods', True),
    ('visuality-reforged', 'forge', 'mods', True),
    ('ambientsounds', 'forge', 'mods', True),
    ('not-enough-animations', 'forge', 'mods', True),
    ('entitytexturefeatures', 'forge', 'mods', True),
    ('entity-model-features', 'forge', 'mods', True),
    ('fresh-animations', 'minecraft', 'resourcepacks', True),
    ('makeup-ultra-fast-shaders', 'iris', 'shaderpacks', True),
    ('complementary-reimagined', 'iris', 'shaderpacks', False),
]


def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'modpack-build-script/1.0'})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def main():
    files = []
    for slug, loader, folder, required in WANT:
        q = urllib.parse.urlencode({'loaders': json.dumps([loader]), 'game_versions': json.dumps(['1.20.1'])})
        try:
            versions = json.loads(get(f'{API}project/{slug}/version?{q}'))
        except urllib.error.HTTPError as e:
            versions = []
            print(slug, e, file=sys.stderr)
        if not versions:
            hits = json.loads(get(API + 'search?' + urllib.parse.urlencode({
                'query': slug.replace('-', ' '), 'limit': 8,
                'facets': json.dumps([['versions:1.20.1'], ['categories:' + loader]])})))['hits']
            print('NOT FOUND', slug, [(h['slug'], h['downloads']) for h in hits], file=sys.stderr)
            continue
        versions = [v for v in versions if v['version_type'] == 'release'] or versions
        v = versions[0]
        f = next((x for x in v['files'] if x['primary']), v['files'][0])
        project = json.loads(get(f'{API}project/{slug}'))
        files.append({'project': slug, 'version': v['version_number'], 'license': project['license']['id'],
                      'path': f'{folder}/{f["filename"]}', 'url': f['url'], 'size': f['size'],
                      'sha1': f['hashes']['sha1'], 'sha512': f['hashes']['sha512'], 'required': required})
        if folder == 'mods':
            jar = zipfile.ZipFile(io.BytesIO(get(f['url'])))
            toml = jar.read('META-INF/mods.toml').decode('utf-8', 'replace')
            print(slug, [ln.strip() for ln in toml.splitlines() if ln.strip().startswith(('modId', 'versionRange', 'mandatory'))], file=sys.stderr)
        deps = [json.loads(get(f"{API}project/{d['project_id']}"))['slug'] + ':' + d['dependency_type'] for d in v['dependencies'] if d.get('project_id')]
        print(slug, 'depends on', deps, 'downloads', project['downloads'], file=sys.stderr)
    print(json.dumps(files, indent=2))


if __name__ == '__main__':
    main()
