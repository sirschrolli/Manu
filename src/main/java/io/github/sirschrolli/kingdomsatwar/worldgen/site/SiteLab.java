package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Die Werkstatt aller Bauwerke (seit 1.0 Beta 17): zu jedem ein Musterstück und der Grund, auf dem es steht – für die Vorführung
 * ({@code bauten_…}) und für den Spieltest, der prüft, dass ein Bauwerk Stück für Stück gebaut genauso aussieht wie in einem Zug.
 */
public final class SiteLab {
    /**
     * @param id     Name des Musters (Art, bei mehreren Spielarten mit Zusatz)
     * @param sand   Wüste: Sand statt Gras
     * @param pieces die Bauteile um einen Ursprung
     */
    public record Sample(String id, SiteKind kind, SiteKind.World world, Wonders.Ground ground, boolean sand,
            Function<BlockPos, List<SitePiece>> pieces) {}

    private SiteLab() {}

    public static List<Sample> all() {
        List<Sample> list = new ArrayList<>();
        // die Oberwelt
        one(list, "fallen_star", SiteKind.FALLEN_STAR, Wonders.Ground.LAND, o -> SiteSamples.fallenStar(o, false, -30, 0.6, 0, 63));
        one(list, "fallen_star_rock", SiteKind.FALLEN_STAR, Wonders.Ground.LAND, o -> SiteSamples.fallenStar(o.above(9), true, -30, 0.6, 1, 63));
        many(list, "aqueduct", SiteKind.AQUEDUCT, Wonders.Ground.ROCK, o -> SiteSamples.aqueduct(o, 29));
        one(list, "tide_shrine", SiteKind.TIDE_SHRINE, Wonders.Ground.LAND, true, o -> SiteSamples.tideShrine(o.below()));
        one(list, "sea_dragon", SiteKind.SEA_DRAGON, Wonders.Ground.SEABED, o -> SiteSamples.seaDragon(o, Rotation.NONE, true, o.getY() + 30));
        one(list, "caravanserai", SiteKind.CARAVANSERAI, Wonders.Ground.LAND, true, o -> SiteSamples.caravanserai(o.below()));
        one(list, "serpent_temple", SiteKind.SERPENT_TEMPLE, Wonders.Ground.LAND, o -> SiteSamples.serpentTemple(o.below()));
        one(list, "witch_tree", SiteKind.WITCH_TREE, Wonders.Ground.LAND, SiteSamples::witchTree);
        one(list, "frost_grotto", SiteKind.FROST_GROTTO, Wonders.Ground.LAND, SiteSamples::frostGrotto);
        one(list, "bandit_camp", SiteKind.BANDIT_CAMP, Wonders.Ground.LAND, SiteSamples::banditCamp);
        one(list, "charcoal_camp", SiteKind.CHARCOAL_CAMP, Wonders.Ground.LAND, o -> SiteSamples.charcoalCamp(o, 1));
        one(list, "ember_gate", SiteKind.EMBER_GATE, Wonders.Ground.LAND, SiteSamples::emberGate);
        one(list, "clam_field", SiteKind.CLAM_FIELD, Wonders.Ground.SEABED, o -> SiteSamples.clamField(o.below(), true));
        one(list, "clam_field_cold", SiteKind.CLAM_FIELD, Wonders.Ground.SEABED, o -> SiteSamples.clamField(o.below(), false));
        one(list, "coral_palace", SiteKind.CORAL_PALACE, Wonders.Ground.SEABED, SiteSamples::coralPalace);
        one(list, "buried_abbey", SiteKind.BURIED_ABBEY, Wonders.Ground.ROCK, o -> SiteSamples.buriedAbbey(o, 30));
        one(list, "silent_cathedral", SiteKind.SILENT_CATHEDRAL, Wonders.Ground.ROCK, SiteSamples::silentCathedral);
        one(list, "trial_arena", SiteKind.TRIAL_ARENA, Wonders.Ground.ROCK, o -> SiteSamples.trialArena(o, 0x7121L));
        one(list, "robber_castle", SiteKind.ROBBER_CASTLE, Wonders.Ground.LAND, SiteSamples::robberCastle);
        one(list, "error_zone", SiteKind.ERROR_ZONE, Wonders.Ground.LAND, o -> SiteSamples.errorZone(o, 0));
        one(list, "sunken_temple", SiteKind.SUNKEN_TEMPLE, Wonders.Ground.SEABED, o -> SiteSamples.sunkenTemple(o, Direction.Axis.X, 1));
        one(list, "crypt", SiteKind.CRYPT, Wonders.Ground.ROCK, o -> SiteSamples.crypt(o, 30));
        one(list, "brood_grotto", SiteKind.BROOD_GROTTO, Wonders.Ground.ROCK, SiteSamples::broodGrotto);
        one(list, "dwarf_hall", SiteKind.DWARF_HALL, Wonders.Ground.ROCK, SiteSamples::dwarfHall);
        one(list, "troll_den", SiteKind.TROLL_DEN, Wonders.Ground.ROCK, SiteSamples::trollDen);
        one(list, "labyrinth", SiteKind.LABYRINTH, Wonders.Ground.LAND, SiteSamples::labyrinth);
        one(list, "deep_dungeon", SiteKind.DEEP_DUNGEON, Wonders.Ground.LAND, SiteSamples::deepDungeon);
        one(list, "pirate_ship", SiteKind.PIRATE_SHIP, Wonders.Ground.WATER, SiteSamples::pirateShip);
        one(list, "pirate_bay", SiteKind.PIRATE_BAY, Wonders.Ground.COAST, SiteSamples::pirateBay);
        one(list, "treasure_isle", SiteKind.TREASURE_ISLE, Wonders.Ground.WATER, SiteSamples::treasureIsle);
        one(list, "mirror", SiteKind.MIRROR, Wonders.Ground.LAND, SiteSamples::mirror);
        for (DungeonTheme theme : DungeonTheme.values()) {
            one(list, "dungeon_" + theme.name().toLowerCase(java.util.Locale.ROOT), SiteKind.DUNGEON, Wonders.Ground.LAND, o -> SiteSamples.dungeon(o, theme));
        }
        one(list, "trap_temple", SiteKind.TRAP_TEMPLE, Wonders.Ground.LAND, true, SiteSamples::trapTemple);
        for (int v = 0; v < 4; v++) {
            int variant = v;
            one(list, "dune_ruin_" + v, SiteKind.DUNE_RUIN, Wonders.Ground.LAND, true, o -> DuneRuin.piece(o, Rotation.NONE, 0xD0E1L + variant, variant, false));
        }
        one(list, "dig_site", SiteKind.DIG_SITE, Wonders.Ground.LAND, o -> DigSite.piece(o, Rotation.NONE, 0xD16L, 0));
        one(list, "expedition", SiteKind.EXPEDITION, Wonders.Ground.LAND, o -> ExpeditionCamp.piece(o, 0xE4L, 0, o, 0xE4L));
        one(list, "ghost_village", SiteKind.GHOST_VILLAGE, Wonders.Ground.LAND, o -> GhostVillage.piece(o, 0x6057L));
        one(list, "basilisk_well", SiteKind.BASILISK_WELL, Wonders.Ground.LAND, o -> BasiliskWell.piece(o, 0xBA5L));
        one(list, "graveyard", SiteKind.GRAVEYARD, Wonders.Ground.LAND, o -> Graveyard.piece(o, 0x62A5L));
        one(list, "cyclops_isle", SiteKind.CYCLOPS_ISLE, Wonders.Ground.WATER, o -> CyclopsIsle.piece(o, 0xC1C1L));
        one(list, "fortune_tent", SiteKind.FORTUNE_TENT, Wonders.Ground.LAND, o -> FortuneTent.piece(o, 0xF0A7L));
        one(list, "volcano", SiteKind.VOLCANO, Wonders.Ground.LAND, o -> Volcano.piece(o, 0x701CL));
        one(list, "dragon_crag", SiteKind.DRAGON_CRAG, Wonders.Ground.LAND, o -> DragonCrag.sample(o, io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed.FIRE, true, true));
        // die Unterwelt
        list.add(new Sample("ash_forge", SiteKind.ASH_FORGE, SiteKind.World.NETHER, Wonders.Ground.LAVA, false,
                o -> List.of(SiteSamples.ashForge(o), SiteSamples.ashForgeBridge(o, 14, false, 0, 0))));
        list.add(new Sample("hortfeste", SiteKind.HORTFESTE, SiteKind.World.NETHER, Wonders.Ground.LAND, false, o -> List.of(SiteSamples.hortfeste(o))));
        for (int v = 0; v < 4; v++) {
            int variant = v;
            list.add(new Sample("giant_bones_" + v, SiteKind.GIANT_BONES, SiteKind.World.NETHER, Wonders.Ground.LAND, false,
                    o -> List.of(SiteSamples.giantBones(o, variant, 0x5EED1L + variant))));
        }
        list.add(new Sample("lost_gate", SiteKind.LOST_GATE, SiteKind.World.NETHER, Wonders.Ground.LAND, false,
                o -> List.of(SiteSamples.lostGate(o, false, 0x6A7DL))));
        list.add(new Sample("flame_sanctuary", SiteKind.FLAME_SANCTUARY, SiteKind.World.NETHER, Wonders.Ground.LAVA, false,
                o -> List.of(SiteSamples.flameSanctum(o.above(8)), SiteSamples.flameSanctumBridge(o.above(8), 12, 0))));
        // das End
        list.add(new Sample("starwatch", SiteKind.STARWATCH, SiteKind.World.END, Wonders.Ground.AIR, false, o -> List.of(SiteSamples.starwatch(o, 0x57A2L))));
        list.add(new Sample("phase_sanctuary", SiteKind.PHASE_SANCTUARY, SiteKind.World.END, Wonders.Ground.AIR, false,
                o -> List.of(SiteSamples.phaseSanctum(o))));
        // die Bauwerke von 2.0
        for (Wonders.Wonder wonder : Wonders.all()) {
            list.add(new Sample(wonder.kind().id(), wonder.kind(), wonder.kind().world(), wonder.ground(), false, o -> List.of(wonder.sampler().sample(o))));
        }
        return list;
    }

