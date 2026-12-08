package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.temple.BoulderTrapBlock;
import io.github.sirschrolli.kingdomsatwar.temple.BrittleTileBlock;
import io.github.sirschrolli.kingdomsatwar.temple.DartWallBlock;
import io.github.sirschrolli.kingdomsatwar.temple.IdolBlock;
import io.github.sirschrolli.kingdomsatwar.temple.PendulumBlock;
import io.github.sirschrolli.kingdomsatwar.temple.PendulumBlockEntity;
import io.github.sirschrolli.kingdomsatwar.temple.RollingBoulderEntity;
import io.github.sirschrolli.kingdomsatwar.temple.SymbolStoneBlock;
import io.github.sirschrolli.kingdomsatwar.temple.TempleDoorBlock;
import io.github.sirschrolli.kingdomsatwar.temple.TrapPlateBlock;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Der Fallentempel (seit 3.3.0): die Fallen – Fallenplatte, Pfeilwand, Bröckelplatte, Felsenfalle mit dem rollenden Felsen und
 * Pendelbeil, alle auch zum Selberbauen –, dazu die Symbolsteine, das Tempeltor und das goldene Idol, die nur der Tempel kennt.
 */
public final class TempleGear {
    private TempleGear() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    private static BlockBehaviour.Properties sandstone(BlockBehaviour.Properties p, float hardness) {
        return p.mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(hardness)
                .sound(SoundType.STONE);
    }

    public static final DeferredBlock<TrapPlateBlock> TRAP_PLATE = ModBlocks.blockWithItem("trap_plate", TrapPlateBlock::new,
            p -> sandstone(p, 0.8f), ip -> ip.component(DataComponents.LORE, ModItems.lore("trap_plate", 2)), ModBlocks.BUILDING_TAB);

    public static final DeferredBlock<DartWallBlock> DART_WALL = ModBlocks.blockWithItem("dart_wall", DartWallBlock::new,
            p -> sandstone(p, 1.5f), ip -> ip.component(DataComponents.LORE, ModItems.lore("dart_wall", 2)), ModBlocks.BUILDING_TAB);

