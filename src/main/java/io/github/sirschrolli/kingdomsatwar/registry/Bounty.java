package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.bounty.CaptainRingItem;
import io.github.sirschrolli.kingdomsatwar.bounty.Wanted;
import io.github.sirschrolli.kingdomsatwar.bounty.WantedBoardBlock;
import io.github.sirschrolli.kingdomsatwar.bounty.WantedPosterItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Gesuchte Banditen (seit 2.3.2): die {@link WantedBoardBlock Steckbrieftafel}, der {@link WantedPosterItem Steckbrief}, der Hauptmann
 * einer Bande und sein {@link CaptainRingItem Siegelring}.
 */
public final class Bounty {
    private Bounty() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Was auf einem Steckbrief steht (und im Ring des Hauptmanns). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Wanted>> WANTED = ModDataComponents.COMPONENTS.registerComponentType(
            "wanted", builder -> builder.persistent(Wanted.CODEC).networkSynchronized(Wanted.STREAM_CODEC));

    public static final DeferredBlock<WantedBoardBlock> WANTED_BOARD = ModBlocks.blockWithItem("wanted_board", WantedBoardBlock::new,
            () -> net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD)
                    .noOcclusion().ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("wanted_board", 2)), ModItems.KINGDOM_TAB);
    public static final DeferredItem<WantedPosterItem> WANTED_POSTER = ModItems.ITEMS.registerItem("wanted_poster", WantedPosterItem::new,
            () -> new Item.Properties().stacksTo(1));
    public static final DeferredItem<CaptainRingItem> CAPTAIN_RING = ModItems.ITEMS.registerItem("captain_ring", CaptainRingItem::new,
            () -> new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, EntityType<BanditCaptain>> BANDIT_CAPTAIN =
            ModEntities.ENTITIES.registerEntityType("bandit_captain", BanditCaptain::new, MobCategory.MONSTER,
                    builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10));
}
