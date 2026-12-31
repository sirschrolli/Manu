package io.github.sirschrolli.kingdomsatwar.client.dragon;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/**
 * Gefärbte Drachen (seit 2.0): Was an seinem Bild kräftig gefärbt ist – Schuppen, Bauch, Flughaut –, nimmt den Ton des Farbstoffs an; Krallen, Zähne und dunkle Schuppen bleiben,
 * und alle Schatten auch. Gerechnet wird einmal je Bild und Farbe, nebenher; bis es fertig ist, sieht man ihn noch in seiner eigenen Farbe.
 *
 * <p>Die Farben rechnen im gleichabständigen Raum OKLab: So wird aus Orange ein Blau, das gleich hell wirkt.
 */
public final class DragonDye {
    /** Die Farbe der Schuppen je Farbstoff: satter und edler als der Farbstoff selbst. */
    private static final Map<DyeColor, Integer> SCALES = Map.ofEntries(Map.entry(DyeColor.WHITE, 0xE4E8EC), Map.entry(DyeColor.LIGHT_GRAY, 0xA9AFB6),
            Map.entry(DyeColor.GRAY, 0x5C626C), Map.entry(DyeColor.BLACK, 0x221F28), Map.entry(DyeColor.BROWN, 0x704524), Map.entry(DyeColor.RED, 0xA81C26),
            Map.entry(DyeColor.ORANGE, 0xDC6414), Map.entry(DyeColor.YELLOW, 0xE2B21C), Map.entry(DyeColor.LIME, 0x74B428), Map.entry(DyeColor.GREEN, 0x3F7A2C),
            Map.entry(DyeColor.CYAN, 0x178690), Map.entry(DyeColor.LIGHT_BLUE, 0x56A6DC), Map.entry(DyeColor.BLUE, 0x2A48B4), Map.entry(DyeColor.PURPLE, 0x7430AE),
            Map.entry(DyeColor.MAGENTA, 0xB43AA2), Map.entry(DyeColor.PINK, 0xE07F9E));

    private static final class Entry {
        final CompletableFuture<NativeImage> work;
        @Nullable Identifier texture;

        Entry(CompletableFuture<NativeImage> work) {
            this.work = work;
        }
    }

    private static final Map<String, Entry> DONE = new HashMap<>();
    private static int counter;

    private DragonDye() {}

