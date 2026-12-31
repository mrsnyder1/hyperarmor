"""Cycles look at the suit. usage: blender -b -P preview.py -- samurai.pkl out_prefix name:ex,ey,ez:tx,ty,tz:lens ...   (points in model space: x left, y up, z ahead)
env HORNS=1 adds the ox horns, KATANA=1 puts the sword in the right hand, ONLY=bone,bone, SIZE, SAMPLES, LIGHT=dark|soft"""
import bpy, sys, pickle, json, os, math, numpy as np
from mathutils import Vector
E = os.environ.get; here = os.path.dirname(os.path.abspath(__file__)); pkl, prefix, *views = sys.argv[sys.argv.index('--') + 1:]
d = pickle.load(open(pkl, 'rb')); M = json.load(open(here + '/materials.json')); bpy.ops.wm.read_factory_settings(use_empty=True); s = bpy.context.scene
def image(n, data): i = bpy.data.images.load(f'{here}/../build/tex/{n}.png', check_existing=True); i.colorspace_settings.name = 'Non-Color' if data else 'sRGB'; i.alpha_mode = 'CHANNEL_PACKED'; return i
def material(n):
    if n in bpy.data.materials: return bpy.data.materials[n]
    c = M[n]; m = bpy.data.materials.new(n); m.use_nodes = True; t = m.node_tree; N, L = t.nodes, t.links; b = N['Principled BSDF']; b.inputs['IOR'].default_value = 1.5
    if 'plain' in c: b.inputs['Base Color'].default_value = c['plain'] + [1]; b.inputs['Roughness'].default_value = c['rough']; b.inputs['Metallic'].default_value = c.get('metal', 0)
    if c.get('kind') == 12 and 'tex' not in c:      # what scene/materials/quartz.glsl does, roughly
        clear = c['metal']; b.inputs['Metallic'].default_value = 0; g = N.new('ShaderNodeNewGeometry'); mp = N.new('ShaderNodeVectorMath'); mp.operation = 'MULTIPLY_ADD'; L.new(g.outputs['Incoming'], mp.inputs[0]); mp.inputs[1].default_value = (-.012,) * 3; L.new(g.outputs['Position'], mp.inputs[2])
        no = N.new('ShaderNodeTexNoise'); no.inputs['Scale'].default_value = 11; no.inputs['Detail'].default_value = 6; no.inputs['Distortion'].default_value = 1.2; L.new(mp.outputs[0], no.inputs['Vector']); r = N.new('ShaderNodeMapRange'); L.new(no.outputs[0], r.inputs[0]); r.inputs[1].default_value = .34; r.inputs[2].default_value = .72
        vo = N.new('ShaderNodeTexVoronoi'); vo.feature = 'DISTANCE_TO_EDGE'; vo.inputs['Scale'].default_value = 13; L.new(mp.outputs[0], vo.inputs['Vector']); k = N.new('ShaderNodeMapRange'); L.new(vo.outputs[0], k.inputs[0]); k.inputs[1].default_value = .035; k.inputs[2].default_value = 0
        lw = N.new('ShaderNodeLayerWeight'); lw.inputs[0].default_value = .35; ma = lambda op, x, y: (lambda q: (setattr(q, 'operation', op), [L.new(z, q.inputs[i]) if hasattr(z, 'links') else setattr(q.inputs[i], 'default_value', z) for i, z in enumerate((x, y))], q.outputs[0])[-1])(N.new('ShaderNodeMath'))
        milk = ma('ADD', ma('MULTIPLY', r.outputs[0], .62), ma('ADD', ma('MULTIPLY', lw.outputs[1], .5), (1 - clear) * .62 - .28)); milk = ma('MAXIMUM', milk, ma('MULTIPLY', k.outputs[0], ma('MULTIPLY', r.outputs[0], .8))); mx = N.new('ShaderNodeMix'); mx.data_type = 'RGBA'; mx.clamp_factor = True; L.new(milk, mx.inputs[0]); mx.inputs[6].default_value = (.085, .080, .078, 1); mx.inputs[7].default_value = c['plain'] + [1]; L.new(mx.outputs[2], b.inputs['Base Color'])
    if c.get('kind') == 13:      # hot metal: "metalness" is heat
        cr = N.new('ShaderNodeValToRGB'); e = cr.color_ramp.elements; e[0].position, e[0].color = 0, (.9, .01, .001, 1); e[1].position, e[1].color = 1, (1, .62, .12, 1); q = e.new(.55); q.color = (1, .12, .008, 1); st = N.new('ShaderNodeMath'); st.operation = 'POWER'; st.inputs[1].default_value = 2.2; am = N.new('ShaderNodeMath'); am.operation = 'MULTIPLY'; am.inputs[1].default_value = 2.6; L.new(st.outputs[0], am.inputs[0]); L.new(cr.outputs[0], b.inputs['Emission Color']); L.new(am.outputs[0], b.inputs['Emission Strength'])
        if 'plain' in c: b.inputs['Base Color'].default_value = (.03, .02, .02, 1); b.inputs['Metallic'].default_value = 0; [setattr(k.inputs[0], 'default_value', c['metal']) for k in (cr, st)]
    if c.get('kind') == 10: b.inputs['Emission Color'].default_value = c['plain'] + [1]; b.inputs['Emission Strength'].default_value = 6
    if 'tex' in c:
        if 'plain' not in c: a = N.new('ShaderNodeTexImage'); a.image = image(c['tex'], False); L.new(a.outputs[0], b.inputs['Base Color'])
        p = N.new('ShaderNodeTexImage'); p.image = image(c['tex'] + '_pbr', True); q = N.new('ShaderNodeSeparateColor'); L.new(p.outputs[0], q.inputs[0])
        if 'plain' not in c: L.new(q.outputs[2], b.inputs['Roughness']); [L.new(p.outputs[1], t_) for t_ in ((cr.inputs[0], st.inputs[0]) if c.get('kind') == 13 else (b.inputs['Metallic'],))]; b.inputs['Metallic'].default_value = .85 if c.get('kind') == 13 else 0
        k = N.new('ShaderNodeCombineColor'); L.new(q.outputs[0], k.inputs[0]); L.new(q.outputs[1], k.inputs[1]); k.inputs[2].default_value = 1; nm = N.new('ShaderNodeNormalMap'); L.new(k.outputs[0], nm.inputs[1]); L.new(nm.outputs[0], b.inputs['Normal'])
    return m
