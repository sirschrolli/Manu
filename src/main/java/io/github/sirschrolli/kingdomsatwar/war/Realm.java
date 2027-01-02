package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import org.jspecify.annotations.Nullable;

/**
 * Ein fremdes Reich. Seit 3.0 kein festes Aufzählungsglied mehr, sondern ein Wert mit einer Kennung:
 * <ul>
 *   <li>die vier <b>großen Reiche</b> (Eisenmark, Rabenstein, Dornfels, Silberau) – jedes mit eigenem Namen, Herrscher, Wappen
 *   mit eigenem Bannermuster, Farben und einer Stammburg in eigener Bauweise ({@link CastleStyle}); ihre Kennung ist dieselbe
 *   wie früher, darum bleibt ihr gespeicherter Zustand gültig. Wo ihre Burgen liegen, berechnet {@link RealmLocator};</li>
 *   <li>die <b>kleineren Reiche</b>, eins in vielen Feldern der Welt ({@link RealmMap}). Ihre Kennung
 *   ({@code r_<feld x>_<feld z>_<prüfwert>}) trägt alles in sich, woraus Art, Name, Herrscher, Wappen, Größe der Burg, Stärke
 *   und Schwäche folgen ({@link RealmNames}) – so kennt auch der Spielclient Farben und Namen, ohne dass mehr übertragen wird.</li>
 * </ul>
 * Zu jeder Kennung gibt es genau einen Wert ({@link #byId}), darum lassen sich Reiche mit {@code ==} vergleichen.
 */
