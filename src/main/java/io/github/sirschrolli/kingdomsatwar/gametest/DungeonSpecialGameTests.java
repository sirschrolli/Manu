package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.authlib.GameProfile;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.SacrificeAltarBlock;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.WishingWellBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretMechanisms;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCollapse;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRooms;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.network.DungeonClockPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Secrets;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die besonderen Räume der Dungeons (seit 3.3.1): Im Plan wird auf der obersten Ebene eine schlichte Kammer zu einem davon, auf jeder
 * weiteren zwei – reihum Dunkelkammer, Bibliothek der Tiefe, Opferaltar und Wunschbrunnen. Der Opferaltar nimmt ein Blut- oder Goldopfer
 * (einmal) und gibt den Segen; der Wunschbrunnen nimmt drei Münzen, dann ist er versiegt; in der Bibliothek dreht das lockere Buch das
 * Drehregal vor dem Versteck; in der Dunkelkammer brennt kein Licht, und wer darin ist, den hüllt Finsternis ein.
 */
final class DungeonSpecialGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLAN = test("dungeon_special_plan", DungeonSpecialGameTests::plan);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALTAR = test("dungeon_special_altar", DungeonSpecialGameTests::altar);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WELL = test("dungeon_special_well", DungeonSpecialGameTests::well);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBRARY = test("dungeon_special_library",
            DungeonSpecialGameTests::library);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DARK = test("dungeon_special_dark", DungeonSpecialGameTests::dark);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RANK = test("dungeon_special_rank", DungeonSpecialGameTests::rank);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOBLIN = test("dungeon_special_goblin",
            DungeonSpecialGameTests::goblin);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOSS_BAR = test("boss_bar_range",
            DungeonSpecialGameTests::bossBar);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLOCK = test("dungeon_special_clock",
            DungeonSpecialGameTests::clock);

    private DungeonSpecialGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(PLAN, ALTAR, WELL, RANK, BOSS_BAR, CLOCK)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        for (var test : List.of(LIBRARY, DARK, GOBLIN)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Testspieler, verwundbar im Überlebensmodus. */
    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        DungeonGameTests.vulnerable(player);
        return player;
    }

    /** Ein Dungeon mit fester Nummer, seine oberste Ebene gebaut (auf dem Testserver in der Oberwelt). */
    private static DungeonWorlds.Dungeon dungeon(ServerLevel level, int index, long seed, BlockPos gate) {
        DungeonWorlds.standIn(Level.OVERWORLD);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        DungeonWorlds.Dungeon dungeon = worlds.createAt(index, level.dimension(), gate, DungeonTheme.CRYPT, seed, DungeonBane.CAT_EYES);
        DungeonWorlds.build(level, dungeon, 0);
        worlds.save(level.getServer());
        return dungeon;
    }

    /** Der besondere Raum dieser Art auf der obersten Ebene (oder keiner). */
    private static Room special(DungeonPlan plan, Kind kind) {
        for (Room room : plan.rooms(0)) {
            if (room.kind == kind) {
                return room;
            }
        }
        return null;
    }

    /** Alle Stellen im Raum (sein Feld, vom Boden bis unter die Decke), an denen dieser Block steht. */
    private static List<BlockPos> find(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room, java.util.function.Predicate<BlockState> wanted) {
        BlockPos center = DungeonRealm.cellCenter(dungeon.index(), room.floor, room.i0, room.j0);
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-7, -1, -7), center.offset(7, 8, 7))) {
            if (wanted.test(level.getBlockState(pos))) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    // =====================================================================================
    // Der Plan
    // =====================================================================================

    /** Die besonderen Räume: oben einer, darunter je zwei, alle vier Arten kommen vor, immer schlichte Kammern aus einem Feld. */
    private static void plan(GameTestHelper helper) {
        Set<Kind> seen = EnumSet.noneOf(Kind.class);
        int plans = 0;
        for (long seed = 7_330_100L; seed < 7_330_140L; seed++) {
            DungeonPlan plan = DungeonPlan.create(seed);
            plans++;
            for (int f = 0; f < plan.floors; f++) {
                int count = 0;
                for (Room room : plan.rooms(f)) {
                    if (!DungeonPlan.SPECIAL.contains(room.kind)) {
                        continue;
                    }
                    count++;
                    seen.add(room.kind);
                    helper.assertTrue(room.i0 == room.i1 && room.j0 == room.j1, "ein besonderer Raum ist größer als ein Feld: " + seed);
                    helper.assertTrue(DungeonForms.SMALL.contains(room.form) && !room.form.center, "ein besonderer Raum hat die Form "
                            + room.form + ": " + seed);
                }
                helper.assertTrue(count <= (f == 0 ? 1 : 2), "Ebene " + f + " hat " + count + " besondere Räume: " + seed);
            }
        }
        helper.assertTrue(seen.size() == 4, "in " + plans + " Plänen kommen nur " + seen + " vor");
        helper.succeed();
    }

    // =====================================================================================
    // Opferaltar und Wunschbrunnen
    // =====================================================================================

    /**
     * Der Opferaltar: ein Blutopfer kostet drei Herzen und gibt Stärke und Widerstand, danach ist die Mulde trocken und er nimmt nichts
     * mehr; ein zweiter Altar nimmt einen Diamanten (großes Opfer: Stärke II) und gibt ihn nicht zurück; Erde ist kein Opfer.
     */
    private static void altar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos first = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos second = helper.absolutePos(new BlockPos(6, 1, 6));
        level.setBlock(first, Dungeons.SACRIFICE_ALTAR.get().defaultBlockState(), 3);
        level.setBlock(second, Dungeons.SACRIFICE_ALTAR.get().defaultBlockState(), 3);
        ServerPlayer player = player(helper, "test-opfer");
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        player.setHealth(20.0f);
        SacrificeAltarBlock.Offer blood = SacrificeAltarBlock.offer(level, first, level.getBlockState(first), player, ItemStack.EMPTY);
        DungeonGameTests.check(helper, cleanup, blood == SacrificeAltarBlock.Offer.BLOOD, "das Blutopfer wird nicht angenommen: " + blood);
        DungeonGameTests.check(helper, cleanup, Math.abs(player.getHealth() - 14.0f) < 0.01f, "das Blutopfer kostet nicht drei Herzen: "
                + player.getHealth());
        DungeonGameTests.check(helper, cleanup, player.hasEffect(MobEffects.STRENGTH) && player.hasEffect(MobEffects.RESISTANCE),
                "kein Segen nach dem Blutopfer");
        DungeonGameTests.check(helper, cleanup, !level.getBlockState(first).getValue(SacrificeAltarBlock.LIT), "die Mulde ist noch voll");
        SacrificeAltarBlock.Offer again = SacrificeAltarBlock.offer(level, first, level.getBlockState(first), player, ItemStack.EMPTY);
        DungeonGameTests.check(helper, cleanup, again == SacrificeAltarBlock.Offer.NONE && Math.abs(player.getHealth() - 14.0f) < 0.01f,
                "der trockene Altar nimmt noch ein Opfer");
        ItemStack dirt = new ItemStack(Items.DIRT, 3);
        DungeonGameTests.check(helper, cleanup, SacrificeAltarBlock.offer(level, second, level.getBlockState(second), player, dirt)
                == SacrificeAltarBlock.Offer.NONE && dirt.getCount() == 3, "Erde gilt als Opfer");
        player.removeAllEffects();
        ItemStack diamond = new ItemStack(Items.DIAMOND, 2);
        SacrificeAltarBlock.Offer great = SacrificeAltarBlock.offer(level, second, level.getBlockState(second), player, diamond);
        DungeonGameTests.check(helper, cleanup, great == SacrificeAltarBlock.Offer.GREAT && diamond.getCount() == 1,
                "der Diamant ist kein großes Opfer: " + great + ", " + diamond.getCount() + " übrig");
        var strength = player.getEffect(MobEffects.STRENGTH);
        DungeonGameTests.check(helper, cleanup, strength != null && strength.getAmplifier() == 1, "das große Opfer gibt nicht Stärke II");
        cleanup.run();
        helper.succeed();
    }

    /** Der Wunschbrunnen: drei Münzen, drei Wünsche (jedes Mal geschieht etwas), dann ist er versiegt und nimmt keine Münze mehr. */
    private static void well(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlock(pos, Dungeons.WISHING_WELL.get().defaultBlockState(), 3);
        ServerPlayer player = player(helper, "test-brunnen");
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        ItemStack coins = new ItemStack(ModItems.BRONZE_COIN.get(), 5);
        RandomSource random = RandomSource.create(3301L);
        for (int k = 0; k < 3; k++) {
            WishingWellBlock.Wish wish = WishingWellBlock.wish(level, pos, level.getBlockState(pos), player, coins, random);
            DungeonGameTests.check(helper, cleanup, wish != WishingWellBlock.Wish.NONE, "Wunsch " + (k + 1) + " wird nicht angenommen");
        }
        DungeonGameTests.check(helper, cleanup, level.getBlockState(pos).getValue(WishingWellBlock.WISHES) == 0, "nach drei Wünschen nicht versiegt");
        int left = coins.getCount() + count(player, ModItems.BRONZE_COIN.get());
        // (ein Geschenk gibt zwei Münzen zurück: mindestens zwei sind weg)
        DungeonGameTests.check(helper, cleanup, coins.getCount() == 2, "drei Münzen genommen? noch " + coins.getCount() + " in der Hand, " + left
                + " insgesamt");
        WishingWellBlock.Wish dry = WishingWellBlock.wish(level, pos, level.getBlockState(pos), player, coins, random);
        DungeonGameTests.check(helper, cleanup, dry == WishingWellBlock.Wish.NONE && coins.getCount() == 2, "der versiegte Brunnen nimmt noch Münzen");
        ItemStack apple = new ItemStack(Items.APPLE);
        level.setBlock(pos, Dungeons.WISHING_WELL.get().defaultBlockState(), 3);
        DungeonGameTests.check(helper, cleanup, WishingWellBlock.wish(level, pos, level.getBlockState(pos), player, apple, random)
                == WishingWellBlock.Wish.NONE && apple.getCount() == 1, "ein Apfel gilt als Münze");
        // halb und halb (seit 3.3.2): in 200 Wünschen etwa 100 Segen und 100 Flüche
        int good = 0;
        for (int k = 0; k < 200; k++) {
            level.setBlock(pos, Dungeons.WISHING_WELL.get().defaultBlockState(), 3);
            WishingWellBlock.Wish wish = WishingWellBlock.wish(level, pos, level.getBlockState(pos), player, new ItemStack(ModItems.GOLD_COIN.get()),
                    random);
            good += wish.good() ? 1 : 0;
            player.removeAllEffects();
            player.setHealth(player.getMaxHealth());
        }
        DungeonGameTests.check(helper, cleanup, good >= 75 && good <= 125, "nicht halb und halb: " + good + " Segen in 200 Wünschen");
        level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(pos).inflate(6)).forEach(m -> m.discard());
        cleanup.run();
        helper.succeed();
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
    // Bibliothek und Dunkelkammer
    // =====================================================================================

    /** Die Bibliothek der Tiefe: ein Drehregal, ein lockeres Buch in Reichweite, dahinter eine Truhe; das Buch dreht das Regal auf. */
    private static void library(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 2, 24));
        long seed = DungeonGameTests.seed(9860L, plan -> special(plan, Kind.LIBRARY) != null && libraryWall(plan));
        DungeonWorlds.Dungeon dungeon = dungeon(level, 786, seed, gate);
        Room room = special(dungeon.plan(), Kind.LIBRARY);
        List<BlockPos> books = find(level, dungeon, room, s -> s.is(Secrets.LOOSE_BOOK.get()));
        List<BlockPos> doors = find(level, dungeon, room, s -> s.is(Secrets.SECRET_SHELF.get()));
        List<BlockPos> chests = find(level, dungeon, room, s -> s.is(Blocks.CHEST));
        helper.assertTrue(books.size() == 1, "die Bibliothek hat " + books.size() + " lockere Bücher");
        helper.assertTrue(doors.size() == 2, "die Bibliothek hat " + doors.size() + " Teile von Drehregalen");
        helper.assertTrue(chests.size() == 1, "die Bibliothek hat " + chests.size() + " Truhen");
        helper.assertTrue(find(level, dungeon, room, s -> s.is(Blocks.BOOKSHELF)).size() >= 30, "zu wenige Bücherregale");
        SecretMechanisms.Result result = SecretMechanisms.trigger(level, books.getFirst());
        helper.assertTrue(result == SecretMechanisms.Result.OPENED, "das lockere Buch dreht das Regal nicht: " + result);
        helper.assertTrue(level.getBlockState(doors.getFirst()).getValue(DoorBlock.OPEN), "das Drehregal ist nicht offen");
        helper.succeed();
    }

    /** Für die Bibliothek mit Versteck braucht ihr Feld eine Mauer ohne Durchgang. */
    private static boolean libraryWall(DungeonPlan plan) {
        Room room = special(plan, Kind.LIBRARY);
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (plan.link(0, room.i0, room.j0, dir) == null) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Dungeonränge, Goblin-Händler, Schattenpirscher (seit 3.3.2)
    // =====================================================================================

    /**
     * Die Bossleiste (seit 3.3.2): Sie sieht nur, wer nah beim Boss ist – wer weit weg ist, bekommt sie nicht, auch wenn er den Boss sieht;
     * wer sich entfernt oder stirbt, dem verschwindet sie; ist der Boss fort, verschwindet sie allen.
     */
    private static void bossBar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.world.entity.decoration.ArmorStand boss = helper.spawn(net.minecraft.world.entity.EntityTypes.ARMOR_STAND, new BlockPos(4, 1, 4));
        ServerPlayer near = player(helper, "test-leiste-nah");
        ServerPlayer far = player(helper, "test-leiste-fern");
        Runnable cleanup = () -> {
            level.getServer().getPlayerList().remove(near);
            level.getServer().getPlayerList().remove(far);
        };
        DungeonGameTests.teleport(near, boss.blockPosition().offset(6, 0, 0));
        DungeonGameTests.teleport(far, boss.blockPosition().offset(120, 0, 0));
        net.minecraft.server.level.ServerBossEvent bar = new net.minecraft.server.level.ServerBossEvent(UUID.randomUUID(),
                net.minecraft.network.chat.Component.literal("Testboss"), net.minecraft.world.BossEvent.BossBarColor.RED,
                net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
        io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars.seen(bar, boss, near);
        io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars.seen(bar, boss, far);
        DungeonGameTests.check(helper, cleanup, bar.getPlayers().contains(near) && !bar.getPlayers().contains(far),
                "die Leiste: nah " + bar.getPlayers().contains(near) + ", fern " + bar.getPlayers().contains(far));
        // er entfernt sich – weg ist sie
        DungeonGameTests.teleport(near, boss.blockPosition().offset(90, 0, 0));
        io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars.sync(bar, boss);
        DungeonGameTests.check(helper, cleanup, !bar.getPlayers().contains(near), "nach dem Entfernen hat er die Leiste noch");
        // er kommt zurück – da ist sie wieder; er stirbt – weg ist sie
        DungeonGameTests.teleport(near, boss.blockPosition().offset(5, 0, 2));
        io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars.sync(bar, boss);
        DungeonGameTests.check(helper, cleanup, bar.getPlayers().contains(near), "zurück beim Boss hat er die Leiste nicht");
        near.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
        io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars.sync(bar, boss);
        DungeonGameTests.check(helper, cleanup, !bar.getPlayers().contains(near), "nach dem Tod hat er die Leiste noch");
        cleanup.run();
        helper.succeed();
    }

    /** Dungeonränge: Punkte bringen Ränge (4 Punkte: Gruftgänger, 12: Tiefenläufer); der Titel steht in der Spielerliste. */
    private static void rank(GameTestHelper helper) {
        ServerPlayer player = player(helper, "test-rang");
        Runnable cleanup = () -> helper.getLevel().getServer().getPlayerList().remove(player);
        io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.Rank start = io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.rank(player);
        DungeonGameTests.check(helper, cleanup, start == io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.Rank.NOVICE, "kein Neuling: " + start);
        io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.add(player, 2);
        io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.add(player, 2);
        DungeonGameTests.check(helper, cleanup, io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.rank(player)
                == io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.Rank.CRYPT_WALKER, "mit vier Punkten kein Gruftgänger");
        io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.add(player, 8);
        DungeonGameTests.check(helper, cleanup, io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.rank(player)
                == io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks.Rank.DEEP_DELVER, "mit zwölf Punkten kein Tiefenläufer");
        net.minecraft.network.chat.Component tab = player.getTabListDisplayName();
        DungeonGameTests.check(helper, cleanup, tab != null && tab.getString().contains("[") , "kein Titel in der Spielerliste: " + tab);
        cleanup.run();
        helper.succeed();
    }

    /**
     * Der Goblin-Händler: Auf der zweiten Ebene steht am Fuß der Treppe genau einer hinter seinem Tresen, mit Heiltränken im Angebot, und
     * er lässt sich nicht verletzen; auf der obersten Ebene ist keiner. In jeder Dunkelkammer wartet ein Schattenpirscher.
     */
    private static void goblin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 2, 24));
        long seed = DungeonGameTests.seed(9880L, plan -> plan.floors >= 2 && special(plan, Kind.DARK) != null);
        DungeonWorlds.standIn(Level.OVERWORLD);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        DungeonWorlds.Dungeon dungeon = worlds.createAt(788, level.dimension(), gate, DungeonTheme.CRYPT, seed, DungeonBane.CAT_EYES);
        DungeonWorlds.build(level, dungeon, 1);
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int size = dungeon.plan().grid * DungeonRealm.CELL;
        net.minecraft.world.phys.AABB all = new net.minecraft.world.phys.AABB(corner.getX(), DungeonRealm.floorY(1) - 4, corner.getZ(),
                corner.getX() + size, DungeonRealm.floorY(0) + 12, corner.getZ() + size);
        List<io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader> goblins = level.getEntitiesOfClass(
                io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader.class, all);
        helper.assertTrue(goblins.size() == 1, "statt einem " + goblins.size() + " Goblin-Händler");
        io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader goblin = goblins.getFirst();
        helper.assertTrue(DungeonRealm.floorOf(goblin.getY() + 0.1) == 1, "der Goblin steht nicht auf der zweiten Ebene");
        helper.assertTrue(goblin.baseOffers().stream().anyMatch(o -> o.get().is(Items.POTION)), "der Goblin hat keine Tränke");
        boolean hurt = goblin.hurtServer(level, level.damageSources().generic(), 10.0f);
        helper.assertTrue(!hurt && goblin.getHealth() == goblin.getMaxHealth(), "der Goblin lässt sich verletzen");
        Room dark = special(dungeon.plan(), Kind.DARK);
        BlockPos center = DungeonRealm.cellCenter(dungeon.index(), 0, dark.i0, dark.j0);
        int stalkers = level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.entity.shadow.ShadeStalkerEntity.class,
                new net.minecraft.world.phys.AABB(center).inflate(8, 6, 8)).size();
        helper.assertTrue(stalkers >= 1, "in der Dunkelkammer wartet kein Schattenpirscher");
        // seit 3.3.2: die Wächter jeder Ebene stärker (oben schon ein Viertel mehr Leben), der Endgegner doppelt so zäh
        List<String> weak = new ArrayList<>();
        for (int floor = 0; floor <= 1; floor++) {
            int f = floor;
            boolean last = f == dungeon.plan().floors - 1;
            net.minecraft.world.entity.Mob guardian = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, all,
                    m -> m.entityTags().contains(DungeonFurnisher.BOSS_TAG) && m.entityTags().contains(DungeonFurnisher.FLOOR_TAG + f))
                    .stream().findFirst().orElse(null);
            if (guardian == null) {
                weak.add("kein Wächter auf Ebene " + f);
                continue;
            }
            double health = last ? DungeonFurnisher.BOSS_HEALTH : DungeonFurnisher.GUARDIAN_HEALTH + DungeonFurnisher.GUARDIAN_HEALTH_PER_FLOOR * f;
            double damage = last ? DungeonFurnisher.BOSS_DAMAGE : DungeonFurnisher.GUARDIAN_DAMAGE + DungeonFurnisher.GUARDIAN_DAMAGE_PER_FLOOR * f;
            AttributeModifier more = guardian.getAttribute(Attributes.MAX_HEALTH).getModifier(DungeonFurnisher.DEPTH_MODIFIER);
            if (more == null || Math.abs(more.amount() - health) > 1.0e-6) {
                weak.add("Ebene " + f + ": Leben +" + (more == null ? "–" : more.amount()) + " statt +" + health);
            }
            var attack = guardian.getAttribute(Attributes.ATTACK_DAMAGE);
            AttributeModifier harder = attack == null ? null : attack.getModifier(DungeonFurnisher.DEPTH_MODIFIER);
            if (attack != null && (harder == null || Math.abs(harder.amount() - damage) > 1.0e-6)) {
                weak.add("Ebene " + f + ": Schaden +" + (harder == null ? "–" : harder.amount()) + " statt +" + damage);
            }
            if (guardian.getHealth() < guardian.getMaxHealth() - 0.01f) {
                weak.add("Ebene " + f + ": nicht voll geheilt (" + guardian.getHealth() + "/" + guardian.getMaxHealth() + ")");
            }
        }
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, all)) {
            mob.discard();
        }
        helper.assertTrue(weak.isEmpty(), "Wächter: " + weak);
        helper.succeed();
    }

    /**
     * Die Sanduhr am Bildschirmrand (seit 3.3.2): Ohne Frist zeigt sie nichts; beim Fluch Sanduhr goldenen Sand mit der Uhr des Fluchs,
     * beim Einsturz grauen Staub; ist der Endgegner gefallen, roten Sand mit den fünf Minuten nach dem Sieg (die zuerst ablaufen).
     */
    private static void clock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.server.MinecraftServer server = level.getServer();
        BlockPos gate = helper.absolutePos(new BlockPos(2, 2, 2));
        DungeonWorlds.standIn(Level.OVERWORLD);
        DungeonWorlds worlds = DungeonWorlds.of(server);
        worlds.forget(level.dimension(), gate);
        DungeonWorlds.Dungeon plain = worlds.createAt(789, level.dimension(), gate, DungeonTheme.CRYPT, 9890L, DungeonBane.CAT_EYES);
        DungeonWorlds.Dungeon sand = worlds.createAt(790, level.dimension(), gate.east(2), DungeonTheme.CRYPT, 9891L, DungeonBane.HOURGLASS);
        DungeonWorlds.Dungeon rubble = worlds.createAt(791, level.dimension(), gate.east(4), DungeonTheme.CRYPT, 9892L, DungeonBane.COLLAPSE);
        DungeonClockPayload none = DungeonCollapse.clock(server, plain);
        sand.setClock(DungeonCollapse.HOURGLASS_TICKS - 32400L);
        DungeonClockPayload gold = DungeonCollapse.clock(server, sand);
        rubble.setClock(600L);
        DungeonClockPayload grey = DungeonCollapse.clock(server, rubble);
        DungeonCollapse.conquered(level, sand);
        DungeonClockPayload red = DungeonCollapse.clock(server, sand);
        worlds.forget(level.dimension(), gate);
        helper.assertTrue(none == null, "ohne Frist zeigt die Sanduhr " + none);
        helper.assertTrue(gold != null && gold.kind() == DungeonClockPayload.HOURGLASS && gold.left() == 32400
                && gold.total() == (int) DungeonCollapse.HOURGLASS_TICKS, "Fluch Sanduhr: " + gold);
        helper.assertTrue(grey != null && grey.kind() == DungeonClockPayload.COLLAPSE && grey.left() == (int) (DungeonCollapse.COLLAPSE_TICKS - 600L)
                && grey.total() == (int) DungeonCollapse.COLLAPSE_TICKS, "Einsturz: " + grey);
        helper.assertTrue(red != null && red.kind() == DungeonClockPayload.CONQUERED && red.left() > 0 && red.left() <= (int) DungeonCollapse.CONQUERED_TICKS
                && red.total() == (int) DungeonCollapse.CONQUERED_TICKS, "nach dem Sieg: " + red);
        helper.succeed();
    }

    /** Die Dunkelkammer: kein Licht darin, eine Truhe in der Mitte, und wer darin steht, den hüllt Finsternis ein – draußen nicht mehr. */
    private static void dark(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 2, 24));
        long seed = DungeonGameTests.seed(9870L, plan -> special(plan, Kind.DARK) != null);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 787, seed, gate);
        Room room = special(dungeon.plan(), Kind.DARK);
        helper.assertTrue(find(level, dungeon, room, s -> s.getLightEmission() > 0).isEmpty(), "in der Dunkelkammer brennt Licht: "
                + find(level, dungeon, room, s -> s.getLightEmission() > 0).stream().map(p -> level.getBlockState(p).getBlock().toString()).toList());
        helper.assertTrue(find(level, dungeon, room, s -> s.is(Blocks.CHEST)).size() == 1, "keine Truhe in der Dunkelkammer");
        ServerPlayer player = player(helper, "test-dunkel");
        BlockPos center = DungeonRealm.cellCenter(dungeon.index(), 0, room.i0, room.j0);
        DungeonGameTests.teleport(player, center.offset(3, 0, 3));
        DungeonRooms.update(player);
        boolean inside = player.hasEffect(MobEffects.DARKNESS) && DungeonRooms.inDark(player);
        player.removeAllEffects();
        DungeonGameTests.teleport(player, DungeonRealm.cellCenter(dungeon.index(), 0, dungeon.plan().startI(), DungeonPlan.START_J));
        DungeonRooms.update(player);
        boolean outside = !DungeonRooms.inDark(player);
        level.getServer().getPlayerList().remove(player);
        helper.assertTrue(inside, "in der Dunkelkammer keine Finsternis");
        helper.assertTrue(outside, "draußen noch in der Dunkelkammer");
        helper.succeed();
    }
}
