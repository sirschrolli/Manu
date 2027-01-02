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
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/**
 * Die Texturen der Truppen (seit 2.0): Ein ganzes Heer trägt dieselbe – Farben und Wappen seines Reichs, dazu Stahl, Leder, Tuch und Pelz, wie
 * sie dort üblich sind. Die Leute darin (Haut, Haar, Augen) haben zwölf eigene. Aufbau der kodierten Bilder wie bei {@link LordTextures};
 * gerechnet wird nebenher.
 */
final class TroopTextures {
    /** So viele Heere und Banden zugleich. */
    private static final int MAX = 44;

    private static final class Entry {
        final CompletableFuture<NativeImage> work;
        @Nullable Identifier texture;
        /** Wann sie zuletzt zu sehen war (ms). */
        long seen;

        Entry(CompletableFuture<NativeImage> work) {
            this.work = work;
        }
    }

    private static final Map<String, Entry> GEAR = new LinkedHashMap<>(16, 0.75f, true);
    private static final Map<Integer, Entry> FOLK = new HashMap<>();
    private static int counter;

    private TroopTextures() {}

    /** Ausrüstung in den Farben des Reichs ({@code null}: wird noch gerechnet). {@code worn}: zerkratzt und schmutzig – solange die noch gerechnet wird, die heile. */
    static @Nullable Identifier gear(Realm realm, boolean worn) {
        if (worn) {
            Identifier scratched = gear(realm, realm.id() + "*", true);
            if (scratched != null) {
                return scratched;
            }
        }
        return gear(realm, realm.id(), false);
    }

