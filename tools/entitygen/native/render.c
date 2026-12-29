/*
 * Schneller Zeichner für die Vorschau der Mob-Modelle (Tiefenpuffer, perspektivisch richtige Texturen, weiche Schatten) und das
 * Einbacken der Umgebungsverdeckung (Schatten in Fugen, unter Schulterstücken, Gürteln, Kinn …) in die gemalten Texturen.
 * Wird von stage.py bei Bedarf übersetzt; nichts davon kommt in die Mod.
 */
#include <math.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

typedef struct { float x, y, w, u, v; } V;          /* Bildpunkt, 1/Tiefe, Textur mal 1/Tiefe */

/* tris: n * (3 Ecken * 5 + Licht r,g,b + Deckkraft) ; tex: RGBA8 ; glow: RGBA8 oder NULL ; tint: Farbe je Dreieck */
void draw(int W, int H, float *zbuf, float *rgb, const float *tris, int n, const uint8_t *tex, const uint8_t *glow, int tw, int th,
          int blend)
{
    const int S = 19;
    for (int i = 0; i < n; i++) {
        const float *t = tris + (size_t) i * S;
        V a = {t[0], t[1], t[2], t[3], t[4]}, b = {t[5], t[6], t[7], t[8], t[9]}, c = {t[10], t[11], t[12], t[13], t[14]};
        float lr = t[15], lg = t[16], lb = t[17], op = t[18];
        float area = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x);
        if (fabsf(area) < 1e-9f) continue;
        float minx = fminf(a.x, fminf(b.x, c.x)), maxx = fmaxf(a.x, fmaxf(b.x, c.x));
        float miny = fminf(a.y, fminf(b.y, c.y)), maxy = fmaxf(a.y, fmaxf(b.y, c.y));
        int x0 = (int) fmaxf(0, floorf(minx)), x1 = (int) fminf(W - 1, ceilf(maxx));
        int y0 = (int) fmaxf(0, floorf(miny)), y1 = (int) fminf(H - 1, ceilf(maxy));
        float inv = 1.0f / area;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                float px = x + 0.5f, py = y + 0.5f;
                float w0 = ((b.x - px) * (c.y - py) - (b.y - py) * (c.x - px)) * inv;
                float w1 = ((c.x - px) * (a.y - py) - (c.y - py) * (a.x - px)) * inv;
                float w2 = 1.0f - w0 - w1;
                if (w0 < -1e-5f || w1 < -1e-5f || w2 < -1e-5f) continue;
                float w = w0 * a.w + w1 * b.w + w2 * c.w;
                size_t k = (size_t) y * W + x;
                if (w <= zbuf[k] + (blend ? -1e-7f : 1e-9f)) continue;
                float u = (w0 * a.u + w1 * b.u + w2 * c.u) / w, v = (w0 * a.v + w1 * b.v + w2 * c.v) / w;
                int iu = (int) floorf(u), iv = (int) floorf(v);
                iu = iu < 0 ? 0 : iu >= tw ? tw - 1 : iu;
                iv = iv < 0 ? 0 : iv >= th ? th - 1 : iv;
                const uint8_t *q = tex + 4 * ((size_t) iv * tw + iu);
                if (q[3] < 26) continue;
                float al = blend ? q[3] / 255.0f * op : 1.0f;
                float r = q[0] * lr, g = q[1] * lg, bl = q[2] * lb;
                if (glow) {
                    const uint8_t *e = glow + 4 * ((size_t) iv * tw + iu);
                    float ga = e[3] / 255.0f;
                    r = r * (1 - ga * 0.5f) + e[0] * ga;
                    g = g * (1 - ga * 0.5f) + e[1] * ga;
                    bl = bl * (1 - ga * 0.5f) + e[2] * ga;
                }
                float *o = rgb + 3 * k;
                if (blend == 2) {            /* Licht obenauf */
                    o[0] += r * al; o[1] += g * al; o[2] += bl * al;
                } else {
                    o[0] = o[0] * (1 - al) + r * al; o[1] = o[1] * (1 - al) + g * al; o[2] = o[2] * (1 - al) + bl * al;
                }
                if (!blend) zbuf[k] = w;
            }
        }
    }
}