    private static void one(List<Sample> list, String id, SiteKind kind, Wonders.Ground ground, Function<BlockPos, SitePiece> piece) {
        one(list, id, kind, ground, false, piece);
    }

    private static void one(List<Sample> list, String id, SiteKind kind, Wonders.Ground ground, boolean sand, Function<BlockPos, SitePiece> piece) {
        list.add(new Sample(id, kind, SiteKind.World.OVERWORLD, ground, sand, o -> List.of(piece.apply(o))));
    }

    private static void many(List<Sample> list, String id, SiteKind kind, Wonders.Ground ground, Function<BlockPos, List<SitePiece>> pieces) {
        list.add(new Sample(id, kind, SiteKind.World.OVERWORLD, ground, false, pieces));
    }

    /** Der Platz, den ein Musterstück braucht (samt Rand). */
    public static BoundingBox area(BlockPos origin, List<SitePiece> pieces) {
        BoundingBox box = pieces.getFirst().getBoundingBox();
        for (SitePiece piece : pieces) {
            box = BoundingBox.encapsulating(box, piece.getBoundingBox());
        }
        int reach = WonderGround.REACH;
        return new BoundingBox(Math.min(box.minX(), origin.getX() - reach) - 2, Math.min(box.minY(), origin.getY() - 34),
                Math.min(box.minZ(), origin.getZ() - reach) - 2, Math.max(box.maxX(), origin.getX() + reach) + 2,
                Math.max(box.maxY(), origin.getY() + 44), Math.max(box.maxZ(), origin.getZ() + reach) + 2);
    }

