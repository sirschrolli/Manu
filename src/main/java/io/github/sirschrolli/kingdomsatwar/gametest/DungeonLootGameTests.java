package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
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

    private static final List<ResourceKey<LootTable>> TABLES = List.of(ModLootTables.DUNGEON_ROOM, ModLootTables.DUNGEON_TREASURE,
            ModLootTables.DUNGEON_SECRET, ModLootTables.DUNGEON_LOCKED, ModLootTables.DUNGEON_VAULT);

    private DungeonLootGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test : List.of(FLOORS, RARE, THEMES, SPOILS)) {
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
        int samples = 400;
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

    private static void finish(GameTestHelper helper, List<String> problems) {
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(String.join("; ", problems.subList(0, Math.min(8, problems.size()))));
        }
    }
}
