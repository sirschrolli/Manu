package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatterns;

/**
 * Erzeugt die kleineren Reiche (seit 3.0) aus ihrem Feld und Prüfwert – immer gleich, auf dem Server wie im Client: die Größe
 * des Sitzes, die Art des Reichs, ein Ortsname aus zwei Teilen (Falkenstein, Eschenau, Wolfsgrund …), Herrscher oder
 * Herrscherin mit Vornamen und Beinamen, das Wappen nach der alten Farbregel (Farbe auf Metall, Metall auf Farbe) – ein
 * Wappentier oder -zeichen oder ein Heroldsbild, manchmal mit Bordüre – und je eine Stärke und Schwäche.
 */
public final class RealmNames {
    private RealmNames() {}

    /** Die Namen eines kleineren Reichs. */
    public record Names(String place, String first, boolean female, String epithet) {}

    /** Alles, was aus der Kennung folgt. */
    record Spec(Realm.Kind kind, Realm.Seat seat, Realm.Trait strength, Realm.Trait weakness, DyeColor field, DyeColor charge,
            DyeColor border, int color, List<Realm.Layer> layers, Names names) {}

    private static final String[] FIRST = {"Falken", "Wolfs", "Eschen", "Eichen", "Hirsch", "Adler", "Bären", "Linden", "Birken", "Grauen",
            "Roten", "Schwarzen", "Weißen", "Hohen", "Tannen", "Stern", "Sonnen", "Mond", "Nebel", "Sturm", "Winter", "Kalten", "Ulmen", "Erlen",
            "Greifen", "Löwen", "Lerchen", "Gold", "Kupfer", "Moos", "Heide", "Hasel", "Buchen", "Ahorn", "Rosen", "Drachen", "Hagen", "Kronen",
            "Eber", "Luchs", "Habichts", "Kranich", "Lilien", "Wilden", "Stillen", "Alten", "Tiefen", "Breiten", "Langen", "Blauen", "Hirten",
            "Mühl", "Brunnen", "Schatten", "Dunkel", "Licht", "Wetter", "Donner", "Reif"};
    private static final String[] SECOND = {"stein", "burg", "berg", "fels", "au", "tal", "grund", "feld", "mark", "wald", "hain", "furt",
            "bruck", "eck", "heim", "wacht", "horst", "kron", "see", "hof", "rode", "bach", "hagen", "lohe", "wart", "brunn", "fried", "gau"};
    /** Diese Namen tragen schon die großen Reiche. */
    private static final List<String> TAKEN = List.of("eisenmark", "rabenstein", "dornfels", "silberau");

    private static final String[] MEN = {"Konrad", "Albrecht", "Heinrich", "Otto", "Friedrich", "Ludwig", "Wilhelm", "Rupert", "Eberhard",
            "Gottfried", "Leopold", "Dietrich", "Bernhard", "Ulrich", "Siegfried", "Lothar", "Arnulf", "Berthold", "Hartmut", "Walther",
            "Reinhard", "Wolfram", "Gerhard", "Hugo", "Burkhard", "Engelbert", "Kuno", "Udo", "Volkmar", "Anselm"};
    private static final String[] WOMEN = {"Adelheid", "Mathilde", "Kunigunde", "Gisela", "Hedwig", "Agnes", "Elisabeth", "Margarethe",
            "Irmgard", "Gertrud", "Sophia", "Richenza", "Beatrix", "Ermengard", "Isolde", "Liutgard", "Hildegard", "Judith", "Ida", "Walburga"};
    /** Die Beinamen (die Texte stehen für Mann und Frau in den Sprachdateien). */
    public static final String[] EPITHETS = {"bold", "wise", "pious", "stern", "just", "red", "old", "young", "iron", "quiet", "splendid",
            "black", "mild", "cunning", "grim", "fair", "great", "lame", "proud", "generous"};

    /** Die eigenen Wappenzeichen der kleineren Reiche (Bannermuster wie die der großen Reiche). */
    public static final String[] CHARGES = {"lion", "eagle", "stag", "boar", "wolf", "bear", "dragon", "crown", "key", "sword", "star",
            "moon"};