    /**
     * Baut ein Musterstück auf vorbereitetem Grund. {@code chunkwise}: Chunk für Chunk wie die Weltgenerierung, sonst in einem Zug.
     */
    public static List<SitePiece> build(ServerLevel level, Sample sample, BlockPos origin, boolean chunkwise) {
        return build(level, sample, origin, chunkwise, 0);
    }

    /** Wie oben; bei {@code hang} über 0 steht es auf hügeligem Land (höchstens so viele Blöcke auf und ab). */
    public static List<SitePiece> build(ServerLevel level, Sample sample, BlockPos origin, boolean chunkwise, int hang) {
        List<SitePiece> pieces = sample.pieces().apply(origin);
        BoundingBox area = area(origin, pieces);
        for (int cx = (area.minX() >> 4) - 1; cx <= (area.maxX() >> 4) + 1; cx++) {
            for (int cz = (area.minZ() >> 4) - 1; cz <= (area.maxZ() >> 4) + 1; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        WonderGround.prepare(level, sample.world(), sample.ground(), sample.sand(), hang, origin, area);
        if (!chunkwise) {
            for (SitePiece piece : pieces) {
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), area,
                        ChunkPos.containing(origin), origin);
            }
            return pieces;
        }
        for (int cx = area.minX() >> 4; cx <= area.maxX() >> 4; cx++) {
            for (int cz = area.minZ() >> 4; cz <= area.maxZ() >> 4; cz++) {
                ChunkPos chunk = new ChunkPos(cx, cz);
                BoundingBox box = new BoundingBox(chunk.getMinBlockX(), level.getMinY() + 1, chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY(),
                        chunk.getMaxBlockZ());
                for (SitePiece piece : pieces) {
                    if (piece.getBoundingBox().intersects(box)) {
                        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), box, chunk, origin);
                    }
                }
            }
        }
        return pieces;
    }
}
