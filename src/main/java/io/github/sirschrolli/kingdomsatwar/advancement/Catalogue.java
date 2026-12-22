package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * Das große Verzeichnis der Fortschritte (seit 1.0 Beta 19): acht Reiter, jeder mit Gruppen und ihren Einträgen – jedes Wesen, jeder Ort,
 * jede Landschaft, jeder besondere Gegenstand, jedes Gericht. Die Datengenerierung macht daraus die Fortschritte und ihre Texte
 * ({@code MoreAdvancements}), im Spiel weiß der {@link Collector} daraus, was zählt, und {@link AdvancementLayout}, wo alles steht.
 *
 * <p>Aufbau eines Reiters: die Wurzel, darunter je Gruppe ein Kopf (erreicht, wenn alles in der Gruppe erreicht ist – sein Balken zeigt, wie
 * viel schon da ist) und daneben die Einträge in Reihen zu sechst; zum Schluss einer für den ganzen Reiter.
 */
public final class Catalogue {
    /** Ein eigener Text in beiden Sprachen – oder (wenn {@code pattern} gesetzt ist) ein Satz, der für viele gilt, mit eingesetztem Namen. */
    public record Words(@Nullable String en, @Nullable String de, @Nullable Supplier<Component> pattern) {
        public static Words of(String en, String de) {
            return new Words(en, de, null);
        }

        public static Words pattern(String key, Object... args) {
            return new Words(null, null, () -> {
                Object[] parts = new Object[args.length];
                for (int i = 0; i < args.length; i++) {
                    parts[i] = args[i] instanceof Supplier<?> supplier ? supplier.get() : args[i];
                }
                return Component.translatable("advancements.kingdomsatwar." + key, parts);
            });
        }

        /** Als Text im Spiel; eigene Texte stehen unter {@code key}. */
        public Component component(String key) {
            return this.pattern != null ? this.pattern.get() : Component.translatable(key);
        }
    }

    /** Was man für einen Eintrag tun muss. */
    public sealed interface Goal {
        /** Das Wesen aus der Nähe sehen. */
        record Seen(EntityType<?> type) implements Goal {}

        /** So viele dieser Wesen besiegen (alle Arten zusammen). */
        record Kills(List<EntityType<?>> types, int count) implements Goal {}

        /** Zähmen, züchten, reiten – das meldet Minecraft selbst. */
        record Tame(EntityType<?> type) implements Goal {}

        /** {@code treat} ist das Futter, das der Text nennt; der Spieltest prüft, ob das Tier es wirklich mag. */
        record Breed(EntityType<?> type, Item treat) implements Goal {}

        record Ride(EntityType<?> type) implements Goal {}

        /** Eines davon bei sich haben. */
        record Holds(List<Item> items) implements Goal {}

        /** Alles davon tragen. */
        record Wears(List<Item> items) implements Goal {}

        /** Etwas mit dieser Verzauberung bei sich haben (auch ein Buch). */
        record Enchanted(ResourceKey<net.minecraft.world.item.enchantment.Enchantment> enchantment) implements Goal {}

        /** So oft benutzen (essen, trinken, werfen …). */
        record Uses(Item item, int count) implements Goal {}

        /** So viele davon abbauen (alle Sorten zusammen). */
        record Mines(List<Block> blocks, int count) implements Goal {}

        /** Ein Bauwerk betreten. */
        record Place(ResourceKey<Structure> structure) implements Goal {}

        /** Eine Landschaft betreten. */
        record Land(ResourceKey<Biome> biome) implements Goal {}

        /** Eine Zahl erreichen. */
        record Reach(Meter meter, long amount) implements Goal {}

        /** Vergibt das Spiel an Ort und Stelle ({@link Achievements#grant}). */
        record Granted() implements Goal {}
    }

