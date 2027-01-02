package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Die Bücher der Tiefe (seit 3.2.5): vier Verzauberungen, die es nur in den Truhen der Dungeons gibt – kein Zaubertisch, kein Händler,
 * keine andere Beute.
 * <ul>
 *   <li><b>Fallengespür</b> (Stiefel, I–II): je Stufe ein Viertel weniger Schaden durch Fallen, und Stacheln bremsen nicht mehr.</li>
 *   <li><b>Spiegelschlag</b> (Klingen, I–III): manchmal schlägt kurz nach dem Treffer ein Spiegelbild der Klinge noch einmal zu (halber
 *   Schaden).</li>
 *   <li><b>Grabesruhe</b> (alles mit Haltbarkeit, I): der Gegenstand bleibt beim Tod bei seinem Träger – auch im Dungeon.</li>
 *   <li><b>Wächterbann</b> (Waffen, I–III): mehr Schaden gegen die Wächter und Endgegner der Dungeons und gegen andere Bosse.</li>
 * </ul>
 * Was sie bewirken, steht bei {@link SpoilsEvents}; hier stehen sie nur als Datapack-Einträge.
 */
public final class DungeonEnchantments {
    public static final ResourceKey<Enchantment> TRAP_SENSE = key("trap_sense");
    public static final ResourceKey<Enchantment> MIRROR_STRIKE = key("mirror_strike");
    public static final ResourceKey<Enchantment> GRAVE_REST = key("grave_rest");
    public static final ResourceKey<Enchantment> GUARDIAN_BANE = key("guardian_bane");

    /** Alle Bücher der Tiefe. */
    public static final List<ResourceKey<Enchantment>> ALL = List.of(TRAP_SENSE, MIRROR_STRIKE, GRAVE_REST, GUARDIAN_BANE);

    private DungeonEnchantments() {}

    private static ResourceKey<Enchantment> key(String id) {
        return ResourceKey.create(Registries.ENCHANTMENT, KingdomsAtWar.id(id));
    }

    /** Datengenerierung: die Verzauberungen als Datapack-Einträge (aufgerufen aus ModEnchantments.bootstrap). */
    public static void bootstrap(BootstrapContext<Enchantment> context) {
        HolderGetter<Item> items = context.lookup(Registries.ITEM);
        HolderGetter<Enchantment> enchantments = context.lookup(Registries.ENCHANTMENT);
        register(context, TRAP_SENSE, Enchantment.enchantment(Enchantment.definition(
                items.getOrThrow(ItemTags.FOOT_ARMOR_ENCHANTABLE), 2, 2, Enchantment.dynamicCost(15, 12), Enchantment.dynamicCost(45, 12), 4,
                EquipmentSlotGroup.FEET)));
        register(context, MIRROR_STRIKE, Enchantment.enchantment(Enchantment.definition(
                items.getOrThrow(ItemTags.SHARP_WEAPON_ENCHANTABLE), items.getOrThrow(ItemTags.MELEE_WEAPON_ENCHANTABLE),
                2, 3, Enchantment.dynamicCost(15, 12), Enchantment.dynamicCost(60, 12), 4, EquipmentSlotGroup.MAINHAND)));
        register(context, GRAVE_REST, Enchantment.enchantment(Enchantment.definition(
                        items.getOrThrow(ItemTags.DURABILITY_ENCHANTABLE), 1, 1, Enchantment.constantCost(25), Enchantment.constantCost(75), 8,
                        EquipmentSlotGroup.ANY))
                .exclusiveWith(HolderSet.direct(enchantments.getOrThrow(Enchantments.VANISHING_CURSE))));
        register(context, GUARDIAN_BANE, Enchantment.enchantment(Enchantment.definition(
                        items.getOrThrow(ItemTags.WEAPON_ENCHANTABLE), items.getOrThrow(ItemTags.MELEE_WEAPON_ENCHANTABLE),
                        2, 3, Enchantment.dynamicCost(10, 12), Enchantment.dynamicCost(50, 12), 4, EquipmentSlotGroup.MAINHAND))
                .exclusiveWith(enchantments.getOrThrow(EnchantmentTags.DAMAGE_EXCLUSIVE)));
    }

    private static void register(BootstrapContext<Enchantment> context, ResourceKey<Enchantment> key, Enchantment.Builder builder) {
        context.register(key, builder.build(key.identifier()));
    }
}
