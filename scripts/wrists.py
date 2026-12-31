"""How far the wrists bend and turn in every pose of a suit, against what a hand can do. usage: SUIT=... wrists.py   (needs compiled classes: poses.py builds them)"""
import os, sys, subprocess, collections
R = os.path.dirname(os.path.abspath(__file__)); U = os.environ.get('SUIT', 'samurai'); src = open(R + '/clip.py', encoding='utf8').read(); src = src[:src.index("sys.argv = ['poses.py'")]
ns = {}; exec(src, ns); shots = ns['shots']; W = f'{R}/../build/wrists_{U}.txt'; subprocess.run([sys.executable, R + '/poses.py', '-', '1', 'q', *shots], env=dict(os.environ, NOBUILD='1', ONLY_LOAD='1', WRISTS=W), stdout=subprocess.DEVNULL, check=True)
by = collections.defaultdict(list); bad = n = 0
for l in open(W, encoding='utf8'):
    _, name, side, dev, flex, tw = l.strip().split('|'); dev, flex, tw = int(dev), int(flex), int(tw); by[name.split(' ')[0], side].append((dev, flex, tw)); n += 1; bad += abs(dev) > 40 or abs(flex) > 60 or abs(tw) > 60
print(f'== {U}: impossible wrists {bad} of {n}')
for (k, s), v in by.items():
    f = lambda i: '%4d..%-4d' % (min(x[i] for x in v), max(x[i] for x in v)); print('%-22s %-5s thumb/little %s back/palm %s turn %s' % (k, s, f(0), f(1), f(2)))
