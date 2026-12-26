#!/usr/bin/env python3
"""Asks the Modrinth API for the newest releases of the third-party mods and prints modpack/lock.json.
Run where api.modrinth.com is reachable (GitHub Actions: the "Refresh client mod lock" workflow)."""
import io
import json
import sys
import urllib.error
import urllib.parse
import urllib.request
import zipfile

API = 'https://api.modrinth.com/v2/'
WANT = [  # project, loader, folder, client, server
    # speed
    ('embeddium', 'forge', 'mods', 'required', 'unsupported'),
    ('modernfix', 'forge', 'mods', 'required', 'required'),
    ('ferrite-core', 'forge', 'mods', 'required', 'required'),
    ('entityculling', 'forge', 'mods', 'required', 'unsupported'),
    ('immediatelyfast', 'forge', 'mods', 'required', 'unsupported'),
    # looks
    ('oculus', 'forge', 'mods', 'required', 'unsupported'),
    ('ryoamiclights', 'forge', 'mods', 'required', 'unsupported'),
    ('obsidianui', 'forge', 'mods', 'required', 'unsupported'),
    ('fallingleavesforge', 'forge', 'mods', 'required', 'unsupported'),
    ('particle-rain', 'forge', 'mods', 'required', 'unsupported'),
    ('visuality-forge', 'forge', 'mods', 'required', 'unsupported'),
    ('creativecore', 'forge', 'mods', 'required', 'unsupported'),
    ('ambientsounds', 'forge', 'mods', 'required', 'unsupported'),
    ('not-enough-animations', 'forge', 'mods', 'required', 'unsupported'),
    ('first-person-model', 'forge', 'mods', 'required', 'unsupported'),
    ('entitytexturefeatures', 'forge', 'mods', 'required', 'unsupported'),
    ('entity-model-features', 'forge', 'mods', 'required', 'unsupported'),
    ('fresh-animations', 'minecraft', 'resourcepacks', 'required', 'unsupported'),
    ('makeup-ultra-fast-shaders', 'iris', 'shaderpacks', 'required', 'unsupported'),
    ('complementary-reimagined', 'iris', 'shaderpacks', 'optional', 'unsupported'),
    # playing together
    ('jade', 'forge', 'mods', 'required', 'required'),
    ('lootr', 'forge', 'mods', 'required', 'required'),
    ('simple-voice-chat', 'forge', 'mods', 'required', 'required'),
]


def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'modpack-build-script/1.0'})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def main():
    files = []
    for slug, loader, folder, client, server in WANT:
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
                      'sha1': f['hashes']['sha1'], 'sha512': f['hashes']['sha512'], 'client': client, 'server': server})
        if folder == 'mods':
            jar = zipfile.ZipFile(io.BytesIO(get(f['url'])))
            toml = jar.read('META-INF/mods.toml').decode('utf-8', 'replace')
            print(slug, [ln.strip() for ln in toml.splitlines() if ln.strip().startswith(('modId', 'versionRange', 'mandatory'))], file=sys.stderr)
        deps = [json.loads(get(f"{API}project/{d['project_id']}"))['slug'] + ':' + d['dependency_type'] for d in v['dependencies'] if d.get('project_id')]
        print(slug, 'depends on', deps, 'downloads', project['downloads'], file=sys.stderr)
    print(json.dumps(files, indent=2))


if __name__ == '__main__':
    main()
