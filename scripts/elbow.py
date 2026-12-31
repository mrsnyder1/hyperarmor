"""Takes the elbow's plates out of the forearm: they are a bone of their own, because the forearm turns with the hand and they do not."""
import numpy as np
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components
def split(d, at=1.083):
    out = []
    for p in d['parts']:
        if p['bone'] != 'fore': out.append(p); continue
        V, F, n = p['V'], p['F'], len(p['V']); k = connected_components(coo_matrix((np.ones(len(F) * 3), (np.repeat(F[:, 0], 3), F[:, 1:].ravel())), (n, n)), directed=False)[1]
        lo = np.full(k.max() + 1, 9.); hi = -lo; np.minimum.at(lo, k, V[:, 1]); np.maximum.at(hi, k, V[:, 1]); up = ((lo + hi) / 2 > at)[k]
        for b, m in (('fore', ~up), ('elbow', up)):
            if not m.any(): continue
            new = np.cumsum(m) - 1; f = m[F[:, 0]]; out.append(dict(p, bone=b, V=V[m], UV=p['UV'][m], F=new[F[f]].astype(p['F'].dtype), N=p['N'][f]))
    return dict(d, parts=out, bones=dict(d['bones'], elbow=d['bones']['fore'], open=d['bones']['hand'], openc=d['bones']['handc']))
