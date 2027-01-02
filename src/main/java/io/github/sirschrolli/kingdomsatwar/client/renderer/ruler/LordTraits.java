package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/**
 * Was einen Herrscher der kleineren Reiche ausmacht (seit 2.0): Gesicht, Haar, Bart, Helm, Krone und Rüstung nach dem Rang, Haut, Metall,
 * Leder, Pelz und Edelstein, dazu die Farben seines Reichs. Alles folgt aus der Kennung des Reichs – so sieht jeder Spieler denselben
 * Herrscher, und er sieht morgen noch genauso aus. Woraus gewählt wird, steht in {@code assets/kingdomsatwar/ruler/lords.json} (erzeugt von
 * tools/entitygen/rulers/export.py).
 */
public final class LordTraits {
    /** Woraus eine der vier Gestalten wählt: Knochen je Gesicht, Haar, Bart; Rüstungsteile mit den Klassen, in denen es sie gibt. */
    private record Choice(List<String> faces, List<String> hair, List<String> beard, Map<String, int[]> classes, List<String> regal, List<String> helm) {}

    private record Face(boolean female, int old) {}

    /** Die Tonleitern in der Reihenfolge ihrer Nummern in der kodierten Textur. */
    static final List<String> KEYS;
    /** Diese Nummer trägt ein Bildpunkt, auf dem das Wappen liegt. */
    static final int CREST;
    private static final Map<String, String> KIND;
    private static final Map<String, Map<String, int[]>> RAMPS;
    private static final Map<String, int[]> FIXED;
    private static final Map<String, Integer> RANKS;
    private static final Map<String, Face> FACES;
    private static final Map<String, Choice> CHOICES;

