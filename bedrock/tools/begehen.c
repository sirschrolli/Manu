/* Geht wie ein Spieler durch ein Bauwerk (Gegenstück zu gametest/WalkAudit.java der Java-Mod, hier für das fertige Paket).
 *
 * Alle Längen sind ganze Zahlen: ein Block = 1600 (ein Bildpunkt = 100). Der Spieler ist 0,6 breit und 1,8 hoch, steht auf Blockmitten und Blockgrenzen, steigt von
 * selbst eine Stufe hinauf, springt 1,25 hoch, wenn über seinem Kopf Platz ist, klettert, schwimmt und öffnet Türen, Tore und Klappen. Klappen gelten als beides:
 * offen (man geht hindurch) und so, wie sie gebaut sind (man steht darauf).
 *
 * Gebaut und aufgerufen von begehen.py (gcc -O3 -shared). */
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

typedef int32_t i32;
typedef int64_t i64;
typedef uint64_t u64;

enum { B = 1600, W = 480, EYE = 2592, REACH = 7200, SCAN = 32 * B };
enum { HAZARD = 1, CLIMB = 2, WET = 4, FLAP = 8, ROOF = 16, FREE = 32 };        /* Merkmale eines Zustands */
enum { NONE = INT32_MIN };

typedef struct {
    i32 sx, sy, sz;            /* Größe des Felds samt Rand */
    const uint16_t *cells;     /* [x][y][z] Nummer des Zustands */
    const i32 *first;          /* je Zustand: erster Kasten, die Kästen enden bei first[s + 1] */
    const i32 *boxes;          /* je Kasten sechs Zahlen: x0 y0 z0 x1 y1 z1 */
    const i32 *sight_first;    /* dasselbe für den Umriss, an dem der Blick hängen bleibt */
    const i32 *sight;
    const uint8_t *flags;
    i32 inner[6];              /* das Bauwerk selbst: x0 y0 z0 x1 y1 z1 (einschließlich) */
    i32 step, jump, height, drop;
} World;

static inline int state(const World *w, int x, int y, int z) {
    if (x < 0 || y < 0 || z < 0 || x >= w->sx || y >= w->sy || z >= w->sz) return -1;
    return w->cells[((i64)x * w->sy + y) * w->sz + z];
}

static inline int fdiv(i32 a, i32 b) { return a >= 0 ? a / b : -((-a + b - 1) / b); }

/* Ist der Raum frei? `shut`: Klappen zählen als geschlossen */
static int clear(const World *w, i32 x0, i32 y0, i32 z0, i32 x1, i32 y1, i32 z1, int shut) {
    int bx1 = fdiv(x1 - 1, B), by1 = fdiv(y1 - 1, B), bz1 = fdiv(z1 - 1, B);
    for (int x = fdiv(x0, B); x <= bx1; x++) for (int y = fdiv(y0, B) - 1; y <= by1; y++) for (int z = fdiv(z0, B); z <= bz1; z++) {
        int s = state(w, x, y, z);
        if (s < 0 || (!shut && (w->flags[s] & FLAP))) continue;
        for (int i = w->first[s]; i < w->first[s + 1]; i++) {
            const i32 *b = w->boxes + 6 * i;
            if (b[3] + x * B > x0 && b[0] + x * B < x1 && b[4] + y * B > y0 && b[1] + y * B < y1 && b[5] + z * B > z0 && b[2] + z * B < z1) return 0;
        }
    }
    return 1;
}

