"""A tiny box modeller for entity models.

A model is a tree of parts made of boxes (same units and axes as Minecraft models: 16 px = 1 block, y points down,
feet at y=24, the face looks to -z). `Model.build` packs the UVs, paints a double density texture with baked ambient
occlusion and writes the Java mesh class, the same thing Blockbench would export."""
import os, math
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
MAIN = os.path.join(HERE, '..', '..', 'mod', 'src', 'main')
TEX = os.path.join(MAIN, 'resources', 'assets', 'fadedworld', 'textures', 'entity')
JAVA = os.path.join(MAIN, 'java', 'com', 'snowikss', 'fadedworld', 'client', 'model', 'mesh')
D = 2  # texture pixels per model unit


def rot_zyx(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Z = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Z @ Y @ X


# ---- noise -------------------------------------------------------------------------------------------------------
def _hash(ix, iy, iz, seed):
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 1274126177) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def noise(p, scale=1.0, seed=0):
    """Smooth value noise 0..1 at points p (n,3)."""
    q = np.asarray(p, float) * scale + 1000.0
    i = np.floor(q).astype(np.int64)
    f = q - i
    f = f * f * (3 - 2 * f)
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[:, 0] if dx else 1 - f[:, 0]) * (f[:, 1] if dy else 1 - f[:, 1]) * (f[:, 2] if dz else 1 - f[:, 2])
                out = out + w * _hash(i[:, 0] + dx, i[:, 1] + dy, i[:, 2] + dz, seed)
    return out


def grain(p, seed=0):
    """Hard per-pixel noise 0..1."""
    q = np.floor(np.asarray(p, float) * 2 + 1000.01).astype(np.int64)
    return _hash(q[:, 0], q[:, 1], q[:, 2], seed)


def ramp(t, *stops):
    """Colour ramp: stops are (r,g,b), evenly spaced; t in 0..1."""
    t = np.clip(t, 0, 1) * (len(stops) - 1)
    i = np.minimum(t.astype(int), len(stops) - 2)
    s = np.array(stops, float)
    k = (t - i)[:, None]
    return s[i] * (1 - k) + s[i + 1] * k


class Px:
    """Everything a material may look at, one entry per texture pixel of a face."""
    def __init__(self, **kw): self.__dict__.update(kw)


class Box:
    def __init__(self, part, o, s, mat, inflate, seed):
        self.part, self.o, self.s, self.mat, self.inflate, self.seed = part, np.array(o, float), np.array(s, float), mat, inflate, seed

    def footprint(self):
        w, h, d = self.s
        return math.ceil(2 * (w + d)), math.ceil(h + d)

    def faces(self):
        """name, u0, v0, width, height, origin corner, u axis, v axis, normal (box space)."""
        (w, h, d), (x, y, z) = self.s, self.o
        x1, y1, z1 = x + w, y + h, z + d
        X, Y, Z = np.eye(3)
        yield 'down', d, 0, w, d, (x, y, z1), X, -Z, -Y        # looks up in the game (y points down)
        yield 'up', d + w, 0, w, d, (x, y1, z1), X, -Z, Y
        yield 'west', 0, d, d, h, (x, y, z1), -Z, Y, -X
        yield 'north', d, d, w, h, (x, y, z), X, Y, -Z
        yield 'east', d + w, d, d, h, (x1, y, z), Z, Y, X
        yield 'south', d + w + d, d, w, h, (x1, y, z1), -X, Y, Z


class Part:
    def __init__(self, model, name, parent, pivot, rot):
        self.model, self.name, self.parent, self.pivot = model, name, parent, np.array(pivot, float)
        self.rot = [math.radians(a) for a in rot]
        self.boxes, self.children = [], []
        L = np.eye(4)
        L[:3, :3] = rot_zyx(*self.rot)
        L[:3, 3] = self.pivot
        self.world = parent.world @ L if parent else L

    def part(self, name, pivot, rot=(0, 0, 0)):
        p = Part(self.model, name, self, pivot, rot)
        self.children.append(p)
        self.model.parts.append(p)
        return p

    def box(self, x, y, z, w, h, d, mat, inflate=0.0):
        b = Box(self, (x, y, z), (w, h, d), mat, inflate, len(self.model.boxes))
        self.boxes.append(b)
        self.model.boxes.append(b)
        return self