static inline float frand(uint32_t *s)
{
    *s ^= *s << 13; *s ^= *s >> 17; *s ^= *s << 5;
    return (*s & 0xFFFFFF) / 16777216.0f;
}

/*
 * Verdeckung je Punkt (0 frei … 1 ganz verdeckt). pts/nrm: n*3 ; boxes: m*(9 Drehung [Zeilen: Weltachse der Quaderachse], 3 Mitte,
 * 3 halbe Kanten, 1 Radius) ; own: Quader, zu dem der Punkt gehört ; mask: n*? – erlaubt (pg[i] & bg[j]) != 0
 */
void occlusion(const float *pts, const float *nrm, const int *own, const int *pg, int n, const float *boxes, const int *bg, int m,
               int rays, float maxd, float *out)
{
    int *near = malloc(sizeof(int) * (m > 0 ? m : 1));
    for (int i = 0; i < n; i++) {
        const float *p = pts + 3 * (size_t) i, *nn = nrm + 3 * (size_t) i;
        int cnt = 0;
        for (int j = 0; j < m; j++) {
            if (j == own[i] || !(pg[i] & bg[j])) continue;
            const float *b = boxes + 16 * (size_t) j;
            float dx = b[9] - p[0], dy = b[10] - p[1], dz = b[11] - p[2];
            float r = b[15] + maxd;
            if (dx * dx + dy * dy + dz * dz < r * r) near[cnt++] = j;
        }
        if (!cnt) { out[i] = 0; continue; }
        /* Achsen um die Flächennormale */
        float tx, ty, tz;
        if (fabsf(nn[0]) < 0.7f) { tx = 0; ty = -nn[2]; tz = nn[1]; } else { tx = nn[2]; ty = 0; tz = -nn[0]; }
        float tl = 1.0f / sqrtf(tx * tx + ty * ty + tz * tz);
        tx *= tl; ty *= tl; tz *= tl;
        float bx = nn[1] * tz - nn[2] * ty, by = nn[2] * tx - nn[0] * tz, bz = nn[0] * ty - nn[1] * tx;
        uint32_t s = 2463534242u ^ (uint32_t) (i * 7919 + 17);
        float rot = frand(&s), sum = 0;
        for (int k = 0; k < rays; k++) {
            float u1 = (k + 0.5f) / rays, u2 = rot + k * 0.61803398875f;
            u2 -= floorf(u2);
            float rr = sqrtf(u1), ph = 6.2831853f * u2;
            float a = rr * cosf(ph), c = rr * sinf(ph), z = sqrtf(1 - u1);
            float d[3] = {a * tx + c * bx + z * nn[0], a * ty + c * by + z * nn[1], a * tz + c * bz + z * nn[2]};
            float best = maxd;
            for (int q = 0; q < cnt; q++) {
                const float *b = boxes + 16 * (size_t) near[q];
                float ox = p[0] - b[9], oy = p[1] - b[10], oz = p[2] - b[11];
                float t0 = 0.0f, t1 = best;
                int hit = 1;
                for (int ax = 0; ax < 3; ax++) {
                    float o = b[3 * ax] * ox + b[3 * ax + 1] * oy + b[3 * ax + 2] * oz;
                    float dd = b[3 * ax] * d[0] + b[3 * ax + 1] * d[1] + b[3 * ax + 2] * d[2];
                    float e = b[12 + ax];
                    if (fabsf(dd) < 1e-7f) { if (fabsf(o) > e) { hit = 0; break; } continue; }
                    float ta = (-e - o) / dd, tb = (e - o) / dd;
                    if (ta > tb) { float h = ta; ta = tb; tb = h; }
                    if (ta > t0) t0 = ta;
                    if (tb < t1) t1 = tb;
                    if (t0 > t1) { hit = 0; break; }
                }
                if (hit && t0 < best) best = t0;
            }
            if (best < maxd) { float f = 1.0f - best / maxd; sum += f; }
        }
        out[i] = sum / rays;
    }
    free(near);
}
