package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Entry;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.army.Recruitment;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.fishing.FishLog;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.fishing.Habitat;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.hero.Crystals;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes;
import io.github.sirschrolli.kingdomsatwar.magic.KnownSpells;
import io.github.sirschrolli.kingdomsatwar.magic.Spell;
import io.github.sirschrolli.kingdomsatwar.magic.StaffMastery;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.rules.DeathCounter;
import io.github.sirschrolli.kingdomsatwar.story.Chapter;
import io.github.sirschrolli.kingdomsatwar.story.Story;
import io.github.sirschrolli.kingdomsatwar.war.LordBonds;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** Die Zahlen, die über einen Spieler etwas aussagen – siehe {@link Meter}. */
public final class Meters {
    // =====================================================================================
    // Wege
    // =====================================================================================

    public static final Meter WALKED = Meter.blocks("walked", Stats.WALK_ONE_CM, Stats.SPRINT_ONE_CM, Stats.CROUCH_ONE_CM);
    /** Auf der Strichliste: Blöcke auf Tieren, deren Wege Minecraft nicht zählt (Drachen, Greife, Sternenrochen) – gemessen vom {@link Collector}. */
    static final String WINGED = "ride/winged";
    private static final Meter BY_HOOF = Meter.blocks("by_hoof", Stats.HORSE_ONE_CM, Stats.PIG_ONE_CM, Stats.STRIDER_ONE_CM, Stats.HAPPY_GHAST_ONE_CM,
            Stats.NAUTILUS_ONE_CM);
    public static final Meter RIDDEN = new Meter("tally/" + WINGED, player -> BY_HOOF.read(player) + Tally.of(player, WINGED));
    public static final Meter SWUM = Meter.blocks("swum", Stats.SWIM_ONE_CM, Stats.WALK_UNDER_WATER_ONE_CM, Stats.WALK_ON_WATER_ONE_CM);
    /** Wie viele Landschaften und Orte schon entdeckt sind. */
    public static final Meter LANDS = done("lands", entry -> entry.goal() instanceof Goal.Land);
    public static final Meter PLACES = done("places", entry -> entry.name().startsWith("place_"));

    // =====================================================================================
    // Kampf
    // =====================================================================================

    /** Alle Bosse, die das Bestiarium kennt. */
    public static final Meter BOSSES = new Meter("bosses", player -> Meter.sum(player, Stats.ENTITY_KILLED, Lists.BOSSES));

    // =====================================================================================
    // Handwerk
    // =====================================================================================

    public static final Meter STONE = mined("stone", () -> Lists.STONE);
    public static final Meter WOOD = mined("wood", () -> Lists.WOOD);
    public static final Meter DIAMONDS = mined("diamonds", () -> Lists.DIAMONDS);
    /** Aufgebrauchte Werkzeuge und Waffen. */
    public static final Meter BROKEN = new Meter("broken", player -> Meter.sum(player, Stats.ITEM_BROKEN, Lists.BREAKABLE));

    // =====================================================================================
    // Schmuck
    // =====================================================================================

    public static final Meter JEWELS_WORN = new Meter("jewels_worn", player -> jewels(player.getData(ModAttachments.ACCESSORIES)));

    /** Schmuck am Leib: Amulette, Ringe, Armreife und Gürtel, höchstens sieben. Rucksack, Kapuze, Wappenrock und Umhang sind kein Schmuck. */
    static int jewels(Worn worn) {
        int count = 0;
        for (AccessorySlot slot : List.of(AccessorySlot.NECKLACE, AccessorySlot.RING, AccessorySlot.BRACELET, AccessorySlot.BELT)) {
            for (int i = slot.first(); i < slot.first() + slot.count(); i++) {
                count += worn.get(i).isEmpty() ? 0 : 1;
            }
        }
        return count;
    }

    public static final Meter JEWELS = done("jewels", entry -> entry.name().startsWith("jewel_"));

    // =====================================================================================
    // Küche
    // =====================================================================================