/* Die höchste Fläche unter den Füßen, höchstens auf `top`, höchstens `depth` tiefer; NONE: keine (oder Lava, Feuer, Kaktus) */
static i32 ground(const World *w, i32 cx, i32 cz, i32 top, i32 depth, int shut) {
    i32 x0 = cx - W, x1 = cx + W, z0 = cz - W, z1 = cz + W, bottom = top - depth, best = NONE;
    int bad = 0;
    for (int y = fdiv(top, B); y >= fdiv(bottom, B) - 1 && y >= 0; y--) {
        if (best != NONE && best >= y * B + 2400) break;
        for (int x = fdiv(x0, B); x <= fdiv(x1 - 1, B); x++) for (int z = fdiv(z0, B); z <= fdiv(z1 - 1, B); z++) {
            int s = state(w, x, y, z);
            if (s < 0 || (!shut && (w->flags[s] & FLAP))) continue;
            for (int i = w->first[s]; i < w->first[s + 1]; i++) {
                const i32 *b = w->boxes + 6 * i;
                i32 high = b[4] + y * B;
                if (b[3] + x * B > x0 && b[0] + x * B < x1 && b[5] + z * B > z0 && b[2] + z * B < z1 && high <= top && high >= bottom && (best == NONE || high > best)) {
                    best = high;
                    bad = w->flags[s] & HAZARD;
                }
            }
        }
    }
    return bad ? NONE : best;
}

static inline int supported(const World *w, i32 cx, i32 cz, i32 f, int shut) { return ground(w, cx, cz, f + 16, 128, shut) != NONE; }

/* Hält ihn hier etwas ohne Boden: Leiter, Ranke, Wasser? */
static inline int held(const World *w, i32 cx, i32 cz, i32 f) {
    int x = fdiv(cx, B), y = fdiv(f + 16, B), z = fdiv(cz, B), s = state(w, x, y, z);
    if (s >= 0 && (w->flags[s] & (CLIMB | WET))) return 1;
    s = state(w, x, y + 1, z);
    return s >= 0 && (w->flags[s] & WET);
}

/* Unter einem gebauten Dach im Bauwerk: Hier sollte man nicht springen müssen */
static int indoors(const World *w, i32 cx, i32 cz, i32 f) {
    int x = fdiv(cx, B), y = fdiv(f, B), z = fdiv(cz, B);
    if (x < w->inner[0] || y < w->inner[1] || z < w->inner[2] || x > w->inner[3] || y > w->inner[4] || z > w->inner[5]) return 0;
    int up = fdiv(f + w->height, B);
    for (int k = up; k <= up + 6; k++) {
        int s = state(w, x, k, z);
        if (s >= 0 && w->first[s] != w->first[s + 1]) return (w->flags[s] & ROOF) != 0;
    }
    return 0;
}

/* ------------------------------------------------------------------------------------------------ Menge der Stellen */
typedef struct { u64 *slot; u64 mask; i64 count; } Set;

static u64 mix(u64 k) { k ^= k >> 31; k *= 0x9E3779B97F4A7C15ull; k ^= k >> 29; return k; }
static void open_set(Set *s, i64 room) { u64 n = 1024; while ((i64)n < room * 2) n <<= 1; s->slot = calloc(n, 8); s->mask = n - 1; s->count = 0; }
static int add(Set *s, u64 k);
static void grow(Set *s) {
    Set t; open_set(&t, (i64)(s->mask + 1));
    for (u64 i = 0; i <= s->mask; i++) if (s->slot[i]) add(&t, s->slot[i]);
    free(s->slot); *s = t;
}
static int add(Set *s, u64 k) {
    u64 i = mix(k) & s->mask;
    while (s->slot[i]) { if (s->slot[i] == k) return 0; i = (i + 1) & s->mask; }
    s->slot[i] = k;
    if (++s->count * 2 > (i64)s->mask) grow(s);
    return 1;
}

#define KEY(ix, iz, f) (((u64)(ix) << 44) | ((u64)(iz) << 28) | (u64)((f) + 0x100000))
#define KX(k) ((i32)((k) >> 44))
#define KZ(k) ((i32)(((k) >> 28) & 0xFFFF))
#define KF(k) ((i32)((k) & 0xFFFFFFF) - 0x100000)

