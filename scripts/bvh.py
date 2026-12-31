"""Reads a BVH, returns world joints (metres, y up), fps 120. CMU inches/scale: legs scaled to real via leg length printed."""
import numpy as np,re
def load(f):
    L=open(f,encoding='latin1').read().split('\n'); names=[];par=[];off=[];ch=[];st=[];i=0
    while not L[i].startswith('MOTION'):
        w=L[i].split()
        if w:
            if w[0] in('ROOT','JOINT'): par.append(st[-1] if st else -1); names.append(w[1]); off.append(None); ch.append([]); cur=len(names)-1
            elif w[0]=='End': cur=-9
            elif w[0]=='{': st.append(cur)
            elif w[0]=='}': st.pop()
            elif w[0]=='OFFSET' and st[-1]>=0: off[st[-1]]=np.array(w[1:4],float)
            elif w[0]=='CHANNELS': ch[st[-1]]=w[2:]
        i+=1
    d=np.array([[float(x) for x in l.split()] for l in L[i+3:] if l.strip()]); n=len(d)
    def R(ax,a):
        a=np.radians(a);c,s=np.cos(a),np.sin(a);o=np.zeros_like(a);e=o+1
        return np.stack([np.stack(r,-1) for r in {'X':((e,o,o),(o,c,-s),(o,s,c)),'Y':((c,o,s),(o,e,o),(-s,o,c)),'Z':((c,-s,o),(s,c,o),(o,o,e))}[ax]],-2)
    G=[];P=[];k=0
    for j in range(len(names)):
        M=np.tile(np.eye(3),(n,1,1)); t=np.tile(off[j],(n,1))
        for a in ch[j]:
            v=d[:,k];k+=1
            if a.endswith('position'): t=t.copy(); t[:,'XYZ'.index(a[0])]=v if 1 else 0
            else: M=M@R(a[0],v)
        if par[j]<0: G.append(M);P.append(t)
        else: q=par[j]; G.append(G[q]@M); P.append(P[q]+np.einsum('nij,j->ni',G[q],t[0]))
    return names,np.stack(P,1),np.stack(G,1)
