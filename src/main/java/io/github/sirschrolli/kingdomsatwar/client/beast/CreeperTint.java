package io.github.sirschrolli.kingdomsatwar.client.beast;

import net.minecraft.util.Mth;

/**
 * Wie die Haut des Creepers je Gegend gefärbt wird (seit 2.0): Hell und Dunkel der Bildpunkte bleiben, wie sie im Spiel sind, nur die Farbe wechselt – dazu
 * Muster wie Sandschichten, Risse oder Adern. Der Waldcreeper behält seine Farben.
 */
final class CreeperTint {
    /** Ein Bildpunkt beim Färben. */
    static final class Dab {
        int color;
        /** Der wievielte Anteil der Haut dunkler ist (0 bis 1). */
        float rank;
        /** Wie stark er von selbst leuchtet. */
        float glow;
        /** Um wie viel er höher (oder tiefer) liegt als sonst. */
        float lift;

        void set(int color, float rank) {
            this.color = color;
            this.rank = rank;
            this.glow = 0.0f;
            this.lift = 0.0f;
        }
    }

    private enum Pattern {
        PLAIN, SAND, FROST, SPORES, LEAVES, MUD, SCALES, ROCK, SLATE, EMBERS, VOID
    }

    private final int[] ramp;
    private final Pattern pattern;
    private final int eyes;
    private final int mouth;

    private CreeperTint(Pattern pattern, int eyes, int mouth, int... ramp) {
        this.pattern = pattern;
        this.eyes = eyes;
        this.mouth = mouth;
        this.ramp = ramp;
    }

    static CreeperTint of(String kind) {
        return switch (kind) {
            case "wueste" -> new CreeperTint(Pattern.SAND, 0xFFC23A, 0xFF7A1E, 0xA8803F, 0xCDA862, 0xE3C98A, 0xF6E9C0);
            case "schnee" -> new CreeperTint(Pattern.FROST, 0x7FEFFF, 0x3FA8FF, 0x7FA6C4, 0xB4D0E4, 0xDEECF6, 0xFFFFFF);
            case "hoehle" -> new CreeperTint(Pattern.SPORES, 0x7AFFF0, 0x22C4C8, 0x37454D, 0x51626A, 0x71858A, 0x9DB4B2);
            case "dschungel" -> new CreeperTint(Pattern.LEAVES, 0xFFE44A, 0xFF8A24, 0x1B5522, 0x2C7D2C, 0x4AAA3A, 0x97DA5E);
            case "sumpf" -> new CreeperTint(Pattern.MUD, 0xE6FF5A, 0xA8C828, 0x35371A, 0x535628, 0x767A38, 0xA9AA60);
            case "kueste" -> new CreeperTint(Pattern.SCALES, 0x6AFFF2, 0x22B4C8, 0x1C5866, 0x2D8089, 0x55A9A6, 0xAEE2CC);
            case "berg" -> new CreeperTint(Pattern.ROCK, 0xFFC04A, 0xFF8420, 0x55575C, 0x74777A, 0x94979A, 0xBEC0C2);
            case "tiefe" -> new CreeperTint(Pattern.SLATE, 0xA6F4FF, 0x8A5CF0, 0x20222B, 0x323643, 0x494E5F, 0x6F7589);
            case "glut" -> new CreeperTint(Pattern.EMBERS, 0xFFD24A, 0xFF6A14, 0x1B1311, 0x31221D, 0x4A322A, 0x704A3A);
            case "leere" -> new CreeperTint(Pattern.VOID, 0xF08AFF, 0x9A3CF0, 0xB2B57C, 0xCED19A, 0xE6E8BC, 0xFAFBE4);
            case "riese" -> new CreeperTint(Pattern.PLAIN, 0xD4FF5A, 0x8CE02A);
            default -> new CreeperTint(Pattern.PLAIN, 0xE8FF6A, 0xFFB43A);
        };
    }