only = [x for x in E('ONLY', '').split(',') if x]; B = d['bones']; LEFT = ('sode', 'arm', 'fore', 'hand', 'leg', 'shin', 'foot', 'armc', 'forec', 'handc', 'open', 'openc', 'legc', 'shinc', 'footc')
def rx(a): c, q = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -q], [0, q, c]])
def rz(a): c, q = math.cos(a), math.sin(a); return np.array([[c, -q, 0], [q, c, 0], [0, 0, 1]])
def pose(b, V, N):
    b = b[:-1] if b.endswith('c') else b
    """a relaxed stance: arms out a little, elbows bent"""
    J = {k: np.array(v) for k, v in B.items()}
    def app(R, c): nonlocal V, N; V = (V - c) @ R.T + c; N = N @ R.T
    if b in ('fore', 'hand', 'open'): app(rx(-math.radians(28)), J['fore'])
    if b in ('sode', 'arm', 'fore', 'hand', 'open'): app(rz(math.radians(16 if b != 'sode' else 9)), J['arm'])
    if b in ('leg', 'shin', 'foot'): app(rz(math.radians(6)), J['leg'])
    return V, N
def obj(name, V, F, UV, Nn, mat):
    tri = F[:, 2] == F[:, 3]; loops = np.concatenate([F[~tri].ravel(), F[tri][:, :3].ravel()]); cnt = np.concatenate([np.full((~tri).sum(), 4), np.full(tri.sum(), 3)]); me = bpy.data.meshes.new(name); me.vertices.add(len(V)); me.vertices.foreach_set('co', np.stack([V[:, 0], -V[:, 2], V[:, 1]], 1).astype(np.float32).ravel())
    me.loops.add(len(loops)); me.loops.foreach_set('vertex_index', loops.astype(np.int32)); me.polygons.add(len(cnt)); me.polygons.foreach_set('loop_start', np.concatenate([[0], np.cumsum(cnt)[:-1]]).astype(np.int32)); me.polygons.foreach_set('loop_total', cnt.astype(np.int32))
    t = M[mat].get('tile', 1); u = UV[loops] / t if t else UV[loops]; ul = me.uv_layers.new(); ul.data.foreach_set('uv', np.stack([u[:, 0], 1 - u[:, 1]], 1).astype(np.float32).ravel()); me.update()
    n = np.concatenate([Nn[~tri].reshape(-1, 3), Nn[tri][:, :3].reshape(-1, 3)]); me.normals_split_custom_set(np.stack([n[:, 0], -n[:, 2], n[:, 1]], 1)); me.materials.append(material(mat)); o = bpy.data.objects.new(name, me); s.collection.objects.link(o)
