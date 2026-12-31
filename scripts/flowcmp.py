"""worst kick of each body part, old -> new, and every new one above a limit. usage: flowcmp.py [limit]"""
import sys,re
P="pelvis chest head lhand rhand tip lknee rknee lfoot rfoot lelbow relbow".split(); lim=float(sys.argv[1]) if len(sys.argv)>1 else 4
def rd(d,s): return {m.group(2)+m.group(1):[tuple(map(float,x)) for x in re.findall(r'([\d.]+)@([\d.]+)',l)] for l in open(f'build/flow/{d}/{s}.txt') if (m:=re.match(r'\s*([\d.]+) s\s+(\S+)',l)) and float(m.group(1))>0}
for s in "samurai knight gold black emerald quartz magma cyborg".split():
    a,b=rd('old',s),rd('new',s); print('%-8s'%s,'  '.join('%s %.1f>%.1f'%(p,max(v[i][0] for v in a.values()),max(v[i][0] for v in b.values())) for i,p in enumerate(P)))
    h=[f'{k} {P[i]} {x[0]}@{x[1]}' for k,v in b.items() for i,x in enumerate(v) if x[0]>lim]
    if h: print('   ',', '.join(h))
