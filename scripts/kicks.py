import sys,numpy as np,os
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__))); from bvh import load
for c,a,b in (('35_01',0,0),('35_17',0,0),('09_01',0,0),('16_08',0,0),('02_08',0,0),('02_07',0,0)):
    n,P,G=load(f'reference/mocap/bvh/{c}.bvh'); I=n.index; P=P[1:]*.0254*2.2/2.2; leg=np.linalg.norm(P[5,I('LeftUpLeg')]-P[5,I('LeftLeg')])+np.linalg.norm(P[5,I('LeftLeg')]-P[5,I('LeftFoot')]); P=P*.835/leg
    q=lambda j:np.linalg.norm(np.diff(P[:,I(j)],2,axis=0)*120,axis=1)
    print(c,{k:(round(float(np.percentile(q(j),99)),2),round(float(q(j).max()),2)) for k,j in (('hips','Hips'),('chest','Spine1'),('hand','RightHand'),('knee','LeftLeg'),('foot','LeftFoot'))})
