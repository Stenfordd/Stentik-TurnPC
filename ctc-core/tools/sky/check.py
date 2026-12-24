import sys; sys.path.insert(0,'.')
import t2,t3
for f,F in((t2.observatory,18),(t2.bastion,18),(t2.orrery,18),(t3.spire,20),(t3.cathedral,20)):
    v=f(); bad={}
    for x in range(-20,21):
        for z in range(-20,21):
            if x*x+z*z>400: continue
            if v.get(40+x,F,40+z) is None: bad['hole']=(x,z)
            for y in range(1,8):
                b=v.get(40+x,F+y,40+z)
                if b and x*x+z*z<361: bad.setdefault((b,y),(x,z))
    print(f.__name__,bad)

