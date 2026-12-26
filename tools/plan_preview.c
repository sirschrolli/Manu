/* Kern von plan_preview.py: zeichnet texturierte Vierecke mit Tiefenpuffer (perspektivisch richtig, vorn abgeschnitten).
 * gcc -O3 -march=native -ffast-math -shared -fPIC -o plan_preview.so plan_preview.c -lm */
#include <math.h>
#include <stdint.h>

typedef struct { float x, y, z, u, v, l; } V;

static inline float minf(float a, float b) { return a < b ? a : b; }
static inline float maxf(float a, float b) { return a > b ? a : b; }

static void triangle(int W, int H, float *zb, uint8_t *rgb, const V *a, const V *b, const V *c, const uint8_t *tex, int tw, int th,
                     const float *tint, float foc, int translucent) {
    /* Bildschirmkoordinaten; 1/z, u/z, v/z, l/z sind darauf linear */
    float ax = W * 0.5f + a->x / a->z * foc, ay = H * 0.5f - a->y / a->z * foc;
    float bx = W * 0.5f + b->x / b->z * foc, by = H * 0.5f - b->y / b->z * foc;
    float cx = W * 0.5f + c->x / c->z * foc, cy = H * 0.5f - c->y / c->z * foc;
    float area = (bx - ax) * (cy - ay) - (cx - ax) * (by - ay);
    if (area < 1e-6f && area > -1e-6f) return;
    if (area > 0) return; /* Rückseite */
    int x0 = (int)floorf(maxf(0, minf(ax, minf(bx, cx)))), x1 = (int)ceilf(minf(W - 1, maxf(ax, maxf(bx, cx))));
    int y0 = (int)floorf(maxf(0, minf(ay, minf(by, cy)))), y1 = (int)ceilf(minf(H - 1, maxf(ay, maxf(by, cy))));
    if (x0 > x1 || y0 > y1) return;
    float inv = 1.0f / area;
    float ia = 1 / a->z, ib = 1 / b->z, ic = 1 / c->z;
    float ua = a->u * ia, ub = b->u * ib, uc = c->u * ic, va = a->v * ia, vb = b->v * ib, vc = c->v * ic;
    float la = a->l * ia, lb = b->l * ib, lc = c->l * ic;
    for (int y = y0; y <= y1; y++) {
        float py = y + 0.5f;
        for (int x = x0; x <= x1; x++) {
            float px = x + 0.5f;
            float w0 = ((bx - px) * (cy - py) - (cx - px) * (by - py)) * inv;
            float w1 = ((cx - px) * (ay - py) - (ax - px) * (cy - py)) * inv;
            float w2 = 1.0f - w0 - w1;
            if (w0 < -1e-5f || w1 < -1e-5f || w2 < -1e-5f) continue;
            float iz = w0 * ia + w1 * ib + w2 * ic;
            float z = 1.0f / iz;
            float *zp = zb + (long)y * W + x;
            if (z >= *zp) continue;
            int u = (int)floorf((w0 * ua + w1 * ub + w2 * uc) * z), v = (int)floorf((w0 * va + w1 * vb + w2 * vc) * z);
            if (u < 0) u = 0; if (u >= tw) u = tw - 1;
            if (v < 0) v = 0; if (v >= th) v = th - 1;
            const uint8_t *t = tex + ((long)v * tw + u) * 4;
            if (t[3] < 26) continue;
            float l = (w0 * la + w1 * lb + w2 * lc) * z;
            uint8_t *o = rgb + ((long)y * W + x) * 3;
            if (translucent) {
                float al = t[3] / 255.0f;
                for (int k = 0; k < 3; k++) o[k] = (uint8_t)minf(255, o[k] * (1 - al) + t[k] * tint[k] * l * al);
            } else {
                for (int k = 0; k < 3; k++) o[k] = (uint8_t)minf(255, t[k] * tint[k] * l);
                *zp = z;
            }
        }
    }
}

/* pos: n*4*3 im Kameraraum (x rechts, y oben, z vorwärts) ; uv: n*4*2 in Texturpunkten ; light: n*4 ; tint: n*3 ; tex: n ; info: Versatz, Breite, Höhe */
void raster(int W, int H, float *zb, uint8_t *rgb, long n, const float *pos, const float *uv, const float *light, const float *tint,
            const int32_t *tex, const uint8_t *atlas, const int64_t *info, float foc, int translucent) {
    const float NEAR = 0.08f;
    for (long q = 0; q < n; q++) {
        V in[4], out[8];
        int behind = 0;
        for (int i = 0; i < 4; i++) {
            in[i].x = pos[(q * 4 + i) * 3];
            in[i].y = pos[(q * 4 + i) * 3 + 1];
            in[i].z = pos[(q * 4 + i) * 3 + 2];
            in[i].u = uv[(q * 4 + i) * 2];
            in[i].v = uv[(q * 4 + i) * 2 + 1];
            in[i].l = light[q * 4 + i];
            if (in[i].z < NEAR) behind++;
        }
        if (behind == 4) continue;
        int m = 0;
        if (behind) {
            for (int i = 0; i < 4; i++) {
                V *p = &in[i], *r = &in[(i + 1) & 3];
                if (p->z >= NEAR) out[m++] = *p;
                if ((p->z >= NEAR) != (r->z >= NEAR)) {
                    float t = (NEAR - p->z) / (r->z - p->z);
                    V s = {p->x + (r->x - p->x) * t, p->y + (r->y - p->y) * t, NEAR, p->u + (r->u - p->u) * t, p->v + (r->v - p->v) * t,
                           p->l + (r->l - p->l) * t};
                    out[m++] = s;
                }
            }
        } else {
            for (int i = 0; i < 4; i++) out[m++] = in[i];
        }
        const int64_t *ti = info + (long)tex[q] * 3;
        for (int i = 1; i + 1 < m; i++)
            triangle(W, H, zb, rgb, &out[0], &out[i], &out[i + 1], atlas + ti[0], (int)ti[1], (int)ti[2], tint + q * 3, foc, translucent);
    }
}

/* Lichtausbreitung: Himmelslicht (von oben ungeschwächt) und Blocklicht, je Schritt eins weniger ; opaque: Licht hält hier an */
void light(int X, int Y, int Z, const uint8_t *opaque, const uint8_t *emit, uint8_t *sky, uint8_t *blk) {
#define AT(x, y, z) (((long)(y) * Z + (z)) * X + (x))
    for (int z = 0; z < Z; z++)
        for (int x = 0; x < X; x++)
            for (int y = Y - 1; y >= 0 && !opaque[AT(x, y, z)]; y--) sky[AT(x, y, z)] = 15;
    for (long i = 0; i < (long)X * Y * Z; i++) blk[i] = emit[i];
    for (int pass = 0; pass < 2; pass++) {
        uint8_t *l = pass ? blk : sky;
        for (int level = 15; level > 1; level--)
            for (int y = 0; y < Y; y++)
                for (int z = 0; z < Z; z++)
                    for (int x = 0; x < X; x++) {
                        if (l[AT(x, y, z)] != level) continue;
                        if (opaque[AT(x, y, z)] && !(pass && emit[AT(x, y, z)])) continue;
                        const int d[6][3] = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
                        for (int k = 0; k < 6; k++) {
                            int a = x + d[k][0], b = y + d[k][1], c = z + d[k][2];
                            if (a < 0 || b < 0 || c < 0 || a >= X || b >= Y || c >= Z) continue;
                            if (opaque[AT(a, b, c)]) continue;
                            if (l[AT(a, b, c)] < level - 1) l[AT(a, b, c)] = level - 1;
                        }
                    }
    }
}