    private static @Nullable Identifier gear(Realm realm, String name, boolean worn) {
        Entry entry = GEAR.computeIfAbsent(name, id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            Map<String, String> choice = choice(realm);
            return new Entry(CompletableFuture.supplyAsync(() -> {
                int[][] ramps = ramps(choice);
                ramps[TroopData.KEYS.indexOf("field")] = LordTextures.fine(LordTraits.dyeRamp(realm.field()));
                ramps[TroopData.KEYS.indexOf("charge")] = LordTextures.fine(LordTraits.dyeRamp(realm.charge()));
                ramps[TroopData.KEYS.indexOf("border")] = LordTextures.fine(LordTraits.dyeRamp(realm.accent()));
                NativeImage image = compose(resources, "gear", ramps, LordTextures.arms(resources, realm));
                if (worn) {
                    scratch(resources, image);
                }
                return image;
            }, Util.backgroundExecutor()));
        });
        return texture(entry, "gear " + name);
    }

    /** Die Farben des eigenen Heers: Blau mit goldener Krone und goldenem Rand, heller Stahl (wie Schild und Banner, siehe {@code SoldierEntity.kingdomShield}). */
    private static final DyeColor FIELD = DyeColor.BLUE;
    private static final DyeColor CHARGE = DyeColor.YELLOW;

    private static int[][] army(ResourceManager resources, boolean own) {
        Map<String, String> choice = new HashMap<>();
        put(choice, "gold", "bright", "brown", "brown", "white", "grey", "sapphire");
        int[][] ramps = ramps(choice);
        ramps[TroopData.KEYS.indexOf("field")] = LordTextures.fine(LordTraits.dyeRamp(FIELD));
        ramps[TroopData.KEYS.indexOf("charge")] = LordTextures.fine(LordTraits.dyeRamp(CHARGE));
        ramps[TroopData.KEYS.indexOf("border")] = LordTextures.fine(LordTraits.dyeRamp(CHARGE));
        if (own) {
            ramps[TroopData.KEYS.indexOf("cloth")] = LordTextures.fine(LordTraits.dyeRamp(DyeColor.PURPLE));   // (in diesem Modell ist „cloth“ die Schärpe der Veteranen)
        }
        return ramps;
    }

    /** Der Kleiderschrank in den Farben des eigenen Heers ({@code null}: wird noch gerechnet). */
    static @Nullable Identifier army() {
        return texture(GEAR.computeIfAbsent("-army-", id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, "gear", army(resources, false), LordTextures.arms(resources, FIELD,
                    List.of(new Realm.Layer(io.github.sirschrolli.kingdomsatwar.war.RealmNames.charge("crown"), CHARGE)))), Util.backgroundExecutor()));
        }), "own army");
    }

    /** Was nur die eigenen Soldaten tragen: Rangzeichen, Spieß, Streitkolben, Werkzeug. */
    static @Nullable Identifier own() {
        return texture(GEAR.computeIfAbsent("-own-", id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, "own", army(resources, true), new int[0][]), Util.backgroundExecutor()));
        }), "own ranks");
    }

    /** Dieselbe Ausrüstung, alles Tuch ohne Farben und Wappen: die weiße Fahne ({@code null}: wird noch gerechnet). */
    static @Nullable Identifier white() {
        return texture(GEAR.computeIfAbsent("-white-", id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            Map<String, String> choice = choice(Realm.SILBERAU);
            return new Entry(CompletableFuture.supplyAsync(() -> {
                int[] cloth = LordTextures.fine(LordTraits.dyeRamp(DyeColor.WHITE));
                int[][] ramps = ramps(choice);
                for (String key : List.of("field", "charge", "border")) {
                    ramps[TroopData.KEYS.indexOf(key)] = cloth;
                }
                int[][] arms = new int[LordTextures.CLOTH_W * LordTextures.CLOTH_H][];
                java.util.Arrays.fill(arms, cloth);
                return compose(resources, "gear", ramps, arms);
            }, Util.backgroundExecutor()));
        }), "white flag");
    }

    /** Der Kleiderschrank, zusammengestohlen: Erdtöne statt Wappen, alles zerkratzt und schmutzig ({@code palette} aus troop/rogue.json; {@code null}: wird noch gerechnet). */
    static @Nullable Identifier rogue(String palette) {
        return texture(GEAR.computeIfAbsent("-" + palette + "-", id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> {
                int[][] ramps = ramps(TroopData.PALETTES.get(palette));
                int[][] plain = new int[LordTextures.CLOTH_W * LordTextures.CLOTH_H][];
                java.util.Arrays.fill(plain, ramps[TroopData.KEYS.indexOf("field")]);
                NativeImage image = compose(resources, "gear", ramps, plain);
                scratch(resources, image);
                return image;
            }, Util.backgroundExecutor()));
        }), "rogue " + palette);
    }

    /** Was nur Räuber und Piraten tragen: Kopftuch, Schlapphut, Ringelhemd, Entermesser … */
    static @Nullable Identifier rags(String palette) {
        return texture(GEAR.computeIfAbsent("-" + palette + "+", id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, "rogue", ramps(TroopData.PALETTES.get(palette)), new int[0][]), Util.backgroundExecutor()));
        }), "rags " + palette);
    }

    /** Der Kleiderschrank in den Farben des Alltags ({@code palette} aus troop/civil.json), sauber und ohne Wappen. */
    static @Nullable Identifier wardrobe(String palette) {
        return texture(GEAR.computeIfAbsent("-" + palette + "-", id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> {
                int[][] ramps = ramps(TroopData.PALETTES.get(palette));
                int[][] plain = new int[LordTextures.CLOTH_W * LordTextures.CLOTH_H][];
                java.util.Arrays.fill(plain, ramps[TroopData.KEYS.indexOf("field")]);
                return compose(resources, "gear", ramps, plain);
            }, Util.backgroundExecutor()));
        }), "civil " + palette);
    }

    /** Was nur die Leute im Alltag tragen: Kittel, Mieder, Röcke, Strohhut … und ihr Werkzeug. */
    static @Nullable Identifier homespun(String palette) {
        return texture(GEAR.computeIfAbsent("-" + palette + "+", id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, "civil", ramps(TroopData.PALETTES.get(palette)), new int[0][]), Util.backgroundExecutor()));
        }), "homespun " + palette);
    }

    /** Was nur die Kämpfer der Großen Arena tragen: Kessel, Eberkopf, Löwenmähne … ({@code palette} aus troop/arena.json). */
    static @Nullable Identifier arena(String palette) {
        return texture(GEAR.computeIfAbsent("-" + palette + "+", id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, "arena", ramps(TroopData.PALETTES.get(palette)), new int[0][]), Util.backgroundExecutor()));
        }), "arena " + palette);
    }

    /** Festkleider in den Farben eines Reichs (auf dem Hofball, {@code name}: „gear“ oder „civil“): kein Wappen, weißer Pelz, und selbst ein armer Graf hat seinen Schmuck poliert. */
    static @Nullable Identifier festive(Realm realm, String name) {
        return texture(GEAR.computeIfAbsent(realm.id() + "~" + name, id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            Map<String, String> choice = new HashMap<>(choice(realm));
            choice.put("fur", "white");
            choice.put("trim", realm.has(Realm.Trait.POOR) ? "silver" : "gold");
            return new Entry(CompletableFuture.supplyAsync(() -> {
                int[][] ramps = ramps(choice);
                ramps[TroopData.KEYS.indexOf("field")] = LordTextures.fine(LordTraits.dyeRamp(realm.field()));
                ramps[TroopData.KEYS.indexOf("charge")] = LordTextures.fine(LordTraits.dyeRamp(realm.charge()));
                ramps[TroopData.KEYS.indexOf("border")] = LordTextures.fine(LordTraits.dyeRamp(realm.accent()));
                int[][] plain = new int[name.equals("gear") ? LordTextures.CLOTH_W * LordTextures.CLOTH_H : 0][];
                java.util.Arrays.fill(plain, ramps[TroopData.KEYS.indexOf("field")]);
                return compose(resources, name, ramps, plain);
            }, Util.backgroundExecutor()));
        }), "festive " + realm.id() + " " + name);
    }

    private static final Map<String, Entry> NOBLE = new HashMap<>();

    /** Gesicht und Haar eines bestimmten Herrschers. */
    static @Nullable Identifier noble(String skin, String hair, String eye) {
        return texture(NOBLE.computeIfAbsent(skin + "/" + hair + "/" + eye, id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            Map<String, String> choice = Map.of("skin", skin, "hair", hair, "eye", eye);
            return new Entry(CompletableFuture.supplyAsync(() -> compose(resources, "folk", ramps(choice), new int[0][]), Util.backgroundExecutor()));
        }), "noble " + skin + "/" + hair + "/" + eye);
    }

    private static final int UNDEAD = -1000;

    /** Die Haut eines Vampirs: blass, mit roten Augen ({@code hair} aus den gewöhnlichen Haarfarben). */
    static @Nullable Identifier pale(String hair) {
        Entry entry = FOLK.computeIfAbsent(UNDEAD - hair.hashCode() % 500, id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> {
                int[][] ramps = ramps(Map.of("skin", "pale", "hair", hair, "eye", "brown"));
                int[] skin = ramps[TroopData.KEYS.indexOf("skin")].clone();
                for (int i = 0; i < skin.length; i++) {
                    int c = skin[i];
                    int grey = ((c >> 16 & 255) * 30 + (c >> 8 & 255) * 59 + (c & 255) * 11) / 100;
                    skin[i] = mix(c >> 16 & 255, grey + 6) << 16 | mix(c >> 8 & 255, grey + 4) << 8 | Math.min(255, mix(c & 255, grey + 14));
                }
                ramps[TroopData.KEYS.indexOf("skin")] = skin;
                ramps[TroopData.KEYS.indexOf("eye")] = ember(ramps[TroopData.KEYS.indexOf("eye")].length);
                return compose(resources, "folk", ramps, new int[0][]);
            }, Util.backgroundExecutor()));
        });
        return texture(entry, "pale " + hair);
    }

    private static int mix(int c, int grey) {
        return Math.clamp((c * 3 + grey * 7) / 10, 0, 255);
    }

    private static int[] ember(int length) {
        int[] out = new int[length];
        for (int i = 0; i < length; i++) {
            float k = i / (float) Math.max(1, length - 1);
            out[i] = Math.round(70 + 185 * k) << 16 | Math.round(6 + 60 * k * k) << 8 | Math.round(8 + 30 * k * k);
        }
        return out;
    }

    /** Nur die Augen, rot, alles andere durchsichtig: So glühen sie auch in finsterer Nacht. */
    static @Nullable Identifier embers() {
        Entry entry = FOLK.computeIfAbsent(UNDEAD + 1, id -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> {
                int eye = TroopData.KEYS.indexOf("eye");
                int[][] ramps = ramps(Map.of("skin", "pale", "hair", "black", "eye", "brown"));
                ramps[eye] = ember(ramps[eye].length);
                try (NativeImage whole = compose(resources, "folk", ramps, new int[0][]);
                        NativeImage coded = LordTextures.read(resources, KingdomsAtWar.id("textures/entity/troop/folk_a.png"))) {
                    NativeImage out = new NativeImage(whole.getWidth(), whole.getHeight(), true);
                    for (int y = 0; y < out.getHeight(); y++) {
                        for (int x = 0; x < out.getWidth(); x++) {
                            int c = coded.getPixel(x, y);
                            if (c >>> 24 != 0 && (c >> 16 & 255) == eye) {
                                out.setPixel(x, y, whole.getPixel(x, y));
                            }
                        }
                    }
                    return out;
                }
            }, Util.backgroundExecutor()));
        });
        return texture(entry, "embers");
    }

    private static final int[][] WAYS = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    /** Kratzer und Scharten im Stahl, Schmutz auf allem. */
    private static void scratch(ResourceManager resources, NativeImage image) {
        int steel = TroopData.KEYS.indexOf("steel");
        int trim = TroopData.KEYS.indexOf("trim");
        int w = image.getWidth();
        int h = image.getHeight();
        byte[] cut = new byte[w * h];
        Random random = new Random(0x52495353L);
        for (int n = w * h / 110; n > 0; n--) {
            int x = random.nextInt(w);
            int y = random.nextInt(h);
            int way = random.nextInt(8);
            for (int length = 3 + random.nextInt(5); length > 0 && x >= 0 && y >= 0 && x < w - 1 && y < h - 1; length--) {
                cut[y * w + x] = 1;
                if (cut[(y + 1) * w + x + 1] == 0) {
                    cut[(y + 1) * w + x + 1] = 2;
                }
                way = random.nextInt(3) == 0 ? way + (random.nextBoolean() ? 1 : 7) & 7 : way;
                x += WAYS[way][0];
                y += WAYS[way][1];
            }
        }
        try (NativeImage coded = LordTextures.read(resources, KingdomsAtWar.id("textures/entity/troop/gear_a.png"))) {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int p = image.getPixel(x, y);
                    if (p >>> 24 == 0) {
                        continue;
                    }
                    int key = coded.getPixel(x, y) >> 16 & 255;
                    boolean hard = key == steel || key == trim;
                    int mark = cut[y * w + x];
                    // (grobe Flecken: über Felder von acht Punkten weich verteilt)
                    float dirt = 0.90f + 0.10f * net.minecraft.util.Mth.sin(x * 0.37f + net.minecraft.util.Mth.sin(y * 0.23f) * 2.1f) * net.minecraft.util.Mth.cos(y * 0.41f);
                    float light = dirt * (mark == 1 ? hard ? 0.42f : 0.74f : mark == 2 && hard ? 1.32f : 1.0f);
                    image.setPixel(x, y, p & 0xFF000000 | shade(p >> 16 & 255, light) << 16 | shade(p >> 8 & 255, light) << 8 | shade(p & 255, light));
                }
            }
        }
    }

    private static int shade(int c, float light) {
        return Math.clamp(Math.round(c * light), 0, 255);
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
        entry.seen = Util.getMillis();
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
            if (oldest.texture == null || Util.getMillis() - oldest.seen < 20_000L) {
                return;                                                                        // steht gerade vor einem: lieber ein paar mehr behalten, als sie in jedem Bild neu zu mischen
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
