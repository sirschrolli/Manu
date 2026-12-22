package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

/**
 * Handgriffe für die Tabellen des {@link Catalogue}. Namen stehen dort ohne Namensraum: Gemeint ist die Mod, und wenn sie nichts so
 * Benanntes hat, Minecraft. Was es nicht gibt, fällt sofort auf.
 */
final class Make {
    private Make() {}

    // =====================================================================================
    // Nachschlagen
    // =====================================================================================

    static Identifier id(Registry<?> registry, String name) {
        if (name.indexOf(':') >= 0) {
            Identifier id = Identifier.parse(name);
            if (!registry.containsKey(id)) {
                throw new IllegalArgumentException("Gibt es nicht: " + name + " in " + registry.key().identifier());
            }
            return id;
        }
        Identifier own = KingdomsAtWar.id(name);
        if (registry.containsKey(own)) {
            return own;
        }
        Identifier vanilla = Identifier.withDefaultNamespace(name);
        if (registry.containsKey(vanilla)) {
            return vanilla;
        }
        throw new IllegalArgumentException("Gibt es nicht: " + name + " in " + registry.key().identifier());
    }

    static EntityType<?> entity(String name) {
        return BuiltInRegistries.ENTITY_TYPE.getValue(id(BuiltInRegistries.ENTITY_TYPE, name));
    }

    static Item item(String name) {
        return BuiltInRegistries.ITEM.getValue(id(BuiltInRegistries.ITEM, name));
    }

    static List<Item> items(String names) {
        List<Item> items = new ArrayList<>();
        for (String name : names.trim().split("\\s+")) {
            items.add(item(name));
        }
        return List.copyOf(items);
    }