    public static final Meter TASTED = done("tasted", entry -> entry.id().startsWith("kitchen/dish_") || entry.id().startsWith("kitchen/taste_"));
    /** Die Rezepte kennt die ganze Welt gemeinsam. */
    public static final Meter RECIPES = new Meter("recipes", player -> KitchenRecipes.known(player.level().getServer()).size());

    // =====================================================================================
    // Angeln
    // =====================================================================================

    /**
     * Was im Fischbuch steht, nach Gewässer, Kapitel und Seltenheit. Mit jedem Fang entsteht ein neues Buch ({@link FishLog#copy}); solange
     * es dasselbe ist, stimmt also auch die Zählung – sie wird für das zuletzt gelesene Buch gemerkt.
     */
    private static final class Catch {
        final int species;
        final int total;
        final int treasures;
        final int best;
        final int[] habitats = new int[Habitat.values().length];
        final int[] chapters = new int[FishSpecies.Chapter.values().length];
        final int[] rarities = new int[FishSpecies.Rarity.values().length];

        private static @Nullable FishLog lastLog;
        private static @Nullable Catch last;

        private Catch(FishLog log) {
            this.species = log.speciesCaught();
            this.total = log.totalCaught();
            this.treasures = log.treasures();
            int[] best = {0};
            log.forEach((fish, entry) -> {
                best[0] = Math.max(best[0], entry.best());
                fish.habitats().forEach(habitat -> this.habitats[habitat.ordinal()]++);
                this.chapters[fish.chapter().ordinal()]++;
                this.rarities[fish.rarity().ordinal()]++;
            });
            this.best = best[0];
        }

        static Catch of(ServerPlayer player) {
            FishLog log = player.getData(ModAttachments.FISH_LOG);
            Catch counted = last;
            if (counted == null || lastLog != log) {
                counted = new Catch(log);
                last = counted;
                lastLog = log;
            }
            return counted;
        }
    }

    public static final Meter FISH_SPECIES = new Meter("fish_species", player -> Catch.of(player).species);
    public static final Meter FISH_TOTAL = new Meter("fish_total", player -> Catch.of(player).total);
    public static final Meter FISH_TREASURES = new Meter("fish_treasures", player -> Catch.of(player).treasures);
    public static final Meter FISH_BEST = new Meter("fish_best", player -> Catch.of(player).best);

    public static Meter fish(Habitat habitat) {
        return new Meter("fish_habitat/" + habitat.name(), player -> Catch.of(player).habitats[habitat.ordinal()]);
    }

    public static Meter fish(FishSpecies.Chapter chapter) {
        return new Meter("fish_chapter/" + chapter.name(), player -> Catch.of(player).chapters[chapter.ordinal()]);
    }

    public static Meter fish(FishSpecies.Rarity rarity) {
        return new Meter("fish_rarity/" + rarity.name(), player -> Catch.of(player).rarities[rarity.ordinal()]);
    }

    // =====================================================================================
    // Siedlung und Heer
    // =====================================================================================

    private static @Nullable Town town(ServerPlayer player) {
        return Towns.of(player.level().getServer()).ruledBy(player.getUUID());
    }

    /** Die Stufe der eigenen Siedlung (0 = keine, 1 = Lager … 5 = Stadt). */
    public static final Meter TOWN_TIER = town("town_tier", town -> town.tier().ordinal() + 1);
    public static final Meter RESIDENTS = town("residents", town -> town.residents().size());
    public static final Meter BEDS = town("beds", Town::capacity);
    public static final Meter BUILDINGS = town("buildings", town -> town.buildings().size());
    public static final Meter CROWNED = town("crowned", town -> town.crowned() ? 1 : 0);
    public static final Meter CO_RULERS = town("co_rulers", town -> town.coRulers().size());

    private static Meter town(String id, java.util.function.ToLongFunction<Town> gauge) {
        return new Meter("town/" + id, player -> {
            Town town = town(player);
            return town == null ? 0 : gauge.applyAsLong(town);
        });
    }

