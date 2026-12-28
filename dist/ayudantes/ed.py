B='/mnt/games/Codex/2026-11-10/Claude/launcher-celular/app/src/main/java/app/vidrio/'
def ed(f,*rs):
    p=f if f[0]=='/' else B+f; t=open(p).read()
    for a,c in rs:
        assert t.count(a)==1,(f,t.count(a),a); t=t.replace(a,c)
    open(p,'w').write(t)
def imp(f,*names):
    p=B+f; L=open(p).read().split('\n')
    k=[i for i,l in enumerate(L) if l.startswith('import ')]
    s=sorted(set(L[i] for i in k)|set('import '+n for n in names))
    open(p,'w').write('\n'.join(L[:k[0]]+s+L[k[-1]+1:]))
