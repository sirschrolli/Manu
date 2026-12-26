package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.fortune.CrystalBallBlock;
import io.github.sirschrolli.kingdomsatwar.fortune.FortuneTellerEntity;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCard;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCardItem;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Wahrsagerin (seit 3.6.1): sie selbst ({@link FortuneTellerEntity}), ihr Spawn-Ei, die zwölf {@link TarotCardItem Tarotkarten}
 * (Andenken an eine Lesung) und die {@link CrystalBallBlock Kristallkugel}.
 */
public final class Fortune {
    private Fortune() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Die Wahrsagerin: so groß wie ein Mensch; sie verlässt ihr Zelt nicht. */
    public static final DeferredHolder<EntityType<?>, EntityType<FortuneTellerEntity>> FORTUNE_TELLER = ModEntities.ENTITIES.registerEntityType(
            "fortune_teller", FortuneTellerEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).noLootTable().fireImmune().clientTrackingRange(10));

    public static final DeferredItem<SpawnEggItem> FORTUNE_TELLER_SPAWN_EGG = ModItems.ITEMS.registerItem("fortune_teller_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(FORTUNE_TELLER.get()));

    /** Die Kristallkugel: Glas auf einem goldenen Fuß, darin glimmt Nebel. */
    public static final DeferredBlock<CrystalBallBlock> CRYSTAL_BALL = ModBlocks.blockWithItem("crystal_ball", CrystalBallBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(0.6f).sound(SoundType.AMETHYST).noOcclusion().lightLevel(s -> 10)
                    .isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false),
            ip -> ip.rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("crystal_ball", 2)), ModItems.EQUIPMENT_TAB);

    private static final Map<TarotCard, DeferredItem<TarotCardItem>> CARDS_MUTABLE = new EnumMap<>(TarotCard.class);
    /** Die zwölf Karten. */
    public static final Map<TarotCard, DeferredItem<TarotCardItem>> CARDS = Collections.unmodifiableMap(CARDS_MUTABLE);

    static {
        ModItems.DRAGON_TAB.add(FORTUNE_TELLER_SPAWN_EGG);
        for (TarotCard card : TarotCard.values()) {
            DeferredItem<TarotCardItem> item = ModItems.ITEMS.registerItem("tarot_" + card.id(), p -> new TarotCardItem(card, p),
                    () -> new Item.Properties().stacksTo(16).rarity(card.blessing() ? Rarity.UNCOMMON : Rarity.COMMON));
            ModItems.EQUIPMENT_TAB.add(item);
            CARDS_MUTABLE.put(card, item);
        }
    }

    public static DeferredItem<TarotCardItem> card(TarotCard card) {
        return CARDS.get(card);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(FORTUNE_TELLER.get(), FortuneTellerEntity.createAttributes().build());
    }
}
