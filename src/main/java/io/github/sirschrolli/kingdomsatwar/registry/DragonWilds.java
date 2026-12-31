package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.CoinPileBlock;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairBlock;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairBlockEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die wilden Drachen (seit 2.0): der Münzhaufen, auf dem sie schlafen, und der verborgene Kern unter ihrem Nest, der auf sie achtgibt
 * (siehe {@code entity/dragon/wild}).
 */
public final class DragonWilds {
    private DragonWilds() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Münzen klirren unter jedem Schritt. */
    private static final SoundType CLINK = new SoundType(0.7f, 1.55f, SoundEvents.CHAIN_BREAK, SoundEvents.CHAIN_STEP, SoundEvents.CHAIN_PLACE,
            SoundEvents.CHAIN_HIT, SoundEvents.CHAIN_FALL);

    /** Münzhaufen: Gold in bis zu acht Lagen, wie Schnee aufzuhäufen. */
    public static final DeferredBlock<CoinPileBlock> COIN_PILE = ModBlocks.blockWithItem("coin_pile", CoinPileBlock::new,
            p -> p.mapColor(MapColor.GOLD).strength(0.5f).sound(CLINK).noOcclusion().forceSolidOff().pushReaction(PushReaction.POPPED)
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isViewBlocking((state, level, pos, box) -> state.getValue(SnowLayerBlock.LAYERS) >= 8),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("coin_pile", 1)), ModBlocks.BUILDING_TAB);

    /** Der Kern unter dem Nest eines wilden Drachen (unzerstörbar, ohne Gegenstand). */
    public static final DeferredBlock<WildLairBlock> WILD_LAIR_CORE = ModBlocks.BLOCKS.registerBlock("wild_lair_core", WildLairBlock::new,
            p -> p.mapColor(MapColor.GOLD).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.DEEPSLATE));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WildLairBlockEntity>> WILD_LAIR = ModBlockEntities.BLOCK_ENTITIES.register(
            "wild_lair_core", () -> new BlockEntityType<>(WildLairBlockEntity::new, WILD_LAIR_CORE.get()));
}
