package io.github.sirschrolli.kingdomsatwar.court;

import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.holding.Holdings;
import io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Womit die Leute in die Audienz kommen (seit 2.0): jede Bitte mit zwei oder drei Antworten und dem, was daraus wird. Hier stehen nur die Zahlen; die Texte
 * ({@code court.kingdomsatwar.plea.<id>…}) stehen in {@code datagen/CourtLang}.
 */
public final class Pleas {
    /** Was eine Antwort außer Geld und Stimmung noch bewirkt. */
    enum Special {NONE, RECRUIT, DRILL, RUMOUR}

    /** Was am nächsten Tag davon kommt: mit {@code chance} das Gute, sonst das andere. */
    record Later(float chance, Fate good, Fate bad) {}

    /** Geld, Stimmung und vielleicht ein Geschenk. */
    record Fate(int coins, int mood, @Nullable Supplier<ItemStack> item) {
        static Fate of(int coins, int mood) {
            return new Fate(coins, mood, null);
        }

        static Fate of(int coins, int mood, Item item, int count) {
            return new Fate(coins, mood, () -> new ItemStack(item, count));
        }
    }

    /** Eine Antwort. {@code coins} unter null: Das kostet den Grafen etwas. */
    static final class Choice {
        final int coins;
        final int mood;
        int fame;
        @Nullable Supplier<ItemStack> item;
        Special special = Special.NONE;
        @Nullable Later later;

        Choice(int coins, int mood) {
            this.coins = coins;
            this.mood = mood;
        }

        Choice fame(int fame) {
            this.fame = fame;
            return this;
        }

        Choice gift(Item item, int count) {
            this.item = () -> new ItemStack(item, count);
            return this;
        }

        Choice also(Special special) {
            this.special = special;
            return this;
        }

        Choice later(float chance, Fate good, Fate bad) {
            this.later = new Later(chance, good, bad);
            return this;
        }

        Choice later(Fate fate) {
            return this.later(1.0f, fate, fate);
        }
    }

    /** Wer da kommt ({@code female} leer: mal so, mal so) und was er hören kann. */
    static final class Plea {
        final String id;
        final String trade;
        final @Nullable Boolean female;
        final List<Choice> choices = new ArrayList<>();
        /** Die Namen, die in seiner Bitte vorkommen ({@code null}: Gerade hat niemand diese Sorge). */
        Function<Scene, @Nullable List<Component>> names = scene -> List.of();

        Plea(String id, String trade, @Nullable Boolean female) {
            this.id = id;
            this.trade = trade;
            this.female = female;
        }

        /** Das kostet {@code coins}. */
        Plea pays(int coins, int mood) {
            return this.with(new Choice(-coins, mood));
        }

        /** Das bringt {@code coins} ein. */
        Plea earns(int coins, int mood) {
            return this.with(new Choice(coins, mood));
        }

        Plea says(int mood) {
            return this.with(new Choice(0, mood));
        }

        private Plea with(Choice choice) {
            this.choices.add(choice);
            return this;
        }

        private Choice last() {
            return this.choices.getLast();
        }

        Plea fame(int fame) {
            this.last().fame(fame);
            return this;
        }

        Plea gift(Item item, int count) {
            this.last().gift(item, count);
            return this;
        }

        Plea also(Special special) {
            this.last().also(special);
            return this;
        }

        Plea later(float chance, Fate good, Fate bad) {
            this.last().later(chance, good, bad);
            return this;
        }

        Plea later(Fate fate) {
            this.last().later(fate);
            return this;
        }

        Plea when(Function<Scene, @Nullable List<Component>> names) {
            this.names = names;
            return this;
        }
    }

    /** Wer auf dem Thron sitzt, und in welcher Siedlung (keine: auf einer eroberten Burg). */
    record Scene(ServerPlayer lord, @Nullable Town town) {
        ServerLevel level() {
            return this.lord.level();
        }
    }

    static final List<Plea> ALL = new ArrayList<>();

    /** Forderungen der Adelshäuser (seit 2.0): Sie stehen nicht bei den gewöhnlichen Bitten, {@link Nobles} schickt sie. */
    private static final List<Plea> NOBLE = new ArrayList<>();

    static Plea noble(String id) {
        Plea plea = new Plea(id, "steward_knight", null);
        NOBLE.add(plea);
        return plea;
    }

    private static Plea plea(String id, String trade, @Nullable Boolean female) {
        Plea plea = new Plea(id, trade, female);
        ALL.add(plea);
        return plea;
    }