/* Wohin er zur Nachbarstelle hinaufspringt (mehr als eine Stufe hoch) */
static i32 leap(const World *w, i32 cx, i32 cz, i32 f, i32 nx, i32 nz, int shut) {
    i32 j = ground(w, nx, nz, f + w->jump, w->jump - w->step, shut);
    if (j == NONE || j <= f + w->step) return NONE;
    if (!clear(w, cx - W, f, cz - W, cx + W, j + w->height, cz + W, shut)) return NONE;
    i32 ux0 = (cx < nx ? cx : nx) - W, ux1 = (cx > nx ? cx : nx) + W, uz0 = (cz < nz ? cz : nz) - W, uz1 = (cz > nz ? cz : nz) + W;
    return clear(w, ux0, j, uz0, ux1, j + w->height, uz1, shut) ? j : NONE;
}

/* Wo er landet, wenn er an der Stelle (x, z) von der Höhe f aus fällt: auf dem Boden (höchstens `drop` tiefer), im Wasser oder an einer Leiter – die fängt ihn in jeder
 * Tiefe ohne Schaden auf. NONE: Er stürzte zu tief oder stößt an. */
static i32 land(const World *w, i32 x, i32 z, i32 f, int shut) {
    i32 g = ground(w, x, z, f, w->drop, shut), low = g != NONE ? g : f - 24 * B;
    for (i32 y = f - B / 2; y > low && y > 0; y -= B / 2) {
        if (!clear(w, x - W, y, z - W, x + W, f + w->height, z + W, shut)) return NONE;
        int s = state(w, fdiv(x, B), fdiv(y + 16, B), fdiv(z, B));
        if (s >= 0 && (w->flags[s] & HAZARD)) return NONE;
        if (s >= 0 && (w->flags[s] & (WET | CLIMB))) return y;
    }
    return g != NONE && clear(w, x - W, g, z - W, x + W, f + w->height, z + W, shut) ? g : NONE;
}

/* Säulen, neben denen eine Klappe ist (nur dort lohnt es, offen und geschlossen zu unterscheiden), und Zellen, um die ringsum nur Wasser ist: Dort schwimmt er in jede
 * Richtung, ohne dass man nachsehen muss. */
static void survey(const World *w, uint8_t *flaps, uint8_t *open) {
    i64 layer = (i64)w->sy * w->sz, all = layer * w->sx;
    for (int x = 0; x < w->sx; x++) for (int y = 0; y < w->sy; y++) for (int z = 0; z < w->sz; z++) {
        i64 at = x * layer + (i64)y * w->sz + z;
        int s = w->cells[at];
        open[at] = (w->flags[s] & WET) && !(w->flags[s] & (HAZARD | CLIMB)) && w->first[s] == w->first[s + 1];
        if (w->flags[s] & FLAP) for (int a = x - 1; a <= x + 1; a++) for (int b = z - 1; b <= z + 1; b++) if (a >= 0 && b >= 0 && a < w->sx && b < w->sz) flaps[(i64)a * w->sz + b] = 1;
    }
    uint8_t *old = malloc(all);
    const i64 step[3] = {layer, w->sz, 1};
    const int size[3] = {w->sx, w->sy, w->sz}, less[3] = {1, 1, 1}, more[3] = {1, 2, 1};
    for (int axis = 0; axis < 3; axis++) {
        memcpy(old, open, all);
        for (int x = 0; x < w->sx; x++) for (int y = 0; y < w->sy; y++) for (int z = 0; z < w->sz; z++) {
            i64 at = x * layer + (i64)y * w->sz + z;
            int here = axis == 0 ? x : axis == 1 ? y : z;
            if (!open[at]) continue;
            for (int k = -less[axis]; k <= more[axis]; k++) if (here + k < 0 || here + k >= size[axis] || !old[at + k * step[axis]]) { open[at] = 0; break; }
        }
    }
    free(old);
}