for p in d['parts']:
    b = p['bone']
    if only and b not in only: continue
    if b == 'oxhorns' and not E('HORNS') or b in ('katana', 'greatsword', 'longsword', 'blacksword', 'emsword', 'emshield', 'qsword', 'magmasword', 'cykatana') and not E('KATANA') and not E('POSED') and b not in only: continue
    if E('POSED'): obj(b, p['V'], p['F'], p['UV'], p['N'], p['mat']); continue
    side = b[-1] if b[:-1] in ('sode', 'arm', 'fore', 'leg', 'shin', 'foot') and b[-1] in 'xy' else ''; sg = [-1, 1, 1] if side == 'y' else [1, 1, 1]; V, N = pose(b[:-1] if side else b, p['V'] * sg, p['N'] * sg); V, N = V * sg, N * sg
    if b == 'katana' and 'katana' not in only:
        c = np.array(B['hand']) + [.030 * 0 - .030, -.083, .002]; V = p['V'] @ rx(math.radians(-18)).T + c; V, N = [f for f in (lambda q: (q @ rx(-math.radians(28)).T, 0))(V - np.array(B['fore']))][0] + np.array(B['fore']), p['N'] @ (rx(-math.radians(28)) @ rx(math.radians(-18))).T; R = rz(math.radians(16)); V = (V - np.array(B['arm'])) @ R.T + np.array(B['arm']); N = N @ R.T; V, N = V * [-1, 1, 1], N * [-1, 1, 1]
    obj(b, V, p['F'], p['UV'], N, p['mat']); F = p['F']; t3 = F[:, 2] == F[:, 3]; FL = np.where(t3[:, None], F[:, [1, 0, 2, 2]], F[:, ::-1])
    if b in LEFT: obj(b + '_r', V * [-1, 1, 1], FL, p['UV'], np.where(t3[:, None, None], N[:, [1, 0, 2, 2]], N[:, ::-1]) * [-1, 1, 1], p['mat'])
s.render.engine = 'CYCLES'; s.cycles.samples = int(E('SAMPLES', 48)); s.cycles.use_denoising = True; w, h = (int(x) for x in E('SIZE', '900x1200').split('x')); s.render.resolution_x, s.render.resolution_y = w, h; s.view_settings.view_transform = 'AgX'; s.view_settings.look = 'AgX - Medium High Contrast'; s.render.film_transparent = bool(E('ALPHA'))
p = bpy.context.preferences.addons['cycles'].preferences; p.compute_device_type = 'OPTIX'; p.get_devices()
for x in p.devices: x.use = x.type == 'OPTIX'
s.cycles.device = 'GPU'; soft = E('LIGHT', 'soft') == 'soft'; wd = bpy.data.worlds.new('w'); s.world = wd; wd.use_nodes = True; wd.node_tree.nodes['Background'].inputs[0].default_value = (.36, .37, .33, 1) if soft else (.010, .010, .012, 1)
def area(loc, to, size, e, col=(1, 1, 1)):
    l = bpy.data.lights.new('a', 'AREA'); l.shape = 'RECTANGLE'; l.size, l.size_y = size; l.energy = e; l.color = col; o = bpy.data.objects.new('a', l); a, b = (Vector((q[0], -q[2], q[1])) for q in (loc, to)); o.location = a; o.rotation_euler = (b - a).to_track_quat('-Z', 'Y').to_euler(); s.collection.objects.link(o)
area((1.8, 2.7, 2.0), (0, 1.3, 0), (.9, 1.6), 75); area((-2.2, 1.6, 1.2), (0, 1.2, 0), (.35, 2.2), 38 if soft else 50); area((.4, 2.6, -2.0), (0, 1.4, 0), (1.6, .5), 60)
if not soft: area((-1.6, 1.2, -1.3), (0, 1.1, 0), (.7, 2.), 90, (1, .03, .02)); area((1.7, .5, .6), (0, .9, 0), (.4, 1.2), 14, (1, .05, .03))
if not E('ALPHA'):
    bpy.ops.mesh.primitive_plane_add(size=60); g = bpy.data.materials.new('g'); g.use_nodes = True; gb = g.node_tree.nodes['Principled BSDF']; gb.inputs['Base Color'].default_value = (.20, .20, .18, 1) if soft else (.02, .02, .022, 1); gb.inputs['Roughness'].default_value = .5; bpy.context.object.data.materials.append(g)
cam = bpy.data.cameras.new('c'); co = bpy.data.objects.new('c', cam); s.collection.objects.link(co); s.camera = co; cam.clip_start = .02
for v in views:
    n, a, b, f = v.split(':'); a, b = (Vector((q[0], -q[2], q[1])) for q in ([float(x) for x in t.split(',')] for t in (a, b))); co.location = a; co.rotation_euler = (b - a).to_track_quat('-Z', 'Y').to_euler(); cam.lens = float(f); s.render.filepath = prefix + n + '.png'; bpy.ops.render.render(write_still=True)