    public static final DeferredBlock<BrittleTileBlock> BRITTLE_TILE = ModBlocks.blockWithItem("brittle_tile", BrittleTileBlock::new,
            p -> sandstone(p, 0.5f).isValidSpawn((state, level, pos, type) -> false),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("brittle_tile", 2)), ModBlocks.BUILDING_TAB);

    public static final DeferredBlock<BoulderTrapBlock> BOULDER_TRAP = ModBlocks.blockWithItem("boulder_trap", BoulderTrapBlock::new,
            p -> sandstone(p, 2.0f), ip -> ip.component(DataComponents.LORE, ModItems.lore("boulder_trap", 2)), ModBlocks.BUILDING_TAB);

    public static final DeferredBlock<PendulumBlock> PENDULUM = ModBlocks.blockWithItem("pendulum", PendulumBlock::new,
            p -> sandstone(p, 2.0f).noOcclusion().pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("pendulum", 2)), ModBlocks.BUILDING_TAB);

    /** Symbolsteine: nur im Tempel (und für Baumeister im Kreativmodus); unzerstörbar, damit das Rätsel bleibt. */
    public static final DeferredBlock<SymbolStoneBlock> SYMBOL_STONE = ModBlocks.blockWithItem("symbol_stone", SymbolStoneBlock::new,
            p -> p.mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0f, 3_600_000.0f).noLootTable()
                    .sound(SoundType.STONE).pushReaction(PushReaction.IMMOVEABLE),
            UnaryOperator.identity(), ModBlocks.BUILDING_TAB);

    /** Das Tempeltor: nur im Tempel, kein Gegenstand; unzerstörbar. */
    public static final DeferredBlock<TempleDoorBlock> TEMPLE_DOOR = ModBlocks.BLOCKS.registerBlock("temple_door", TempleDoorBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0f, 3_600_000.0f)
                    .noLootTable().sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.IMMOVEABLE)
                    .isSuffocating((state, level, pos) -> TempleDoorBlock.solid(state))
                    .isViewBlocking((state, level, pos, box) -> TempleDoorBlock.solid(state))
                    .isValidSpawn((state, level, pos, type) -> false));

    public static final DeferredBlock<IdolBlock> GOLDEN_IDOL = ModBlocks.blockWithItem("golden_idol", IdolBlock::new,
            p -> p.mapColor(MapColor.GOLD).instrument(NoteBlockInstrument.BELL).strength(1.0f).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(state -> 4).pushReaction(PushReaction.POPPED),
            ip -> ip.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.LORE, ModItems.lore("golden_idol", 2)), ModBlocks.BUILDING_TAB);

    /**
     * Seit 3.3.3: Treibsand – fast wie Sand; wer hineintritt, sinkt ein (siehe {@link io.github.sirschrolli.kingdomsatwar.block.QuicksandBlock}).
     * Im Fallentempel und im Sandgrab; auch zum Selberbauen (mit der Schaufel abzubauen).
     */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.QuicksandBlock> QUICKSAND = ModBlocks.blockWithItem("quicksand",
            io.github.sirschrolli.kingdomsatwar.block.QuicksandBlock::new,
            p -> p.mapColor(MapColor.SAND).instrument(NoteBlockInstrument.SNARE).strength(0.6f).sound(SoundType.SAND)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos, box) -> true)
                    .isValidSpawn((state, level, pos, type) -> false),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("quicksand", 2)), ModBlocks.BUILDING_TAB);
    /**
     * Seit 3.3.7: Morast – der Treibsand der Sümpfe: dunkler, nasser Schlamm, über den langsam ein matter Glanz zieht und in dem hier und
     * da eine Blase aufsteigt; wer hineintritt, sinkt ein wie im Treibsand („… versank im Morast“). Im Sumpf, im Mangrovensumpf und im
     * Nebelmoor; mit der Schaufel abzubauen.
     */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.QuicksandBlock> QUAGMIRE = ModBlocks.blockWithItem("quagmire",
            p -> new io.github.sirschrolli.kingdomsatwar.block.QuicksandBlock(p, ModDamageTypes.QUAGMIRE),
            p -> p.mapColor(MapColor.TERRACOTTA_CYAN).instrument(NoteBlockInstrument.BASEDRUM).strength(0.6f).sound(SoundType.MUD)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos, box) -> true)
                    .isValidSpawn((state, level, pos, type) -> false),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("quagmire", 2)), ModBlocks.BUILDING_TAB);

    /**
     * Seit 3.3.8: Flugsand – der Sand der wandernden Dünen, die ein Sandsturm über eine Dünenruine weht und der nächste wieder
     * fortträgt. Wie Sand (gibt beim Abbauen Sand); kein eigener Gegenstand.
     */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.DriftSandBlock> DRIFT_SAND = ModBlocks.BLOCKS.registerBlock(
            "drift_sand", io.github.sirschrolli.kingdomsatwar.block.DriftSandBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.SNARE).strength(0.5f).sound(SoundType.SAND));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PendulumBlockEntity>> PENDULUM_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("pendulum", () -> new BlockEntityType<>(PendulumBlockEntity::new, PENDULUM.get()));

    /** Der rollende Felsen (knapp drei Blöcke im Durchmesser). */
    public static final DeferredHolder<EntityType<?>, EntityType<RollingBoulderEntity>> ROLLING_BOULDER =
            ModEntities.ENTITIES.registerEntityType("rolling_boulder", RollingBoulderEntity::new, MobCategory.MISC,
                    builder -> builder.sized(RollingBoulderEntity.SIZE, RollingBoulderEntity.SIZE).noLootTable().fireImmune()
                            .clientTrackingRange(10).updateInterval(1));
}
