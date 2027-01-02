package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.RelicBlock;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Archaeologist;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Archäologie (seit 3.3.9): was man in den Ausgrabungen der alten Königreiche mit dem Pinsel freilegt – alte Münzen, Tontafeln mit
 * der Geschichte der alten Königreiche, die vier Bruchstücke der Krone der alten Könige (zusammengefügt: die Krone, zu tragen und
 * aufzustellen) und selten eine bemalte Statuette –, dazu der Archäologe, der an seiner Grabung Funde ankauft.
 */
public final class Archaeology {
    private Archaeology() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** So viele Tontafeln gibt es (jede erzählt ein Stück der Geschichte der alten Königreiche). */
    public static final int TABLETS = 6;

    /** Eine alte Münze: das Bild eines Königs, dessen Namen keiner mehr kennt. */
    public static final DeferredItem<Item> ANCIENT_COIN = add(ModItems.ITEMS.registerSimpleItem("ancient_coin",
            p -> p.rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("ancient_coin", 2))));

    /** Eine Tontafel: Welche Geschichte sie erzählt, steht in ihrem Namen und ihren Zeilen (aus der Beute, siehe die Archäologie-Tabellen). */
    public static final DeferredItem<Item> CLAY_TABLET = add(ModItems.ITEMS.registerSimpleItem("clay_tablet",
            p -> p.stacksTo(16).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("clay_tablet", 1))));

    /** Die vier Bruchstücke der Krone: Reif, Zacke, Edelstein, Lilie. */
    public static final DeferredItem<Item> CROWN_CIRCLET = fragment("crown_circlet");
    public static final DeferredItem<Item> CROWN_SPIKE = fragment("crown_spike");
    public static final DeferredItem<Item> CROWN_GEM = fragment("crown_gem");
    public static final DeferredItem<Item> CROWN_LILY = fragment("crown_lily");

    /** Alle vier Bruchstücke. */
    public static List<DeferredItem<Item>> fragments() {
        return List.of(CROWN_CIRCLET, CROWN_SPIKE, CROWN_GEM, CROWN_LILY);
    }

    private static DeferredItem<Item> fragment(String name) {
        return add(ModItems.ITEMS.registerSimpleItem(name, p -> p.stacksTo(16).rarity(Rarity.RARE)
                .component(DataComponents.LORE, ModItems.lore(name, 1))));
    }

    /**
     * Die Krone der alten Könige: aus den vier Bruchstücken zusammengefügt. Auf dem Kopf zu tragen (ein Schmuck, kein Helm) und als
     * Block aufzustellen.
     */
    public static final DeferredBlock<RelicBlock> ANCIENT_CROWN = ModBlocks.blockWithItem("ancient_crown",
            p -> new RelicBlock(Shapes.or(Block.column(10.5, 0.0, 3.0), Block.column(10.0, 3.0, 6.0), Block.column(2.0, 6.0, 8.5)), p),
            p -> p.mapColor(MapColor.GOLD).instrument(NoteBlockInstrument.BELL).strength(1.0f).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(PushReaction.POPPED),
            ip -> ip.stacksTo(1).rarity(Rarity.EPIC)
                    .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setEquipSound(SoundEvents.ARMOR_EQUIP_GOLD).build())
                    .component(DataComponents.LORE, ModItems.lore("ancient_crown", 2)),
            ModBlocks.KINGDOM_TAB);

    /** Eine bemalte Statuette aus Kalkstein: eine Königin der alten Zeit, die Arme vor der Brust gekreuzt. */
    public static final DeferredBlock<RelicBlock> STATUETTE = ModBlocks.blockWithItem("statuette",
            p -> new RelicBlock(Shapes.or(Block.column(8.0, 0.0, 2.0), Block.column(5.0, 2.0, 14.5)), p),
            p -> p.mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).strength(1.0f).sound(SoundType.STONE).noOcclusion()
                    .pushReaction(PushReaction.POPPED),
            ip -> ip.stacksTo(16).rarity(Rarity.RARE).component(DataComponents.LORE, ModItems.lore("statuette", 1)),
            ModBlocks.KINGDOM_TAB);

    /** Der Archäologe (seit 3.3.9): an seiner Grabung, kauft Funde an, verkauft Pinsel und Karten zu anderen Grabungen. */
    public static final DeferredHolder<EntityType<?>, EntityType<Archaeologist>> ARCHAEOLOGIST = ModEntities.ENTITIES.registerEntityType(
            "archaeologist", Archaeologist::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10));

    public static final DeferredItem<SpawnEggItem> ARCHAEOLOGIST_SPAWN_EGG = add(ModItems.ITEMS.registerItem("archaeologist_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(ARCHAEOLOGIST.get())));

    private static <T extends Item> DeferredItem<T> add(DeferredItem<T> item) {
        ModItems.KINGDOM_TAB.add(item);
        return item;
    }
}