/* Alle Stellen von `starts` aus. jumps: 0 nie, 1 nur draußen, 2 immer, 3 auch über Lücken (Anlauf, höchstens drei Blöcke weit). Gibt die Zahl der Stellen zurück;
 * *out gehört dem Aufrufer (release). */
i64 explore(const World *w, const u64 *starts, i64 n, int jumps, i64 limit, u64 **out, i32 **back) {
    static const int DX[4] = {0, 1, 0, -1}, DZ[4] = {-1, 0, 1, 0};
    Set seen; open_set(&seen, 4096);
    i64 room = n + 4096, tail = 0, head = 0;
    u64 *queue = malloc(room * 8);
    #define VISIT(ix, iz, f) do { i32 _f = (f); if (_f >= -B && _f <= (w->sy + 1) * B) { u64 _k = KEY(ix, iz, _f); if (add(&seen, _k)) { \
        if (tail == room) { room *= 2; queue = realloc(queue, room * 8); if (back) from = realloc(from, room * 4); } if (back) from[tail] = (i32)head - 1; queue[tail++] = _k; } } } while (0)
    i32 *from = back ? malloc(room * 4) : NULL;          /* je Stelle: von welcher aus er sie fand (−1: ein Anfang) */
    for (i64 i = 0; i < n; i++) VISIT(KX(starts[i]), KZ(starts[i]), KF(starts[i]));
    int cellsX = w->sx * 2, cellsZ = w->sz * 2;
    i32 H = w->height;
    uint8_t *flaps = calloc((i64)w->sx * w->sz, 1), *open = malloc((i64)w->sx * w->sy * w->sz);
    survey(w, flaps, open);
    while (head < tail && tail < limit) {
        u64 k = queue[head++];
        int ix = KX(k), iz = KZ(k);
        i32 f = KF(k), cx = ix * (B / 2), cz = iz * (B / 2);
        int bx = ix / 2, by = fdiv(f + 16, B), bz = iz / 2, known = bx < w->sx && bz < w->sz;
        if (known && by >= 0 && by < w->sy && open[((i64)bx * w->sy + by) * w->sz + bz]) {
            for (int d = 0; d < 4; d++) VISIT(ix + DX[d], iz + DZ[d], f);
            VISIT(ix, iz, f + B / 2);
            VISIT(ix, iz, f - B / 2);
            continue;
        }
        for (int shut = known && flaps[(i64)bx * w->sz + bz] ? 0 : 1; shut < 2; shut++) {
            if (!clear(w, cx - W, f, cz - W, cx + W, f + H, cz + W, shut)) continue;
            int on = supported(w, cx, cz, f, shut), hold = held(w, cx, cz, f);
            if (!on && !hold && shut == 0) {        /* er stand auf einer Klappe: Öffnet er sie, fällt er */
                i32 g = land(w, cx, cz, f, 0);
                if (g != NONE) VISIT(ix, iz, g);
                continue;
            }
            if ((hold || (on && held(w, cx, cz, f + B / 2))) && clear(w, cx - W, f, cz - W, cx + W, f + B / 2 + H, cz + W, shut)) VISIT(ix, iz, f + B / 2);
            if (hold) {
                i32 down = f - B / 2;
                if (held(w, cx, cz, down) || supported(w, cx, cz, down, shut)) {
                    if (clear(w, cx - W, down, cz - W, cx + W, f + H, cz + W, shut)) VISIT(ix, iz, down);
                } else {
                    i32 g = ground(w, cx, cz, down, w->drop, shut);
                    if (g != NONE && clear(w, cx - W, g, cz - W, cx + W, f + H, cz + W, shut)) VISIT(ix, iz, g);
                }
            }
            if (on && !hold && held(w, cx, cz, f + B) && clear(w, cx - W, f, cz - W, cx + W, f + B + H, cz + W, shut)
                    && (jumps >= 2 || (jumps == 1 && !indoors(w, cx, cz, f) && !indoors(w, cx, cz, f + B)))) VISIT(ix, iz, f + B);
            for (int d = 0; d < 4; d++) {
                int jx = ix + DX[d], jz = iz + DZ[d], moved = 0;
                if (jx < 0 || jz < 0 || jx >= cellsX || jz >= cellsZ) continue;
                i32 nx = jx * (B / 2), nz = jz * (B / 2);
                i32 ux0 = (cx < nx ? cx : nx) - W, ux1 = (cx > nx ? cx : nx) + W, uz0 = (cz < nz ? cz : nz) - W, uz1 = (cz > nz ? cz : nz) + W;
                i32 g = ground(w, nx, nz, f + w->step, w->step + (hold && !on ? SCAN : w->drop), shut);
                if (g != NONE) {
                    if (g > f) {
                        if (clear(w, ux0, g, uz0, ux1, g + H, uz1, shut) && clear(w, cx - W, f, cz - W, cx + W, g + H, cz + W, shut)) { VISIT(jx, jz, g); moved = 1; }
                    } else if (clear(w, ux0, f, uz0, ux1, f + H, uz1, shut) && clear(w, nx - W, g, nz - W, nx + W, f + H, nz + W, shut)) { VISIT(jx, jz, g); moved = 1; }
                } else if (clear(w, ux0, f, uz0, ux1, f + H, uz1, shut)) {
                    i32 y = land(w, nx, nz, f, shut);          /* ins Wasser, an die Leiter */
                    if (y != NONE) { VISIT(jx, jz, y); moved = 1; }
                }
                if (held(w, nx, nz, f) && clear(w, ux0, f, uz0, ux1, f + H, uz1, shut)) { VISIT(jx, jz, f); moved = 1; }
                if (!moved && on) {
                    i32 j = leap(w, cx, cz, f, nx, nz, shut);
                    if (j != NONE && (jumps >= 2 || (jumps == 1 && !indoors(w, cx, cz, f) && !indoors(w, nx, nz, j)))) VISIT(jx, jz, j);
                }
                if (jumps == 3 && on) for (int far = 2; far <= 7; far++) {
                    int kx = ix + DX[d] * far, kz = iz + DZ[d] * far;
                    if (kx < 0 || kz < 0 || kx >= cellsX || kz >= cellsZ) break;
                    i32 lx = kx * (B / 2), lz = kz * (B / 2), a = f + w->jump;
                    if (!clear(w, (cx < lx ? cx : lx) - W, f + w->jump / 2, (cz < lz ? cz : lz) - W, (cx > lx ? cx : lx) + W, a + H, (cz > lz ? cz : lz) + W, shut)) break;
                    i32 g2 = ground(w, lx, lz, f + (far < 5 ? w->jump : B / 2), (far < 5 ? w->jump : B / 2) + w->drop, shut);
                    if (g2 != NONE && clear(w, lx - W, g2, lz - W, lx + W, a + H, lz + W, shut)) VISIT(kx, kz, g2);
                }
            }
        }
    }
    free(seen.slot); free(flaps); free(open);
    *out = queue;
    if (back) *back = from;
    return tail;
}

