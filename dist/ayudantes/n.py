R='app/src/main/java/app/vidrio/'
def ed(p,*rs,root=R):
    t=open(root+p).read()
    for a,b in rs:
        assert t.count(a)==1,(p,t.count(a),a[:100]); t=t.replace(a,b)
    open(root+p,'w').write(t)
def imp(p,*names):
    t=open(R+p).read()
    for n in names:
        l=f'import {n}\n'
        if l not in t: i=t.index('import '); t=t[:i]+l+t[i:]
    open(R+p,'w').write(t)
flags=[
