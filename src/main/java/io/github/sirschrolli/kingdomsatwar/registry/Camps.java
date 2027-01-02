package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlock;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlockEntity;
import io.github.sirschrolli.kingdomsatwar.camp.TentBlock;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Das Heerlager (seit 3.0.6): das {@link TentBlock Zelt}, die {@link FieldKitchenBlock Feldküche} mit ihrem Kessel, der Verband
 * (für den Feldscher und zum Verbinden der eigenen Soldaten) und der Feldeintopf; dazu die Merkpunkte, an denen die Soldaten Zelte
 * und Küchen finden.
 */
public final class Camps {
    private Camps() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, KingdomsAtWar.MODID);

    public static final DeferredBlock<TentBlock> TENT = ModBlocks.blockWithItem("tent", TentBlock::new,
            p -> p.mapColor(MapColor.WOOL).instrument(NoteBlockInstrument.GUITAR).strength(0.8f).sound(SoundType.WOOL).noOcclusion()
                    .ignitedByLava().pushReaction(PushReaction.POPPED),
            ip -> ip.stacksTo(1).component(DataComponents.LORE, ModItems.lore("tent", 2)), ModBlocks.KINGDOM_TAB);

    public static final DeferredBlock<FieldKitchenBlock> FIELD_KITCHEN = ModBlocks.blockWithItem("field_kitchen", FieldKitchenBlock::new,
            p -> p.mapColor(MapColor.METAL).instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f).sound(SoundType.WOOD).noOcclusion()
                    .lightLevel(state -> 13).pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("field_kitchen", 2)), ModBlocks.KINGDOM_TAB);

    /** Die Kriegstrommel (seit 2.0, Teil 10): macht den eigenen Soldaten Mut. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.war.WarDrumBlock> WAR_DRUM = ModBlocks.blockWithItem("war_drum", io.github.sirschrolli.kingdomsatwar.war.WarDrumBlock::new,
            p -> p.mapColor(MapColor.COLOR_RED).instrument(NoteBlockInstrument.BASS).strength(1.2f, 2.0f).sound(SoundType.WOOD).noOcclusion().ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("war_drum", 2)), ModBlocks.KINGDOM_TAB);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FieldKitchenBlockEntity>> FIELD_KITCHEN_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("field_kitchen",
                    () -> new BlockEntityType<>(FieldKitchenBlockEntity::new, FIELD_KITCHEN.get()));

    /** Ein Verband aus Wolle und Garn: Der Feldscher braucht ihn zur Ausbildung, und man verbindet damit die eigenen Soldaten. */
    public static final DeferredItem<Item> BANDAGE = add(ModItems.ITEMS.registerSimpleItem("bandage",
            p -> p.stacksTo(16).component(DataComponents.LORE, ModItems.lore("bandage", 2))));

    /** Feldeintopf: aus dem Kessel der Feldküche geschöpft – sättigt gut, die Schüssel bleibt. */
    public static final DeferredItem<Item> FIELD_STEW = add(ModItems.ITEMS.registerSimpleItem("field_stew",
            p -> p.food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.75f).build()).usingConvertsTo(Items.BOWL).stacksTo(1)
                    .component(DataComponents.LORE, ModItems.lore("field_stew", 1))));

    /** Das Kopfteil jedes Zelts: dort sucht ein Soldat seinen Schlafplatz. */
    public static final DeferredHolder<PoiType, PoiType> TENT_POI = POI_TYPES.register("tent", () -> new PoiType(
            states(TENT.get().getStateDefinition().getPossibleStates().stream().filter(state -> state.getValue(AbstractBedBlock.PART) == BedPart.HEAD)
                    .collect(Collectors.toSet())), 1, 1));

    /** Jede Feldküche. */
    public static final DeferredHolder<PoiType, PoiType> KITCHEN_POI = POI_TYPES.register("field_kitchen", () -> new PoiType(
            states(Set.copyOf(FIELD_KITCHEN.get().getStateDefinition().getPossibleStates())), 1, 1));

    private static Set<BlockState> states(Set<BlockState> states) {
        return Set.copyOf(states);
    }

    private static DeferredItem<Item> add(DeferredItem<Item> item) {
        ModItems.KINGDOM_TAB.add(item);
        return item;
    }
}