void release(void *p) { free(p); }

/* Wo er beginnt. mode 0: auf jeder Standfläche im Rand rings um das Bauwerk; 1: auf der obersten Fläche jeder Säule im Bauwerk; `from`, `to`: Höhen, zwischen denen
 * er stehen darf */
i64 begin(const World *w, int mode, i32 from, i32 to, u64 **out) {
    i64 n = 0, room = 4096;
    u64 *list = malloc(room * 8);
    for (int ix = 0; ix < w->sx * 2; ix++) for (int iz = 0; iz < w->sz * 2; iz++) {
        i32 cx = ix * (B / 2), cz = iz * (B / 2);
        int inside = cx > w->inner[0] * B - B / 2 && cx < (w->inner[3] + 1) * B + B / 2 && cz > w->inner[2] * B - B / 2 && cz < (w->inner[5] + 1) * B + B / 2;
        if (inside == (mode == 0)) continue;
        if (mode == 0) for (int y = w->sy - 2; y > 0; y--) {      /* schwimmend: wo über dem Wasser Luft ist */
            int s = state(w, fdiv(cx, B), y, fdiv(cz, B)), t = state(w, fdiv(cx, B), y + 1, fdiv(cz, B));
            if (s < 0 || t < 0 || !(w->flags[s] & WET) || (w->flags[t] & WET) || !clear(w, cx - W, y * B, cz - W, cx + W, y * B + w->height, cz + W, 1)) continue;
            if (n == room) { room *= 2; list = realloc(list, room * 8); }
            list[n++] = KEY(ix, iz, y * B);
        }
        for (i32 top = w->sy * B; top > 0;) {
            i32 f = ground(w, cx, cz, top, top, 1);
            if (f == NONE) break;
            if (f >= from && f <= to && clear(w, cx - W, f, cz - W, cx + W, f + w->height, cz + W, 1)) {
                if (n == room) { room *= 2; list = realloc(list, room * 8); }
                list[n++] = KEY(ix, iz, f);
                if (mode == 1) break;
            }
            top = f - B / 2;
        }
    }
    *out = list;
    return n;
}

