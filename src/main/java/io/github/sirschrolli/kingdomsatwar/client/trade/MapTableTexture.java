package io.github.sirschrolli.kingdomsatwar.client.trade;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.trade.TerrainMap;
import java.util.ArrayDeque;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Die Landkarte des Kartentischs als Bild (seit 2.3.1): {@value #SIZE} × {@value #SIZE} Pixel, genau so groß, wie sie im Fenster
 * liegt – so bleibt jedes Pixel scharf. Gezeichnet wie eine alte Karte: Landschaften in gedeckten Farben auf Pergament, Hänge
 * geschummert, Wälder getüpfelt, die Küsten mit Tinte nachgezogen, im Meer Uferlinien, ein feines Gradnetz alle 2048 Blöcke und
 * zum Rand hin nachgedunkelt. Es gibt immer nur eine solche Textur; eine neue Karte ersetzt die alte.
 */
public final class MapTableTexture {
    static final int SIZE = TerrainMap.SIZE;
    /** So viele Blöcke deckt ein Pixel. */
    static final double BLOCKS = TerrainMap.SIZE * TerrainMap.STEP / (double) SIZE;

    private static final int PAPER = 0xE9DCB8;
    private static final int INK = 0x4E3B27;
    /** Die Farben der Landschaften (Reihenfolge wie in {@link TerrainMap}). */
    private static final int[] COLORS = {
            0x5C8294,   // tiefes Meer
            0x7DA2AE,   // Meer
            0x6F9CB2,   // Fluss
            0xE6D5A2,   // Strand
            0xBFC27C,   // Wiese
            0x8EA666,   // Wald
            0x6D8A50,   // dunkler Wald
            0x7E9A74,   // Taiga
            0x6C9A4A,   // Dschungel
            0x7B8A5F,   // Sumpf
            0xCDBC76,   // Savanne
            0xE6D194,   // Wüste
            0xC98E5F,   // Tafelberge
            0xF2F0E8,   // Schnee
            0xA39A88,   // Gebirge
            0xB59AA9,   // Pilzland
            0x8A8275,   // Ödland
            0xA79BC2,   // Zauberland
    };

    private static @Nullable Identifier current;
    private static int currentKey;
    private static int counter;

    private MapTableTexture() {}

    /** Die Textur zu dieser Karte (oder {@code null}, solange sie noch gezeichnet wird). */
    static @Nullable Identifier texture(BlockPos table, byte[] map) {
        if (map.length != TerrainMap.SIZE * TerrainMap.SIZE) {
            return null;
        }
        int key = Arrays.hashCode(map) * 31 + table.hashCode();
        if (current != null && key == currentKey) {
            return current;
        }
        release();
        NativeImage image = draw(table, map);
        Identifier id = KingdomsAtWar.id("dynamic/map_table_" + (counter++));
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "kingdomsatwar map table", image));
        current = id;
        currentKey = key;
        return id;
    }

    static void release() {
        if (current != null) {
            Minecraft.getInstance().getTextureManager().release(current);
            current = null;
        }
    }

    private static boolean sea(int kind) {
        return kind == TerrainMap.DEEP_WATER || kind == TerrainMap.WATER;
    }

    private static boolean wooded(int kind) {
        return kind == TerrainMap.FOREST || kind == TerrainMap.DARK_FOREST || kind == TerrainMap.TAIGA || kind == TerrainMap.JUNGLE
                || kind == TerrainMap.SWAMP;
    }

    public static NativeImage draw(BlockPos table, byte[] map) {
        int n = TerrainMap.SIZE;
        int s = SIZE;
        int[] kind = new int[s * s];
        int[] shade = new int[s * s];
        for (int py = 0; py < s; py++) {
            int cz = Math.min(n - 1, py * n / s);
            for (int px = 0; px < s; px++) {
                int cx = Math.min(n - 1, px * n / s);
                int b = map[cz * n + cx] & 0xFF;
                kind[py * s + px] = Math.min(COLORS.length - 1, b & 31);
                shade[py * s + px] = (b >> 5) & 3;
            }
        }
        // ein Flusspunkt ohne Wasser daneben ist ein Zufallstreffer (die Karte tastet nur alle {@code STEP} Blöcke ab): dann Land
        int[] cleaned = kind.clone();
        for (int py = 0; py < s; py++) {
            for (int px = 0; px < s; px++) {
                int i = py * s + px;
                if (kind[i] != TerrainMap.RIVER) {
                    continue;
                }
                int land = -1;
                boolean wet = false;
                int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
                for (int[] a : around) {
                    int nx = px + a[0];
                    int ny = py + a[1];
                    if (nx < 0 || ny < 0 || nx >= s || ny >= s) {
                        continue;
                    }
                    int k = kind[ny * s + nx];
                    if (TerrainMap.water(k)) {
                        wet = true;
                    } else if (land < 0) {
                        land = k;
                    }
                }
                if (!wet && land >= 0) {
                    cleaned[i] = land;
                }
            }
        }
        System.arraycopy(cleaned, 0, kind, 0, kind.length);
        // wie weit ein Meerespixel vom Land ist (für die Uferlinien)
        int[] dist = new int[s * s];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < s * s; i++) {
            if (sea(kind[i])) {
                dist[i] = Integer.MAX_VALUE;
            } else {
                dist[i] = 0;
                queue.add(i);
            }
        }
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int d = dist[i];
            if (d >= 8) {
                continue;
            }
            int x = i % s;
            int y = i / s;
            int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] a : around) {
                int nx = x + a[0];
                int ny = y + a[1];
                if (nx >= 0 && ny >= 0 && nx < s && ny < s && dist[ny * s + nx] > d + 1) {
                    dist[ny * s + nx] = d + 1;
                    queue.add(ny * s + nx);
                }
            }
        }
        // das Gradnetz: alle 2048 Blöcke (in Weltkoordinaten)
        double x0 = table.getX() - TerrainMap.SIZE * TerrainMap.STEP / 2.0;
        double z0 = table.getZ() - TerrainMap.SIZE * TerrainMap.STEP / 2.0;
        boolean[] gridX = new boolean[s];
        boolean[] gridZ = new boolean[s];
        for (int p = 1; p < s; p++) {
            gridX[p] = Math.floorDiv((long) Math.floor(x0 + p * BLOCKS), 2048L) != Math.floorDiv((long) Math.floor(x0 + (p - 1) * BLOCKS), 2048L);
            gridZ[p] = Math.floorDiv((long) Math.floor(z0 + p * BLOCKS), 2048L) != Math.floorDiv((long) Math.floor(z0 + (p - 1) * BLOCKS), 2048L);
        }
        NativeImage image = new NativeImage(s, s, false);
        for (int py = 0; py < s; py++) {
            for (int px = 0; px < s; px++) {
                int i = py * s + px;
                int k = kind[i];
                int hash = hash(px, py);
                int rgb = mix(COLORS[k], PAPER, 0.26f);
                float light = 1.0f;
                if (sea(k)) {
                    int d = dist[i];
                    if (d == 1) {
                        light = 1.07f;          // flaches Wasser am Ufer
                    } else if (d == 3 || d == 6) {
                        light = 0.93f;          // die Uferlinien
                    } else if (d > 7) {
                        light = 0.96f;
                    }
                } else if (k != TerrainMap.RIVER) {
                    int sh = shade[i];
                    boolean steep = k == TerrainMap.MOUNTAIN || k == TerrainMap.SNOW || k == TerrainMap.BADLANDS;
                    light = sh == 0 ? (steep ? 0.80f : 0.88f) : sh == 2 ? (steep ? 1.10f : 1.06f) : 1.0f;
                    if (wooded(k) && hash % (k == TerrainMap.JUNGLE || k == TerrainMap.DARK_FOREST ? 3 : 5) == 0) {
                        light *= 0.84f;          // Bäume als Tüpfel
                    }
                    if (k == TerrainMap.DESERT && hash % 11 == 0) {
                        light *= 0.94f;
                    }
                }
                // Tinte an der Küste (Land neben Meer)
                boolean coast = false;
                if (!sea(k)) {
                    coast = px > 0 && sea(kind[i - 1]) || px < s - 1 && sea(kind[i + 1]) || py > 0 && sea(kind[i - s])
                            || py < s - 1 && sea(kind[i + s]);
                }
                if (coast) {
                    rgb = mix(INK, rgb, 0.72f);
                    light = 1.0f;
                }
                // Gradnetz (gepunktet)
                if ((gridX[px] && py % 2 == 0) || (gridZ[py] && px % 2 == 0)) {
                    light *= 0.88f;
                }
                // Papierkorn und große, blasse Flecken
                light *= 1.0f + ((hash >>> 4 & 15) - 7.5f) / 420.0f;
                light *= 1.0f + 0.03f * blot(px, py);
                // zum Rand hin nachgedunkelt
                int edge = Math.min(Math.min(px, py), Math.min(s - 1 - px, s - 1 - py));
                if (edge < 14) {
                    light *= 0.78f + 0.22f * (float) Math.pow(edge / 14.0, 0.6);
                }
                image.setPixel(px, py, 0xFF000000 | scale(rgb, light));
            }
        }
        return image;
    }

    /** Leise Flecken im Papier (−1 bis 1), weich über die Karte verteilt. */
    private static float blot(int x, int y) {
        double v = Math.sin(x * 0.071 + 1.3) * Math.cos(y * 0.053 - 0.4) + 0.6 * Math.sin((x + y) * 0.037 + 2.1);
        return (float) Math.max(-1.0, Math.min(1.0, v / 1.6));
    }

    private static int hash(int x, int y) {
        int h = x * 73856093 ^ y * 19349663;
        h ^= h >>> 13;
        h *= 0x5BD1E995;
        h ^= h >>> 15;
        return h & 0x7FFFFFFF;
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return r << 16 | g << 8 | bl;
    }

    private static int scale(int rgb, float f) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * f));
        int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * f));
        int b = Math.min(255, Math.round((rgb & 0xFF) * f));
        return r << 16 | g << 8 | b;
    }
}
