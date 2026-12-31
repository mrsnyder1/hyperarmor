"""samurai.pkl -> the mod's mesh. usage: export_armor.py samurai.pkl assets_dir name
name.har (little endian): 'HAR1', parts; each part: name, pivot, flags (1 = also build the mirrored right side), groups; each group: texture, detail texture, colour (alpha = 255 - surface kind of scene/materials/car.glsl, 0 = ordinary), rough|metal
(half floats), kind, vertex count, quad count, positions f32x3, uvs f32x2, quad indices u32x4, corner normals (octahedral 2x16)x4. name_lod.har: the same with a few thousand quads and plain colours."""
import sys, pickle, json, struct, os, shutil, numpy as np, cv2
src, out, name = sys.argv[1:]; here = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, here); import elbow; d = elbow.split(pickle.load(open(src, 'rb'))); M = json.load(open(here + '/materials.json')); tex = here + '/../build/tex/'
LEFT = {'open', 'openc', 'elbow', 'sode', 'arm', 'fore', 'hand', 'leg', 'shin', 'foot', 'armc', 'forec', 'handc', 'legc', 'shinc', 'footc'}
def oct16(n):
    n = n / np.maximum(np.abs(n).sum(1, keepdims=True), 1e-9); x, y = n[:, 0].copy(), n[:, 1].copy(); g = n[:, 2] < 0; sg = lambda a: np.where(a >= 0, 1., -1.); ox, oy = x.copy(), y.copy(); x[g] = ((1 - np.abs(oy)) * sg(ox))[g]; y[g] = ((1 - np.abs(ox)) * sg(oy))[g]
    f = lambda a: np.round(np.clip(a, -1, 1) * 32767).astype(np.int16).view(np.uint16).astype(np.uint32); return f(x) | (f(y) << 16)
half = lambda v: int(np.array(v, np.float16).view(np.uint16)); st = lambda s: struct.pack('<H', len(s)) + s.encode()
srgb = lambda c: [int(round(255 * (12.92 * x if x <= .0031308 else 1.055 * x ** (1 / 2.4) - .055))) for x in c]
avg = {}
for k, m in M.items():
    if k == '_': continue
    if 'plain' in m: avg[k] = (srgb(m['plain']), float(m.get('metal', 0)))
    else: a = cv2.imread(tex + m['tex'] + '.png'); p = cv2.imread(tex + m['tex'] + '_pbr.png', -1); avg[k] = ([int(x) for x in a.reshape(-1, 3).mean(0)[::-1]], p[..., 3].mean() / 255)
for k, m in M.items():      # from afar the cracks run together to a dull red
    if m.__class__ is dict and m.get('kind') == 13: c, h = avg[k]; avg[k] = ([int(a + (b - a) * h) for a, b in zip(c, (225, 60, 12))], 0)
used = set(); parts = {}
for p in d['parts']: parts.setdefault(p['bone'], []).append(p)
def write(path, lod):
    tot = 0; f = open(path, 'wb'); f.write(b'HAR1' + struct.pack('<I', len(parts)))
    for b, ps in parts.items():
        f.write(st(b) + struct.pack('<3fII', *d['bones'][b], 1 if b in LEFT else 0, len(ps) - (lod > 0 and any(p['mat'] in ('mail', 'darkmail') for p in ps))))
        for p in ps:
            if lod and p['mat'] in ('mail', 'darkmail'): continue
            if lod and p['mat'] == 'undersuit' and b.startswith('kz'): p = dict(p, mat='mail')
            if lod and p['mat'] == 'void' and b != 'headc' and name in ('emerald', 'quartz', 'magma', 'cyborg', 'golem'): p = dict(p, mat='darkmail')
            m = M[p['mat']]; V, F, U, N = p['V'], p['F'].copy(), p['UV'], p['N']; t = m.get('tile', 1); U = U / t if t else U; col, met = avg[p['mat']]
            if lod:
                key, idx, inv = np.unique(np.round(V / lod).astype(np.int64), axis=0, return_index=True, return_inverse=True); inv = inv.ravel(); V = np.stack([np.bincount(inv, V[:, k]) for k in range(3)], 1) / np.bincount(inv)[:, None]; F = inv[F]; U = U[idx] * 0; keep = np.array([True] * len(F)); s = np.sort(F, 1); k = 1 + (s[:, 1:] != s[:, :-1]).sum(1); keep = k >= 3
                # quads that lost a corner become triangles
                F3 = F[keep]; N = N[keep]; fix = (k[keep] == 3); Q = F3[fix]; NQ = N[fix]
                for i in range(len(Q)):
                    seen = []; [seen.append(j) for j in range(4) if Q[i, j] not in [Q[i, q] for q in seen]]; seen = (seen + seen[-1:])[:4]; Q[i], NQ[i] = Q[i, seen], NQ[i, seen]
                F3[fix], N[fix] = Q, NQ; F = F3; sel = np.unique(np.sort(F, 1), axis=0, return_index=True)[1]; F, N = F[sel], N[sel]
            full = not lod and 'tex' in m; plain = 'plain' in m
            if plain and not lod: met = float(m.get('metal', 0))      # avg is only for afar
            f.write(st(m['tex'] if full and not plain else '') + st(m['tex'] + '_pbr' if full and not plain else ''))
            if full and not plain: used.update((m['tex'], m['tex'] + '_pbr'))
            c = srgb(m['plain']) if plain else col if lod else [255] * 3
            lin = m['plain'] if plain else [1, 1, 1]; cc = c if lod else [int(round(x * 255)) for x in lin]
            f.write(struct.pack('<4I', cc[0] | cc[1] << 8 | cc[2] << 16 | 255 - m.get('kind', 0) << 24, half(m.get('rough', .3)) | half(met) << 16, len(V), len(F)))
            f.write(V.astype('<f4').tobytes() + U.astype('<f4').tobytes() + F.astype('<u4').tobytes() + oct16(N.reshape(-1, 3)).astype('<u4').tobytes()); tot += len(F) * (2 if b in LEFT else 1)
    f.close(); print(os.path.basename(path), 'quads incl. mirrored', tot, f'{os.path.getsize(path) / 1e6:.0f} MB')
os.makedirs(out + '/armor', exist_ok=True); os.makedirs(out + '/textures/armor', exist_ok=True)
write(f'{out}/armor/{name}.har', 0); write(f'{out}/armor/{name}_lod.har', .015)
for t in used: shutil.copy(tex + t + '.png', out + '/textures/armor/')
json.dump({k: [round(x, 4) for x in v] for k, v in d['bones'].items()}, open(here + f'/../build/bones_{name}.json', 'w'))