    public static Meter building(BuildingType type) {
        return town("building/" + type.id(), town -> town.count(type));
    }

    public static Meter profession(Profession profession) {
        return town("profession/" + profession.getSerializedName(), town -> town.count(profession));
    }

    public static final Meter ARMY = new Meter("army", player -> Recruitment.armySize(player.level(), player.getUUID()));
    /** Eroberte Stammburgen. */
    public static final Meter CASTLES = new Meter("castles", player -> {
        RealmState state = RealmState.of(player.level());
        int count = 0;
        for (Realm realm : state.known()) {
            count += player.getUUID().equals(state.conqueror(realm)) ? 1 : 0;
        }
        return count;
    });
    /** Wie viele Spieler zur eigenen Gruppe gehören (man selbst zählt mit; 0 = keine Gruppe). */
    public static final Meter GROUP = new Meter("group", player -> {
        Groups.Party party = Groups.partyOf(player);
        return party == null ? 0 : party.members().size();
    });
    /** Andere Spieler, die dem Herrn der Siedlung die Treue geschworen haben. */
    public static final Meter VASSALS = new Meter("vassals", player -> {
        Town town = town(player);
        return town == null ? 0 : LordBonds.of(player.level().getServer()).vassalsOf(town.id()).size();
    });

    // =====================================================================================
    // Meilensteine
    // =====================================================================================

