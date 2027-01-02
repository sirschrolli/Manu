package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.volcano.FreshAshBlock;
import io.github.sirschrolli.kingdomsatwar.volcano.LavaBombEntity;
import io.github.sirschrolli.kingdomsatwar.volcano.VolcanicAshItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Der Vulkanausbruch (seit 3.7.1): die frische Asche, die er über das Land streut (eine dünne Decke, aus der das Land danach blüht), die
 * Vulkanasche, die man von ihr aufsammelt (ein Dünger wie Knochenmehl), und die Lavabombe, die er aus dem Krater schleudert.
 */
public final class Volcanic {
    private Volcanic() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Frische Asche: eine dünne graue Decke nach einem Ausbruch – darunter wird das Land fruchtbar. */
    public static final DeferredBlock<FreshAshBlock> FRESH_ASH = ModBlocks.BLOCKS.registerBlock("fresh_ash", FreshAshBlock::new,
            () -> net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.1f)
                    .sound(SoundType.SAND).randomTicks().noOcclusion().pushReaction(PushReaction.POPPED).replaceable());

    /** Vulkanasche: fein und fruchtbar – ein Dünger wie Knochenmehl. */
    public static final DeferredItem<VolcanicAshItem> VOLCANIC_ASH = ModItems.ITEMS.registerItem("volcanic_ash", VolcanicAshItem::new,
            p -> p.component(DataComponents.LORE, ModItems.lore("volcanic_ash", 1)));

    /** Die Lavabombe: ein glühender Brocken, den der Vulkan in hohem Bogen aus dem Krater schleudert. */
    public static final DeferredHolder<EntityType<?>, EntityType<LavaBombEntity>> LAVA_BOMB = ModEntities.ENTITIES.registerEntityType(
            "lava_bomb", LavaBombEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.9f, 0.9f).noLootTable().clientTrackingRange(12).updateInterval(1).fireImmune());

    static {
        ModItems.FARMING_TAB.add(VOLCANIC_ASH);
    }
}
