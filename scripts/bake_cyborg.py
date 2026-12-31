"""Textures of the cyborg: satin steel, gunmetal, black polymer, woven underskin, a dark blade with a pale temper line. usage: bake_cyborg.py out_dir"""
import os, sys, numpy as np
src = open(os.path.dirname(os.path.abspath(__file__)) + '/bake_gold.py', encoding='utf8').read(); src = src[src.index('src = '):src.index("aged('oldgold'")]
__file__ = os.path.abspath(__file__).replace('bake_cyborg', 'bake_gold'); exec(src)
nick = S(.87, .94, noise(N, 60, 340, 605, .3)) * S(.52, .70, noise(N, 3, 16, 606, 1.)); grain = noise(N, 200, 900, 607, .3); smear = noise(N, 2, 30, 608, .9); spots = S(.80, .90, noise(N, 40, 260, 609, .4)) * S(.45, .7, noise(N, 2, 12, 610, 1.)); sc2 = scratches(N, 260, 25, 20, 240)
def metal(name, base, worn_, r0, r1, met=1., wear=1., bump=1.):
    """machined and blasted, handled since: fingerprints in the gloss, thin scratches, nicks down to bright metal"""
    s = np.clip(np.maximum(sc2, sc * .5), 0, 1) * wear; col = np.broadcast_to(base, (N, N, 3)) * (.95 + .10 * mid)[..., None]; col = mixc(col, worn_, np.clip(s * .55 + nick * .55 * wear + hair * .05, 0, 1)); col = col * (1 - .30 * spots * wear)[..., None]
    save(name, col, np.clip(r0 + (r1 - r0) * S(.30, .72, smear * .6 + fine * .4) + .05 * grain + .07 * hair + .10 * s + .12 * spots, .04, 1), met, grain * .16 * bump - s * .5 - nick * .8 * wear + wave * 2, 1.)
metal('cybersteel', rgb(.47, .510, .570), rgb(.78, .81, .85), .17, .235, 1., .42)
metal('cyberdark', rgb(.040, .044, .053), rgb(.24, .25, .27), .085, .20, 1., .6)
metal('cyberblack', rgb(.0135, .0140, .0155), rgb(.085, .085, .088), .24, .42, .0, .8, 2.)
metal('cybronze', rgb(.235, .150, .098), rgb(.52, .38, .27), .16, .36, 1., .8)
# woven underskin, 6 cm a tile: slanting ribs in diamonds
y, x = np.mgrid[0:N, 0:N] / N; a, b = (x + y) * 14, (x - y) * 14; over = (np.floor(a) + np.floor(b)) % 2; t = np.where(over > 0, np.abs(np.sin(a * np.pi)), np.abs(np.sin(b * np.pi))); rib = .5 + .5 * np.sin(np.where(over > 0, b, a) * np.pi * 8)
save('cyrubber', rgb(.0165, .0165, .0180) * (.45 + .8 * t * (.75 + .25 * rib))[..., None], np.clip(.58 - .20 * t + .08 * grain, .2, 1), 0., t * 9 + rib * t * 1.2, 1.)
# blade: x along (0..1), y from the edge (0) to the back (1)
W, H = 4096, 512; v, u = np.mgrid[0:H, 0:W] / np.array([H, W]).reshape(2, 1, 1); n1 = cv2.resize(noise(N, 2, 40, 621, .7)[:N // 4], (W, H)); n2 = cv2.resize(noise(N, 60, 700, 622, .4)[:N // 8], (W, H)); line = .27 + .045 * np.sin(u * 2 * np.pi * 26 + 2.2 * np.sin(u * 2 * np.pi * 7)) + .030 * np.sin(u * 2 * np.pi * 61 + 1) + .05 * (n1 - .5)
ham = S(.012, -.012, v - line); mist = np.exp(-np.maximum(v - line, 0) / .035) * (1 - ham); col = mixc(np.broadcast_to(rgb(.050, .053, .060), (H, W, 3)) * (.85 + .3 * n2)[..., None], rgb(.40, .42, .45), np.clip(ham * (.80 + .2 * n2) + .45 * mist, 0, 1)); save('cyblade', col, np.clip(.11 + .17 * ham + .10 * mist + .05 * n2, .04, 1), 1., None, 1.)
