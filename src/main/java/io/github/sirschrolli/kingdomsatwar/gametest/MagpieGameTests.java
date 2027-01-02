package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.serialization.DynamicOps;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.magpie.BellStringBlock;
import io.github.sirschrolli.kingdomsatwar.magpie.Contacts;
import io.github.sirschrolli.kingdomsatwar.magpie.Guild;
import io.github.sirschrolli.kingdomsatwar.magpie.Heists;
import io.github.sirschrolli.kingdomsatwar.magpie.MagpieEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.MagpieTestAccess;
import io.github.sirschrolli.kingdomsatwar.magpie.Nest;
import io.github.sirschrolli.kingdomsatwar.magpie.Smoke;
import io.github.sirschrolli.kingdomsatwar.magpie.ThiefEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.TrinketBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.fall.Hold;
import io.github.sirschrolli.kingdomsatwar.war.fall.Successions;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Diebesgilde „Die Elstern“ (seit 2.0): Diebeszug, Nest, Zweikampf und Aufträge. */
final class MagpieGameTests {
    private MagpieGameTests() {}

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HEIST = test("magpie_heist", MagpieGameTests::heist);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAUGHT = test("magpie_caught", MagpieGameTests::caught);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SMOKE = test("magpie_smoke", MagpieGameTests::smoke);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEST = test("magpie_nest", MagpieGameTests::nest);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DUEL = test("magpie_duel", MagpieGameTests::duel);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JOBS = test("magpie_jobs", MagpieGameTests::jobs);

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, HEIST, "magpie_heist", 2400);
        TownGameTests.own(event, CAUGHT, "magpie_caught", 600);
        TownGameTests.own(event, SMOKE, "magpie_smoke", 300);
        TownGameTests.own(event, NEST, "magpie_nest", 900);
        TownGameTests.own(event, DUEL, "magpie_duel", 1600);
        TownGameTests.own(event, JOBS, "magpie_jobs", 500);
    }

    private record Home(ServerPlayer host, Town town, BlockPos chest) {
        UUID id() {
            return this.host.getUUID();
        }
    }

    /** Eine Siedlung mit einer Truhe beim Banner, in der es glänzt. */
    private static Home home(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        int ground = TownGameTests.ground(helper);
        ServerPlayer host = TownGameTests.player(helper, new BlockPos(8, ground, 8));
        TownGameTests.clearTowns(server);
        MagpieTestAccess.reset(server);
        Town town = TownGameTests.found(helper, host, new BlockPos(24, ground, 24));
        BlockPos chest = helper.absolutePos(new BlockPos(27, ground, 24));
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ChestBlockEntity box = (ChestBlockEntity) level.getBlockEntity(chest);
        box.setItem(3, new ItemStack(Items.GOLD_NUGGET, 20));
        box.setItem(5, new ItemStack(Items.COBBLESTONE, 40));
        box.setItem(7, new ItemStack(Items.DIAMOND, 6));
        return new Home(host, town, chest);
    }

    private static void over(GameTestHelper helper, Home home) {
        MinecraftServer server = helper.getLevel().getServer();
        MagpieTestAccess.reset(server);
        helper.getLevel().setBlockAndUpdate(home.chest, Blocks.AIR.defaultBlockState());
        TownManager.disband(server, home.town);
        TownGameTests.leave(helper, home.host);
        helper.succeed();
    }

    private static int count(ChestBlockEntity box, net.minecraft.world.item.Item item) {
        int sum = 0;
        for (int i = 0; i < box.getContainerSize(); i++) {
            sum += box.getItem(i).is(item) ? box.getItem(i).getCount() : 0;
        }
        return sum;
    }

    /** Drei schleichen heran, nehmen die Hälfte von allem, was glänzt, lassen eine Feder da und verschwinden. Nichts davon geht verloren. */
    private static void heist(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ChestBlockEntity box = (ChestBlockEntity) level.getBlockEntity(home.chest);
        Heists.blind = true;
        Vec3 start = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(8, TownGameTests.ground(helper), 40)));
        helper.assertTrue(Heists.send(level, home.id(), home.town.name(), home.chest, start), "Sie machen sich nicht auf");
        List<ThiefEntity> crew = Heists.crew(home.id());
        helper.assertTrue(crew.size() == 3 && crew.stream().allMatch(thief -> thief.mood() == ThiefEntity.SNEAKS), "Es sind nicht drei, oder sie schleichen nicht");
        ModGameTests.await(helper, () -> Heists.stage(home.id()).equals("WORKS"), 1100, () -> "Sie kommen nicht an: " + Heists.stage(home.id()) + " " + crew.getFirst().position(), () -> {
            helper.assertTrue(crew.getFirst().distanceToSqr(Vec3.atCenterOf(home.chest)) < 2.2 * 2.2, "Er kniet nicht vor der Truhe");
            ModGameTests.await(helper, () -> Heists.stage(home.id()).isEmpty(), 1100, () -> "Sie gehen nicht: " + Heists.stage(home.id()), () -> {
                helper.assertValueEqual(count(box, Items.GOLD_NUGGET), 10, "Goldklümpchen in der Truhe");
                helper.assertValueEqual(count(box, Items.DIAMOND), 3, "Diamanten in der Truhe");
                helper.assertValueEqual(count(box, Items.COBBLESTONE), 40, "Bruchstein in der Truhe");
                helper.assertValueEqual(count(box, MagpieGuild.FEATHER.get()), 1, "Federn in der Truhe");
                List<ItemStack> hoard = Guild.of(server, home.id()).hoard();
                helper.assertTrue(hoard.stream().mapToInt(ItemStack::getCount).sum() == 13, "Das Diebesgut stimmt nicht: " + hoard);
                helper.assertTrue(crew.stream().allMatch(ThiefEntity::isRemoved), "Es ist noch einer da");
                // gespeichert und geladen
                DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                Tag tag = Guild.Book.CODEC.encodeStart(ops, Guild.book(server)).getOrThrow();
                Tag again = Guild.Book.CODEC.encodeStart(ops, Guild.Book.CODEC.parse(ops, tag).getOrThrow()).getOrThrow();
                helper.assertTrue(tag.equals(again), "Nach dem Laden ist etwas anders: " + tag + " / " + again);
                over(helper, home);
            });
        });
    }

    /** Wer einen von hinten antippt, hat ihn; mit Fesseln geht es in den Kerker, und was er im Sack hat, liegt wieder da. */
    private static void caught(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        Heists.blind = true;
        Vec3 start = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(20, TownGameTests.ground(helper), 30)));
        helper.assertTrue(Heists.send(level, home.id(), home.town.name(), home.chest, start), "Sie machen sich nicht auf");
        ThiefEntity thief = Heists.crew(home.id()).get(1);
        home.host.getInventory().setItem(7, new ItemStack(Jails.SHACKLES.get()));
        helper.runAfterDelay(20, () -> {
            // was er sieht und was nicht
            Vec3 back = Vec3.directionFromRotation(0.0f, thief.getYHeadRot()).scale(-2.0);
            home.host.teleportTo(thief.getX() + back.x, thief.getY(), thief.getZ() + back.z);
            home.host.setShiftKeyDown(true);
            home.host.doTick();
            helper.assertFalse(thief.notices(home.host), "Er hat hinten Augen");
            home.host.teleportTo(thief.getX() - back.x, thief.getY(), thief.getZ() - back.z);
            helper.assertTrue(thief.notices(home.host), "Er sieht nicht, wer vor ihm steht");
            home.host.teleportTo(thief.getX() + back.x, thief.getY(), thief.getZ() + back.z);
            home.host.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            home.host.interactOn(thief, InteractionHand.MAIN_HAND, thief.position());
            helper.assertTrue(thief.captive() == ThiefEntity.SURRENDERED, "Er ergibt sich nicht");
            helper.assertTrue(Heists.stage(home.id()).equals("FLEES"), "Die anderen bleiben: " + Heists.stage(home.id()));
            thief.answered(home.host, 1);
            helper.assertTrue(thief.captive() == ThiefEntity.BOUND, "Er ist nicht gefesselt");
            helper.assertTrue(thief.shouldBeSaved(), "Ein Gefangener ginge beim Speichern verloren");
            thief.discard();
            over(helper, home);
        });
    }

    /** Im Rauch verliert ein Ungeheuer, wen es jagt. */
    private static void smoke(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);           // (auf „Friedlich“ gibt es keine Ungeheuer)
        int ground = TownGameTests.ground(helper);
        ServerPlayer player = player(helper, 24);
        // (einen von unseren: Die von Minecraft werden beim Erscheinen ausgetauscht)
        Zombie zombie = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.EVENT);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(33, ground, 24)));
        zombie.snapTo(at.x, at.y, at.z, 90.0f, 0.0f);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        helper.assertTrue(level.addFreshEntity(zombie), "Er kommt gar nicht erst (" + level.getDifficulty() + ", entfernt " + zombie.isRemoved() + ")");
        // (erst nach ein paar Ticks finden sich die Wesen hier im Umkreis)
        ModGameTests.await(helper, () -> level.getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(20.0)).contains(zombie), 80, () -> "Er ist weg: " + zombie.getRemovalReason(), () -> {
            zombie.setTarget(player);
            helper.assertTrue(zombie.getTarget() == player, "Er jagt ihn gar nicht");
            Smoke.burst(level, player.position());
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(zombie.getTarget() == null, "Er sieht ihn im Rauch");
                helper.assertTrue(player.isInvisible(), "Man sieht ihn im Rauch");
                zombie.setTarget(player);
                helper.assertTrue(zombie.getTarget() == null, "Er findet ihn im Rauch wieder");
                helper.runAfterDelay(90, () -> {
                    helper.assertValueEqual(Smoke.count(), 0, "Rauchwolken");
                    zombie.discard();
                    TownGameTests.leave(helper, player);
                    helper.succeed();
                });
            });
        });
    }

    /** Ein Spieler im Überlebensmodus (die nachgemachten sind sonst im Kreativmodus, und dann jagt sie niemand). */
    private static ServerPlayer player(GameTestHelper helper, int z) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-elster", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(24, TownGameTests.ground(helper), z)));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return player;
    }

    /** Ein Nest mitten im Testfeld. */
    private static BlockPos den(GameTestHelper helper, ServerPlayer owner) {
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(24, TownGameTests.ground(helper) - 1, 30));
        Nest.build(level, owner.getUUID(), root);
        return root;
    }

    private static Vec3 at(BlockPos root, double x, double y, double z) {
        return new Vec3(root.getX() + 0.5 + x, root.getY() + y, root.getZ() + 0.5 + z);
    }

    private static void finish(GameTestHelper helper, BlockPos root, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        MagpieTestAccess.reset(level.getServer());
        MagpieTestAccess.raze(level, root);
        TownGameTests.leave(helper, player);
        helper.succeed();
    }

    /** Das Nest steht richtig, die Bande ist da, unter den Glöckchen kommt nur durch, wer sich duckt, und wer ungesehen zur Elster kommt, bekommt sie umsonst. */
    private static void nest(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        MagpieTestAccess.reset(server);
        ServerPlayer player = player(helper, 44);
        BlockPos root = den(helper, player);
        int trinkets = 0;
        int bells = 0;
        for (BlockPos p : BlockPos.betweenClosed(root.offset(-24, -14, -29), root.offset(24, 42, 17))) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof BellStringBlock) {
                bells++;
            } else if (state.getBlock() instanceof TrinketBlock) {
                trinkets++;
                helper.assertTrue(state.canSurvive(level, p), "Der Tand bei " + p.subtract(root) + " hängt an nichts");
                helper.assertTrue(level.getBlockEntity(p) != null, "Der Tand bei " + p.subtract(root) + " ist nicht zu sehen");
            }
        }
        helper.assertTrue(bells == 8 && trinkets > 30, bells + " Glöckchenschnüre, " + trinkets + "-mal Tand");
        BlockState post = level.getBlockState(root.offset(-17, -11, -12));
        helper.assertTrue(post.getBlock() instanceof FenceBlock, "Ein Pfosten der Hängematte fehlt: " + post);
        MagpieTestAccess.hoard(server, player.getUUID(), new ItemStack(Items.DIAMOND, 3));
        Nest.blind = true;
        Nest.open(level, root);
        helper.assertTrue(level.getBlockEntity(root.offset(18, -11, -14)) instanceof ChestBlockEntity box && count(box, Items.DIAMOND) >= 3, "Das Diebesgut liegt nicht in der Truhe");
        helper.runAfterDelay(30, () -> {
            MagpieEntity magpie = Nest.magpie(root);
            helper.assertTrue(magpie != null && Nest.crew(root).size() == 7, "Die Bande ist nicht vollzählig: " + Nest.crew(root).size());
            helper.assertTrue(magpie.stayed().equals("thront") && Math.abs(magpie.getY() - (root.getY() - 10)) < 0.3, "Sie sitzt nicht auf ihrem Sessel: " + magpie.position().subtract(at(root, 0, 0, 0)));
            for (ThiefEntity thief : Nest.crew(root)) {
                helper.assertTrue(level.noCollision(thief, thief.getBoundingBox().deflate(0.08)), "Einer steckt fest: " + thief.position().subtract(at(root, 0, 0, 0)));
            }
            Nest.blind = false;
            // geduckt unter der Schnur hindurch: Nichts läutet
            player.setShiftKeyDown(true);
            player.doTick();
            helper.assertTrue(player.isCrouching() && player.getBbHeight() < 1.6f, "Er duckt sich nicht");
            player.teleportTo(at(root, 0, 1, 5).x, root.getY() + 1, at(root, 0, 1, 5).z);
            player.doTick();
            player.doTick();
            helper.runAfterDelay(4, () -> {
                helper.assertTrue(Nest.mode(root).equals("CALM"), "Geduckt hat es geläutet: " + Nest.mode(root));
                // vor die Elster, und niemand hat ihn gesehen
                Nest.blind = true;
                Vec3 before = at(root, 0.0, -10, -22.6);
                player.teleportTo(before.x, before.y, before.z);
                MagpieTestAccess.talk(player, magpie);
                int purse = Coins.total(player);
                magpie.answered(player, 0);
                helper.assertTrue(Guild.of(server, player.getUUID()).state() == Guild.PACT && Coins.total(player) == purse, "Sie arbeiten nicht für ihn");
                helper.assertTrue(player.getInventory().contains(stack -> stack.is(MagpieGuild.FEATHER.get())), "Er hat keine Feder");
                // gekündigt, und aufrecht durch die Schnur: Jetzt läutet es
                MagpieTestAccess.state(server, player.getUUID(), Guild.THIEVES, root);
                Nest.blind = false;
                player.setShiftKeyDown(false);
                player.teleportTo(at(root, 0, 1, 8).x, root.getY() + 1, at(root, 0, 1, 8).z);
                player.doTick();
                helper.runAfterDelay(60, () -> {
                    player.teleportTo(at(root, 0, 1, 5).x, root.getY() + 1, at(root, 0, 1, 5).z);
                    player.doTick();
                    player.doTick();
                    helper.runAfterDelay(3, () -> {
                        helper.assertTrue(Nest.mode(root).equals("CALM!"), "Aufrecht hat es nicht geläutet: " + Nest.mode(root));
                        finish(helper, root, player);
                    });
                });
            });
        });
    }

    /** Im Zweikampf tötet sie niemanden; wer sie besiegt, vor dem kniet sie, und dann sind sie fort, wenn er es will. */
    private static void duel(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        MinecraftServer server = level.getServer();
        MagpieTestAccess.reset(server);
        ServerPlayer player = player(helper, 44);
        BlockPos root = den(helper, player);
        Nest.blind = true;
        Nest.open(level, root);
        Vec3 middle = at(root, 0.0, -11, -13.0);
        player.teleportTo(middle.x, middle.y, middle.z);
        // (gerüstet: Ohne Rüstung wäre schon nach dem ersten Hieb Schluss)
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        player.doTick();
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
        Nest.challenge(root, player);
        MagpieEntity magpie = Nest.magpie(root);
        boolean[] swarmed = {false};
        boolean[] struck = {false};
        for (int t = 2; t < 900; t += 2) {
            helper.runAfterDelay(t, () -> {
                struck[0] |= player.getHealth() < player.getMaxHealth();
                if (Nest.mode(root).startsWith("DUEL")) {
                    swarmed[0] |= magpie.duel().hidden();
                    helper.assertTrue(player.isAlive(), "Sie hat ihn getötet");

                    if (!swarmed[0]) {
                        player.setHealth(player.getMaxHealth());                              // (bis er den Schwarm gesehen hat)
                    }
                    helper.assertTrue(magpie.duel().hidden() || Math.abs(magpie.getY() - middle.y) < 3.0, "Sie ist durch den Boden gefallen: " + magpie.position());
                    player.doTick();
                }
            });
        }
        ModGameTests.await(helper, () -> Nest.mode(root).startsWith("CALM"), 1000, () -> "Der Zweikampf endet nicht: " + Nest.mode(root) + " " + magpie.duel().doing() + " " + player.getHealth(), () -> {
            helper.assertTrue(struck[0] && swarmed[0], "Sie trifft nicht (" + struck[0] + ") oder wird nicht zum Schwarm (" + swarmed[0] + ")");
            helper.assertTrue(player.isAlive() && player.getHealth() <= 5.5f, "Der Zweikampf war zu früh aus: " + player.getHealth());
            // noch einmal, und diesmal gewinnt er; auch nach einem gewöhnlichen Treffer bleibt es ein Kampf zu zweit, und die Zuschauer gehen leer aus
            player.setHealth(player.getMaxHealth());
            Nest.challenge(root, player);
            magpie.damageCooldownTime = 0;
            magpie.hurtServer(level, level.damageSources().playerAttack(player), 5.0f);
            ThiefEntity watches = Nest.crew(root).getFirst();
            watches.hurtServer(level, level.damageSources().playerAttack(player), 5.0f);
            helper.assertTrue(Nest.mode(root).startsWith("DUEL") && watches.getHealth() == watches.getMaxHealth(), "Aus dem Zweikampf wurde eine Schlägerei: " + Nest.mode(root));
            magpie.damageCooldownTime = 0;
            magpie.hurtServer(level, level.damageSources().playerAttack(player), 5000.0f);
            helper.assertTrue(magpie.isAlive() && Nest.mode(root).startsWith("BEATEN") && magpie.stayed().equals("kniet"), "Sie kniet nicht: " + Nest.mode(root));
            magpie.answered(player, 1);
            helper.assertTrue(Guild.of(server, player.getUUID()).state() == Guild.GONE && MagpieTestAccess.next(server, player.getUUID()) >= PlayerRealms.day(server) + 30, "Sie sind nicht vertrieben");
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(Nest.crew(root).isEmpty() && magpie.isRemoved(), "Es ist noch jemand da");
                finish(helper, root, player);
            });
        });
    }

    /** Ein Auftrag nach dem anderen: Gerüchte, Vorräte, Schatzkammer – und wer erwischt wird, kostet Wohlwollen. */
    private static void jobs(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        MagpieTestAccess.reset(server);
        ServerPlayer player = player(helper, 24);
        UUID id = player.getUUID();
        MagpieTestAccess.state(server, id, Guild.PACT, null);
        helper.assertTrue(MagpieTestAccess.call(player), "Niemand kommt");
        ThiefEntity contact = Contacts.contact(id);
        ModGameTests.await(helper, () -> contact.distanceTo(player) < 3.4f, 200, () -> "Er kommt nicht heran: " + contact.distanceTo(player), () -> {
            long today = PlayerRealms.day(server);
            Realm realm = Realm.lesser(6, -7, 31L);
            Successions.reset(level);
            Hold.set(level, realm, 62, Hold.Cause.TAXES);
            // noch nicht fertig: Da hilft kein Fragen
            MagpieTestAccess.job(server, id, "rumours", realm.id(), today + 1, true, 0);
            MagpieTestAccess.talk(player, contact);
            helper.assertTrue(Guild.of(server, id).job() != null && Hold.of(level, realm) == 62, "Das Ergebnis kam zu früh");
            MagpieTestAccess.job(server, id, "rumours", realm.id(), today, true, 0);
            MagpieTestAccess.talk(player, contact);
            helper.assertTrue(Guild.of(server, id).job() == null && Hold.of(level, realm) <= 47 && Hold.trouble(level, realm) == Hold.Cause.RUMOURS, "Die Gerüchte wirken nicht: " + Hold.of(level, realm));
            MagpieTestAccess.job(server, id, "spoil", realm.id(), today, true, 0);
            MagpieTestAccess.talk(player, contact);
            helper.assertTrue(MagpieTestAccess.gates(server, id).contains(realm.id()) && Contacts.spoiled(level, id, realm) && !Contacts.spoiled(level, id, realm), "Die Vorräte sind nicht (genau einmal) verdorben");
            int purse = Coins.total(player);
            MagpieTestAccess.job(server, id, "steal", realm.id(), today, true, 77);
            MagpieTestAccess.talk(player, contact);
            helper.assertValueEqual(Coins.total(player) - purse, 77, "sein Anteil");
            Goodwill.set(level, realm, id, 20);
            MagpieTestAccess.job(server, id, "steal", realm.id(), today, false, 77);
            MagpieTestAccess.talk(player, contact);
            helper.assertTrue(Coins.total(player) - purse == 77 && Goodwill.of(level, realm, id) < 20, "Erwischt, und niemand ist böse");
            MagpieTestAccess.job(server, id, "scout", realm.id(), today, true, 0);
            MagpieTestAccess.talk(player, contact);
            helper.assertTrue(Guild.of(server, id).job() == null, "Der Bericht fehlt");
            Goodwill.set(level, realm, id, 0);
            Successions.reset(level);
            MagpieTestAccess.reset(server);
            helper.assertTrue(contact.isRemoved(), "Er ist noch da");
            TownGameTests.leave(helper, player);
            helper.succeed();
        });
    }
}
