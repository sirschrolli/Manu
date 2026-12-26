package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DepthCompassItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonEnchantments;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.EmberHammerItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.GraveSickleItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.RimeBowItem;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Beute der Dungeons (seit 3.2.7): Etage für Etage besser, die Grabesruhe, der Ring der Spiegelbilder und der Talisman der Wahrheit
 * sehr selten und nur tief unten, die Beute jeder Dungeonart nur in ihren eigenen Dungeons – und was die neuen Stücke tun.
 */
final class DungeonLootGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FLOORS = test("dungeon_loot_floors", DungeonLootGameTests::floors);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RARE = test("dungeon_loot_rare", DungeonLootGameTests::rare);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> THEMES = test("dungeon_loot_themes", DungeonLootGameTests::themes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPOILS = test("dungeon_spoils_themed",
            DungeonLootGameTests::spoils);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CARRIED = test("dungeon_loot_carried",
            DungeonLootGameTests::carriedLoot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EXCHANGE = test("dungeon_loot_exchange",
            DungeonLootGameTests::exchange);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ONLY_PLAYERS = test("dungeon_only_players",
            DungeonLootGameTests::onlyPlayers);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOMB = test("dungeon_spoils_tomb",
            DungeonLootGameTests::tomb);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEST = test("dungeon_spoils_nest",
            DungeonLootGameTests::nest);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FUNGAL = test("dungeon_spoils_fungal",
            DungeonLootGameTests::fungal);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLOCKWORK = test("dungeon_spoils_clockwork",
            DungeonLootGameTests::clockwork);

    private static final List<ResourceKey<LootTable>> TABLES = List.of(ModLootTables.DUNGEON_ROOM, ModLootTables.DUNGEON_TREASURE,
            ModLootTables.DUNGEON_SECRET, ModLootTables.DUNGEON_LOCKED, ModLootTables.DUNGEON_VAULT);

    private DungeonLootGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test : List.of(FLOORS, RARE, THEMES, SPOILS, CARRIED, EXCHANGE,
                ONLY_PLAYERS, TOMB, NEST, FUNGAL, CLOCKWORK)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Dungeon dieser Art auf dem Testserver (nur sein Eintrag – gebaut wird nichts; die Beute fragt nur, wo die Truhe steht). */
    private static DungeonWorlds.Dungeon dungeon(ServerLevel level, int index, DungeonTheme theme) {
        DungeonWorlds.standIn(Level.OVERWORLD);
        return DungeonWorlds.of(level.getServer()).createAt(index, level.dimension(), new BlockPos(index * 16, 90, -4000), theme, 7000L + index,
                DungeonBane.CAT_EYES);
    }

    /** Wo eine Truhe auf Ebene {@code floor} steht (mitten in einem Feld, auf dem Boden). */
    private static Vec3 chestAt(DungeonWorlds.Dungeon dungeon, int floor) {
        return Vec3.atCenterOf(DungeonRealm.cellCenter(dungeon.index(), floor, 6, 6));
    }

    /** Eine Truhe dieser Tabelle an dieser Stelle öffnen (mit allem, was dazugehört: auch der Kargheit). */
    private static List<ItemStack> open(ServerLevel level, ResourceKey<LootTable> key, Vec3 at, long seed) {
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST);
        return table.getRandomItems(params, seed);
    }

    /** Ein grobes Maß für den Wert einer Truhe. */
    private static double value(List<ItemStack> loot) {
        double sum = 0.0;
        for (ItemStack stack : loot) {
            sum += value(stack);
        }
        return sum;
    }

    private static double value(ItemStack stack) {
        double each;
        if (stack.is(Items.NETHERITE_SCRAP)) {
            each = 25.0;
        } else if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            each = 40.0;
        } else if (stack.is(Items.GOLD_BLOCK)) {
            each = 18.0;
        } else if (stack.is(Items.DIAMOND)) {
            each = 8.0;
        } else if (stack.is(ModItems.GEMSTONE.get()) || stack.is(Items.GOLDEN_APPLE)) {
            each = 6.0;
        } else if (stack.is(Items.EMERALD) || stack.is(Items.GOLD_INGOT)) {
            each = 2.0;
        } else if (stack.is(Items.EXPERIENCE_BOTTLE)) {
            each = 1.5;
        } else if (DungeonSpoils.isSpoil(stack)) {
            each = 20.0;
        } else if (stack.getRarity() == Rarity.EPIC) {
            each = 20.0;
        } else if (stack.getRarity() == Rarity.RARE) {
            each = 8.0;
        } else if (stack.isDamageableItem()) {
            each = stack.is(Items.IRON_SWORD) || stack.is(Items.CHAINMAIL_HELMET) || stack.is(Items.SHIELD) ? 2.0 : 6.0;
        } else {
            each = 0.25;
        }
        double sum = each * stack.getCount();
        for (ItemEnchantments enchantments : new ItemEnchantments[] {stack.get(DataComponents.ENCHANTMENTS),
                stack.get(DataComponents.STORED_ENCHANTMENTS)}) {
            if (enchantments != null) {
                for (var entry : enchantments.entrySet()) {
                    sum += 2.0 * entry.getIntValue();
                }
            }
        }
        return sum;
    }

    private static boolean graveRest(ItemStack stack) {
        ItemEnchantments stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored == null) {
            return false;
        }
        for (var entry : stored.entrySet()) {
            if (entry.getKey().is(DungeonEnchantments.GRAVE_REST)) {
                return true;
            }
        }
        return false;
    }

    private static String name(ResourceKey<LootTable> key) {
        return key.identifier().getPath().replace("chests/site/", "");
    }

    // =====================================================================================
    // Etage für Etage besser
    // =====================================================================================

    /**
     * Jede Truhenart ist Etage für Etage wertvoller: Auf Ebene 2 liegt im Mittel mehr als auf der obersten, auf Ebene 4 mehr als auf 2,
     * zuunterst am meisten. Dazu gibt es tief unten, was es oben nicht gibt: Diamantausrüstung, Netheritschrott.
     */
    private static void floors(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        DungeonWorlds.Dungeon dungeon = dungeon(level, 380, DungeonTheme.FORGE);
        // (die Kammertruhen werden von Ebene 0 zu Ebene 2 nur wenig besser: genug Truhen, dass der Zufall das nicht verdeckt)
        int samples = 1200;
        for (ResourceKey<LootTable> table : TABLES) {
            StringBuilder line = new StringBuilder(name(table)).append(':');
            double last = -1.0;
            int lastFloor = -1;
            for (int floor : new int[] {0, 2, 4, 6}) {
                double sum = 0.0;
                for (int k = 0; k < samples; k++) {
                    sum += value(open(level, table, chestAt(dungeon, floor), 1_000_003L * floor + 7919L * k + table.hashCode()));
                }
                double mean = sum / samples;
                line.append(String.format(Locale.ROOT, " Ebene %d: %.1f", floor, mean));
                if (mean <= last) {
                    problems.add(String.format(Locale.ROOT, "%s: Ebene %d (%.1f) nicht besser als Ebene %d (%.1f)", name(table), floor, mean,
                            lastFloor, last));
                }
                last = mean;
                lastFloor = floor;
            }
            KingdomsAtWar.LOGGER.info("[Test] Beute je Ebene – {}", line);
        }
        // zuunterst gibt es, was es oben nie gibt
        boolean diamondGear = false;
        boolean netherite = false;
        for (int k = 0; k < 600 && !(diamondGear && netherite); k++) {
            for (ItemStack stack : open(level, ModLootTables.DUNGEON_LOCKED, chestAt(dungeon, 6), 31L * k + 5L)) {
                diamondGear |= stack.isEnchanted() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().startsWith("diamond_");
                netherite |= stack.is(Items.NETHERITE_SCRAP);
            }
        }
        if (!diamondGear) {
            problems.add("zuunterst keine verzauberte Diamantausrüstung in 600 verschlossenen Truhen");
        }
        if (!netherite) {
            problems.add("zuunterst kein Netheritschrott in 600 verschlossenen Truhen");
        }
        for (int k = 0; k < 600; k++) {
            for (ItemStack stack : open(level, ModLootTables.DUNGEON_ROOM, chestAt(dungeon, 0), 17L * k + 3L)) {
                if (stack.is(Items.NETHERITE_SCRAP) || stack.isEnchanted() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().startsWith("diamond_")) {
                    problems.add("oben in einer Kammer schon " + stack.getItem());
                    k = 600;
                    break;
                }
            }
        }
        finish(helper, problems);
    }

    // =====================================================================================
    // Sehr selten: Grabesruhe, Ring der Spiegelbilder, Talisman der Wahrheit
    // =====================================================================================

    /**
     * Die Grabesruhe, der Ring der Spiegelbilder und der Talisman der Wahrheit liegen oben nie (auf den ersten beiden Ebenen in keiner
     * Truhe) und auch zuunterst nur selten; ein Buch der Tiefe aus dem gewöhnlichen Topf ist nie die Grabesruhe.
     */
    private static void rare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        DungeonWorlds.Dungeon dungeon = dungeon(level, 381, DungeonTheme.CRYPT);
        Item mirror = AccessoryItems.get(Accessory.MIRROR_RING);
        Item truth = AccessoryItems.get(Accessory.TRUTH_TALISMAN);
        // oben: nie (die Schatzkammer hinter dem Endgegner liegt immer tiefer und zählt hier nicht)
        for (ResourceKey<LootTable> table : TABLES.subList(0, 4)) {
            for (int floor = 0; floor <= 1; floor++) {
                for (int k = 0; k < 1500; k++) {
                    for (ItemStack stack : open(level, table, chestAt(dungeon, floor), 104_729L * k + floor * 13L + table.hashCode())) {
                        if (graveRest(stack) || stack.is(mirror) || stack.is(truth)) {
                            problems.add(name(table) + " auf Ebene " + floor + ": " + stack.getHoverName().getString());
                            k = 1500;
                            break;
                        }
                    }
                }
            }
        }
        // zuunterst: selten
        for (ResourceKey<LootTable> table : TABLES) {
            int grave = 0;
            int mirrors = 0;
            int truths = 0;
            int samples = 3000;
            for (int k = 0; k < samples; k++) {
                for (ItemStack stack : open(level, table, chestAt(dungeon, 6), 7_919L * k + 1L + table.hashCode())) {
                    grave += graveRest(stack) ? 1 : 0;
                    mirrors += stack.is(mirror) ? 1 : 0;
                    truths += stack.is(truth) ? 1 : 0;
                }
            }
            KingdomsAtWar.LOGGER.info("[Test] Zuunterst in {} Truhen {}: Grabesruhe {}, Ring der Spiegelbilder {}, Talisman der Wahrheit {}", samples,
                    name(table), grave, mirrors, truths);
            if (grave > samples * 0.05 || mirrors > samples * 0.05 || truths > samples * 0.04) {
                problems.add(name(table) + " zuunterst zu oft: Grabesruhe " + grave + ", Spiegelring " + mirrors + ", Talisman " + truths + " in "
                        + samples);
            }
        }
        // der gewöhnliche Topf der Bücher der Tiefe hat keine Grabesruhe
        Holder<Enchantment> graveRest = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(DungeonEnchantments.GRAVE_REST);
        if (graveRest.is(ModTags.Enchantments.LOOT_DUNGEON_COMMON)) {
            problems.add("die Grabesruhe liegt im gewöhnlichen Topf der Bücher der Tiefe");
        }
        finish(helper, problems);
    }

    // =====================================================================================
    // Jede Dungeonart hat ihre eigene Beute
    // =====================================================================================

    /** In jeder Dungeonart liegt ihre eigene Beute – und nie die einer anderen Art. */
    private static void themes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        int index = 382;
        for (DungeonTheme theme : DungeonTheme.values()) {
            DungeonWorlds.Dungeon dungeon = dungeon(level, index++, theme);
            Set<Item> own = new HashSet<>(DungeonSpoils.themed(theme));
            Set<Item> foreign = new HashSet<>();
            for (DungeonTheme other : DungeonTheme.values()) {
                if (other != theme) {
                    foreign.addAll(DungeonSpoils.themed(other));
                }
            }
            Set<Item> found = new HashSet<>();
            for (ResourceKey<LootTable> table : List.of(ModLootTables.DUNGEON_LOCKED, ModLootTables.DUNGEON_VAULT)) {
                for (int k = 0; k < 800; k++) {
                    for (ItemStack stack : open(level, table, chestAt(dungeon, 6), 524_287L * k + theme.ordinal() + table.hashCode())) {
                        if (foreign.contains(stack.getItem())) {
                            problems.add(theme.id() + ": fremde Beute " + stack.getHoverName().getString());
                        }
                        if (own.contains(stack.getItem())) {
                            found.add(stack.getItem());
                        }
                    }
                }
            }
            if (!found.containsAll(own)) {
                List<String> missing = new ArrayList<>();
                for (Item item : own) {
                    if (!found.contains(item)) {
                        missing.add(BuiltInRegistries.ITEM.getKey(item).getPath());
                    }
                }
                problems.add(theme.id() + ": eigene Beute nie gefunden: " + missing);
            }
        }
        // die eigene Beute ist Dungeonbeute: kein Rezept, als Dungeonbeute erkannt (die Waffen und der Kompass), das Kleinod besonders
        var recipes = level.getServer().getRecipeManager().getRecipes();
        for (DungeonTheme theme : DungeonTheme.values()) {
            for (Item item : DungeonSpoils.themed(theme)) {
                String path = BuiltInRegistries.ITEM.getKey(item).getPath();
                if (recipes.stream().anyMatch(holder -> holder.id().identifier().getPath().equals(path))) {
                    problems.add("Rezept für " + path);
                }
                if (!DungeonSpoils.isSpoil(new ItemStack(item))) {
                    problems.add("nicht als Dungeonbeute erkannt: " + path);
                }
            }
        }
        if (!DungeonSpoils.isSpoil(new ItemStack(DungeonSpoils.DEPTH_COMPASS.get()))) {
            problems.add("der Kompass der Tiefe ist keine Dungeonbeute");
        }
        finish(helper, problems);
    }

    // =====================================================================================
    // Was die neuen Stücke tun
    // =====================================================================================

    /**
     * Ein Untoter ohne eigenen Willen. (Die Mod macht aus einem frischen Zombie mitunter einen Wiedergänger – dann zählt der, der wirklich
     * in der Welt steht.)
     */
    private static Mob zombie(ServerLevel level, BlockPos at, List<Entity> spawned) {
        Zombie zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        zombie.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(zombie);
        Mob mob = level.getEntity(zombie.getUUID()) instanceof Mob placed ? placed : zombie;
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        spawned.add(mob);
        return mob;
    }

    /**
     * Die Grabsichel fängt Seelen (höchstens fünf) und lässt sie in die Feinde ringsum fahren; der Glutkernhammer setzt in Brand, und ein
     * Sprungschlag schickt die Glutwelle; der Gezeitendolch trifft von hinten härter; die Pfeile des Raureifbogens verlangsamen. Der Ring
     * der Totenwache schwächt die Treffer der Untoten, das Essenherz setzt Angreifer in Brand, das Frostherz lässt sie erstarren und
     * seinen Träger nie erfrieren, die Tiefenperle gibt im Wasser die Meereskraft. Der Kompass der Tiefe zeigt zum Tor des Wächters.
     */
    private static void spoils(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<Entity> spawned = new ArrayList<>();
        ServerPlayer hero = MageGameTests.survivalPlayer(helper, "Beutejaeger", new EmbeddedChannel[1], 0);
        ServerPlayer plain = MageGameTests.survivalPlayer(helper, "Ohne-Beute", new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(hero);
        DungeonGameTests.vulnerable(plain);
        BlockPos base = helper.absolutePos(new BlockPos(4, 2, 4));
        DungeonGameTests.teleport(hero, base);
        DungeonGameTests.teleport(plain, base.east(10));
        Runnable cleanup = () -> {
            spawned.forEach(Entity::discard);
            level.setBlock(base, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(base.above(), Blocks.AIR.defaultBlockState(), 3);
            level.getServer().getPlayerList().remove(hero);
            level.getServer().getPlayerList().remove(plain);
        };
        try {
            // ---- die Grabsichel
            ItemStack sickle = new ItemStack(DungeonSpoils.GRAVE_SICKLE.get());
            hero.setItemInHand(InteractionHand.MAIN_HAND, sickle);
            for (int k = 0; k < 7; k++) {
                Mob victim = zombie(level, base.offset(2, 0, k - 3), spawned);
                victim.hurtServer(level, level.damageSources().playerAttack(hero), 100.0f);
            }
            if (GraveSickleItem.souls(hero.getMainHandItem()) != GraveSickleItem.MAX_SOULS) {
                problems.add("Grabsichel: " + GraveSickleItem.souls(hero.getMainHandItem()) + " Seelen nach sieben Feinden statt "
                        + GraveSickleItem.MAX_SOULS);
            }
            Mob near = zombie(level, base.offset(-3, 0, 0), spawned);
            Mob far = zombie(level, base.offset(-12, 0, 0), spawned);
            hero.setHealth(10.0f);
            int hit = GraveSickleItem.release(level, hero, hero.getMainHandItem());
            if (hit < 1 || near.getHealth() > near.getMaxHealth() - GraveSickleItem.SOUL_DAMAGE * GraveSickleItem.MAX_SOULS + 0.01f
                    || far.getHealth() < far.getMaxHealth()) {
                long alive = spawned.stream().filter(Entity::isAlive).count();
                boolean direct = near.hurtServer(level, level.damageSources().generic(), 1.0f);
                problems.add("Grabsichel: die Seelen trafen " + hit + " (nah " + near.getHealth() + ", fern " + far.getHealth() + "; lebend "
                        + alive + ", Held bei " + hero.blockPosition().toShortString() + ", nah bei " + near.blockPosition().toShortString()
                        + ", direkt verletzbar " + direct + ")");
            }
            if (Math.abs(hero.getHealth() - 15.0f) > 0.01f || GraveSickleItem.souls(hero.getMainHandItem()) != 0) {
                problems.add("Grabsichel: Leben " + hero.getHealth() + " statt 15, " + GraveSickleItem.souls(hero.getMainHandItem()) + " Seelen übrig");
            }
            near.discard();
            far.discard();

            // ---- der Glutkernhammer: brennt, und der Sprungschlag schickt die Welle
            ItemStack hammer = new ItemStack(DungeonSpoils.EMBER_HAMMER.get());
            hero.setItemInHand(InteractionHand.MAIN_HAND, hammer);
            Mob struck = zombie(level, base.offset(0, 0, 3), spawned);
            Mob beside = zombie(level, base.offset(2, 0, 3), spawned);
            Mob distant = zombie(level, base.offset(0, 0, 9), spawned);
            EmberHammerItem.slam(hero);
            DungeonSpoils.EMBER_HAMMER.get().hurtEnemy(hammer, struck, hero);
            if (!struck.isOnFire()) {
                problems.add("Glutkernhammer: der Getroffene brennt nicht");
            }
            if (beside.getHealth() >= beside.getMaxHealth() || !beside.isOnFire()) {
                problems.add("Glutkernhammer: die Glutwelle traf den Nachbarn nicht (" + beside.getHealth() + ", brennt " + beside.isOnFire() + ")");
            }
            if (distant.getHealth() < distant.getMaxHealth()) {
                problems.add("Glutkernhammer: die Glutwelle reicht zu weit");
            }
            float before = beside.getHealth();
            DungeonSpoils.EMBER_HAMMER.get().hurtEnemy(hammer, struck, hero);    // ohne Sprung: keine Welle
            if (beside.getHealth() < before) {
                problems.add("Glutkernhammer: Welle auch ohne Sprungschlag");
            }
            struck.discard();
            beside.discard();
            distant.discard();

            // ---- der Gezeitendolch: von hinten härter
            Mob mark = zombie(level, base.offset(0, 0, 2), spawned);
            mark.setYRot(0.0f);
            mark.setYBodyRot(0.0f);                                   // blickt nach Süden – vom Helden weg
            float wet = hero.isInWaterOrRain() ? io.github.sirschrolli.kingdomsatwar.dungeon.spoils.TideDaggerItem.WET_BONUS : 0.0f;
            float back = DungeonSpoils.TIDE_DAGGER.get().getAttackDamageBonus(mark, 4.0f, level.damageSources().playerAttack(hero));
            mark.setYRot(180.0f);
            mark.setYBodyRot(180.0f);                                 // blickt den Helden an
            float front = DungeonSpoils.TIDE_DAGGER.get().getAttackDamageBonus(mark, 4.0f, level.damageSources().playerAttack(hero));
            if (Math.abs(back - wet - 3.0f) > 0.01f || Math.abs(front - wet) > 0.01f) {
                problems.add("Gezeitendolch: von hinten +" + back + ", von vorn +" + front + " (Nässe " + wet + ")");
            }
            mark.discard();

            // ---- der Raureifbogen: seine Pfeile verlangsamen
            Mob target = zombie(level, base.offset(3, 0, 3), spawned);
            Arrow arrow = new Arrow(level, hero, new ItemStack(Items.ARROW), new ItemStack(DungeonSpoils.RIME_BOW.get()));
            arrow.addTag(RimeBowItem.RIME_ARROW);
            target.hurtServer(level, level.damageSources().arrow(arrow, hero), 2.0f);
            if (!target.hasEffect(MobEffects.SLOWNESS)) {
                problems.add("Raureifbogen: der Pfeil verlangsamt nicht");
            }
            target.discard();

            // ---- der Ring der Totenwache: Untote treffen schwächer
            Mob undead = zombie(level, base.offset(-2, 0, -2), spawned);
            WornAccessories.set(hero, Worn.EMPTY.with(3, new ItemStack(AccessoryItems.get(Accessory.DEATHWATCH_RING))));
            hero.setHealth(20.0f);
            plain.setHealth(20.0f);
            hero.damageCooldownTime = 0;
            plain.damageCooldownTime = 0;
            hero.hurtServer(level, level.damageSources().mobAttack(undead), 6.0f);
            plain.hurtServer(level, level.damageSources().mobAttack(undead), 6.0f);
            float heroLoss = 20.0f - hero.getHealth();
            float plainLoss = 20.0f - plain.getHealth();
            if (plainLoss <= 0.0f || heroLoss > plainLoss * 0.75f) {
                problems.add("Ring der Totenwache: " + heroLoss + " Schaden statt weniger als " + plainLoss);
            }

            // ---- Essenherz und Frostherz: der Angreifer brennt und erstarrt
            WornAccessories.set(hero, Worn.EMPTY.with(1, new ItemStack(AccessoryItems.get(Accessory.FORGE_HEART)))
                    .with(2, new ItemStack(AccessoryItems.get(Accessory.FROST_HEART))));
            Mob brute = zombie(level, base.offset(2, 0, -2), spawned);
            hero.setHealth(20.0f);
            hero.damageCooldownTime = 0;
            hero.hurtServer(level, level.damageSources().mobAttack(brute), 2.0f);
            if (!brute.isOnFire() || !brute.hasEffect(MobEffects.SLOWNESS)) {
                problems.add("Essen- und Frostherz: der Angreifer brennt " + brute.isOnFire() + ", erstarrt " + brute.hasEffect(MobEffects.SLOWNESS));
            }
            // das Frostherz: nie erfrieren; die Tiefenperle: Meereskraft im Wasser
            WornAccessories.set(hero, Worn.EMPTY.with(1, new ItemStack(AccessoryItems.get(Accessory.FROST_HEART)))
                    .with(2, new ItemStack(AccessoryItems.get(Accessory.ABYSS_PEARL))));
            hero.setTicksFrozen(120);
            level.setBlock(base, Blocks.WATER.defaultBlockState(), 3);
            level.setBlock(base.above(), Blocks.WATER.defaultBlockState(), 3);
            hero.doTick();

            // ---- der Kompass der Tiefe: im Dungeon zum Tor des Wächters, draußen ohne Ziel
            DungeonWorlds.Dungeon dungeon = dungeon(level, 386, DungeonTheme.SUNKEN);
            DungeonPlan plan = dungeon.plan();
            ArmorStand carrier = new ArmorStand(level, 0.0, 0.0, 0.0);
            Vec3 inside = Vec3.atBottomCenterOf(DungeonRealm.cellCenter(dungeon.index(), 0, plan.startI(), 0));
            carrier.setPos(inside.x, DungeonRealm.floorY(0), inside.z);
            ItemStack compass = new ItemStack(DungeonSpoils.DEPTH_COMPASS.get());
            DepthCompassItem.update(compass, level, carrier);
            var tracker = compass.get(DataComponents.LODESTONE_TRACKER);
            BlockPos expected = DepthCompassItem.target(dungeon, 0);
            DungeonPlan.GateSpot door = plan.bossDoor(0);
            if (tracker == null || tracker.target().isEmpty() || expected == null || !tracker.target().get().pos().equals(expected)) {
                problems.add("Kompass der Tiefe: kein Ziel im Dungeon (" + tracker + ")");
            } else if (door != null && !expected.equals(DungeonRealm.cellCenter(dungeon.index(), 0, door.i(), door.j())
                    .relative(door.dir(), DungeonRealm.CELL / 2))) {
                problems.add("Kompass der Tiefe: zeigt nicht zum Tor des Wächters");
            }
            carrier.setPos(999 * DungeonRealm.SPACING, 100.0, 0.0);
            DepthCompassItem.update(compass, level, carrier);
            if (compass.has(DataComponents.LODESTONE_TRACKER)) {
                problems.add("Kompass der Tiefe: behält sein Ziel außerhalb der Dungeons");
            }
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        if (!problems.isEmpty()) {
            cleanup.run();
            helper.fail(String.join("; ", problems));
            return;
        }
        // nach einem Takt der Beute (alle zehn Ticks): nicht mehr gefroren, und die Meereskraft
        helper.runAfterDelay(25, () -> {
            List<String> late = new ArrayList<>();
            if (hero.getTicksFrozen() > 0) {
                late.add("Frostherz: noch " + hero.getTicksFrozen() + " Ticks gefroren");
            }
            if (!hero.isInWater()) {
                late.add("(der Held steht nicht im Wasser)");
            } else if (!hero.hasEffect(MobEffects.CONDUIT_POWER)) {
                late.add("Tiefenperle: keine Meereskraft im Wasser");
            }
            cleanup.run();
            if (late.isEmpty()) {
                helper.succeed();
            } else {
                helper.fail(String.join("; ", late));
            }
        });
    }

    /**
     * Die Beute des Sandgrabs (3.3.3): Der Chepesch ist ein Schwert mit halbem Schwunghieb, und sein Haken reißt Schilde fünf Sekunden
     * lang beiseite. Das Skarabäus-Amulett lässt seinen Träger nicht blenden (nur ein Boss kann es) und lässt ihn unter zwei Herzen neu
     * erwachen – einmal, dann ruht es zwei Minuten.
     */
    private static void tomb(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<Entity> spawned = new ArrayList<>();
        ServerPlayer hero = MageGameTests.survivalPlayer(helper, "Grabraeuber", new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(hero);
        BlockPos base = helper.absolutePos(new BlockPos(4, 2, 4));
        DungeonGameTests.teleport(hero, base);
        Runnable cleanup = () -> {
            spawned.forEach(Entity::discard);
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.wakeScarab(hero);
            level.getServer().getPlayerList().remove(hero);
        };
        try {
            // ---- der Chepesch
            if (!DungeonSpoils.themed(DungeonTheme.TOMB).contains(DungeonSpoils.KHOPESH.get())
                    || !DungeonSpoils.themed(DungeonTheme.TOMB).contains(AccessoryItems.get(Accessory.SCARAB_AMULET))) {
                problems.add("Sandgrab: Chepesch und Skarabäus-Amulett sind nicht seine Beute");
            }
            ItemStack khopesh = new ItemStack(DungeonSpoils.KHOPESH.get());
            if (!khopesh.is(net.minecraft.tags.ItemTags.SWORDS) || !khopesh.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SWORD_SWEEP)) {
                problems.add("Chepesch: kein Schwert, kein Schwunghieb");
            }
            double sweep = 0.0;
            double damage = 0.0;
            for (var entry : khopesh.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,
                    net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY).modifiers()) {
                if (entry.attribute().value() == net.minecraft.world.entity.ai.attributes.Attributes.SWEEPING_DAMAGE_RATIO.value()) {
                    sweep += entry.modifier().amount();
                }
                if (entry.attribute().value() == net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE.value()) {
                    damage += entry.modifier().amount();
                }
            }
            if (Math.abs(sweep - DungeonSpoils.KHOPESH_SWEEP) > 0.001 || Math.abs(damage - 6.5) > 0.001) {
                problems.add("Chepesch: Schwunghieb " + sweep + " statt " + DungeonSpoils.KHOPESH_SWEEP + ", Schaden " + damage + " statt 6.5");
            }
            hero.setItemInHand(InteractionHand.MAIN_HAND, khopesh);
            if (hero.getSecondsToDisableBlocking() < 5.0f) {
                problems.add("Chepesch: reißt Schilde nur " + hero.getSecondsToDisableBlocking() + " s beiseite");
            }
            hero.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

            // ---- das Skarabäus-Amulett: nicht blenden – außer ein Boss
            WornAccessories.set(hero, Worn.EMPTY.with(1, new ItemStack(AccessoryItems.get(Accessory.SCARAB_AMULET))));
            hero.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
            if (hero.hasEffect(MobEffects.BLINDNESS)) {
                problems.add("Skarabäus-Amulett: geblendet");
            }
            Mob pharaoh = zombie(level, base.offset(3, 0, 3), spawned);
            pharaoh.addTag(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher.BOSS_TAG);
            hero.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.BLINDNESS, 100, 0), pharaoh);
            if (!hero.hasEffect(MobEffects.BLINDNESS)) {
                problems.add("Skarabäus-Amulett: schützt auch vor der Blindheit eines Bosses");
            }
            hero.removeEffect(MobEffects.BLINDNESS);

            // ---- die Wiedergeburt: unter zwei Herzen Regeneration und ein Schild aus Gold, dann zwei Minuten Ruhe
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.wakeScarab(hero);
            hero.setHealth(8.0f);
            hero.damageCooldownTime = 0;
            hero.hurtServer(level, level.damageSources().generic(), 5.0f);
            if (!hero.isAlive() || !hero.hasEffect(MobEffects.REGENERATION) || hero.getAbsorptionAmount() < 3.9f) {
                problems.add("Skarabäus-Amulett: kein neues Erwachen bei " + hero.getHealth() + " Leben (Regeneration "
                        + hero.hasEffect(MobEffects.REGENERATION) + ", Schild " + hero.getAbsorptionAmount() + ")");
            }
            hero.removeEffect(MobEffects.REGENERATION);
            hero.removeEffect(MobEffects.ABSORPTION);
            hero.setAbsorptionAmount(0.0f);
            hero.setHealth(8.0f);
            hero.damageCooldownTime = 0;
            hero.hurtServer(level, level.damageSources().generic(), 5.0f);
            if (hero.hasEffect(MobEffects.REGENERATION)) {
                problems.add("Skarabäus-Amulett: erwacht gleich noch einmal");
            }
            // ohne Amulett: nichts
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.wakeScarab(hero);
            WornAccessories.set(hero, Worn.EMPTY);
            hero.setHealth(8.0f);
            hero.damageCooldownTime = 0;
            hero.hurtServer(level, level.damageSources().generic(), 5.0f);
            if (hero.hasEffect(MobEffects.REGENERATION)) {
                problems.add("Skarabäus-Amulett: wirkt auch ohne Amulett");
            }
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        cleanup.run();
        finish(helper, problems);
    }

    /**
     * Die Beute des Spinnennests (3.3.4): Der Giftzahn ist ein Dolch (wie ein Schwert verzauberbar), vergiftet, wen er trifft, und trifft
     * Vergiftete härter. Der Ring der Weberin: Spinnweben halten seinen Träger nicht mehr fest, und Gift wirkt nicht – außer dem eines
     * Bosses.
     */
    private static void nest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<Entity> spawned = new ArrayList<>();
        // ein Gang aus Stein, darüber frei (zum Gehen durchs Netz)
        for (int x = 1; x <= 8; x++) {
            for (int z = 3; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR);
                }
            }
        }
        ServerPlayer hero = MageGameTests.survivalPlayer(helper, "Spinnenfaenger", new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(hero);
        BlockPos base = helper.absolutePos(new BlockPos(2, 2, 4));
        DungeonGameTests.teleport(hero, base);
        Runnable cleanup = () -> {
            spawned.forEach(Entity::discard);
            WornAccessories.set(hero, Worn.EMPTY);
            level.getServer().getPlayerList().remove(hero);
        };
        try {
            if (!DungeonSpoils.themed(DungeonTheme.NEST).contains(DungeonSpoils.VENOM_FANG.get())
                    || !DungeonSpoils.themed(DungeonTheme.NEST).contains(AccessoryItems.get(Accessory.WEAVER_RING))) {
                problems.add("Spinnennest: Giftzahn und Ring der Weberin sind nicht seine Beute");
            }
            // ---- der Giftzahn
            ItemStack fang = new ItemStack(DungeonSpoils.VENOM_FANG.get());
            if (!fang.is(net.minecraft.tags.ItemTags.SWORDS)) {
                problems.add("Giftzahn: nicht wie ein Schwert verzauberbar");
            }
            var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.setNoAi(true);
            cow.snapTo(base.getX() + 4.5, base.getY(), base.getZ() + 0.5, 0.0f, 0.0f);
            level.addFreshEntity(cow);
            spawned.add(cow);
            var venom = (io.github.sirschrolli.kingdomsatwar.dungeon.spoils.VenomFangItem) fang.getItem();
            var source = level.damageSources().playerAttack(hero);
            if (venom.getAttackDamageBonus(cow, 4.0f, source) != 0.0f) {
                problems.add("Giftzahn: trifft Unvergiftete härter");
            }
            venom.hurtEnemy(fang, cow, hero);
            if (!cow.hasEffect(MobEffects.POISON)) {
                problems.add("Giftzahn: vergiftet nicht");
            }
            if (Math.abs(venom.getAttackDamageBonus(cow, 4.0f, source) - io.github.sirschrolli.kingdomsatwar.dungeon.spoils.VenomFangItem.VENOM_BONUS)
                    > 1.0e-4f) {
                problems.add("Giftzahn: trifft Vergiftete nicht härter");
            }

            // ---- der Ring der Weberin: kein Gift – außer von einem Boss
            WornAccessories.set(hero, Worn.EMPTY.with(AccessorySlot.RING.first(), new ItemStack(AccessoryItems.get(Accessory.WEAVER_RING))));
            hero.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 100, 0));
            if (hero.hasEffect(MobEffects.POISON)) {
                problems.add("Ring der Weberin: vergiftet");
            }
            Mob queen = zombie(level, base.offset(0, 0, 2), spawned);
            queen.addTag(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher.BOSS_TAG);
            hero.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 100, 0), queen);
            if (!hero.hasEffect(MobEffects.POISON)) {
                problems.add("Ring der Weberin: schützt auch vor dem Gift eines Bosses");
            }
            hero.removeEffect(MobEffects.POISON);
            // ...und kein Netz hält ihn fest: ein Schritt im Netz geht ganz, ohne Ring nur ein Viertel
            double free = stepInWeb(level, hero);
            WornAccessories.set(hero, Worn.EMPTY);
            double stuck = stepInWeb(level, hero);
            if (free < 0.9 || stuck > 0.4) {
                problems.add(String.format(Locale.ROOT, "Ring der Weberin: im Netz ein Schritt von %.2f mit Ring, %.2f ohne", free, stuck));
            }
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        cleanup.run();
        finish(helper, problems);
    }

    /**
     * Die Beute der Pilzhöhle (3.3.5): Die Sporenkeule ist wie ein Schwert verzauberbar und schwächt, wen sie trifft; wer unter ihr fällt,
     * dessen Sporen heilen den Träger und die Gefährten ringsum. Das Myzelamulett: Übelkeit wirkt nicht – außer der eines Bosses –, und
     * wer auf Erde, Moos oder Myzel steht, heilt langsam (auf Stein nicht).
     */
    private static void fungal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<Entity> spawned = new ArrayList<>();
        // ein Gang aus Moos, an einem Ende Stein, darüber frei
        for (int x = 1; x <= 8; x++) {
            for (int z = 3; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), x <= 6 ? net.minecraft.world.level.block.Blocks.MOSS_BLOCK
                        : net.minecraft.world.level.block.Blocks.STONE);
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR);
                }
            }
        }
        ServerPlayer hero = MageGameTests.survivalPlayer(helper, "Pilzsammler", new EmbeddedChannel[1], 0);
        ServerPlayer friend = MageGameTests.survivalPlayer(helper, "Pilzfreund", new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(hero);
        DungeonGameTests.vulnerable(friend);
        BlockPos base = helper.absolutePos(new BlockPos(2, 2, 4));
        DungeonGameTests.teleport(hero, base);
        DungeonGameTests.teleport(friend, base.offset(2, 0, 0));
        Runnable cleanup = () -> {
            spawned.forEach(Entity::discard);
            WornAccessories.set(hero, Worn.EMPTY);
            level.getServer().getPlayerList().remove(hero);
            level.getServer().getPlayerList().remove(friend);
        };
        try {
            if (!DungeonSpoils.themed(DungeonTheme.FUNGAL).contains(DungeonSpoils.SPORE_CLUB.get())
                    || !DungeonSpoils.themed(DungeonTheme.FUNGAL).contains(AccessoryItems.get(Accessory.MYCEL_AMULET))) {
                problems.add("Pilzhöhle: Sporenkeule und Myzelamulett sind nicht ihre Beute");
            }
            // ---- die Sporenkeule
            ItemStack club = new ItemStack(DungeonSpoils.SPORE_CLUB.get());
            if (!club.is(net.minecraft.tags.ItemTags.SWORDS)) {
                problems.add("Sporenkeule: nicht wie ein Schwert verzauberbar");
            }
            var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.setNoAi(true);
            cow.snapTo(base.getX() + 4.5, base.getY(), base.getZ() + 0.5, 0.0f, 0.0f);
            level.addFreshEntity(cow);
            spawned.add(cow);
            club.getItem().hurtEnemy(club, cow, hero);
            if (!cow.hasEffect(MobEffects.WEAKNESS)) {
                problems.add("Sporenkeule: schwächt nicht");
            }
            // ein Gegner fällt: seine Sporen heilen den Träger und den Gefährten
            hero.setHealth(10.0f);
            friend.setHealth(10.0f);
            cow.hurtServer(level, level.damageSources().playerAttack(hero), 1000.0f);
            club.getItem().hurtEnemy(club, cow, hero);
            if (hero.getHealth() < 10.0f + io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SporeClubItem.HEAL_SELF - 0.01f
                    || friend.getHealth() < 10.0f + io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SporeClubItem.HEAL_ALLIES - 0.01f) {
                problems.add(String.format(Locale.ROOT, "Sporenkeule: der Fall heilt nicht (Träger %.1f, Gefährte %.1f)", hero.getHealth(),
                        friend.getHealth()));
            }

            // ---- das Myzelamulett: keine Übelkeit – außer von einem Boss
            WornAccessories.set(hero, Worn.EMPTY.with(AccessorySlot.NECKLACE.first(), new ItemStack(AccessoryItems.get(Accessory.MYCEL_AMULET))));
            hero.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.NAUSEA, 100, 0));
            if (hero.hasEffect(MobEffects.NAUSEA)) {
                problems.add("Myzelamulett: Übelkeit wirkt");
            }
            Mob mother = zombie(level, base.offset(0, 0, 2), spawned);
            mother.addTag(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher.BOSS_TAG);
            hero.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.NAUSEA, 100, 0), mother);
            if (!hero.hasEffect(MobEffects.NAUSEA)) {
                problems.add("Myzelamulett: schützt auch vor der Übelkeit eines Bosses");
            }
            hero.removeEffect(MobEffects.NAUSEA);
            // ...und auf Moos heilt er langsam, auf Stein nicht
            hero.setOnGround(true);
            if (!io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.rooted(hero)) {
                problems.add("Myzelamulett: auf Moos keine Heilung");
            }
            DungeonGameTests.teleport(hero, helper.absolutePos(new BlockPos(7, 2, 4)));
            hero.setOnGround(true);
            if (io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.rooted(hero)) {
                problems.add("Myzelamulett: auch auf Stein Heilung");
            }
            DungeonGameTests.teleport(hero, base);
            hero.setOnGround(true);
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        // (hungrig genug, dass er nicht von selbst heilt)
        hero.getFoodData().setFoodLevel(10);
        hero.setHealth(10.0f);
        helper.runAfterDelay(90, () -> {
            float healed = hero.getHealth() - 10.0f;
            if (healed < io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.MYCEL_HEAL - 0.01f) {
                problems.add(String.format(Locale.ROOT, "Myzelamulett: in viereinhalb Sekunden auf Moos nur %.1f geheilt", healed));
            }
            cleanup.run();
            finish(helper, problems);
        });
    }

    /**
     * Die Beute des Uhrwerks (3.3.6): Der Aufziehschlüssel ist wie ein Schwert verzauberbar; jeder Treffer zieht ihn auf, der vierte
     * schnellt los – mehr Schaden, und der Gegner ist gelähmt –, dann ist er wieder leer. Die Taschenuhr: Trifft den Träger ein Gegner,
     * bleibt um ihn die Zeit stehen (Feinde fast reglos, Bosse nur verlangsamt); danach ruht sie eine halbe Minute.
     */
    private static void clockwork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<Entity> spawned = new ArrayList<>();
        for (int x = 1; x <= 8; x++) {
            for (int z = 1; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR);
                }
            }
        }
        // (auf „Friedlich“ schmerzt kein Hieb eines Gegners – und dann hält auch keine Uhr die Zeit an)
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);
        ServerPlayer hero = MageGameTests.survivalPlayer(helper, "Uhrmacherlehrling", new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(hero);
        BlockPos base = helper.absolutePos(new BlockPos(2, 2, 4));
        DungeonGameTests.teleport(hero, base);
        Runnable cleanup = () -> {
            spawned.forEach(Entity::discard);
            WornAccessories.set(hero, Worn.EMPTY);
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.windWatch(hero);
            level.getServer().getPlayerList().remove(hero);
        };
        try {
            if (!DungeonSpoils.themed(DungeonTheme.CLOCKWORK).contains(DungeonSpoils.WIND_KEY.get())
                    || !DungeonSpoils.themed(DungeonTheme.CLOCKWORK).contains(AccessoryItems.get(Accessory.POCKET_WATCH))) {
                problems.add("Uhrwerk: Aufziehschlüssel und Taschenuhr sind nicht seine Beute");
            }
            // ---- der Aufziehschlüssel
            hero.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(DungeonSpoils.WIND_KEY.get()));
            ItemStack key = hero.getMainHandItem();
            if (!key.is(net.minecraft.tags.ItemTags.SWORDS)) {
                problems.add("Aufziehschlüssel: nicht wie ein Schwert verzauberbar");
            }
            var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.setNoAi(true);
            cow.snapTo(base.getX() + 2.5, base.getY(), base.getZ() + 0.5, 0.0f, 0.0f);
            level.addFreshEntity(cow);
            spawned.add(cow);
            var wind = (io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem) key.getItem();
            var source = level.damageSources().playerAttack(hero);
            for (int hit = 1; hit < io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem.WINDS; hit++) {
                if (wind.getAttackDamageBonus(cow, 4.0f, source) != 0.0f) {
                    problems.add("Aufziehschlüssel: schnellt schon beim " + hit + ". Treffer los");
                    break;
                }
                wind.hurtEnemy(key, cow, hero);
            }
            if (cow.hasEffect(MobEffects.SLOWNESS)) {
                problems.add("Aufziehschlüssel: lähmt, bevor er losschnellt");
            }
            if (Math.abs(wind.getAttackDamageBonus(cow, 4.0f, source) - io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem.BONUS)
                    > 1.0e-4f) {
                problems.add("Aufziehschlüssel: der " + io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem.WINDS
                        + ". Treffer trifft nicht härter (aufgezogen " + io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem.wound(key) + ")");
            }
            wind.hurtEnemy(key, cow, hero);
            if (!cow.hasEffect(MobEffects.SLOWNESS)) {
                problems.add("Aufziehschlüssel: der losschnellende Schlag lähmt nicht");
            }
            if (io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem.wound(key) != 0
                    || wind.getAttackDamageBonus(cow, 4.0f, source) != 0.0f) {
                problems.add("Aufziehschlüssel: nach dem Losschnellen nicht wieder leer");
            }

            // ---- die Taschenuhr
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.windWatch(hero);
            Mob foe = zombie(level, base.offset(2, 0, 2), spawned);
            Mob boss = zombie(level, base.offset(-1, 0, -2), spawned);
            boss.addTag(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher.BOSS_TAG);
            Mob far = zombie(level, base.offset(6, 0, 0), spawned);
            // ohne Uhr: nichts
            hero.damageCooldownTime = 0;
            hero.hurtServer(level, level.damageSources().mobAttack(foe), 1.0f);
            if (foe.hasEffect(MobEffects.SLOWNESS)) {
                problems.add("Taschenuhr: hält die Zeit auch ohne Uhr an");
            }
            WornAccessories.set(hero, Worn.EMPTY.with(AccessorySlot.BELT.first(), new ItemStack(AccessoryItems.get(Accessory.POCKET_WATCH))));
            hero.setHealth(20.0f);
            hero.damageCooldownTime = 0;
            hero.hurtServer(level, level.damageSources().mobAttack(foe), 1.0f);
            var stopped = foe.getEffect(MobEffects.SLOWNESS);
            var slowed = boss.getEffect(MobEffects.SLOWNESS);
            if (stopped == null || stopped.getAmplifier() < 4) {
                problems.add("Taschenuhr: der Feind daneben steht nicht still (" + stopped + ")");
            }
            if (slowed == null || slowed.getAmplifier() != 1) {
                problems.add("Taschenuhr: ein Boss wird nicht nur verlangsamt (" + slowed + ")");
            }
            if (far.hasEffect(MobEffects.SLOWNESS)) {
                problems.add("Taschenuhr: reicht weiter als " + io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.WATCH_RADIUS + " Blöcke");
            }
            // gleich noch ein Treffer: Die Uhr ruht
            foe.removeEffect(MobEffects.SLOWNESS);
            hero.damageCooldownTime = 0;
            hero.hurtServer(level, level.damageSources().mobAttack(foe), 1.0f);
            if (foe.hasEffect(MobEffects.SLOWNESS)) {
                problems.add("Taschenuhr: hält die Zeit gleich noch einmal an");
            }
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        cleanup.run();
        finish(helper, problems);
    }

    /** Der Spieler steckt in einem Netz und tut einen Schritt (ein Block nach Osten): wie weit er kommt. */
    private static double stepInWeb(ServerLevel level, ServerPlayer player) {
        double start = player.getX();
        net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState().entityInside(level, player.blockPosition(), player,
                net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
        player.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(1.0, 0.0, 0.0));
        double moved = player.getX() - start;
        player.snapTo(start, player.getY(), player.getZ(), player.getYRot(), 0.0f);
        return moved;
    }

    // =====================================================================================
    // Beute bleibt Beute: im Rucksack, beim Wechseln, beim Herstellen
    // =====================================================================================

    /** Gezeichnete Beute dieser Art und Menge. */
    private static ItemStack loot(Item item, int count) {
        ItemStack stack = new ItemStack(item, count);
        DungeonLoot.mark(stack);
        return stack;
    }

    /** Ein Behälter (Rucksack oder Kiste) mit diesem Inhalt. */
    private static ItemStack filled(Item container, ItemStack... items) {
        ItemStack stack = new ItemStack(container);
        stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(items)));
        return stack;
    }

    /** Ein Bündel mit diesem Inhalt. */
    private static ItemStack bundle(ItemStack... items) {
        ItemStack stack = new ItemStack(Items.BUNDLE);
        List<ItemStackTemplate> templates = new ArrayList<>();
        for (ItemStack item : items) {
            templates.add(ItemStackTemplate.fromNonEmptyStack(item));
        }
        stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(templates));
        return stack;
    }

    /** Was ein Stapel enthält (verschachtelt), samt ihm selbst. */
    private static List<ItemStack> deep(ItemStack stack) {
        List<ItemStack> all = new ArrayList<>();
        if (stack.isEmpty()) {
            return all;
        }
        all.add(stack);
        ItemContainerContents box = stack.get(DataComponents.CONTAINER);
        if (box != null) {
            box.nonEmptyItemCopyStream().forEach(item -> all.addAll(deep(item)));
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            bundle.itemCopies().forEach(item -> all.addAll(deep(item)));
        }
        return all;
    }

    /** Alles, was der Spieler bei sich hat (Inventar und was er trägt, samt Inhalt). */
    private static List<ItemStack> carried(ServerPlayer player) {
        List<ItemStack> all = new ArrayList<>();
        for (int k = 0; k < player.getInventory().getContainerSize(); k++) {
            all.addAll(deep(player.getInventory().getItem(k)));
        }
        for (ItemStack worn : WornAccessories.of(player).stacks()) {
            all.addAll(deep(worn));
        }
        return all;
    }

    private static int count(List<ItemStack> stacks, Item item, boolean marked) {
        int n = 0;
        for (ItemStack stack : stacks) {
            if (stack.is(item) && DungeonLoot.marked(stack) == marked) {
                n += stack.getCount();
            }
        }
        return n;
    }

    /**
     * Gepäck voll Beute: ein Rucksack (darin Beute, Eigenes und ein Bündel mit Beute), ein Bündel, eine Kiste im Rucksack auf dem Rücken,
     * dazu ein gezeichneter Ring und ein eigener.
     */
    private static void pack(ServerPlayer player) {
        player.getInventory().clearContent();
        player.getInventory().setItem(0, filled(io.github.sirschrolli.kingdomsatwar.registry.Backpacks.BACKPACK.get(), loot(Items.DIAMOND, 3),
                new ItemStack(Items.BREAD, 5), bundle(loot(Items.GOLD_INGOT, 2), new ItemStack(Items.ARROW, 6))));
        player.getInventory().setItem(1, bundle(loot(Items.EMERALD, 4), new ItemStack(Items.STRING, 3)));
        ItemStack worn = filled(io.github.sirschrolli.kingdomsatwar.registry.Backpacks.BACKPACK.get(), loot(Items.AMETHYST_SHARD, 7),
                new ItemStack(Items.TORCH, 8), filled(Items.SHULKER_BOX, loot(Items.LAPIS_LAZULI, 9), new ItemStack(Items.COAL, 2)));
        ItemStack ring = new ItemStack(AccessoryItems.get(Accessory.DEATHWATCH_RING));
        DungeonLoot.mark(ring);
        WornAccessories.set(player, Worn.EMPTY.with(AccessorySlot.BACK.first(), worn).with(AccessorySlot.RING.first(), ring)
                .with(AccessorySlot.RING.first() + 1, new ItemStack(AccessoryItems.get(Accessory.FROST_HEART))));
    }

    /**
     * Seit 3.2.7: Wer lebend hinausgeht, dem gehört die Beute auch im Rucksack, im Bündel, in der Kiste im Rucksack auf dem Rücken und
     * am Finger (kein Zeichen bleibt). Wer stirbt, verliert sie auch dort – das Mitgebrachte daneben bleibt.
     */
    private static void carriedLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Rucksacktraeger", new EmbeddedChannel[1], 0);
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        List<String> problems = new ArrayList<>();
        try {
            // ---- lebend hinaus
            pack(player);
            boolean claimed = DungeonLoot.claim(player);
            List<ItemStack> after = carried(player);
            long still = after.stream().filter(DungeonLoot::marked).count();
            if (!claimed || still > 0) {
                problems.add("hinaus: " + still + " Stapel tragen noch das Zeichen (Beute erkannt: " + claimed + ")");
            }
            int[] kept = {count(after, Items.DIAMOND, false), count(after, Items.GOLD_INGOT, false), count(after, Items.EMERALD, false),
                    count(after, Items.AMETHYST_SHARD, false), count(after, Items.LAPIS_LAZULI, false),
                    count(after, AccessoryItems.get(Accessory.DEATHWATCH_RING), false)};
            if (kept[0] != 3 || kept[1] != 2 || kept[2] != 4 || kept[3] != 7 || kept[4] != 9 || kept[5] != 1) {
                problems.add("hinaus: Beute fehlt (Diamanten " + kept[0] + ", Gold " + kept[1] + ", Smaragde " + kept[2] + ", Amethyst " + kept[3]
                        + ", Lapis " + kept[4] + ", Ring " + kept[5] + ")");
            }

            // ---- im Dungeon gestorben (unter der Gnade: alles Mitgebrachte bleibt)
            pack(player);
            List<DungeonLoot.Slot> slots = DungeonLoot.settle(player, net.minecraft.util.RandomSource.create(5), true);
            List<ItemStack> left = new ArrayList<>();
            for (DungeonLoot.Slot slot : slots) {
                left.addAll(deep(slot.stack()));
            }
            for (ItemStack worn : WornAccessories.of(player).stacks()) {
                left.addAll(deep(worn));
            }
            long marked = left.stream().filter(DungeonLoot::marked).count();
            if (marked > 0) {
                problems.add("Tod: " + marked + " Stapel Beute sind noch da: "
                        + left.stream().filter(DungeonLoot::marked).map(s -> s.getItem().toString()).toList());
            }
            int[] own = {count(left, Items.BREAD, false), count(left, Items.ARROW, false), count(left, Items.STRING, false),
                    count(left, Items.TORCH, false), count(left, Items.COAL, false), count(left, AccessoryItems.get(Accessory.FROST_HEART).asItem(), false)};
            if (own[0] != 5 || own[1] != 6 || own[2] != 3 || own[3] != 8 || own[4] != 2 || own[5] != 1) {
                problems.add("Tod: Mitgebrachtes fehlt (Brot " + own[0] + ", Pfeile " + own[1] + ", Faden " + own[2] + ", Fackeln " + own[3]
                        + ", Kohle " + own[4] + ", Frostherz " + own[5] + ")");
            }
            if (WornAccessories.wears(player, Accessory.DEATHWATCH_RING)) {
                problems.add("Tod: der gezeichnete Ring steckt noch am Finger");
            }
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        cleanup.run();
        finish(helper, problems);
    }

    /**
     * Seit 3.2.7: Gezeichnete Münzen gewechselt (neun Bronze zu Silber, ein Gold zu neun Silber) geben gezeichnete Münzen; was im Feld des
     * Inventars aus Beute hergestellt wird, ist gezeichnet – auch Stapel für Stapel mit Umschalt-Klick. Aus Eigenem wird Eigenes.
     */
    private static void exchange(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Muenzwechsler", new EmbeddedChannel[1], 0);
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        List<String> problems = new ArrayList<>();
        try {
            for (boolean marked : new boolean[] {true, false}) {
                String how = marked ? "Beute" : "Eigenes";
                // ---- neun Bronze zu einem Silber
                player.getInventory().clearContent();
                ItemStack bronze = new ItemStack(io.github.sirschrolli.kingdomsatwar.economy.Coin.BRONZE.item(), 9);
                if (marked) {
                    DungeonLoot.mark(bronze);
                }
                player.setShiftKeyDown(false);
                player.setItemInHand(InteractionHand.MAIN_HAND, bronze);
                bronze.getItem().use(level, player, InteractionHand.MAIN_HAND);
                List<ItemStack> now = carried(player);
                Item silver = io.github.sirschrolli.kingdomsatwar.economy.Coin.SILVER.item();
                if (count(now, silver, marked) != 1 || count(now, silver, !marked) != 0) {
                    problems.add(how + ": neun Bronze gaben " + count(now, silver, marked) + " Silber mit richtigem Zeichen, "
                            + count(now, silver, !marked) + " mit falschem");
                }
                // ---- ein Gold zu neun Silber
                player.getInventory().clearContent();
                ItemStack gold = new ItemStack(io.github.sirschrolli.kingdomsatwar.economy.Coin.GOLD.item());
                if (marked) {
                    DungeonLoot.mark(gold);
                }
                player.setShiftKeyDown(true);
                player.setItemInHand(InteractionHand.MAIN_HAND, gold);
                gold.getItem().use(level, player, InteractionHand.MAIN_HAND);
                player.setShiftKeyDown(false);
                now = carried(player);
                if (count(now, silver, marked) != 9 || count(now, silver, !marked) != 0) {
                    problems.add(how + ": ein Gold gab " + count(now, silver, marked) + " Silber mit richtigem Zeichen, "
                            + count(now, silver, !marked) + " mit falschem");
                }
                // ---- im Feld des Inventars: zwei Goldblöcke zu Barren, mit Umschalt-Klick (zwei Mal hintereinander)
                player.getInventory().clearContent();
                net.minecraft.world.inventory.InventoryMenu menu = player.inventoryMenu;
                ItemStack blocks = new ItemStack(Items.GOLD_BLOCK, 2);
                if (marked) {
                    DungeonLoot.mark(blocks);
                }
                menu.getInputGridSlots().getFirst().set(blocks);
                ItemStack result = menu.getSlot(net.minecraft.world.inventory.InventoryMenu.RESULT_SLOT).getItem();
                if (!result.is(Items.GOLD_INGOT) || DungeonLoot.marked(result) != marked) {
                    problems.add(how + ": im Feld liegt " + result + " (Zeichen " + DungeonLoot.marked(result) + ")");
                }
                menu.clicked(net.minecraft.world.inventory.InventoryMenu.RESULT_SLOT, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE,
                        player);
                now = carried(player);
                if (count(now, Items.GOLD_INGOT, marked) != 18 || count(now, Items.GOLD_INGOT, !marked) != 0) {
                    problems.add(how + ": hergestellt " + count(now, Items.GOLD_INGOT, marked) + " Barren mit richtigem Zeichen, "
                            + count(now, Items.GOLD_INGOT, !marked) + " mit falschem");
                }
                for (net.minecraft.world.inventory.Slot slot : menu.getInputGridSlots()) {
                    slot.set(ItemStack.EMPTY);
                }
            }
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        cleanup.run();
        finish(helper, problems);
    }

    // =====================================================================================
    // Nur Spieler
    // =====================================================================================

    /**
     * Seit 3.2.7 kommen nur Spieler in einen Dungeon: Wer reitet, bleibt vor dem Schlund stehen; wer absteigt, kommt hinein – der Papagei
     * auf seiner Schulter aber bleibt draußen. Gerät doch ein Begleiter hinein (ein gezähmter Schneeleopard), wartet er bald draußen
     * vor dem Schlund.
     */
    private static void onlyPlayers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.standIn(Level.OVERWORLD);
        BlockPos gate = helper.absolutePos(new BlockPos(6, 1, 6));
        level.setBlock(gate, io.github.sirschrolli.kingdomsatwar.registry.Dungeons.DUNGEON_GATE.get().defaultBlockState()
                .setValue(io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock.AXIS, net.minecraft.core.Direction.Axis.X), 3);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        DungeonWorlds.Dungeon dungeon = worlds.createAt(391, level.dimension(), gate, DungeonTheme.CRYPT, 7391L, DungeonBane.CAT_EYES);
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Nur-Spieler", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        List<Entity> spawned = new ArrayList<>();
        boolean[] cleaned = {false};
        Runnable cleanup = () -> {
            if (cleaned[0]) {
                return;
            }
            cleaned[0] = true;
            spawned.forEach(Entity::discard);
            level.getEntitiesOfClass(net.minecraft.world.entity.animal.parrot.Parrot.class, new net.minecraft.world.phys.AABB(gate).inflate(8.0))
                    .forEach(Entity::discard);
            level.setBlock(gate, Blocks.AIR.defaultBlockState(), 3);
            level.getServer().getPlayerList().remove(player);
        };
        try {
            DungeonGameTests.teleport(player, gate);
            // ---- im Boot: kein Durchkommen
            var boat = net.minecraft.world.entity.EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.TRIGGERED);
            if (boat == null) {
                throw new IllegalStateException("kein Boot");
            }
            boat.snapTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5, 0.0f, 0.0f);
            level.addFreshEntity(boat);
            spawned.add(boat);
            player.startRiding(boat, true, false);
            level.getBlockState(gate).entityInside(level, gate, player, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
            if (worlds.at(player) != null) {
                DungeonGameTests.check(helper, cleanup, false, "im Boot durch den Schlund gekommen");
                return;
            }
            player.stopRiding();
            boat.discard();
            DungeonGameTests.teleport(player, gate);
            // ---- zu Fuß, mit einem Papagei auf der Schulter
            var parrot = ModEntities.PARROT.get().create(level, EntitySpawnReason.TRIGGERED);
            if (parrot == null) {
                throw new IllegalStateException("kein Papagei");
            }
            parrot.snapTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5, 0.0f, 0.0f);
            parrot.tame(player);
            ((io.github.sirschrolli.kingdomsatwar.mixin.ServerPlayerShoulderAccess) player).kingdomsatwar$setShoulderEntityLeft(parrot.shoulderTag());
            level.getBlockState(gate).entityInside(level, gate, player, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
            DungeonGameTests.check(helper, cleanup, worlds.at(player) == dungeon, "zu Fuß nicht in den Dungeon gekommen ("
                    + player.blockPosition().toShortString() + ")");
            DungeonGameTests.check(helper, cleanup, player.getShoulderEntityLeft().isEmpty(), "der Papagei sitzt im Dungeon noch auf der Schulter");
            List<net.minecraft.world.entity.animal.parrot.Parrot> outside = level.getEntitiesOfClass(
                    net.minecraft.world.entity.animal.parrot.Parrot.class, new net.minecraft.world.phys.AABB(gate).inflate(4.0));
            DungeonGameTests.check(helper, cleanup, !outside.isEmpty(), "der Papagei wartet nicht draußen vor dem Schlund");
            // ---- ein Begleiter im Dungeon: der gezähmte Schneeleopard muss hinaus
            var leopard = io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.SNOW_LEOPARD.get().create(level, EntitySpawnReason.TRIGGERED);
            if (leopard == null) {
                throw new IllegalStateException("kein Schneeleopard");
            }
            leopard.snapTo(player.getX() + 1.5, player.getY(), player.getZ(), 0.0f, 0.0f);
            leopard.tame(player);
            level.addFreshEntity(leopard);
            spawned.add(leopard);
            io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFollowers.sweep(level, worlds);
            DungeonGameTests.check(helper, cleanup, leopard.distanceToSqr(Vec3.atBottomCenterOf(gate)) < 5.0 * 5.0 && worlds.at(leopard) == null,
                    "der Schneeleopard ist noch im Dungeon (" + leopard.blockPosition().toShortString() + ", lebt " + leopard.isAlive() + ")");
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        cleanup.run();
        helper.succeed();
    }

    private static void finish(GameTestHelper helper, List<String> problems) {
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(String.join("; ", problems.subList(0, Math.min(8, problems.size()))));
        }
    }
}