public final class Realm implements StringRepresentable {
    /** Die Art eines Reichs (danach heißen Reich und Herrscher). */
    public enum Kind {
        KINGDOM("kingdom"), DUCHY("duchy"), PRINCIPALITY("principality"), COUNTY("county"), MARCH("march"), BARONY("barony");

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }
    }

    /** Wie groß der Sitz des Reichs ist. */
    public enum Seat {
        /** Ein Wohnturm mit kleiner Ringmauer. */
        KEEP("keep", 0.8),
        /** Ringmauer mit Ecktürmen, Torhaus und Bergfried. */
        CASTLE("castle", 1.0),
        /** Die große Burg (wie eine Stammburg). */
        FORTRESS("fortress", 1.25),
        /** Die Stammburg eines großen Reichs. */
        STRONGHOLD("stronghold", 1.6);

        private final String id;
        private final double reach;

        Seat(String id, double reach) {
            this.id = id;
            this.reach = reach;
        }

        public String id() {
            return this.id;
        }

        /** Wie weit das Land des Reichs reicht (gewichtet beim Teilen der Welt). */
        public double reach() {
            return this.reach;
        }
    }

    /** Eine Stärke oder Schwäche eines Reichs. */
    public enum Trait {
        /** Reiche Schatzkammer: mehr Tribut. */
        RICH("rich", true),
        /** Wehrhaft: zähere Krieger. */
        STALWART("stalwart", true),
        /** Gute Schützen: mehr Schützen, die besser treffen. */
        MARKSMEN("marksmen", true),
        /** Reiterei: Ritter im Heerhaufen. */
        CAVALRY("cavalry", true),
        /** Großes Heer: mehr Krieger. */
        HOST("host", true),
        /** Händler: in seinen Dörfern handelt es sich günstiger. */
        TRADERS("traders", true),
        /** Arm: wenig Tribut. */
        POOR("poor", false),
        /** Schwach besetzt: weniger Krieger. */
        UNDERMANNED("undermanned", false),
        /** Schlechte Schützen: weniger Schützen, die schlechter treffen. */
        POOR_AIM("poor_aim", false),
        /** Träge: der Nachschub kommt langsam. */
        SLOW("slow", false),
        /** Zerstritten: Heerhaufen kommen seltener, aber unberechenbar. */
        QUARRELSOME("quarrelsome", false),
        /** Karge Vorräte: wenig in den Lagern. */
        HUNGRY("hungry", false);

        private final String id;
        private final boolean strength;

        Trait(String id, boolean strength) {
            this.id = id;
            this.strength = strength;
        }

        public String id() {
            return this.id;
        }

        public boolean strength() {
            return this.strength;
        }

        public Component displayName() {
            return Component.translatable("realm.kingdomsatwar.trait." + this.id);
        }

        public Component description() {
            return Component.translatable("realm.kingdomsatwar.trait." + this.id + ".desc");
        }
    }

    /** Eine Schicht des Wappens: ein Bannermuster in einer Farbe. */
    public record Layer(ResourceKey<BannerPattern> pattern, DyeColor color) {}

    /** Königreich Eisenmark: silberner Turm auf Purpur, grauer Stein und Schieferdächer (Blau trägt das eigene Heer). */
    public static final Realm EISENMARK = great(0, "eisenmark", DyeColor.PURPLE, DyeColor.WHITE, DyeColor.LIGHT_GRAY, 0x8A4FC0, "tower",
            Kind.KINGDOM, Trait.STALWART, Trait.SLOW);
    /** Herzogtum Rabenstein: schwarzer Rabe auf Rot, dunkler Stein und rote Dächer. */
    public static final Realm RABENSTEIN = great(1, "rabenstein", DyeColor.RED, DyeColor.BLACK, DyeColor.BLACK, 0xA62A2A, "raven",
            Kind.DUCHY, Trait.HOST, Trait.POOR);
    /** Fürstentum Dornfels: goldene Sonne auf Ocker, Sandstein und Ziegeldächer. */
    public static final Realm DORNFELS = great(2, "dornfels", DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.BROWN, 0xD38A2C, "sun",
            Kind.PRINCIPALITY, Trait.RICH, Trait.UNDERMANNED);
    /** Grafschaft Silberau: weißer Schwan auf Grün, heller Stein und grüne Kupferdächer. */
    public static final Realm SILBERAU = great(3, "silberau", DyeColor.GREEN, DyeColor.WHITE, DyeColor.WHITE, 0x3F8B4C, "swan",
            Kind.COUNTY, Trait.MARKSMEN, Trait.QUARRELSOME);

    /** Die vier großen Reiche mit ihren Stammburgen, in fester Reihenfolge. */
    private static final Realm[] GREAT = {EISENMARK, RABENSTEIN, DORNFELS, SILBERAU};
    /** Die kleineren Reiche, die schon gebraucht wurden (so gibt es zu jeder Kennung genau einen Wert). */
    private static final Map<String, Realm> LESSER = new ConcurrentHashMap<>();

    public static final Codec<Realm> CODEC = Codec.STRING.xmap(Realm::byId, Realm::id);

    /** Stelle unter den großen Reichen (0–3), bei anderen −1. */
    private final int index;
    private final String id;
    private final DyeColor field;
    private final DyeColor charge;
    private final DyeColor border;
    private final int color;
    /** Das eigene Wappenzeichen der großen Reiche ("tower" …), bei den kleineren {@code null}. */
    private final @Nullable String emblem;
    /** Die Schichten des Wappens der kleineren Reiche (bei den großen leer). */
    private final List<Layer> layers;
    private final Kind kind;
    private final Seat seat;
    private final Trait strength;
    private final Trait weakness;
    /** Feld der Welt (nur bei den kleineren Reichen). */
    private final int cellX;
    private final int cellZ;
    /** Der Startwert der Eigenschaften (nur bei den kleineren Reichen). */
    private final long seed;
    private final RealmNames.@Nullable Names names;
    /** Aus welchem Reich dieses hervorging (seit 2.0, {@link #successor}); {@code null}: Es war schon immer da. */
    private final @Nullable Realm origin;

    private Realm(int index, String id, DyeColor field, DyeColor charge, DyeColor border, int color, @Nullable String emblem, List<Layer> layers,
            Kind kind, Seat seat, Trait strength, Trait weakness, int cellX, int cellZ, long seed, RealmNames.@Nullable Names names, @Nullable Realm origin) {
        this.index = index;
        this.id = id;
        this.field = field;
        this.charge = charge;
        this.border = border;
        this.color = color;
        this.emblem = emblem;
        this.layers = layers;
        this.kind = kind;
        this.seat = seat;
        this.strength = strength;
        this.weakness = weakness;
        this.cellX = cellX;
        this.cellZ = cellZ;
        this.seed = seed;
        this.names = names;
        this.origin = origin;
    }

    private static Realm great(int index, String id, DyeColor field, DyeColor charge, DyeColor border, int color, String emblem, Kind kind,
            Trait strength, Trait weakness) {
        return new Realm(index, id, field, charge, border, color, emblem, List.of(), kind, Seat.STRONGHOLD, strength, weakness, 0, 0, 0L, null, null);
    }

    /** Ein kleineres Reich im Feld ({@code cellX}, {@code cellZ}) mit dem Startwert {@code seed} (aus dem Startwert der Welt). */
    public static Realm lesser(int cellX, int cellZ, long seed) {
        long check = seed & 0xFFFFFFFFL;
        String id = "r_" + cellX + "_" + cellZ + "_" + Long.toHexString(check);
        return LESSER.computeIfAbsent(id, key -> {
            RealmNames.Spec spec = RealmNames.generate(cellX, cellZ, check);
            return new Realm(-1, key, spec.field(), spec.charge(), spec.border(), spec.color(), null, spec.layers(), spec.kind(), spec.seat(),
                    spec.strength(), spec.weakness(), cellX, cellZ, check, spec.names(), null);
        });
    }

    /**
     * Ein neues Reich, das auf den Trümmern eines kleineren entsteht (seit 2.0, {@link io.github.sirschrolli.kingdomsatwar.war.fall.Successions}): anderer Name, andere Farben, anderes Wappen, andere
     * Stärken – aber dieselbe Burg. In seiner Kennung steht deshalb vorn, aus welchem Reich es hervorging.
     */
    public static Realm successor(Realm before, long seed) {
        Realm root = before.origin();
        long check = seed & 0xFFFFFFFFL;
        return LESSER.computeIfAbsent(root.id + "_" + Long.toHexString(check), key -> {
            RealmNames.Spec spec = RealmNames.successor(root, check);
            return new Realm(-1, key, spec.field(), spec.charge(), spec.border(), spec.color(), null, spec.layers(), spec.kind(), root.seat,
                    spec.strength(), spec.weakness(), root.cellX, root.cellZ, check, spec.names(), root);
        });
    }

    /** Heißen beide gleich? */
    public boolean namesake(Realm other) {
        return this.names != null && other.names != null && this.names.place().equals(other.names.place());
    }

    /** Das Reich, das diese Burg einst baute (meistens es selbst): Nach ihm richten sich Bauplan und Bauweise. */
    public Realm origin() {
        return this.origin == null ? this : this.origin;
    }

    /** Die vier großen Reiche (mit Stammburg), in fester Reihenfolge. */
    public static Realm[] values() {
        return GREAT.clone();
    }

    /** Die Stelle unter den großen Reichen (0–3); bei anderen Reichen −1. */
    public int ordinal() {
        return this.index;
    }

    /** Eins der vier großen Reiche mit Stammburg? */
    public boolean great() {
        return this.index >= 0;
    }

    public String id() {
        return this.id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    /** Grundfarbe des Wappens (Banner, Teppiche, Glas, Wappenröcke). */
    public DyeColor field() {
        return this.field;
    }

    /** Farbe des Wappentiers bzw. -zeichens. */
    public DyeColor charge() {
        return this.charge;
    }

    /** Farbe für Bordüren und Akzente. */
    public DyeColor accent() {
        return this.border;
    }

    /** Farbe für Anzeigen (Karten, Leisten, Chronik). */
    public int color() {
        return this.color;
    }

    public Kind kind() {
        return this.kind;
    }

    /** Wie groß der Sitz des Reichs ist (bei den großen Reichen die Stammburg). */
    public Seat seat() {
        return this.seat;
    }

    public Trait strength() {
        return this.strength;
    }

    public Trait weakness() {
        return this.weakness;
    }

    /** Hat das Reich diese Stärke oder Schwäche? */
    public boolean has(Trait trait) {
        return this.strength == trait || this.weakness == trait;
    }

    // ---------------------------------------------------------------------------------
    // Was Stärke und Schwäche im Spiel bewirken
    // ---------------------------------------------------------------------------------

    /**
     * Faktor auf den Tribut eines eroberten Reichs: nach der Größe des Sitzes (ein Bergfried zahlt zwei Fünftel einer Stammburg),
     * mit reicher Schatzkammer anderthalbmal, arm nur halb so viel.
     */
    public double tributeScale() {
        double seat = switch (this.seat) {
            case KEEP -> 0.4;
            case CASTLE -> 0.6;
            case FORTRESS -> 0.85;
            case STRONGHOLD -> 1.0;
        };
        return seat * (this.has(Trait.RICH) ? 1.5 : this.has(Trait.POOR) ? 0.5 : 1.0);
    }

    /** Faktor auf die Lebenskraft der Krieger (wehrhaft: ein Viertel mehr). */
    public double healthFactor() {
        return this.has(Trait.STALWART) ? 1.25 : 1.0;
    }

    /** Faktor auf die Streuung der Schützen (gute Schützen zielen fast doppelt so genau, schlechte viel schlechter). */
    public float aimFactor() {
        return this.has(Trait.MARKSMEN) ? 0.55f : this.has(Trait.POOR_AIM) ? 1.8f : 1.0f;
    }

    /** Faktor auf die Pause zwischen zwei Schüssen. */
    public float shotPauseFactor() {
        return this.has(Trait.MARKSMEN) ? 0.75f : this.has(Trait.POOR_AIM) ? 1.25f : 1.0f;
    }

    /** Faktor auf die Zeit, bis eine gefallene Wache ersetzt wird (träge: doppelt so lang). */
    public double reinforcementFactor() {
        return this.has(Trait.SLOW) ? 2.0 : 1.0;
    }

    /** Faktor auf die Zeit zwischen zwei Heerhaufen (zerstritten: anderthalbmal so lang). */
    public double raidIntervalFactor() {
        return this.has(Trait.QUARRELSOME) ? 1.5 : 1.0;
    }

    /** Wie viel Rabatt die Händler in den Dörfern dieses Reichs geben (Händler: ein Fünftel). */
    public float tradeDiscount() {
        return this.has(Trait.TRADERS) ? 0.2f : 0.0f;
    }

    /** Feld der Welt eines kleineren Reichs (x). */
    public int cellX() {
        return this.cellX;
    }

    /** Feld der Welt eines kleineren Reichs (z). */
    public int cellZ() {
        return this.cellZ;
    }

    /** Startwert für alles, was beim Bau zufällig gewählt wird (die Bauweise der Burg). */
    public long seed() {
        return this.great() ? this.id.hashCode() : this.seed;
    }

    /** Das Wappenzeichen der großen Reiche als eigenes Bannermuster (Turm, Rabe, Sonne, Schwan). */
    public ResourceKey<BannerPattern> emblem() {
        return ResourceKey.create(Registries.BANNER_PATTERN, KingdomsAtWar.id(this.emblem != null ? this.emblem : GREAT[0].emblem));
    }

    public CastleStyle style() {
        return CastleStyle.of(this);
    }

    /**
     * Das Reich mit dieser Kennung (unbekannte: Eisenmark). Zu jeder Kennung gibt es genau einen Wert; die kleineren Reiche
     * entstehen dabei aus ihrer Kennung neu.
     */
    public static Realm byId(String id) {
        for (Realm realm : GREAT) {
            if (realm.id.equals(id)) {
                return realm;
            }
        }
        Realm known = LESSER.get(id);
        if (known != null) {
            return known;
        }
        if (id.startsWith("r_")) {
            String[] parts = id.split("_");
            if (parts.length == 4 || parts.length == 5) {
                try {
                    Realm root = lesser(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Long.parseLong(parts[3], 16));
                    return parts.length == 4 ? root : successor(root, Long.parseLong(parts[4], 16));
                } catch (NumberFormatException ignored) {
                    // unten: Eisenmark
                }
            }
        }
        return EISENMARK;
    }

    /** Die Farbe der Leiste des Herrschers und des Heerhaufens (nach dem Feld des Wappens). */
    public BossEvent.BossBarColor barColor() {
        return switch (this.field) {
            case PURPLE, MAGENTA -> BossEvent.BossBarColor.PURPLE;
            case RED, BROWN -> BossEvent.BossBarColor.RED;
            case ORANGE, YELLOW -> BossEvent.BossBarColor.YELLOW;
            case GREEN, LIME -> BossEvent.BossBarColor.GREEN;
            case BLUE, LIGHT_BLUE, CYAN -> BossEvent.BossBarColor.BLUE;
            case PINK -> BossEvent.BossBarColor.PINK;
            default -> BossEvent.BossBarColor.WHITE;
        };
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Realm realm && realm.id.equals(this.id);
    }

    @Override
    public int hashCode() {
        return this.id.hashCode();
    }

    @Override
    public String toString() {
        return this.id;
    }

    // =====================================================================================
    // Namen
    // =====================================================================================

    /** „Königreich Eisenmark“, „Herzogtum Falkenstein“. */
    public Component displayName() {
        if (this.names == null) {
            return Component.translatable("realm.kingdomsatwar." + this.id).withColor(this.color);
        }
        return Component.translatable("realm.kingdomsatwar.kind." + this.kind.id(), this.names.place()).withColor(this.color);
    }

    /** „Eisenmark“, „Falkenstein“. */
    public Component shortName() {
        if (this.names == null) {
            return Component.translatable("realm.kingdomsatwar." + this.id + ".short").withColor(this.color);
        }
        return Component.literal(this.names.place()).withColor(this.color);
    }

    /** „König Harald der Graue“, „Herzogin Mathilde die Weise“. */
    public Component ruler() {
        if (this.names == null) {
            return Component.translatable("realm.kingdomsatwar." + this.id + ".ruler");
        }
        return rulerName(this.kind, this.names);
    }

    static Component rulerName(Kind kind, RealmNames.Names names) {
        String sex = names.female() ? "f" : "m";
        return Component.translatable("realm.kingdomsatwar.ruler_name",
                Component.translatable("realm.kingdomsatwar.title." + kind.id() + "." + sex), names.first(),
                Component.translatable("realm.kingdomsatwar.epithet." + names.epithet() + "." + sex));
    }

    /** Die Namen eines erzeugten Reichs (bei den vier großen {@code null}). */
    RealmNames.@Nullable Names names() {
        return this.names;
    }

    /** Der Beiname des Herrschers (bei den großen Reichen {@code null}) – nach ihm richtet sich auch, wie er kämpft. */
    public @Nullable String epithet() {
        return this.names == null ? null : this.names.epithet();
    }

    /** Die Schichten des Wappens (bei den großen Reichen ihr eigenes Zeichen und die Bordüre). */
    public List<Layer> layers() {
        return this.emblem == null ? this.layers : List.of(new Layer(this.emblem(), this.charge), new Layer(BannerPatterns.BORDER, this.border));
    }

    /** Ist der Herrscher eine Frau? */
    public boolean femaleRuler() {
        return this.names != null ? this.names.female() : this == RABENSTEIN;
    }

    // =====================================================================================
    // Wappen
    // =====================================================================================

    /** Die Schichten des Wappens: bei den großen Reichen das eigene Zeichen und eine Bordüre, sonst die erzeugten Schichten. */
    public BannerPatternLayers heraldry(HolderGetter<BannerPattern> patterns) {
        BannerPatternLayers.Builder builder = new BannerPatternLayers.Builder();
        if (this.emblem != null) {
            builder.addIfRegistered(patterns, this.emblem(), this.charge).addIfRegistered(patterns, BannerPatterns.BORDER, this.border);
        } else {
            for (Layer layer : this.layers) {
                builder.addIfRegistered(patterns, layer.pattern(), layer.color());
            }
        }
        return builder.build();
    }

    /** Ein Banner mit dem Wappen des Reichs (als Gegenstand, z. B. für Banner in Bauwerken und als Beute). */
    public ItemStack banner(HolderLookup.Provider registries) {
        ItemStack stack = new ItemStack(Blocks.BANNER.pick(this.field).asItem());
        stack.set(DataComponents.BANNER_PATTERNS, this.heraldry(registries.lookupOrThrow(Registries.BANNER_PATTERN)));
        return stack;
    }

    public Block standingBanner() {
        return Blocks.BANNER.pick(this.field);
    }

    public Block wallBanner() {
        return Blocks.WALL_BANNER.pick(this.field);
    }

    /** Die vier Wappenzeichen als Bannermuster (Datengenerierung). */
    public static void bootstrapPatterns(BootstrapContext<BannerPattern> context) {
        for (Realm realm : GREAT) {
            context.register(realm.emblem(), new BannerPattern(KingdomsAtWar.id(realm.emblem), "block.kingdomsatwar.banner." + realm.emblem));
        }
        RealmNames.bootstrapCharges(context);
    }

    /** Kennung des Wappenzeichens der großen Reiche ("tower", "raven", "sun", "swan"), bei den kleineren {@code null}. */
    public @Nullable String emblemId() {
        return this.emblem;
    }
}
