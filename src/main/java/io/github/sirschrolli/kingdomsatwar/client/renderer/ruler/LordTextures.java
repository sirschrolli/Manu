package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Texturen der kleineren Herrscher (seit 2.0). In den Dateien stehen keine Farben, sondern je Bildpunkt, welche Tonleiter an welcher
 * Stelle dort liegt (ein Bilderpaar, siehe tools/entitygen/rulers/lords.py); hier kommen die Farben des Reichs hinein – und auf Umhang,
 * Wappenrock und Schild sein echtes Wappen aus den Bannermustern. Gerechnet wird nebenher; höchstens {@value #MAX} Texturen bleiben liegen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class LordTextures {
    private static final int MAX = 24;
    // das Tuch auf den Bannermustern: 20 × 40 Bildpunkte ab (1, 1) auf 64
    static final int CLOTH_W = 20;
    static final int CLOTH_H = 40;

    private record Key(String realm, boolean broken) {}

    private static final class Entry {
        final CompletableFuture<NativeImage> work;
        @Nullable Identifier texture;

        Entry(CompletableFuture<NativeImage> work) {
            this.work = work;
        }
    }

    private static final Map<Key, Entry> KNOWN = new LinkedHashMap<>(16, 0.75f, true);
    private static int counter;

    private LordTextures() {}

    /** Die Textur dieses Herrschers – {@code null}, solange sie noch gerechnet wird. Die der zweiten Phase entsteht gleich mit. */
    public static @Nullable Identifier get(LordTraits traits, boolean broken) {
        entry(traits, !broken);
        Entry entry = entry(traits, broken);
        if (entry.texture == null && entry.work.isDone()) {
            NativeImage image = entry.work.join();
            entry.texture = KingdomsAtWar.id("dynamic/lord_" + counter++);
            Minecraft.getInstance().getTextureManager().register(entry.texture, new DynamicTexture(() -> "kingdomsatwar lord " + traits.key(), image));
            trim();
        }
        return entry.texture;
    }

    private static Entry entry(LordTraits traits, boolean broken) {
        return KNOWN.computeIfAbsent(new Key(traits.key(), broken), key -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, traits, broken), Util.backgroundExecutor()));
        });
    }

    private static void trim() {
        Iterator<Map.Entry<Key, Entry>> all = KNOWN.entrySet().iterator();
        while (KNOWN.size() > MAX && all.hasNext()) {
            Entry oldest = all.next().getValue();
            if (oldest.texture == null) {
                return;                                                                     // noch in Arbeit
            }
            Minecraft.getInstance().getTextureManager().release(oldest.texture);
            all.remove();
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        for (Entry entry : KNOWN.values()) {
            if (entry.texture != null) {
                Minecraft.getInstance().getTextureManager().release(entry.texture);
            } else {
                entry.work.thenAccept(NativeImage::close);
            }
        }
        KNOWN.clear();
        LordTraits.clear();
        LordBars.clear();
        TroopTextures.clear();
    }

    // =====================================================================================
    // Rechnen
    // =====================================================================================

    static NativeImage read(ResourceManager resources, Identifier id) {
        try (InputStream in = resources.open(id)) {
            return NativeImage.read(in);
        } catch (IOException error) {
            KingdomsAtWar.LOGGER.warn("Textur fehlt: {}", id, error);
            return new NativeImage(16, 16, true);
        }
    }

    /** 256 Stufen einer Tonleiter. */
    static int[] fine(int[] ramp) {
        int[] out = new int[256];
        for (int i = 0; i < 256; i++) {
            float x = i / 255.0f * (ramp.length - 1);
            int k = Math.min((int) x, ramp.length - 2);
            out[i] = lerp(ramp[k], ramp[k + 1], x - k);
        }
        return out;
    }

    static int lerp(int a, int b, float t) {
        int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255));
        int g = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(t, a & 255, b & 255));
    }

    /** Das Wappen: je Feld des Tuchs (20 breit, 40 hoch) die Tonleiter seiner Farbe. */
    static int[][] arms(ResourceManager resources, Realm realm) {
        return arms(resources, realm.field(), realm.layers());
    }

    static int[][] arms(ResourceManager resources, net.minecraft.world.item.DyeColor field, java.util.List<Realm.Layer> layers) {
        int[][] out = new int[CLOTH_W * CLOTH_H][];
        java.util.Arrays.fill(out, fine(LordTraits.dyeRamp(field)));
        for (Realm.Layer layer : layers) {
            Identifier pattern = layer.pattern().identifier();
            int[] ramp = fine(LordTraits.dyeRamp(layer.color()));
            try (NativeImage image = read(resources, pattern.withPath(path -> "textures/entity/banner/" + path + ".png"))) {
                int scale = Math.max(1, image.getWidth() / 64);
                if (image.getWidth() < 64) {
                    continue;
                }
                for (int y = 0; y < CLOTH_H; y++) {
                    for (int x = 0; x < CLOTH_W; x++) {
                        if (image.getPixel((1 + x) * scale + scale / 2, (1 + y) * scale + scale / 2) >>> 24 > 127) {
                            out[y * CLOTH_W + x] = ramp;
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Ein Feld des Wappens: Stelle auf dem Tuch und Ton, alles 0 bis 255. */
    static int crest(int[][] arms, int u, int v, int tone) {
        return arms[Math.min(CLOTH_H - 1, v * CLOTH_H >> 8) * CLOTH_W + Math.min(CLOTH_W - 1, u * CLOTH_W >> 8)][tone];
    }

    static NativeImage compose(ResourceManager resources, LordTraits traits, boolean broken) {
        String path = "textures/entity/ruler/" + traits.look() + (broken ? "_broken" : "");
        int[][] ramps = traits.ramps();
        for (int i = 0; i < ramps.length; i++) {
            ramps[i] = fine(ramps[i]);
        }
        int[][] arms = arms(resources, traits.realm());
        try (NativeImage first = read(resources, KingdomsAtWar.id(path + "_a.png")); NativeImage second = read(resources, KingdomsAtWar.id(path + "_b.png"))) {
            int w = first.getWidth();
            int h = first.getHeight();
            NativeImage out = new NativeImage(w, h, true);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int a = first.getPixel(x, y);
                    if (a >>> 24 != 0) {
                        out.setPixel(x, y, 0xFF000000 | color(ramps, arms, a, second.getPixel(x, y)));
                    }
                }
            }
            return out;
        }
    }

    /** Ein Bildpunkt: Tonleiter und Stelle (dazu vielleicht eine zweite) mal Licht – oder ein Feld des Wappens. */
    static int color(int[][] ramps, int[][] arms, int a, int b) {
        int key = a >> 16 & 255;
        int at = a >> 8 & 255;
        float light = (a & 255) / 128.0f;
        int rgb;
        if (key == LordTraits.CREST) {
            rgb = crest(arms, at, b >> 16 & 255, b >> 8 & 255);
        } else {
            rgb = ramps[Math.min(key, ramps.length - 1)][at];
            int share = b & 255;
            if (share > 0) {
                rgb = lerp(rgb, ramps[Math.min(b >> 16 & 255, ramps.length - 1)][b >> 8 & 255], share / 255.0f);
            }
        }
        float dark = 1.0f - Math.min(light, 1.0f);                                          // in den Tiefen einen Hauch kühler
        int r = Mth.clamp(Math.round((rgb >> 16 & 255) * light * (1.0f - 0.05f * dark)), 0, 255);
        int g = Mth.clamp(Math.round((rgb >> 8 & 255) * light * (1.0f - 0.08f * dark)), 0, 255);
        return r << 16 | g << 8 | Mth.clamp(Math.round((rgb & 255) * light), 0, 255);
    }
}
