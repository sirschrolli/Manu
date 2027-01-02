package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Dungeons (seit 3.2.5): der dunkle Schlund im Tor eines Dungeons, durch den man hineingezogen wird, und der helle Schlund im
 * Dungeon, der zurückführt. Beide lassen sich nicht abbauen; im Kreativmodus kann man einen eigenen Eingang setzen – dahinter entsteht
 * dann ein eigener Dungeon. Die Regeln: {@link io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds}.
 */
public final class Dungeons {
    private Dungeons() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Der Schlund eines Dungeons: wer hineintritt, wird in den Dungeon dahinter gezogen. */
    public static final DeferredBlock<DungeonGateBlock> DUNGEON_GATE = ModBlocks.blockWithItem("dungeon_gate",
            p -> new DungeonGateBlock(false, p),
            p -> p.mapColor(MapColor.COLOR_PURPLE).noCollision().noOcclusion().strength(-1.0f, 3600000.0f).noLootTable()
                    .lightLevel(state -> 11).sound(SoundType.GLASS).pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("dungeon_gate", 2)), ModItems.KINGDOM_TAB);

    /** Kartenzeichen (seit 3.2.9): im Register von Minecraft, angemeldet in {@link io.github.sirschrolli.kingdomsatwar.KingdomsAtWar}. */
    public static final net.neoforged.neoforge.registries.DeferredRegister<net.minecraft.world.level.saveddata.maps.MapDecorationType> MAP_DECORATIONS =
            net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.MAP_DECORATION_TYPE,
                    io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.MODID);

    /**
     * Der Eingang eines Dungeons auf den Karten des Dungeonhändlers (seit 3.2.9): ein steinerner Torbogen mit violettem Schlund
     * ({@code textures/map/decorations/dungeon_gate.png}); auch im Rahmen an der Wand zu sehen.
     */
    public static final DeferredHolder<net.minecraft.world.level.saveddata.maps.MapDecorationType, net.minecraft.world.level.saveddata.maps.MapDecorationType>
            GATE_MARK = MAP_DECORATIONS.register("dungeon_gate", () -> new net.minecraft.world.level.saveddata.maps.MapDecorationType(
                    io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("dungeon_gate"), true, false));

    /**
     * Beute aus einer Truhe des Dungeons: Wer im Dungeon stirbt, verliert sie ganz; wer ihn lebend verlässt, dem gehört sie (dann
     * verschwindet das Zeichen).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> DUNGEON_LOOT = ModDataComponents.COMPONENTS.registerComponentType(
            "dungeon_loot", builder -> builder.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC));

    /** Die Stachelfalle: eine Lochplatte im Boden, aus der im Takt Stacheln schnellen. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock> DUNGEON_SPIKES = ModBlocks.blockWithItem(
            "dungeon_spikes", io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock::new,
            p -> p.mapColor(MapColor.METAL).noOcclusion().strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.METAL)
                    .pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("dungeon_spikes", 1)), ModItems.KINGDOM_TAB);

    /** Der Pfeilschlitz: eine Fratze in der Mauer, aus deren Mund Pfeile schießen. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonDartTrapBlock> DUNGEON_DART_TRAP = ModBlocks.blockWithItem(
            "dungeon_dart_trap", io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonDartTrapBlock::new,
            p -> p.mapColor(MapColor.STONE).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.STONE).pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("dungeon_dart_trap", 1)), ModItems.KINGDOM_TAB);

    /** Die Düse: ein Gitter im Boden, aus dem Flammen, Frost, Dampf oder Giftdunst schießen. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonVentBlock> DUNGEON_VENT = ModBlocks.blockWithItem(
            "dungeon_vent", io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonVentBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("dungeon_vent", 1)), ModItems.KINGDOM_TAB);

    /**
     * Der Wiederbelebungsschrein (seit 3.3.0): einer je Ebene; wer lebt, holt hier die Gefährten zurück, die zusehen – dann erlischt er
     * ({@link io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock}).
     */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock> REVIVE_SHRINE = ModBlocks.blockWithItem(
            "revive_shrine", io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock::new,
            p -> p.mapColor(MapColor.DEEPSLATE).noOcclusion().strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.DEEPSLATE_BRICKS)
                    .lightLevel(state -> state.getValue(io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock.LIT) ? 10 : 2)
                    .pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("revive_shrine", 2)), ModItems.KINGDOM_TAB);

    /** Der Opferaltar (seit 3.3.1): ein Blut- oder Goldopfer, und der Altar gibt einen Segen – einmal. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.dungeon.SacrificeAltarBlock> SACRIFICE_ALTAR = ModBlocks.blockWithItem(
            "sacrifice_altar", io.github.sirschrolli.kingdomsatwar.block.dungeon.SacrificeAltarBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.DEEPSLATE_BRICKS)
                    .lightLevel(state -> state.getValue(io.github.sirschrolli.kingdomsatwar.block.dungeon.SacrificeAltarBlock.LIT) ? 5 : 0)
                    .pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("sacrifice_altar", 2)), ModItems.KINGDOM_TAB);

    /** Der Wunschbrunnen (seit 3.3.1): eine Münze hinein – und vielleicht erfüllt er einen Wunsch (dreimal). */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.block.dungeon.WishingWellBlock> WISHING_WELL = ModBlocks.blockWithItem(
            "wishing_well", io.github.sirschrolli.kingdomsatwar.block.dungeon.WishingWellBlock::new,
            p -> p.mapColor(MapColor.WATER).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(io.github.sirschrolli.kingdomsatwar.block.dungeon.WishingWellBlock.WISHES) > 0 ? 4 : 0)
                    .pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("wishing_well", 2)), ModItems.KINGDOM_TAB);

    /** Der Rückweg: der helle Schlund in der Ankunft und in der Schatzkammer eines Dungeons. */
    public static final DeferredBlock<DungeonGateBlock> DUNGEON_EXIT = ModBlocks.blockWithItem("dungeon_exit",
            p -> new DungeonGateBlock(true, p),
            p -> p.mapColor(MapColor.GOLD).noCollision().noOcclusion().strength(-1.0f, 3600000.0f).noLootTable()
                    .lightLevel(state -> 14).sound(SoundType.GLASS).pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("dungeon_exit", 1)), ModItems.KINGDOM_TAB);
}
