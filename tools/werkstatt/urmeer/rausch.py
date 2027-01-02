"""Minecrafts NormalNoise nachgerechnet (nur für Entwürfe am Gelände)."""
import numpy as np, numba as nb
G = np.array([[1,1,0],[-1,1,0],[1,-1,0],[-1,-1,0],[1,0,1],[-1,0,1],[1,0,-1],[-1,0,-1],[0,1,1],[0,-1,1],[0,1,-1],[0,-1,-1],[1,1,0],[0,-1,1],[-1,1,0],[0,-1,-1]], dtype=np.float64)

@nb.njit(cache=True, fastmath=True)
def _imp(p, o, x, y, z):
    x += o[0]; y += o[1]; z += o[2]
    xi, yi, zi = int(np.floor(x)), int(np.floor(y)), int(np.floor(z))
    x -= xi; y -= yi; z -= zi
    def g(h, a, b, c):
        v = G[h & 15]; return v[0]*a + v[1]*b + v[2]*c
    P = lambda i: p[i & 255]
    a = P(xi); b = P(xi+1)
    aa = P(a+yi); ab = P(a+yi+1); ba = P(b+yi); bb = P(b+yi+1)
    f = lambda t: t*t*t*(t*(t*6-15)+10)
    u, v, w = f(x), f(y), f(z)
    l = lambda t, q, r: q + t*(r-q)
    return l(w, l(v, l(u, g(P(aa+zi), x, y, z), g(P(ba+zi), x-1, y, z)), l(u, g(P(ab+zi), x, y-1, z), g(P(bb+zi), x-1, y-1, z))),
             l(v, l(u, g(P(aa+zi+1), x, y, z-1), g(P(ba+zi+1), x-1, y, z-1)), l(u, g(P(ab+zi+1), x, y-1, z-1), g(P(bb+zi+1), x-1, y-1, z-1))))

@nb.njit(cache=True, fastmath=True, parallel=False)
def _normal(ps, os, amps, first, fac, X, Y, Z, out):
    n = amps.shape[0]
    low = 2.0**first
    vf = 2.0**(n-1)/(2.0**n-1.0)
    for i in range(X.size):
        s = 0.0
        for k in range(2):
            m = 1.0 if k == 0 else 1.0181268882175227
            fr = low; a = vf
            for j in range(n):
                if amps[j] != 0:
                    s += amps[j]*a*_imp(ps[k, j], os[k, j], X.flat[i]*m*fr, Y.flat[i]*m*fr, Z.flat[i]*m*fr)
                fr *= 2; a *= 0.5
        out.flat[i] = s*fac

class Noise:
    def __init__(self, seed, first, *amps):
        r = np.random.default_rng(seed); n = len(amps)
        self.ps = np.stack([np.stack([r.permutation(256) for _ in range(n)]) for _ in range(2)]).astype(np.int64)
        self.os = r.random((2, n, 3))*256
        self.amps = np.array(amps, dtype=np.float64); self.first = float(first)
        nz = [i for i, a in enumerate(amps) if a]
        self.fac = (1/6)/(0.1*(1+1/(nz[-1]-nz[0]+1)))
    def __call__(self, x, y, z):
        x, y, z = np.broadcast_arrays(np.asarray(x, float), np.asarray(y, float), np.asarray(z, float))
        out = np.zeros(x.shape); _normal(self.ps, self.os, self.amps, self.first, self.fac, np.ascontiguousarray(x), np.ascontiguousarray(y), np.ascontiguousarray(z), out)
        return out