/* Kann er an dieser Stelle stehen? Gibt die Höhe der Füße im Block (x, y, z) zurück (Mitte des Blocks) oder NONE */
i32 stand(const World *w, int x, int y, int z) {
    i32 cx = x * B + B / 2, cz = z * B + B / 2, f = ground(w, cx, cz, y * B + B - 16, B + B / 2, 1);
    return f != NONE && clear(w, cx - W, f, cz - W, cx + W, f + w->height, cz + W, 1) ? f : NONE;
}

/* ------------------------------------------------------------------------------------------------ Sehen und greifen */
/* Schneidet die Strecke p -> q einen Umriss des Blocks (x, y, z)? */
static int hits(const World *w, int s, int x, int y, int z, const double *p, const double *q) {
    for (int i = w->sight_first[s]; i < w->sight_first[s + 1]; i++) {
        const i32 *b = w->sight + 6 * i;
        double lo = 0, hi = 1;
        int c[3] = {x, y, z}, out = 0;
        for (int a = 0; a < 3 && !out; a++) {
            double l = b[a] + (double)c[a] * B, h = b[a + 3] + (double)c[a] * B, d = q[a] - p[a];
            if (d > -1e-9 && d < 1e-9) { out = p[a] <= l || p[a] >= h; continue; }
            double t0 = (l - p[a]) / d, t1 = (h - p[a]) / d;
            if (t0 > t1) { double t = t0; t0 = t1; t1 = t; }
            if (t0 > lo) lo = t0;
            if (t1 < hi) hi = t1;
            out = lo >= hi;
        }
        if (!out) return 1;
    }
    return 0;
}

static int sees(const World *w, const double *eye, int tx, int ty, int tz, int height) {
    double c[3] = {tx * (double)B + 800, ty * (double)B + (height < B ? height / 2.0 : 800), tz * (double)B + 800};
    double points[6][3] = {{c[0], c[1], c[2]}, {c[0], ty * (double)B + (height < 1440 ? height * .95 : 1440), c[2]}, {c[0] - 720, c[1], c[2]}, {c[0] + 720, c[1], c[2]},
                           {c[0], c[1], c[2] - 720}, {c[0], c[1], c[2] + 720}};
    for (int i = 0; i < 6; i++) {
        double *q = points[i], d2 = 0;
        for (int a = 0; a < 3; a++) d2 += (q[a] - eye[a]) * (q[a] - eye[a]);
        if (d2 > (double)REACH * REACH) continue;
        int lo[3], hi[3], t[3] = {tx, ty, tz}, blocked = 0;
        for (int a = 0; a < 3; a++) {
            double l = eye[a] < q[a] ? eye[a] : q[a], h = eye[a] > q[a] ? eye[a] : q[a];
            lo[a] = fdiv((i32)l, B), hi[a] = fdiv((i32)h, B);
        }
        for (int x = lo[0]; x <= hi[0] && !blocked; x++) for (int y = lo[1] - 1; y <= hi[1] && !blocked; y++) for (int z = lo[2]; z <= hi[2] && !blocked; z++) {
            if (x == t[0] && y == t[1] && z == t[2]) continue;
            int s = state(w, x, y, z);
            if (s >= 0 && !(w->flags[s] & (FLAP | FREE)) && hits(w, s, x, y, z, eye, q)) blocked = 1;
        }
        if (!blocked) return 1;
    }
    return 0;
}