    /** Dieses Bild in dieser Farbe (solange es noch gerechnet wird, das Bild selbst). */
    public static Identifier texture(Identifier plain, @Nullable DyeColor dye) {
        if (dye == null) {
            return plain;
        }
        Entry entry = DONE.computeIfAbsent(dye.getSerializedName() + "|" + plain, key -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> dye(resources, plain, SCALES.getOrDefault(dye, 0xFFFFFF)), Util.backgroundExecutor()));
        });
        if (entry.texture == null && entry.work.isDone()) {
            if (entry.work.isCompletedExceptionally()) {
                entry.texture = plain;
            } else {
                NativeImage image = entry.work.join();
                entry.texture = KingdomsAtWar.id("dynamic/dragon_" + counter++);
                Minecraft.getInstance().getTextureManager().register(entry.texture, new DynamicTexture(() -> "kingdomsatwar dyed " + plain, image));
            }
        }
        return entry.texture == null ? plain : entry.texture;
    }

    /** Neue Ressourcen: Beim nächsten Anblick wird neu gefärbt. */
    public static void reset() {
        DONE.values().forEach(entry -> {
            if (entry.texture == null) {
                entry.work.thenAccept(NativeImage::close);
            } else if (entry.texture.getPath().startsWith("dynamic/")) {
                Minecraft.getInstance().getTextureManager().release(entry.texture);
            }
        });
        DONE.clear();
    }

    private static NativeImage dye(ResourceManager resources, Identifier plain, int color) {
        NativeImage image;
        try (InputStream in = resources.open(plain)) {
            image = NativeImage.read(in);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        int w = image.getWidth();
        int h = image.getHeight();
        float[] lab = new float[w * h * 3];
        // wie kräftig die Farben dieses Bildes sind, wie hell das Bunte im Mittel ist und welchen Ton es hat
        int[] chroma = new int[256];
        int count = 0;
        float[] o = new float[3];
        for (int i = 0; i < w * h; i++) {
            int argb = image.getPixel(i % w, i / w);
            if (argb >>> 24 == 0) {
                continue;
            }
            toLab(argb, o);
            System.arraycopy(o, 0, lab, i * 3, 3);
            chroma[Math.min(255, (int) (Mth.sqrt(o[1] * o[1] + o[2] * o[2]) * 640.0f))]++;
            count++;
        }
        int left = (int) (count * 0.12f);
        int top = 255;
        while (top > 0 && (left -= chroma[top]) > 0) {
            top--;
        }
        float ref = Math.max(0.04f, top / 640.0f);
        double sum = 0.0;
        double light = 0.0;
        double sin = 0.0;
        double cos = 0.0;
        for (int i = 0; i < w * h; i++) {
            float c = Mth.sqrt(lab[i * 3 + 1] * lab[i * 3 + 1] + lab[i * 3 + 2] * lab[i * 3 + 2]);
            float g = share(c / ref);
            if (g > 0.0f && c > 1.0e-5f) {
                sum += g;
                light += g * lab[i * 3];
                cos += g * lab[i * 3 + 1] / c;
                sin += g * lab[i * 3 + 2] / c;
            }
        }
        if (sum < 1.0) {
            return image;
        }
        float mean = (float) (light / sum);
        float hue = (float) Math.atan2(sin, cos);
        toLab(color, o);
        float wantedLight = o[0];
        float wantedChroma = Mth.sqrt(o[1] * o[1] + o[2] * o[2]);
        float wantedHue = (float) Math.atan2(o[2], o[1]);
        for (int i = 0; i < w * h; i++) {
            int argb = image.getPixel(i % w, i / w);
            if (argb >>> 24 == 0) {
                continue;
            }
            float a = lab[i * 3 + 1];
            float b = lab[i * 3 + 2];
            float c = Mth.sqrt(a * a + b * b);
            float g = share(c / ref);
            if (g < 0.02f) {
                continue;
            }
            float turn = (float) Math.atan2(b, a) - hue;
            turn -= Mth.TWO_PI * Math.round(turn / Mth.TWO_PI);
            float angle = wantedHue + Mth.clamp(turn, -0.6f, 0.6f) * 0.35f;
            float strong = wantedChroma * Math.min(1.25f, c / ref) * g + c * (1.0f - g);
            float bright = Mth.clamp(lab[i * 3] + (wantedLight - mean) * 0.80f * g, 0.06f, 0.96f);
            image.setPixel(i % w, i / w, argb & 0xFF000000 | toRgb(bright, strong * (float) Math.cos(angle), strong * (float) Math.sin(angle)));
        }
        return image;
    }

    /** Wie sehr ein Bildpunkt mitgefärbt wird: gar nicht, was grau ist, ganz, was kräftig ist. */
    private static float share(float c) {
        float g = Mth.clamp((c - 0.10f) / 0.45f, 0.0f, 1.0f);
        return g * g * (3.0f - 2.0f * g);
    }

    private static float linear(int c) {
        float x = c / 255.0f;
        return x <= 0.04045f ? x / 12.92f : (float) Math.pow((x + 0.055f) / 1.055f, 2.4);
    }

    private static int gamma(float x) {
        x = Mth.clamp(x, 0.0f, 1.0f);
        return Math.clamp(Math.round((x <= 0.0031308f ? x * 12.92f : 1.055f * (float) Math.pow(x, 1.0 / 2.4) - 0.055f) * 255.0f), 0, 255);
    }

    private static void toLab(int rgb, float[] out) {
        float r = linear(rgb >> 16 & 255);
        float g = linear(rgb >> 8 & 255);
        float b = linear(rgb & 255);
        float l = (float) Math.cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b);
        float m = (float) Math.cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b);
        float s = (float) Math.cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b);
        out[0] = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s;
        out[1] = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s;
        out[2] = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s;
    }

    private static int toRgb(float light, float a, float b) {
        float l = light + 0.3963377774f * a + 0.2158037573f * b;
        float m = light - 0.1055613458f * a - 0.0638541728f * b;
        float s = light - 0.0894841775f * a - 1.2914855480f * b;
        l = l * l * l;
        m = m * m * m;
        s = s * s * s;
        return gamma(4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s) << 16 | gamma(-1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s) << 8
                | gamma(-0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s);
    }
}
