package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.inn.InnRegisterBlock;
import io.github.sirschrolli.kingdomsatwar.inn.RoomKeyItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Herberge (seit 3.2.6): das Gästebuch – wer daran ein Zimmer mietet, schläft in einem der Gästebetten ringsum und wacht ausgeruht
 * auf – und der Zimmerschlüssel. Die Regeln: {@link io.github.sirschrolli.kingdomsatwar.inn.Inn}.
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
}
