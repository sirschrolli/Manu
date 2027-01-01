package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Ein eigenes Bauwerk der Oberwelt ({@link SiteKind}). Wo es Platz findet und wie es sich zusammensetzt, plant die
 * jeweilige Art aus dem Gelände; gebaut wird es von {@link SitePiece}.
 */
public class SiteStructure extends Structure {
    public static final MapCodec<SiteStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            SiteKind.CODEC.fieldOf("kind").forGetter(s -> s.kind)
    ).apply(instance, SiteStructure::new));

    private final SiteKind kind;

    public SiteStructure(Structure.StructureSettings settings, SiteKind kind) {
        super(settings);
        this.kind = kind;
    }

    public SiteKind kind() {
        return this.kind;
    }

    /**
     * Erst das Biom, dann das Gelände (seit 1.0 Beta 17.2): Das Gelände ringsum zu berechnen, dauert je Platz bis zu 100 Millisekunden, das Biom
     * einer Säule einen Bruchteil davon – und an den meisten Plätzen passt schon das Biom nicht. Die Säule ist genau die, in der die Mitte des
     * Bauwerks läge; das Ergebnis bleibt also dasselbe, nur suchen Karten, {@code /locate} und der Abstandswächter viel schneller. Wer seinen
     * Platz erst rund um den Chunk sucht, wird hier nicht vorab geprüft.
     */
    private boolean mayStand(Structure.GenerationContext context) {
        return switch (this.kind) {
            case ASH_FORGE, HORTFESTE, FLAME_SANCTUARY, GIANT_BONES, LOST_GATE, SKY_STAIRS, VOID_ANGLER, VOID_BEACON -> true;
            case TIDE_SHRINE -> context.couldValidBiomeExistInTerrainColumn(context.chunkPos().getBlockX(TideShrine.CENTER),
                    context.chunkPos().getBlockZ(TideShrine.CENTER));
            // im Urmeer liegen seit 2.0 Biome übereinander: An der Oberfläche ist Hochsee, das Wrack liegt im Graben darunter
            case GALLEON, DIVING_BELL, RESEARCH_DOME -> context.couldValidBiomeExistInTerrainColumn(context.chunkPos().getMiddleBlockX(),
                    context.chunkPos().getMiddleBlockZ());
            default -> context.couldValidBiomeExistOnTopOfChunkCenter();
        };
    }

    @Override
    protected Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        if (!this.mayStand(context)) {
            return Optional.empty();
        }
        SiteTerrain terrain = new SiteTerrain(context);
        long seed = context.random().nextLong();
        return switch (this.kind) {
            case FALLEN_STAR -> FallenStar.plan(context, terrain, seed);
            case AQUEDUCT -> Aqueduct.plan(context, terrain, seed);
            case TIDE_SHRINE -> TideShrine.plan(context, terrain, seed);
            case SEA_DRAGON -> SeaDragon.plan(context, terrain, seed);
            case CARAVANSERAI -> Caravanserai.plan(context, terrain, seed);
            case SERPENT_TEMPLE -> SerpentTemple.plan(context, terrain, seed);
            case WITCH_TREE -> WitchTree.plan(context, terrain, seed);
            case FROST_GROTTO -> FrostGrotto.plan(context, terrain, seed);
            case BANDIT_CAMP -> BanditCamp.plan(context, terrain, seed);
            case CHARCOAL_CAMP -> CharcoalCamp.plan(context, terrain, seed);
            case EMBER_GATE -> EmberGate.plan(context, terrain, seed);
            case CLAM_FIELD -> ClamField.plan(context, terrain, seed);
            case CORAL_PALACE -> CoralPalace.plan(context, terrain, seed);
            case BURIED_ABBEY -> BuriedAbbey.plan(context, terrain, seed);
            case SILENT_CATHEDRAL -> SilentCathedral.plan(context, terrain, seed);
            case TRIAL_ARENA -> TrialArena.plan(context, terrain, seed);
            case ROBBER_CASTLE -> RobberCastle.plan(context, terrain, seed);
            case ASH_FORGE -> AshForge.plan(context, terrain, seed);
            case HORTFESTE -> Hortfeste.plan(context, terrain, seed);
            case GIANT_BONES -> GiantBones.plan(context, terrain, seed);
            case LOST_GATE -> LostGate.plan(context, terrain, seed);
            case STARWATCH -> Starwatch.plan(context, terrain, seed);
            case ERROR_ZONE -> ErrorZone.plan(context, terrain, seed);
            case SUNKEN_TEMPLE -> SunkenTemple.plan(context, terrain, seed);
            case FLAME_SANCTUARY -> FlameSanctum.plan(context, terrain, seed);
            case PHASE_SANCTUARY -> PhaseSanctum.plan(context, terrain, seed);
            case CRYPT -> Crypt.plan(context, terrain, seed);
            case BROOD_GROTTO -> BroodGrotto.plan(context, terrain, seed);
            case DWARF_HALL -> DwarfHall.plan(context, terrain, seed);
            case TROLL_DEN -> TrollDen.plan(context, terrain, seed);
            case LABYRINTH -> Labyrinth.plan(context, terrain, seed);
            case DEEP_DUNGEON -> DeepDungeon.plan(context, terrain, seed);
            case PIRATE_SHIP -> PirateShip.plan(context, terrain, seed);
            case PIRATE_BAY -> PirateBay.plan(context, terrain, seed);
            case TREASURE_ISLE -> TreasureIsle.plan(context, terrain, seed);
            case MIRROR -> MirrorSite.plan(context, terrain, seed);
            case DUNGEON -> DungeonSite.plan(context, terrain, seed);
            case TRAP_TEMPLE -> TrapTemple.plan(context, terrain, seed);
            case DUNE_RUIN -> DuneRuin.plan(context, terrain, seed);
            case DIG_SITE -> DigSite.plan(context, terrain, seed);
            case EXPEDITION -> ExpeditionCamp.plan(context, terrain, seed);
            case GHOST_VILLAGE -> GhostVillage.plan(context, terrain, seed);
            case BASILISK_WELL -> BasiliskWell.plan(context, terrain, seed);
            case GRAVEYARD -> Graveyard.plan(context, terrain, seed);
            case CYCLOPS_ISLE -> CyclopsIsle.plan(context, terrain, seed);
            case FORTUNE_TENT -> FortuneTent.plan(context, terrain, seed);
            case VOLCANO -> Volcano.plan(context, terrain, seed);
            case DRAGON_CRAG -> DragonCrag.plan(context, terrain, seed);
            default -> Wonders.plan(this.kind, context, terrain, seed);
        };
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.SITE.get();
    }
}
