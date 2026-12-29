package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Die Texturen der Truppen (seit 2.0): Ein ganzes Heer trägt dieselbe – Farben und Wappen seines Reichs, dazu Stahl, Leder, Tuch und Pelz, wie
 * sie dort üblich sind. Die Leute darin (Haut, Haar, Augen) haben zwölf eigene. Aufbau der kodierten Bilder wie bei {@link LordTextures};
 * gerechnet wird nebenher.
 */
final class TroopTextures {
    /** So viele Reiche zugleich. */
    private static final int MAX = 8;

    private static final class Entry {
        final CompletableFuture<NativeImage> work;
        @Nullable Identifier texture;

        Entry(CompletableFuture<NativeImage> work) {
            this.work = work;
        }
    }

    private static final Map<String, Entry> GEAR = new LinkedHashMap<>(16, 0.75f, true);
    private static final Map<Integer, Entry> FOLK = new HashMap<>();
    private static int counter;

    private TroopTextures() {}

    /** Ausrüstung in den Farben des Reichs ({@code null}: wird noch gerechnet). */
    static @Nullable Identifier gear(Realm realm) {
        Entry entry = GEAR.computeIfAbsent(realm.id(), id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            Map<String, String> choice = choice(realm);
            return new Entry(CompletableFuture.supplyAsync(() -> {
                int[][] ramps = ramps(choice);
                ramps[TroopData.KEYS.indexOf("field")] = LordTextures.fine(LordTraits.dyeRamp(realm.field()));
                ramps[TroopData.KEYS.indexOf("charge")] = LordTextures.fine(LordTraits.dyeRamp(realm.charge()));
                ramps[TroopData.KEYS.indexOf("border")] = LordTextures.fine(LordTraits.dyeRamp(realm.accent()));
                return compose(resources, "gear", ramps, LordTextures.arms(resources, realm));
            }, Util.backgroundExecutor()));
        });
        return texture(entry, "gear " + realm.id());
    }

    /** Haut, Haar und Augen Nummer {@code people}. */
    static @Nullable Identifier folk(int people) {
        Entry entry = FOLK.computeIfAbsent(people, id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            List<String> who = TroopData.PEOPLE.get(Math.floorMod(id, TroopData.PEOPLE.size()));
            Map<String, String> choice = Map.of("skin", who.get(0), "hair", who.get(1), "eye", who.get(2));
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, "folk", ramps(choice), new int[0][]), Util.backgroundExecutor()));
        });
        return texture(entry, "folk " + people);
    }

    private static @Nullable Identifier texture(Entry entry, String name) {
        if (entry.texture == null && entry.work.isDone()) {
            NativeImage image = entry.work.join();
            entry.texture = KingdomsAtWar.id("dynamic/troop_" + counter++);
            Minecraft.getInstance().getTextureManager().register(entry.texture, new DynamicTexture(() -> "kingdomsatwar troop " + name, image));
            trim();
        }
        return entry.texture;
    }

    private static void trim() {
        Iterator<Map.Entry<String, Entry>> all = GEAR.entrySet().iterator();
        while (GEAR.size() > MAX && all.hasNext()) {
            Entry oldest = all.next().getValue();
            if (oldest.texture == null) {
                return;
            }
            Minecraft.getInstance().getTextureManager().release(oldest.texture);
            all.remove();
        }
    }

    static void clear() {
        for (Map<?, Entry> map : List.of(GEAR, FOLK)) {
            for (Entry entry : map.values()) {
                if (entry.texture != null) {
                    Minecraft.getInstance().getTextureManager().release(entry.texture);
                } else {
                    entry.work.thenAccept(NativeImage::close);
                }
            }
            map.clear();
        }
    }

    /** Stahl, Leder, Tuch, Pelz: Die vier großen Reiche haben ihre feste Art, die anderen folgen ihrer Kennung. */
    static Map<String, String> choice(Realm realm) {
        Map<String, String> out = new HashMap<>();
        switch (realm.id()) {
            case "eisenmark" -> put(out, "silver", "dark", "black", "black", "wolf", "grey", "amethyst");
            case "rabenstein" -> put(out, "iron", "dark", "black", "black", "black", "night", "ruby");
            case "dornfels" -> put(out, "gold", "warm", "brown", "brown", "bear", "ochre", "topaz");
            case "silberau" -> put(out, "silver", "bright", "tan", "brown", "white", "moss", "emerald");
            default -> {
                Random random = new Random(realm.id().hashCode() * 0x9E3779B97F4A7C15L ^ 0x54524F4FL);
                random.nextInt();
                put(out, realm.has(Realm.Trait.POOR) ? "iron" : realm.has(Realm.Trait.RICH) ? "gold" : pick(random, "silver", "silver", "bronze", "gold", "iron", "copper"),
                        pick(random, "bright", "bright", "blue", "dark", "warm"), pick(random, "brown", "brown", "black", "red", "tan", "green"),
                        pick(random, "black", "brown", "brown", "red"), pick(random, "wolf", "bear", "fox", "black", "white"),
                        pick(random, "grey", "brown", "ochre", "moss", "night", "wine"), pick(random, "ruby", "sapphire", "emerald", "amethyst", "topaz"));
            }
        }
        return out;
    }

    private static String pick(Random random, String... from) {
        return from[random.nextInt(from.length)];
    }

    private static void put(Map<String, String> out, String trim, String steel, String leather, String hide, String fur, String cloth, String gem) {
        out.put("trim", trim);
        out.put("steel", steel);
        out.put("leather", leather);
        out.put("hide", hide);
        out.put("fur", fur);
        out.put("cloth", cloth);
        out.put("gem", gem);
    }

    private static int[][] ramps(Map<String, String> choice) {
        int[][] out = new int[TroopData.KEYS.size()][];
        for (int i = 0; i < out.length; i++) {
            out[i] = LordTextures.fine(TroopData.ramp(TroopData.KEYS.get(i), choice));
        }
        return out;
    }

    private static NativeImage compose(ResourceManager resources, String name, int[][] ramps, int[][] arms) {
        String path = "textures/entity/troop/" + name;
        try (NativeImage first = LordTextures.read(resources, KingdomsAtWar.id(path + "_a.png"));
                NativeImage second = LordTextures.read(resources, KingdomsAtWar.id(path + "_b.png"))) {
            int w = first.getWidth();
            int h = first.getHeight();
            NativeImage out = new NativeImage(w, h, true);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int a = first.getPixel(x, y);
                    if (a >>> 24 != 0) {
                        out.setPixel(x, y, 0xFF000000 | LordTextures.color(ramps, arms, a, second.getPixel(x, y)));
                    }
                }
            }
            return out;
        }
    }
}