    static {
        // ---------------------------------------------------------------- Alltag in der Siedlung
        plea("well", "peasant", true).pays(24, 5).pays(6, 2).earns(4, -1);
        plea("fence", "farmer", false).says(2).says(3).says(-4).gift(Items.BEETROOT, 12);
        plea("recruit", "peasant", false).pays(9, 1).also(Special.RECRUIT).says(1).says(1).gift(Items.PUMPKIN_PIE, 1);
        plea("wedding", "baker", true).pays(18, 6).pays(8, 3).says(-2);
        plea("veteran", "mercenary", false).pays(15, 4).pays(5, 2).also(Special.DRILL).says(-4);
        plea("wolves", "shepherd", false).pays(12, 4).gift(Items.LEATHER, 3).pays(4, 3).says(-3);
        plea("honey", "peasant", true).pays(2, 4).gift(Items.HONEY_BOTTLE, 3).says(1).gift(Items.HONEY_BOTTLE, 3).says(-3).gift(Items.HONEY_BOTTLE, 6);
        plea("drunk", "innkeeper", null).pays(16, 4).says(3).says(-1);
        plea("dragon", "farmer", null).pays(10, 4).says(-2).pays(3, 2);
        plea("harvest", "farmer", true).pays(22, 7).pays(9, 4).earns(6, -4);
        plea("bread", "baker", null).pays(18, 5).earns(5, -4).says(-1).fame(1);
        plea("school", "scribe", true).pays(25, 5).fame(1).pays(4, 3).says(-4);
        plea("fire", "mason", false).pays(20, 5).says(2).pays(2, 1);
        plea("pumpkin", "farmer", false).says(4).gift(Items.PUMPKIN, 1).pays(3, 5).says(2);
        plea("cat", "child", true).says(6).says(-3).pays(1, 3);
        // ---------------------------------------------------------------- seltsame Gäste
        plea("bard", "peddler", false).pays(6, 3).pays(3, 1).pays(5, 1);
        plea("inventor", "glassblower", false).pays(20, 1).later(0.5f, Fate.of(0, 2, Items.SPYGLASS, 1), Fate.of(0, 3)).pays(2, 2).says(0);
        plea("cousin", "wanderer", false).pays(8, 1).later(Fate.of(-6, 2)).says(2).says(2);
        plea("map", "dungeon_trader", false).pays(15, 0).later(0.5f, Fate.of(54, 1), Fate.of(0, 2, Items.LEATHER_BOOTS, 1)).says(1).says(0);
        plea("rats", "innkeeper", null).pays(14, 4).pays(6, 3).says(0).later(Fate.of(-5, -4));
        plea("road", "merchant", null).pays(10, 1).later(0.85f, Fate.of(28, 1), Fate.of(6, 0)).earns(10, -1).says(-1);
        plea("lost", "peasant", true).pays(6, 4).later(Fate.of(0, 2, Items.RED_MUSHROOM, 6)).says(5).fame(1).later(Fate.of(0, 2, Items.RED_MUSHROOM, 6)).says(-6);
        // ---------------------------------------------------------------- was gerade geschehen ist
        plea("taxes", "peasant", null).pays(10, 5).says(-3).pays(4, 2).gift(Items.EGG, 3)
                .when(scene -> scene.town() != null && Reign.rule(scene.level().getServer(), scene.town().id()).tax().mood() < 0 ? List.of() : null);
        plea("newcomers", "peasant", null).pays(3, 5).says(-1).pays(2, 3).gift(Items.BREAD, 6).when(Court::newcomers);
        plea("ghost", "scribe", false).pays(6, 3).earns(2, 2).pays(4, -1).when(scene -> {
            var castles = Holdings.by(scene.level(), scene.lord().getUUID());
            return castles.isEmpty() ? null : List.of(castles.getFirst().realm().shortName());
        });
        plea("widow", "peasant", true).pays(12, 5).fame(1).says(4).says(-7).when(scene -> {
            var fallen = FallenBook.of(scene.level().getServer(), scene.lord().getUUID());
            return fallen.isEmpty() ? null : List.of(fallen.get(scene.level().getRandom().nextInt(Math.min(6, fallen.size()))).name());
        });
        plea("secrets", "dungeon_trader", null).pays(12, 0).also(Special.RUMOUR).says(-2).says(1).fame(1).when(scene -> Court.foe(scene.level()) == null ? null : List.of());
    }

    private Pleas() {}

    static @Nullable Plea of(String id) {
        boolean noble = id.startsWith("noble_");
        if (noble) {
            Nobles.init();
        }
        for (Plea plea : noble ? NOBLE : ALL) {
            if (plea.id.equals(id)) {
                return plea;
            }
        }
        return null;
    }
}
