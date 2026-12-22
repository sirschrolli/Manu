package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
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

    static net.minecraft.world.level.block.Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(id(BuiltInRegistries.BLOCK, name));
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
        Identifier own = KingdomsAtWar.id(tail(creature) + "_spawn_egg");
        return BuiltInRegistries.ITEM.containsKey(own) ? icon(own.toString()) : icon(fallback);
    }

    static Supplier<Component> name(EntityType<?> type) {
        return type::getDescription;
    }

    /** Der Name eines Gegenstands (nicht über einen Stapel: Bei der Datengenerierung haben Gegenstände noch keine Eigenschaften). */
    static Supplier<Component> name(Item item) {
        return () -> Component.translatable(item.getDescriptionId());
    }

    /** Der Name eines Orts, wie ihn auch der Befehl {@code /kaw} kennt. */
    static KawPlaces.Site site(String id) {
        KawPlaces.Site site = KawPlaces.site(id);
        if (site == null) {
            throw new IllegalArgumentException("Kein Ort: " + id);
        }
        return site;
    }

    /** „zombie“ – der Name ohne Namensraum für die Kennung. */
    static String tail(String name) {
        return name.substring(name.indexOf(':') + 1).toLowerCase(Locale.ROOT);
    }

    // =====================================================================================
    // Muster: ein Satz, viele Namen
    // =====================================================================================

    private static void spot(Group group, String creature, String icon, String pattern, Supplier<Component> place) {
        EntityType<?> type = entity(creature);
        group.add("seen_" + tail(creature), egg(creature, icon), AdvancementType.TASK, Words.pattern(pattern + ".title", name(type)),
                Words.pattern(pattern + ".description", place), new Goal.Seen(type));
    }

    /** Ein Wesen aus der Nähe sehen. */
    static void seen(Group group, String creature, Where where, String icon) {
        spot(group, creature, icon, "seen", where::text);
    }

    /** Jemandem begegnen: Leute beobachtet man nicht. */
    static void met(Group group, String person, Where where, String icon) {
        spot(group, person, icon, "met", where::text);
    }

    /** Einem Boss gegenüberstehen, der sich nicht an einen Ort binden lässt. */
    static void faced(Group group, String boss, Where where, String icon) {
        spot(group, boss, icon, "faced", where::text);
    }

    /** Einem Boss gegenüberstehen – an dem Ort, an dem er wartet. */
    static void faced(Group group, String boss, String site, String icon) {
        spot(group, boss, icon, "awaits", site(site)::name);
    }

    /** Zähmen mit etwas, das es mag. */
    static void tame(Group group, String creature, String treat) {
        EntityType<?> type = entity(creature);
        group.add("tame_" + tail(creature), egg(creature, treat), AdvancementType.TASK, Words.pattern("tame.title", name(type)),
                Words.pattern("tame.description", name(item(treat))), new Goal.Tame(type));
    }

    /** Zähmen wie ein Pferd: aufsteigen und oben bleiben. */
    static void breakIn(Group group, String creature, String icon) {
        EntityType<?> type = entity(creature);
        group.add("tame_" + tail(creature), egg(creature, icon), AdvancementType.TASK, Words.pattern("tame.title", name(type)),
                Words.pattern("tame.break_in"), new Goal.Tame(type));
    }

    static void breed(Group group, String creature, String treat) {
        EntityType<?> type = entity(creature);
        group.add("breed_" + tail(creature), egg(creature, treat), AdvancementType.TASK, Words.pattern("breed.title", name(type)),
                Words.pattern("breed.description", name(item(treat))), new Goal.Breed(type, item(treat)));
    }

    static void ride(Group group, String creature, String icon) {
        EntityType<?> type = entity(creature);
        group.add("ride_" + tail(creature), egg(creature, icon), AdvancementType.TASK, Words.pattern("ride.title", name(type)),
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

    /** Etwas besitzen; {@code how} nennt den Satz dazu („own.weapon“, „own.tool“ …). */
    static void owns(Group group, String how, String items) {
        for (String item : items.trim().split("\\s+")) {
            Item it = item(item);
            group.add("item_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("own.title", name(it)), Words.pattern("own." + how),
                    new Goal.Holds(List.of(it)));
        }
    }

    static void finds(Group group, Where where, String items) {
        for (String item : items.trim().split("\\s+")) {
            Item it = item(item);
            group.add("item_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("find.title", name(it)),
                    Words.pattern("find.description", (Supplier<Component>) where::text), new Goal.Holds(List.of(it)));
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
        group.add("suit_" + set, () -> icon, AdvancementType.GOAL, Words.of(en, de), Words.pattern("suit.description", name(icon)), new Goal.Wears(items));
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

    /** Pflanzen und Zutaten zum ersten Mal in Händen. */
    static void harvests(Group group, Where where, String items) {
        for (String item : items.trim().split("\\s+")) {
            Item it = item(item);
            group.add("harvest_" + tail(item), icon(item), AdvancementType.TASK, Words.pattern("harvest.title", name(it)),
                    Words.pattern("harvest.description", (Supplier<Component>) where::text), new Goal.Holds(List.of(it)));
        }
    }

    /** Etwas zum ersten Mal (die Zahl eins – mit einem Satz, der ohne Zahl auskommt). */
    static void once(Group group, String name, String icon, Meter meter, String en, String de, String enDesc, String deDesc) {
        group.task(name, icon(icon), new Goal.Reach(meter, 1), en, de, enDesc, deDesc);
    }

    /**
     * Eine Reihe von Zahlen, jede mit eigenem Namen: {@code rows} ist je Zeile „Zahl, englisch, deutsch“. In {@code icons} steht für jede
     * Stufe ein Symbol (mit Leerzeichen getrennt); sind es weniger, bleibt es beim letzten.
     */
    static void reach(Group group, String name, String icons, Meter meter, String en, String de, Object... rows) {
        int steps = rows.length / 3;
        String[] shown = icons.trim().split("\\s+");
        for (int i = 0; i < steps; i++) {
            long amount = ((Number) rows[3 * i]).longValue();
            String titleEn = (String) rows[3 * i + 1];
            String titleDe = (String) rows[3 * i + 2];
            AdvancementType frame = i == steps - 1 && steps > 2 ? AdvancementType.CHALLENGE : i >= steps / 2 && steps > 1 ? AdvancementType.GOAL
                    : AdvancementType.TASK;
            group.add(name + "_" + amount, icon(shown[Math.min(i, shown.length - 1)]), frame, new Goal.Reach(meter, amount), titleEn, titleDe, en.formatted(number(amount, false)),
                    de.formatted(number(amount, true)));
        }
    }

    /** 12500 → „12,500“ oder „12.500“. */
    static String number(long value, boolean german) {
        return String.format(german ? Locale.GERMANY : Locale.US, "%,d", value);
    }
}
