"""Finds every line spoken in the mod: the voice files in data/ and the texts written straight into the code.
A line is a template: {name} in the voice files, {} where the code inserts something. What cannot be recorded (names, amounts) is
left out of the recording; tools/audio/spoken.json says what is spoken instead."""
import hashlib
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VOICES = ('narrator', 'core', 'darkness', 'umbra', 'mind', 'core_folk')     # mind: the Core inside a Keeper's head; core_folk: the Core in the language of its neighbours
LITERAL = r'"(?:[^"\\]|\\.)*"'
CALL = re.compile(r'\b(?:sayTo|say|speak|voice)\((?:[^;"]*?,\s*)?"(narrator|core|darkness)",\s*')


def ident(voice, template):
    return hashlib.sha1(f'{voice}|{template}'.encode()).hexdigest()[:10]


def argument(src, i):
    """The Java expression starting at i, up to the comma or bracket that ends it."""
    depth, start = 0, i
    while i < len(src):
        c = src[i]
        if c == '"':
            i = re.compile(LITERAL).match(src, i).end()
            continue
        if c in '([{':
            depth += 1
        elif c in ')]}':
            if depth == 0:
                break
            depth -= 1
        elif c == ',' and depth == 0:
            break
        i += 1
    return src[start:i]


def templates(expr):
    """All texts an expression can produce: handles a + b and test ? a : b on the top level."""
    expr = expr.strip()
    parts = re.split(r'(' + LITERAL + r')', expr)
    if '?' in ''.join(p for p in parts if not p.startswith('"')):
        return [json.loads(p) for p in parts if p.startswith('"') and len(p) > 14]
    out = ''
    for p in parts:
        if p.startswith('"'):
            out += json.loads(p)
        elif re.sub(r'[\s+]', '', p):
            out += '{}'
    return [out] if re.search('[а-яё]', out, re.I) else []


def collect():
    found = {}
    for f in sorted((ROOT / 'mod/src/main/resources/data/fadedworld/fadedworld_voice').glob('*.json')):
        for lines in json.loads(f.read_text(encoding='utf-8')).values():
            for l in lines:
                if l.get('voice') in VOICES and re.search('[а-яё]', l.get('text', ''), re.I):
                    found[ident(l['voice'], l['text'])] = (l['voice'], l['text'])
    for f in sorted((ROOT / 'mod/src/main/java').rglob('*.java')):
        src = f.read_text(encoding='utf-8')
        for m in CALL.finditer(src):
            for t in templates(argument(src, m.end())):
                found[ident(m[1], t)] = (m[1], t)
    mind = (ROOT / 'mod/src/main/java/com/snowikss/fadedworld/game/DarknessMind.java').read_text(encoding='utf-8')
    for t in re.findall(LITERAL, mind[mind.index('LINES'):mind.index('public static void')]):
        t = json.loads(t)
        if ' ' in t:
            found[ident('darkness', t)] = ('darkness', t)
    story = (ROOT / 'mod/src/main/java/com/snowikss/fadedworld/act1/Act1Story.java').read_text(encoding='utf-8')
    for t in re.findall(LITERAL, story[story.index('WORDS'):story.index('static void memory')]):     # act 1: what she tells by herself
        t = json.loads(t)
        if ' ' in t and re.search('[а-яё]', t, re.I):
            voice = 'core' if t.startswith('Нет! Не позволю') else 'darkness'
            found[ident(voice, t)] = (voice, t)
    return found


def spoken():
    """id -> (voice, template, text to record)."""
    special = json.loads((Path(__file__).parent / 'spoken.json').read_text(encoding='utf-8'))
    out, missing = {}, []
    for k, (voice, t) in collect().items():
        say = special.get(t, None if '{' in t else t)
        if say is None:
            missing.append(t)
        elif say:
            out[k] = (voice, t, say)
    if missing:
        raise SystemExit('Add to tools/audio/spoken.json:\n' + '\n'.join(missing))
    return out


if __name__ == '__main__':
    print(json.dumps(collect(), ensure_ascii=False, indent=1))
