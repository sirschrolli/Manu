package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.economy.town.VillagePlans;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Smithing;
import io.github.sirschrolli.kingdomsatwar.smithing.SmithingAnvilBlock;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * Setzt gezeichnete Entwürfe ({@link VillagePlans}) in die Dörfer (seit 1.0 Beta 17): Fundament und Garten passen sich dem Gelände an, die
 * Truhen bekommen ihre Beute, in jedem Bett schläft jemand, der hier wohnt. Gezeichnet wird jeder Entwurf nur einmal je Farbklang.
 */
final class VillageStamps {
    /** Entwurf, Farbklang und Spiegelung → das fertige Grundstück (in jeder Welt dasselbe). */
    private static final Map<String, VillageStamp> STAMPS = new ConcurrentHashMap<>();

    private VillageStamps() {}

    /** Das Grundstück zu einem Entwurf; {@code null}, wenn es ihn nicht (mehr) gibt. */
    static @Nullable VillageStamp get(String id, VillageTone tone, boolean mirrored) {
        VillagePlans.Plan plan = VillagePlans.byId(id);
        if (plan == null) {
            return null;
        }
        String key = id + '|' + tone.style() + '|' + tone.night() + '|' + tone.main().name() + '|' + tone.accent().name() + '|' + tone.wall() + '|' + mirrored;
        return STAMPS.computeIfAbsent(key, k -> new VillageStamp(plan.draw(tone, mirrored)));
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    static void build(Arch a, KingdomVillagePiece piece, VillageStamp stamp) {
        VillageBuilder b = a.b;
        boolean stilt = a.style == VillageStyle.STILT;
        for (int i = 0; i < stamp.columns(); i++) {
            int x = stamp.columnX(i);
            int z = stamp.columnZ(i);
            if (!b.here(x, 0, z)) {
                continue;
            }
            boolean rim = x == 0 || z == 0 || x == stamp.width - 1 || z == stamp.depth - 1;
            if (stilt) {
                a.stilt(x, z, stamp.columnKind(i) == VillageStamp.FOUNDATION && (x % 3 == 0 || rim && (x == 0 || x == stamp.width - 1)) && (z % 3 == 0 || rim));
                b.air(x, 0, z, x, stamp.height + 1, z);
                continue;
            }
            BlockState turf = natural(b, x, z);
            if (stamp.columnKind(i) == VillageStamp.FOUNDATION) {
                b.column(x, z, stamp.foundation, stamp.height + 2);
                b.set(x, 0, z, stamp.foundation);
            } else {
                // am Rand des Grundstücks hält eine Mauer die Erde, falls das Land dahinter abfällt
                b.column(x, z, rim ? a.stone(x, -1, z) : Blocks.DIRT.defaultBlockState(), stamp.height + 2);
                b.set(x, 0, z, turf);
            }
        }
        for (int i = 0; i < stamp.blocks(); i++) {
            int x = stamp.x(i);
            int y = stamp.y(i);
            int z = stamp.z(i);
            if (!b.here(x, y, z)) {
                continue;
            }
            BlockState state = stamp.state(i);
            if (state.is(Blocks.GRASS_BLOCK)) {
                // der Garten bekommt den Boden des Landes – unter Pflanzen aber immer Erde (im Sand gediehe nichts)
                BlockState turf = y == 0 ? b.get(x, y, z) : state;
                state = turf.isAir() || turf.is(net.minecraft.tags.BlockTags.SAND) && stamp.planted(i) ? Blocks.COARSE_DIRT.defaultBlockState() : turf;
            } else if (state.getBlock() instanceof AnvilBlock) {
                // der Schmiedeamboss (seit 2.2): hier schmiedet man im Takt
                state = Smithing.SMITHING_ANVIL.get().defaultBlockState().setValue(SmithingAnvilBlock.FACING, state.getValue(AnvilBlock.FACING));
            }
            b.set(x, y, z, state);
            if (state.getBlock() instanceof StairBlock) {
                b.join(x, y, z);
            }
        }
        for (int i = 0; i < Math.min(2, stamp.chests.size()); i++) {
            BlockPos chest = stamp.chests.get(i);
            if (b.here(chest.getX(), chest.getY(), chest.getZ())) {
                b.chest(chest.getX(), chest.getY(), chest.getZ(), stamp.chestStates.get(i), loot(piece.building()));
            }
        }
        // der Zugang von der Straße – steht das Haus weiter hinten, führt der Weg durch das Grundstück bis zur Tür
        if (piece.behind()) {
            b.entrance = new BlockPos(stamp.door, 1, -1);
        } else {
            VillageBuildings.entrance(a, piece, stamp.door, stamp.door);
        }
        for (BlockPos p : stamp.path) {
            b.set(p.getX(), p.getY(), p.getZ(), stilt ? a.p.planks() : VillageGreens.path(b, a.p, p.getX(), p.getZ()));
        }
        if (!stilt) {
            VillageTerraces.around(b, a.p, stamp.width, stamp.depth);
        }
        residents(piece, b, stamp);
    }

    /** Der Boden, der hier von Natur aus liegt (Gras, Sand, Podsol, Schlamm …), solange noch nichts gebaut ist. */
    static BlockState natural(VillageBuilder b, int x, int z) {
        for (int y = 6; y >= -8; y--) {
            BlockState state = b.get(x, y, z);
            if (VillageBuilder.isSolidGround(state)) {
                return state.is(net.minecraft.tags.BlockTags.DIRT) || state.is(net.minecraft.tags.BlockTags.SAND)
                        ? state.is(Blocks.DIRT) ? Blocks.GRASS_BLOCK.defaultBlockState() : state : Blocks.GRASS_BLOCK.defaultBlockState();
            }
        }
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    // =====================================================================================
    // Bewohner und Beute
    // =====================================================================================

    private static void residents(KingdomVillagePiece piece, VillageBuilder b, VillageStamp stamp) {
        VillageProfession[] crew = crew(piece.building(), b.random);
        for (int i = 0; i < crew.length; i++) {
            BlockPos bed = i < stamp.beds.size() ? stamp.beds.get(i) : null;
            if (bed == null && !piece.building().market()) {
                return;     // ohne Bett wohnt hier niemand mehr
            }
            BlockPos work = stamp.spots.get(i % stamp.spots.size());
            piece.resident(b, work.getX(), work.getY(), work.getZ(), crew[i], bed, work);
        }
    }

    /** Wer in einem Gebäude wohnt, je Bett einer (übrige Betten sind für Gäste). */
    private static VillageProfession[] crew(@Nullable VillageBuilding kind, RandomSource random) {
        if (kind == null) {
            return new VillageProfession[0];
        }
        VillageProfession helper = VillageProfession.PEASANT;
        return switch (kind) {
            case HOUSE_SMALL, HOUSE -> new VillageProfession[] {helper, helper};
            case HOUSE_LARGE -> new VillageProfession[] {helper, VillageProfession.FARMER, helper};
            case TAVERN -> new VillageProfession[] {VillageProfession.INNKEEPER, helper};
            case FARMSTEAD -> new VillageProfession[] {VillageProfession.FARMER, helper, VillageProfession.SHEPHERD};
            case MARKET_HALL -> new VillageProfession[] {VillageProfession.MERCHANT, VillageProfession.MERCHANT};
            case STOREHOUSE -> new VillageProfession[] {VillageProfession.MERCHANT};
            case MINE -> new VillageProfession[] {VillageProfession.MASON};
            case SAWMILL -> new VillageProfession[] {VillageProfession.FLETCHER};
            case WINERY -> new VillageProfession[] {VillageProfession.FARMER, helper};
            case SMOKEHOUSE -> new VillageProfession[] {VillageProfession.FISHER, helper};
            case CLOISTER -> new VillageProfession[] {VillageProfession.SCRIBE, VillageProfession.HERBALIST, VillageProfession.BAKER, helper};
            case ORCHARD, VINEYARD, HAYFIELD, GARDEN, FIELD -> new VillageProfession[0];
            case SMITHY -> {
                VillageProfession[] smiths = {VillageProfession.ARMORER, VillageProfession.WEAPONSMITH, VillageProfession.TOOLSMITH};
                int first = random.nextInt(3);
                yield new VillageProfession[] {smiths[first], smiths[(first + 1 + random.nextInt(2)) % 3]};
            }
            case BARN -> new VillageProfession[] {VillageProfession.FARMER};
            default -> new VillageProfession[] {helper};
        };
    }

    private static ResourceKey<LootTable> loot(@Nullable VillageBuilding kind) {
        return switch (kind == null ? VillageBuilding.HOUSE : kind) {
            case TAVERN -> ModLootTables.VILLAGE_TAVERN;
            case SMITHY -> ModLootTables.VILLAGE_SMITHY;
            case BARN, FARMSTEAD, WINERY, STOREHOUSE, ORCHARD, VINEYARD, HAYFIELD -> ModLootTables.VILLAGE_FARM;
            case MINE -> ModLootTables.VILLAGE_MASONRY;
            case SAWMILL -> ModLootTables.VILLAGE_BOWYER;
            case SMOKEHOUSE -> ModLootTables.VILLAGE_FISHER;
            case CLOISTER -> ModLootTables.VILLAGE_SCRIPTORIUM;
            default -> ModLootTables.VILLAGE_HOUSE;
        };
    }

    /**
     * Wie viele Leute in diesem Gebäude mindestens wohnen: Die Händler der Markthalle wohnen anderswo, in der großen Scheune schläft niemand, und
     * in einer Schmiede genügt ein Schmied (steht dort ein zweites Bett, kommt ein zweiter).
     */
    static int residents(@Nullable VillageBuilding kind) {
        if (kind == null || kind.market() || kind == VillageBuilding.BARN) {
            return 0;
        }
        return kind == VillageBuilding.SMITHY ? 1 : crew(kind, RandomSource.create(1)).length;
    }
}