    static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(id(BuiltInRegistries.BLOCK, name));
    }

    static List<Block> blocks(String names) {
        List<Block> blocks = new ArrayList<>();
        for (String name : names.trim().split("\\s+")) {
            blocks.add(block(name));
        }
        return List.copyOf(blocks);
    }

    static List<EntityType<?>> entities(String names) {
        List<EntityType<?>> types = new ArrayList<>();
        for (String name : names.trim().split("\\s+")) {
            types.add(entity(name));
        }
        return List.copyOf(types);
    }

    /** Das Symbol: ein Gegenstand dieses Namens. */
    static Supplier<ItemLike> icon(String name) {
        Item item = item(name);
        return () -> item;
    }

    /** Das Symbol eines Wesens: sein Ei – oder was angegeben ist. */
    static Supplier<ItemLike> egg(String creature, String fallback) {
        Identifier own = KingdomsAtWar.id(creature.replace("minecraft:", "") + "_spawn_egg");
        return BuiltInRegistries.ITEM.containsKey(own) ? icon(own.toString()) : icon(fallback);
    }

    static Supplier<Component> name(EntityType<?> type) {
        return type::getDescription;
    }

    /** Der Name eines Gegenstands (nicht über einen Stapel: Bei der Datengenerierung haben Gegenstände noch keine Eigenschaften). */
    static Supplier<Component> name(Item item) {
        return () -> Component.translatable(item.getDescriptionId());
    }

    /** „zombie“ – der Name ohne Namensraum für die Kennung. */
    static String tail(String name) {
        return name.substring(name.indexOf(':') + 1).toLowerCase(Locale.ROOT);
    }

    // =====================================================================================
    // Muster: ein Satz, viele Namen
    // =====================================================================================

    static void seen(Group group, String creature, Where where, String icon) {
        EntityType<?> type = entity(creature);
        group.add("seen_" + tail(creature), egg(creature, icon), AdvancementType.TASK, Words.pattern("seen.title", name(type)),
                Words.pattern("seen.description", (Supplier<Component>) where::text), new Goal.Seen(type));
    }

    /** Einem Boss gegenüberstehen. */
    static void faced(Group group, String boss, Where where, String icon) {
        EntityType<?> type = entity(boss);
        group.add("seen_" + tail(boss), egg(boss, icon), AdvancementType.TASK, Words.pattern("faced.title", name(type)),
                Words.pattern("faced.description", (Supplier<Component>) where::text), new Goal.Seen(type));
    }

    static void tame(Group group, String creature, String icon) {
        EntityType<?> type = entity(creature);
        group.add("tame_" + tail(creature), icon(icon), AdvancementType.TASK, Words.pattern("tame.title", name(type)),
                Words.pattern("tame.description"), new Goal.Tame(type));
    }

    static void breed(Group group, String creature, String icon) {
        EntityType<?> type = entity(creature);
        group.add("breed_" + tail(creature), icon(icon), AdvancementType.TASK, Words.pattern("breed.title", name(type)),
                Words.pattern("breed.description", name(item(icon))), new Goal.Breed(type));
    }

    static void ride(Group group, String creature, String icon) {
        EntityType<?> type = entity(creature);
        group.add("ride_" + tail(creature), icon(icon), AdvancementType.TASK, Words.pattern("ride.title", name(type)),
                Words.pattern("ride.description"), new Goal.Ride(type));
    }

    static void kill(Group group, String creature, Where where, String icon) {
        EntityType<?> type = entity(creature);
        group.add("kill_" + tail(creature), egg(creature, icon), AdvancementType.TASK, Words.pattern("kill.title", name(type)),
                Words.pattern("kill.description", (Supplier<Component>) where::text), new Goal.Kills(List.of(type), 1));
    }

    /** Drei Stufen: 25, 100, 500 – oder weniger bei seltenen. */
    static void hunter(Group group, String creature, String icon, int first, int second, int third) {
        EntityType<?> type = entity(creature);
        int[] counts = {first, second, third};
        AdvancementType[] frames = {AdvancementType.TASK, AdvancementType.GOAL, AdvancementType.CHALLENGE};
        for (int i = 0; i < 3; i++) {
            group.add("hunter" + (i + 1) + "_" + tail(creature), egg(creature, icon), frames[i], Words.pattern("hunter" + (i + 1) + ".title", name(type)),
                    Words.pattern("hunter.description", counts[i]), new Goal.Kills(List.of(type), counts[i]));
        }
    }

    static void craft(Group group, String item) {
        Item it = item(item);
        group.add("item_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("craft.title", name(it)), Words.pattern("craft.description"),
                new Goal.Holds(List.of(it)));
    }

    static void crafts(Group group, String items) {
        for (String item : items.trim().split("\\s+")) {
            craft(group, item);
        }
    }

    static void find(Group group, String item, Where where) {
        Item it = item(item);
        group.add("item_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("find.title", name(it)),
                Words.pattern("find.description", (Supplier<Component>) where::text), new Goal.Holds(List.of(it)));
    }

    static void finds(Group group, Where where, String items) {
        for (String item : items.trim().split("\\s+")) {
            find(group, item, where);
        }
    }

    /** Die Beute eines bestimmten Wesens. */
    static void trophy(Group group, String item, String creature) {
        Item it = item(item);
        group.add("item_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("trophy.title", name(it)),
                Words.pattern("trophy.description", name(entity(creature))), new Goal.Holds(List.of(it)));
    }

    /** Eine ganze Rüstung tragen; {@code set} nennt den Schlüssel ihres Namens. */
    static void suit(Group group, String set, String pieces, String en, String de) {
        List<Item> items = items(pieces);
        Item icon = items.size() > 1 ? items.get(1) : items.getFirst();
        group.add("suit_" + set, () -> icon, AdvancementType.GOAL, Words.of(en, de), Words.pattern("suit.description"), new Goal.Wears(items));
    }

    static void eat(Group group, String item) {
        Item it = item(item);
        group.add("taste_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("eat.title", name(it)), Words.pattern("eat.description"),
                new Goal.Uses(it, 1));
    }

    static void drink(Group group, String item) {
        Item it = item(item);
        group.add("taste_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("drink.title", name(it)), Words.pattern("drink.description"),
                new Goal.Uses(it, 1));
    }

    /** Eine Pflanze oder Zutat zum ersten Mal in Händen. */
    static void harvest(Group group, String item, Where where) {
        Item it = item(item);
        group.add("harvest_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("harvest.title", name(it)),
                Words.pattern("harvest.description", (Supplier<Component>) where::text), new Goal.Holds(List.of(it)));
    }

    static void mine(Group group, String block, Where where) {
        Block it = block(block);
        group.add("mine_" + tail(block), icon(block), AdvancementType.TASK, Words.pattern("mine.title", (Supplier<Component>) it::getName),
                Words.pattern("mine.description", (Supplier<Component>) where::text), new Goal.Mines(List.of(it), 1));
    }

    /** Eine Reihe von Zahlen, jede mit eigenem Namen: {@code rows} ist je Zeile „Zahl, englisch, deutsch“. */
    static void reach(Group group, String name, String icon, Meter meter, String en, String de, Object... rows) {
        int steps = rows.length / 3;
        for (int i = 0; i < steps; i++) {
            long amount = ((Number) rows[3 * i]).longValue();
            String titleEn = (String) rows[3 * i + 1];
            String titleDe = (String) rows[3 * i + 2];
            AdvancementType frame = i == steps - 1 && steps > 2 ? AdvancementType.CHALLENGE : i >= steps / 2 && steps > 1 ? AdvancementType.GOAL
                    : AdvancementType.TASK;
            group.add(name + "_" + amount, icon(icon), frame, new Goal.Reach(meter, amount), titleEn, titleDe, en.formatted(number(amount, false)),
                    de.formatted(number(amount, true)));
        }
    }

    /** 12500 → „12,500“ oder „12.500“. */
    static String number(long value, boolean german) {
        return String.format(german ? Locale.GERMANY : Locale.US, "%,d", value);
    }
}
