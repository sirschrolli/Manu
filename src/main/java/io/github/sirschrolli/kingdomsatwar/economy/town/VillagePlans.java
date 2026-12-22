package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageTone;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Die Entwürfe für die Häuser der Dörfer (seit 1.0 Beta 17). Bis dahin gab es je Gebäude genau einen Bau, und jedes zweite Haus im Dorf sah aus
 * wie das nächste. Jetzt stehen in den Dörfern auch die Häuser, die man in der eigenen Siedlung bauen kann – in den Stoffen des Landes: im
 * Norden aus Brettern unter Schiefer, im Süden verputzt unter hellen Ziegeln, im Vampirdorf schwarz mit Särgen –, dazu Entwürfe, die es nur in
 * den Dörfern gibt ({@link NordicHouses}).
 *
 * <p>Die Kennung eines Entwurfs steht im Spielstand jedes Dorfs, das noch nicht ganz erzeugt ist: nie umbenennen, nie neu vergeben.
 */
public final class VillagePlans {
    /** Für welche Dörfer ein Entwurf taugt. */
    private enum For {
        TIMBER, NORDIC, CLAY, STILT, NIGHT;

        static For of(VillageStyle style, boolean night) {
            return night ? NIGHT : valueOf(style.name());
        }
    }

    /** Ein Entwurf: seine Kennung, was für ein Gebäude es ist und wie oft es im Vergleich zu den anderen vorkommt. */
    public record Plan(String id, VillageBuilding kind, int weight, Consumer<PlanBuilder> design) {
        /** Zeichnet den Entwurf in den Stoffen und Farben des Dorfs, wahlweise gespiegelt. */
        public Blueprint draw(VillageTone tone, boolean mirrored) {
            PlanBuilder b = new PlanBuilder();
            this.design.accept(b);
            b.paint(paint(tone));
            if (mirrored) {
                b.mirrored();
            }
            return b.build();
        }
    }

    private static final Map<String, Plan> PLANS = new LinkedHashMap<>();
    private static final Map<For, Map<VillageBuilding, List<Plan>>> BY_KIND = new java.util.EnumMap<>(For.class);

    static {
        For[] wooden = {For.TIMBER, For.NORDIC, For.NIGHT};
        For[] tiled = {For.TIMBER, For.NORDIC, For.CLAY, For.NIGHT};
        For[] timber = {For.TIMBER};
        // Wohnhäuser mit zwei Betten: klein …
        add("cottage", VillageBuilding.HOUSE_SMALL, 2, HouseDesigns::cottage, tiled);
        add("gabled", VillageBuilding.HOUSE_SMALL, 3, HouseDesigns::gabledHouse, tiled);
        add("veranda", VillageBuilding.HOUSE_SMALL, 3, CountryHouses::veranda, tiled);
        add("log_cabin", VillageBuilding.HOUSE_SMALL, 1, CountryHouses::logCabin, wooden);
        // … und größer
        add("oriel", VillageBuilding.HOUSE, 3, CountryHouses::oriel, wooden);
        add("two_storey", VillageBuilding.HOUSE, 2, HouseDesigns::twoStoreyHouse, tiled);
        add("balcony", VillageBuilding.HOUSE, 3, CountryHouses::balcony, tiled);
        add("turret", VillageBuilding.HOUSE, 2, CountryHouses::turret, wooden);
        // Stadthäuser wohlhabender Leute
        add("stone_house", VillageBuilding.HOUSE_LARGE, 2, HouseDesigns::stoneTownhouse, tiled);
        // (das Kaufmannshaus der Siedlung nicht: Zu einem seiner Betten finden die Dorfbewohner zu Fuß nicht hinauf)
        add("arcade", VillageBuilding.HOUSE_LARGE, 3, StatelyHouses::arcade, tiled);
        add("corner_turret", VillageBuilding.HOUSE_LARGE, 3, StatelyHouses::cornerTurret, wooden);
        add("tall_house", VillageBuilding.HOUSE_LARGE, 3, StatelyHouses::tallHouse, wooden);
        // Wirtshäuser, Schmieden, Speicher
        add("vine_tavern", VillageBuilding.TAVERN, 3, StatelyHouses::vineTavern, tiled);
        add("coaching_inn", VillageBuilding.TAVERN, 2, HouseDesigns::coachingInn, timber);
        add("forge_court", VillageBuilding.SMITHY, 3, CraftHouses::forgeCourt, wooden);
        add("armourer", VillageBuilding.SMITHY, 2, CraftHouses::armourer, tiled);
        add("great_barn", VillageBuilding.BARN, 3, CraftHouses::greatBarn, wooden);
        // nur im Norden
        add("longhouse", VillageBuilding.HOUSE, 4, NordicHouses::longhouse, For.NORDIC);
        add("turf_house", VillageBuilding.HOUSE_SMALL, 4, NordicHouses::turfHouse, For.NORDIC);
        add("loft", VillageBuilding.HOUSE_SMALL, 3, NordicHouses::loft, For.NORDIC);
        add("stave_hall", VillageBuilding.HOUSE_LARGE, 4, NordicHouses::staveHall, For.NORDIC);
        // was ein Dorf nach Lage und Gewerbe dazubekommt: Markthalle, Speicher, Stollen, Sägewerk …
        add("market_hall", VillageBuilding.MARKET_HALL, 2, WorkDesigns::marketHall, tiled);
        add("arcade_hall", VillageBuilding.MARKET_HALL, 3, CraftHouses::arcadeHall, tiled);
        add("crane_store", VillageBuilding.STOREHOUSE, 3, CraftHouses::craneStore, tiled);
        add("headframe_mine", VillageBuilding.MINE, 2, WorkDesigns::headframeMine, tiled);
        add("rock_adit", VillageBuilding.MINE, 3, CivicDesigns::rockAdit, tiled);
        add("sawmill_yard", VillageBuilding.SAWMILL, 3, CraftHouses::sawmillYard, wooden);
        add("forester", VillageBuilding.SAWMILL, 2, CraftHouses::forester, wooden);
        // … Weinberge, Kornfelder, Gemüsegärten und Gärten für alle
        For[] sunny = {For.TIMBER, For.CLAY};
        add("vineyard", VillageBuilding.VINEYARD, 3, CivicDesigns::vineyard, sunny);
        add("grain_field", VillageBuilding.FIELD, 2, CivicDesigns::grainField, sunny);
        add("kitchen_garden", VillageBuilding.FIELD, 2, WorkDesigns::kitchenGarden, For.TIMBER, For.NORDIC, For.CLAY);
        add("herb_garden", VillageBuilding.GARDEN, 3, GardenDesigns::herbGarden, For.TIMBER, For.NORDIC, For.CLAY);
        add("rose_garden", VillageBuilding.GARDEN, 2, GardenDesigns::roseGarden, sunny);
        add("hedge_garden", VillageBuilding.GARDEN, 2, GardenDesigns::hedgeGarden, sunny);
    }

