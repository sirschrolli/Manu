package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.Backpacks;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.predicates.LocationPredicate;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.triggers.ChangeDimensionTrigger;
import net.minecraft.advancements.triggers.ConsumeItemTrigger;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.FishingRodHookedTrigger;
import net.minecraft.advancements.triggers.ImpossibleTrigger;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.triggers.KilledTrigger;
import net.minecraft.advancements.triggers.PlayerTrigger;
import net.minecraft.advancements.triggers.StartRidingTrigger;
import net.minecraft.advancements.triggers.TameAnimalTrigger;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.advancements.AdvancementSubProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * Die Fortschritte der Mod (seit 2.0) – die von Minecraft gibt es nicht mehr ({@link #removeVanilla}; ihre Wesen sind ja
 * ohnehin durch eigene ersetzt, „Töte einen Zombie“ hätte nie geklappt). Sechs Reiter:
 * <ul>
 *   <li><b>Königreiche</b> – Münzen, Dörfer, Banditen, Burgen, Belagerung, Aufträge, Rucksack und Schmuck;</li>
 *   <li><b>Drachen</b> – die Eier der sechs Elemente, Schlüpflinge, Reiten, Rüstung und die Elementardrachen;</li>
 *   <li><b>Heldenweg</b> – Kristalle, der Talentbaum (seit 3.8.0 statt der Ränge und Titel) und (versteckt) das Leben als Vampir;</li>
 *   <li><b>Welten</b> – Nether, End und die eigenen Welten, die neuen Biome des Endes;</li>
 *   <li><b>Bezwinger</b> – Mini-Bosse, die Magier der Elemente und die großen Gegner bis zum Schöpfer;</li>
 *   <li><b>Abenteuer</b> – Wunder und Ruinen, Kreaturen der Nacht, Küche, Taverne, Angeln, Wegsteine und Begleiter.</li>
 * </ul>
 * Alle stehen in einer Liste ({@link #DEFS}): Die Datengenerierung baut daraus die Fortschritte, die Übersetzungen kommen aus
 * derselben Liste ({@link #lang}). Was das Spiel selbst vergibt (Ränge, Titel, Vampir, Aufträge), hat eine unmögliche
 * Bedingung und wird von {@link io.github.sirschrolli.kingdomsatwar.advancement.Achievements} verliehen.
 */
final class ModAdvancements extends AdvancementSubProvider {
    /** Ein Fortschritt: Kennung (Reiter/Name), Eltern, Symbol, Art, Texte und Bedingungen (alle – oder eine, wenn {@code any}). */
    record Def(String id, @Nullable String parent, Supplier<? extends ItemLike> icon, AdvancementType type, boolean hidden, String en,
            String de, String enDesc, String deDesc, Map<String, Function<ModAdvancements, Criterion<?>>> criteria, boolean any,
            @Nullable String background) {
        String key() {
            return "advancements.kingdomsatwar." + this.id.replace('/', '.');
        }
    }

    static final List<Def> DEFS = new ArrayList<>();

    /** Die neuen Biome des Endes (für „Ferne Ufer“). */
    static final List<String> END_BIOMES = List.of("ender_forest", "pearl_grove", "chorus_thicket", "star_quartz_rifts", "ender_mushroom_woods");

    private final HolderGetter<Item> items;
    private final HolderGetter<EntityType<?>> entities;
    private final HolderGetter<Structure> structures;
    private final HolderGetter<Biome> biomes;

    ModAdvancements(BootstrapContext<Advancement> output) {
        super(output);
        this.items = output.lookup(Registries.ITEM);
        this.entities = output.lookup(Registries.ENTITY_TYPE);
        this.structures = output.lookup(Registries.STRUCTURE);
        this.biomes = output.lookup(Registries.BIOME);
    }

    @Override
    public void generate() {
        Map<String, AdvancementHolder> made = new HashMap<>();
        for (Def def : DEFS) {
            Advancement.Builder builder = Advancement.Builder.advancement();
            ItemStackTemplate icon = new ItemStackTemplate(def.icon().get().asItem());
            Component title = Component.translatable(def.key() + ".title");
            Component description = Component.translatable(def.key() + ".description");
            if (def.parent() == null) {
                builder.rootDisplay(icon, title, description, KingdomsAtWar.id("gui/advancements/backgrounds/" + def.background()), def.type(),
                        false, false, false);
            } else {
                AdvancementHolder parent = made.get(def.parent());
                if (parent == null) {
                    throw new IllegalStateException("Fortschritt " + def.id() + ": Eltern " + def.parent() + " fehlen (oder stehen später)");
                }
                builder.parent(parent).display(icon, title, description, def.type(), true, !def.hidden() || def.type() != AdvancementType.TASK,
                        def.hidden());
            }
            for (Map.Entry<String, Function<ModAdvancements, Criterion<?>>> criterion : def.criteria().entrySet()) {
                builder.addCriterion(criterion.getKey(), criterion.getValue().apply(this));
            }
            if (def.any()) {
                builder.requirements(AdvancementRequirements.Strategy.OR);
            }
            made.put(def.id(), builder.save(this.output, KingdomsAtWar.MODID + ":" + def.id()));
        }
        MoreAdvancements.generate(this, this.output);
    }

    /** Die Übersetzungen aller Fortschritte. */
    static void lang(HeroLang.Text text) {
        for (Def def : DEFS) {
            text.add(def.key() + ".title", def.en(), def.de());
            text.add(def.key() + ".description", def.enDesc(), def.deDesc());
        }
        MoreAdvancements.lang(text);
    }

    // =====================================================================================
    // Bedingungen
    // =====================================================================================

    Criterion<?> kill(EntityType<?> type) {
        return KilledTrigger.TriggerInstance.playerKilledEntity(EntityPredicate.Builder.entity().of(this.entities, type));
    }

    Criterion<?> has(ItemLike... items) {
        return InventoryChangeTrigger.TriggerInstance.hasItems(items);
    }

    Criterion<?> enter(ResourceKey<Level> dimension) {
        return ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(dimension);
    }

    Criterion<?> visit(String structure) {
        return PlayerTrigger.TriggerInstance.located(LocationPredicate.Builder.inStructure(
                this.structures.getOrThrow(ResourceKey.create(Registries.STRUCTURE, KingdomsAtWar.id(structure)))));
    }

    Criterion<?> biome(ResourceKey<Biome> biome) {
        return PlayerTrigger.TriggerInstance.located(LocationPredicate.Builder.inBiome(this.biomes.getOrThrow(biome)));
    }

    Criterion<?> eat(ItemLike item) {
        return ConsumeItemTrigger.TriggerInstance.usedItem(this.items, item);
    }

    Criterion<?> tamed(EntityType<?> type) {
        return TameAnimalTrigger.TriggerInstance.tamedAnimal(EntityPredicate.Builder.entity().of(this.entities, type));
    }

    /** Die Eltern zählen, nicht das Junge: Schildkröten und Frösche legen Eier. */
    Criterion<?> bred(EntityType<?> type) {
        return net.minecraft.advancements.triggers.BredAnimalsTrigger.TriggerInstance.bredAnimals(
                java.util.Optional.of(EntityPredicate.Builder.entity().of(this.entities, type).build()), java.util.Optional.empty(), java.util.Optional.empty());
    }

    Criterion<?> rides(EntityType<?> type) {
        return StartRidingTrigger.TriggerInstance.playerStartsRiding(EntityPredicate.Builder.entity()
                .vehicle(EntityPredicate.Builder.entity().of(this.entities, type)));
    }

    Criterion<?> fished() {
        return FishingRodHookedTrigger.TriggerInstance.fishedItem(java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
    }

    static Criterion<?> tick() {
        return PlayerTrigger.TriggerInstance.tick();
    }

    /** Vergibt das Spiel selbst (siehe Achievements). */
    static Criterion<?> granted() {
        return CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance());
    }

    private static ResourceKey<Level> dimension(String name) {
        return ResourceKey.create(Registries.DIMENSION, KingdomsAtWar.id(name));
    }

    private static ResourceKey<Biome> modBiome(String name) {
        return ResourceKey.create(Registries.BIOME, KingdomsAtWar.id(name));
    }

    // =====================================================================================
    // Bauen der Liste
    // =====================================================================================

    private static final class B {
        private final String id;
        private final @Nullable String parent;
        private final Supplier<? extends ItemLike> icon;
        private AdvancementType type = AdvancementType.TASK;
        private boolean hidden;
        private boolean any;
        private @Nullable String background;
        private final Map<String, Function<ModAdvancements, Criterion<?>>> criteria = new LinkedHashMap<>();

        private B(String id, @Nullable String parent, Supplier<? extends ItemLike> icon) {
            this.id = id;
            this.parent = parent;
            this.icon = icon;
        }

        B goal() {
            this.type = AdvancementType.GOAL;
            return this;
        }

        B challenge() {
            this.type = AdvancementType.CHALLENGE;
            return this;
        }

        B hidden() {
            this.hidden = true;
            return this;
        }

        B any() {
            this.any = true;
            return this;
        }

        B when(String name, Function<ModAdvancements, Criterion<?>> criterion) {
            this.criteria.put(name, criterion);
            return this;
        }

        void text(String en, String de, String enDesc, String deDesc) {
            if (this.criteria.isEmpty()) {
                throw new IllegalStateException("Fortschritt ohne Bedingung: " + this.id);
            }
            DEFS.add(new Def(this.id, this.parent, this.icon, this.type, this.hidden, en, de, enDesc, deDesc,
                    java.util.Collections.unmodifiableMap(new LinkedHashMap<>(this.criteria)), this.any,
                    this.background));
        }
    }

    private static B root(String id, Supplier<? extends ItemLike> icon, String background) {
        B b = new B(id, null, icon);
        b.background = background;
        return b.when("start", p -> tick());
    }

    private static B node(String id, String parent, Supplier<? extends ItemLike> icon) {
        return new B(id, parent, icon);
    }

    private static Supplier<ItemLike> vanilla(ItemLike item) {
        return () -> item;
    }

    static {
        kingdoms();
        dragons();
        hero();
        worlds();
        bosses();
        adventure();
    }

    // =====================================================================================
    // Königreiche
    // =====================================================================================

    private static void kingdoms() {
        root("kingdoms/root", ModItems.GEMSTONE_CROWN, "castle").text("Kingdoms at War", "Kingdoms at War",
                "Kingdoms, coins and crowns – a world at war", "Königreiche, Münzen und Kronen – eine Welt im Krieg");
        node("kingdoms/coin", "kingdoms/root", ModItems.BRONZE_COIN).when("coin", p -> p.has(ModItems.BRONZE_COIN.get()))
                .text("First Coin", "Die erste Münze", "Get a bronze coin", "Verdiene eine Bronzemünze");
        node("kingdoms/silver", "kingdoms/coin", ModItems.SILVER_COIN).when("coin", p -> p.has(ModItems.SILVER_COIN.get()))
                .text("Silver Lining", "Silberstreif", "Get a silver coin", "Besitze eine Silbermünze");
        node("kingdoms/gold", "kingdoms/silver", ModItems.GOLD_COIN).goal().when("coin", p -> p.has(ModItems.GOLD_COIN.get()))
                .text("Golden Times", "Goldene Zeiten", "Get a gold coin", "Besitze eine Goldmünze");
        // die Brauerei (2.2)
        node("kingdoms/brewing", "kingdoms/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Brewery.BREW_KETTLE.get())
                .when("brewing", p -> granted())
                .text("Hops and Malt", "Hopfen und Malz", "Put ingredients into a brew kettle over a fire", "Gib Zutaten in einen Braukessel über dem Feuer");
        node("kingdoms/brewmaster", "kingdoms/brewing", ModItems.ALE).challenge().when("brewmaster", p -> granted())
                .text("Brewmaster", "Braumeister", "Bottle a five-star brew", "Fülle einen Sud mit fünf Sternen ab");
        node("kingdoms/distiller", "kingdoms/brewing", () -> io.github.sirschrolli.kingdomsatwar.registry.Brewery.STILL.get())
                .when("distiller", p -> granted())
                .text("Spirit from the Still", "Geist aus der Blase", "Distil a spirit in a still", "Brenne einen Brand in der Brennblase");
        // das Schmieden (2.2)
        node("kingdoms/forge", "kingdoms/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Smithing.SMITHING_ANVIL.get())
                .when("forge", p -> granted())
                .text("Strike While the Iron Is Hot", "Schmiede das Eisen", "Forge a weapon, tool or armour at a smithing anvil",
                        "Schmiede eine Waffe, ein Werkzeug oder eine Rüstung am Schmiedeamboss");
        node("kingdoms/masterwork", "kingdoms/forge", vanilla(Items.IRON_SWORD)).goal().when("masterwork", p -> granted())
                .text("Masterwork", "Meisterstück", "Forge something of masterwork quality", "Schmiede etwas Meisterhaftes");
        node("kingdoms/little_iridia", "kingdoms/root", io.github.sirschrolli.kingdomsatwar.registry.Iridia.LITTLE).challenge().hidden().when("hatched", p -> granted())
                .text("Metamorphosis", "Verwandlungskünstler", "Raise Iridia's little caterpillar until your own butterfly hatches",
                        "Zieh Iridias kleine Raupe groß, bis dein eigener Falter schlüpft");
        node("kingdoms/legendary_forge", "kingdoms/masterwork", vanilla(Items.NETHERITE_SWORD)).challenge().when("legendary", p -> granted())
                .text("Legend of the Forge", "Legende der Esse", "Forge something legendary – five perfect strikes",
                        "Schmiede etwas Legendäres – fünf meisterhafte Schläge");
        // die Runenschmiede (3.6.0)
        node("kingdoms/runes", "kingdoms/forge", () -> io.github.sirschrolli.kingdomsatwar.registry.Runes.RUNE_FORGE.get())
                .when("runes", p -> granted())
                .text("Carved in Stone", "In Stein geritzt", "Set a rune into a weapon or a piece of armour at a rune forge",
                        "Setze an einer Runenschmiede eine Rune in eine Waffe oder ein Rüstungsteil");
        node("kingdoms/rune_warrior", "kingdoms/runes",
                () -> io.github.sirschrolli.kingdomsatwar.registry.Runes.stone(io.github.sirschrolli.kingdomsatwar.rune.Rune.THURISAZ).get())
                .goal().when("warrior", p -> granted())
                .text("Rune Warrior", "Runenkrieger", "Wear a rune in every piece of armour and wield a runed weapon",
                        "Trage an jedem Rüstungsteil eine Rune und führe eine Runenwaffe");
        // die Schneiderei (2.2)
        node("kingdoms/tailor", "kingdoms/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Tailoring.TAILOR_TABLE.get())
                .when("tailor", p -> granted())
                .text("The Valiant Little Tailor", "Das tapfere Schneiderlein", "Make something at a tailor's table",
                        "Schneidere etwas am Schneidertisch");
        node("kingdoms/coat_of_arms", "kingdoms/tailor",
                () -> io.github.sirschrolli.kingdomsatwar.registry.Tailoring.get(io.github.sirschrolli.kingdomsatwar.tailoring.Garment.TABARD).get())
                .goal().when("arms", p -> granted())
                .text("Coat of Arms", "Wappenträger", "Put the coat of arms of a banner on a garment",
                        "Bring das Wappen eines Banners auf ein Kleidungsstück");
        // die Verkleidung (3.7.7): in den Farben eines Reichs unerkannt an Kriegern vorbei, die einen sonst angriffen; unerkannt vor dem
        // Herrscher eines Reichs, mit dem man im Krieg liegt (beides meldet die Verkleidung selbst)
        node("kingdoms/false_colors", "kingdoms/coat_of_arms",
                () -> net.minecraft.world.level.block.Blocks.BANNER.pick(net.minecraft.world.item.DyeColor.RED).asItem())
                .when("fooled", p -> granted())
                .text("False Colours", "Unter falscher Flagge", "Slip past the guards of a foreign realm, wearing its colours",
                        "Zieh in den Farben eines fremden Reichs unerkannt an seinen Wachen vorbei");
        node("kingdoms/throne_spy", "kingdoms/false_colors", () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.GEMSTONE_CROWN.get())
                .challenge().when("throne", p -> granted())
                .text("Before the Throne", "Bis vor den Thron", "Stand unrecognised before the ruler of a realm at war with you",
                        "Steh unerkannt vor dem Herrscher eines Reichs, mit dem du im Krieg liegst");
        // die große Küche (1.0 Beta 9): das erste Gericht, ein meisterhaftes, eines aus jeder der sieben Welten, das Festmahl
        node("kingdoms/first_dish", "kingdoms/root", () -> io.github.sirschrolli.kingdomsatwar.kitchen.Dishes.FARMHOUSE_BREAD.item())
                .when("cooked", p -> granted())
                .text("The Great Kitchen", "Die große Küche", "Cook a dish at any of the cooking tables", "Koche ein Gericht an einem der Kochtische");
        node("kingdoms/masterful_dish", "kingdoms/first_dish", () -> io.github.sirschrolli.kingdomsatwar.kitchen.Dishes.CHEESECAKE.item()).goal()
                .when("masterful", p -> granted())
                .text("Master Chef", "Meisterkoch", "Cook a masterful dish", "Koche ein meisterhaftes Gericht");
        B worlds = node("kingdoms/world_kitchen", "kingdoms/first_dish", () -> io.github.sirschrolli.kingdomsatwar.kitchen.Dishes.STAR_SUSHI.item())
                .challenge();
        for (io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World world : io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.realms()) {
            worlds.when(world.key(), p -> granted());
        }
        worlds.text("Cook of All Worlds", "Koch aller Welten", "Cook a dish from each of the seven worlds",
                "Koche ein Gericht aus jeder der sieben Welten");
        node("kingdoms/royal_feast", "kingdoms/masterful_dish", () -> io.github.sirschrolli.kingdomsatwar.kitchen.Dishes.ROYAL_FISH_FEAST.item())
                .challenge().when("feast", p -> granted())
                .text("A Feast for Kings", "Ein Mahl für Könige", "Cook the Royal Fish Feast from a legendary fish",
                        "Koche das Königliche Fischfestmahl aus einem legendären Fisch");
        // die Burgküche (2.0): an allen fünfzehn Tischen gekocht, gewürzt, und am großen Kessel zu zweit gerührt
        B everywhere = node("kingdoms/every_station", "kingdoms/first_dish", () -> io.github.sirschrolli.kingdomsatwar.registry.Kitchen.GREAT_CAULDRON.get()).challenge();
        for (io.github.sirschrolli.kingdomsatwar.kitchen.Station station : io.github.sirschrolli.kingdomsatwar.kitchen.Station.values()) {
            everywhere.when(station.key(), p -> granted());
        }
        everywhere.text("The Castle Kitchen", "Die ganze Burgküche", "Cook at every one of the fifteen kitchen tables", "Koche an jedem der fünfzehn Kochtische");
        node("kingdoms/well_seasoned", "kingdoms/first_dish", () -> io.github.sirschrolli.kingdomsatwar.registry.Provisions.CASTLE_SPICE.get())
                .when("spiced", p -> granted())
                .text("Well Seasoned", "Gut gewürzt", "Cook a dish with spice from the mill", "Koche ein Gericht mit Gewürz aus der Mühle");
        node("kingdoms/stirred_together", "kingdoms/well_seasoned", () -> io.github.sirschrolli.kingdomsatwar.kitchen.Dishes.KNIGHTS_STEW.item()).goal()
                .when("stirred", p -> granted())
                .text("Many Cooks", "Viele Köche", "Stir the great cauldron together with another player", "Rühre mit einem anderen Spieler zusammen im großen Kessel");
        // der gedeckte Tisch (2.0): vier Sachen auf einem Block, und eine Platte, von der zwei essen
        node("kingdoms/table_laid", "kingdoms/first_dish", () -> io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.OAK_TABLE.get())
                .when("laid", p -> granted())
                .text("Table, Be Laid", "Tischlein deck dich", "Set four dishes or drinks on one table (sneak and right-click)",
                        "Stelle vier Speisen oder Getränke auf einen Tisch (schleichen und rechts klicken)");
        node("kingdoms/shared_meal", "kingdoms/table_laid", () -> io.github.sirschrolli.kingdomsatwar.kitchen.Dishes.ROAST_CHICKEN.item()).goal()
                .when("shared", p -> granted())
                .text("Shared Joy", "Geteilte Freude", "Eat from the same platter as another player", "Iss mit einem anderen Spieler von derselben Platte");
        // die Glasbläserei (3.2.14)
        node("kingdoms/glassblower", "kingdoms/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Glassworks.STAINED_WINDOW_ITEM.get())
                .when("window", p -> granted())
                .text("Light Through Colour", "Licht durch Farbe", "Blow a stained glass window at a glassblower's bench",
                        "Blase ein Buntglasfenster am Glasbläsertisch");
        // der Handel (2.3)
        node("kingdoms/market_day", "kingdoms/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Trade.MARKET_STALL.get())
                .when("sale", p -> granted())
                .text("Market Day", "Markttag", "Sell something at your own market stall", "Verkaufe etwas an deinem eigenen Marktstand");
        node("kingdoms/market_gold", "kingdoms/market_day", ModItems.GOLD_COIN).goal().when("gold", p -> granted())
                .text("Shopkeeper", "Krämerseele", "Earn a gold coin at one market stall", "Nimm an einem Marktstand eine Goldmünze ein");
        // Kartentisch und Karawane (2.3.1)
        node("kingdoms/caravan", "kingdoms/market_day", () -> io.github.sirschrolli.kingdomsatwar.registry.Trade.MAP_TABLE.get())
                .when("dispatched", p -> granted())
                .text("Long-Distance Trade", "Fernhandel", "Send a trade caravan from your map table to another village",
                        "Schicke von deinem Kartentisch eine Handelskarawane in ein anderes Dorf");
        // Gesuchte Banditen (2.3.2)
        node("kingdoms/wanted", "kingdoms/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Bounty.WANTED_BOARD.get())
                .when("taken", p -> granted())
                .text("Wanted!", "Gesucht!", "Take a wanted poster from a wanted board", "Nimm einen Steckbrief von einer Steckbrieftafel");
        node("kingdoms/bounty", "kingdoms/wanted", () -> io.github.sirschrolli.kingdomsatwar.registry.Bounty.CAPTAIN_RING.get()).goal()
                .when("paid", p -> granted())
                .text("Bounty Hunter", "Kopfgeldjäger", "Bring a bandit captain's signet ring to a wanted board",
                        "Bring den Siegelring eines Bandenhauptmanns zu einer Steckbrieftafel");
        // seit 3.2.4: ein Gefangener im Kerker
        node("kingdoms/jailer", "kingdoms/wanted", () -> io.github.sirschrolli.kingdomsatwar.registry.Jails.JAIL_LEDGER.get())
                .when("jailed", p -> granted())
                .text("Behind Bars", "Hinter Schloss und Riegel", "Bring a bandit in shackles to a jail",
                        "Bring einen gefesselten Banditen in einen Kerker");
        node("kingdoms/avenged", "kingdoms/bounty", () -> net.minecraft.world.item.Items.CHEST).challenge().hidden().when("avenged", p -> granted())
                .text("Settled Accounts", "Abgerechnet", "Win back the loot of a robbed caravan", "Hol die Beute einer überfallenen Karawane zurück");
        node("kingdoms/caravan_gold", "kingdoms/caravan", () -> net.minecraft.world.item.Items.CHEST).goal().when("gold", p -> granted())
                .text("Rich Cargo", "Reiche Fracht", "Have a caravan bring home at least a gold coin from a single journey",
                        "Lass eine Karawane von einer einzigen Fahrt mindestens eine Goldmünze heimbringen");
        // Räucherei und Vorrat (2.2)
        node("kingdoms/smokehouse", "kingdoms/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKEHOUSE.get()).any()
                .when("meat", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKED_MEAT.get()))
                .when("ham", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKED_HAM.get()))
                .when("fish", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKED_FISH.get()))
                .when("salmon", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKED_SALMON.get()))
                .when("sausage", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKED_SAUSAGE.get()))
                .text("Smoke Signals", "Rauchzeichen", "Smoke meat or fish in a smokehouse", "Räuchere Fleisch oder Fisch in einer Räucherkammer");
        B preserved = node("kingdoms/preserves", "kingdoms/smokehouse", io.github.sirschrolli.kingdomsatwar.registry.Pantry.SAUERKRAUT).any();
        for (var jar : io.github.sirschrolli.kingdomsatwar.registry.Pantry.jars()) {
            preserved.when(jar.getId().getPath(), p -> p.eat(jar.get()));
        }
        preserved.text("Well Preserved", "Gut eingemacht", "Eat something from a preserving jar", "Iss etwas aus dem Einmachglas");
        node("kingdoms/hangover", "kingdoms/preserves", io.github.sirschrolli.kingdomsatwar.registry.Pantry.ROLLMOPS).hidden()
                .when("hangover", p -> granted())
                .text("Hangover Breakfast", "Katerfrühstück", "Cure a hangover with a rollmops", "Vertreib den Kater mit einem Rollmops");
        node("kingdoms/village", "kingdoms/root", vanilla(Items.BELL)).any()
                .when("timber", p -> p.visit("village_timber")).when("nordic", p -> p.visit("village_nordic"))
                .when("clay", p -> p.visit("village_clay")).when("stilt", p -> p.visit("village_stilt"))
                .text("Welcome, Stranger", "Willkommen, Fremder", "Visit a village of the kingdoms", "Besuche ein Dorf der Königreiche");
        node("kingdoms/quest", "kingdoms/village", ModItems.CHRONICLE).when("quest", p -> granted())
                .text("Job Done", "Auftrag erledigt", "Complete a quest for a citizen", "Erfülle einen Auftrag");
        node("kingdoms/quests_10", "kingdoms/quest", ModItems.CHRONICLE).goal().when("quests", p -> granted())
                .text("Reliable", "Zuverlässig", "Complete ten quests", "Erfülle zehn Aufträge");
        // die Questreihen (3.1.0)
        node("kingdoms/quest_chain", "kingdoms/quest", io.github.sirschrolli.kingdomsatwar.registry.Adventures.CARAVAN_CASKET)
                .when("quest_chain", p -> granted())
                .text("A Tale Well Told", "Eine runde Geschichte", "Complete a quest chain of the adventurers' guild",
                        "Schließe eine Questreihe der Abenteurergilde ab");
        node("kingdoms/quest_chains", "kingdoms/quest_chain", io.github.sirschrolli.kingdomsatwar.registry.Adventures.WAGON_WHEEL).challenge()
                .when("quest_chains", p -> granted())
                .text("Legend of the Guild", "Legende der Gilde", "Complete all quest chains", "Schließe alle Questreihen ab");
        node("kingdoms/blueprint", "kingdoms/village", ModItems.BLUEPRINT).when("blueprint", p -> p.has(ModItems.BLUEPRINT.get()))
                .text("Master Builder", "Baumeister", "Get a blueprint", "Besorge dir einen Bauplan");
        node("kingdoms/bandit", "kingdoms/root", vanilla(Items.IRON_SWORD)).any()
                .when("bandit", p -> p.kill(ModEntities.BANDIT.get())).when("archer", p -> p.kill(ModEntities.BANDIT_ARCHER.get()))
                .text("Highway Robbery", "Wegelagerei", "Defeat a bandit", "Besiege einen Banditen");
        // die Wurfwaffen (2.5.0)
        node("kingdoms/thrown", "kingdoms/bandit", () -> io.github.sirschrolli.kingdomsatwar.registry.Knights.THROWING_KNIFE.get())
                .when("thrown", p -> granted())
                .text("Knife Thrower", "Messerwerfer", "Hit a creature with a throwing weapon", "Triff ein Wesen mit einer Wurfwaffe");
        node("kingdoms/bullseye", "kingdoms/thrown", () -> io.github.sirschrolli.kingdomsatwar.registry.Knights.JAVELIN.get()).goal()
                .when("bullseye", p -> granted())
                .text("Bullseye", "Ins Schwarze", "Hit a creature with a throwing knife from 20 blocks away",
                        "Triff ein Wesen mit einem Wurfmesser aus 20 Blöcken Entfernung");
        // der Pfeilmacher (3.7.5): jeden der vier Pfeile einmal besessen; mit einem Silberpfeil einen Untoten oder ein Werwesen erlegt
        // (meldet der Pfeil selbst)
        B fletcher = node("kingdoms/fletcher", "kingdoms/bandit", () -> io.github.sirschrolli.kingdomsatwar.registry.Fletching.STEEL_ARROW.get());
        for (var arrow : io.github.sirschrolli.kingdomsatwar.registry.Fletching.arrows()) {
            fletcher.when(arrow.getId().getPath(), p -> p.has(arrow.get()));
        }
        fletcher.text("Fletcher", "Pfeilmacher", "Have a steel, a silver, a barbed and a fire arrow",
                "Besitze einen Stahl-, einen Silber-, einen Widerhaken- und einen Brandpfeil");
        node("kingdoms/silver_hunt", "kingdoms/fletcher", () -> io.github.sirschrolli.kingdomsatwar.registry.Fletching.SILVER_ARROW.get())
                .goal().when("silver", p -> granted())
                .text("Silver Against the Night", "Silber gegen die Nacht", "Slay an undead or a werebeast with a silver arrow",
                        "Erlege einen Untoten oder ein Werwesen mit einem Silberpfeil");
        // der berittene Kampf (2.5.2)
        node("kingdoms/unhorse", "kingdoms/bandit", () -> io.github.sirschrolli.kingdomsatwar.registry.Knights.KNIGHT_LANCE.get())
                .when("unhorse", p -> granted())
                .text("Unhorsed", "Aus dem Sattel", "Knock a rider out of the saddle with a lowered lance or spear",
                        "Stoß einen Reiter mit eingelegter Lanze oder einem Speer aus dem Sattel");
        node("kingdoms/master_thrust", "kingdoms/unhorse", () -> io.github.sirschrolli.kingdomsatwar.registry.Knights.QUINTAIN.get()).goal()
                .when("master_thrust", p -> granted())
                .text("Master Thrust", "Meisterstoß", "Strike a quintain with a master thrust", "Triff eine Stechpuppe mit einem Meisterstoß");
        // Ritterturniere (3.0.5)
        node("kingdoms/joust", "kingdoms/master_thrust", () -> io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TOURNEY_BOARD.get())
                .when("joust", p -> granted())
                .text("In the Lists", "In den Schranken", "Win a joust against a knight of a realm",
                        "Gewinne eine Tjost gegen einen Ritter eines Reichs");
        node("kingdoms/tourney", "kingdoms/joust", vanilla(Items.GOLDEN_HELMET)).goal().when("tourney", p -> granted())
                .text("Tournament Champion", "Turniersieger", "Win a tournament – three jousts in a row",
                        "Gewinne ein Turnier – drei Tjoste nacheinander");
        node("kingdoms/first_knight", "kingdoms/tourney", () -> io.github.sirschrolli.kingdomsatwar.registry.Knights.KNIGHT_LANCE.get())
                .challenge().when("first_knight", p -> granted())
                .text("First Knight of the Land", "Erster Ritter des Landes", "Stand at the top of the tournament ranking",
                        "Steh an der Spitze der Rangliste der Turnierritter");
        node("kingdoms/robber_knight", "kingdoms/bandit", ModItems.STEEL_SWORD).goal().when("kuno", p -> p.kill(ModEntities.ROBBER_KNIGHT.get()))
                .text("The Fall of Ravenrock", "Der Fall von Rabenfels", "Defeat Kuno of Ravenrock, the robber knight",
                        "Besiege Kuno von Rabenfels, den Raubritter");
        B warriors = node("kingdoms/realm_warrior", "kingdoms/root", vanilla(Items.SHIELD)).any();
        for (WarriorRole role : WarriorRole.values()) {
            warriors.when(role.name().toLowerCase(Locale.ROOT), p -> p.kill(ModEntities.REALM_WARRIORS.get(role).get()));
        }
        warriors.text("War of the Realms", "Krieg der Reiche", "Defeat a warrior of a foreign realm", "Besiege einen Krieger eines fremden Reiches");
        node("kingdoms/war_chariot", "kingdoms/realm_warrior", vanilla(Items.SADDLE)).when("chariot", p -> p.kill(ModEntities.REALM_WARRIORS.get(WarriorRole.CHARIOT).get()))
                .text("Losing Its Wheels", "Rad ab", "Wreck a war chariot", "Zerbrich einen Streitwagen");
        // seit 2.0, Teil 10: die Hauptleute mit Namen
        node("kingdoms/captain_slain", "kingdoms/realm_warrior", vanilla(Items.GOLDEN_HELMET)).when("captain", p -> granted())
                .text("A Name Struck Off", "Ein Name weniger", "Defeat a captain who has a name", "Besiege einen Hauptmann, der einen Namen hat");
        node("kingdoms/captain_flaw", "kingdoms/captain_slain", vanilla(Items.SPYGLASS)).when("flaw", p -> granted())
                .text("Everyone Has One", "Jeder hat eine", "Find out the weakness of a captain", "Finde die Schwäche eines Hauptmanns heraus");
        node("kingdoms/captain_hired", "kingdoms/captain_slain", vanilla(Items.GOLD_INGOT)).goal().when("hired", p -> granted())
                .text("Changing Colours", "Farbe gewechselt", "Take a defeated captain into your service", "Nimm einen besiegten Hauptmann in deinen Dienst");
        node("kingdoms/captain_spared", "kingdoms/captain_slain", vanilla(Items.WIND_CHARGE)).when("spared", p -> granted())
                .text("Until We Meet Again", "Man sieht sich", "Let a defeated captain go", "Lass einen besiegten Hauptmann laufen");
        // seit 2.0, Teil 10: die Kriege der Reiche untereinander
        node("kingdoms/field_battle", "kingdoms/realm_warrior", vanilla(Items.IRON_SWORD)).when("battle", p -> granted())
                .text("In the Thick of It", "Mittendrin", "Fight in a battle between two realms", "Kämpfe in einer Feldschlacht zweier Reiche mit");
        node("kingdoms/kingmaker", "kingdoms/field_battle", vanilla(Items.GOLDEN_HELMET)).goal().when("war", p -> granted())
                .text("Kingmaker", "Königsmacher", "Help a realm to win its war", "Hilf einem Reich, seinen Krieg zu gewinnen");
        node("kingdoms/usurper", "kingdoms/field_battle", vanilla(Items.LECTERN)).goal().when("fallen", p -> granted())
                .text("A New Realm", "Ein neues Reich", "Help a claimant to the throne and see an old realm fall", "Hilf einem Anwärter auf den Thron und sieh ein altes Reich untergehen");
        node("kingdoms/loyal", "kingdoms/field_battle", vanilla(Items.SHIELD)).goal().when("held", p -> granted())
                .text("Loyal to the Last", "Treu bis zuletzt", "Help a ruler to keep a contested throne", "Hilf einem Herrscher, seinen Thron zu behalten");
        node("kingdoms/two_purses", "kingdoms/field_battle", vanilla(Items.GOLD_INGOT)).when("both", p -> granted())
                .text("Two Purses", "Zwei Geldbeutel", "Take the gold of both sides in a war", "Nimm in einem Krieg das Gold beider Seiten");
        // seit 2.0, Teil 10: aushungern und ausgehungert werden
        node("kingdoms/supply_train", "kingdoms/realm_warrior", vanilla(Items.HAY_BLOCK)).when("caught", p -> granted())
                .text("No Bread Today", "Heute kein Brot", "Intercept a supply train on its way to a besieged castle", "Fange einen Nachschubzug für eine belagerte Burg ab");
        node("kingdoms/sortie", "kingdoms/supply_train", vanilla(Items.TORCH)).when("beaten", p -> granted())
                .text("Night Shift", "Nachtschicht", "Beat back a sortie from a besieged castle", "Schlage einen Ausfall aus einer belagerten Burg zurück");
        node("kingdoms/starved_out", "kingdoms/supply_train", vanilla(Items.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE))).goal().when("flag", p -> granted())
                .text("Starved Out", "Ausgehungert", "Starve a castle until it surrenders", "Hungere eine Burg aus, bis sie sich ergibt");
        node("kingdoms/held_out", "kingdoms/realm_warrior", vanilla(Items.BREAD)).goal().when("days", p -> granted())
                .text("The Longer Breath", "Der längere Atem", "Hold out in your settlement until the besiegers give up", "Halte in deiner Siedlung durch, bis die Belagerer aufgeben");
        node("kingdoms/dragon_rider", "kingdoms/realm_warrior", ModItems.DRAGON_SADDLE).goal().any()
                .when("rider", p -> p.kill(ModEntities.REALM_WARRIORS.get(WarriorRole.DRAGON_RIDER).get())).when("dragon", p -> granted())
                .text("Shot Out of the Sky", "Vom Himmel geholt", "Defeat a dragon rider of a foreign realm or bring down his dragon",
                        "Besiege einen Drachenreiter eines fremden Reiches oder hol seinen Drachen vom Himmel");
        // die geplanten Kriege (2.0)
        node("kingdoms/war_letter", "kingdoms/realm_warrior", vanilla(Items.WRITABLE_BOOK)).when("letter", p -> granted())
                .text("Read Between the Lines", "Post vom Feind", "Take the letter from an enemy scout", "Nimm einem feindlichen Späher seinen Brief ab");
        node("kingdoms/war_council", "kingdoms/war_letter", vanilla(Items.SPYGLASS)).goal().when("council", p -> granted())
                .text("Uninvited Guest", "Ungebetener Gast", "Listen in on the council of the rulers – or break it up", "Belausche den Rat der Herrscher – oder spreng ihn");
        node("kingdoms/war_camp", "kingdoms/war_letter", vanilla(Items.CAMPFIRE)).goal().when("camp", p -> granted())
                .text("Night Without Sleep", "Schlaflose Nacht", "Raze an army camp before the attack begins", "Schleif ein Heerlager, bevor der Angriff beginnt");
        node("kingdoms/war_won", "kingdoms/war_letter", vanilla(Items.DIAMOND_SWORD)).challenge().when("won", p -> granted())
                .text("They Shall Not Pass", "Kein Schritt weiter", "Beat back a planned war of the realms", "Wehre einen geplanten Krieg der Reiche ab");
        node("kingdoms/realm_castle", "kingdoms/realm_warrior", vanilla(Items.STONE_BRICKS)).when("castle", p -> p.visit("realm_castle"))
                .text("At the Castle Gates", "Vor den Burgtoren", "Find the castle of a foreign realm", "Finde die Burg eines fremden Reiches");
        node("kingdoms/realm_lord", "kingdoms/realm_castle", ModItems.GEMSTONE_CROWN).challenge()
                .when("lord", p -> p.kill(ModEntities.REALM_WARRIORS.get(WarriorRole.LORD).get()))
                .text("Regicide", "Thronsturz", "Defeat the ruler of a foreign realm", "Besiege den Herrscher eines fremden Reiches");
        // die vier großen Herrscher, jeder mit seiner eigenen Kampfkunst (2.0)
        node("kingdoms/ruler_eisenmark", "kingdoms/realm_lord", io.github.sirschrolli.kingdomsatwar.registry.Armory.STEEL_HALBERD).goal().when("beaten", p -> granted())
                .text("Under the Hammer", "Unter dem Hammer", "Defeat King Harald the Grey – or whoever wears the crown of the Eisenmark after him",
                        "Besiege König Harald den Grauen – oder wer nach ihm die Krone der Eisenmark trägt");
        node("kingdoms/ruler_rabenstein", "kingdoms/realm_lord", vanilla(Items.FEATHER)).goal().when("beaten", p -> granted())
                .text("The Ravens Fall Silent", "Die Raben schweigen", "Defeat Duchess Morwen – or whoever rules Rabenstein after her",
                        "Besiege Herzogin Morwen – oder wer nach ihr über Rabenstein herrscht");
        node("kingdoms/ruler_dornfels", "kingdoms/realm_lord", ModItems.STEEL_SWORD).goal().when("beaten", p -> granted())
                .text("Double-Edged", "Zweischneidig", "Defeat Prince Kasimir – or whoever rules Dornfels after him",
                        "Besiege Fürst Kasimir – oder wer nach ihm über Dornfels herrscht");
        node("kingdoms/ruler_silberau", "kingdoms/realm_lord", ModItems.SILVER_COIN).goal().when("beaten", p -> granted())
                .text("Tarnished Silver", "Silber läuft an", "Defeat Count Ansgar – or whoever rules Silberau after him",
                        "Besiege Graf Ansgar – oder wer nach ihm über Silberau herrscht");
        node("kingdoms/four_crowns", "kingdoms/ruler_eisenmark", ModItems.GEMSTONE_CROWN).challenge().when("eisenmark", p -> granted())
                .when("rabenstein", p -> granted()).when("dornfels", p -> granted()).when("silberau", p -> granted())
                .text("Four Crowns", "Vier Kronen", "Defeat the rulers of all four great realms", "Besiege die Herrscher aller vier großen Reiche");
        // das Urteil über einen besiegten Herrscher (2.0)
        node("kingdoms/mercy", "kingdoms/realm_lord", vanilla(Items.WRITABLE_BOOK)).when("mercy", p -> granted())
                .text("Mercy Before Justice", "Gnade vor Recht", "Pardon a defeated ruler", "Begnadige einen besiegten Herrscher");
        node("kingdoms/depose", "kingdoms/realm_lord", vanilla(Items.GOLDEN_HELMET)).when("depose", p -> granted())
                .text("Off With the Crown", "Krone ab", "Depose a defeated ruler", "Setz einen besiegten Herrscher ab");
        node("kingdoms/royal_captive", "kingdoms/realm_lord", () -> io.github.sirschrolli.kingdomsatwar.registry.Jails.SHACKLES.get()).goal().when("captive", p -> granted())
                .text("A Distinguished Guest", "Hoher Besuch", "Take a defeated ruler captive", "Nimm einen besiegten Herrscher gefangen");
        node("kingdoms/royal_jail", "kingdoms/royal_captive", () -> io.github.sirschrolli.kingdomsatwar.registry.Jails.JAIL_LEDGER.get()).challenge().when("jail", p -> granted())
                .text("The Royal Suite", "Das Fürstenzimmer", "Bring a captive ruler to a jail", "Bring einen gefangenen Herrscher in einen Kerker");
        node("kingdoms/once_more", "kingdoms/depose", ModItems.GEMSTONE_CROWN).challenge().when("again", p -> granted())
                .text("Once More, Your Majesty", "Noch einmal, Majestät", "Defeat a ruler who came back for revenge – or the heir who came instead",
                        "Besiege einen Herrscher, der zurückgekehrt ist, um sich zu rächen – oder den Erben, der an seiner Stelle kam");
        // Land und Grenzen (3.0.1)
        node("kingdoms/border_stone", "kingdoms/realm_warrior", () -> io.github.sirschrolli.kingdomsatwar.registry.Borders.BORDER_STONE.get())
                .when("border", p -> granted())
                .text("Border Walker", "Grenzgänger", "Read a border stone between two realms", "Lies einen Grenzstein zwischen zwei Reichen");
        node("kingdoms/watchtower", "kingdoms/border_stone", () -> net.minecraft.world.item.Items.BELL).when("spotted", p -> granted())
                .text("Spotted", "Entdeckt", "Be spotted by the watch of a border tower", "Lass dich von der Wache eines Grenzturms entdecken");
        node("kingdoms/own_land", "kingdoms/border_stone", () -> io.github.sirschrolli.kingdomsatwar.registry.Borders.BORDER_STONE.get()).goal()
                .when("land", p -> granted())
                .text("My Land", "Mein Land", "Stake out the land of your settlement with border stones",
                        "Stecke mit Grenzsteinen das Land deiner Siedlung ab");
        // Verhandeln (3.0.2)
        // seit 2.0, Teil 10: eroberte Burgen verwalten
        node("kingdoms/steward", "kingdoms/realm_lord", vanilla(Items.WRITABLE_BOOK)).goal().when("appointed", p -> granted())
                .text("Someone Has to Do It", "Einer muss es ja machen", "Appoint a steward in a castle you have conquered", "Setze in einer eroberten Burg einen Statthalter ein");
        node("kingdoms/quelled", "kingdoms/steward", vanilla(Items.IRON_HOE)).goal().when("quelled", p -> granted())
                .text("Order Restored", "Ruhe im Land", "Put down an uprising in one of your castles", "Schlage einen Aufstand in einer deiner Burgen nieder");
        node("kingdoms/heard_them", "kingdoms/steward", vanilla(Items.BREAD)).when("yielded", p -> granted())
                .text("An Open Ear", "Ein offenes Ohr", "Give in to the people during an uprising", "Gib bei einem Aufstand den Leuten nach");
        node("kingdoms/envoy", "kingdoms/realm_castle", () -> io.github.sirschrolli.kingdomsatwar.registry.Envoys.CHARTER.get())
                .when("treaty", p -> granted())
                .text("At the Negotiating Table", "Am Verhandlungstisch", "Make peace or a treaty with the envoy of a realm",
                        "Schließe beim Gesandten eines Reichs Frieden oder einen Vertrag");
        node("kingdoms/parole", "kingdoms/realm_warrior", () -> io.github.sirschrolli.kingdomsatwar.registry.Envoys.PAROLE.get())
                .when("parole", p -> granted())
                .text("On My Honour", "Auf mein Ehrenwort", "Defeat a knight who yields and gives you his word",
                        "Besiege einen Ritter, der sich ergibt und dir sein Ehrenwort gibt");
        node("kingdoms/alliance", "kingdoms/envoy", vanilla(Items.SHIELD)).goal()
                .when("alliance", p -> granted())
                .text("Brothers in Arms", "Waffenbrüder", "Forge an alliance with a realm", "Schließe ein Bündnis mit einem Reich");
        // Reiche der Spieler (3.0.3)
        node("kingdoms/lords_alliance", "kingdoms/own_land", () -> io.github.sirschrolli.kingdomsatwar.registry.Envoys.CHARTER.get())
                .when("alliance", p -> granted())
                .text("League of Lords", "Bund der Herren", "Forge an alliance with the realm of another player",
                        "Schließe ein Bündnis mit dem Reich eines anderen Spielers");
        node("kingdoms/feud", "kingdoms/own_land", vanilla(Items.IRON_SWORD)).when("feud", p -> granted())
                .text("Letter of Defiance", "Fehdebrief", "Declare a feud on the realm of another player",
                        "Sage dem Reich eines anderen Spielers die Fehde an");
        node("kingdoms/liege", "kingdoms/lords_alliance", ModItems.GEMSTONE_CROWN).goal().when("liege", p -> granted())
                .text("Liege Lord", "Lehnsherr", "Take the oath of fealty of another player", "Nimm den Lehnseid eines anderen Spielers an");
        // Herrschen (3.0.4)
        node("kingdoms/taxes", "kingdoms/own_land", ModItems.SILVER_COIN).when("taxes", p -> granted())
                .text("Tax Collector", "Steuereintreiber", "Levy taxes on the citizens of your settlement",
                        "Erhebe Steuern von den Bürgern deiner Siedlung");
        node("kingdoms/uprising", "kingdoms/taxes", vanilla(Items.TORCH)).goal().when("quelled", p -> granted())
                .text("Peace and Order", "Ruhe und Ordnung", "Put down an uprising of your citizens",
                        "Schlag einen Aufstand deiner Bürger nieder");
        node("kingdoms/levy", "kingdoms/own_land", vanilla(Items.GOAT_HORN)).when("levy", p -> granted())
                .text("To Arms!", "Zu den Waffen!", "Call the levy of your fief villages", "Rufe den Heerbann deiner Lehensdörfer");
        node("kingdoms/decree", "kingdoms/taxes", vanilla(Items.WRITABLE_BOOK)).goal().when("decree", p -> granted())
                .text("By the Grace of God", "Von Gottes Gnaden", "Proclaim a royal decree", "Verkünde einen königlichen Erlass");
        node("kingdoms/spy", "kingdoms/envoy", vanilla(Items.SPYGLASS)).when("spy", p -> granted())
                .text("Master of Whisperers", "Meister der Flüsterer", "Complete a mission with one of your spies",
                        "Schließe eine Mission mit einem deiner Spione erfolgreich ab");
        node("kingdoms/siege", "kingdoms/realm_warrior", ModItems.CATAPULT_KIT).any()
                .when("catapult", p -> p.has(ModItems.CATAPULT_KIT.get())).when("trebuchet", p -> p.has(ModItems.TREBUCHET_KIT.get()))
                .when("ballista", p -> p.has(ModItems.BALLISTA_KIT.get())).when("ram", p -> p.has(ModItems.BATTERING_RAM_KIT.get()))
                .when("tower", p -> p.has(ModItems.SIEGE_TOWER_KIT.get()))
                .text("Siegecraft", "Belagerungskunst", "Get the kit for a siege engine", "Besorge dir den Bausatz einer Belagerungsmaschine");
        // seit 2.0, Teil 10: Kanone, Pulverfass, Bresche
        node("kingdoms/cannon", "kingdoms/siege", ModItems.CANNON_KIT).when("cannon", p -> p.has(ModItems.CANNON_KIT.get()))
                .text("The Last Argument", "Das letzte Argument", "Get the kit for a dragon cannon", "Besorge dir den Bausatz einer Drachenkanone");
        node("kingdoms/breach", "kingdoms/cannon", ModItems.POWDER_KEG).goal().when("breach", p -> granted())
                .text("Knock, Knock", "Klopf, klopf", "Bring down a stretch of wall of a realm's castle", "Bring ein Stück Mauer einer Reichsburg zum Einsturz");
        node("kingdoms/command", "kingdoms/siege", ModItems.COMMAND_BATON).when("baton", p -> p.has(ModItems.COMMAND_BATON.get()))
                .text("Commander", "Befehlshaber", "Get a command baton", "Besorge dir einen Befehlsstab");
        // das Heerlager (3.0.6)
        node("kingdoms/camp_rest", "kingdoms/command", io.github.sirschrolli.kingdomsatwar.registry.Camps.TENT).when("camp_rest", p -> granted())
                .text("Night Camp", "Nachtlager", "Let one of your soldiers sleep through the night in a tent",
                        "Lass einen deiner Soldaten die Nacht in einem Zelt durchschlafen");
        node("kingdoms/hot_meal", "kingdoms/camp_rest", io.github.sirschrolli.kingdomsatwar.registry.Camps.FIELD_KITCHEN).when("hot_meal", p -> granted())
                .text("Something Warm", "Was Warmes", "Have your soldiers eat stew from a field kitchen",
                        "Lass deine Soldaten Eintopf aus einer Feldküche essen");
        node("kingdoms/field_surgeon", "kingdoms/hot_meal", io.github.sirschrolli.kingdomsatwar.registry.Camps.BANDAGE).goal()
                .when("field_surgeon", p -> granted())
                .text("Patched Up", "Wieder zusammengeflickt", "Have a field surgeon bandage one of your wounded soldiers",
                        "Lass einen Feldscher einen deiner Verwundeten verbinden");
        // seit 2.0, Teil 10: Orden und Ehrenmal
        node("kingdoms/medal", "kingdoms/field_surgeon", io.github.sirschrolli.kingdomsatwar.registry.Honour.MEDAL).goal().when("awarded", p -> granted())
                .text("For Bravery", "Für Tapferkeit", "Award a medal to a soldier who has done a heroic deed", "Zeichne einen Soldaten nach einer Heldentat mit einem Orden aus");
        node("kingdoms/all_medals", "kingdoms/medal", io.github.sirschrolli.kingdomsatwar.registry.Honour.MEDAL).challenge().when("all", p -> granted())
                .text("The Chain Is Full", "Die Kette ist voll", "One of your soldiers wears all five medals", "Einer deiner Soldaten trägt alle fünf Orden");
        node("kingdoms/triumph", "kingdoms/medal", vanilla(Items.FIREWORK_ROCKET)).goal().when("celebrated", p -> granted())
                .text("Three Cheers!", "Dreimal hoch!", "Lead a triumph through your settlement after a victory", "Führe nach einem Sieg einen Triumphzug durch deine Siedlung");
        node("kingdoms/refuge", "kingdoms/hot_meal", vanilla(Items.BED.pick(net.minecraft.world.item.DyeColor.RED))).when("taken_in", p -> granted())
                .text("A Roof over Their Heads", "Ein Dach über dem Kopf", "Take refugees into your settlement", "Nimm Flüchtlinge in deiner Siedlung auf");
        node("kingdoms/rebuilt", "kingdoms/refuge", vanilla(Items.SCAFFOLDING)).challenge().when("rebuilt", p -> granted())
                .text("Out of the Ashes", "Aus der Asche", "Rebuild a village that was burnt down in the war", "Baue ein Dorf wieder auf, das im Krieg niedergebrannt wurde");
        node("kingdoms/court", "kingdoms/hot_meal", () -> io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.THRONE.get()).when("held", p -> granted())
                .text("The Audience Is Open", "Die Audienz ist eröffnet", "Sit down on your own throne in daylight and hear your people", "Setz dich bei Tag auf deinen eigenen Thron und hör deine Leute an");
        // die Große Krönung (seit 2.0)
        node("kingdoms/great_coronation", "kingdoms/court", ModItems.GEMSTONE_CROWN).challenge().when("crowned", p -> granted())
                .text("Long Live the King!", "Lang lebe der König!", "Be crowned in your throne hall in front of all your guests", "Lass dich im Thronsaal vor allen Gästen krönen");
        node("kingdoms/night_of_fire", "kingdoms/great_coronation", vanilla(Items.FIREWORK_ROCKET)).goal().when("watched", p -> granted())
                .text("The Sky Is Burning", "Der Himmel brennt", "See the great fireworks on the night of your coronation", "Erlebe das große Feuerwerk in der Nacht deiner Krönung");
        // der Hofball (seit 2.0)
        node("kingdoms/ball", "kingdoms/court", () -> ModItems.WINE.get()).when("hosted", p -> granted())
                .text("May We Come In?", "Es wird getanzt", "Invite the rulers of the realms to a ball in your throne room", "Lade die Herrscher der Reiche zu einem Ball in deinen Thronsaal");
        node("kingdoms/ball_dance", "kingdoms/ball", vanilla(Items.ROSE_BUSH)).when("danced", p -> granted())
                .text("May I Have This Dance?", "Darf ich bitten?", "Dance with a guest at a ball until the last note", "Tanz auf einem Ball bis zum letzten Ton mit einem Gast");
        node("kingdoms/ball_poison", "kingdoms/ball", vanilla(Items.POISONOUS_POTATO)).challenge().when("caught", p -> granted())
                .text("You First", "Trink du zuerst", "Catch the false cupbearer with the poisoned goblet", "Entlarve den falschen Mundschenk mit dem vergifteten Kelch");
        node("kingdoms/ball_peace", "kingdoms/ball", vanilla(Items.DANDELION)).challenge().when("settled", p -> granted())
                .text("Let's Drink to That", "Darauf trinken wir", "Reconcile two quarrelling rulers at your ball", "Versöhne auf deinem Ball zwei Herrscher, die sich streiten");
        // Geschenke, Gesandtschaften und Mündel (seit 2.0)
        node("kingdoms/gift", "kingdoms/court", vanilla(Items.ROSE_BUSH)).when("given", p -> granted())
                .text("Small Gifts", "Kleine Geschenke", "Give a present to the envoy of a realm", "Überreiche dem Gesandten eines Reichs ein Geschenk");
        node("kingdoms/gift_chest", "kingdoms/gift", vanilla(Items.CHEST)).when("opened", p -> granted())
                .text("All That Glitters", "Der ganze Saal glänzt", "Open a treasure chest before the envoy of a realm", "Öffne eine Prunktruhe vor dem Gesandten eines Reichs");
        node("kingdoms/embassy", "kingdoms/gift", () -> ModItems.GOLD_COIN.get()).when("received", p -> granted())
                .text("Visitors with a Chest", "Besuch mit Truhe", "Choose a gift that the envoys of a friendly realm bring you", "Such dir eine Gabe aus, die dir die Boten eines befreundeten Reichs bringen");
        node("kingdoms/ward", "kingdoms/gift", vanilla(Items.WRITABLE_BOOK)).when("taken", p -> granted())
                .text("A Pledge of Peace", "Ein Pfand für den Frieden", "Take in a ward from another realm", "Nimm ein Mündel aus einem anderen Reich auf");
        node("kingdoms/ward_wish", "kingdoms/ward", vanilla(Items.POPPY)).when("granted", p -> granted())
                .text("Your Wish Is My Command", "Dein Wunsch ist mir Befehl", "Grant a ward a wish", "Erfülle einem Mündel einen Wunsch");
        node("kingdoms/ward_home", "kingdoms/ward", vanilla(Items.CAKE)).challenge().when("happy", p -> granted())
                .text("Do I Have to Go?", "Muss ich wirklich gehen?", "Send a ward home happy after ten days", "Lass ein Mündel nach zehn Tagen glücklich heimkehren");
        node("kingdoms/pledge", "kingdoms/gift", vanilla(Items.SHIELD)).challenge().when("back", p -> granted())
                .text("Kept My Word", "Wort gehalten", "Get a soldier back whom you gave as a pledge for peace", "Bekomme einen Soldaten zurück, den du als Pfand für den Frieden gegeben hast");
        node("kingdoms/embargo", "kingdoms/gift", vanilla(Items.BARREL)).when("imposed", p -> granted())
                .text("Closed for Business", "Wir haben geschlossen", "Impose a trade embargo on a realm", "Verhänge eine Handelssperre gegen ein Reich");
        node("kingdoms/smugglers", "kingdoms/embargo", vanilla(Items.LANTERN)).when("caught", p -> granted())
                .text("Just Taking a Walk", "Wir gehen nur spazieren", "Seize the goods of smugglers at night", "Beschlagnahme nachts die Ware von Schmugglern");
        node("kingdoms/embargo_won", "kingdoms/embargo", vanilla(Items.EMERALD)).challenge().when("won", p -> granted())
                .text("Without a Single Sword", "Ohne ein einziges Schwert", "Make a realm give in with an embargo", "Zwinge ein Reich mit einer Handelssperre zum Nachgeben");
        // die Diebesgilde (seit 2.0)
        node("kingdoms/caught_thief", "kingdoms/court", () -> io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.FEATHER.get()).when("caught", p -> granted())
                .text("Got You!", "Hab ich dich!", "Surprise a thief before he notices you", "Überrasche einen Dieb, bevor er dich bemerkt");
        node("kingdoms/magpie_unseen", "kingdoms/caught_thief", () -> io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.BELL_STRING.get()).challenge().when("unseen", p -> granted())
                .text("Quiet as a Mouse", "Leise wie eine Maus", "Reach the leader of the Magpies without anyone in the nest noticing you", "Steh vor der Anführerin der Elstern, ohne dass dich jemand im Nest bemerkt");
        node("kingdoms/magpie_beaten", "kingdoms/caught_thief", vanilla(Items.IRON_SWORD)).challenge().when("beaten", p -> granted())
                .text("Clipped Wings", "Gestutzte Flügel", "Defeat the leader of the Magpies", "Besiege die Anführerin der Elstern");
        node("kingdoms/magpie_pact", "kingdoms/caught_thief", () -> ModItems.GOLD_COIN.get()).when("hired", p -> granted())
                .text("Honour Among Thieves", "Ganovenehre", "Get the Magpies to work for you", "Bring die Elstern dazu, für dich zu arbeiten");
        node("kingdoms/magpie_job", "kingdoms/magpie_pact", () -> io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.SMOKE_BALL.get()).when("given", p -> granted())
                .text("I Was Never Here", "Ich war nie hier", "Give the Magpies a job", "Gib den Elstern einen Auftrag");
        // die Große Arena (seit 2.0)
        node("kingdoms/arena_duel", "kingdoms/court", vanilla(Items.IRON_SWORD)).when("won", p -> granted())
                .text("Bread and Games", "Brot und Spiele", "Win a duel in the Grand Arena", "Gewinne einen Zweikampf in der Großen Arena");
        node("kingdoms/arena_champion", "kingdoms/arena_duel", () -> io.github.sirschrolli.kingdomsatwar.registry.ArenaGames.LAUREL.get()).challenge().when("won", p -> granted())
                .text("Tame as a Kitten", "Zahm wie ein Kätzchen", "Defeat Leonard the Lion, the champion of the arena", "Besiege Leonhard den Löwen, den Champion der Arena");
        node("kingdoms/arena_hunt", "kingdoms/arena_duel", vanilla(Items.BONE)).challenge().when("won", p -> granted())
                .text("Animal Lover", "Tierfreund", "Survive all five rounds of the beast hunt", "Überstehe alle fünf Runden der Bestienhatz");
        node("kingdoms/arena_cup", "kingdoms/arena_duel", vanilla(Items.GOLDEN_HELMET)).challenge().when("won", p -> granted())
                .text("Third Time's the Charm", "Aller guten Dinge sind drei", "Win a tournament in the Grand Arena", "Gewinne ein Turnier in der Großen Arena");
        node("kingdoms/arena_bet", "kingdoms/arena_duel", () -> ModItems.GOLD_COIN.get()).when("won", p -> granted())
                .text("I Knew It!", "Ich hab's gewusst!", "Win a bet in the Grand Arena", "Gewinne eine Wette in der Großen Arena");
        // die Hängenden Gärten (seit 2.0)
        node("kingdoms/garden_first", "kingdoms/court", () -> ModBlocks.LAVENDER.get().asItem()).when("bloomed", p -> granted())
                .text("Green Thumb", "Grüner Daumen", "Bring the gardener of the Hanging Gardens a rare flower", "Bring der Gärtnerin der Hängenden Gärten eine seltene Blume");
        node("kingdoms/garden_half", "kingdoms/garden_first", () -> ModBlocks.MOONFLOWER.get().asItem()).when("bloomed", p -> granted())
                .text("Ten Kinds of Spring", "Zehnerlei Frühling", "Let ten rare flowers bloom in the Hanging Gardens", "Lass in den Hängenden Gärten zehn seltene Blumen blühen");
        node("kingdoms/garden_full", "kingdoms/garden_half", () -> io.github.sirschrolli.kingdomsatwar.registry.HangingGardens.CROWN.get()).challenge().when("bloomed", p -> granted())
                .text("In Full Bloom", "Alles blüht", "Complete the herbarium with all twenty rare flowers", "Vervollständige das Herbarium mit allen zwanzig seltenen Blumen");
        node("kingdoms/garden_gift", "kingdoms/garden_first", () -> io.github.sirschrolli.kingdomsatwar.registry.HangingGardens.BOUQUET.get()).when("given", p -> granted())
                .text("Say It with Flowers", "Sag's mit Blumen", "Give an envoy a bouquet from the Hanging Gardens", "Schenke einem Gesandten einen Strauß aus den Hängenden Gärten");
        node("kingdoms/judge", "kingdoms/court", vanilla(Items.WRITABLE_BOOK)).challenge().when("judged", p -> granted())
                .text("In the Name of the People", "Im Namen des Volkes", "Judge rightly five times at court", "Urteile fünfmal richtig vor Gericht");
        node("kingdoms/cat_knight", "kingdoms/court", vanilla(Items.COD)).when("knighted", p -> granted())
                .text("Arise, Mousefoot", "Erhebe dich, Mausebein", "Knight a cat", "Schlag eine Katze zum Ritter");
        node("kingdoms/herald", "kingdoms/court", vanilla(Items.GOAT_HORN)).when("heard", p -> granted())
                .text("Hear Ye, Hear Ye!", "Hört, hört!", "Let a herald proclaim your deeds in three villages", "Lass einen Herold deine Taten in drei Dörfern ausrufen");
        node("kingdoms/noble_oath", "kingdoms/court", vanilla(Items.PAPER)).when("sworn", p -> granted())
                .text("Friends in High Places", "Freunde von Stand", "Accept the oath of a noble house", "Nimm den Eid eines Adelshauses an");
        node("kingdoms/three_houses", "kingdoms/noble_oath", vanilla(Items.GOLDEN_HELMET)).challenge().when("three", p -> granted())
                .text("Table of Three", "Ein Tisch für drei", "Have three noble houses at your court at the same time", "Hab drei Adelshäuser gleichzeitig an deinem Hof");
        node("kingdoms/eavesdropper", "kingdoms/noble_oath", vanilla(Items.SPYGLASS)).when("heard", p -> granted())
                .text("All Ears", "Ganz Ohr", "Overhear the conspirators at night", "Belausch nachts die Verschwörer");
        node("kingdoms/survived_assassins", "kingdoms/noble_oath", vanilla(Items.IRON_SWORD)).when("survived", p -> granted())
                .text("Sleepless in the Castle", "Schlaflos im Schloss", "Survive an attack by assassins", "Überleb einen Anschlag von Attentätern");
        node("kingdoms/traitor_found", "kingdoms/noble_oath", vanilla(Items.WRITTEN_BOOK)).challenge().when("found", p -> granted())
                .text("It Was the Gardener", "Der Gärtner war's nicht", "Expose the traitor at your court", "Entlarve den Verräter an deinem Hof");
        node("kingdoms/never_forgotten", "kingdoms/medal", vanilla(Items.POPPY)).when("flowers", p -> granted())
                .text("Never Forgotten", "Unvergessen", "Lay flowers for your fallen at the memorial", "Leg am Ehrenmal Blumen für deine Gefallenen nieder");
        node("kingdoms/backpack", "kingdoms/root", Backpacks.BACKPACK).any()
                .when("backpack", p -> p.has(Backpacks.BACKPACK.get())).when("large", p -> p.has(Backpacks.LARGE_BACKPACK.get()))
                .text("Packed and Ready", "Gepackt und bereit", "Get a backpack", "Besorge dir einen Rucksack");
        node("kingdoms/large_backpack", "kingdoms/backpack", Backpacks.LARGE_BACKPACK).when("large", p -> p.has(Backpacks.LARGE_BACKPACK.get()))
                .text("Room for Everything", "Platz für alles", "Get a large backpack", "Besorge dir einen großen Rucksack");
        B jewel = node("kingdoms/accessory", "kingdoms/backpack", () -> AccessoryItems.ITEMS.values().iterator().next().get()).any();
        AccessoryItems.ITEMS.forEach((accessory, item) -> jewel.when(accessory.name().toLowerCase(Locale.ROOT), p -> p.has(item.get())));
        jewel.text("Bling", "Schmuckstück", "Find a ring or an amulet", "Finde einen Ring oder ein Amulett");
    }

    // =====================================================================================
    // Drachen
    // =====================================================================================

    private static String elementEn(DragonType type) {
        return switch (type) {
            case FIRE -> "Fire";
            case ICE -> "Ice";
            case LIGHTNING -> "Lightning";
            case NATURE -> "Nature";
            case EARTH -> "Earth";
            case WATER -> "Water";
        };
    }

    private static String eggDe(DragonType type) {
        return switch (type) {
            case FIRE -> "Ei des Feuers";
            case ICE -> "Ei des Eises";
            case LIGHTNING -> "Ei des Blitzes";
            case NATURE -> "Ei der Natur";
            case EARTH -> "Ei der Erde";
            case WATER -> "Ei des Wassers";
        };
    }

    private static String dragonDe(DragonType type) {
        return switch (type) {
            case FIRE -> "Feuerdrache";
            case ICE -> "Eisdrache";
            case LIGHTNING -> "Blitzdrache";
            case NATURE -> "Naturdrache";
            case EARTH -> "Erddrache";
            case WATER -> "Wasserdrache";
        };
    }

    private static void rareDragon(DragonBreed breed, String titleEn, String titleDe, String en, String de) {
        node("dragons/hatch_" + breed.id(), "dragons/root", ModBlocks.RARE_DRAGON_EGGS.get(breed)).challenge()
                .when("hatched", p -> p.tamed(ModEntities.RARE_DRAGONS.get(breed).get())).text(titleEn, titleDe, en, de);
    }

    private static void dragons() {
        root("dragons/root", ModBlocks.DRAGON_EGGS.get(DragonType.FIRE), "scales").text("Age of Dragons", "Zeitalter der Drachen",
                "Eggs, wings and fire", "Eier, Schwingen und Feuer");
        for (DragonType type : DragonType.values()) {
            String id = type.id();
            String en = elementEn(type);
            node("dragons/egg_" + id, "dragons/root", ModBlocks.DRAGON_EGGS.get(type)).when("egg", p -> p.has(ModBlocks.DRAGON_EGGS.get(type).get()))
                    .text("Egg of " + en, eggDe(type), "Find " + englishArticle(en) + en.toLowerCase(Locale.ROOT) + " dragon egg",
                            "Finde ein " + dragonDe(type).replace("drache", "drachen-Ei"));
            node("dragons/hatch_" + id, "dragons/egg_" + id, ModBlocks.DRAGON_EGGS.get(type)).goal()
                    .when("hatched", p -> p.tamed(ModEntities.DRAGONS.get(type).get()))
                    .text("Hatched: " + en + " Dragon", "Geschlüpft: " + dragonDe(type), "Hatch and raise " + englishArticle(en) + en.toLowerCase(Locale.ROOT) + " dragon",
                            "Lass einen " + dragonDe(type) + "n schlüpfen und zieh ihn auf");
        }
        B keeper = node("dragons/keeper", "dragons/root", ModItems.DRAGON_FOOD).challenge();
        for (DragonType type : DragonType.values()) {
            keeper.when(type.id(), p -> p.tamed(ModEntities.DRAGONS.get(type).get()));
        }
        keeper.text("Dragon Keeper", "Drachenhüter", "Raise a dragon of every element", "Zieh einen Drachen jedes Elements auf");
        B ride = node("dragons/ride", "dragons/root", vanilla(Items.SADDLE)).goal().any();
        for (DragonType type : DragonType.values()) {
            ride.when(type.id(), p -> p.rides(ModEntities.DRAGONS.get(type).get()));
        }
        ride.text("Dragon Rider", "Drachenreiter", "Ride your own dragon", "Reite auf deinem eigenen Drachen");
        // seit 2.0: Sattel, Taschen und die vier seltenen
        node("dragons/saddle", "dragons/ride", ModItems.DRAGON_SADDLE).when("saddle", p -> p.has(ModItems.DRAGON_SADDLE.get()))
                .text("Room for Two", "Platz für zwei", "Get a dragon saddle and take a friend along", "Besorge dir einen Drachensattel und nimm einen Freund mit");
        node("dragons/saddlebags", "dragons/saddle", ModItems.DRAGON_SADDLEBAGS).when("bags", p -> p.has(ModItems.DRAGON_SADDLEBAGS.get()))
                .text("Flying Luggage", "Fliegendes Gepäck", "Get saddlebags for your dragon", "Besorge Satteltaschen für deinen Drachen");
        node("dragons/stunts", "dragons/ride", vanilla(Items.FEATHER)).goal().when("done", p -> granted())
                .text("Aerobatics", "Kunstflieger", "Fly a roll, a loop and a turn without landing in between", "Flieg eine Rolle, einen Looping und eine Kehre, ohne dazwischen zu landen");
        node("dragons/caught", "dragons/ride", vanilla(Items.SLIME_BALL)).goal().when("done", p -> granted())
                .text("Trust Fall", "Blindes Vertrauen", "Jump off your dragon high up in the air and let him catch you", "Spring hoch oben von deinem Drachen und lass dich von ihm auffangen");
        node("dragons/plunge", "dragons/caught", vanilla(Items.IRON_SWORD)).goal().when("done", p -> granted())
                .text("Death From Above", "Tod von oben", "Jump off your dragon and strike an enemy as you fall", "Spring von deinem Drachen und triff im Fallen einen Feind");
        // seit 2.0: die wilden Drachen
        node("dragons/wild_slain", "dragons/root", io.github.sirschrolli.kingdomsatwar.registry.DragonWilds.COIN_PILE).goal().when("done", p -> granted())
                .text("The Old Way", "Auf die alte Art", "Slay a wild dragon at his crag", "Erschlage einen wilden Drachen an seinem Drachenfels");
        node("dragons/duel", "dragons/wild_slain", vanilla(Items.SHIELD)).goal().when("done", p -> granted())
                .text("Claw in Claw", "Kralle in Kralle", "Your dragon grapples another in the air and comes out on top", "Dein Drache verkrallt sich in der Luft mit einem anderen und gewinnt");
        node("dragons/village_saved", "dragons/wild_slain", vanilla(Items.BELL)).goal().when("done", p -> granted())
                .text("Not in My Village", "Nicht in meinem Dorf", "Drive a wild dragon away from a village or town", "Vertreibe einen wilden Drachen aus einem Dorf oder einer Siedlung");
        node("dragons/egg_thief", "dragons/wild_slain", vanilla(Items.RABBIT_FOOT)).goal().when("done", p -> granted())
                .text("On Tiptoe", "Auf leisen Sohlen", "Take the egg from the nest of a living wild dragon", "Nimm einem wilden Drachen das Ei aus dem Nest, solange er lebt");
        rareDragon(DragonBreed.PYGMY, "Shoulder Guard", "Schulterwache", "Hatch a pygmy dragon – he sits on your shoulder and hisses at whatever sneaks up behind you",
                "Lass einen Zwergdrachen schlüpfen – er sitzt auf deiner Schulter und faucht, wenn sich hinter dir etwas anschleicht");
        rareDragon(DragonBreed.CRYSTAL, "Clear as Crystal", "Klar wie Kristall", "Hatch a crystal dragon between amethysts", "Lass zwischen Amethysten einen Kristalldrachen schlüpfen");
        rareDragon(DragonBreed.BONE, "Nothing but Bones", "Haut war gestern", "Hatch a bone dragon by soul fire", "Lass im Schein von Seelenfeuer einen Knochendrachen schlüpfen");
        rareDragon(DragonBreed.TWIN, "Two Heads Are Better", "Zwei Köpfe sind besser", "Hatch a two-headed dragon between heat and ice", "Lass zwischen Glut und Eis einen zweiköpfigen Drachen schlüpfen");
        node("dragons/horn", "dragons/ride", ModItems.DRAGON_HORN).when("horn", p -> p.has(ModItems.DRAGON_HORN.get()))
                .text("Call of the Horn", "Ruf des Horns", "Get a dragon horn to call your dragon", "Besorge dir ein Drachenhorn, das deinen Drachen ruft");
        node("dragons/armor", "dragons/ride", ModItems.STEEL_DRAGON_ARMOR).when("armor", p -> p.has(ModItems.STEEL_DRAGON_ARMOR.get()))
                .text("Armoured Wings", "Gepanzerte Schwingen", "Get steel armour for your dragon", "Besorge deinem Drachen eine Stahlrüstung");
        node("dragons/draconium_armor", "dragons/armor", ModItems.DRACONIUM_DRAGON_ARMOR).goal()
                .when("armor", p -> p.has(ModItems.DRACONIUM_DRAGON_ARMOR.get()))
                .text("Scales of Draconium", "Schuppen aus Draconium", "Get draconium armour for your dragon",
                        "Besorge deinem Drachen eine Rüstung aus Draconium");
        node("dragons/glider", "dragons/root", ModItems.WYVERNIT_GLIDER).when("glider", p -> p.has(ModItems.WYVERNIT_GLIDER.get()))
                .text("Wings of Wyvernit", "Wyvernit-Schwingen", "Get a wyvernit glider", "Besorge dir einen Wyvernit-Gleiter");
        String[][] bosses = {
                {"fire", "Ashes to Ashes", "Asche zu Asche", "Pyrrhon, the fire dragon", "Pyrrhon, den Feuerdrachen"},
                {"ice", "Thaw", "Tauwetter", "Glaciara, the ice dragon", "Glaciara, die Eisdrachin"},
                {"lightning", "Grounded", "Geerdet", "Voltarion, the lightning dragon", "Voltarion, den Blitzdrachen"},
                {"nature", "Uprooted", "Entwurzelt", "Verdantis, the nature dragon", "Verdantis, den Naturdrachen"},
                {"earth", "Landslide", "Erdrutsch", "Terragon, the earth dragon", "Terragon, den Erddrachen"},
                {"water", "Low Tide", "Ebbe", "Thalassa, the water dragon", "Thalassa, die Wasserdrachin"}};
        node("dragons/first_boss", "dragons/root", ModItems.DRACONIUM).goal().any()
                .when("fire", p -> p.kill(ModEntities.bossType(DragonType.FIRE))).when("ice", p -> p.kill(ModEntities.bossType(DragonType.ICE)))
                .when("lightning", p -> p.kill(ModEntities.bossType(DragonType.LIGHTNING)))
                .when("nature", p -> p.kill(ModEntities.bossType(DragonType.NATURE)))
                .when("earth", p -> p.kill(ModEntities.bossType(DragonType.EARTH))).when("water", p -> p.kill(ModEntities.bossType(DragonType.WATER)))
                .text("Dragon's Blood", "Drachenblut", "Defeat an elemental dragon", "Besiege einen Elementardrachen");
        for (String[] boss : bosses) {
            DragonType type = DragonType.valueOf(boss[0].toUpperCase(Locale.ROOT));
            node("dragons/boss_" + boss[0], "dragons/first_boss", ModBlocks.DRAGON_EGGS.get(type)).goal()
                    .when("killed", p -> p.kill(ModEntities.bossType(type)))
                    .text(boss[1], boss[2], "Defeat " + boss[3], "Besiege " + boss[4]);
        }
        B slayer = node("dragons/slayer", "dragons/first_boss", ModItems.DRACONIUM_SWORD).challenge();
        for (String[] boss : bosses) {
            DragonType type = DragonType.valueOf(boss[0].toUpperCase(Locale.ROOT));
            slayer.when(boss[0], p -> p.kill(ModEntities.bossType(type)));
        }
        slayer.text("Dragonslayer", "Drachentöter", "Defeat all six elemental dragons", "Besiege alle sechs Elementardrachen");
        node("dragons/nyxar", "dragons/slayer", vanilla(Items.DRAGON_HEAD)).challenge().when("killed", p -> p.kill(ModEntities.NYXAR.get()))
                .text("Shadow of the Wing", "Schattenschwinge", "Defeat Nyxar, the shadow dragon", "Besiege Nyxar, den Schattendrachen");
    }

    // =====================================================================================
    // Heldenweg
    // =====================================================================================

    private static void hero() {
        root("hero/root", ModItems.HEART_CRYSTAL, "gold").text("The Hero's Path", "Der Heldenweg",
                "Every fight and every journey makes you stronger", "Jeder Kampf und jede Reise macht dich stärker");
        node("hero/heart_crystal", "hero/root", ModItems.HEART_CRYSTAL).when("crystal", p -> p.has(ModItems.HEART_CRYSTAL.get()))
                .text("Stout Heart", "Beherztes Herz", "Find a heart crystal", "Finde einen Herzkristall");
        node("hero/mana_crystal", "hero/heart_crystal", ModItems.MANA_CRYSTAL).when("crystal", p -> p.has(ModItems.MANA_CRYSTAL.get()))
                .text("Spark of Magic", "Funke der Magie", "Find a mana crystal", "Finde einen Manakristall");
        // (die Ränge und Titel des Heldenwegs gibt es seit dem großen Talentbaum, 3.8.0, nicht mehr – nur noch die Stufe); dafür der Baum
        node("hero/first_talent", "hero/root", vanilla(Items.OAK_SAPLING)).when("talent", p -> granted())
                .text("The First Branch", "Der erste Ast", "Spend your first talent point in the talent tree",
                        "Verteile deinen ersten Talentpunkt im Talentbaum");
        node("hero/ability", "hero/first_talent", vanilla(Items.GOAT_HORN)).when("ability", p -> granted())
                .text("A Hero's Deed", "Heldentat", "Learn your first ability in the talent tree", "Lerne deine erste Fähigkeit im Talentbaum");
        node("hero/pat", "hero/first_talent", vanilla(Items.COOKIE)).when("pat", p -> granted())
                .text("A Gentle Hand", "Eine sanfte Hand", "Learn patting in the talent tree", "Lerne im Talentbaum das Streicheln");
        node("hero/mastery", "hero/first_talent", vanilla(Items.DIAMOND_SWORD)).goal().when("mastery", p -> granted())
                .text("Master", "Meister", "Fill a mastery in the talent tree", "Fülle eine Meisterschaft im Talentbaum");
        node("hero/grand", "hero/mastery", vanilla(Items.NETHERITE_SWORD)).goal().when("grand", p -> granted())
                .text("Grandmaster", "Großmeister", "Put a point into a grand mastery", "Stecke einen Punkt in eine Großmeisterschaft");
        node("hero/immortal", "hero/ability", vanilla(Items.TOTEM_OF_UNDYING)).challenge().when("immortal", p -> granted())
                .text("Light of Immortality", "Licht der Unsterblichkeit", "Learn the light of immortality in the talent tree",
                        "Lerne im Talentbaum das Licht der Unsterblichkeit");
        // seit 3.9.0: die Kronen am Ende der Äste und vollendete Äste
        node("hero/crown", "hero/grand", vanilla(Items.GOLDEN_HELMET)).goal().when("crown", p -> granted())
                .text("Crowned", "Gekrönt", "Win the crown at the end of a branch of the talent tree",
                        "Erringe die Krone am Ende eines Asts im Talentbaum");
        node("hero/full_branch", "hero/crown", vanilla(Items.GOLD_BLOCK)).goal().when("full", p -> granted())
                .text("Every Leaf in Gold", "Jedes Blatt in Gold", "Fill every node of a branch, crown and all",
                        "Fülle jeden Knoten eines Asts, mit seiner Krone");
        node("hero/crowns", "hero/crown", vanilla(Items.NETHER_STAR)).challenge().when("crowns", p -> granted())
                .text("King of the Tree", "König des Baums", "Wear five crowns of the talent tree at once",
                        "Trage fünf Kronen des Talentbaums zugleich");
        // seit 1.0 Beta 7: die Legende in der Mitte des Baums
        node("hero/legend", "hero/grand", vanilla(Items.NETHER_STAR)).challenge().when("legend", p -> granted())
                .text("A Legend Awakens", "Die Legende erwacht", "Put a point into the legend at the heart of the talent tree (from level 800)",
                        "Stecke einen Punkt in die Legende in der Mitte des Talentbaums (ab Stufe 800)");
        node("hero/living_legend", "hero/legend", vanilla(Items.BEACON)).challenge().when("living_legend", p -> granted())
                .text("Living Legend", "Lebende Legende", "Fill the legend with all 200 points", "Fülle die Legende mit allen 200 Punkten");
        // das Leben als Vampir (nur im Vampir-Modus – darum versteckt)
        node("hero/vampire", "hero/root", ModItems.BLOOD_VIAL).goal().hidden().when("turned", p -> granted())
                .text("Child of the Night", "Kind der Nacht", "Become a vampire", "Werde zum Vampir");
        node("hero/coffin", "hero/vampire", () -> ModBlocks.COFFIN.get()).hidden().when("slept", p -> granted())
                .text("Sleeping Through the Day", "Den Tag verschlafen", "Sleep through the day in a coffin", "Verschlafe den Tag in einem Sarg");
        node("hero/bat", "hero/vampire", () -> net.minecraft.world.item.Items.PHANTOM_MEMBRANE).hidden().when("flew", p -> granted())
                .text("On Leathery Wings", "Auf ledernen Schwingen", "Take the shape of a bat as a vampire",
                        "Nimm als Vampir die Gestalt einer Fledermaus an");
        node("hero/bloodlust", "hero/vampire", ModItems.BLOOD_VIAL).challenge().hidden().when("full", p -> granted())
                .text("Bloodlust", "Blutrausch", "Hold the most blood points a vampire can carry", "Trage so viele Blutpunkte, wie ein Vampir nur kann");
        // der Blutpfad (2.3.1)
        node("hero/blood_skill", "hero/vampire", ModItems.BLOOD_VIAL).hidden().when("learned", p -> granted())
                .text("The Blood Path", "Der Blutpfad", "Learn a skill on the blood path", "Lerne eine Fähigkeit des Blutpfads");
        node("hero/blood_path", "hero/blood_skill", () -> net.minecraft.world.item.Items.WITHER_ROSE).challenge().hidden().when("max", p -> granted())
                .text("Lord of the Night", "Herr der Nacht", "Reach the highest blood level", "Erreiche die höchste Blutstufe");
    }

    private static String englishArticle(String en) {
        return "AEIOU".indexOf(en.charAt(0)) >= 0 ? "an " : "a ";
    }

    // =====================================================================================
    // Welten
    // =====================================================================================

    private static void worlds() {
        root("worlds/root", vanilla(Items.ENDER_EYE), "stars").text("Beyond the Worlds", "Jenseits der Welten",
                "Many worlds wait behind the gates", "Hinter den Toren warten viele Welten");
        node("worlds/nether", "worlds/root", vanilla(Items.NETHERRACK)).when("entered", p -> p.enter(Level.NETHER))
                .text("Into the Fire", "Hinab ins Feuer", "Enter the Nether", "Betritt den Nether");
        node("worlds/end", "worlds/nether", vanilla(Items.END_STONE)).goal().when("entered", p -> p.enter(Level.END))
                .text("The End?", "Das Ende?", "Enter the End", "Betritt das End");
        B shores = node("worlds/end_biomes", "worlds/end", EndBlocks.ENDER_MOSS).goal();
        for (String biome : END_BIOMES) {
            shores.when(biome, p -> p.biome(modBiome(biome)));
        }
        shores.text("Far Shores", "Ferne Ufer", "Visit every new land of the End", "Besuche alle neuen Länder des Endes");
        Object[][] worlds = {
                {"shadow_world", ShadowBlocks.SHADOW_GRASS, "Into the Shadows", "In die Schatten", "Enter the shadow world", "Betritt die Schattenwelt"},
                {"fae_realm", FaeBlocks.FAE_GRASS, "Fairy Tale", "Wie im Märchen", "Enter the fae realm", "Betritt das Feenreich"},
                {"urmeer", SeaBlocks.PEARL, "The Primeval Sea", "Das Urmeer", "Enter the primeval sea", "Betritt das Urmeer"},
                {"the_abyss", AbyssBlocks.WORLD_SEAM, "Into the Abyss", "In den Abgrund", "Enter the abyss", "Betritt den Abgrund"},
                {"the_void", VoidBlocks.VOID_MOSS, "Into the Void", "Ins Nichts", "Enter the void", "Betritt die Leere"}};
        for (Object[] w : worlds) {
            String name = (String) w[0];
            @SuppressWarnings("unchecked")
            Supplier<? extends ItemLike> icon = (Supplier<? extends ItemLike>) w[1];
            node("worlds/" + name, "worlds/root", icon).when("entered", p -> p.enter(dimension(name)))
                    .text((String) w[2], (String) w[3], (String) w[4], (String) w[5]);
        }
        B all = node("worlds/wanderer", "worlds/root", ModItems.WAYSTONE_COMPASS).challenge();
        all.when("nether", p -> p.enter(Level.NETHER)).when("end", p -> p.enter(Level.END));
        for (Object[] w : worlds) {
            String name = (String) w[0];
            all.when(name, p -> p.enter(dimension(name)));
        }
        all.text("World Wanderer", "Weltenwanderer", "Set foot in every world", "Betritt jede Welt");
        // die Wunder der anderen Welten
        Object[][] sites = {
                {"moon_temple", "worlds/shadow_world", ShadowBlocks.MOONSILVER_BLOCK, "Moonlit Halls", "Mondhallen", "Find the moon temple",
                        "Finde den Mondtempel"},
                {"fae_market", "worlds/fae_realm", Cuisine.FAE_BERRIES, "Fairy Market", "Feenmarkt", "Visit the fae market", "Besuche den Feenmarkt"},
                {"sea_village", "worlds/urmeer", SeaBlocks.PEARL, "Merfolk", "Unter Meervolk", "Visit a village of the merfolk",
                        "Besuche ein Dorf des Meervolks"},
                {"chain_keep", "worlds/the_abyss", vanilla(Items.IRON_CHAIN), "Chained", "In Ketten", "Find the chain keep",
                        "Finde die Kettenfeste"}};
        for (Object[] s : sites) {
            String structure = (String) s[0];
            @SuppressWarnings("unchecked")
            Supplier<? extends ItemLike> icon = (Supplier<? extends ItemLike>) s[2];
            node("worlds/" + structure, (String) s[1], icon).when("visited", p -> p.visit(structure))
                    .text((String) s[3], (String) s[4], (String) s[5], (String) s[6]);
        }
    }


    // =====================================================================================
    // Bezwinger
    // =====================================================================================

    private static void bosses() {
        root("bosses/root", vanilla(Items.WITHER_SKELETON_SKULL), "crimson").text("Legends Must Fall", "Legenden fallen",
                "Great foes wait for the brave", "Große Gegner warten auf die Mutigen");
        // Mini-Bosse
        Object[][] minis = {
                {ModEntities.BROOD_MOTHER, vanilla(Items.SPIDER_EYE), "Nest Cleared", "Nest geräumt", "the Brood Mother", "die Brutmutter"},
                {ModEntities.CRYPT_KING, vanilla(Items.BONE), "Rest in Peace", "Ruhe in Frieden", "Morvan, the Crypt King", "Morvan, den Gruftkönig"},
                {ModEntities.RUNE_WARDEN, vanilla(Items.CHISELED_STONE_BRICKS), "Broken Runes", "Gebrochene Runen", "the Rune Warden",
                        "den Runenwächter"},
                {ModEntities.TROLL_FATHER, ModItems.TROLL_CLUB, "Troll Hunter", "Trolljäger", "Grumbold, the Troll Father", "Grumbold, den Trollvater"},
                {ModEntities.GORRAK, vanilla(Items.IRON_BARS), "Jailbreak", "Ausbruch", "Gorrak, the Jailer", "Gorrak, den Kerkermeister"},
                {ModEntities.CHORUS_WARDEN, vanilla(Items.CHORUS_FLOWER), "Weeding", "Unkraut jäten", "the Chorus Warden", "den Gartenhüter"},
                {ModEntities.SHADOW_ARCHIVIST, vanilla(Items.BOOK), "Overdue", "Überfällig", "the Shadow Archivist", "den Schattenarchivar"},
                {ModEntities.VOID_KEEPER, vanilla(Items.ENDER_PEARL), "Distorted", "Verzerrt", "the Warped Keeper", "den Verzerrten Wärter"},
                {ModEntities.CHAIN_LORD, vanilla(Items.IRON_CHAIN), "Unchained", "Entfesselt", "the Chain Lord", "den Kettenfürsten"},
                {ModEntities.GHOST_CAPTAIN, vanilla(Items.SPYGLASS), "Abandon Ship!", "Alle Mann von Bord!", "Captain Blacktide",
                        "Kapitän Schwarzflut"},
                {ModEntities.THORN_QUEEN, vanilla(Items.SWEET_BERRIES), "Crown of Thorns", "Dornenkrone", "the Thorn Queen", "die Dornenkönigin"},
                {ModEntities.MINOTAUR, io.github.sirschrolli.kingdomsatwar.registry.Adventures.LABRYS, "Ariadne's Thread", "Ariadnes Faden",
                        "Asterion, the Minotaur", "Asterion, den Minotaurus"},
                // das Sandgrab (3.3.3)
                {ModEntities.JACKAL_WARDEN, vanilla(Items.CHISELED_SANDSTONE), "Weighed and Found Wanting", "Gewogen und zu leicht befunden",
                        "the Jackal Warden", "den Schakalwächter"},
                {ModEntities.SAND_PHARAOH, io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.SAND_PHARAOH_TROPHY, "The Pharaoh's Curse",
                        "Der Fluch des Pharaos", "the Sand Pharaoh", "den Sandpharao"},
                // das Spinnennest (3.3.4)
                {ModEntities.SPIDER_KNIGHT, vanilla(Items.COBWEB), "Unhorsed", "Aus dem Sattel gehoben", "the Spider Knight", "den Spinnenritter"},
                {ModEntities.SPIDER_QUEEN, io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.SPIDER_QUEEN_TROPHY, "Long Live the Queen?",
                        "Lang lebe die Königin?", "the Spider Queen", "die Spinnenkönigin"},
                // die Pilzhöhle (3.3.5)
                {ModEntities.FUNGAL_COLOSSUS, vanilla(Items.BROWN_MUSHROOM_BLOCK), "Mushroom Picking", "In die Pilze gegangen",
                        "the Fungal Colossus", "den Pilzkoloss"},
                {ModEntities.MYCELIUM_MOTHER, io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.MYCELIUM_MOTHER_TROPHY, "Unravelled",
                        "Aufgedröselt", "the Mycelium Mother", "die Myzelmutter"},
                // das Uhrwerk (3.3.6)
                {ModEntities.BRASS_SENTINEL, vanilla(Items.PISTON), "Out of Steam", "Dampf abgelassen", "the Brass Sentinel",
                        "den Messingwächter"},
                {ModEntities.CLOCKMAKER, io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.CLOCKMAKER_TROPHY, "Time's Up",
                        "Die Zeit ist abgelaufen", "the Clockmaker", "den Uhrmacher"},
                // der Totenacker (3.5.0)
                {io.github.sirschrolli.kingdomsatwar.registry.Foes.NECROMANCER, vanilla(Items.DYED_CANDLE.green()), "Back to the Grave",
                        "Zurück ins Grab", "Malachor, the Necromancer", "Malachor, den Nekromanten"},
                // die Zyklopeninsel (3.5.1)
                {io.github.sirschrolli.kingdomsatwar.registry.Foes.CYCLOPS, vanilla(Items.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE)),
                        "The Giant Falls", "Der Riese fällt",
                        "Polyphemus, the Cyclops", "Polyphem, den Zyklopen"},
                {io.github.sirschrolli.kingdomsatwar.registry.Foes.WILD_HUNTSMAN, vanilla(Items.GOAT_HORN), "Halali", "Halali",
                        "the Wild Huntsman", "den Wilden Jäger"},
                // der schlafende Hügel (2.0)
                {io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities.URKRIECHER, vanilla(Items.OAK_SAPLING), "The Hill Has Eyes", "Der Hügel hat Augen",
                        "the Elder Creepling", "den Urkriecher"}};
        B firstMini = node("bosses/miniboss", "bosses/root", vanilla(Items.IRON_SWORD)).any();
        for (Object[] m : minis) {
            @SuppressWarnings("unchecked")
            Supplier<? extends EntityType<?>> type = (Supplier<? extends EntityType<?>>) m[0];
            firstMini.when(id(type), p -> p.kill(type.get()));
        }
        firstMini.text("Small but Mean", "Klein, aber gemein", "Defeat a mini-boss", "Besiege einen Mini-Boss");
        B allMinis = node("bosses/miniboss_all", "bosses/miniboss", vanilla(Items.GOLDEN_SWORD)).challenge();
        for (Object[] m : minis) {
            @SuppressWarnings("unchecked")
            Supplier<? extends EntityType<?>> type = (Supplier<? extends EntityType<?>>) m[0];
            @SuppressWarnings("unchecked")
            Supplier<? extends ItemLike> icon = (Supplier<? extends ItemLike>) m[1];
            node("bosses/" + id(type), "bosses/miniboss", icon).when("killed", p -> p.kill(type.get()))
                    .text((String) m[2], (String) m[3], "Defeat " + m[4], "Besiege " + m[5]);
            allMinis.when(id(type), p -> p.kill(type.get()));
        }
        allMinis.text("Mini-Boss Hunter", "Mini-Boss-Jäger", "Defeat every mini-boss", "Besiege jeden Mini-Boss");
        // die Magier der Elemente
        String[][] mages = {
                {"fire", "Burnt Out", "Ausgebrannt", "Ignatius, the fire mage", "Ignatius, den Feuermagier"},
                {"ice", "Out in the Cold", "Eiskalt erwischt", "Isolde, the ice mage", "Isolde, die Eismagierin"},
                {"lightning", "Short Circuit", "Kurzschluss", "Fulgor, the lightning mage", "Fulgor, den Blitzmagier"},
                {"nature", "Wilted", "Verwelkt", "Sylvana, the nature mage", "Sylvana, die Naturmagierin"},
                {"earth", "Dust to Dust", "Zu Staub", "Gorvan, the earth mage", "Gorvan, den Erdmagier"},
                {"water", "Dried Up", "Ausgetrocknet", "Marena, the water mage", "Marena, die Wassermagierin"}};
        B firstMage = node("bosses/mage", "bosses/root", vanilla(Items.ENCHANTED_BOOK)).goal().any();
        B allMages = node("bosses/mage_all", "bosses/mage", ModItems.AETHERIT_STAFF).challenge();
        for (String[] m : mages) {
            DragonType type = DragonType.valueOf(m[0].toUpperCase(Locale.ROOT));
            firstMage.when(m[0], p -> p.kill(ModEntities.MAGES.get(type).get()));
            allMages.when(m[0], p -> p.kill(ModEntities.MAGES.get(type).get()));
        }
        firstMage.text("Spellbreaker", "Bannbrecher", "Defeat a mage of the elements in their tower", "Besiege einen Magier der Elemente in seinem Turm");
        for (String[] m : mages) {
            DragonType type = DragonType.valueOf(m[0].toUpperCase(Locale.ROOT));
            node("bosses/mage_" + m[0], "bosses/mage", ModBlocks.DRAGON_EGGS.get(type)).goal()
                    .when("killed", p -> p.kill(ModEntities.MAGES.get(type).get()))
                    .text(m[1], m[2], "Defeat " + m[3], "Besiege " + m[4]);
        }
        allMages.text("Archmage's Bane", "Schrecken der Erzmagier", "Defeat all six mages of the elements", "Besiege alle sechs Magier der Elemente");
        // die großen Gegner in Gruppen
        group("sea", vanilla(Items.NAUTILUS_SHELL), "Lords of the Deep", "Herren der Tiefe", "Defeat a lord of the deep", "Besiege einen Herrn der Tiefe",
                new Object[][] {
                        {ModEntities.KRAKEN, vanilla(Items.INK_SAC), "Release the Kraken!", "Der Kraken", "the Kraken", "den Kraken"},
                        {ModEntities.REEF_COLOSSUS, vanilla(Items.BRAIN_CORAL_BLOCK), "Shell Shock", "Schalentier", "Karkinos, the Reef Colossus",
                                "Karkinos, den Riffkoloss"},
                        {ModEntities.SEA_WITCH, vanilla(Items.PRISMARINE_SHARD), "Sea Change", "Gezeitenwechsel", "the Sea Witch", "die Meerhexe"},
                        {ModEntities.ELDER_GUARDIAN, vanilla(Items.PRISMARINE_CRYSTALS), "Old Guard", "Alte Wache", "an ancient reef warden",
                                "einen Uralten Riffwächter"}});
        group("wild", vanilla(Items.MOSSY_COBBLESTONE), "Wild Legends", "Wilde Legenden", "Defeat a legend of the wild", "Besiege eine Legende der Wildnis",
                new Object[][] {
                        {ModEntities.STONE_KEEPER, vanilla(Items.CHISELED_STONE_BRICKS), "Set in Stone", "In Stein gemeißelt", "the Stone Keeper",
                                "den Steinhüter"},
                        {ModEntities.ANNI_TROLL, ModItems.TROLL_CLUB, "Fatal Error", "Systemabsturz", "Anni the Troll", "Anni den Troll"},
                        {ModEntities.QUETZARA, vanilla(Items.FEATHER), "Feathered and Fallen", "Gefedert und gefallen", "Quetzara, the Feathered Serpent",
                                "Quetzara, die Gefiederte Schlange"},
                        {ModEntities.VENTOR, vanilla(Items.WIND_CHARGE), "Calm Winds", "Windstille", "Ventor, Gladiator of the Winds",
                                "Ventor, den Gladiator der Winde"},
                        {ModEntities.MOTH_QUEEN, vanilla(Items.GLOW_BERRIES), "Lights Out", "Licht aus", "Noctua, the Moth Queen",
                                "Noctua, die Mottenkönigin"},
                        {io.github.sirschrolli.kingdomsatwar.registry.Iridia.IRIDIA, io.github.sirschrolli.kingdomsatwar.registry.Iridia.SCALE, "The Butterfly Effect", "Schmetterlingseffekt",
                                "Iridia, the Thousand-Coloured", "Iridia, die Tausendfarbige"}});
        group("fire", vanilla(Items.BLAZE_POWDER), "Fire and Ash", "Feuer und Asche", "Defeat a master of fire", "Besiege einen Meister des Feuers",
                new Object[][] {
                        {ModEntities.IGNARA, vanilla(Items.FIRE_CHARGE), "Extinguished", "Gelöscht", "Ignara, the Flame Priestess",
                                "Ignara, die Flammenpriesterin"},
                        {ModEntities.GLUTSCHMIED, vanilla(Items.ANVIL), "Forged in Fire", "Im Feuer geschmiedet", "Malleus, the Ember Smith",
                                "Malleus, den Glutschmied"},
                        {ModEntities.WITHER, vanilla(Items.NETHER_STAR), "King of Ashes", "König der Asche", "the Ash King",
                                "den Aschenkönig"}});
        group("stars", vanilla(Items.AMETHYST_SHARD), "Starfall", "Sternenfall", "Defeat a power of the stars", "Besiege eine Macht der Sterne",
                new Object[][] {
                        {ModEntities.STAR_WEAVER, vanilla(Items.STRING), "Unravelled", "Aufgeribbelt", "the Star Weaver", "die Sternenweberin"},
                        {ModEntities.ASTERIA, vanilla(Items.FIREWORK_STAR), "Shooting Star", "Sternschnuppe", "Asteria, the Star Rider",
                                "Asteria, die Sternenreiterin"},
                        {ModEntities.PHASMOR, vanilla(Items.ENDER_PEARL), "Out of Phase", "Aus dem Takt", "Phasmor, the Voidwalker King",
                                "Phasmor, den Leerwandlerkönig"},
                        {ModEntities.HOUR_WARDEN, vanilla(Items.CLOCK), "Time's Up", "Die Zeit ist um", "the Hour Warden", "den Stundenwächter"},
                        {ModEntities.SORDIN, vanilla(Items.NOTE_BLOCK), "The Sound of Silence", "Klang der Stille", "Sordin, the Cantor of Silence",
                                "Sordin, den Kantor der Stille"},
                        {ModEntities.SOUL_SHEPHERD, vanilla(Items.SOUL_LANTERN), "Lost Sheep", "Verlorene Schafe", "the Soul Shepherd",
                                "den Seelenhirten"},
                        {ModEntities.MISS_MYSTIK, vanilla(Items.RABBIT_FOOT), "Curtain Call", "Vorhang zu", "MissMystik, the Fae Illusionist",
                                "MissMystik, die Feen-Zauberkünstlerin"}});
        group("depths", vanilla(Items.SCULK), "From the Depths", "Aus der Tiefe", "Defeat an ancient foe", "Besiege einen uralten Feind",
                new Object[][] {
                        {ModEntities.WARDEN, vanilla(Items.ECHO_SHARD), "Silent Steps", "Leise Schritte", "a Deep Warden",
                                "einen Tiefenhüter"},
                        {(Supplier<EntityType<?>>) () -> EntityTypes.ENDER_DRAGON, vanilla(Items.DRAGON_EGG), "Free the End", "Befreie das End", "the Ender Dragon",
                                "den Enderdrachen"}});
        // die letzten Gegner: der Zerbrochene König, der Weltenfresser, der Schöpfer
        node("bosses/shattered_king", "bosses/root", vanilla(Items.GOLDEN_HELMET)).challenge()
                .when("killed", p -> p.kill(ModEntities.SHATTERED_KING.get()))
                .text("The Crown Shatters", "Die Krone zerbricht", "Defeat the Shattered King", "Besiege den Zerbrochenen König");
        node("bosses/world_eater", "bosses/shattered_king", vanilla(Items.GRASS_BLOCK)).challenge()
                .when("killed", p -> p.kill(ModEntities.WORLD_EATER.get()))
                .text("Saviour of Worlds", "Retter der Welten", "Defeat the World-Eater", "Besiege den Weltenfresser");
        node("bosses/schrolli", "bosses/world_eater", vanilla(Items.COMMAND_BLOCK)).challenge().hidden()
                .when("killed", p -> p.kill(ModEntities.SCHROLLI.get()))
                .text("Creator's End", "Gegen den Schöpfer", "Defeat Schrolli the Creator", "Besiege Schrolli den Schöpfer");
    }

    /** Eine Gruppe großer Gegner: der erste Sieg öffnet sie, darunter jeder einzeln. */
    private static void group(String name, Supplier<? extends ItemLike> icon, String en, String de, String enDesc, String deDesc, Object[][] foes) {
        B first = node("bosses/" + name, "bosses/root", icon).goal().any();
        for (Object[] f : foes) {
            @SuppressWarnings("unchecked")
            Supplier<? extends EntityType<?>> type = (Supplier<? extends EntityType<?>>) f[0];
            first.when(id(type), p -> p.kill(type.get()));
        }
        first.text(en, de, enDesc, deDesc);
        for (Object[] f : foes) {
            @SuppressWarnings("unchecked")
            Supplier<? extends EntityType<?>> type = (Supplier<? extends EntityType<?>>) f[0];
            @SuppressWarnings("unchecked")
            Supplier<? extends ItemLike> foeIcon = (Supplier<? extends ItemLike>) f[1];
            node("bosses/" + id(type), "bosses/" + name, foeIcon).goal().when("killed", p -> p.kill(type.get()))
                    .text((String) f[2], (String) f[3], "Defeat " + f[4], "Besiege " + f[5]);
        }
    }

    private static String id(Supplier<? extends EntityType<?>> type) {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type.get()).getPath();
    }

    // =====================================================================================
    // Abenteuer
    // =====================================================================================

    private static void adventure() {
        root("adventure/root", vanilla(Items.FILLED_MAP), "moss").text("Adventure Calls", "Das Abenteuer ruft",
                "Wonders, ruins and treasures all over the world", "Wunder, Ruinen und Schätze überall in der Welt");
        Object[][] sites = {
                {"crypt", vanilla(Items.BONE_BLOCK), "Crypt Raider", "Gruftplünderer", "Enter a crypt", "Betritt eine Gruft"},
                {"dwarf_hall", vanilla(Items.IRON_PICKAXE), "Under the Mountain", "Unter dem Berg", "Find a hall of the dwarves",
                        "Finde eine Halle der Zwerge"},
                {"brood_grotto", vanilla(Items.COBWEB), "Spider's Den", "Im Spinnennest", "Find a brood grotto", "Finde eine Brutgrotte"},
                {"buried_abbey", vanilla(Items.CANDLE), "Buried Faith", "Verschüttete Abtei", "Find a buried abbey", "Finde eine verschüttete Abtei"},
                {"sunken_temple", vanilla(Items.PRISMARINE_BRICKS), "Sunken", "Versunken", "Find a sunken temple", "Finde einen versunkenen Tempel"},
                {"serpent_temple", vanilla(Items.MOSSY_STONE_BRICKS), "Temple of the Serpent", "Tempel der Schlange", "Find the temple of the serpent",
                        "Finde den Tempel der Schlange"},
                {"robber_castle", ModItems.STEEL_SWORD, "Robbers' Nest", "Räubernest", "Find the castle of the robber knight",
                        "Finde die Burg des Raubritters"},
                {"fallen_star", vanilla(Items.NETHER_STAR), "Starstruck", "Vom Himmel gefallen", "Find a fallen star", "Finde einen gefallenen Stern"},
                {"alchemist_tower", vanilla(Items.BREWING_STAND), "Alchemy", "Alchemie", "Find an alchemist's tower", "Finde einen Alchemistenturm"},
                {"witch_tree", vanilla(Items.CAULDRON), "Witching Hour", "Hexenstunde", "Find a witch tree", "Finde einen Hexenbaum"},
                {"lighthouse", vanilla(Items.LANTERN), "Guiding Light", "Leuchtfeuer", "Find a lighthouse", "Finde einen Leuchtturm"},
                {"galleon", vanilla(Items.OAK_BOAT), "Shipwrecked", "Schiffbruch", "Find a sunken galleon", "Finde eine versunkene Galeone"},
                {"hunting_lodge", vanilla(Items.BOW), "Tally-Ho", "Halali", "Find a hunting lodge", "Finde eine Jagdhütte"},
                {"trial_arena", vanilla(Items.TRIAL_KEY), "Arena Champion", "Arenakämpfer", "Find a trial arena", "Finde eine Prüfungsarena"},
                {"crystal_grotto", vanilla(Items.AMETHYST_CLUSTER), "Geode Explorer", "Geodenforscher", "Find a crystal grotto deep underground",
                        "Finde eine Kristallgrotte tief unter der Erde"},
                {"forgotten_vault", vanilla(Items.IRON_BARS), "Forgotten, Not Lost", "Vergessen, nicht verloren",
                        "Find a forgotten vault deep underground", "Finde ein vergessenes Gewölbe tief unter der Erde"},
                {"labyrinth", vanilla(Items.OAK_LEAVES), "Amazed", "Verirrt", "Find a labyrinth", "Finde ein Labyrinth"},
                {"deep_dungeon", vanilla(Items.IRON_CHAIN), "Into the Depths", "Hinab in die Tiefe", "Find a deep dungeon",
                        "Finde einen Tiefen Kerker"},
                {"pirate_ship", io.github.sirschrolli.kingdomsatwar.registry.Adventures.CUTLASS, "Jolly Roger", "Totenkopfflagge",
                        "Find a pirate ship", "Finde ein Piratenschiff"},
                {"pirate_bay", io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RUM, "Yo Ho Ho", "Jo-ho-ho", "Find a pirate bay",
                        "Finde eine Piratenbucht"},
                {"treasure_isle", vanilla(Items.BURIED_TREASURE_MAP), "X Marks the Spot", "X markiert die Stelle", "Find a treasure isle",
                        "Finde eine Schatzinsel"},
                {"trap_temple", io.github.sirschrolli.kingdomsatwar.registry.TempleGear.DART_WALL, "Watch Your Step", "Vorsicht, Stufe!",
                        "Find a trap temple in the desert", "Finde einen Fallentempel in der Wüste"}};
        B wanderer = node("adventure/wanderer", "adventure/root", ModItems.WAYSTONE_COMPASS).challenge();
        for (Object[] s : sites) {
            String structure = (String) s[0];
            @SuppressWarnings("unchecked")
            Supplier<? extends ItemLike> icon = (Supplier<? extends ItemLike>) s[1];
            node("adventure/" + structure, "adventure/root", icon).when("visited", p -> p.visit(structure))
                    .text((String) s[2], (String) s[3], (String) s[4], (String) s[5]);
            wanderer.when(structure, p -> p.visit(structure));
        }
        wanderer.text("Seen It All", "Alles gesehen", "Find all of these wonders", "Finde alle diese Wunder");
        // der Tiefe Kerker (3.1.2): bis auf die tiefste Ebene (das meldet DeepDungeonWatch)
        node("adventure/deep_dungeon_bottom", "adventure/deep_dungeon", vanilla(Items.SOUL_LANTERN)).goal().when("bottom", p -> granted())
                .text("Rock Bottom", "Bis auf den Grund", "Reach the deepest level of a deep dungeon",
                        "Erreiche die tiefste Ebene eines Tiefen Kerkers");
        // die Piraten (3.1.3): den Kapitän besiegen; den Schatz der Schatzinsel ausgraben (das meldet PirateEvents)
        node("adventure/pirate_captain", "adventure/pirate_ship", vanilla(Items.SPYGLASS))
                .when("captain", p -> p.kill(ModEntities.PIRATE_CAPTAIN.get()))
                .text("Keelhauled", "Kielgeholt", "Defeat a pirate captain", "Besiege einen Piratenkapitän");
        node("adventure/pirate_treasure", "adventure/treasure_isle", vanilla(Items.HEART_OF_THE_SEA)).goal().when("treasure", p -> granted())
                .text("Dead Men Tell No Tales", "Tote reden nicht", "Dig up the treasure of a treasure isle",
                        "Grabe den Schatz einer Schatzinsel aus");
        // die Spiegelwelt (3.2.2): durch einen alten Spiegel treten; den Schatz eines Spiegelsaals heben (das meldet MirrorWorlds) –
        // bewusst nicht unter den Wundern des Wanderers, dafür sind die Spiegel zu selten
        node("adventure/mirror_realm", "adventure/root", io.github.sirschrolli.kingdomsatwar.registry.Mirrors.ANCIENT_MIRROR)
                .when("entered", p -> p.enter(io.github.sirschrolli.kingdomsatwar.mirror.MirrorRealm.LEVEL))
                .text("Mirror, Mirror", "Spieglein, Spieglein", "Step through an ancient mirror", "Tritt durch einen alten Spiegel");
        node("adventure/mirror_treasure", "adventure/mirror_realm", io.github.sirschrolli.kingdomsatwar.registry.Mirrors.MIRROR_SHARD).challenge()
                .when("treasure", p -> granted())
                .text("Who's the Fairest of Them All?", "Wer ist die Schönste im ganzen Land?",
                        "Defeat your own reflections and claim the treasure of a mirror island",
                        "Besiege deine eigenen Spiegelbilder und hebe den Schatz einer Spiegelinsel");
        // Geheimgänge (3.2.3): einen Geheimgang mit einem verborgenen Schalter öffnen (das meldet der Schalter)
        node("adventure/secret_passage", "adventure/root", io.github.sirschrolli.kingdomsatwar.registry.Secrets.LOOSE_BOOK)
                .when("opened", p -> granted())
                .text("Open Sesame!", "Sesam, öffne dich!", "Open a secret passage with a hidden switch",
                        "Öffne einen Geheimgang mit einem verborgenen Schalter");
        // die Dungeons (3.2.5): durch einen Schlund hinab; den Endgegner besiegen; lebend und mit Beute heimkehren (das meldet DungeonWorlds)
        node("adventure/dungeon", "adventure/root", io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.VAULT_KEY)
                .when("entered", p -> granted())
                .text("Into the Depths", "Hinab ins Dunkel", "Step through the maw of a dungeon", "Tritt durch den Schlund eines Dungeons");
        node("adventure/dungeon_loot", "adventure/dungeon", io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.GOLDEN_CHALICE)
                .when("escaped", p -> granted())
                .text("Out with the Loot", "Mit heiler Haut", "Leave a dungeon alive, carrying treasure from its chests",
                        "Verlasse einen Dungeon lebend – mit Schätzen aus seinen Truhen");
        node("adventure/dungeon_boss", "adventure/dungeon", io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.CRYPT_KING_TROPHY)
                .challenge().when("slain", p -> granted())
                .text("Master of the Dungeon", "Herr des Dungeons", "Defeat the final foe of a dungeon and open its treasure vault",
                        "Besiege den Endgegner eines Dungeons und öffne seine Schatzkammer");
        // Manuel der Dungeon Master (3.2.8): auf der höchsten Stufe am Ende des Dungeons besiegt (das meldet er selbst)
        node("adventure/dungeon_master", "adventure/dungeon_boss", io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.MASTER_DIE)
                .challenge().when("slain", p -> granted())
                .text("Natural Twenty", "Natürliche Zwanzig", "Make a dungeon as hard as it gets – and defeat Manuel the Dungeon Master at its end",
                        "Mach einen Dungeon so schwer es geht – und besiege an seinem Ende Manuel den Dungeon Master");
        // der Fallentempel (3.3.0): das goldene Idol vom Altar nehmen (das meldet das Idol)
        node("adventure/golden_idol", "adventure/trap_temple", io.github.sirschrolli.kingdomsatwar.registry.TempleGear.GOLDEN_IDOL).goal()
                .when("taken", p -> granted())
                .text("The Golden Idol", "Das goldene Idol", "Take the golden idol from the altar of a trap temple",
                        "Nimm das goldene Idol vom Altar eines Fallentempels");
        // die Archäologie (3.3.9): eine Ausgrabung finden, eine Tontafel freilegen, die Krone der alten Könige zusammenfügen – bewusst
        // nicht unter den Wundern des Wanderers
        node("adventure/dig_site", "adventure/root", vanilla(Items.BRUSH)).when("visited", p -> p.visit("dig_site"))
                .text("Layers of Time", "Schichten der Zeit", "Find a dig site of the old kingdoms", "Finde eine Ausgrabung der alten Königreiche");
        node("adventure/clay_tablet", "adventure/dig_site", io.github.sirschrolli.kingdomsatwar.registry.Archaeology.CLAY_TABLET)
                .when("tablet", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.CLAY_TABLET.get()))
                .text("Written in Clay", "In Ton geschrieben", "Brush a clay tablet free from the earth",
                        "Lege mit dem Pinsel eine Tontafel frei");
        node("adventure/ancient_crown", "adventure/dig_site", io.github.sirschrolli.kingdomsatwar.registry.Archaeology.ANCIENT_CROWN).challenge()
                .when("crown", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.ANCIENT_CROWN.get()))
                .text("Heir of the Old Kings", "Erbe der alten Könige", "Join the four pieces of the crown of the old kings",
                        "Füge die vier Bruchstücke der Krone der alten Könige zusammen");
        // die verschollene Expedition (3.3.10): das Basislager finden; der Spur bis zum letzten Lager folgen (das meldet ExpeditionTrails)
        node("adventure/expedition", "adventure/root", io.github.sirschrolli.kingdomsatwar.registry.Expeditions.EXPEDITION_NOTE)
                .when("visited", p -> p.visit("expedition"))
                .text("On Aldric's Trail", "Auf Aldrics Spuren", "Find the base camp of the lost expedition",
                        "Finde das Basislager der verschollenen Expedition");
        node("adventure/last_diary", "adventure/expedition", vanilla(Items.WRITTEN_BOOK)).goal().when("found", p -> granted())
                .text("The Last Diary", "Das letzte Tagebuch", "Follow the lost expedition to its last camp",
                        "Folge der verschollenen Expedition bis zu ihrem letzten Lager");
        // das Geisterdorf (3.3.11): finden; alle fünf Geister bis zum Ende anhören (das meldet GhostStories); die Glocke für sie läuten
        // (das meldet GhostBell)
        node("adventure/ghost_village", "adventure/root", vanilla(Items.CARVED_PUMPKIN))
                .when("visited", p -> p.visit("ghost_village"))
                .text("Where the Mist Dwells", "Wo der Nebel wohnt", "Find a ghost village", "Finde ein Geisterdorf");
        node("adventure/ghost_stories", "adventure/ghost_village", vanilla(Items.SOUL_LANTERN)).when("heard", p -> granted())
                .text("Ghost Stories", "Geistergeschichten", "Hear all five ghosts of a ghost village tell their story at night",
                        "Höre nachts alle fünf Geister eines Geisterdorfs ihre Geschichte erzählen");
        node("adventure/ghost_rest", "adventure/ghost_stories", vanilla(Items.BELL)).goal().when("rested", p -> granted())
                .text("Rest in Peace", "Ruhe in Frieden", "Ring the bell at night so that the ghosts of the village find rest",
                        "Läute nachts die Glocke, damit die Geister des Dorfs Ruhe finden");
        // der Basilisk (3.4.0): seinen Brunnen finden; ihm mit dem Schild den eigenen Blick zurückwerfen (das meldet er selbst); ihn
        // besiegen
        node("adventure/basilisk_well", "adventure/root", vanilla(Items.IRON_CHAIN)).when("visited", p -> p.visit("basilisk_well"))
                .text("Don't Look Down", "Nicht hinabsehen", "Find the well of a basilisk", "Finde den Brunnen eines Basilisken");
        node("adventure/basilisk_mirror", "adventure/basilisk_well", vanilla(Items.SHIELD)).goal().when("mirrored", p -> granted())
                .text("Mirror, Mirror", "Spieglein, Spieglein", "Turn a basilisk to stone by throwing its own gaze back with your shield",
                        "Wirf einem Basilisken mit dem Schild seinen eigenen Blick zurück, bis er zu Stein wird");
        node("adventure/basilisk", "adventure/basilisk_well", io.github.sirschrolli.kingdomsatwar.registry.Legends.BASILISK_EYE)
                .when("killed", p -> p.kill(io.github.sirschrolli.kingdomsatwar.registry.Legends.BASILISK.get()))
                .text("King of Serpents", "Der König der Schlangen", "Defeat a basilisk", "Besiege einen Basilisken");
        // der Totenacker (3.5.0): einen finden (den Nekromanten zu besiegen steht bei den Bezwingern)
        node("adventure/graveyard", "adventure/root", vanilla(Items.SKELETON_SKULL)).when("visited", p -> p.visit("graveyard"))
                .text("Where the Dead Sleep", "Wo die Toten schlafen", "Find a forsaken graveyard", "Finde einen Totenacker");
        // die Zyklopeninsel (3.5.1): eine finden; den Zyklopen blenden (das meldet er selbst)
        node("adventure/cyclops_isle", "adventure/root", vanilla(Items.MOSSY_COBBLESTONE)).when("visited", p -> p.visit("cyclops_isle"))
                .text("The Lonely Isle", "Die einsame Insel", "Find the island of the Cyclops", "Finde die Insel des Zyklopen");
        node("adventure/nobody", "adventure/cyclops_isle", vanilla(Items.ARROW)).goal().when("blinded", p -> granted())
                .text("My Name Is Nobody", "Mein Name ist Niemand", "Blind the Cyclops", "Blende den Zyklopen");
        // die Wahrsagerin (3.6.1): ihr Zelt finden; sich die Karten legen lassen; eine Fluchkarte ziehen; alle zwölf Karten ziehen
        // (die drei letzten meldet die Lesung selbst)
        node("adventure/fortune_tent", "adventure/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Fortune.CRYSTAL_BALL.get())
                .when("visited", p -> p.visit("fortune_tent"))
                .text("Behind the Velvet Curtain", "Hinter dem Samtvorhang", "Find a fortune teller's tent", "Finde das Zelt einer Wahrsagerin");
        node("adventure/tarot", "adventure/fortune_tent",
                () -> io.github.sirschrolli.kingdomsatwar.registry.Fortune.card(io.github.sirschrolli.kingdomsatwar.fortune.TarotCard.STAR).get())
                .when("reading", p -> granted())
                .text("What the Cards Say", "Was die Karten sagen", "Have a fortune teller read your cards",
                        "Lass dir von einer Wahrsagerin die Karten legen");
        // die verfluchten Gegenstände (3.6.3)
        node("adventure/cursed_item", "adventure/root", vanilla(Items.WITHER_ROSE))
                .when("cursed", p -> granted())
                .text("Strong, but Cursed", "Stark, aber verflucht", "Wield or wear a cursed item", "Führe oder trage einen verfluchten Gegenstand");
        node("adventure/curse_lifted", "adventure/cursed_item", vanilla(Items.BELL)).goal()
                .when("lifted", p -> granted())
                .text("The Curse Is Broken", "Der Fluch ist gebrochen", "Have a priest lift a curse", "Lass einen Priester einen Fluch lösen");
        // die Sternbilder (3.6.4): eines durchs Fernrohr finden; alle finden (seit 3.7.3 achtzehn); seit 3.7.3 zwei in derselben Nacht
        // (alles meldet das Sternschauen selbst)
        node("adventure/constellation", "adventure/root", vanilla(Items.SPYGLASS)).when("found", p -> granted())
                .text("Written in the Stars", "In den Sternen geschrieben", "Find a constellation through a spyglass at night",
                        "Finde nachts durch ein Fernrohr ein Sternbild");
        B stars = node("adventure/all_constellations", "adventure/constellation",
                () -> io.github.sirschrolli.kingdomsatwar.registry.Starlore.STAR_CHART.get()).challenge();
        for (io.github.sirschrolli.kingdomsatwar.sky.Constellation constellation : io.github.sirschrolli.kingdomsatwar.sky.Constellation.values()) {
            stars.when(constellation.id(), p -> granted());
        }
        stars.text("Stargazer", "Sterndeuter", "Find all eighteen constellations", "Finde alle achtzehn Sternbilder");
        node("adventure/star_hour", "adventure/constellation", vanilla(Items.AMETHYST_CLUSTER)).goal()
                .when("found", p -> granted())
                .text("A Night of Stars", "Sternstunde", "Find two constellations in the same night", "Finde in derselben Nacht zwei Sternbilder");
        node("adventure/cursed_card", "adventure/tarot",
                () -> io.github.sirschrolli.kingdomsatwar.registry.Fortune.card(io.github.sirschrolli.kingdomsatwar.fortune.TarotCard.TOWER).get())
                .when("cursed", p -> granted())
                .text("Ill-Starred", "Unter keinem guten Stern", "Draw a curse card", "Zieh eine Fluchkarte");
        B deck = node("adventure/full_deck", "adventure/tarot",
                () -> io.github.sirschrolli.kingdomsatwar.registry.Fortune.card(io.github.sirschrolli.kingdomsatwar.fortune.TarotCard.MAGICIAN).get())
                .challenge();
        for (io.github.sirschrolli.kingdomsatwar.fortune.TarotCard card : io.github.sirschrolli.kingdomsatwar.fortune.TarotCard.values()) {
            deck.when(card.id(), p -> granted());
        }
        deck.text("The Whole Deck", "Das ganze Blatt", "Draw each of the twelve tarot cards at least once",
                "Zieh jede der zwölf Tarotkarten mindestens einmal");
        // die Wilde Jagd (3.5.2): sie sehen; sie über sich hinwegziehen lassen, ohne dass sie einen wittert (beides meldet der Jäger)
        node("adventure/wild_hunt", "adventure/root", vanilla(Items.GOAT_HORN)).when("seen", p -> granted())
                .text("The Wild Hunt", "Die Wilde Jagd", "See the Wild Hunt ride across the stormy sky",
                        "Sieh die Wilde Jagd über den Sturmhimmel ziehen");
        node("adventure/lie_low", "adventure/wild_hunt", vanilla(Items.LEATHER_HELMET)).goal().when("passed", p -> granted())
                .text("Heads Down!", "Kopf runter!", "Let the Wild Hunt pass over you without being noticed",
                        "Lass die Wilde Jagd über dich hinwegziehen, ohne dass sie dich wittert");
        // die Mimik (3.4.1): eine besiegen; eine mit Gold zähmen (das meldet sie selbst)
        node("adventure/mimic", "adventure/root", vanilla(Items.CHEST))
                .when("killed", p -> p.kill(io.github.sirschrolli.kingdomsatwar.registry.Legends.MIMIC.get()))
                .text("The Chest Bites!", "Die Truhe beißt!", "Defeat a mimic", "Besiege eine Mimik");
        node("adventure/mimic_tame", "adventure/mimic", vanilla(Items.GOLD_INGOT)).goal().when("tamed", p -> granted())
                .text("Eats Out of Your Hand", "Frisst aus der Hand", "Tame a mimic with gold", "Zähme eine Mimik mit Gold");
        // der Kobold (3.4.2): einen erwischen
        node("adventure/kobold", "adventure/root", vanilla(Items.TORCH))
                .when("killed", p -> p.kill(io.github.sirschrolli.kingdomsatwar.registry.Legends.KOBOLD.get()))
                .text("Stop, Thief!", "Haltet den Dieb!", "Catch a kobold – and get back what it stole",
                        "Erwische einen Kobold – und hol dir zurück, was er gestohlen hat");
        // der Yeti (3.4.3): einen besiegen; einen mit seinem eigenen Eisbrocken treffen (das meldet der Brocken selbst)
        node("adventure/yeti", "adventure/root", io.github.sirschrolli.kingdomsatwar.registry.Legends.ICE_CHUNK_ITEM)
                .when("killed", p -> p.kill(io.github.sirschrolli.kingdomsatwar.registry.Legends.YETI.get()))
                .text("The Abominable Snowman", "Der abscheuliche Schneemensch", "Defeat a yeti", "Besiege einen Yeti");
        node("adventure/yeti_return", "adventure/yeti", vanilla(Items.SNOWBALL)).goal().when("returned", p -> granted())
                .text("Return to Sender", "Zurück an den Absender", "Hit a yeti with one of its own ice chunks",
                        "Triff einen Yeti mit einem seiner eigenen Eisbrocken");
        // das Mammut (3.4.4): eines zähmen; mit einem Ansturm drei Feinde auf einmal niedertrampeln (das meldet das Mammut selbst)
        node("adventure/mammoth", "adventure/root", vanilla(Items.SADDLE))
                .when("tamed", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.Legends.MAMMOTH.get()))
                .text("The Gentle Giant", "Der sanfte Riese", "Tame a mammoth", "Zähme ein Mammut");
        node("adventure/mammoth_stampede", "adventure/mammoth", vanilla(Items.ZOMBIE_HEAD)).goal().when("trampled", p -> granted())
                .text("Stampede!", "Ansturm!", "Trample three foes in a single charge of your mammoth",
                        "Trample mit einem einzigen Ansturm deines Mammuts drei Feinde nieder");
        // die Riesenschildkröte (3.4.5): eine zähmen; auf ihr tief abtauchen (das meldet die Schildkröte selbst)
        node("adventure/giant_turtle", "adventure/root", vanilla(Items.SEAGRASS))
                .when("tamed", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.Legends.GIANT_TURTLE.get()))
                .text("Shell Ride", "Panzerfahrt", "Tame a giant turtle", "Zähme eine Riesenschildkröte");
        node("adventure/giant_turtle_dive", "adventure/giant_turtle", vanilla(Items.HEART_OF_THE_SEA)).goal().when("dove", p -> granted())
                .text("Into the Deep", "Abgetaucht", "Ride a giant turtle twenty blocks below the surface of the sea",
                        "Reite auf einer Riesenschildkröte zwanzig Blöcke unter den Meeresspiegel");
        // die Zentauren (3.4.6): Freund eines Trupps werden; befreundete Zentauren erlegen ein Monster, das hinter einem her war (das
        // melden die Zentauren selbst)
        node("adventure/centaur_friend", "adventure/root", vanilla(Items.GOLDEN_CARROT)).when("befriended", p -> granted())
                .text("Friend of the Steppe", "Freund der Steppe", "Give a band of centaurs a golden carrot",
                        "Schenke einem Trupp Zentauren eine goldene Karotte");
        node("adventure/centaur_rescue", "adventure/centaur_friend", vanilla(Items.BOW)).goal().when("rescued", p -> granted())
                .text("Covering Fire", "Rückendeckung", "Have friendly centaurs shoot down a monster that was after you",
                        "Lass befreundete Zentauren ein Monster erlegen, das es auf dich abgesehen hatte");
        // das Trüffelschwein (3.4.7): eines zähmen; mit ihm eine Trüffel finden (das meldet das Schwein selbst); das Ragout essen
        node("adventure/truffle_pig", "adventure/root", vanilla(Items.BROWN_MUSHROOM))
                .when("tamed", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE_PIG.get()))
                .text("A Nose for It", "Der richtige Riecher", "Tame a truffle pig with mushrooms", "Zähme ein Trüffelschwein mit Pilzen");
        node("adventure/truffle_find", "adventure/truffle_pig", io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE)
                .when("found", p -> granted())
                .text("Black Gold", "Schwarzes Gold", "Let your truffle pig dig up a truffle beneath a tree",
                        "Lass dein Trüffelschwein unter einem Baum eine Trüffel ausgraben");
        node("adventure/truffle_ragout", "adventure/truffle_find", io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE_RAGOUT)
                .goal().when("eaten", p -> p.eat(io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE_RAGOUT.get()))
                .text("Gourmet", "Feinschmecker", "Eat a truffle ragout", "Iss ein Trüffelragout");
        // der Bluthund (3.4.8): einen zähmen; ihn an einem Steckbrief schnüffeln lassen; mit ihm ein Banditenlager finden (das meldet der
        // Hund selbst)
        node("adventure/bloodhound", "adventure/root", vanilla(Items.BEEF))
                .when("tamed", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.Legends.BLOODHOUND.get()))
                .text("Man's Best Friend", "Treuer Spürhund", "Tame a bloodhound with meat", "Zähme einen Bluthund mit Fleisch");
        node("adventure/bloodhound_trail", "adventure/bloodhound", io.github.sirschrolli.kingdomsatwar.registry.Bounty.WANTED_POSTER)
                .when("sniffed", p -> granted())
                .text("On the Trail", "Auf der Fährte", "Let your bloodhound sniff a wanted poster",
                        "Lass deinen Bluthund an einem Steckbrief schnüffeln");
        node("adventure/bloodhound_camp", "adventure/bloodhound_trail", vanilla(Items.CAMPFIRE)).goal().when("found", p -> granted())
                .text("Cornered!", "Gestellt!", "Follow your bloodhound all the way to a bandit camp",
                        "Folge deinem Bluthund bis in ein Banditenlager");
        // die Brieftaube (3.4.9): eine zähmen; mit ihr Post verschicken; von einer Post bekommen (beides meldet die Taubenpost)
        node("adventure/carrier_pigeon", "adventure/root", vanilla(Items.WHEAT_SEEDS))
                .when("tamed", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.Legends.CARRIER_PIGEON.get()))
                .text("Coo!", "Gurr!", "Tame a carrier pigeon with seeds", "Zähme eine Brieftaube mit Körnern");
        node("adventure/pigeon_send", "adventure/carrier_pigeon", vanilla(Items.WRITABLE_BOOK))
                .when("sent", p -> granted())
                .text("Fly, Little Dove!", "Flieg, kleine Taube!", "Send a letter or a bundle to another player by carrier pigeon",
                        "Schicke einem Mitspieler mit der Brieftaube einen Brief oder ein Bündel");
        node("adventure/pigeon_receive", "adventure/carrier_pigeon", vanilla(Items.PAPER)).goal()
                .when("received", p -> granted())
                .text("You've Got Mail!", "Post für dich!", "Receive a letter or a bundle from a carrier pigeon",
                        "Erhalte von einer Brieftaube einen Brief oder ein Bündel");
        // die Herberge (3.2.6): eine Nacht im gemieteten Zimmer durchschlafen (das meldet Inn)
        node("adventure/inn_rest", "adventure/root", io.github.sirschrolli.kingdomsatwar.registry.Inns.INN_REGISTER)
                .when("rested", p -> granted())
                .text("A Good Night's Sleep", "Ausgeschlafen", "Sleep through the night in a room you rented at an inn",
                        "Schlafe eine Nacht in einem gemieteten Zimmer einer Herberge durch");
        // die Reisenden (3.2.12): eine Karte mit dem roten X kaufen (das meldet Trading), einen Söldner anheuern (das meldet er selbst)
        node("adventure/inn_rumor", "adventure/inn_rest", vanilla(Items.FILLED_MAP))
                .when("bought", p -> granted())
                .text("Word on the Road", "Was man so hört", "Buy a map marked with a red X from a traveler at an inn",
                        "Kaufe einem Reisenden in der Herberge eine Karte mit dem roten X ab");
        node("adventure/inn_hire", "adventure/inn_rest", vanilla(Items.IRON_SWORD))
                .when("hired", p -> granted())
                .text("A Sword for a Day", "Ein Schwert für einen Tag", "Hire a mercenary at an inn",
                        "Heuere in einer Herberge einen Söldner an");
        // die Kreaturen der Nacht
        Object[][] creatures = {
                {ModEntities.WEREWOLF, vanilla(Items.BONE), "Silver Bullet", "Silberkugel", "Defeat a werewolf", "Besiege einen Werwolf"},
                {ModEntities.VAMPIRE, ModItems.BLOOD_VIAL, "Stake Through the Heart", "Pflock ins Herz", "Defeat a vampire", "Besiege einen Vampir"},
                {ModEntities.CAVE_TROLL, ModItems.TROLL_CLUB, "Troll Toll", "Trollzoll", "Defeat a cave troll", "Besiege einen Höhlentroll"},
                {ModEntities.LINDWORM, ModItems.WYVERNIT, "Wyrm Slayer", "Wurmtöter", "Defeat a lindworm", "Besiege einen Lindwurm"}};
        B monsters = node("adventure/monster_hunter", "adventure/root", vanilla(Items.CROSSBOW)).goal();
        for (Object[] c : creatures) {
            @SuppressWarnings("unchecked")
            Supplier<? extends EntityType<?>> type = (Supplier<? extends EntityType<?>>) c[0];
            @SuppressWarnings("unchecked")
            Supplier<? extends ItemLike> icon = (Supplier<? extends ItemLike>) c[1];
            node("adventure/" + id(type), "adventure/root", icon).when("killed", p -> p.kill(type.get()))
                    .text((String) c[2], (String) c[3], (String) c[4], (String) c[5]);
            monsters.when(id(type), p -> p.kill(type.get()));
        }
        monsters.text("Monster Hunter", "Monsterjäger", "Defeat a werewolf, a vampire, a cave troll and a lindworm",
                "Besiege einen Werwolf, einen Vampir, einen Höhlentroll und einen Lindwurm");
        // der Blutmond (2.4.0)
        node("adventure/blood_moon", "adventure/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Sky.BLOOD_MOON_SHARD.get())
                .when("survived", p -> granted())
                .text("Blood Moon", "Blutmond", "Survive a night under the blood moon", "Überstehe eine Nacht unter dem Blutmond");
        node("adventure/blood_moon_hunter", "adventure/blood_moon", vanilla(Items.NETHERITE_SWORD)).challenge().when("hunted", p -> granted())
                .text("Under a Red Sky", "Unter rotem Himmel", "Defeat 25 monsters during a single blood moon",
                        "Besiege in einer einzigen Blutmondnacht 25 Monster");
        // die Sonnenfinsternis (3.7.0): sie erleben; in ihr zehn Monster besiegen (beides meldet die Finsternis selbst)
        node("adventure/eclipse", "adventure/root", vanilla(Items.CLOCK)).when("witnessed", p -> granted())
                .text("Broad Daylight", "Am helllichten Tag", "Live through a solar eclipse", "Erlebe eine Sonnenfinsternis");
        node("adventure/eclipse_hunter", "adventure/eclipse", vanilla(Items.IRON_SWORD)).goal().when("hunted", p -> granted())
                .text("Midday Ghosts", "Mittagsgespenster", "Defeat 10 monsters during a solar eclipse",
                        "Besiege während einer Sonnenfinsternis 10 Monster");
        // der Vulkan (3.7.1): ihn finden; einen Ausbruch aus der Nähe überstehen (meldet der Ausbruch selbst); Vulkanasche sammeln
        node("adventure/volcano", "adventure/root", vanilla(Items.MAGMA_BLOCK)).when("visited", p -> p.visit("volcano"))
                .text("Fire Mountain", "Der Feuerberg", "Find a volcano", "Finde einen Vulkan");
        node("adventure/eruption", "adventure/volcano", vanilla(Items.FIRE_CHARGE)).goal().when("witnessed", p -> granted())
                .text("Ash and Embers", "Asche und Glut", "Live through a volcanic eruption up close", "Überstehe einen Vulkanausbruch aus der Nähe");
        node("adventure/volcanic_ash", "adventure/eruption", () -> io.github.sirschrolli.kingdomsatwar.registry.Volcanic.VOLCANIC_ASH.get())
                .when("ash", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Volcanic.VOLCANIC_ASH.get()))
                .text("From Ashes, Flowers", "Aus Asche wachsen Blumen", "Gather volcanic ash after an eruption",
                        "Sammle nach einem Ausbruch Vulkanasche");
        // der Waldbrand (3.7.4): einen sehen, zwanzig Flammen löschen (beides meldet das Feuer selbst), ein Weidenröschen pflücken
        node("adventure/wildfire", "adventure/root", () -> ModBlocks.CHARRED_LOG.get().asItem()).when("seen", p -> granted())
                .text("The Forest Is Burning", "Der Wald brennt", "Witness a wildfire that lightning has started",
                        "Sieh einen Waldbrand, den ein Blitz entzündet hat");
        node("adventure/firefighter", "adventure/wildfire", vanilla(Items.WATER_BUCKET)).goal().when("doused", p -> granted())
                .text("Fire Watch", "Brandwache", "Put out twenty flames of a wildfire", "Lösche zwanzig Flammen eines Waldbrands");
        node("adventure/fireweed", "adventure/wildfire", () -> ModBlocks.FIREWEED.get().asItem())
                .when("picked", p -> p.has(ModBlocks.FIREWEED.get().asItem()))
                .text("Out of the Ashes", "Aus der Asche", "Pick a fireweed that blooms on burnt soil",
                        "Pflücke ein Weidenröschen, das auf dem Brandboden blüht");
        // Sternschnuppen und Meteoriten (2.4.2)
        node("adventure/meteor_shower", "adventure/root", vanilla(Items.FIREWORK_STAR)).when("shower", p -> granted())
                .text("Shooting Stars", "Sternschnuppen", "Watch a night of shooting stars", "Erlebe eine Sternschnuppennacht");
        node("adventure/meteorite", "adventure/meteor_shower", () -> io.github.sirschrolli.kingdomsatwar.registry.Sky.RAW_METEORIC_IRON.get())
                .when("iron", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Sky.RAW_METEORIC_IRON.get()))
                .text("Fallen from the Sky", "Vom Himmel gefallen", "Mine meteoric iron from a meteorite", "Gewinne Meteoreisen aus einem Meteoriten");
        node("adventure/meteor_blade", "adventure/meteorite", () -> io.github.sirschrolli.kingdomsatwar.registry.Sky.METEOR_BLADE.get()).goal()
                .when("blade", p -> p.has(io.github.sirschrolli.kingdomsatwar.registry.Sky.METEOR_BLADE.get()))
                .text("Starsmith", "Sternenschmied", "Forge the Meteor Blade", "Schmiede die Meteorklinge");
        // die Jahreszeiten (2.4.1)
        node("adventure/four_seasons", "adventure/root", vanilla(Items.CLOCK)).when("year", p -> granted())
                .text("A Whole Year", "Ein ganzes Jahr", "Live through spring, summer, autumn and winter",
                        "Erlebe Frühling, Sommer, Herbst und Winter");
        // die Dorffeste (2.4.3)
        node("adventure/village_festival", "adventure/four_seasons", () -> io.github.sirschrolli.kingdomsatwar.registry.Sky.CANDY_APPLE.get())
                .when("festival", p -> granted())
                .text("Village Fair", "Dorffest", "Celebrate a village festival", "Feiere ein Dorffest mit");
        node("adventure/festival_year", "adventure/village_festival", vanilla(Items.FIREWORK_ROCKET)).goal().when("year", p -> granted())
                .text("A Year of Festivals", "Ein Jahr voller Feste", "Celebrate the May Day, Midsummer, Harvest and Lights festivals",
                        "Feiere Maifest, Sonnwendfest, Erntedankfest und Lichterfest");
        // Tanz und Spiele (seit 2.0)
        node("adventure/danced", "adventure/village_festival", vanilla(Items.POPPY)).when("danced", p -> granted())
                .text("Two Left Feet", "Zwei linke Füße", "Join the round dance at a village fair", "Tanz auf einem Dorffest im Reigen mit");
        node("adventure/fair_won", "adventure/village_festival", vanilla(Items.BELL)).when("won", p -> granted())
                .text("Ding!", "Ding!", "Win a game at a village fair", "Gewinn ein Spiel auf einem Dorffest");
        node("adventure/fair_champion", "adventure/fair_won", vanilla(Items.PUMPKIN_PIE)).challenge().when("all", p -> granted())
                .text("King of the Fair", "Festkönig", "Win all four games on the same festival", "Gewinn auf demselben Fest alle vier Spiele");
        // der Jahrmarkt (seit 2.0)
        node("adventure/market_day", "adventure/village_festival", io.github.sirschrolli.kingdomsatwar.registry.Fairground.GINGERBREAD_HEART).when("visit", p -> granted())
                .text("Market Day", "Auf zum Jahrmarkt", "Visit a market fair", "Besuch einen Jahrmarkt");
        node("adventure/fair_coin", "adventure/market_day", vanilla(Items.TORCH)).when("coin", p -> granted())
                .text("For the Art", "Für die Kunst", "Toss a coin to a juggler at the market fair", "Steck einem Gaukler auf dem Jahrmarkt eine Münze zu");
        node("adventure/puppet_play", "adventure/market_day", vanilla(Items.ARMOR_STAND)).when("watched", p -> granted())
                .text("Behind You!", "Hinter dir!", "Watch the puppet play from beginning to end", "Sieh dir das Puppenspiel von Anfang bis Ende an");
        node("adventure/oracle", "adventure/market_day", vanilla(Items.AMETHYST_CLUSTER)).when("asked", p -> granted())
                .text("I Knew You Would Ask", "Ich wusste, dass du fragst", "Have the fortune teller at the fair look into her crystal", "Lass die Wahrsagerin auf dem Jahrmarkt in ihre Kugel schauen");
        node("adventure/fair_pet", "adventure/market_day", vanilla(Items.LEAD)).when("bought", p -> granted())
                .text("Love at First Sight", "Liebe auf den ersten Blick", "Take an animal home from the market fair", "Nimm vom Jahrmarkt ein Tier mit nach Hause");
        // Küche und Taverne
        node("adventure/home_cooking", "adventure/root", ModItems.VEGETABLE_STEW).any()
                .when("stew", p -> p.eat(ModItems.VEGETABLE_STEW.get())).when("meat_pie", p -> p.eat(ModItems.MEAT_PIE.get()))
                .when("apple_pie", p -> p.eat(ModItems.APPLE_PIE.get())).when("garlic_bread", p -> p.eat(ModItems.GARLIC_BREAD.get()))
                .text("Home Cooking", "Hausmannskost", "Eat a home-cooked meal", "Iss ein selbst gekochtes Gericht");
        B gourmet = node("adventure/gourmet", "adventure/home_cooking", ModItems.MEAT_PIE).challenge();
        List<Supplier<? extends ItemLike>> dishes = List.of(ModItems.BREAD_ROLL, ModItems.VEGETABLE_STEW, ModItems.MEAT_PIE, ModItems.APPLE_PIE,
                ModItems.COOKED_VENISON, ModItems.GARLIC_BREAD, Cuisine.FLOAT_BERRIES, Cuisine.STARFRUIT, Cuisine.FAE_BERRIES, Cuisine.CHAOS_BEANS);
        for (Supplier<? extends ItemLike> dish : dishes) {
            gourmet.when(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(dish.get().asItem()).getPath(), p -> p.eat(dish.get()));
        }
        gourmet.text("Gourmet", "Feinschmecker", "Taste dishes and fruits from every world", "Koste Gerichte und Früchte aus allen Welten");
        node("adventure/tavern", "adventure/home_cooking", ModItems.ALE).any()
                .when("ale", p -> p.eat(ModItems.ALE.get())).when("wine", p -> p.eat(ModItems.WINE.get())).when("mead", p -> p.eat(ModItems.MEAD.get()))
                .text("Cheers!", "Prost!", "Have a drink in good company", "Trink einen in guter Gesellschaft");
        // Begleiter (seit 2.0)
        node("adventure/companion", "adventure/root", vanilla(Items.LEAD)).any()
                .when("snow_leopard", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.SNOW_LEOPARD.get()))
                .when("ember_salamander", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.EMBER_SALAMANDER.get()))
                .when("mushroomling", p -> p.tamed(ModEntities.MUSHROOMLING.get()))
                .when("wolf", p -> p.tamed(ModEntities.WOLF.get())).when("cat", p -> p.tamed(ModEntities.CAT.get()))
                .when("parrot", p -> p.tamed(ModEntities.PARROT.get()))
                .when("griffin", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.GRIFFIN.get()))
                .when("raven", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.RAVEN.get()))
                .when("owl", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.OWL.get()))
                .when("fox", p -> p.tamed(ModEntities.FOX.get()))
                .text("Faithful Friend", "Treuer Gefährte", "Tame a companion", "Zähme einen Begleiter");
        // die neuen Begleiter (2.5.4): Rabe, Eule und Fuchs – und alle drei
        node("adventure/raven", "adventure/companion", io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.RAVEN_SPAWN_EGG)
                .when("raven", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.RAVEN.get()))
                .text("A Glint of Gold", "Glänzende Freundschaft", "Win a raven over with gold", "Gewinne einen Raben mit Gold");
        node("adventure/owl", "adventure/companion", io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.OWL_SPAWN_EGG)
                .when("owl", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.OWL.get()))
                .text("Night Watch", "Nachtwache", "Tame an owl", "Zähme eine Eule");
        node("adventure/fox", "adventure/companion", vanilla(Items.CHICKEN))
                .when("fox", p -> p.tamed(ModEntities.FOX.get()))
                .text("Sly Companion", "Schlauer Gefährte", "Tame a fox with raw chicken", "Zähme einen Fuchs mit rohem Hühnchen");
        node("adventure/wild_companions", "adventure/companion", vanilla(Items.SPYGLASS)).challenge()
                .when("raven", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.RAVEN.get()))
                .when("owl", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.OWL.get()))
                .when("fox", p -> p.tamed(ModEntities.FOX.get()))
                .text("Feather, Fang and Fur", "Feder, Fang und Fell", "Tame a raven, an owl and a fox",
                        "Zähme einen Raben, eine Eule und einen Fuchs");
        // der Greif (2.5.3): zähmen, fliegen, der Zugriff aus dem Sturzflug
        node("adventure/griffin", "adventure/companion", vanilla(Items.RABBIT))
                .when("griffin", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.GRIFFIN.get()))
                .text("Griffin Tamer", "Greifenzähmer", "Tame a griffin", "Zähme einen Greif");
        node("adventure/griffin_flight", "adventure/griffin", vanilla(Items.SADDLE)).goal()
                .when("flight", p -> granted())
                .text("High on a Griffin", "Hoch zu Greif", "Fly your griffin 30 blocks above the ground",
                        "Flieg auf deinem Greif dreißig Blöcke über dem Boden");
        node("adventure/griffin_dive", "adventure/griffin_flight", vanilla(Items.FEATHER)).challenge()
                .when("dive", p -> granted())
                .text("Talons First", "Fänge voran", "Strike a creature from your griffin's back in a dive",
                        "Schlag vom Rücken deines Greifen im Sturzflug zu");
        node("adventure/companions_all", "adventure/companion", vanilla(Items.RED_MUSHROOM)).challenge()
                .when("snow_leopard", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.SNOW_LEOPARD.get()))
                .when("ember_salamander", p -> p.tamed(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.EMBER_SALAMANDER.get()))
                .when("mushroomling", p -> p.tamed(ModEntities.MUSHROOMLING.get()))
                .text("Menagerie", "Tierische Gefährten", "Tame a snow leopard, an ember salamander and a mushroomling",
                        "Zähme einen Schneeleoparden, einen Glutsalamander und einen Pilzling");
        // Rätsel-Schatzsuche (2.6.0): einen Rätselschatz heben
        node("adventure/riddle_treasure", "adventure/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Riddles.RIDDLE_MAP.get())
                .when("treasure", p -> granted())
                .text("The Riddle's Answer", "Des Rätsels Lösung", "Follow every verse of a riddle map to its buried treasure",
                        "Folge allen Versen einer Rätselkarte bis zu ihrem vergrabenen Schatz");
        node("adventure/fishing", "adventure/root", vanilla(Items.FISHING_ROD)).when("caught", ModAdvancements::fished)
                .text("Gone Fishing", "Petri Heil", "Catch something with a fishing rod", "Fang etwas mit der Angel");
        // die Lagerfeuer-Geschichten (3.7.9): eine Sage gehört, einen Ort aus einer Sage gefunden, sieben Sagen gehört (meldet alles der
        // Wanderer bzw. die Sage selbst)
        node("adventure/campfire_tale", "adventure/root", vanilla(Items.CAMPFIRE)).when("heard", p -> granted())
                .text("By the Campfire", "Am Lagerfeuer", "Listen to a wanderer's tale at his campfire", "Lausche der Sage eines Wanderers an seinem Lagerfeuer");
        node("adventure/legend_true", "adventure/campfire_tale", vanilla(Items.FILLED_MAP)).when("found", p -> granted())
                .text("A Grain of Truth", "Ein Körnchen Wahrheit", "Find a place a legend told you about",
                        "Finde einen Ort, von dem dir eine Sage erzählt hat");
        node("adventure/legend_keeper", "adventure/legend_true", vanilla(Items.WRITABLE_BOOK)).goal().when("seven", p -> granted())
                .text("Keeper of Legends", "Sagenkundig", "Hear seven different legends by the campfire", "Höre am Lagerfeuer sieben verschiedene Sagen");
        // der Angelwettbewerb (3.7.8): einen gewonnen; in allen vier Jahreszeiten einen gewonnen (beides meldet der Wettbewerb selbst)
        node("adventure/fishing_contest", "adventure/fishing", () -> io.github.sirschrolli.kingdomsatwar.registry.Angling.GOLD_TROPHY.get().asItem())
                .when("won", p -> granted())
                .text("The Biggest Fish", "Der größte Fisch", "Win a village fishing contest", "Gewinne einen Angelwettbewerb im Dorf");
        node("adventure/angler_king", "adventure/fishing_contest", () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.GEMSTONE_CROWN.get())
                .challenge().when("year", p -> granted())
                .text("Angler King", "Anglerkönig", "Win a fishing contest in spring, summer, autumn and winter",
                        "Gewinne einen Angelwettbewerb im Frühling, im Sommer, im Herbst und im Winter");
        node("adventure/waystone", "adventure/root", ModItems.WAYSTONE_COMPASS).when("compass", p -> p.has(ModItems.WAYSTONE_COMPASS.get()))
                .text("Waypoints", "Wegsteine", "Get a waystone compass", "Besorge dir einen Wegstein-Kompass");
        // der Fallensteller (3.7.6): einen Fang aus Schlinge oder Kastenfalle genommen (oder freigelassen); ein Silberfuchs in der Falle
        // (beides meldet die Falle selbst)
        node("adventure/trapper", "adventure/root", () -> io.github.sirschrolli.kingdomsatwar.registry.Trapping.SNARE.get().asItem())
                .when("caught", p -> granted())
                .text("Trapper", "Fallensteller", "Take a catch from a snare or a box trap", "Nimm einen Fang aus einer Schlinge oder Kastenfalle");
        node("adventure/silver_fox", "adventure/trapper", () -> io.github.sirschrolli.kingdomsatwar.registry.Trapping.SILVER_FOX_PELT.get())
                .goal().when("caught", p -> granted())
                .text("Silver Fur", "Silberfell", "Catch a silver fox in a box trap", "Fang einen Silberfuchs in einer Kastenfalle");
    }

    // =====================================================================================
    // Die Fortschritte von Minecraft verschwinden
    // =====================================================================================

    /**
     * Ersetzt jeden Fortschritt von Minecraft (außer den unsichtbaren Rezept-Fortschritten) durch eine Datei unter demselben
     * Namen, die nie geladen wird (Bedingung {@code neoforge:never}): Die Daten der Mod liegen über denen des Spiels, also
     * bleibt der Eintrag ganz weg – so gibt es im Spiel nur noch die eigenen Reiter.
     */
    public record VanillaRemoval(net.minecraft.data.PackOutput output) implements net.minecraft.data.DataProvider {
        @Override
        public java.util.concurrent.CompletableFuture<?> run(net.minecraft.data.CachedOutput cache) {
            net.minecraft.data.PackOutput.PathProvider paths = this.output.createRegistryElementsPathProvider(Registries.ADVANCEMENT);
            com.google.gson.JsonObject condition = new com.google.gson.JsonObject();
            condition.addProperty("type", "neoforge:never");
            com.google.gson.JsonArray conditions = new com.google.gson.JsonArray();
            conditions.add(condition);
            com.google.gson.JsonObject never = new com.google.gson.JsonObject();
            never.add("neoforge:conditions", conditions);
            return java.util.concurrent.CompletableFuture.allOf(VANILLA.stream()
                    .map(path -> net.minecraft.data.DataProvider.saveStable(cache, never, paths.json(Identifier.withDefaultNamespace(path))))
                    .toArray(java.util.concurrent.CompletableFuture[]::new));
        }

        @Override
        public String getName() {
            return "Kingdoms at War: ohne die Fortschritte von Minecraft";
        }
    }

    /** Alle Fortschritte von Minecraft 26.3 außer den Rezepten. */
    private static final List<String> VANILLA = List.of(
            "adventure/adventuring_time", "adventure/arbalistic", "adventure/avoid_vibration", "adventure/blowback", "adventure/brush_armadillo",
            "adventure/bullseye", "adventure/craft_decorated_pot_using_only_sherds", "adventure/crafters_crafting_crafters",
            "adventure/fall_from_world_height", "adventure/heart_transplanter", "adventure/hero_of_the_village", "adventure/honey_block_slide",
            "adventure/kill_a_mob", "adventure/kill_all_mobs", "adventure/kill_mob_near_sculk_catalyst", "adventure/lighten_up",
            "adventure/lightning_rod_with_villager_no_fire", "adventure/minecraft_trials_edition", "adventure/ol_betsy", "adventure/overoverkill",
            "adventure/play_jukebox_in_meadows", "adventure/read_power_of_chiseled_bookshelf", "adventure/revaulting", "adventure/root",
            "adventure/salvage_sherd", "adventure/shoot_arrow", "adventure/sleep_in_bed", "adventure/sniper_duel", "adventure/spear_many_mobs",
            "adventure/spyglass_at_dragon", "adventure/spyglass_at_ghast", "adventure/spyglass_at_parrot", "adventure/summon_iron_golem",
            "adventure/throw_trident", "adventure/totem_of_undying", "adventure/trade", "adventure/trade_at_world_height",
            "adventure/trim_with_all_exclusive_armor_patterns", "adventure/trim_with_any_armor_pattern", "adventure/two_birds_one_arrow",
            "adventure/under_lock_and_key", "adventure/use_lodestone", "adventure/very_very_frightening", "adventure/voluntary_exile",
            "adventure/walk_on_powder_snow_with_leather_boots", "adventure/who_needs_rockets", "adventure/whos_the_pillager_now",
            "end/dragon_breath", "end/dragon_egg", "end/elytra", "end/enter_end_gateway", "end/find_end_city", "end/kill_dragon", "end/levitate",
            "end/respawn_dragon", "end/root", "husbandry/allay_deliver_cake_to_note_block", "husbandry/allay_deliver_item_to_player",
            "husbandry/axolotl_in_a_bucket", "husbandry/balanced_diet", "husbandry/bred_all_animals", "husbandry/breed_an_animal",
            "husbandry/complete_catalogue", "husbandry/feed_snifflet", "husbandry/fishy_business", "husbandry/froglights",
            "husbandry/kill_axolotl_target", "husbandry/leash_all_frog_variants", "husbandry/make_a_sign_glow", "husbandry/obtain_netherite_hoe",
            "husbandry/obtain_sniffer_egg", "husbandry/place_dried_ghast_in_water", "husbandry/plant_any_sniffer_seed", "husbandry/plant_seed",
            "husbandry/remove_wolf_armor", "husbandry/repair_wolf_armor", "husbandry/ride_a_boat_with_a_goat", "husbandry/root",
            "husbandry/safely_harvest_honey", "husbandry/silk_touch_nest", "husbandry/tactical_fishing", "husbandry/tadpole_in_a_bucket",
            "husbandry/tame_an_animal", "husbandry/uh_oh", "husbandry/wax_off", "husbandry/wax_on", "husbandry/whole_pack", "nether/all_effects",
            "nether/all_potions", "nether/brew_potion", "nether/charge_respawn_anchor", "nether/create_beacon", "nether/create_full_beacon",
            "nether/distract_piglin", "nether/explore_nether", "nether/fast_travel", "nether/find_bastion", "nether/find_fortress",
            "nether/get_wither_skull", "nether/loot_bastion", "nether/netherite_armor", "nether/obtain_ancient_debris", "nether/obtain_blaze_rod",
            "nether/obtain_crying_obsidian", "nether/return_to_sender", "nether/ride_strider", "nether/ride_strider_in_overworld_lava",
            "nether/root", "nether/summon_wither", "nether/uneasy_alliance", "story/cure_zombie_villager", "story/deflect_arrow",
            "story/enchant_item", "story/enter_the_end", "story/enter_the_nether", "story/follow_ender_eye", "story/form_obsidian",
            "story/iron_tools", "story/lava_bucket", "story/mine_diamond", "story/mine_stone", "story/obtain_armor", "story/root",
            "story/shiny_gear", "story/smelt_iron", "story/upgrade_tools");
}
