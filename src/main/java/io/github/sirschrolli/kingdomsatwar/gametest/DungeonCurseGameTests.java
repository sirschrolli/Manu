package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBaneEvents;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCurses;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonGroupCurses;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Die neuen Flüche (seit 3.2.10): Leib und Kampf, Magie und Ausrüstung; die Truhen und die Beute; was der Bau anders macht (Schlamm,
 * Abgründe, Falltüren, Dornenranken, vertauschte Hebel, Totenpriester, gepanzerte Feinde, die Wut der Wächter); die Gegner, die
 * verschlossene Treppe, der versperrte Rückweg, die Flut und die wechselnden Flüche; und die für Gruppen. Jeder Test baut sich seinen
 * Dungeon mit mehreren Flüchen zugleich, weit draußen mit eigener Nummer (700 und mehr).
 */
final class DungeonCurseGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BODY = test("dungeon_curse_body", DungeonCurseGameTests::body);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT = test("dungeon_curse_loot", DungeonCurseGameTests::loot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILD = test("dungeon_curse_build", DungeonCurseGameTests::build);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOES = test("dungeon_curse_foes", DungeonCurseGameTests::foes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GROUP = test("dungeon_curse_group", DungeonCurseGameTests::group);

    private DungeonCurseGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(BODY, LOOT, BUILD, FOES, GROUP)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 1200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Dungeon mit fester Nummer und diesen Flüchen zugleich, seine oberste Ebene gebaut (und bevölkert). */
    private static DungeonWorlds.Dungeon dungeon(ServerLevel level, int index, long seed, BlockPos gate, DungeonBane... banes) {
        DungeonWorlds.standIn(Level.OVERWORLD);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        DungeonWorlds.Dungeon dungeon = worlds.createAt(index, level.dimension(), gate, DungeonTheme.CRYPT, seed, List.of(banes));
        DungeonWorlds.build(level, dungeon, 0);
        worlds.save(level.getServer());
        return dungeon;
    }

    private static @Nullable Room first(DungeonPlan plan, int floor, Predicate<Room> wanted) {
        for (Room room : plan.rooms(floor)) {
            if (wanted.test(room)) {
                return room;
            }
        }
        return null;
    }

    /** Ein Spieler mitten in einem Raum des Dungeons, unter dessen Flüchen. */
    private static ServerPlayer enter(GameTestHelper helper, String name, DungeonWorlds.Dungeon dungeon, Room room) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(player);
        DungeonGameTests.clear(level, DungeonGameTests.inside(dungeon, room));
        DungeonGameTests.teleport(player, DungeonGameTests.spot(level, dungeon, room));
        DungeonBane.enter(player, dungeon.banes());
        return player;
    }

    /** Aufräumen: die Spieler fort (die Fluten und Schatten der anderen Tests, die zugleich laufen, bleiben unberührt). */
    private static Runnable cleanup(ServerLevel level, ServerPlayer... players) {
        return () -> {
            for (ServerPlayer player : players) {
                DungeonBane.leaveAll(player);
                level.getServer().getPlayerList().remove(player);
            }
        };
    }

    private static void use(ServerPlayer player, ServerLevel level, BlockPos pos) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** Eine freie Stelle mit festem Boden neben {@code near} (für Truhen, Fässer, Gegner). */
    private static @Nullable BlockPos free(ServerLevel level, BlockPos near, Predicate<BlockPos> wanted) {
        for (int r = 1; r <= 5; r++) {
            for (BlockPos pos : BlockPos.betweenClosed(near.offset(-r, 0, -r), near.offset(r, 0, r))) {
                if (DungeonGameTests.standable(level, pos) && wanted.test(pos)) {
                    return pos.immutable();
                }
            }
        }
        return null;
    }

    private static BlockPos chest(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        if (level.getBlockEntity(at) instanceof ChestBlockEntity chest) {
            chest.setLootTable(ModLootTables.DUNGEON_ROOM, at.asLong());
        }
        return at;
    }

    private static Mob mob(ServerLevel level, BlockPos at, boolean tagged) {
        Mob mob = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        if (tagged) {
            mob.addTag(DungeonFurnisher.MOB_TAG);
        }
        level.addFreshEntity(mob);
        return mob;
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int k = 0; k < player.getInventory().getContainerSize(); k++) {
            if (player.getInventory().getItem(k).is(item)) {
                n += player.getInventory().getItem(k).getCount();
            }
        }
        return n;
    }

    // =====================================================================================
    // Leib, Kampf, Magie
    // =====================================================================================

    /**
     * Bleiches Blut heilt halb; Pestbeulen vergiften beim Treffer eines Untoten; Sterblichkeit lässt das Totem kalt; Feiger Arm nimmt den
     * kritischen Treffer; die Glücklose Hand schlägt jedes fünfte Mal ins Leere; Stumpfe Klingen und Rostige Rüstung nutzen sich dreifach ab;
     * Rückschlag trifft einen selbst; Geisterlicht lässt Gegner nicht leuchten; Stumme Glocken schweigen; Verfluchte Ringe nehmen dem Zubehör
     * die Kraft; Kein Sprint.
     */
    private static void body(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = DungeonGameTests.seed(9100L, plan -> first(plan, 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD) != null);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 700, seed, helper.absolutePos(new BlockPos(4, 1, 30)), DungeonBane.PALE_BLOOD,
                DungeonBane.PLAGUE_BOILS, DungeonBane.MORTALITY, DungeonBane.COWARDS_ARM, DungeonBane.LUCKLESS_HAND, DungeonBane.DULL_BLADES,
                DungeonBane.RUSTY_ARMOR, DungeonBane.RECOIL, DungeonBane.GHOST_LIGHT, DungeonBane.MUTE_BELLS, DungeonBane.CURSED_RINGS,
                DungeonBane.NO_SPRINT);
        Room room = first(dungeon.plan(), 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD);
        ServerPlayer player = enter(helper, "test-curse-body", dungeon, room);
        Runnable cleanup = cleanup(level, player);
        // Bleiches Blut
        player.setHealth(10.0f);
        player.heal(4.0f);
        DungeonGameTests.check(helper, cleanup, Math.abs(player.getHealth() - 12.0f) < 0.01f, "Bleiches Blut: vier Herzen Heilung ergeben "
                + (player.getHealth() - 10.0f));
        player.heal(1.0f);
        DungeonGameTests.check(helper, cleanup, Math.abs(player.getHealth() - 13.0f) < 0.01f, "Bleiches Blut: was von selbst heilt, ist auch halb");
        // Pestbeulen
        BlockPos at = free(level, player.blockPosition(), p -> !p.equals(player.blockPosition()));
        DungeonGameTests.check(helper, cleanup, at != null, "kein Platz für einen Gegner");
        Mob zombie = mob(level, at, true);
        player.setHealth(20.0f);
        player.hurtServer(level, level.damageSources().mobAttack(zombie), 2.0f);
        DungeonGameTests.check(helper, cleanup, player.hasEffect(MobEffects.POISON), "Pestbeulen: der Treffer eines Untoten vergiftet nicht");
        // Sterblichkeit
        LivingUseTotemEvent totem = NeoForge.EVENT_BUS.post(new LivingUseTotemEvent(player, level.damageSources().generic(),
                new ItemStack(Items.TOTEM_OF_UNDYING), InteractionHand.OFF_HAND));
        DungeonGameTests.check(helper, cleanup, totem.isCanceled(), "Sterblichkeit: das Totem wirkt");
        // Feiger Arm
        CriticalHitEvent crit = NeoForge.EVENT_BUS.post(new CriticalHitEvent(player, zombie, 1.5f, true));
        DungeonGameTests.check(helper, cleanup, !crit.isCriticalHit(), "Feiger Arm: der kritische Treffer bleibt");
        // Glücklose Hand: von fünf Schlägen geht einer ins Leere
        int misses = 0;
        for (int k = 0; k < 5; k++) {
            if (NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(player, zombie)).isCanceled()) {
                misses++;
            }
        }
        DungeonGameTests.check(helper, cleanup, misses == 1, "Glücklose Hand: " + misses + " von fünf Schlägen gehen ins Leere (erwartet einer)");
        // Stumpfe Klingen, Rückschlag (Treffer mit dem Schwert in der Hand)
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
        zombie.setHealth(500.0f);
        player.setHealth(20.0f);
        for (int k = 0; k < 4; k++) {
            zombie.damageCooldownTime = 0;
            player.damageCooldownTime = 0;
            zombie.hurtServer(level, level.damageSources().playerAttack(player), 4.0f);
        }
        DungeonGameTests.check(helper, cleanup, player.getMainHandItem().getDamageValue() >= 8, "Stumpfe Klingen: das Schwert hat nach vier Treffern nur "
                + player.getMainHandItem().getDamageValue() + " Schaden");
        DungeonGameTests.check(helper, cleanup, player.getHealth() < 20.0f, "Rückschlag: der eigene Schlag trifft einen nicht");
        // Rostige Rüstung
        ItemStack plate = new ItemStack(Items.IRON_CHESTPLATE);
        player.setItemSlot(EquipmentSlot.CHEST, plate);
        player.setHealth(20.0f);
        player.damageCooldownTime = 0;
        player.hurtServer(level, level.damageSources().mobAttack(zombie), 8.0f);
        DungeonGameTests.check(helper, cleanup, player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() >= 4,
                "Rostige Rüstung: der Harnisch hat nach einem Treffer nur " + player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() + " Schaden");
        // Geisterlicht
        zombie.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
        DungeonGameTests.check(helper, cleanup, !zombie.hasEffect(MobEffects.GLOWING), "Geisterlicht: der Gegner leuchtet auf");
        // Stumme Glocken
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DungeonSpoils.SOUL_CHIME.get()));
        PlayerInteractEvent.RightClickItem ring = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND));
        DungeonGameTests.check(helper, cleanup, ring.isCanceled(), "Stumme Glocken: das Seelenglöckchen klingt");
        // Verfluchte Ringe
        WornAccessories.set(player, WornAccessories.of(player).with(AccessorySlot.NECKLACE.first(),
                new ItemStack(AccessoryItems.get(Accessory.TRAP_FINDER_AMULET))));
        DungeonGameTests.check(helper, cleanup, !WornAccessories.wears(player, Accessory.TRAP_FINDER_AMULET), "Verfluchte Ringe: das Amulett wirkt");
        // Kein Sprint
        player.setSprinting(true);
        DungeonBane.tick(player, dungeon.banes());
        DungeonGameTests.check(helper, cleanup, !player.isSprinting(), "Kein Sprint: er sprintet");
        // draußen wirkt das Zubehör wieder
        DungeonBane.leaveAll(player);
        DungeonGameTests.check(helper, cleanup, WornAccessories.wears(player, Accessory.TRAP_FINDER_AMULET), "Verfluchte Ringe: auch draußen wirkt das Amulett nicht");
        zombie.discard();
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Truhen und Beute
    // =====================================================================================

    /**
     * Hungrige Truhen öffnen sich erst mit Essen; der Blutpreis kostet ein Herz; das magere Erbe halbiert; lebendige Fässer beißen;
     * Katzengold ist halb Kupfer; verfluchtes Gold brennt; brüchige Schätze zerfallen; der gierige Tod nimmt alles; die Sanduhr wirft
     * hinaus und behält die Beute.
     */
    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = DungeonGameTests.seed(9200L, plan -> first(plan, 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD) != null);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 701, seed, helper.absolutePos(new BlockPos(8, 1, 30)), DungeonBane.HUNGRY_CHESTS,
                DungeonBane.BLOOD_PRICE, DungeonBane.MEAGER_INHERITANCE, DungeonBane.LIVING_BARRELS, DungeonBane.FOOLS_GOLD, DungeonBane.CURSED_GOLD,
                DungeonBane.BRITTLE_TREASURES, DungeonBane.GREEDY_DEATH, DungeonBane.HOURGLASS);
        Room room = first(dungeon.plan(), 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD);
        ServerPlayer player = enter(helper, "test-curse-loot", dungeon, room);
        Runnable cleanup = cleanup(level, player);
        // hungrige Truhe, Blutpreis, mageres Erbe
        BlockPos spot = free(level, player.blockPosition(), p -> !p.equals(player.blockPosition()));
        DungeonGameTests.check(helper, cleanup, spot != null, "kein Platz für eine Truhe");
        BlockPos at = chest(level, spot);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        use(player, level, at);
        player.closeContainer();
        DungeonGameTests.check(helper, cleanup, chest.getLootTable() != null, "Hungrige Truhen: ohne Essen geht die Truhe auf");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 3));
        player.setHealth(20.0f);
        player.damageCooldownTime = 0;
        use(player, level, at);
        player.closeContainer();
        DungeonGameTests.check(helper, cleanup, player.getMainHandItem().getCount() == 2, "Hungrige Truhen: die Truhe frisst nichts");
        DungeonGameTests.check(helper, cleanup, player.getHealth() <= 18.01f, "Blutpreis: die Truhe kostet kein Herz");
        DungeonGameTests.check(helper, cleanup, chest.getLootTable() == null, "Hungrige Truhen: gefüttert geht die Truhe nicht auf");
        SimpleContainer six = new SimpleContainer(27);
        for (int k = 0; k < 6; k++) {
            six.setItem(k * 3, new ItemStack(Items.STICK));
        }
        DungeonCurses.halve(six, 7L, false);
        int left = 0;
        for (int k = 0; k < six.getContainerSize(); k++) {
            left += six.getItem(k).isEmpty() ? 0 : 1;
        }
        DungeonGameTests.check(helper, cleanup, left == 3, "Mageres Erbe: von sechs Stapeln bleiben " + left);
        // lebendiges Fass
        BlockPos barrel = free(level, player.blockPosition(), p -> DungeonBaneEvents.mimic(p) && !p.equals(at) && !p.equals(player.blockPosition()));
        DungeonGameTests.check(helper, cleanup, barrel != null, "keine Stelle für ein lebendiges Fass");
        level.setBlock(barrel, Blocks.BARREL.defaultBlockState(), 3);
        player.setHealth(20.0f);
        player.damageCooldownTime = 0;
        use(player, level, barrel);
        player.closeContainer();
        DungeonGameTests.check(helper, cleanup, player.getHealth() < 20.0f, "Lebendige Fässer: das Fass beißt nicht");
        // Katzengold
        player.getInventory().clearContent();
        ItemStack gold = new ItemStack(Items.GOLD_INGOT, 10);
        DungeonLoot.mark(gold);
        player.getInventory().add(gold);
        DungeonCurses.foolsGold(player);
        int bars = count(player, Items.GOLD_INGOT);
        int copper = count(player, Items.COPPER_INGOT);
        DungeonGameTests.check(helper, cleanup, bars == 5 && copper == 5, "Katzengold: " + bars + " Gold, " + copper + " Kupfer (erwartet fünf und fünf)");
        // verfluchtes Gold
        player.setHealth(20.0f);
        player.damageCooldownTime = 0;
        DungeonCurses.burnNow(player);
        DungeonGameTests.check(helper, cleanup, player.getHealth() < 20.0f, "Verfluchtes Gold: das Gold aus der Truhe brennt nicht");
        // brüchige Schätze
        int before = count(player, Items.GOLD_INGOT);
        DungeonCurses.crumbleNow(player);
        DungeonGameTests.check(helper, cleanup, count(player, Items.GOLD_INGOT) == before - 1, "Brüchige Schätze: nichts zerfällt");
        // gieriger Tod: auch vom Mitgebrachten nichts
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 8));
        List<DungeonLoot.Slot> kept = DungeonLoot.settle(player, level.getRandom(), false, true);
        DungeonGameTests.check(helper, cleanup, kept.isEmpty(), "Gieriger Tod: " + kept.size() + " Stapel bleiben");
        // Sanduhr: hinaus, die Beute bleibt zurück, das Mitgebrachte nicht
        DungeonBane.enter(player, dungeon.banes());
        ItemStack loot = new ItemStack(Items.DIAMOND, 2);
        DungeonLoot.mark(loot);
        player.getInventory().add(loot);
        player.getInventory().add(new ItemStack(Items.APPLE, 3));
        DungeonCurses.expireNow(player);
        DungeonGameTests.check(helper, cleanup, count(player, Items.DIAMOND) == 0 && count(player, Items.APPLE) == 3,
                "Sanduhr: " + count(player, Items.DIAMOND) + " Diamanten, " + count(player, Items.APPLE) + " Äpfel nach dem Hinauswurf");
        DungeonGameTests.check(helper, cleanup, !DungeonWorlds.isRealm(player.level()) || DungeonRealm.index(player.getX()) != dungeon.index(),
                "Sanduhr: er ist noch im Dungeon");
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Was der Bau anders macht
    // =====================================================================================

    /** Schlamm, Abgründe mit Leiter, Falltüren über Stacheln, Dornenranken, Hebel und Türen, Totenpriester, Eisen und die Wut der Wächter. */
    private static void build(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = DungeonGameTests.seed(9300L, plan -> {
            List<Room> rooms = plan.rooms(0);
            long levers = rooms.stream().filter(DungeonFurnisher::leverRoom).count();
            boolean even = rooms.stream().anyMatch(r -> r.kind == Kind.PASSAGE && r.id % 2 == 0);
            boolean pit = rooms.stream().anyMatch(r -> r.kind == Kind.PASSAGE && r.id % 2 == 1 || (r.kind == Kind.CHAMBER || r.kind == Kind.GUARD) && r.id % 3 == 1);
            boolean mud = rooms.stream().anyMatch(r -> (r.kind == Kind.CHAMBER || r.kind == Kind.GUARD || r.kind == Kind.HALL) && r.id % 3 == 0);
            boolean priest = rooms.stream().anyMatch(r -> (r.kind == Kind.GUARD || r.kind == Kind.HALL) && r.id % 3 != 2);
            return levers >= 2 && even && pit && mud && priest;
        });
        DungeonWorlds.Dungeon dungeon = dungeon(level, 702, seed, helper.absolutePos(new BlockPos(12, 1, 30)), DungeonBane.TOUGH_MUD,
                DungeonBane.CHASMS, DungeonBane.TRAPDOORS, DungeonBane.THORN_VINES, DungeonBane.SWAPPED_LEVERS, DungeonBane.DEATH_PRIEST,
                DungeonBane.ARMORED_FOES, DungeonBane.GUARDIANS_WRATH);
        AABB area = DungeonGameTests.area(dungeon);
        int y0 = DungeonRealm.floorY(0);
        int mud = 0;
        int ladders = 0;
        int bushes = 0;
        List<BlockPos> trapdoors = new ArrayList<>();
        List<BlockPos> levers = new ArrayList<>();
        List<BlockPos> doors = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(area.minX, y0 - 9, area.minZ), BlockPos.containing(area.maxX, y0 + 1, area.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.MUD)) {
                mud++;
            } else if (state.is(Blocks.LADDER) && pos.getY() < y0 - 2) {
                ladders++;
            } else if (state.is(Blocks.SWEET_BERRY_BUSH)) {
                bushes++;
            } else if (state.is(Blocks.IRON_TRAPDOOR)) {
                trapdoors.add(pos.immutable());
            } else if (state.is(Blocks.LEVER)) {
                levers.add(pos.immutable());
            } else if (state.is(Blocks.IRON_DOOR) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                doors.add(pos.immutable());
            }
        }
        DungeonGameTests.check(helper, () -> { }, mud > 0, "Zäher Schlamm: kein Schlamm auf der obersten Ebene");
        DungeonGameTests.check(helper, () -> { }, ladders > 0, "Abgründe: kein Abgrund mit Leiter");
        DungeonGameTests.check(helper, () -> { }, bushes > 0, "Dornenranken: keine Ranken in den Bögen");
        DungeonGameTests.check(helper, () -> { }, !trapdoors.isEmpty(), "Falltüren: keine Falltüren im Boden");
        DungeonGameTests.check(helper, () -> { }, levers.size() >= 2 && doors.size() >= 2, "Vertauschte Hebel: " + levers.size() + " Hebel, "
                + doors.size() + " eiserne Türen");
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, area, m -> m.isAlive() && m.entityTags().contains(DungeonFurnisher.MOB_TAG));
        DungeonGameTests.check(helper, () -> { }, mobs.stream().anyMatch(m -> m.entityTags().contains(DungeonCurses.PRIEST_TAG)), "Totenpriester: keiner da");
        DungeonGameTests.check(helper, () -> { }, mobs.stream().anyMatch(m -> m.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)),
                "Gepanzerte Feinde: keiner trägt Eisen");
        Mob guardian = mobs.stream().filter(m -> m.entityTags().contains(DungeonFurnisher.BOSS_TAG)).findFirst().orElse(null);
        DungeonGameTests.check(helper, () -> { }, guardian != null && guardian.getMaxHealth() >= 1.9 * guardian.getAttribute(Attributes.MAX_HEALTH).getBaseValue(),
                "Wut der Wächter: der Wächter hat " + (guardian == null ? "-" : guardian.getMaxHealth()) + " Leben");
        // ein Hebel öffnet eine Tür in einem anderen Raum
        Room any = first(dungeon.plan(), 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD || r.kind == Kind.HALL);
        ServerPlayer player = enter(helper, "test-curse-build", dungeon, any);
        player.getAbilities().invulnerable = true;
        Runnable cleanup = cleanup(level, player);
        BlockPos lever = levers.getFirst();
        DungeonGameTests.teleport(player, lever.below());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        use(player, level, lever);
        boolean opened = doors.stream().anyMatch(d -> level.getBlockState(d).getBlock() instanceof DoorBlock door && door.isOpen(level.getBlockState(d)));
        DungeonGameTests.check(helper, cleanup, opened, "Vertauschte Hebel: der Hebel öffnet keine Tür");
        Room own = DungeonRealm.room(dungeon.plan(), dungeon.index(), lever.getX() + 0.5, lever.getY(), lever.getZ() + 0.5);
        BlockPos ownDoor = own == null ? null : DungeonCurses.nicheDoor(level, dungeon, own);
        DungeonGameTests.check(helper, cleanup, ownDoor == null || !(level.getBlockState(ownDoor).getBlock() instanceof DoorBlock door
                && door.isOpen(level.getBlockState(ownDoor))) || levers.size() == 1, "Vertauschte Hebel: der Hebel öffnet die eigene Tür");
        // eine Falltür klappt weg, wenn man daraufsteht
        BlockPos hatch = trapdoors.getFirst();
        DungeonGameTests.teleport(player, hatch.above());
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        DungeonGameTests.check(helper, cleanup, level.getBlockState(hatch).getValue(TrapDoorBlock.OPEN), "Falltüren: die Falltür klappt nicht weg");
        // der Totenpriester heilt, wer verwundet um ihn steht (alle zwei Sekunden, drei Leben)
        Mob priest = mobs.stream().filter(m -> m.entityTags().contains(DungeonCurses.PRIEST_TAG)).findFirst().orElseThrow();
        priest.setNoAi(true);
        // (die anderen Gegner fort: ihre Pfeile und Hiebe gelten dem Spieler und träfen sonst den Priester, neben dem er steht)
        for (Mob mob : mobs) {
            if (mob != priest) {
                mob.discard();
            }
        }
        BlockPos near = free(level, priest.blockPosition(), p -> p.distSqr(priest.blockPosition()) >= 4);
        DungeonGameTests.check(helper, cleanup, near != null, "Totenpriester: kein Platz neben ihm");
        Mob hurt = mob(level, near, true);
        hurt.setHealth(4.0f);
        DungeonGameTests.teleport(player, priest.blockPosition());
        // (der Chunk bleibt geladen: der Testspieler hält ihn nicht von selbst)
        int chunkX = priest.blockPosition().getX() >> 4;
        int chunkZ = priest.blockPosition().getZ() >> 4;
        level.setChunkForced(chunkX, chunkZ, true);
        Runnable release = () -> {
            level.setChunkForced(chunkX, chunkZ, false);
            cleanup.run();
        };
        helper.runAfterDelay(45, () -> {
            DungeonGameTests.check(helper, release, hurt.getHealth() > 4.0f, "Totenpriester: er heilt nicht (" + hurt.getHealth() + " Leben; Priester "
                    + priest.getRemovalReason() + ", Verwundeter " + hurt.getRemovalReason() + ")");
            release.run();
            helper.succeed();
        });
    }

    // =====================================================================================
    // Gegner, Treppe, Rückweg, Flut, wechselnde Flüche
    // =====================================================================================

    /**
     * Rachsucht macht die anderen stärker; der untote Wächter steht einmal wieder auf; die verschlossene Treppe hebt ihr Gitter erst, wenn
     * kein Gegner mehr steht; der Rückweg bleibt zu, bis der erste Wächter fällt; die Flut schließt den Raum und füllt ihn; der wechselnde
     * Fluch ist alle zehn Minuten ein anderer.
     */
    private static void foes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = DungeonGameTests.seed(9400L, plan -> first(plan, 0, r -> r.kind == Kind.LAIR) != null
                && first(plan, 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD) != null);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 703, seed, helper.absolutePos(new BlockPos(16, 1, 30)), DungeonBane.VENGEANCE,
                DungeonBane.UNDEAD_GUARDIANS, DungeonBane.LOCKED_STAIRS, DungeonBane.NO_WAY_BACK, DungeonBane.FLOOD);
        Room room = first(dungeon.plan(), 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD);
        ServerPlayer player = enter(helper, "test-curse-foes", dungeon, room);
        player.getAbilities().invulnerable = true;
        Runnable cleanup = cleanup(level, player);
        // der Rückweg ist versperrt
        DungeonWorlds.leave(player);
        DungeonGameTests.check(helper, cleanup, DungeonWorlds.isRealm(player.level()) && DungeonRealm.index(player.getX()) == dungeon.index(),
                "Rückweg versperrt: er kommt hinaus, bevor der erste Wächter fiel");
        // Rachsucht
        BlockPos a = free(level, player.blockPosition(), p -> !p.equals(player.blockPosition()));
        BlockPos b = a == null ? null : free(level, a, p -> !p.equals(a) && !p.equals(player.blockPosition()));
        DungeonGameTests.check(helper, cleanup, a != null && b != null, "kein Platz für zwei Gegner");
        Mob first = mob(level, a, true);
        Mob second = mob(level, b, true);
        first.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
        DungeonGameTests.check(helper, cleanup, second.hasEffect(MobEffects.STRENGTH), "Rachsucht: der andere wird nicht stärker");
        // der untote Wächter
        Mob guardian = level.getEntitiesOfClass(Mob.class, DungeonGameTests.area(dungeon), m -> m.isAlive()
                && m.entityTags().contains(DungeonFurnisher.BOSS_TAG)).stream().findFirst().orElse(null);
        DungeonGameTests.check(helper, cleanup, guardian != null, "kein Wächter auf der obersten Ebene");
        // (mancher Wächter nimmt je Schlag nur einen Teil – darum erst fast tot, dann der letzte Schlag)
        guardian.setHealth(1.0f);
        guardian.hurtServer(level, level.damageSources().playerAttack(player), 50.0f);
        DungeonGameTests.check(helper, cleanup, guardian.isAlive() && guardian.getHealth() > guardian.getMaxHealth() * 0.4f
                && guardian.entityTags().contains("kaw_risen"), "Untote Wächter: der Wächter bleibt liegen (" + guardian.getHealth() + " Leben)");
        DungeonGameTests.check(helper, cleanup, !dungeon.gateOpen(0), "Untote Wächter: das Gitter hebt sich schon beim ersten Mal");
        // die verschlossene Treppe: der Wächter fällt, aber ein Gegner steht noch
        guardian.damageCooldownTime = 0;
        guardian.setHealth(1.0f);
        guardian.hurtServer(level, level.damageSources().playerAttack(player), 50.0f);
        DungeonGameTests.check(helper, cleanup, !guardian.isAlive(), "Untote Wächter: der Wächter steht ein zweites Mal auf");
        DungeonGameTests.check(helper, cleanup, !dungeon.gateOpen(0), "Verschlossene Treppe: das Gitter hebt sich, obwohl noch Gegner stehen");
        for (Mob mob : level.getEntitiesOfClass(Mob.class, DungeonGameTests.area(dungeon).inflate(0.0, 30.0, 0.0), m -> m.isAlive()
                && m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
            mob.damageCooldownTime = 0;
            mob.hurtServer(level, level.damageSources().playerAttack(player), 100000.0f);
            if (mob.isAlive()) {
                mob.kill(level);
            }
        }
        DungeonGameTests.check(helper, cleanup, dungeon.gateOpen(0), "Verschlossene Treppe: auch ohne Gegner bleibt das Gitter unten");
        // wechselnde Flüche: alle zehn Minuten einer, und keiner davon hängt am Bau
        Set<DungeonBane> seen = new HashSet<>();
        for (long epoch = 0; epoch < 12; epoch++) {
            DungeonBane shift = DungeonBane.shifting(seed, epoch, List.of(DungeonBane.SHIFTING_CURSES), DungeonTheme.CRYPT);
            DungeonGameTests.check(helper, cleanup, shift != null && shift.shiftable(), "Wechselnde Flüche: " + shift + " (Spanne " + epoch + ")");
            seen.add(shift);
        }
        DungeonGameTests.check(helper, cleanup, seen.size() >= 6, "Wechselnde Flüche: nur " + seen.size() + " verschiedene in zwölf Spannen");
        // die Flut: Gitter in die Bögen, dann Wasser
        Room flood = first(dungeon.plan(), 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD || r.kind == Kind.HALL);
        DungeonCurses.floodNow(level, dungeon, flood);
        AABB inside = DungeonGameTests.inside(dungeon, flood);
        int y = DungeonRealm.floorY(0);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    int water = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(inside.minX, y, inside.minZ), BlockPos.containing(inside.maxX - 1, y,
                            inside.maxZ - 1))) {
                        if (level.getBlockState(pos).is(Blocks.WATER)) {
                            water++;
                        }
                    }
                    helper.assertTrue(water > 20, "Flut: im Raum steigt kein Wasser (" + water + ")");
                })
                // (seit 1.0 Beta 16) schließt die Welt mitten in der Flut, fließt sie sofort ab: Weder Wasser noch Gitter bleiben zurück
                .thenExecute(() -> {
                    DungeonCurses.drainNow(dungeon);
                    int left = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(inside.minX - 1, y - 3, inside.minZ - 1),
                            BlockPos.containing(inside.maxX, y + 3, inside.maxZ))) {
                        BlockState state = level.getBlockState(pos);
                        if (state.is(Blocks.WATER) || state.is(Blocks.IRON_BARS)) {
                            left++;
                        }
                    }
                    helper.assertTrue(left == 0, "Flut beim Schließen der Welt: " + left + " Blöcke Wasser oder Gitter bleiben zurück");
                })
                // (nach dem ersten Wächter ist der Rückweg frei – ein neuer Versuch erst nach der kurzen Sperre am Tor)
                .thenIdle(45)
                .thenExecute(() -> {
                    DungeonWorlds.leave(player);
                    helper.assertTrue(!DungeonWorlds.isRealm(player.level()) || DungeonRealm.index(player.getX()) != dungeon.index(),
                            "Rückweg versperrt: auch nach dem ersten Wächter bleibt das Tor zu");
                })
                .thenExecute(cleanup)
                .thenSucceed();
    }

    // =====================================================================================
    // Gruppen
    // =====================================================================================

    /**
     * Zwei Spieler: Nur der Auserwählte öffnet Truhen, nur der Schlüsselträger Türen; neidische Truhen verfluchen den anderen; geteiltes Leid
     * springt über; ungleiche Kräfte machen einen stark und einen schwach; die Kette zieht sie zueinander; die gemeinsame Heimkehr wartet auf
     * alle; und stirbt einer, nimmt das Seelenpfand dem anderen die Beute.
     */
    private static void group(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = DungeonGameTests.seed(9500L, plan -> first(plan, 0, r -> r.kind == Kind.HALL || r.kind == Kind.GUARD) != null);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 704, seed, helper.absolutePos(new BlockPos(20, 1, 30)), DungeonBane.THE_CHOSEN,
                DungeonBane.KEY_BEARER, DungeonBane.ENVIOUS_CHESTS, DungeonBane.SHARED_SUFFERING, DungeonBane.UNEQUAL_POWERS, DungeonBane.CHAINED,
                DungeonBane.SHARED_HOMECOMING, DungeonBane.SOUL_PLEDGE);
        Room room = first(dungeon.plan(), 0, r -> r.kind == Kind.HALL || r.kind == Kind.GUARD);
        ServerPlayer a = enter(helper, "test-curse-a", dungeon, room);
        ServerPlayer b = enter(helper, "test-curse-b", dungeon, room);
        Runnable cleanup = cleanup(level, a, b);
        List<ServerPlayer> party = List.of(a, b);
        // der Auserwählte
        ServerPlayer chosen = null;
        for (ServerPlayer p : party) {
            if (DungeonGroupCurses.isChosen(dungeon, party, p)) {
                chosen = p;
            }
        }
        DungeonGameTests.check(helper, cleanup, chosen != null, "Der Auserwählte: keiner ist es");
        ServerPlayer other = chosen == a ? b : a;
        BlockPos spot = free(level, a.blockPosition(), p -> !p.equals(a.blockPosition()) && !p.equals(b.blockPosition()));
        DungeonGameTests.check(helper, cleanup, spot != null, "kein Platz für eine Truhe");
        BlockPos at = chest(level, spot);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        use(other, level, at);
        other.closeContainer();
        DungeonGameTests.check(helper, cleanup, chest.getLootTable() != null, "Der Auserwählte: auch der andere öffnet die Truhe");
        other.removeAllEffects();
        use(chosen, level, at);
        chosen.closeContainer();
        DungeonGameTests.check(helper, cleanup, chest.getLootTable() == null, "Der Auserwählte: auch er öffnet die Truhe nicht");
        DungeonGameTests.check(helper, cleanup, !other.getActiveEffects().isEmpty(), "Neidische Truhen: den anderen trifft kein Fluch");
        // geteiltes Leid
        a.removeAllEffects();
        b.removeAllEffects();
        DungeonGameTests.teleport(b, a.blockPosition());
        a.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        DungeonGroupCurses.tickFor(level, dungeon, DungeonBane.SHARED_SUFFERING, party);
        DungeonGameTests.check(helper, cleanup, b.hasEffect(MobEffects.POISON), "Geteiltes Leid: das Gift springt nicht über");
        // ungleiche Kräfte
        DungeonGroupCurses.tickFor(level, dungeon, DungeonBane.UNEQUAL_POWERS, party);
        double da = a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double db = b.getAttributeValue(Attributes.ATTACK_DAMAGE);
        DungeonGameTests.check(helper, cleanup, Math.abs(da - db) > 0.3, "Ungleiche Kräfte: beide schlagen gleich stark zu (" + da + ", " + db + ")");
        // die gemeinsame Heimkehr wartet auf alle
        BlockPos far = DungeonGameTests.spot(level, dungeon, first(dungeon.plan(), 0, r -> r.kind == Kind.START));
        DungeonGameTests.teleport(b, far);
        DungeonGameTests.check(helper, cleanup, a.distanceToSqr(b) > 100.0 && DungeonGroupCurses.homecoming(a) == null,
                "Gemeinsame Heimkehr: die Schriftrolle nähme ihn allein mit");
        // die Kette zieht sie zueinander
        a.setDeltaMovement(Vec3.ZERO);
        DungeonGroupCurses.tickFor(level, dungeon, DungeonBane.CHAINED, party);
        DungeonGameTests.check(helper, cleanup, a.distanceToSqr(b) < 4.0 || a.getDeltaMovement().lengthSqr() > 0.01,
                "Zusammengekettet: die Kette zieht nicht");
        // das Seelenpfand
        DungeonGameTests.teleport(b, a.blockPosition());
        ItemStack loot = new ItemStack(Items.EMERALD, 4);
        DungeonLoot.mark(loot);
        b.getInventory().add(loot);
        a.hurtServer(level, level.damageSources().fellOutOfWorld(), 10000.0f);
        DungeonGameTests.check(helper, cleanup, count(b, Items.EMERALD) == 0, "Seelenpfand: der andere behält seine Beute");
        cleanup.run();
        helper.succeed();
    }
}
