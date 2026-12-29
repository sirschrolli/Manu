package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Die Bossleisten der kleineren Herrscher (seit 2.0): je Kampfart ein Rahmen aus {@code tools/lord_bars.py}, in den hier die Farben des
 * Reichs kommen, sein echtes Wappen (in den Schild), die Krone des Rangs und der Kopf dieses einen Herrschers – mit Rüstung und ohne. So
 * hat jeder Graf und jeder König seine eigene Leiste. Gerechnet wird nebenher, höchstens {@value #MAX} Leisten bleiben liegen.
 */
public final class LordBars {
    private static final int MAX = 12;
    private static final int SIZE = 256;
    // Felder der Textur (wie in tools/lord_bars.py und ruler_bars.py)
    private static final int CROWN_X = 176;
    private static final int CROWN_Y = 128;
    private static final int CROWN_W = 19;
    private static final int CROWN_H = 10;
    /** Hier sitzt die Krone im Rahmen (Mitte des Medaillons minus zehn). */
    private static final int CROWN_AT = 11;
    public static final int SHIELD_X = 116;
    public static final int SHIELD_Y = 130;
    public static final int SHIELD_W = 51;
    public static final int SHIELD_H = 45;

    /** Eine fertige Leiste: Textur, Farbe des Namens, Farben der Teilchen (hell, mittel, Edelstein). */
    public record Look(String style, Identifier texture, int name, int light, int middle, int gem) {}

    private static final class Entry {
        final CompletableFuture<NativeImage> work;
        final long since = Util.getMillis();
        @Nullable Look look;

        Entry(CompletableFuture<NativeImage> work) {
            this.work = work;
        }
    }

    private static final Map<String, Entry> KNOWN = new LinkedHashMap<>(16, 0.75f, true);
    private static int counter;

    private LordBars() {}

    /** Die Leiste für den Herrscher dieses Reichs – {@code null}, solange sie noch entsteht. */
    public static @Nullable Look get(RulerHead head) {
        Entry entry = entry(head);
        if (entry.look == null && entry.work.isDone() && !entry.work.isCompletedExceptionally()) {
            LordTraits traits = LordTraits.of(head);
            Identifier texture = KingdomsAtWar.id("dynamic/lord_bar_" + counter++);
            Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(() -> "kingdomsatwar lord bar " + head.key(), entry.work.join()));
            entry.look = new Look(traits.look(), texture, ARGB.srgbLerp(0.4f, 0xFF000000 | traits.bright(1.0f), 0xFFFFFFFF) & 0xFFFFFF, traits.bright(0.95f), traits.bright(0.6f), traits.color("gem", 0.75f));
            trim();
        }
        return entry.look;
    }

    /** Dauert es zu lange (oder ging etwas schief)? Dann lieber die gewöhnliche Leiste als gar keine. */
    public static boolean late(RulerHead head) {
        Entry entry = entry(head);
        return entry.work.isCompletedExceptionally() || Util.getMillis() - entry.since > 4000L;
    }

    private static Entry entry(RulerHead head) {
        return KNOWN.computeIfAbsent(head.key(), key -> {
            Minecraft minecraft = Minecraft.getInstance();
            ResourceManager resources = minecraft.getResourceManager();
            LordTraits traits = LordTraits.of(head);
            RulerMotion motion = RulerMotion.of(traits.look());
            // ein eigener Knochenbaum: Der andere Faden hat ihn für sich
            ModelPart parts = minecraft.getEntityModels().bakeLayer(ModModelLayers.ruler(traits.look()));
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, traits, motion, parts), Util.backgroundExecutor())
                    .whenComplete((image, error) -> {
                        if (error != null) {
                            KingdomsAtWar.LOGGER.error("Bossleiste von {} misslang", key, error);
                        }
                    }));
        });
    }

    private static void trim() {
        Iterator<Map.Entry<String, Entry>> all = KNOWN.entrySet().iterator();
        while (KNOWN.size() > MAX && all.hasNext()) {
            Entry oldest = all.next().getValue();
            if (oldest.look == null) {
                return;                                                                     // noch in Arbeit
            }
            Minecraft.getInstance().getTextureManager().release(oldest.look.texture());
            all.remove();
        }
    }

    static void clear() {
        for (Entry entry : KNOWN.values()) {
            if (entry.look != null) {
                Minecraft.getInstance().getTextureManager().release(entry.look.texture());
            } else {
                entry.work.thenAccept(NativeImage::close);
            }
        }
        KNOWN.clear();
    }

    // =====================================================================================
    // Rechnen (im anderen Faden)
    // =====================================================================================

    /** Abstand und Höhe, aus der man ihn sieht, je Gestalt. */
    private static float[] view(String look) {
        return switch (look) {
            case "knight" -> new float[] {2.55f, -4.4f};
            case "brute" -> new float[] {2.65f, -3.9f};
            case "fencer" -> new float[] {2.40f, -4.9f};
            default -> new float[] {2.40f, -4.6f};
        };
    }

    private static NativeImage compose(ResourceManager resources, LordTraits traits, RulerMotion motion, ModelPart parts) {
        NativeImage out = frame(resources, traits);
        for (int phase = 0; phase < 2; phase++) {
            boolean broken = phase == 1;
            Set<String> hidden = new HashSet<>(traits.hidden(broken));
            Collections.addAll(hidden, broken ? motion.whole : motion.broken);
            hidden.add("weapon_r");
            hidden.add("weapon_l");
            float[] view = view(traits.look());
            try (NativeImage skin = LordTextures.compose(resources, traits, broken)) {
                int[] face = LordPortrait.draw(parts, skin, hidden, view[0], view[1]);
                for (int i = 0; i < face.length; i++) {
                    out.setPixel(i % LordPortrait.SIZE, (broken ? 192 : 128) + i / LordPortrait.SIZE, face[i]);
                }
            }
        }
        return out;
    }

    /** Der Rahmen in den Farben des Reichs: fester Teil plus zwei gewichtete Tonleitern je Bildpunkt; im Schild das Wappen. */
    private static NativeImage frame(ResourceManager resources, LordTraits traits) {
        int[][] ramps = traits.barRamps();
        for (int i = 0; i < ramps.length; i++) {
            ramps[i] = LordTextures.fine(ramps[i]);
        }
        int[][] arms = LordTextures.arms(resources, traits.realm());
        String path = "textures/gui/boss_bar/lord_" + traits.look();
        NativeImage out = new NativeImage(SIZE, SIZE, true);
        try (NativeImage first = LordTextures.read(resources, KingdomsAtWar.id(path + "_a.png"));
             NativeImage second = LordTextures.read(resources, KingdomsAtWar.id(path + "_b.png"));
             NativeImage fixed = LordTextures.read(resources, KingdomsAtWar.id(path + "_c.png"))) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int a = first.getPixel(x, y);
                    if (a >>> 24 == 0) {
                        continue;
                    }
                    int b = second.getPixel(x, y);
                    int rgb;
                    if ((a >> 16 & 255) == LordTraits.CREST) {
                        rgb = LordTextures.crest(arms, a >> 8 & 255, b >> 16 & 255, b >> 8 & 255);
                    } else {
                        rgb = add(add(fixed.getPixel(x, y), ramps[a >> 16 & 255][a >> 8 & 255], a & 255), ramps[b >> 16 & 255][b >> 8 & 255], b & 255);
                    }
                    out.setPixel(x, y, a & 0xFF000000 | rgb & 0xFFFFFF);
                }
            }
        }
        // die Krone seines Rangs auf den Rahmen
        int row = CROWN_Y + rank(traits.realm()) * CROWN_H;
        for (int y = 0; y < CROWN_H; y++) {
            for (int x = 0; x < CROWN_W; x++) {
                int c = out.getPixel(CROWN_X + x, row + y);
                if (c >>> 24 != 0) {
                    out.setPixel(CROWN_AT + x, y, c);
                }
            }
        }
        return out;
    }

    /** Die Reihe der Kronen: Baron, Graf, Markgraf, Fürst, Herzog, König. */
    private static int rank(Realm realm) {
        return switch (realm.kind()) {
            case BARONY -> 0;
            case COUNTY -> 1;
            case MARCH -> 2;
            case PRINCIPALITY -> 3;
            case DUCHY -> 4;
            case KINGDOM -> 5;
        };
    }

    private static int add(int base, int color, int weight) {
        if (weight == 0) {
            return base;
        }
        int r = Mth.clamp((base >> 16 & 255) + Math.round((color >> 16 & 255) * weight / 255.0f), 0, 255);
        int g = Mth.clamp((base >> 8 & 255) + Math.round((color >> 8 & 255) * weight / 255.0f), 0, 255);
        return r << 16 | g << 8 | Mth.clamp((base & 255) + Math.round((color & 255) * weight / 255.0f), 0, 255);
    }
}
