"""Contact sheet of rig poses without starting the game. usage: poses.py out.png columns view[,view] shot...   views: f(ront) s(ide) q(uarter) e(yes). Shots as in tools/.../PoseDump.java"""
import sys, os, struct, subprocess, numpy as np, cv2
SUIT = os.environ.get('SUIT', 'samurai'); R = os.path.dirname(os.path.abspath(__file__)) + '/..'; J = R + '/../minecraft-car/tools/jdk21/jdk-21.0.13.1+2/bin/'
out, cols, views, shots = sys.argv[1], int(sys.argv[2]), sys.argv[3].split(','), sys.argv[4:]
if not os.environ.get('NOBUILD'):
    src = [os.path.join(d, f) for b in ('/mod/src/main/java', '/tools') for d, _, fs in os.walk(R + b) for f in fs if f.endswith('.java')]
    subprocess.run([J + 'javac', '-proc:none', '-nowarn', '-encoding', 'UTF-8', '@' + R + '/build/cp.args', '-d', R + '/build/cls', *src], check=True, stderr=subprocess.DEVNULL if not os.environ.get('V') else None)
cp = open(R + '/build/cp.txt').read().strip(); a = R + '/build/run_%d.args' % os.getpid() + ''; open(a, 'w').write('-cp\n"' + (R + '/build/cls;' + R + '/mod/src/main/resources;' + cp).replace('\\', '/') + '"\n')
r = subprocess.run([J + 'java', '@' + a, '-Dsuit=' + SUIT, 'dev.hyperarmor.client.PoseDump', R + '/build/poses_%d.txt' % os.getpid() + '', *shots], capture_output=True, text=True)
print(r.stdout[-6000:], end='')
if r.returncode: sys.exit(r.stdout[-1500:] + r.stderr[-3000:])
b = open(R + '/mod/src/main/resources/assets/hyperarmor/armor/' + SUIT + '_lod.har', 'rb').read(); p = 8; mesh = {}
def st():
    global p; n = struct.unpack_from('<H', b, p)[0]; s = b[p + 2:p + 2 + n].decode(); p += 2 + n; return s
for _ in range(struct.unpack_from('<I', b, 4)[0]):
    name = st(); sided, groups = struct.unpack_from('<II', b, p + 12); p += 20; V, F, C = [], [], []; n = 0
    for _ in range(groups):
        st(); st(); col, rm, nv, nq = struct.unpack_from('<4I', b, p); p += 16; V.append(np.frombuffer(b, '<f4', nv * 3, p).reshape(-1, 3)); F.append(np.frombuffer(b, '<u4', nq * 4, p + nv * 20).reshape(-1, 4).astype(int) + n); C.append(np.tile([(col >> 16) & 255, (col >> 8) & 255, col & 255], (nq, 1))); n += nv; p += nv * 20 + nq * 32
    V, F, C = np.concatenate(V), np.concatenate(F), np.concatenate(C).astype(float); mesh[name] = (V, F, C)
    if sided: mesh[name + '_r'] = (V * [-1, 1, 1], F[:, ::-1], C)
if os.environ.get('SIZES'):
    for part in ('body', 'arm', 'fore', 'hand', 'head'):
        v = mesh[part][0]; print(part, v.min(0).round(3), v.max(0).round(3))
        for y in np.arange(v[:, 1].min(), v[:, 1].max(), .06):
            q = v[(v[:, 1] >= y) & (v[:, 1] < y + .06)]
            if len(q): print('  y %.2f x %.3f..%.3f z %.3f..%.3f' % (y, *np.percentile(q[:, 0], [2, 98]), *np.percentile(q[:, 2], [2, 98])))
frames = []
for l in open(R + '/build/poses_%d.txt' % os.getpid() + ''):
    w = l.split()
    if w[0] == '#': frames.append((l[2:].strip(), {}, []))
    elif w[0] == '!': frames[-1][2].append(float(w[2]))
    else: frames[-1][1][w[0]] = np.array(w[1:], float).reshape(4, 4).T
if os.environ.get('ONLY_LOAD'): views = []; cv2.imwrite = lambda *a: 0
def draw(name, bones, view):
    eye = view == 'e'; W, H = (480, 270) if eye else (300, 400); im = np.full((H, W, 3), 205, np.uint8); P, Q, C = [], [], []; n = 0
    for k, M in bones.items():
        v, f, c = mesh[k]; P.append(v @ M[:3, :3].T + M[:3, 3]); Q.append(f + n); C.append(c); n += len(v)
    P, Q, C = np.concatenate(P), np.concatenate(Q), np.concatenate(C)
    if eye:
        f = H / 2 / np.tan(np.radians(35)); z = P[:, 2]; ok = (z[Q] > .04).all(1); Q, C = Q[ok], C[ok]; zz = np.maximum(z, .01); S = np.stack([W / 2 - P[:, 0] / zz * f, H / 2 - P[:, 1] / zz * f], 1); depth = -np.linalg.norm(P, axis=1); X = np.stack([-P[:, 0], P[:, 1], -P[:, 2]], 1)
    else:
        a = np.radians({'f': 0, 's': 90, 'q': 40, 'b': 180, 'l': -90}[view]); c, s = np.cos(a), np.sin(a); X = np.stack([P[:, 0] * c - P[:, 2] * s, P[:, 1], P[:, 0] * s + P[:, 2] * c], 1); k = 168; S = np.stack([W / 2 + X[:, 0] * k, H - 22 - X[:, 1] * k], 1); depth = X[:, 2]
        for y in range(0, 1): cv2.line(im, (0, H - 22), (W, H - 22), (150, 150, 150), 1)
        g = lambda x, z: int(W / 2 + (x * c - z * s) * k)
        for z in np.arange(-1, 1.01, .25): cv2.line(im, (g(0, z), H - 22), (g(0, z), H - 16), (120, 120, 120), 1)
    N = np.cross(X[Q[:, 2]] - X[Q[:, 0]], X[Q[:, 3]] - X[Q[:, 1]]); N /= np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9); L = np.abs(N @ np.array([.35, .75, .56])); col = np.clip(255 * (C / 255) ** .6 * (.45 + .75 * L[:, None]), 0, 255)
    for i in np.argsort(depth[Q].mean(1)): cv2.fillConvexPoly(im, np.round(S[Q[i]] * 8).astype(np.int32), col[i], cv2.LINE_8, 3)
    cv2.putText(im, name[2:], (6, 14), 0, .38, (0, 0, 0), 1, cv2.LINE_AA); return im
tiles = []
for v in views:
    for name, bones, gap in frames:
        if (name[0] == 'E') != (v == 'e'): continue
        tiles.append(draw(name, bones, v))
        if gap and max(gap) > .01: print('hand off the hilt', name, ['%.3f' % g for g in gap])
if not tiles: tiles = [np.zeros((1, 1, 3), np.uint8)]
h, w = max(t.shape[0] for t in tiles), max(t.shape[1] for t in tiles); rows = -(-len(tiles) // cols); S = np.zeros((rows * h, cols * w, 3), np.uint8)
for i, t in enumerate(tiles): S[i // cols * h:i // cols * h + t.shape[0], i % cols * w:i % cols * w + t.shape[1]] = t
cv2.imwrite(out, S); print(S.shape)
# do planted feet stay put? ankle speed over the ground is checked in walk shots by feet.py