    /** Nur die Farbe der Gegend, ohne Muster. */
    void ramp(Dab dab) {
        if (this.ramp.length > 0) {
            float at = Mth.clamp(dab.rank, 0.0f, 1.0f) * (this.ramp.length - 1);
            int k = Math.min((int) at, this.ramp.length - 2);
            dab.color = mix(this.ramp[k], this.ramp[k + 1], at - k);
        }
    }

    /**
     * Färbt einen Bildpunkt.
     *
     * @param y Höhe im Modell: −2 ist der Scheitel, 6 das Kinn, 18 die Hüfte, 24 der Boden
     */
    void paint(Dab dab, float x, float y, float z, int side) {
        float rank = dab.rank;
        boolean face = side == 4 && y < 6.0f;                                                       // (ins Gesicht kommen keine Tupfen, die man für Augen hält)
        switch (this.pattern) {
            case PLAIN -> {}
            case SAND -> {
                // Sandstein: waagrechte Schichten, jede etwas anders
                float layer = y + noise(x, 0.0f, z, 5.0f, 3) * 1.6f;
                float band = noise(0.0f, layer, 0.0f, 1.7f, 11);
                dab.rank = Mth.clamp(rank * 0.62f + band * 0.52f - 0.06f, 0.0f, 1.0f);
                this.ramp(dab);
                if (Mth.positiveModulo(Mth.floor(layer), 4) == 0) {
                    dab.color = mix(dab.color, 0xB0713C, 0.42f);
                    dab.lift = -0.16f;
                }
                if (y > 21.5f) {
                    dab.color = mix(dab.color, 0xDCBC7C, 0.4f);
                }
            }
            case FROST -> {
                // oben frischer Schnee, unten blaues Eis
                dab.rank = Mth.clamp(rank * 0.72f + 0.34f - Mth.clamp((y - 8.0f) / 16.0f, 0.0f, 1.0f) * 0.22f, 0.0f, 1.0f);
                this.ramp(dab);
                if (rank < 0.13f) {
                    dab.color = mix(0x6FC0EA, 0xB6E8FC, hash(x, y, z, 5));
                    dab.lift = 0.22f;
                }
            }
            case SPORES -> {
                float moss = noise(x, y, z, 3.4f, 21);
                this.ramp(dab);
                if (moss > 0.62f) {
                    dab.color = mix(dab.color, 0x3F8F86, 0.55f);
                }
                if (!face && hash(x, y, z, 9) < 0.045f) {
                    dab.color = 0x86FFF0;
                    dab.glow = 0.95f;
                }
            }
            case LEAVES -> {
                // hell gerändert wie ein großes Blatt, mit dunklen Streifen
                float stripe = Mth.sin(y * 1.15f + noise(x, y, z, 4.0f, 7) * 5.0f + Math.abs(x) * 0.9f);
                dab.rank = Mth.clamp(rank * 0.7f + 0.18f + (stripe > 0.72f ? -0.42f : 0.0f), 0.0f, 1.0f);
                this.ramp(dab);
                if (stripe > 0.72f) {
                    dab.lift = -0.14f;
                }
            }
            case MUD -> {
                // Schlamm, der an ihm hinabläuft und nach unten dicker wird
                float drip = noise(x, 0.0f, z, 1.6f, 13) * 9.0f;
                this.ramp(dab);
                if (y > 17.0f - drip * 0.55f || y < 6.0f && y > 5.2f - drip * 0.12f) {
                    dab.color = mix(dab.color, mix(0x3A2B1A, 0x5E4A2E, rank), 0.78f);
                    dab.lift = 0.12f;
                } else if (noise(x, y, z, 2.4f, 17) > 0.68f) {
                    dab.color = mix(dab.color, 0x4F7A2C, 0.55f);
                }
            }
            case SCALES -> {
                // Schuppen, reihenweise versetzt; zu den Füßen hin sandig
                float along = side >> 1 == 0 ? z : x;
                int row = Mth.floor(y * 0.5f + 40.0f);
                boolean seam = Mth.positiveModulo(Mth.floor(along) + (row & 1) * 2, 4) == 0 || Mth.positiveModulo(Mth.floor(y), 2) == 0 && hash(along, row, side, 2) < 0.25f;
                dab.rank = Mth.clamp(rank * 0.66f + 0.24f - (seam ? 0.26f : 0.0f) - Mth.clamp((y - 6.0f) / 30.0f, 0.0f, 0.3f), 0.0f, 1.0f);
                this.ramp(dab);
                if (y > 22.0f) {
                    dab.color = mix(dab.color, 0xE2CC98, 0.55f);
                }
            }
            case ROCK -> {
                float crack = crack(x, y, z, side, 5.0f, 31);
                this.ramp(dab);
                if (crack < (face ? 0.34f : 0.50f)) {
                    dab.color = mix(dab.color, 0x3B3C42, 0.72f);
                    dab.lift = -0.30f;
                } else if (noise(x, y, z, 2.6f, 37) > 0.74f) {
                    dab.color = mix(dab.color, 0x9AA048, 0.55f);
                }
                if (hash(x, y, z, 41) < 0.014f) {
                    dab.color = hash(x, y, z, 43) < 0.5f ? 0xE6AE88 : 0xFFD24A;
                    dab.lift = 0.3f;
                }
            }
            case SLATE -> {
                float layer = noise(0.0f, y + noise(x, 0.0f, z, 4.0f, 3) * 1.2f, 0.0f, 1.5f, 51);
                dab.rank = Mth.clamp(rank * 0.62f + layer * 0.46f - 0.05f, 0.0f, 1.0f);
                this.ramp(dab);
                float spark = hash(x, y, z, 53);
                if (!face && spark < 0.034f) {
                    dab.color = spark < 0.017f ? 0x7AF6E4 : 0xC08AFF;
                    dab.glow = 0.9f;
                }
            }
            case EMBERS -> {
                float crack = crack(x, y, z, side, 4.8f, 61);
                float heat = (face ? 0.36f : 0.52f) + Mth.clamp((y - 4.0f) / 20.0f, 0.0f, 1.0f) * 0.22f;
                this.ramp(dab);
                if (crack < heat) {
                    dab.color = mix(0xFFB83A, 0xF0560E, Mth.clamp(crack / heat, 0.0f, 1.0f));
                    dab.glow = 1.0f - 0.35f * crack / heat;
                    dab.lift = -0.40f;
                } else if (crack < heat * 2.1f) {
                    dab.color = mix(dab.color, 0x8A2E12, 0.42f);
                }
            }
            case VOID -> {
                float vein = crack(x, y, z, side, 6.2f, 71);
                this.ramp(dab);
                if (vein < (face ? 0.30f : 0.46f)) {
                    dab.color = 0xB45CF6;
                    dab.glow = 0.85f;
                    dab.lift = -0.34f;
                } else if (vein < 1.4f) {
                    dab.color = mix(dab.color, 0x9A7AB0, 0.30f);
                }
            }
        }
    }