_JOB = None


def _faces(index):
    """Every painted face of one box: corner in the texture, colours, glow."""
    self, occ = _JOB
    b = self.boxes[index]
    out = []
    M = b.part.world
    for name, fu, fv, w, h, o, U, V, N in b.faces():
        # every pixel the face touches, also the ones a size that is not a multiple of 1/D only cuts
        x0, y0 = math.floor((b.uv[0] + fu) * D + 1e-6), math.floor((b.uv[1] + fv) * D + 1e-6)
        nu, nv = math.ceil((b.uv[0] + fu + w) * D - 1e-6) - x0, math.ceil((b.uv[1] + fv + h) * D - 1e-6) - y0
        if nu <= 0 or nv <= 0: continue
        jj, ii = np.mgrid[0:nv, 0:nu]
        u, v = np.minimum((ii.ravel() + .5) / D, w - .01), np.minimum((jj.ravel() + .5) / D, h - .01)
        L = np.array(o) + u[:, None] * U + v[:, None] * V
        P = L @ M[:3, :3].T + M[:3, 3]
        n = np.repeat((M[:3, :3] @ N)[None], len(P), 0)
        shade = self.ao(P, n, occ) if min(b.s) >= 0.4 else np.ones(len(P))
        px = Px(p=P, local=L, n=n, u=u, v=v, w=w, h=h, fu=u / max(w, .01), fv=v / max(h, .01), face=name, ao=shade,
                edge=np.minimum.reduce([u, v, w - u, h - v]), seed=b.seed, box=b, part=b.part.name)
        res = b.mat(px)
        rgb, a, glow = (res + (None, None))[:3]
        rgb = np.asarray(rgb, float) * (0.42 + 0.58 * shade)[:, None]
        block = np.concatenate([rgb, np.full((len(P), 1), 255.) if a is None else np.asarray(a, float).reshape(-1, 1)], 1)
        shine = None
        if glow is not None:
            g = np.concatenate([glow, np.where(glow.max(1) > 4, 255., 0.)[:, None]], 1)
            shine = g.reshape(nv, nu, 4)
        out.append((x0, y0, block.reshape(nv, nu, 4), shine))
    return out