    static {
        JsonObject data;
        try (InputStream raw = LordTraits.class.getResourceAsStream("/assets/kingdomsatwar/ruler/lords.json")) {
            if (raw == null) {
                throw new IOException("fehlt: lords.json");
            }
            data = JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        KEYS = strings(data.getAsJsonArray("keys"));
        CREST = data.get("crest").getAsInt();
        Map<String, String> kind = new HashMap<>();
        data.getAsJsonObject("choices").entrySet().forEach(e -> kind.put(e.getKey(), e.getValue().getAsString()));
        KIND = Map.copyOf(kind);
        Map<String, Map<String, int[]>> ramps = new HashMap<>();
        data.getAsJsonObject("ramps").entrySet().forEach(e -> ramps.put(e.getKey(), ramps(e.getValue().getAsJsonObject())));
        RAMPS = Map.copyOf(ramps);
        FIXED = ramps(data.getAsJsonObject("fixed"));
        Map<String, Integer> ranks = new HashMap<>();
        data.getAsJsonObject("ranks").entrySet().forEach(e -> ranks.put(e.getKey(), e.getValue().getAsInt()));
        RANKS = Map.copyOf(ranks);
        Map<String, Face> faces = new HashMap<>();
        data.getAsJsonObject("faces").entrySet().forEach(e -> faces.put(e.getKey(), new Face(e.getValue().getAsJsonObject().get("female").getAsBoolean(),
                e.getValue().getAsJsonObject().get("old").getAsInt())));
        FACES = Map.copyOf(faces);
        Map<String, Choice> choices = new HashMap<>();
        data.getAsJsonObject("looks").entrySet().forEach(e -> {
            JsonObject look = e.getValue().getAsJsonObject();
            Map<String, int[]> classes = new LinkedHashMap<>();
            look.getAsJsonObject("classes").entrySet().forEach(c -> classes.put(c.getKey(),
                    new int[] {c.getValue().getAsJsonArray().get(0).getAsInt(), c.getValue().getAsJsonArray().get(1).getAsInt()}));
            choices.put(e.getKey(), new Choice(strings(look.getAsJsonArray("faces")), strings(look.getAsJsonArray("hair")), strings(look.getAsJsonArray("beard")),
                    Map.copyOf(classes), strings(look.getAsJsonArray("regal")), strings(look.getAsJsonArray("helm"))));
        });
        CHOICES = Map.copyOf(choices);
    }

    private static List<String> strings(JsonArray array) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : array) {
            out.add(e.getAsString());
        }
        return List.copyOf(out);
    }

    private static Map<String, int[]> ramps(JsonObject table) {
        Map<String, int[]> out = new HashMap<>();
        table.entrySet().forEach(e -> {
            JsonArray stops = e.getValue().getAsJsonArray();
            int[] ramp = new int[stops.size()];
            for (int i = 0; i < ramp.length; i++) {
                ramp[i] = Integer.parseInt(stops.get(i).getAsString().substring(1), 16);
            }
            out.put(e.getKey(), ramp);
        });
        return Map.copyOf(out);
    }

    /** Die Herrscher, die man in dieser Welt schon sah. */
    private static final Map<String, LordTraits> KNOWN = new HashMap<>();

    private final RulerHead head;
    private final Realm realm;
    private final String look;
    private final String face;
    private final String hair;
    private final @Nullable String beard;
    private final boolean helm;
    /** Je Tonleiter, die das Reich bestimmt, welche. */
    private final Map<String, String> colors = new HashMap<>();
    private final Set<String> hidden;
    private final Set<String> hiddenBroken;

    /** Die Eigenschaften dieses Herrschers (oder Erben). */
    public static LordTraits of(RulerHead head) {
        return KNOWN.computeIfAbsent(head.key(), id -> new LordTraits(head));
    }

    static void clear() {
        KNOWN.clear();
    }

    private LordTraits(RulerHead head) {
        Realm realm = head.realm();
        this.head = head;
        this.realm = realm;
        this.look = head.look().id();
        Choice choice = CHOICES.get(this.look);
        Random random = new Random(head.seed() * 0x9E3779B97F4A7C15L ^ 0x4C4F5244L);
        String epithet = String.valueOf(head.epithet());
        boolean female = head.female();
        // ---- das Alter: der Beiname weiß es besser
        int old = switch (epithet) {
            case "old" -> 2;
            case "wise", "stern", "lame" -> random.nextInt(3);
            case "young", "fair" -> 0;
            default -> random.nextInt(10) < 6 ? 0 : 1 + random.nextInt(2);
        };
        List<String> faces = choice.faces.stream().filter(f -> FACES.get(f).female == female).toList();
        int best = faces.stream().mapToInt(f -> Math.abs(FACES.get(f).old - old)).min().orElse(0);
        this.face = pick(random, faces.stream().filter(f -> Math.abs(FACES.get(f).old - old) == best).toList());
        // ---- Haar und Bart
        List<String> hairs = new ArrayList<>(choice.hair);
        if (female) {
            hairs.remove("bald");
            hairs.remove("short");
        } else {
            hairs.remove("bun");
            if (old == 0 && !this.look.equals("brute")) {
                hairs.remove("bald");
            }
        }
        this.hair = pick(random, hairs);
        int bearded = switch (this.look) {
            case "brute" -> 92;
            case "knight" -> 62;
            case "fencer" -> 68;
            default -> 55;
        };
        this.beard = female || epithet.equals("young") && random.nextInt(3) > 0 || random.nextInt(100) >= bearded ? null : pick(random, choice.beard);
        this.helm = random.nextInt(100) < switch (this.look) {
            case "brute" -> 34;
            case "fencer" -> 48;
            case "fox" -> 62;
            default -> 45;
        };
        // ---- die Farben
        this.colors.put("field", dye(realm.field()));
        this.colors.put("charge", dye(realm.charge()));
        this.colors.put("border", dye(realm.accent()));
        this.colors.put("hair", switch (epithet) {
            case "red" -> "red";
            case "black" -> "black";
            default -> old == 2 ? random.nextInt(3) == 0 ? "grey" : "white" : old == 1 ? pick(random, List.of("grey", "grey", "black", "brown", "chestnut"))
                    : pick(random, List.of("brown", "brown", "blond", "blond", "chestnut", "chestnut", "black", "black", "red"));
        });
        this.colors.put("skin", pick(random, List.of("fair", "fair", "fair", "pale", "pale", "ruddy", "ruddy", "tan", "tan", "dark")));
        this.colors.put("eye", pick(random, List.of("blue", "blue", "green", "brown", "brown", "grey", "amber")));
        boolean noble = realm.kind() == Realm.Kind.KINGDOM || realm.kind() == Realm.Kind.DUCHY;
        boolean golden = realm.charge() == DyeColor.YELLOW || realm.field() == DyeColor.YELLOW;
        this.colors.put("trim", realm.has(Realm.Trait.POOR) ? pick(random, List.of("iron", "copper", "bronze"))
                : realm.has(Realm.Trait.RICH) || noble && random.nextInt(3) > 0 || golden && random.nextInt(4) > 0 ? "gold"
                        : pick(random, golden ? List.of("bronze", "copper") : List.of("silver", "silver", "silver", "bronze", "iron")));
        this.colors.put("steel", epithet.equals("black") || epithet.equals("iron") || epithet.equals("grim") ? "dark" : pick(random, List.of("bright", "bright", "bright", "blue", "blue", "dark", "warm")));
        this.colors.put("leather", pick(random, List.of("brown", "brown", "black", "red", "tan", "green")));
        this.colors.put("hide", pick(random, List.of("black", "black", "brown", "red", "tan")));
        this.colors.put("fur", this.look.equals("fox") ? pick(random, List.of("fox", "fox", "fox", "black", "white", "wolf")) : pick(random, List.of("wolf", "bear", "bear", "black", "white", "fox")));
        this.colors.put("gem", random.nextInt(2) == 0 ? pick(random, List.of("ruby", "sapphire", "emerald", "amethyst", "topaz")) : switch (realm.field()) {
            case BLUE -> "sapphire";
            case GREEN -> "emerald";
            case PURPLE -> "amethyst";
            case YELLOW -> "topaz";
            default -> "ruby";
        });
        // ---- was er davon nicht zeigt
        Set<String> gone = new HashSet<>();
        choice.faces.stream().filter(f -> !f.equals(this.face)).forEach(f -> gone.add("face_" + f));
        choice.hair.stream().filter(h -> !h.equals(this.hair)).forEach(h -> gone.add("hair_" + h));
        choice.beard.stream().filter(b -> !b.equals(this.beard)).forEach(b -> gone.add("beard_" + b));
        RANKS.keySet().stream().filter(r -> !r.equals(realm.kind().id())).forEach(r -> gone.add("crown_" + r));
        int rank = RANKS.get(realm.kind().id());
        choice.classes.forEach((bone, span) -> {
            if (rank < span[0] || rank > span[1]) {
                gone.add(bone);
            }
        });
        if (!noble) {
            gone.addAll(choice.regal);
        }
        Set<String> bare = new HashSet<>(gone);
        bare.addAll(choice.helm);                                                           // mit der Rüstung fällt auch der Helm
        this.hiddenBroken = Set.copyOf(bare);
        if (this.helm) {
            gone.add("hair_" + this.hair + "_top");                                         // unter dem Helm ist das Haar oben nicht zu sehen
        } else {
            gone.addAll(choice.helm);
        }
        this.hidden = Set.copyOf(gone);
    }

    private static String dye(DyeColor color) {
        return RAMPS.get(KIND.get("field")).containsKey(color.getName()) ? color.getName() : color == DyeColor.BROWN ? "red" : "white";
    }

    private static String pick(Random random, List<String> from) {
        return from.get(random.nextInt(from.size()));
    }

    public Realm realm() {
        return this.realm;
    }

    /** Sein Gesicht, sein Haar, sein Bart ({@code null}: keiner) und eine seiner Farben („skin“, „hair“, „eye“ …), für alle, die ihn in anderen Kleidern zeichnen. */
    String face() {
        return this.face;
    }

    String hair() {
        return this.hair;
    }

    @Nullable String beard() {
        return this.beard;
    }

    String color(String key) {
        return this.colors.get(key);
    }

    /** Kennung dieses Herrschers. */
    public String key() {
        return this.head.key();
    }

    /** Die Gestalt (knight, brute, fencer, fox). */
    public String look() {
        return this.look;
    }

    /** Alle Knochen, die er in dieser Phase nicht zeigt (außer denen, die nur zu einer Phase gehören). */
    public Set<String> hidden(boolean broken) {
        return broken ? this.hiddenBroken : this.hidden;
    }

    /** Alle Knochen, unter denen diese Gestalt wählt. */
    static Set<String> options(String look) {
        Choice choice = CHOICES.get(look);
        if (choice == null) {
            return Set.of();
        }
        Set<String> out = new HashSet<>(choice.classes.keySet());
        choice.faces.forEach(f -> out.add("face_" + f));
        choice.hair.forEach(h -> {
            out.add("hair_" + h);
            out.add("hair_" + h + "_top");
        });
        choice.beard.forEach(b -> out.add("beard_" + b));
        RANKS.keySet().forEach(r -> out.add("crown_" + r));
        out.addAll(choice.regal);
        out.addAll(choice.helm);
        return out;
    }

    /** Die Farben seiner Tonleitern (0xRRGGBB, dunkel → hell) in der Reihenfolge von {@link #KEYS}. */
    int[][] ramps() {
        int[][] out = new int[KEYS.size()][];
        for (int i = 0; i < out.length; i++) {
            String key = KEYS.get(i);
            String kind = KIND.get(key);
            out[i] = kind == null ? FIXED.get(key) : RAMPS.get(kind).get(this.colors.get(key));
        }
        return out;
    }

    /** Für die Bossleiste kommen zwei dazu: die kräftigste Farbe des Reichs und eine dunkle für die Gründe (wie in tools/lord_bars.py). */
    int[][] barRamps() {
        int[][] own = this.ramps();
        int[][] out = java.util.Arrays.copyOf(own, own.length + 2);
        out[own.length] = this.brightRamp();
        out[own.length + 1] = this.brightDye() == DyeColor.WHITE ? FIXED.get("under") : this.brightRamp();
        return out;
    }

    /** Die kräftigste Farbe des Wappens: lieber bunt als schwarz oder weiß. */
    private DyeColor brightDye() {
        for (DyeColor color : new DyeColor[] {this.realm.field(), this.realm.charge(), this.realm.accent()}) {
            String name = dye(color);
            if (!name.equals("black") && !name.equals("white")) {
                return color;
            }
        }
        return dye(this.realm.field()).equals("black") && dye(this.realm.charge()).equals("black") ? DyeColor.BLACK : DyeColor.WHITE;
    }

    private int[] brightRamp() {
        return dyeRamp(this.brightDye());
    }

    /** Ein Ton der kräftigsten Farbe seines Reichs ({@code at}: 0 dunkel … 1 hell). */
    public int bright(float at) {
        int[] ramp = this.brightRamp();
        return ramp[Math.round(at * (ramp.length - 1))];
    }

    /** Die Tonleiter einer Wappenfarbe. */
    static int[] dyeRamp(DyeColor color) {
        return RAMPS.get(KIND.get("field")).get(dye(color));
    }

    /** Eine Farbe seiner Tonleitern ({@code at}: 0 dunkel … 1 hell). */
    public int color(String key, float at) {
        String kind = KIND.get(key);
        int[] ramp = kind == null ? FIXED.get(key) : RAMPS.get(kind).get(this.colors.get(key));
        return ramp[Math.round(at * (ramp.length - 1))];
    }
}
