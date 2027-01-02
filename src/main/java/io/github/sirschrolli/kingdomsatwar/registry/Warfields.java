package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.war.feud.BattleRelicBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleWreckBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.WarGraveBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.WarGraveBlockEntity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Was nach einer Feldschlacht zurückbleibt (seit 2.0, Teil 10): Fundstücke und Gräber. Beide gibt es nicht als Gegenstand. */
public final class Warfields {
    public static final DeferredBlock<BattleRelicBlock> BATTLE_RELIC = ModBlocks.BLOCKS.registerBlock("battle_relic", BattleRelicBlock::new,
            p -> p.mapColor(MapColor.METAL).noCollision().noOcclusion().strength(0.4f).sound(SoundType.CHAIN).pushReaction(PushReaction.POPPED).noLootTable());

    public static final DeferredBlock<BattleWreckBlock> BATTLE_WRECK = ModBlocks.BLOCKS.registerBlock("battle_wreck", BattleWreckBlock::new,
            p -> p.mapColor(MapColor.WOOD).noOcclusion().strength(1.2f, 2.0f).sound(SoundType.WOOD).pushReaction(PushReaction.IMMOVEABLE).lightLevel(BattleWreckBlock::glow).noLootTable());

    public static final DeferredBlock<WarGraveBlock> WAR_GRAVE = ModBlocks.BLOCKS.registerBlock("war_grave", WarGraveBlock::new,
            p -> p.mapColor(MapColor.STONE).noOcclusion().strength(2.5f, 6.0f).sound(SoundType.STONE).pushReaction(PushReaction.IMMOVEABLE).noLootTable());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WarGraveBlockEntity>> WAR_GRAVE_ENTITY = ModBlockEntities.BLOCK_ENTITIES.register("war_grave",
            () -> new BlockEntityType<>(WarGraveBlockEntity::new, WAR_GRAVE.get()));

    private Warfields() {}

    /** Lädt die Klasse, damit alles angemeldet wird. */
    public static void init() {}
}