    private VillagePlans() {}

    private static void add(String id, VillageBuilding kind, int weight, Consumer<PlanBuilder> design, For... styles) {
        Plan plan = new Plan(id, kind, weight, design);
        if (PLANS.put(id, plan) != null) {
            throw new IllegalStateException("Doppelter Entwurf: " + id);
        }
        for (For style : styles) {
            BY_KIND.computeIfAbsent(style, s -> new java.util.EnumMap<>(VillageBuilding.class)).computeIfAbsent(kind, k -> new ArrayList<>()).add(plan);
        }
    }

    /** Alle Entwürfe dieser Gebäudeart für diese Bauweise (oft leer). */
    public static List<Plan> of(VillageStyle style, boolean night, VillageBuilding kind) {
        return BY_KIND.getOrDefault(For.of(style, night), Map.of()).getOrDefault(kind, List.of());
    }

    public static @Nullable Plan byId(String id) {
        return PLANS.get(id);
    }

    // =====================================================================================
    // Stoffe und Farben
    // =====================================================================================

    /** Der Anstrich, der aus einem Haus der Siedlung ein Haus dieses Dorfs macht. */
    private static Paint paint(VillageTone tone) {
        Paint paint = new Paint();
        // Dächer: rote und braune in der Farbe des Dorfs, die dunklen in seiner zweiten
        for (BuildingSet roof : List.of(ModBlocks.RED_ROOF_TILES, ModBlocks.BROWN_ROOF_TILES)) {
            paint.set(roof, tone.main());
        }
        paint.set(ModBlocks.DARK_SLATE_SHINGLES, tone.accent());
        if (tone.night()) {
            return night(paint);
        }
        return switch (tone.style()) {
            case TIMBER -> timber(paint, tone.wall());
            case NORDIC -> nordic(paint, tone.wall());
            case CLAY -> clay(paint, tone.wall());
            case STILT -> stilt(paint, tone.wall());
        };
    }

    private static Paint timber(Paint paint, int wall) {
        return switch (wall) {
            case 1 -> paint.plaster(ModBlocks.CLAY_PLASTER);
            case 2 -> paint.darkFrames().spruceToDark();
            case 3 -> paint.frames(Blocks.BRICKS).swap(ModBlocks.WHITE_PLASTER.base().get(), Blocks.BRICKS);
            default -> paint;
        };
    }