    /** Ein Eintrag; {@code id} ist sein Pfad („bestiary/seen_zombie“), {@code identifier} seine volle Kennung. */
    public record Entry(String id, Identifier identifier, Supplier<? extends ItemLike> icon, AdvancementType type, Words title, Words description,
            Goal goal) {
        Entry(String id, Supplier<? extends ItemLike> icon, AdvancementType type, Words title, Words description, Goal goal) {
            this(id, KingdomsAtWar.id(id), icon, type, title, description, goal);
        }

        public String key() {
            return "advancements.kingdomsatwar." + this.id.replace('/', '.');
        }

        /** Der Name ohne den Reiter – so heißt er als Bedingung des Gruppenkopfs. */
        public String name() {
            return this.id.substring(this.id.indexOf('/') + 1);
        }
    }

    /** Eine Gruppe: ihr Kopf und ihre Einträge. */
    public static final class Group {
        private final Tab tab;
        private final Entry head;
        private final List<Entry> entries = new ArrayList<>();
        private boolean optional;

        private Group(Tab tab, Entry head) {
            this.tab = tab;
            this.head = head;
        }

        public Entry head() {
            return this.head;
        }

        public List<Entry> entries() {
            return this.entries;
        }

        public Tab tab() {
            return this.tab;
        }

        /** Was man nur mit anderen Spielern schafft, zählt nicht für den ganzen Reiter – sonst bliebe er allein für immer offen. */
        public Group withOthers() {
            this.optional = true;
            return this;
        }

        public boolean optional() {
            return this.optional;
        }

        public Group add(String name, Supplier<? extends ItemLike> icon, AdvancementType type, Words title, Words description, Goal goal) {
            this.entries.add(new Entry(this.tab.id + "/" + name, icon, type, title, description, goal));
            return this;
        }

        /** Ein Eintrag mit eigenem Text. */
        public Group add(String name, Supplier<? extends ItemLike> icon, AdvancementType type, Goal goal, String en, String de, String enDesc,
                String deDesc) {
            return this.add(name, icon, type, Words.of(en, de), Words.of(enDesc, deDesc), goal);
        }

        public Group task(String name, Supplier<? extends ItemLike> icon, Goal goal, String en, String de, String enDesc, String deDesc) {
            return this.add(name, icon, AdvancementType.TASK, goal, en, de, enDesc, deDesc);
        }

        public Group goal(String name, Supplier<? extends ItemLike> icon, Goal goal, String en, String de, String enDesc, String deDesc) {
            return this.add(name, icon, AdvancementType.GOAL, goal, en, de, enDesc, deDesc);
        }

        public Group challenge(String name, Supplier<? extends ItemLike> icon, Goal goal, String en, String de, String enDesc, String deDesc) {
            return this.add(name, icon, AdvancementType.CHALLENGE, goal, en, de, enDesc, deDesc);
        }
    }

    /** Ein Reiter. */
    public static final class Tab {
        private final String id;
        private final String background;
        private final Entry root;
        private Entry complete;
        private final List<Group> groups = new ArrayList<>();

        private Tab(String id, String background, Supplier<? extends ItemLike> icon, Words title, Words description) {
            this.id = id;
            this.background = background;
            this.root = new Entry(id + "/root", icon, AdvancementType.TASK, title, description, new Goal.Granted());
            this.complete = this.root;
        }

        public String id() {
            return this.id;
        }

        public String background() {
            return this.background;
        }

        public Entry root() {
            return this.root;
        }

        /** Der Eintrag für den ganzen Reiter. */
        public Entry complete() {
            return this.complete;
        }

        public List<Group> groups() {
            return this.groups;
        }

        public Group group(String name, Supplier<? extends ItemLike> icon, String en, String de, String enDesc, String deDesc) {
            Group group = new Group(this, new Entry(this.id + "/" + name, icon, AdvancementType.GOAL, Words.of(en, de), Words.of(enDesc, deDesc),
                    new Goal.Granted()));
            this.groups.add(group);
            return group;
        }

