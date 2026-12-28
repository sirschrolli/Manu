package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.CavePace;
import io.github.sirschrolli.kingdomsatwar.entity.creature.Taming;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.Kobold;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.MimicLairs;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.HouseCat;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1, Wesen: Der Kobold rennt immer davon; er und die Mimik begegnen einem unter Tage öfter; Zähmen ist schwerer. */
final class Fix11WesenGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KOBOLD_RUN =
            ModGameTests.TEST_FUNCTIONS.register("fix11_kobold_run", () -> Fix11WesenGameTests::koboldRun);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KOBOLD_TUNNEL =
            ModGameTests.TEST_FUNCTIONS.register("fix11_kobold_tunnel", () -> Fix11WesenGameTests::koboldTunnel);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KOBOLD_EMERGES =
            ModGameTests.TEST_FUNCTIONS.register("fix11_kobold_emerges", () -> Fix11WesenGameTests::koboldEmerges);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAVE_PACE =
            ModGameTests.TEST_FUNCTIONS.register("fix11_cave_pace", () -> Fix11WesenGameTests::cavePace);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MIMIC_LURKS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_mimic_lurks", () -> Fix11WesenGameTests::mimicLurks);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAMING_ODDS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_taming_odds", () -> Fix11WesenGameTests::tamingOdds);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAMING_CAT =
            ModGameTests.TEST_FUNCTIONS.register("fix11_taming_cat", () -> Fix11WesenGameTests::tamingCat);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAMING_HORSE =
            ModGameTests.TEST_FUNCTIONS.register("fix11_taming_horse", () -> Fix11WesenGameTests::tamingHorse);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAMING_NAUTILUS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_taming_nautilus", () -> Fix11WesenGameTests::tamingNautilus);

    private Fix11WesenGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(KOBOLD_RUN, KOBOLD_TUNNEL, KOBOLD_EMERGES, CAVE_PACE, MIMIC_LURKS, TAMING_ODDS, TAMING_CAT, TAMING_HORSE, TAMING_NAUTILUS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    // (viel Zeit: Im großen Lauf rechnet das Licht der Gänge den Ticks hinterher; wer fertig ist, wartet nicht)
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 6000, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at, float yaw) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), yaw, 0.0f, true);
        player.setHealth(player.getMaxHealth());
        player.getInventory().clearContent();
        player.level().getChunkSource().move(player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    /** Steinboden mit einer Mauer ringsum (zwei Blöcke hoch): Niemand läuft davon. */
    private static void yard(GameTestHelper helper) {
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                if (x == 0 || z == 0 || x == 8 || z == 8) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                    helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
                }
            }
        }
    }

    // =====================================================================================
    // Der Kobold
    // =====================================================================================

    /**
     * Er rennt davon, auch wenn ihn niemand ansieht, schleicht nicht und bleibt nicht stehen: In zehn Sekunden mit einem Spieler im selben
     * engen Hof ist er immer wieder unterwegs – und zuerst einmal fort von ihm. (Bis 1.0 kam er näher, sobald man wegschaute.)
     */
    private static void koboldRun(GameTestHelper helper) {
        yard(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "test-kobold-run", helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 135.0f);     // er schaut in die Ecke
        player.getInventory().setItem(0, new ItemStack(Items.TORCH, 16));
        Kobold kobold = Legends.KOBOLD.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 1, 3.5));
        kobold.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(kobold);
        int[] seen = new int[3];        // Ticks, davon in Bewegung, davon geduckt
        double[] last = {at.x, at.z, 0.0};
        helper.onEachTick(() -> {
            if (kobold.isRemoved()) {
                return;
            }
            seen[0]++;
            double step = Math.hypot(kobold.getX() - last[0], kobold.getZ() - last[1]);
            seen[1] += step > 0.04 ? 1 : 0;
            seen[2] += kobold.isProwling() ? 1 : 0;
            last[0] = kobold.getX();
            last[1] = kobold.getZ();
            last[2] = Math.max(last[2], kobold.distanceTo(player));
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(last[2] > 5.5, "er rennt nicht fort (weiteste Entfernung " + last[2] + ")"))
                .thenWaitUntil(() -> helper.assertTrue(seen[0] >= 200, "zehn Sekunden sind noch nicht um"))
                .thenExecute(() -> {
                    helper.assertTrue(seen[1] > seen[0] * 0.4,"er bleibt stehen, obwohl jemand da ist (" + seen[1] + " von " + seen[0] + " Ticks in Bewegung)");
                    helper.assertTrue(seen[2] == 0, "er schleicht noch (" + seen[2] + " Ticks)");
                    kobold.discard();
                    leave(player);
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Zähmen
    // =====================================================================================

    /** Im Mittel braucht es dreimal so viele Versuche (wo es schon selten war, zweimal), nie mehr als das Doppelte des Mittels. */
    private static void tamingOdds(GameTestHelper helper) {
        RandomSource random = RandomSource.create(7L);
        for (int odds : new int[] {3, 4, 5, 6, 10}) {
            int mean = Taming.mean(odds);
            helper.assertTrue(mean == (odds <= 4 ? 3 : 2) * odds, "falsches Mittel bei 1 zu " + odds + ": " + mean);
            long sum = 0;
            int most = 0;
            int rounds = 20_000;
            for (int i = 0; i < rounds; i++) {
                int attempt = 1;
                while (random.nextDouble() >= Taming.chance(attempt, odds)) {
                    attempt++;
                }
                sum += attempt;
                most = Math.max(most, attempt);
            }
            double average = (double) sum / rounds;
            helper.assertTrue(Math.abs(average - mean) < mean * 0.12, "bei 1 zu " + odds + " im Mittel " + average + " Versuche statt " + mean);
            helper.assertTrue(most <= 2 * mean, "bei 1 zu " + odds + " einmal " + most + " Versuche, höchstens " + 2 * mean + " dürften es sein");
        }
        helper.succeed();
    }

    /**
     * Katzen (sie würfeln in Minecrafts Klasse): Der erste Fisch zähmt fast nie, spätestens der achtzehnte immer, jeder wird gefressen, und die
     * Zahl der Versuche übersteht das Speichern. (Bis 1.0 war jede dritte Katze nach dem ersten Fisch zahm.)
     */
    private static void tamingCat(GameTestHelper helper) {
        yard(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "test-taming-cat", helper.absoluteVec(new Vec3(4.5, 1, 1.5)), 0.0f);
        int early = 0;
        HouseCat cat = null;
        for (int i = 0; i < 12; i++) {
            HouseCat next = helper.spawnWithNoFreeWill(ModEntities.CAT.get(), new BlockPos(1 + i % 6, 1, 4 + i / 6));
            next.setAge(0);
            offer(player, next, Items.COD);
            early += next.isTame() ? 1 : 0;
            cat = next.isTame() ? cat : next;
        }
        helper.assertTrue(early <= 2 && cat != null, early + " von 12 Katzen sind schon nach dem ersten Fisch zahm");
        for (int i = 1; i < 5 && !cat.isTame(); i++) {
            offer(player, cat, Items.COD);
        }
        if (!cat.isTame()) {
            helper.assertTrue(Taming.attempts(cat) == 5, "nach fünf Fischen sind " + Taming.attempts(cat) + " Versuche gemerkt");
            var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
            cat.saveWithoutId(out);
            HouseCat loaded = ModEntities.CAT.get().create(level, EntitySpawnReason.LOAD);
            loaded.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(),
                    out.buildResult()));
            helper.assertTrue(Taming.attempts(loaded) == 5, "gespeichert und geladen weiß sie nur noch von " + Taming.attempts(loaded));
        }
        int fish = Math.max(1, Taming.attempts(cat));
        while (!cat.isTame() && fish < 40) {
            helper.assertTrue(offer(player, cat, Items.COD), "sie frisst den Fisch nicht");
            fish++;
        }
        helper.assertTrue(cat.isTame() && cat.isOwnedBy(player) && fish <= 18, "nach " + fish + " Fischen " + (cat.isTame() ? "erst zahm" : "noch wild"));
        helper.assertTrue(cat.isOrderedToSit(), "gezähmt setzt sie sich nicht");
        leave(player);
        helper.succeed();
    }

    /** Hält ihm eines davon hin (auf dem Weg über das Ereignis, wie im Spiel). Gibt zurück, ob es gefressen wurde. */
    private static boolean offer(ServerPlayer player, net.minecraft.world.entity.Entity animal, net.minecraft.world.item.Item food) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food, 8));
        player.interactOn(animal, InteractionHand.MAIN_HAND, animal.position());
        return player.getMainHandItem().getCount() == 7;
    }

    /** Ein Pferd ist erst beim siebten Mal zahm, wenn es seinen Reiter hinnehmen will; Papagei und Sternenrochen fressen und merken es sich. */
    private static void tamingHorse(GameTestHelper helper) {
        yard(helper);
        ServerPlayer player = player(helper, "test-taming-horse", helper.absoluteVec(new Vec3(4.5, 1, 1.5)), 0.0f);
        var horse = helper.spawnWithNoFreeWill(ModEntities.FARM_HORSE.get(), new BlockPos(4, 1, 5));
        int rides = 1;
        while (EventHooks.onAnimalTame(horse, player) && rides < 30) {
            rides++;
        }
        helper.assertTrue(rides == Taming.RIDES, "das Pferd nimmt seinen Reiter beim " + rides + ". Mal an statt beim " + Taming.RIDES + ".");
        helper.assertTrue(Taming.attempts(horse) == 0, "zahm zählt es weiter");
        var parrot = helper.spawnWithNoFreeWill(ModEntities.PARROT.get(), new BlockPos(6, 1, 5));
        helper.assertTrue(offer(player, parrot, Items.WHEAT_SEEDS), "der Papagei frisst die Körner nicht");
        helper.assertTrue(parrot.isTame() || Taming.attempts(parrot) == 1, "der Papagei merkt sich den Versuch nicht");
        // der Sternenrochen ist in Minecraft kein Tier, zu zähmen ist er trotzdem
        var ray = helper.spawnWithNoFreeWill(ModEntities.STAR_RAY.get(), new BlockPos(2, 2, 5));
        var bloom = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_BLOOM.asItem();
        helper.assertTrue(offer(player, ray, bloom), "der Sternenrochen frisst die Leerenblüte nicht");
        helper.assertTrue(ray.isTamed() || Taming.attempts(ray) == 1, "der Sternenrochen merkt sich den Versuch nicht");
        int blooms = 1;
        while (!ray.isTamed() && blooms < 40) {
            offer(player, ray, bloom);
            blooms++;
        }
        helper.assertTrue(ray.isTamed() && blooms <= 18, "der Sternenrochen ist nach " + blooms + " Leerenblüten " + (ray.isTamed() ? "erst zahm" : "noch wild"));
        leave(player);
        helper.succeed();
    }

    /** Den Nautilus aus dem Eimer füttern: Er frisst den Kugelfisch, der Wassereimer bleibt einem (in 1.1 war er fort), und zahm wird er wie die anderen. */
    private static void tamingNautilus(GameTestHelper helper) {
        yard(helper);
        ServerPlayer player = player(helper, "test-taming-nautilus", helper.absoluteVec(new Vec3(4.5, 1, 1.5)), 0.0f);
        var nautilus = helper.spawnWithNoFreeWill(ModEntities.NAUTILUS.get(), new BlockPos(4, 1, 5));
        nautilus.setAge(0);
        int fish = 0;
        while (!nautilus.isTame() && fish < 40) {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PUFFERFISH_BUCKET));
            player.interactOn(nautilus, InteractionHand.MAIN_HAND, nautilus.position());
            fish++;
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "nach dem " + fish + ". Kugelfisch hält er " + player.getMainHandItem() + " statt des Wassereimers");
        }
        helper.assertTrue(nautilus.isTame() && fish <= 18, "der Nautilus ist nach " + fish + " Kugelfischen " + (nautilus.isTame() ? "erst zahm" : "noch wild"));
        var second = helper.spawnWithNoFreeWill(ModEntities.NAUTILUS.get(), new BlockPos(6, 1, 5));
        second.setAge(0);
        helper.assertTrue(offer(player, second, Items.PUFFERFISH), "den Kugelfisch ohne Eimer frisst er nicht");
        leave(player);
        helper.succeed();
    }

    // =====================================================================================
    // Wie oft sie einem begegnen
    // =====================================================================================

    /** So viele Minuten liegen im Mittel zwischen zwei Begegnungen, wenn man immerzu unterwegs ist (200 Stunden gerechnet). */
    private static double minutesBetween(CavePace pace) {
        RandomSource random = RandomSource.create(11L);
        int met = 0;
        int seconds = 200 * 3600;
        for (int i = 0; i < seconds; i++) {
            if (pace.second(true, new Vec3(i, 0.0, 0.0), random)) {
                pace.met();
                met++;
            }
        }
        return seconds / 60.0 / met;
    }

    /** Unter Tage taucht gut alle vier Minuten ein Kobold auf, alle acht steht eine Mimik da; wer stehen bleibt oder oben ist, hat Ruhe. */
    private static void cavePace(GameTestHelper helper) {
        double kobold = minutesBetween(KoboldBurrows.pace());
        helper.assertTrue(kobold > 3.0 && kobold < 5.0, "ein Kobold alle " + kobold + " Minuten statt alle vier");
        double mimic = minutesBetween(MimicLairs.pace());
        helper.assertTrue(mimic > 6.5 && mimic < 10.0, "eine Mimik alle " + mimic + " Minuten statt alle acht");
        RandomSource random = RandomSource.create(5L);
        CavePace still = KoboldBurrows.pace();
        CavePace above = KoboldBurrows.pace();
        int met = 0;
        for (int i = 0; i < 36_000; i++) {
            met += still.second(true, Vec3.ZERO, random) ? 1 : 0;
            met += above.second(false, new Vec3(i, 0.0, 0.0), random) ? 1 : 0;
        }
        helper.assertTrue(met == 0, "auch wer stehen bleibt oder oben ist, dem begegnet etwas (" + met + " Mal)");
        helper.succeed();
    }

    /** Ein geschlossener Gang (x 1 bis 7, z 4, zwei Blöcke hoch) im Fels; der Spieler steht an seinem Anfang und schaut zur nahen Wand. */
    private static ServerPlayer corridor(GameTestHelper helper, String name) {
        for (int x = 0; x <= 8; x++) {
            for (int z = 2; z <= 6; z++) {
                for (int y = 0; y <= 4; y++) {
                    boolean corridor = x >= 1 && x <= 7 && z == 4 && (y == 1 || y == 2);
                    helper.setBlock(new BlockPos(x, y, z), corridor ? Blocks.AIR : Blocks.STONE);
                }
            }
        }
        return player(helper, name, helper.absoluteVec(new Vec3(1.5, 1, 4.5)), 90.0f);
    }

    /** Der Kobold wühlt sich hinter dem Spieler aus dem Boden, am anderen Ende des Gangs. (Bis 1.0 fand er nie einen Weg zu ihm und kam deshalb nie.) */
    private static void koboldEmerges(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = corridor(helper, "test-kobold-emerges");
        BlockPos end = helper.absolutePos(new BlockPos(7, 1, 4));
        Kobold[] kobold = {null};
        helper.startSequence()
                .thenIdle(20)
                .thenWaitUntil(() -> helper.assertTrue(level.getBrightness(LightLayer.SKY, end) == 0, "im Gang ist es noch hell"))
                .thenWaitUntil(() -> {
                    kobold[0] = kobold[0] != null ? kobold[0] : KoboldBurrows.emerge(player, 6.0);
                    helper.assertTrue(kobold[0] != null, "es taucht kein Kobold auf");
                })
                .thenExecute(() -> {
                    helper.assertTrue(kobold[0].isBurrowing() && end.equals(kobold[0].blockPosition()),
                            "er taucht nicht am Ende des Gangs auf, sondern bei " + kobold[0].blockPosition() + " statt " + end);
                    helper.assertTrue(KoboldBurrows.emerge(player, 6.0) == null, "neben dem ersten taucht gleich der zweite auf");
                    kobold[0].discard();
                    // rund ums eigene Bett ist Ruhe
                    level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);
                    helper.assertTrue(end.getY() > KoboldBurrows.DEPTH - 4 || underground(level, player), "im Gang gilt der Spieler nicht als unter Tage");
                    player.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(level.dimension(), end, 0.0f, 0.0f), true), false);
                    helper.assertFalse(underground(level, player), "auch neben dem eigenen Bett tauchen Kobolde auf");
                    leave(player);
                })
                .thenSucceed();
    }

    /** Auch im schmalen Gang rennt er gleich los. (Dort würfelt Minecraft fast nie einen Fluchtpunkt: Er blieb zwei Schritte neben einem stehen.) */
    private static void koboldTunnel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = corridor(helper, "test-kobold-tunnel");
        Kobold kobold = Legends.KOBOLD.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 1, 4.5));
        kobold.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(kobold);
        double[] farthest = {0.0};
        helper.onEachTick(() -> farthest[0] = kobold.isRemoved() ? farthest[0] : Math.max(farthest[0], kobold.distanceTo(player)));
        helper.startSequence()
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertTrue(farthest[0] > 5.0, "im schmalen Gang rennt er nicht davon (nach zweieinhalb Sekunden höchstens "
                            + farthest[0] + " Blöcke weit)");
                    kobold.discard();
                    leave(player);
                })
                .thenSucceed();
    }

    /** In einem Gang steht die Mimik als Truhe am Ende, mit dem Rücken zur Wand, wo der Spieler nicht hinsieht – und daneben keine zweite. */
    private static void mimicLurks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = corridor(helper, "test-mimic-lurks");
        BlockPos end = helper.absolutePos(new BlockPos(7, 1, 4));
        Mimic[] mimic = {null};
        helper.startSequence()
                .thenIdle(20)
                .thenWaitUntil(() -> helper.assertTrue(level.getBrightness(LightLayer.SKY, end) == 0, "im Gang ist es noch hell"))
                .thenWaitUntil(() -> {
                    mimic[0] = mimic[0] != null ? mimic[0] : MimicLairs.lurk(player, 6.0, 3, 7);
                    helper.assertTrue(mimic[0] != null, "es findet sich kein Platz für eine Mimik");
                })
                .thenExecute(() -> {
                    helper.assertTrue(mimic[0].isDisguised() && end.equals(mimic[0].blockPosition()),
                            "sie steht nicht als Truhe am Ende des Gangs, sondern bei " + mimic[0].blockPosition() + " statt " + end);
                    helper.assertTrue(Math.abs(Mth.wrapDegrees(mimic[0].getYRot() - 90.0f)) < 1.0f,
                            "sie steht nicht mit dem Rücken zur Wand (" + mimic[0].getYRot() + " Grad)");
                    helper.assertTrue(MimicLairs.lurk(player, 6.0, 3, 7) == null, "neben einer Mimik lauert gleich die nächste");
                    mimic[0].discard();
                    helper.setBlock(new BlockPos(6, 1, 4), Blocks.TORCH);
                })
                .thenWaitUntil(() -> helper.assertTrue(level.getBrightness(LightLayer.BLOCK, end) > 7, "die Fackel leuchtet nicht"))
                .thenExecute(() -> {
                    for (int i = 0; i < 20; i++) {
                        helper.assertTrue(MimicLairs.lurk(player, 6.0, 3, 7) == null, "eine Mimik taucht mitten im Hellen auf");
                    }
                    leave(player);
                })
                .thenSucceed();
    }

    /** Gilt {@code player} als unter Tage? (Die Testwelt lässt keine Wesen erscheinen – für diese Frage schon.) */
    private static boolean underground(ServerLevel level, ServerPlayer player) {
        var rules = level.getGameRules();
        boolean mobs = rules.get(GameRules.SPAWN_MOBS);
        boolean monsters = rules.get(GameRules.SPAWN_MONSTERS);
        rules.set(GameRules.SPAWN_MOBS, true, level.getServer());
        rules.set(GameRules.SPAWN_MONSTERS, true, level.getServer());
        try {
            return KoboldBurrows.underground(player);
        } finally {
            rules.set(GameRules.SPAWN_MOBS, mobs, level.getServer());
            rules.set(GameRules.SPAWN_MONSTERS, monsters, level.getServer());
        }
    }
}