class Model:
    def __init__(self, name, size):
        self.name, self.size = name, size
        self.parts, self.boxes = [], []
        self.worn = set()     # parts put on and taken off in the game: they cast no baked shade
        self.root = Part(self, 'root', None, (0, 0, 0), (0, 0, 0))

    def pack(self):
        W, H = self.size
        sky = [0] * W
        for b in sorted(self.boxes, key=lambda b: (-b.footprint()[1], -b.footprint()[0])):
            w, h = b.footprint()
            best = min(((max(sky[x:x + w]), x) for x in range(W - w + 1)))
            y, x = best
            if y + h > H: raise SystemExit(f'{self.name}: the texture {W}x{H} is too small')
            b.uv = (x, y)
            for i in range(x, x + w): sky[i] = y + h
        print(f'{self.name}: {len(self.boxes)} boxes, {len(self.parts)} parts, texture {W}x{H} filled to {max(sky)}')

    def occluders(self):
        out = []
        for b in self.boxes:
            if min(b.s) < 0.4 or b.part.name in self.worn: continue       # cloth and hair cast no baked shade
            c = b.part.world[:3, :3] @ (b.o + b.s / 2) + b.part.world[:3, 3]
            out.append((np.linalg.inv(b.part.world), b.o, b.o + b.s, c, np.linalg.norm(b.s) / 2))
        return out

    def ao(self, P, N, occ, dist=5.0):
        rng = np.random.default_rng(5)
        dirs = rng.normal(size=(20, 3)); dirs /= np.linalg.norm(dirs, axis=1)[:, None]
        dark = np.zeros(len(P))
        O = P + N * 0.06
        mid = P.mean(0)
        reach = np.linalg.norm(P - mid, axis=1).max() + dist
        occ = [o for o in occ if np.linalg.norm(o[3] - mid) < reach + o[4]]
        for d in dirs:
            v = np.where((N @ d)[:, None] < 0, -d, d)
            hit = np.zeros(len(P), bool)
            for inv, lo, hi, _, _ in occ:
                o = O @ inv[:3, :3].T + inv[:3, 3]
                r = v @ inv[:3, :3].T
                r = np.where(np.abs(r) < 1e-9, 1e-9, r)
                a, c = (lo - o) / r, (hi - o) / r
                near, far = np.minimum(a, c).max(1), np.maximum(a, c).min(1)
                hit |= (near < far) & (far > 0.02) & (near < dist)
            dark += hit
        return 1 - dark / len(dirs)

    def paint(self):
        W, H = self.size
        img, eyes = np.zeros((H * D, W * D, 4)), np.zeros((H * D, W * D, 4))
        occ = self.occluders()
        global _JOB
        _JOB = self, occ
        many = len(self.boxes) > 120 and hasattr(os, 'fork')
        if many:                                                                  # big models: the boxes do not depend on each other
            import multiprocessing as mp
            with mp.get_context('fork').Pool(min(4, os.cpu_count() or 1)) as pool: done = pool.map(_faces, range(len(self.boxes)), 4)
        else: done = [_faces(i) for i in range(len(self.boxes))]
        for patches in done:
            for x0, y0, block, g in patches:
                nv, nu = block.shape[:2]
                img[y0:y0 + nv, x0:x0 + nu] = block
                if g is not None: eyes[y0:y0 + nv, x0:x0 + nu] = g
        os.makedirs(TEX, exist_ok=True)
        Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).save(os.path.join(TEX, self.name + '.png'))
        Image.fromarray(np.clip(eyes, 0, 255).astype(np.uint8)).save(os.path.join(TEX, self.name + '_eyes.png'))

    def java(self, suffix='', live=None):
        """live: names of the only parts to write, with all under them; the parts above them stay as empty joints."""
        cls = ''.join(s.title() for s in self.name.split('_')) + suffix + 'Mesh'
        alive = lambda p: live is None or p.name in live or (p.parent is not None and alive(p.parent))
        wanted = lambda p: alive(p) or any(wanted(c) for c in p.children)
        f = lambda v: (str(int(round(v, 4))) if float(round(v, 4)).is_integer() else f'{round(v, 4)}F')
        out = []
        ids = {id(self.root): 'root'}

        def emit(p):
            for c in p.children:
                if not wanted(c): continue
                ids[id(c)] = c.name
                b = ['CubeListBuilder.create()']
                for q in (c.boxes if alive(c) else ()):
                    dims = ', '.join(f(v) for v in (*q.o, *q.s))
                    infl = f', new CubeDeformation({f(q.inflate)})' if q.inflate else ''
                    b.append(f'\n                .texOffs({q.uv[0]}, {q.uv[1]}).addBox({dims}{infl})')
                pose = ', '.join(f(v) for v in c.pivot)
                pose = (f'PartPose.offsetAndRotation({pose}, ' + ', '.join(f(v) for v in c.rot) + ')') if any(c.rot) else f'PartPose.offset({pose})'
                head = f'PartDefinition {c.name} = ' if c.children else ''
                out.append(f'        {head}{ids[id(p)]}.addOrReplaceChild("{c.name}", {"".join(b)},\n                {pose});')
                emit(c)
        emit(self.root)
        src = f'''package com.snowikss.fadedworld.client.model.mesh;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Generated by tools/models. Do not edit by hand. */
public final class {cls} {{
    public static LayerDefinition create() {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
{chr(10).join(out)}
        return LayerDefinition.create(mesh, {self.size[0]}, {self.size[1]});
    }}

    private {cls}() {{}}
}}
'''
        os.makedirs(JAVA, exist_ok=True)
        open(os.path.join(JAVA, cls + '.java'), 'w').write(src)

    def build(self):
        self.pack(); self.paint(); self.java()
