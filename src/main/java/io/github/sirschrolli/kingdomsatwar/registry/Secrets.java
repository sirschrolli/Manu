package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.secret.LooseBookBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SconceBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretShelfBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretStepBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.StepStoneBlock;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Geheimgänge (seit 3.2.3): das Drehregal, die Geheimsteine im Mauerwerk, der Stufenstein (und die Stufe, die er aus der Wand schiebt)
 * und drei verborgene Schalter – Kerzenleuchter, Fackelhalter und das lockere Buch im Regal. Die Mechanik: {@link
 * io.github.sirschrolli.kingdomsatwar.block.secret.SecretMechanisms}.
 */
public final class Secrets {
    private Secrets() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // ---------------------------------------------------------------- Mechanismen

    /** Das Drehregal: zwei Blöcke hoch, sieht aus wie ein Bücherregal; nur ein Schalter (oder Redstone) dreht es zur Seite. */
    public static final DeferredBlock<SecretShelfBlock> SECRET_SHELF = shelf();

    /** Geheimsteine in vier Mauerwerken: aneinanderstoßende bilden eine Geheimtür. */
    public static final DeferredBlock<SecretStoneBlock> SECRET_STONE_BRICKS = stone("secret_stone_bricks", Blocks.STONE_BRICKS);
    public static final DeferredBlock<SecretStoneBlock> SECRET_MOSSY_STONE_BRICKS = stone("secret_mossy_stone_bricks", Blocks.MOSSY_STONE_BRICKS);
    public static final DeferredBlock<SecretStoneBlock> SECRET_DEEPSLATE_BRICKS = stone("secret_deepslate_bricks", Blocks.DEEPSLATE_BRICKS);
    public static final DeferredBlock<SecretStoneBlock> SECRET_BRICKS = stone("secret_bricks", Blocks.BRICKS);

    /** Die Geheimsteine in fester Reihenfolge (für Modelle, Tests und Vorführung). */
    public static final List<DeferredBlock<SecretStoneBlock>> SECRET_STONES = List.of(SECRET_STONE_BRICKS, SECRET_MOSSY_STONE_BRICKS,
            SECRET_DEEPSLATE_BRICKS, SECRET_BRICKS);

    /** Die Stufe, die ein Stufenstein aus der Wand schiebt (ohne Gegenstand, lässt nichts fallen). */
    public static final DeferredBlock<SecretStepBlock> SECRET_STEP = ModBlocks.BLOCKS.registerBlock("secret_step",
            p -> new SecretStepBlock(Blocks.STONE_BRICKS.defaultBlockState(), p),
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_STAIRS).noLootTable().pushReaction(PushReaction.IMMOVEABLE));

    /** Der Stufenstein: sieht aus wie ein Steinziegel und schiebt eine Stufe aus der Wand. */
    public static final DeferredBlock<StepStoneBlock> STEP_STONE = ModBlocks.blockWithItem("step_stone", p -> new StepStoneBlock(SECRET_STEP, p),
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICKS).pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("step_stone", 2)), ModBlocks.BUILDING_TAB);

    // ---------------------------------------------------------------- Schalter

    /** Der Kerzenleuchter: eine Kerze an einem eisernen Arm. */
    public static final DeferredBlock<SconceBlock> CANDLE_SCONCE = ModBlocks.blockWithItem("candle_sconce", p -> new SconceBlock(false, p),
            p -> sconce(p).lightLevel(state -> 12),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("secret_switch", 2)), ModBlocks.BUILDING_TAB);

    /** Der Fackelhalter: eine Fackel in einem eisernen Ring. */
    public static final DeferredBlock<SconceBlock> TORCH_SCONCE = ModBlocks.blockWithItem("torch_sconce", p -> new SconceBlock(true, p),
            p -> sconce(p).lightLevel(state -> 14),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("secret_switch", 2)), ModBlocks.BUILDING_TAB);

    /** Das Bücherregal mit dem lockeren Buch. */
    public static final DeferredBlock<LooseBookBlock> LOOSE_BOOK = ModBlocks.blockWithItem("loose_book", LooseBookBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.BOOKSHELF),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("secret_switch", 2)), ModBlocks.BUILDING_TAB);

    /** Die Schalter in fester Reihenfolge. */
    public static final List<DeferredBlock<? extends Block>> SWITCHES = List.of(CANDLE_SCONCE, TORCH_SCONCE, LOOSE_BOOK);

    private static DeferredBlock<SecretShelfBlock> shelf() {
        DeferredBlock<SecretShelfBlock> block = ModBlocks.BLOCKS.registerBlock("secret_shelf", SecretShelfBlock::new,
                p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(1.5f).ignitedByLava()
                        .pushReaction(PushReaction.IMMOVEABLE));
        // wie bei Türen: ein Gegenstand, der beim Setzen auch die obere Hälfte freiräumt
        ModItems.ITEMS.registerItem("secret_shelf", p -> new DoubleHighBlockItem(block.get(), p),
                p -> p.useBlockDescriptionPrefix().component(DataComponents.LORE, ModItems.lore("secret_shelf", 2)));
        ModBlocks.BUILDING_TAB.add(block);
        return block;
    }

    private static DeferredBlock<SecretStoneBlock> stone(String name, Block look) {
        return ModBlocks.blockWithItem(name, p -> new SecretStoneBlock(look, p),
                () -> BlockBehaviour.Properties.ofFullCopy(look).pushReaction(PushReaction.IMMOVEABLE),
                ip -> ip.component(DataComponents.LORE, ModItems.lore("secret_stone", 2)), ModBlocks.BUILDING_TAB);
    }

    private static BlockBehaviour.Properties sconce(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.LANTERN).noOcclusion().noCollision().pushReaction(PushReaction.POPPED);
    }
}