/* Je Ziel (x, y, z, Höhe des Umrisses): Greift er es von einer der Stellen aus? */
void reach(const World *w, const u64 *spots, i64 n, const i32 *targets, i64 count, uint8_t *found) {
    memset(found, 0, count);
    /* Ziele nach Säulen (4 x 4 Blöcke) */
    int gx = w->sx / 4 + 1, gz = w->sz / 4 + 1;
    i32 *head = malloc(sizeof(i32) * gx * gz), *next = malloc(sizeof(i32) * (count + 1));
    for (int i = 0; i < gx * gz; i++) head[i] = -1;
    for (i64 i = 0; i < count; i++) { int c = targets[4 * i] / 4 * gz + targets[4 * i + 2] / 4; next[i] = head[c]; head[c] = (i32)i; }
    for (i64 k = 0; k < n; k++) {
        i32 cx = KX(spots[k]) * (B / 2), cz = KZ(spots[k]) * (B / 2), f = KF(spots[k]);
        int bx = fdiv(cx, B), bz = fdiv(cz, B);
        double eye[3] = {cx, f + (w->height < 2880 ? 2032 : EYE), cz};
        for (int i = (bx - 5) / 4 - 1; i <= (bx + 5) / 4; i++) for (int j = (bz - 5) / 4 - 1; j <= (bz + 5) / 4; j++) {
            if (i < 0 || j < 0 || i >= gx || j >= gz) continue;
            for (i32 t = head[i * gz + j]; t >= 0; t = next[t]) {
                if (found[t]) continue;
                const i32 *g = targets + 4 * t;
                double d = 0, p[3] = {g[0] * (double)B, g[1] * (double)B, g[2] * (double)B};
                for (int a = 0; a < 3; a++) { double e = eye[a] < p[a] ? p[a] - eye[a] : eye[a] > p[a] + B ? eye[a] - p[a] - B : 0; d += e * e; }
                if (d <= (double)REACH * REACH && sees(w, eye, g[0], g[1], g[2], g[3])) found[t] = 1;
            }
        }
    }
    free(head); free(next);
}

/* Blöcke, in denen er mit den Füßen war: ein Bit je Zelle (als Byte) */
void feet(const World *w, const u64 *spots, i64 n, uint8_t *out) {
    for (i64 k = 0; k < n; k++) {
        int x = fdiv(KX(spots[k]) * (B / 2), B), z = fdiv(KZ(spots[k]) * (B / 2), B), y = fdiv(KF(spots[k]) + 16, B);
        if (x >= 0 && y >= 0 && z >= 0 && x < w->sx && y < w->sy && z < w->sz) out[((i64)x * w->sy + y) * w->sz + z] = 1;
    }
}

/* Frei? (für Python) */
int is_clear(const World *w, i32 x0, i32 y0, i32 z0, i32 x1, i32 y1, i32 z1, int shut) { return clear(w, x0, y0, z0, x1, y1, z1, shut); }
i32 floor_at(const World *w, i32 cx, i32 cz, i32 top, i32 depth, int shut) { return ground(w, cx, cz, top, depth, shut); }
