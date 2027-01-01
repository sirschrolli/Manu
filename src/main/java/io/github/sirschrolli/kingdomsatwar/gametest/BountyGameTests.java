package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.bounty.Hideout;
import io.github.sirschrolli.kingdomsatwar.bounty.Wanted;
import io.github.sirschrolli.kingdomsatwar.bounty.WantedBoardBlock;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.trade.Caravan;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der gesuchten Banditen (2.3.2): was gespeichert wird (Banden, Steckbriefe), die Rechnung (Kopfgeld, Richtung), die
 * Steckbriefe einer Tafel (drei je Gegend und Woche, immer dieselben, einmal zu vergeben), der Steckbrief nach dem Überfall auf
 * eine Karawane (mit der Beute) und das Lager: Versteck, Hauptmann und Bande, sein Ring nach dem Sieg und das Kopfgeld an der
 * Tafel – einmal je Bande.
 */
final class BountyGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DATA =
            ModGameTests.TEST_FUNCTIONS.register("bounty_data", () -> BountyGameTests::data);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OFFERS =
            ModGameTests.TEST_FUNCTIONS.register("bounty_offers", () -> BountyGameTests::offers);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROBBED =
            ModGameTests.TEST_FUNCTIONS.register("bounty_robbed", () -> BountyGameTests::robbed);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HIDEOUT =
            ModGameTests.TEST_FUNCTIONS.register("bounty_hideout", () -> BountyGameTests::hideout);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLEARING =
            ModGameTests.TEST_FUNCTIONS.register("bounty_clearing", () -> BountyGameTests::clearing);

    private BountyGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(DATA, OFFERS, ROBBED, HIDEOUT, CLEARING)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void floor(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
    }

    private static void floor(GameTestHelper helper, net.minecraft.world.level.block.Block ground) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, ground);
                for (int y = 1; y < 6; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    // =====================================================================================
    // Daten und Rechnung
    // =====================================================================================

    /**
     * Banden und Steckbriefe überstehen das Speichern, das Kopfgeld (18 und je 40 Blöcke eine Bronze), die Richtung (Norden zuerst,
     * im Uhrzeigersinn, auf zehn Blöcke gerundet), der Name aus Vor- und Beiname, ausgezahlte Banden werden irgendwann vergessen.
     */
    private static void data(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        UUID captain = UUID.randomUUID();
        Gang a = new Gang(7, "Ulf", 3, 2, new BlockPos(812, 70, -340), 38, 16, 21L, Gang.CAMPED, Optional.of(captain), Optional.of("0:0:3:1"),
                Optional.empty());
        Gang b = new Gang(8, "Gero", 13, 0, new BlockPos(-90, 64, 1200), 20, 0, 40L, Gang.CLOSED, Optional.empty(), Optional.empty(),
                Optional.of(new BlockPos(5, 64, 5)));
        Gangs gangs = new Gangs();
        gangs.put(a);
        gangs.put(b);
        gangs.take("0:0:3:1");
        var saved = Gangs.CODEC.encodeStart(ops, gangs).getOrThrow();
        Gangs loaded = Gangs.CODEC.parse(ops, saved).getOrThrow();
        helper.assertTrue(loaded.all().equals(List.of(a, b)) && loaded.taken("0:0:3:1") && !loaded.taken("0:0:3:2"),
                "Die Banden überstehen das Speichern nicht: " + loaded.all());
        helper.assertTrue(loaded.get(7) != null && loaded.get(7).captain().equals(Optional.of(captain)) && loaded.get(9) == null,
                "Bande 7 ohne Hauptmann");
        helper.assertTrue(loaded.nextId() >= 1, "Keine freie Nummer");
        helper.assertTrue(loaded.near(new BlockPos(800, 64, -300), 100).equals(List.of(a)), "Banden in der Nähe falsch");
        // ausgezahlte Banden werden nach acht Wochen vergessen, andere nie
        loaded.prune(41L);
        helper.assertTrue(loaded.all().equals(List.of(a)), "Die ausgezahlte Bande bleibt gespeichert");
        loaded.prune(10_000L);
        helper.assertTrue(loaded.all().equals(List.of(a)), "Eine stehende Bande wird vergessen");
        // der Steckbrief
        Wanted wanted = Wanted.of(a);
        var item = Wanted.CODEC.encodeStart(ops, wanted).getOrThrow();
        Wanted back = Wanted.CODEC.parse(ops, item).getOrThrow();
        helper.assertTrue(back.equals(wanted) && back.gang() == 7 && back.loot() == 16 && !back.done() && back.closed().done(),
                "Der Steckbrief übersteht das Speichern nicht");
        helper.assertTrue(a.payout() == 54 && b.payout() == 20, "Auszahlung: Kopfgeld und Beute");
        // Kopfgeld
        helper.assertTrue(Bounties.reward(0) == 18 && Bounties.reward(400) == 28 && Bounties.reward(1100) == 45 && Bounties.reward(-5) == 18,
                "Kopfgeld: " + Bounties.reward(400));
        // Richtung
        BlockPos from = new BlockPos(100, 64, 100);
        direction(helper, from, from.offset(0, 0, -300), 300, 0);
        direction(helper, from, from.offset(100, 0, -100), 140, 1);
        direction(helper, from, from.offset(500, 0, 3), 500, 2);
        direction(helper, from, from.offset(0, 0, 640), 640, 4);
        direction(helper, from, from.offset(-400, 0, 0), 400, 6);
        direction(helper, from, from.offset(-250, 0, -250), 350, 7);
        // der Name
        Component name = a.name();
        helper.assertTrue(name.getContents() instanceof TranslatableContents t && t.getKey().equals("bounty.kingdomsatwar.name")
                && t.getArgs().length == 2 && "Ulf".equals(t.getArgs()[0]), "Der Name des Hauptmanns: " + name);
        helper.succeed();
    }

    private static void direction(GameTestHelper helper, BlockPos from, BlockPos to, int distance, int octant) {
        Component text = Bounties.direction(from, to);
        boolean ok = text.getContents() instanceof TranslatableContents t && t.getArgs().length == 2
                && Integer.valueOf(distance).equals(t.getArgs()[0]) && t.getArgs()[1] instanceof Component c
                && c.getContents() instanceof TranslatableContents compass && compass.getKey().equals("bounty.kingdomsatwar.compass." + octant);
        helper.assertTrue(ok, "Richtung nach " + to.subtract(from) + ": " + text);
    }

    // =====================================================================================
    // Die Tafel
    // =====================================================================================

    /**
     * Drei Steckbriefe je Gegend und Woche, die Lager 350 bis 1100 Blöcke von der Mitte der Gegend, das Kopfgeld nach der Weite;
     * dieselben auch nach dem Vergessen der Plätze. Wer einen nimmt, bekommt den Steckbrief, und niemand sonst bekommt ihn mehr.
     */
    private static void offers(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(new BlockPos(4, 1, 4));
        List<Bounties.Offer> offers = Bounties.offers(level, board);
        helper.assertTrue(offers.size() == Bounties.OFFERS, "Nicht drei Steckbriefe: " + offers.size());
        int rx = Math.floorDiv(board.getX(), Bounties.REGION);
        int rz = Math.floorDiv(board.getZ(), Bounties.REGION);
        BlockPos middle = new BlockPos(rx * Bounties.REGION + Bounties.REGION / 2, 0, rz * Bounties.REGION + Bounties.REGION / 2);
        for (Bounties.Offer offer : offers) {
            double dx = offer.camp().getX() - middle.getX();
            double dz = offer.camp().getZ() - middle.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            helper.assertTrue(d >= 349.0 && d <= 1101.0, "Ein Lager " + (int) d + " Blöcke von der Mitte");
            helper.assertTrue(offer.reward() == Bounties.reward(Math.sqrt(offer.camp().distSqr(middle.atY(64)))), "Kopfgeld passt nicht zur Weite");
            helper.assertTrue(!offer.first().isEmpty() && offer.epithet() >= 0 && offer.face() >= 0 && offer.face() < io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain.FACES,
                    "Ein Steckbrief ohne Hauptmann");
        }
        Bounties.forgetCamps();
        List<Bounties.Offer> again = Bounties.offers(level, board);
        helper.assertTrue(again.equals(offers), "Die Steckbriefe wechseln");
        // nehmen: den ersten, der noch zu haben ist
        int index = -1;
        for (int i = 0; i < offers.size() && index < 0; i++) {
            if (offers.get(i).state() < 0) {
                index = i;
            }
        }
        helper.assertTrue(index >= 0, "Kein Steckbrief mehr zu haben");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        helper.assertTrue(Bounties.take(player, board, index), "Der Steckbrief lässt sich nicht nehmen");
        ItemStack poster = ItemStack.EMPTY;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(Bounty.WANTED_POSTER.get())) {
                poster = player.getInventory().getItem(slot);
            }
        }
        Wanted wanted = poster.get(Bounty.WANTED.get());
        Bounties.Offer taken = offers.get(index);
        helper.assertTrue(wanted != null && wanted.camp().equals(taken.camp()) && wanted.reward() == taken.reward()
                && wanted.first().equals(taken.first()) && wanted.loot() == 0, "Der Steckbrief passt nicht zum Angebot");
        Gang gang = Gangs.of(level.getServer()).get(wanted.gang());
        helper.assertTrue(gang != null && gang.state() == Gang.WAITING && gang.offer().equals(Optional.of(taken.key())), "Keine Bande zum Steckbrief");
        helper.assertTrue(Bounties.offers(level, board).get(index).state() == Gang.WAITING, "Der Steckbrief hängt noch zu haben an der Tafel");
        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        helper.assertFalse(Bounties.take(other, board, index), "Ein Steckbrief wird zweimal vergeben");
        helper.assertTrue(Bounties.state(level.getServer(), wanted) == Gang.WAITING, "Der Stand der Jagd fehlt");
        helper.succeed();
    }

    /**
     * Nach dem Überfall auf eine Karawane: ein Steckbrief für die Bande, ihr Lager ein Stück abseits des Wegs, mit dem Kopfgeld die
     * Beute (der Erlös, der der Karawane fehlt) – und der Kartentisch zeigt das Lager.
     */
    private static void robbed(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos table = helper.absolutePos(new BlockPos(4, 1, 4));
        long now = level.getGameTime();
        Caravan.Trip trip = new Caravan.Trip(table.offset(600, 0, 0), "Eichenfurt", List.of(new ItemStack(Items.WHEAT, 64)), now - 5000L, now - 1L,
                false, 31, true, List.of());
        ItemStack poster = Bounties.robbed(level, table, trip);
        Wanted wanted = poster.get(Bounty.WANTED.get());
        helper.assertTrue(poster.is(Bounty.WANTED_POSTER.get()) && wanted != null, "Kein Steckbrief nach dem Überfall");
        helper.assertTrue(wanted.loot() == 31 - trip.payout() && wanted.loot() == 16, "Die Beute: " + wanted.loot());
        double d = Math.sqrt(wanted.camp().distSqr(table.atY(wanted.camp().getY())));
        helper.assertTrue(d > 60.0 && d < 800.0, "Das Lager liegt " + (int) d + " Blöcke vom Tisch");
        helper.assertTrue(wanted.reward() == Bounties.reward(Math.sqrt(wanted.camp().distSqr(table))), "Kopfgeld passt nicht zur Weite");
        Gang gang = Gangs.of(level.getServer()).get(wanted.gang());
        helper.assertTrue(gang != null && gang.table().equals(Optional.of(table)) && gang.offer().isEmpty() && gang.state() == Gang.WAITING,
                "Die Bande gehört nicht zum Tisch");
        // der Kartentisch zeigt das Lager
        helper.setBlock(new BlockPos(4, 1, 4), io.github.sirschrolli.kingdomsatwar.registry.Trade.MAP_TABLE.get().defaultBlockState());
        if (!(level.getBlockEntity(table) instanceof io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity map)) {
            throw helper.assertionException("Kein Kartentisch");
        }
        var payload = map.payload(level);
        helper.assertTrue(payload.camps().stream().anyMatch(c -> c.dx() == wanted.camp().getX() - table.getX()
                && c.dz() == wanted.camp().getZ() - table.getZ() && c.loot() == 16 && c.state() == Gang.WAITING), "Das Lager fehlt auf der Karte");
        helper.succeed();
    }

    // =====================================================================================
    // Das Lager
    // =====================================================================================

    /**
     * Das Lager entsteht: Feuer, Zelte, Kiste mit Beute, der Hauptmann mit Namen und seine Leute, die beim Feuer bleiben. Wer den
     * Hauptmann besiegt, nimmt seinen Ring; an der Tafel gibt es dafür Kopfgeld und Beute – einmal.
     */
    private static void hideout(GameTestHelper helper) {
        floor(helper, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        Gangs gangs = Gangs.of(level.getServer());
        Gang gang = new Gang(gangs.nextId(), "Ulf", 0, 1, center, 30, 12, Bounties.day(level), Gang.WAITING, Optional.empty(), Optional.empty(),
                Optional.empty());
        gangs.put(gang);
        gangs.save(level.getServer());
        Bounties.materialize(level, gang);
        helper.assertBlockPresent(Blocks.CAMPFIRE, new BlockPos(4, 1, 4));
        helper.assertBlockPresent(Blocks.CHEST, new BlockPos(1, 1, 6));
        helper.assertBlockPresent(Blocks.BARREL, new BlockPos(1, 1, 7));
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(new BlockPos(1, 1, 6))) instanceof ChestBlockEntity chest && chest.getLootTable() != null,
                "Die Kiste hat keine Beute");
        helper.assertTrue(helper.getBlockState(new BlockPos(2, 1, 1)).is(net.minecraft.tags.BlockTags.WOOL_CARPETS)
                && helper.getBlockState(new BlockPos(2, 2, 1)).is(net.minecraft.tags.BlockTags.SLABS)
                && helper.getBlockState(new BlockPos(7, 2, 3)).is(net.minecraft.tags.BlockTags.SLABS), "Keine Zelte im Lager");
        Gang camped = gangs.get(gang.id());
        helper.assertTrue(camped != null && camped.state() == Gang.CAMPED && camped.captain().isPresent() && camped.camp().equals(center),
                "Das Lager steht nicht");
        if (!(level.getEntity(camped.captain().get()) instanceof BanditCaptain captain)) {
            throw helper.assertionException("Kein Hauptmann im Lager");
        }
        helper.assertTrue(captain.gang() == gang.id() && gang.name().equals(captain.getCustomName()) && captain.isCustomNameVisible()
                && captain.hasHome() && captain.isPersistenceRequired() && captain.getMainHandItem().is(Items.IRON_SWORD),
                "Der Hauptmann gehört nicht zur Bande");
        helper.assertTrue(captain.getVariant() == 1, "Der Hauptmann hat nicht das Gesicht vom Steckbrief");
        List<BanditEntity> members = level.getEntitiesOfClass(BanditEntity.class, new AABB(center).inflate(8),
                bandit -> bandit.gang() == gang.id() && !(bandit instanceof BanditCaptain));
        helper.assertTrue(members.size() >= 2 && members.size() <= 4, "Die Bande hat " + members.size() + " Leute");
        for (BanditEntity member : members) {
            helper.assertTrue(member.hasHome() && member.isPersistenceRequired(), "Ein Bandit bleibt nicht beim Lager");
        }
        // der Sieg über den Hauptmann: sein Ring
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 at = captain.position();
        captain.hurtServer(level, level.damageSources().playerAttack(player), 10000.0f);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(captain.isDeadOrDying(), "Der Hauptmann lebt noch");
            List<ItemEntity> rings = level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(4),
                    item -> item.getItem().is(Bounty.CAPTAIN_RING.get()));
            helper.assertTrue(rings.size() == 1, "Kein Siegelring: " + rings.size());
            ItemStack ring = rings.get(0).getItem().copy();
            rings.get(0).discard();
            Wanted wanted = ring.get(Bounty.WANTED.get());
            helper.assertTrue(wanted != null && wanted.gang() == gang.id() && wanted.reward() + wanted.loot() == 42, "Der Ring gehört nicht zur Bande");
            helper.assertTrue(ring.has(net.minecraft.core.component.DataComponents.DAMAGE_RESISTANT), "Der Ring verbrennt");
            helper.assertTrue(gangs.get(gang.id()).state() == Gang.BROKEN, "Die Bande ist nicht gesprengt");
            // an der Tafel: Kopfgeld und Beute
            helper.setBlock(new BlockPos(4, 1, 7), Bounty.WANTED_BOARD.get().defaultBlockState().setValue(WantedBoardBlock.FACING, Direction.NORTH));
            BlockPos board = helper.absolutePos(new BlockPos(4, 1, 7));
            ItemStack spare = ring.copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, ring);
            player.getInventory().setItem(20, Bounties.poster(gang));
            helper.getBlockState(new BlockPos(4, 1, 7)).useItemOn(ring, level, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(board), Direction.NORTH, board, false));
            helper.assertTrue(ring.isEmpty(), "Der Ring bleibt in der Hand");
            helper.assertTrue(Coins.total(player) == 42, "Kopfgeld und Beute: " + Coins.total(player));
            helper.assertTrue(gangs.get(gang.id()).state() == Gang.CLOSED, "Die Jagd ist nicht vorbei");
            Wanted done = player.getInventory().getItem(20).get(Bounty.WANTED.get());
            helper.assertTrue(done != null && done.done(), "Der Steckbrief ist nicht erledigt");
            // ein zweiter Ring derselben Bande bringt nichts
            helper.assertFalse(Bounties.turnIn(player, spare), "Das Kopfgeld wird zweimal gezahlt");
            helper.assertTrue(Coins.total(player) == 42 && !spare.isEmpty(), "Der zweite Ring bringt Geld");
            for (BanditEntity member : members) {
                member.discard();
            }
            helper.succeed();
        });
    }

    /**
     * Der Platz für das Versteck: frei auf ebenem Boden; ein Baum darin wird gezählt und ganz gefällt (Stamm und Laub); Wasser und
     * Gebautes gehen nicht. Der Boden liegt unter dem Baum, nicht auf ihm.
     */
    private static void clearing(GameTestHelper helper) {
        floor(helper, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.assertTrue(Hideout.ground(level, center).equals(center), "Der Boden liegt nicht auf dem Gras");
        helper.assertTrue(Hideout.obstacles(level, center) == 0, "Auf freiem Boden ist kein Platz: " + Hideout.obstacles(level, center));
        // ein Baum im Lager
        for (int y = 1; y <= 5; y++) {
            helper.setBlock(new BlockPos(6, y, 3), Blocks.OAK_LOG);
        }
        for (int x = 5; x <= 7; x++) {
            for (int z = 2; z <= 4; z++) {
                for (int y = 5; y <= 6; y++) {
                    if (x != 6 || z != 3 || y == 6) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.OAK_LEAVES);
                    }
                }
            }
        }
        helper.assertTrue(Hideout.ground(level, helper.absolutePos(new BlockPos(6, 1, 3))).equals(helper.absolutePos(new BlockPos(6, 1, 3))),
                "Der Boden unter dem Baum liegt auf dem Baum");
        helper.assertTrue(Hideout.obstacles(level, center) == 4, "Der Baum im Weg: " + Hideout.obstacles(level, center));
        Hideout.fell(level, center);
        for (int y = 1; y <= 6; y++) {
            for (int x = 5; x <= 7; x++) {
                for (int z = 2; z <= 4; z++) {
                    helper.assertBlockNotPresent(Blocks.OAK_LOG, new BlockPos(x, y, z));
                    helper.assertBlockNotPresent(Blocks.OAK_LEAVES, new BlockPos(x, y, z));
                }
            }
        }
        helper.assertTrue(Hideout.obstacles(level, center) == 0, "Nach dem Fällen nicht frei");
        // Wasser und Gebautes: nicht hier
        helper.setBlock(new BlockPos(1, 0, 1), Blocks.WATER);
        helper.assertTrue(Hideout.obstacles(level, center) < 0, "Das Lager entsteht im Wasser");
        helper.setBlock(new BlockPos(1, 0, 1), Blocks.GRASS_BLOCK);
        // ein Buckel (zwei Blöcke hoch) wird abgetragen, ein Hügel (vier Blöcke) nicht
        helper.setBlock(new BlockPos(2, 1, 6), Blocks.DIRT);
        helper.setBlock(new BlockPos(2, 2, 6), Blocks.GRASS_BLOCK);
        helper.assertTrue(Hideout.obstacles(level, center) == 0, "Ein Buckel verhindert das Lager");
        helper.setBlock(new BlockPos(2, 3, 6), Blocks.DIRT);
        helper.setBlock(new BlockPos(2, 4, 6), Blocks.GRASS_BLOCK);
        helper.assertTrue(Hideout.obstacles(level, center) < 0, "Das Lager entsteht an einem Hang");
        for (int y = 1; y <= 4; y++) {
            helper.setBlock(new BlockPos(2, y, 6), Blocks.AIR);
        }
        helper.setBlock(new BlockPos(7, 1, 7), Blocks.CHEST);
        helper.assertTrue(Hideout.obstacles(level, center) < 0, "Das Lager entsteht um eine Kiste");
        helper.succeed();
    }
}