        void complete(Supplier<? extends ItemLike> icon, String en, String de, String enDesc, String deDesc) {
            this.complete = new Entry(this.id + "/complete", icon, AdvancementType.CHALLENGE, Words.of(en, de), Words.of(enDesc, deDesc),
                    new Goal.Granted());
        }
    }

    /** Ein Eintrag, der ab einer Zahl gilt. */
    public record Mark(long amount, Entry entry) {}

    /** Alles zum schnellen Nachschlagen. */
    public static final class Index {
        final Map<String, Entry> byId = new LinkedHashMap<>();
        final Map<String, Group> groupOf = new HashMap<>();
        final Map<String, Tab> tabOf = new HashMap<>();
        final Map<EntityType<?>, Entry> seen = new IdentityHashMap<>();
        final Map<EntityType<?>, List<Entry>> kills = new IdentityHashMap<>();
        final Map<EntityType<?>, Entry> tames = new IdentityHashMap<>();
        final Map<EntityType<?>, Entry> rides = new IdentityHashMap<>();
        final Map<Item, List<Entry>> holds = new IdentityHashMap<>();
        final List<Entry> wears = new ArrayList<>();
        final Map<ResourceKey<net.minecraft.world.item.enchantment.Enchantment>, Entry> enchanted = new HashMap<>();
        final Map<Item, List<Mark>> uses = new IdentityHashMap<>();
        final Map<Block, List<Entry>> mines = new IdentityHashMap<>();
        final Map<ResourceKey<Structure>, List<Entry>> places = new HashMap<>();
        final Map<ResourceKey<Biome>, List<Entry>> lands = new HashMap<>();
        final Map<Meter, List<Mark>> meters = new LinkedHashMap<>();

        private Index(List<Tab> tabs) {
            for (Tab tab : tabs) {
                this.put(tab.root, tab, null);
                this.put(tab.complete, tab, null);
                for (Group group : tab.groups) {
                    this.put(group.head, tab, group);
                    for (Entry entry : group.entries) {
                        this.put(entry, tab, group);
                        this.sort(entry);
                    }
                }
            }
        }

        private void put(Entry entry, Tab tab, @Nullable Group group) {
            if (this.byId.put(entry.id, entry) != null) {
                throw new IllegalStateException("Fortschritt doppelt: " + entry.id);
            }
            this.tabOf.put(entry.id, tab);
            if (group != null) {
                this.groupOf.put(entry.id, group);
            }
        }

        private void sort(Entry entry) {
            switch (entry.goal) {
                case Goal.Seen seen -> {
                    if (this.seen.put(seen.type, entry) != null) {
                        throw new IllegalStateException("Zweimal gesichtet: " + entry.id);
                    }
                }
                case Goal.Kills kills -> kills.types.forEach(type -> this.kills.computeIfAbsent(type, k -> new ArrayList<>()).add(entry));
                case Goal.Holds holds -> holds.items.forEach(item -> this.holds.computeIfAbsent(item, k -> new ArrayList<>()).add(entry));
                case Goal.Wears wears -> this.wears.add(entry);
                case Goal.Enchanted enchanted -> this.enchanted.put(enchanted.enchantment, entry);
                case Goal.Uses uses -> this.uses.computeIfAbsent(uses.item, k -> new ArrayList<>()).add(new Mark(uses.count, entry));
                case Goal.Mines mines -> mines.blocks.forEach(block -> this.mines.computeIfAbsent(block, k -> new ArrayList<>()).add(entry));
                case Goal.Place place -> this.places.computeIfAbsent(place.structure, k -> new ArrayList<>()).add(entry);
                case Goal.Land land -> this.lands.computeIfAbsent(land.biome, k -> new ArrayList<>()).add(entry);
                case Goal.Reach reach -> this.meters.computeIfAbsent(reach.meter, k -> new ArrayList<>()).add(new Mark(reach.amount, entry));
                case Goal.Tame tame -> this.tames.put(tame.type, entry);
                case Goal.Ride ride -> this.rides.put(ride.type, entry);
                case Goal.Breed ignored -> { }
                case Goal.Granted ignored -> { }
            }
        }

