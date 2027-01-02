package io.github.sirschrolli.kingdomsatwar.economy.town;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Die Bauten, die der Baumeister einer Siedlung errichten kann. Jeder Bau hat eine Stufe, ab der er erlaubt ist, einen
 * Preis (in Bronze), Betten für Bewohner und Arbeitsplätze für einen Beruf; den Bauplan liefert {@link Blueprints}.
 */
public enum BuildingType implements StringRepresentable {
    HOUSE(TownTier.CAMP, 54, 2, 0),
    FIELD(TownTier.CAMP, 27, 0, 1),
    LUMBER_HUT(TownTier.CAMP, 45, 1, 1),
    STOREHOUSE(TownTier.CAMP, 27, 0, 0),
    WELL(TownTier.HAMLET, 36, 0, 0),
    SMITHY(TownTier.HAMLET, 108, 1, 1),
    MINE(TownTier.VILLAGE, 108, 0, 2),
    MARKET(TownTier.VILLAGE, 135, 0, 2),
    TAVERN(TownTier.VILLAGE, 135, 2, 1),
    /**
     * Der Kerker (seit 3.2.4, {@link JailDesigns}): Wachstube mit dem Pult des Kerkermeisters und drei Zellen – hierher bringt man
     * Banditen in Fesseln (siehe {@link io.github.sirschrolli.kingdomsatwar.bounty.Jail}). Gespeichert wird nach Namen, nicht nach
     * Stelle – so steht er im Stadtfenster bei den anderen Bauten des Dorfs.
     */
    JAIL(TownTier.VILLAGE, 135, 0, 0),
    /**
     * Die Herberge (seit 3.2.6, {@link InnDesigns}): Schankstube mit dem Gästebuch, oben vier Gästezimmer, daneben ein Stall. Ihre Betten
     * sind Gästebetten, keine Betten für Bewohner (siehe {@link io.github.sirschrolli.kingdomsatwar.inn.Inn}).
     */
    INN(TownTier.VILLAGE, 162, 0, 0),
    /**
     * Die Glashütte (seit 3.2.14, {@link WorkDesigns#glassworks}): eine Halle aus Ziegeln mit Glasofen und Glasbläsertisch, in den
     * Wänden Buntglasfenster in allen Mustern. Werkstatt des Glasbläsers.
     */
    GLASSWORKS(TownTier.VILLAGE, 135, 1, 1),
    TOWNHOUSE(TownTier.MARKET_TOWN, 135, 4, 0),
    BARRACKS(TownTier.MARKET_TOWN, 243, 0, 0),
    MAP_HOUSE(TownTier.MARKET_TOWN, 189, 1, 1),
    /**
     * Der Drachenhorst (seit 2.0, {@link RoostDesigns}): ein Turm mit breitem Landedeck und Nest. In seiner Nähe erholen sich Drachen und wachsen schneller, und jedes Drachenei
     * brütet dort (siehe {@link io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonRoost}). Arbeitsplatz des Drachenpflegers.
     */
    DRAGON_ROOST(TownTier.MARKET_TOWN, 270, 1, 1),
    THRONE_HALL(TownTier.CITY, 567, 0, 0),
    /**
     * Der Burgplan (seit 3.2.0): seine „Entwürfe“ sind die Bausteine einer Burg (Türme, Mauern, Torhaus, siehe {@link CastleDesigns}),
     * die der Spieler selbst wählt (Schleichen + Rechtsklick) und die im Raster um das Banner einrasten ({@link CastleGrid}).
     */
    CASTLE(TownTier.VILLAGE, 81, 0, 0),
    /** Die Gärten (seit 3.2.1, {@link GardenDesigns}): Kräutergarten, Rosengarten mit Löwenbrunnen, Heckengarten mit Statue. */
    HERB_GARDEN(TownTier.HAMLET, 27, 0, 0),
    ROSE_GARDEN(TownTier.VILLAGE, 54, 0, 0),
    HEDGE_GARDEN(TownTier.MARKET_TOWN, 81, 0, 0),
    /**
     * Das Ehrenmal (seit 2.0, Teil 10, {@link MemorialDesigns}): der Wächter aus Bronze auf einem Sockel mit den Namen aller Gefallenen, davor die Feuerschale. Legt man Blumen nieder, gehen
     * die Soldaten an diesem Tag mutiger in den Kampf (siehe {@link io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook}).
     */
    MEMORIAL(TownTier.VILLAGE, 108, 0, 0),
    /** Die Große Arena (seit 2.0), ein Wunder: Kämpfe und Turniere vor Zuschauern (siehe {@link io.github.sirschrolli.kingdomsatwar.games.Games}). */
    GRAND_ARENA(TownTier.CITY, 972, 0, 0),
    /** Die Hängenden Gärten (seit 2.0), das zweite Wunder: vier Terrassen voller Blumen und Wasser (siehe {@link io.github.sirschrolli.kingdomsatwar.garden.GardenSite}). */
    HANGING_GARDENS(TownTier.CITY, 810, 0, 0),
    /** Ein eigener Bauplan (Dragon Architect): Preis, Betten und Baustoffe stehen im Plan selbst ({@link io.github.sirschrolli.kingdomsatwar.architect.PlanInfo}). */
    CUSTOM(TownTier.CAMP, 0, 0, 0);