    /**
     * Heroldsbilder aus Minecraft: Pfahl, Balken, Schrägbalken, Pfähle, schräg geteilt, Sparren, Haupt, gespalten, geteilt, Raute, Kugel –
     * keine Kreuze. (Seit 1.1 stehen Pfähle und die schräge Teilung an deren Plätzen: Alle anderen Reiche behalten so ihr Wappen.)
     */
    private static final List<ResourceKey<BannerPattern>> ORDINARIES = List.of(BannerPatterns.STRIPE_CENTER, BannerPatterns.STRIPE_MIDDLE,
            BannerPatterns.STRIPE_DOWNRIGHT, BannerPatterns.STRIPE_DOWNLEFT, BannerPatterns.STRIPE_SMALL, BannerPatterns.DIAGONAL_LEFT,
            BannerPatterns.TRIANGLE_BOTTOM, BannerPatterns.STRIPE_TOP, BannerPatterns.HALF_VERTICAL, BannerPatterns.HALF_HORIZONTAL,
            BannerPatterns.RHOMBUS_MIDDLE, BannerPatterns.CIRCLE_MIDDLE);

    /** Die Farben der Heraldik (Rot, Blau, Grün, Schwarz, Purpur) und die Metalle (Gold, Silber). */
    private static final DyeColor[] TINCTURES = {DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.BLACK, DyeColor.PURPLE};
    private static final DyeColor[] METALS = {DyeColor.YELLOW, DyeColor.WHITE};

    public static ResourceKey<BannerPattern> charge(String id) {
        return ResourceKey.create(Registries.BANNER_PATTERN, KingdomsAtWar.id(id));
    }

    /** Die Wappenzeichen der kleineren Reiche als Bannermuster (Datengenerierung). */
    static void bootstrapCharges(BootstrapContext<BannerPattern> context) {
        for (String id : CHARGES) {
            context.register(charge(id), new BannerPattern(KingdomsAtWar.id(id), "block.kingdomsatwar.banner." + id));
        }
    }

    static Spec generate(int cellX, int cellZ, long check) {
        Random random = new Random(check * 0x9E3779B97F4A7C15L ^ (long) cellX * 0x632BE59BD9B4E019L ^ (long) cellZ * 0x85157AF5L);
        // der Sitz: meist Bergfried oder Burg, selten eine Festung
        int s = random.nextInt(10);
        Realm.Seat seat = s < 4 ? Realm.Seat.KEEP : s < 8 ? Realm.Seat.CASTLE : Realm.Seat.FORTRESS;
        Realm.Kind kind = kind(seat, random);
        // Stärke und Schwäche (nie dasselbe Gebiet: reich und arm, viele und wenige Krieger, gute und schlechte Schützen)
        Realm.Trait[] strengths = {Realm.Trait.RICH, Realm.Trait.STALWART, Realm.Trait.MARKSMEN, Realm.Trait.CAVALRY, Realm.Trait.HOST,
                Realm.Trait.TRADERS};
        Realm.Trait[] weaknesses = {Realm.Trait.POOR, Realm.Trait.UNDERMANNED, Realm.Trait.POOR_AIM, Realm.Trait.SLOW, Realm.Trait.QUARRELSOME,
                Realm.Trait.HUNGRY};
        Realm.Trait strength = strengths[random.nextInt(strengths.length)];
        Realm.Trait weakness;
        do {
            weakness = weaknesses[random.nextInt(weaknesses.length)];
        } while (opposed(strength, weakness));
        // das Wappen: Farbe auf Metall oder Metall auf Farbe
        boolean metalField = random.nextInt(10) < 3;
        DyeColor field = metalField ? METALS[random.nextInt(METALS.length)] : TINCTURES[random.nextInt(TINCTURES.length)];
        DyeColor charge = metalField ? TINCTURES[random.nextInt(TINCTURES.length)] : METALS[random.nextInt(METALS.length)];
        DyeColor border = metalField ? TINCTURES[random.nextInt(TINCTURES.length)] : charge;
        List<Realm.Layer> layers = new ArrayList<>();
        if (random.nextInt(10) < 6) {
            layers.add(new Realm.Layer(charge(CHARGES[random.nextInt(CHARGES.length)]), charge));
        } else {
            layers.add(new Realm.Layer(ORDINARIES.get(random.nextInt(ORDINARIES.size())), charge));
        }
        if (random.nextInt(10) < 4) {
            layers.add(new Realm.Layer(BannerPatterns.BORDER, border));
        }
        Names names = new Names(place(random), "", random.nextInt(3) == 0, EPITHETS[random.nextInt(EPITHETS.length)]);
        names = new Names(names.place(), names.female() ? WOMEN[random.nextInt(WOMEN.length)] : MEN[random.nextInt(MEN.length)], names.female(),
                names.epithet());
        return new Spec(kind, seat, strength, weakness, field, charge, border, color(field), layers, names);
    }