        public @Nullable Entry entry(String id) {
            return this.byId.get(id);
        }

        public @Nullable Group group(String id) {
            return this.groupOf.get(id);
        }

        public @Nullable Tab tab(String id) {
            return this.tabOf.get(id);
        }

        public Iterable<Entry> entries() {
            return this.byId.values();
        }

        public int size() {
            return this.byId.size();
        }
    }

    /** Alle Reiter und ihr Verzeichnis – erst gebaut, wenn jemand danach fragt (dann stehen alle Register). */
    private static final class Built {
        static final List<Tab> TABS = build();
        static final Index INDEX = new Index(TABS);
    }

    private Catalogue() {}

    public static List<Tab> tabs() {
        return Built.TABS;
    }

    public static Index index() {
        return Built.INDEX;
    }

    private static List<Tab> build() {
        List<Tab> tabs = new ArrayList<>();
        Tab bestiary = tab(tabs, "bestiary", "parchment", () -> Items.SPYGLASS, "Bestiary", "Bestiarium",
                "Every creature of these worlds, from the farmyard to the dragon's lair",
                "Jedes Wesen dieser Welten, vom Bauernhof bis zum Drachenhort");
        BestiaryTab.fill(bestiary);
        Tab hunt = tab(tabs, "hunt", "hide", () -> Items.CROSSBOW, "The Hunt", "Die Jagd", "What lurks in the dark, and who stops it",
                "Was im Dunkeln lauert, und wer es aufhält");
        HuntTab.fill(hunt);
        Tab explorer = tab(tabs, "explorer", "map", () -> Items.COMPASS, "Explorer", "Entdecker", "Every place and every land worth the journey",
                "Jeder Ort und jede Landschaft, die eine Reise wert ist");
        ExplorerTab.fill(explorer);
        Tab armoury = tab(tabs, "armoury", "iron", () -> Items.SMITHING_TABLE, "Armoury", "Waffenkammer", "Weapons, armour, jewels and relics",
                "Waffen, Rüstungen, Schmuck und Relikte");
        ArmouryTab.fill(armoury);
        Tab kitchen = tab(tabs, "kitchen", "tiles", () -> Items.SMOKER, "Kitchen and Cellar", "Küche und Keller", "What the worlds taste like",
                "Wonach die Welten schmecken");
        KitchenTab.fill(kitchen);
        Tab angler = tab(tabs, "angler", "waves", () -> Items.FISHING_ROD, "Angler", "Angler", "From the village pond to the lava sea",
                "Vom Dorfteich bis zum Lavameer");
        AnglerTab.fill(angler);
        Tab settlement = tab(tabs, "settlement", "planks", () -> Items.BELL, "Settlement and Army", "Siedlung und Heer",
                "From the first tent to the crowned city", "Vom ersten Zelt bis zur gekrönten Stadt");
        SettlementTab.fill(settlement);
        Tab milestones = tab(tabs, "milestones", "marble", () -> Items.CLOCK, "Milestones", "Meilensteine", "A long life leaves long traces",
                "Ein langes Leben hinterlässt lange Spuren");
        MilestoneTab.fill(milestones);
        return List.copyOf(tabs);
    }

    private static Tab tab(List<Tab> tabs, String id, String background, Supplier<? extends ItemLike> icon, String en, String de, String enDesc,
            String deDesc) {
        Tab tab = new Tab(id, background, icon, Words.of(en, de), Words.of(enDesc, deDesc));
        tab.complete(icon, en + ": Complete", de + ": vollständig", "Complete every group of this page", "Vervollständige jede Gruppe dieser Seite");
        tabs.add(tab);
        return tab;
    }

    /** Steht dieser Fortschritt im Verzeichnis (und nicht in der alten Liste)? */
    public static boolean contains(Identifier id) {
        return id.getNamespace().equals(KingdomsAtWar.MODID) && index().byId.containsKey(id.getPath());
    }
}
