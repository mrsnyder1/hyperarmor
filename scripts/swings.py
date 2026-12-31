"""What each part of the body does in the recorded sword swings (mocap.cs.cmu.edu 02_07..09). usage: swings.py [clip...]"""
import sys,os,numpy as np
R=os.path.dirname(os.path.abspath(__file__))+'/..'; sys.path.insert(0,R+'/scripts'); from bvh import load
sm=lambda x,k=9:np.apply_along_axis(lambda c:np.convolve(np.pad(c,k//2,'edge'),np.ones(k)/k,'valid'),0,x)
yaw=lambda M:np.degrees(np.unwrap(np.arctan2(M[:,0,2],M[:,2,2])))
allr=[]
for clip in sys.argv[1:] or ['02_07','02_08','02_09']:
    n,P,G=load(f'{R}/reference/mocap/bvh/{clip}.bvh'); I=n.index; T=G[0]; P,G=P[1:],G[1:]
    L=lambda a,b:np.linalg.norm(P[5,I(a)]-P[5,I(b)]); P=sm(P.reshape(len(P),-1)).reshape(P.shape)*.835/(L('LeftUpLeg','LeftLeg')+L('LeftLeg','LeftFoot'))
    pel=yaw(G[:,0]@T[0].T); ch=yaw(G[:,I('Spine1')]@T[I('Spine1')].T); C=G[:,I('Spine1')]@T[I('Spine1')].T
    hip=P[:,0]; mid=(P[:,I('LeftArm')]+P[:,I('RightArm')])/2; rh,lh=P[:,I('RightHand')],P[:,I('LeftHand')]; el=P[:,I('RightForeArm')]
    hv=np.linalg.norm(np.gradient(rh-hip,axis=0),axis=1)*120; az=np.degrees(np.unwrap(np.arctan2((rh-mid)[:,0],(rh-mid)[:,2])))
    peaks=[i for i in range(70,len(hv)-60) if hv[i]==hv[i-45:i+46].max() and hv[i]>max(1.6,np.percentile(hv,88))]
    for i in peaks:
        # from the last rest of the hand before, to the next after
        a=i-15; 
        while a>i-90 and hv[a]>.25*hv[i]: a-=1
        b=i+6
        while b<i+60 and hv[b]>.25*hv[i]: b+=1
        w=slice(a,b+1); rng=lambda x:x[w].max()-x[w].min(); pk=lambda x:(a+np.argmax(np.abs(np.gradient(x))[w])-i)/120*1000
        fw=np.array([np.sin(np.radians(ch[i])),0,np.cos(np.radians(ch[i]))]); lf=np.array([fw[2],0,-fw[0]]); d=hip[b]-hip[a]
        up=mid-hip; tilt=np.degrees(np.arctan2(np.linalg.norm(up[:,[0,2]],axis=1),up[:,1]))
        reach=np.linalg.norm((rh-P[:,I('RightArm')]),axis=1)
        r=dict(t=i/120,v=hv[i],pre=(i-a)/120,post=(b-i)/120,pel=rng(pel),chest=rng(ch),hand=rng(az),handChest=rng(az-ch),dy=rh[b,1]-rh[a,1],two=np.linalg.norm(rh[i]-lh[i]),fwd=d@fw,side=d@lf,drop=hip[w,1].max()-hip[w,1].min(),tilt=rng(tilt),r0=reach[a],r1=reach[i],pkPel=pk(pel),pkCh=pk(ch),
               path=np.linalg.norm(np.diff((rh)[w],axis=0),axis=1).sum(),shoulder=np.linalg.norm(np.diff(P[w,I('RightArm')],axis=0),axis=1).sum(),hipm=np.linalg.norm(np.diff(hip[w],axis=0),axis=1).sum(), stance=np.linalg.norm((P[i,I('LeftFoot')]-P[i,I('RightFoot')])[[0,2]]))
        allr.append(r); print(clip,' '.join(f'{k} {x:.2f}' if abs(x)<9 else f'{k} {x:.0f}' for k,x in r.items()))
print('MEDIAN',' '.join(f'{k} {np.median([r[k] for r in allr]):.2f}' for k in allr[0])); print('TOP QUARTER',' '.join(f'{k} {np.percentile([abs(r[k]) for r in allr],75):.2f}' for k in allr[0]))