    /** Die dunklen Punkte im Gesicht: Schwarz bleibt schwarz, ein dunkles Grün wird zum dunkelsten Ton der Gegend. */
    int dark(int color, float light) {
        return this.ramp.length == 0 ? color : mix(0x050505, CreeperHide.shade(this.ramp[0], 0.62f), Mth.clamp(light / 0.24f, 0.0f, 1.0f));
    }

    /** Die Farbe in den Augen ({@code eyes}) oder im Maul; {@code hot}: wie nah an der heißesten Stelle. */
    int ember(boolean eyes, float hot) {
        int color = eyes ? this.eyes : this.mouth;
        return hot > 0.7f ? mix(color, 0xFFFFFF, (hot - 0.7f) * (eyes ? 1.9f : 1.1f)) : mix(CreeperHide.shade(color, 0.72f), color, hot / 0.7f);
    }

    static int mix(int a, int b, float k) {
        float t = Mth.clamp(k, 0.0f, 1.0f);
        int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255));
        int g = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(t, a & 255, b & 255));
    }

    /** Ein fester Zufallswert je Bildpunkt (0 bis 1). */
    private static float hash(float x, float y, float z, int seed) {
        return hash(Mth.floor(x * 2.0f + 0.01f), Mth.floor(y * 2.0f + 0.01f), Mth.floor(z * 2.0f + 0.01f), seed);
    }

    private static float hash(int x, int y, int z, int seed) {
        int h = x * 0x2C1B3C6D ^ y * 0x297A2D39 ^ z * 0x1B56C4E9 ^ seed * 0x9E3779B1;
        h ^= h >>> 15;
        h *= 0x85EBCA77;
        h ^= h >>> 13;
        h *= 0xC2B2AE3D;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    /**
     * Wie weit (Modelleinheiten) ein Bildpunkt vom nächsten Riss weg ist. Jede Fläche ist in Schollen der Größe {@code size} zersprungen; dazwischen laufen gerade,
     * dünne Risse.
     */
    private static float crack(float x, float y, float z, int side, float size, int seed) {
        int axis = side >> 1;
        float a = (axis == 0 ? z : x) / size + 64.0f;
        float b = (axis == 1 ? z : y) / size + 64.0f;
        int ia = Mth.floor(a);
        int ib = Mth.floor(b);
        int plane = seed * 31 + side;
        float nearA = 0.0f;
        float nearB = 0.0f;
        float least = Float.MAX_VALUE;
        for (int k = 0; k < 9; k++) {
            int ca = ia + k % 3 - 1;
            int cb = ib + k / 3 - 1;
            float da = ca + 0.12f + 0.76f * hash(ca, cb, 1, plane) - a;
            float db = cb + 0.12f + 0.76f * hash(ca, cb, 2, plane) - b;
            if (da * da + db * db < least) {
                least = da * da + db * db;
                nearA = da;
                nearB = db;
            }
        }
        float edge = 9.0f;
        for (int k = 0; k < 25; k++) {
            int ca = ia + k % 5 - 2;
            int cb = ib + k / 5 - 2;
            float da = ca + 0.12f + 0.76f * hash(ca, cb, 1, plane) - a;
            float db = cb + 0.12f + 0.76f * hash(ca, cb, 2, plane) - b;
            float wa = da - nearA;
            float wb = db - nearB;
            float length = Mth.sqrt(wa * wa + wb * wb);
            if (length > 1.0e-4f) {
                edge = Math.min(edge, ((nearA + da) * wa + (nearB + db) * wb) * 0.5f / length);
            }
        }
        return edge * size;
    }

    /** Weiches Rauschen (0 bis 1, Mittel ein halb) mit Flecken der Größe {@code size}. */
    private static float noise(float x, float y, float z, float size, int seed) {
        float px = x / size + 64.0f;
        float py = y / size + 64.0f;
        float pz = z / size + 64.0f;
        int ix = Mth.floor(px);
        int iy = Mth.floor(py);
        int iz = Mth.floor(pz);
        float fx = (float) Mth.smoothstep(px - ix);
        float fy = (float) Mth.smoothstep(py - iy);
        float fz = (float) Mth.smoothstep(pz - iz);
        float sum = 0.0f;
        for (int k = 0; k < 8; k++) {
            int dx = k & 1;
            int dy = k >> 1 & 1;
            int dz = k >> 2;
            sum += hash(ix + dx, iy + dy, iz + dz, seed) * (dx == 0 ? 1.0f - fx : fx) * (dy == 0 ? 1.0f - fy : fy) * (dz == 0 ? 1.0f - fz : fz);
        }
        return sum;
    }
}