    /** Im Norden: Bretter statt Putz, Feldstein statt Quadern und Ziegeln, Fichten statt Eichen. */
    private static Paint nordic(Paint paint, int wall) {
        Block boards = switch (wall) {
            case 1 -> Blocks.MANGROVE_PLANKS;
            case 2 -> Blocks.DARK_OAK_PLANKS;
            case 3 -> Blocks.BIRCH_PLANKS;
            default -> Blocks.SPRUCE_PLANKS;
        };
        // rote Häuser haben im Norden helle Kanten
        Block beam = switch (wall) {
            case 1 -> Blocks.STRIPPED_BIRCH_LOG;
            case 3 -> Blocks.SPRUCE_LOG;
            default -> Blocks.STRIPPED_SPRUCE_LOG;
        };
        paint.frames(boards).swap(ModBlocks.TIMBER_BEAM.get(), beam);
        for (BuildingSet plaster : List.of(ModBlocks.WHITE_PLASTER, ModBlocks.CLAY_PLASTER)) {
            paint.swap(plaster.base().get(), boards);
        }
        for (BuildingSet stone : List.of(ModBlocks.MEDIEVAL_STONE, ModBlocks.LIMESTONE_BRICKS, ModBlocks.HEWN_SANDSTONE)) {
            paint.set(stone, ModBlocks.ROUGH_FIELDSTONE);
        }
        return paint.bricksToStone().swap(Blocks.BRICK_SLAB, ModBlocks.ROUGH_FIELDSTONE.slab().get()).swap(Blocks.CALCITE, Blocks.ANDESITE)
                .swap(Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES).swap(Blocks.AZALEA_LEAVES, Blocks.SPRUCE_LEAVES)
                .swap(Blocks.FLOWERING_AZALEA_LEAVES, Blocks.SPRUCE_LEAVES).swap(Blocks.POPPY, Blocks.FERN)
                .swap(Blocks.CORNFLOWER, ModBlocks.FROST_FLOWER.get()).swap(ModBlocks.GARDEN_ROSE.get(), Blocks.LILY_OF_THE_VALLEY)
                .swap(Blocks.POTTED_RED_TULIP, Blocks.POTTED_LILY_OF_THE_VALLEY).swap(Blocks.POTTED_POPPY, ModBlocks.POTTED_FROST_FLOWER.get());
    }

    /** Im Süden: Putz oder Lehmziegel statt Fachwerk, Sandstein statt Feldstein, Akazien statt Fichten. */
    private static Paint clay(Paint paint, int wall) {
        Block plaster = switch (wall) {
            case 1 -> ModBlocks.WHITE_PLASTER.base().get();
            case 2 -> Blocks.MUD_BRICKS;
            case 3 -> ModBlocks.HEWN_SANDSTONE.base().get();
            default -> ModBlocks.CLAY_PLASTER.base().get();
        };
        paint.frames(plaster).swap(ModBlocks.TIMBER_BEAM.get(), Blocks.STRIPPED_ACACIA_LOG).swap(ModBlocks.WHITE_PLASTER.base().get(), plaster)
                .swap(ModBlocks.CLAY_PLASTER.base().get(), plaster);
        for (BuildingSet stone : List.of(ModBlocks.MEDIEVAL_STONE, ModBlocks.ROUGH_FIELDSTONE, ModBlocks.WEATHERED_STONE_BRICKS,
                ModBlocks.MOSSY_WALL_STONES, ModBlocks.LIMESTONE_BRICKS)) {
            paint.set(stone, ModBlocks.HEWN_SANDSTONE);
        }
        return paint.all(Blocks.SANDSTONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
                        Blocks.MOSSY_STONE_BRICKS)
                .swap(Blocks.ANDESITE, Blocks.SMOOTH_SANDSTONE).swap(Blocks.CALCITE, Blocks.SMOOTH_SANDSTONE).swap(Blocks.BRICKS, Blocks.CUT_SANDSTONE)
                .swap(Blocks.GRANITE, Blocks.SANDSTONE).swap(Blocks.BRICK_STAIRS, Blocks.SANDSTONE_STAIRS)
                .swap(Blocks.BRICK_SLAB, Blocks.SANDSTONE_SLAB).swap(Blocks.CHISELED_STONE_BRICKS, Blocks.CHISELED_SANDSTONE)
                .spruceTo(Blocks.ACACIA_PLANKS, Blocks.ACACIA_STAIRS, Blocks.ACACIA_SLAB, Blocks.STRIPPED_ACACIA_LOG, Blocks.ACACIA_FENCE,
                        Blocks.ACACIA_FENCE_GATE, Blocks.ACACIA_DOOR, Blocks.ACACIA_TRAPDOOR)
                .all(Blocks.ACACIA_LEAVES, Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES)
                .swap(ModBlocks.GARDEN_ROSE.get(), ModBlocks.FIRE_LILY.get()).swap(Blocks.CORNFLOWER, Blocks.ORANGE_TULIP)
                .swap(Blocks.POTTED_FERN, Blocks.POTTED_DEAD_BUSH).swap(Blocks.POTTED_RED_TULIP, Blocks.POTTED_CACTUS)
                .swap(Blocks.POTTED_POPPY, ModBlocks.POTTED_FIRE_LILY.get()).swap(Blocks.POTTED_AZALEA, Blocks.POTTED_ACACIA_SAPLING)
                .swap(ModBlocks.LEADED_GLASS_PANE.get(), Blocks.GLASS_PANE);
    }