    /** Was ein neues Reich ausmacht, das an die Stelle dieses tritt: alles neu, nur der Rang passt zur Burg. */
    static Spec successor(Realm root, long check) {
        Spec spec = generate(root.cellX(), root.cellZ(), check);
        return new Spec(kind(root.seat(), new Random(check * 31L + 7L)), root.seat(), spec.strength(), spec.weakness(), spec.field(), spec.charge(), spec.border(), spec.color(), spec.layers(),
                spec.names());
    }

    private static final java.util.Map<String, Names> HEIRS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Der {@code reign}-te Erbe eines Reichs (seit 2.0): ein anderer Vorname und ein anderer Beiname als sein Vorgänger. */
    static Names heir(Realm realm, int reign) {
        return HEIRS.computeIfAbsent(realm.id() + "#" + reign, key -> findHeir(realm, reign));
    }

    private static Names findHeir(Realm realm, int reign) {
        Names names = realm.names();
        long check = realm.great() ? realm.ordinal() * 77_317L + 11L : realm.seed() * 31L + realm.cellX() * 7_919L + realm.cellZ();
        String before = names == null ? "" : names.epithet();
        String first = names == null ? "" : names.first();
        for (int i = 1; i <= reign; i++) {
            Random random = new Random((check + i * 0x9E37L) * 0x9E3779B97F4A7C15L ^ 0x48454952L);
            boolean female = random.nextInt(3) == 0;
            String name;
            String epithet;
            do {
                name = female ? WOMEN[random.nextInt(WOMEN.length)] : MEN[random.nextInt(MEN.length)];
                epithet = EPITHETS[random.nextInt(EPITHETS.length)];
            } while (name.equals(first) || epithet.equals(before) || epithet.equals("old"));
            first = name;
            before = epithet;
            names = new Names(names == null ? "" : names.place(), name, female, epithet);
        }
        return names;
    }

    private static Realm.Kind kind(Realm.Seat seat, Random random) {
        int r = random.nextInt(10);
        return switch (seat) {
            case FORTRESS -> r < 3 ? Realm.Kind.KINGDOM : r < 7 ? Realm.Kind.DUCHY : Realm.Kind.PRINCIPALITY;
            case CASTLE -> r < 2 ? Realm.Kind.PRINCIPALITY : r < 6 ? Realm.Kind.COUNTY : r < 9 ? Realm.Kind.MARCH : Realm.Kind.DUCHY;
            default -> r < 3 ? Realm.Kind.COUNTY : r < 8 ? Realm.Kind.BARONY : Realm.Kind.MARCH;
        };
    }

    /** Stärke und Schwäche, die einander aufheben würden. */
    private static boolean opposed(Realm.Trait strength, Realm.Trait weakness) {
        return strength == Realm.Trait.RICH && weakness == Realm.Trait.POOR
                || (strength == Realm.Trait.HOST || strength == Realm.Trait.STALWART) && weakness == Realm.Trait.UNDERMANNED
                || strength == Realm.Trait.MARKSMEN && weakness == Realm.Trait.POOR_AIM;
    }

    /** Ein Ortsname aus zwei Teilen – nie einer der großen Reiche, nie doppelt gemoppelt (Felsfels). */
    static String place(Random random) {
        while (true) {
            String first = FIRST[random.nextInt(FIRST.length)];
            String second = SECOND[random.nextInt(SECOND.length)];
            String name = first + second;
            String lower = name.toLowerCase(Locale.ROOT);
            if (TAKEN.contains(lower) || first.toLowerCase(Locale.ROOT).startsWith(second) || first.toLowerCase(Locale.ROOT).endsWith(second)) {
                continue;
            }
            return name;
        }
    }

    /** Eine gut lesbare Farbe für Anzeigen nach dem Feld des Wappens. */
    private static int color(DyeColor field) {
        return switch (field) {
            case RED -> 0xC23B2E;
            case BLUE -> 0x4A64C8;
            case GREEN -> 0x4E9A3A;
            case BLACK -> 0x8C8C96;
            case PURPLE -> 0x9A55C8;
            case YELLOW -> 0xD9A520;
            case WHITE -> 0xD8DCE0;
            default -> field.getTextColor();
        };
    }
}