    public static final Codec<BuildingType> CODEC = StringRepresentable.fromEnum(BuildingType::values);
    private static final Map<BuildingType, Blueprint[]> PLANS = new EnumMap<>(BuildingType.class);

    private final TownTier tier;
    private final int price;
    private final int beds;
    private final int jobs;

    BuildingType(TownTier tier, int price, int beds, int jobs) {
        this.tier = tier;
        this.price = price;
        this.beds = beds;
        this.jobs = jobs;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return this.id();
    }

    public String translationKey() {
        return "building.kingdomsatwar." + this.id();
    }

    public String descriptionKey() {
        return "building.kingdomsatwar." + this.id() + ".description";
    }

    /** Ab welcher Stufe der Siedlung der Bau erlaubt ist. */
    public TownTier tier() {
        return this.tier;
    }

    /** Preis in Bronze. */
    public int price() {
        return this.price;
    }

    /** Betten für Bewohner. */
    public int beds() {
        return this.beds;
    }

    /** Arbeitsplätze für den Beruf, der hier arbeitet. */
    public int jobs() {
        return this.jobs;
    }

    /** Bild im Stadtfenster. */
    public Item icon() {
        return switch (this) {
            case HOUSE -> Items.OAK_DOOR;
            case FIELD -> Items.WHEAT;
            case LUMBER_HUT -> Items.OAK_LOG;
            case STOREHOUSE -> Items.CHEST;
            case WELL -> Items.WATER_BUCKET;
            case SMITHY -> Items.ANVIL;
            case MINE -> Items.IRON_PICKAXE;
            case MARKET -> Items.BARREL;
            case TAVERN -> io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.FEAST.get().asItem();
            case TOWNHOUSE -> ModBlocks.TIMBER_FRAME.get().asItem();
            case BARRACKS -> Items.IRON_SWORD;
            case MAP_HOUSE -> Items.CARTOGRAPHY_TABLE;
            case DRAGON_ROOST -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.DRAGON_SADDLE.get();
            case THRONE_HALL -> ModBlocks.THRONE.get().asItem();
            case CASTLE -> ModBlocks.MEDIEVAL_STONE_BATTLEMENT.get().asItem();
            case HERB_GARDEN -> Items.FERN;
            case ROSE_GARDEN -> Items.ROSE_BUSH;
            case HEDGE_GARDEN -> io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_CONE.get().asItem();
            case JAIL -> Items.IRON_BARS;
            case INN -> io.github.sirschrolli.kingdomsatwar.registry.Inns.INN_REGISTER.get().asItem();
            case GLASSWORKS -> io.github.sirschrolli.kingdomsatwar.registry.Glassworks.STAINED_WINDOW_ITEM.get();
            case MEMORIAL -> io.github.sirschrolli.kingdomsatwar.registry.Honour.GUARDIAN_STATUE.get().asItem();
            case GRAND_ARENA -> io.github.sirschrolli.kingdomsatwar.registry.ArenaGames.LAUREL.get();
            case HANGING_GARDENS -> io.github.sirschrolli.kingdomsatwar.registry.Gardens.PINK_BLOSSOM_VINE.get().asItem();
            case CUSTOM -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.SURVEYORS_ROD.get();
        };
    }

    /**
     * Auf welcher Seite des Reiters „Bauen“ die Karte liegt (seit 3.2.1): 0 die Siedlung, 1 Burg und Garten. Innerhalb einer Seite
     * stehen die Karten in der Reihenfolge der Aufzählung.
     */
    public int page() {
        return switch (this) {
            case CASTLE, HERB_GARDEN, ROSE_GARDEN, HEDGE_GARDEN, MEMORIAL -> 1;
            case GRAND_ARENA, HANGING_GARDENS -> 2;
            default -> 0;
        };
    }

    /** Wie viele Seiten der Reiter „Bauen“ hat. */
    public static int pages() {
        return 3;
    }

    /** Ein Wunder (seit 2.0): riesig, in Abschnitten gebaut, je Siedlung nur einmal. */
    public boolean wonder() {
        return this.page() == 2;
    }

    /** Ein eigener Bauplan (Dragon Architect)? Der steht nicht in der Liste der Baupläne der Siedlung. */
    public boolean custom() {
        return this == CUSTOM;
    }

