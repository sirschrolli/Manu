package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.inn.InnRegisterBlock;
import io.github.sirschrolli.kingdomsatwar.inn.RoomKeyItem;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Herberge (seit 3.2.6): das Gästebuch – wer daran ein Zimmer mietet, schläft in einem der Gästebetten ringsum und wacht ausgeruht
 * auf – und der Zimmerschlüssel. Die Regeln: {@link io.github.sirschrolli.kingdomsatwar.inn.Inn}. Seit 3.2.12 kehren abends Reisende ein
 * ({@link TravelerEntity}, ihr Kommen: {@link io.github.sirschrolli.kingdomsatwar.inn.Travelers}); damit sie die Gästebücher finden, ist
 * jedes ein Merkpunkt ({@link #INN_POI}).
 */
public final class Inns {
    private Inns() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Das Gästebuch: ein Pult aus Eiche mit dem aufgeschlagenen Buch der Gäste, Tintenfass und Feder und einer kleinen Messingglocke. */
    public static final DeferredBlock<InnRegisterBlock> INN_REGISTER = ModBlocks.blockWithItem("inn_register", InnRegisterBlock::new,
            p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f).sound(SoundType.WOOD).noOcclusion()
                    .ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("inn_register", 2)), ModItems.KINGDOM_TAB);

    /** Der Zimmerschlüssel: ein Messingschlüssel an einem Holzanhänger mit der Nummer des Zimmers – er gilt bis zum Morgen. */
    public static final DeferredItem<RoomKeyItem> ROOM_KEY = ModItems.ITEMS.registerItem("room_key", RoomKeyItem::new,
            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Jedes Gästebuch ist ein Merkpunkt (wie die Zelte, im selben Register): So finden die Reisenden abends die Herbergen ringsum. */
    public static final DeferredHolder<PoiType, PoiType> INN_POI = Camps.POI_TYPES.register("inn_register", () -> new PoiType(
            Set.copyOf(INN_REGISTER.get().getStateDefinition().getPossibleStates()), 1, 1));

    /** Ein Reisender (seit 3.2.12): Pilger, Kaufmann oder Söldner, der abends in einer Herberge einkehrt. */
    public static final DeferredHolder<EntityType<?>, EntityType<TravelerEntity>> TRAVELER = ModEntities.ENTITIES.registerEntityType("traveler",
            TravelerEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).ridingOffset(-0.7f)
                    .clientTrackingRange(10));

    public static final DeferredItem<SpawnEggItem> TRAVELER_SPAWN_EGG = ModItems.ITEMS.registerItem("traveler_spawn_egg", SpawnEggItem::new,
            p -> p.spawnEgg(TRAVELER.get()));

    static {
        ModItems.KINGDOM_TAB.add(TRAVELER_SPAWN_EGG);
    }
}