    /** Im Moor: Fichte, rote Mangrove, dunkle Eiche oder Bambus. */
    private static Paint stilt(Paint paint, int wall) {
        return switch (wall) {
            case 1 -> paint.swap(Blocks.SPRUCE_PLANKS, Blocks.MANGROVE_PLANKS).swap(Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_MANGROVE_LOG);
            case 2 -> paint.swap(Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS);
            case 3 -> paint.swap(Blocks.SPRUCE_PLANKS, Blocks.BAMBOO_PLANKS).swap(Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_BAMBOO_BLOCK);
            default -> paint;
        };
    }

    /** Das Vampirdorf: schwarzes Fachwerk auf dunklem Stein, Särge statt Betten, Seelenlicht und Pflanzen, die ohne Sonne gedeihen. */
    private static Paint night(Paint paint) {
        paint.darkFrames().spruceToDark();
        for (BuildingSet plaster : List.of(ModBlocks.WHITE_PLASTER, ModBlocks.CLAY_PLASTER)) {
            paint.swap(plaster.base().get(), ModBlocks.DARK_TIMBER_FRAME.get());
        }
        for (BuildingSet stone : List.of(ModBlocks.MEDIEVAL_STONE, ModBlocks.WEATHERED_STONE_BRICKS, ModBlocks.LIMESTONE_BRICKS,
                ModBlocks.ROUGH_FIELDSTONE)) {
            paint.set(stone, ModBlocks.DARK_STONE_BRICKS);
        }
        paint.set(ModBlocks.WOODEN_SHINGLES, ModBlocks.DARK_SLATE_SHINGLES).set(ModBlocks.MOSSY_WALL_STONES, ModBlocks.CRACKED_STONE_BLOCKS);
        Blocks.BED.forEach(bed -> paint.swap(bed, ModBlocks.COFFIN.get()));
        Blocks.CARPET.forEach(carpet -> paint.swap(carpet, Blocks.CARPET.red()));
        return paint.swap(Blocks.STRAW_BED, ModBlocks.COFFIN.get())
                .all(Blocks.DEEPSLATE_BRICKS, Blocks.STONE_BRICKS, Blocks.BRICKS).all(Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.GRANITE)
                .all(Blocks.COBBLED_DEEPSLATE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE, Blocks.CALCITE)
                .swap(Blocks.BRICK_STAIRS, ModBlocks.DARK_STONE_BRICKS.stairs().get()).swap(Blocks.BRICK_SLAB, ModBlocks.DARK_STONE_BRICKS.slab().get())
                .swap(Blocks.LANTERN, Blocks.SOUL_LANTERN).swap(ModBlocks.STEEL_LANTERN.get(), Blocks.SOUL_LANTERN)
                .swap(Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE).swap(ModBlocks.GREEN_SHUTTERS.get(), ModBlocks.RED_SHUTTERS.get())
                .all(Blocks.PALE_OAK_LEAVES, Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES)
                .all(Blocks.DEAD_BUSH, Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.ALLIUM, Blocks.WHITE_TULIP,
                        Blocks.RED_TULIP, Blocks.PINK_TULIP, Blocks.ORANGE_TULIP, Blocks.LILY_OF_THE_VALLEY, Blocks.DANDELION, Blocks.FERN,
                        ModBlocks.GARDEN_ROSE.get(), ModBlocks.LAVENDER.get())
                .all(Blocks.POTTED_DEAD_BUSH, Blocks.POTTED_FERN, Blocks.POTTED_DANDELION, Blocks.POTTED_AZALEA, Blocks.POTTED_OXEYE_DAISY,
                        Blocks.POTTED_CORNFLOWER, Blocks.POTTED_WHITE_TULIP)
                .all(Blocks.POTTED_CRIMSON_FUNGUS, Blocks.POTTED_RED_TULIP, Blocks.POTTED_POPPY, Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_FLOWERING_AZALEA)
                .swap(Blocks.PUMPKIN, Blocks.CARVED_PUMPKIN).swap(Blocks.BEEHIVE, Blocks.BARREL);
    }
}