    /** Der Burgplan: Bausteine, die selbst gewählt werden und im Raster um das Banner einrasten. */
    public boolean castle() {
        return this == CASTLE;
    }

    /** Die Bauten, die das Stadtfenster zum Nehmen anbietet (alle außer den eigenen Plänen). */
    public static java.util.List<BuildingType> standard() {
        java.util.List<BuildingType> list = new java.util.ArrayList<>(java.util.List.of(values()));
        list.remove(CUSTOM);
        return list;
    }

    /** Kostet der Bau Baustoffe? Das Lagerhaus nicht – es ist das erste, was eine Siedlung braucht. */
    public boolean costsMaterials() {
        return this != STOREHOUSE;
    }

    /** Was der Bau an Baustoffen kostet (Einheiten je {@link Material}; im ersten Entwurf). */
    public int[] costs() {
        return this.costs(0);
    }

    /** Was ein Entwurf an Baustoffen kostet. */
    public int[] costs(int design) {
        String wonder = io.github.sirschrolli.kingdomsatwar.architect.WonderPlans.id(this);
        if (wonder != null) {
            return io.github.sirschrolli.kingdomsatwar.architect.WonderPlans.info(wonder).costs().unitArray();
        }
        return this.costsMaterials() ? this.blueprint(design).costs() : new int[Material.values().length];
    }

    /**
     * Der erste Entwurf, den es heute noch neu zu bauen gibt (seit 1.0 Beta 17): Die Entwürfe davor sind die schlichten Häuser von früher.
     * Sie bleiben für alles gültig, was schon steht oder als Bauplan im Gepäck liegt (siehe {@link Blueprints#retired}).
     */
    public int firstOffered() {
        return Math.min(Blueprints.retired(this), this.designs() - 1);
    }

    /** Wie viele Entwürfe heute zur Wahl stehen. */
    public int offered() {
        return this.designs() - this.firstOffered();
    }

    /** Ein zufälliger Entwurf unter denen, die heute zur Wahl stehen (der Burgplan beginnt immer mit dem ersten Baustein). */
    public int randomDesign(net.minecraft.util.RandomSource random) {
        return this.castle() ? 0 : this.firstOffered() + random.nextInt(this.offered());
    }

    /** Die meisten Baustoffe, die einer der angebotenen Entwürfe braucht (je Baustoff), für die Anzeige. */
    public int[] maxCosts() {
        int[] max = new int[Material.values().length];
        for (int d = this.firstOffered(); d < this.designs(); d++) {
            int[] c = this.costs(d);
            for (int i = 0; i < max.length; i++) {
                max[i] = Math.max(max[i], c[i]);
            }
        }
        return max;
    }

    /** Die wenigsten Baustoffe, die einer der angebotenen Entwürfe braucht (je Baustoff). */
    public int[] minCosts() {
        int[] min = this.costs(this.firstOffered());
        for (int d = this.firstOffered() + 1; d < this.designs(); d++) {
            int[] c = this.costs(d);
            for (int i = 0; i < min.length; i++) {
                min[i] = Math.min(min[i], c[i]);
            }
        }
        return min;
    }

    /** Größte Grundfläche (x, z) über alle angebotenen Entwürfe. */
    public int[] maxSize() {
        int[] size = new int[2];
        for (int d = this.firstOffered(); d < this.designs(); d++) {
            var b = this.blueprint(d).bounds();
            size[0] = Math.max(size[0], b.getXSpan());
            size[1] = Math.max(size[1], b.getZSpan());
        }
        return size;
    }

    /** Wie viele Entwürfe es gibt, die alten mitgezählt; beim Nehmen eines Bauplans wird einer der {@link #offered} zufällig gewählt. */
    public int designs() {
        return this.plans().length;
    }

    /** Übersetzungsschlüssel für den Namen eines Entwurfs. */
    public String designKey(int design) {
        return "building.kingdomsatwar." + this.id() + ".design." + Math.floorMod(design, this.designs());
    }

    /** Der Bauplan des ersten Entwurfs. */
    public Blueprint blueprint() {
        return this.blueprint(0);
    }

    /** Der Bauplan eines Entwurfs (einmal erzeugt, dann zwischengespeichert). */
    public Blueprint blueprint(int design) {
        Blueprint[] plans = this.plans();
        return plans[Math.floorMod(design, plans.length)];
    }

    private Blueprint[] plans() {
        synchronized (PLANS) {
            return PLANS.computeIfAbsent(this, Blueprints::createAll);
        }
    }

    /** Für Tests: Baupläne neu erzeugen lassen. */
    static void clearCache() {
        synchronized (PLANS) {
            PLANS.clear();
        }
    }

    static Supplier<Blueprint> plan(BuildingType type) {
        return type::blueprint;
    }
}