    public static final Meter LEVEL = new Meter("level", player -> HeroLevel.of(player).level());
    public static final Meter HEARTS = new Meter("hearts", player -> Crystals.of(player).hearts());
    public static final Meter MANA = new Meter("mana", player -> Crystals.of(player).mana());
    public static final Meter QUESTS = new Meter("quests", player -> Quests.of(player).done());
    public static final Meter REPUTATION = new Meter("reputation", Reputation::points);
    public static final Meter COINS = new Meter("coins", Coins::total);
    public static final Meter DEATHS = new Meter("deaths", DeathCounter::deaths);
    /** Spielzeit in Stunden. */
    public static final Meter HOURS = new Meter("hours", player -> player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 72_000L);
    /** Tage (der Spielwelt) seit dem letzten Tod. */
    public static final Meter DAYS_ALIVE = new Meter("days_alive", player -> player.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH)) / 24_000L);
    public static final Meter NIGHTS = Meter.stats("nights", Stats.SLEEP_IN_BED, Stats.SLEEP_IN_STRAW_BED);
    /** Schaden in Lebenspunkten (Minecraft zählt Zehntel). */
    public static final Meter DAMAGE = new Meter("damage", player -> player.getStats().getValue(Stats.CUSTOM.get(Stats.DAMAGE_DEALT)) / 10L);
    public static final Meter BLOCKED = new Meter("blocked", player -> player.getStats().getValue(Stats.CUSTOM.get(Stats.DAMAGE_BLOCKED_BY_SHIELD)) / 10L);
    public static final Meter HURT = new Meter("hurt", player -> player.getStats().getValue(Stats.CUSTOM.get(Stats.DAMAGE_TAKEN)) / 10L);
    /** Geschäfte: mit den Händlern der Königreiche und mit gewöhnlichen Dorfbewohnern. */
    public static final Meter TRADES = new Meter("tally/trade", player -> Tally.of(player, "trade")
            + (long) player.getStats().getValue(Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER)));
    /** Alle Fortschritte dieser Mod zusammen. */
    public static final Meter ADVANCEMENTS = new Meter("advancements", Collector::count);

    /** Ein Ast des Talentbaums ist ganz ausgebaut. */
    public static Meter branch(HeroSkill.Branch branch) {
        return new Meter("branch/" + branch.getSerializedName(), player -> HeroLevel.full(HeroLevel.of(player), branch) ? 1 : 0);
    }

    /** Wie viele Äste ganz ausgebaut sind. */
    public static final Meter BRANCHES = new Meter("branches", player -> {
        HeroLevel.Hero hero = HeroLevel.of(player);
        int count = 0;
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            count += !branch.trunk() && HeroLevel.full(hero, branch) ? 1 : 0;
        }
        return count;
    });

    /** Dieses Kapitel der Geschichte ist erreicht (die Kapitel davor also geschafft). */
    public static Meter chapter(Chapter chapter) {
        return new Meter("chapter/" + chapter.id(), player -> Story.current(player).ordinal() >= chapter.ordinal() ? 1 : 0);
    }

    /** Der höchste Rang eines Zauberstabs im Inventar (0 = keiner, 1 = Lehrling …). */
    public static final Meter STAFF = new Meter("staff", player -> {
        int best = 0;
        for (ItemStack stack : player.getInventory()) {
            if (stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.magic.AetheritStaffItem) {
                best = Math.max(best, StaffMastery.rank(stack).ordinal() + 1);
            }
        }
        return best;
    });

    /** Die Stufe eines Zaubers in einem Stab im Inventar (0 = unbekannt). */
    public static Meter spell(Spell spell) {
        return new Meter("spell/" + spell.name(), player -> {
            int best = 0;
            for (ItemStack stack : player.getInventory()) {
                if (stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.magic.AetheritStaffItem) {
                    best = Math.max(best, KnownSpells.of(stack).level(spell));
                }
            }
            return best;
        });
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Aufgezählte Dinge – erst gebaut, wenn jemand danach fragt. */
    private static final class Lists {
        static final List<EntityType<?>> BOSSES = bosses();
        static final List<Block> STONE = tagged(Set.of(BlockTags.BASE_STONE_OVERWORLD, BlockTags.BASE_STONE_NETHER), List.of(Blocks.END_STONE, Blocks.SANDSTONE,
                Blocks.RED_SANDSTONE, Blocks.BASALT, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK, Blocks.COBBLESTONE, Blocks.TERRACOTTA));
        static final List<Block> WOOD = tagged(Set.of(BlockTags.LOGS), List.of());
        static final List<Block> DIAMONDS = tagged(Set.of(net.neoforged.neoforge.common.Tags.Blocks.ORES_DIAMOND), List.of());
        static final List<Item> BREAKABLE = breakable();

        private static List<EntityType<?>> bosses() {
            List<EntityType<?>> types = new ArrayList<>();
            for (String group : List.of("dragons", "mages", "great", "keepers")) {
                Group bosses = Catalogue.index().group("bestiary/" + group);
                if (bosses != null) {
                    for (Entry entry : bosses.entries()) {
                        // der Rankling begleitet Verdantis nur
                        if (entry.goal() instanceof Goal.Seen seen && seen.type() != ModEntities.VINELING.get()) {
                            types.add(seen.type());
                        }
                    }
                }
            }
            return List.copyOf(types);
        }

        private static List<Block> tagged(Set<TagKey<Block>> tags, List<Block> more) {
            List<Block> blocks = new ArrayList<>(more);
            for (TagKey<Block> tag : tags) {
                BuiltInRegistries.BLOCK.getTagOrEmpty(tag).forEach(holder -> {
                    if (!blocks.contains(holder.value())) {
                        blocks.add(holder.value());
                    }
                });
            }
            return List.copyOf(blocks);
        }

        private static List<Item> breakable() {
            List<Item> items = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item.components().has(net.minecraft.core.component.DataComponents.MAX_DAMAGE)) {
                    items.add(item);
                }
            }
            return List.copyOf(items);
        }
    }

    private Meters() {}

    private static Meter mined(String id, java.util.function.Supplier<List<Block>> blocks) {
        return new Meter("mined/" + id, player -> Meter.sum(player, Stats.BLOCK_MINED, blocks.get()));
    }

    /** Wie viele Einträge einer Sorte schon erreicht sind. */
    private static Meter done(String id, Predicate<Entry> which) {
        return new Meter("done/" + id, player -> Collector.count(player, which));
    }

    static boolean isDone(ServerPlayer player, Entry entry) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(entry.identifier());
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }
}
