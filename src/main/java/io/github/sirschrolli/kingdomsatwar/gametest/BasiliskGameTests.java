package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.Basilisk;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.BasiliskEyeItem;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneGaze;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneStatue;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.BasiliskWell;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Der Basilisk (3.4.0): Sein Blick versteinert, wer ihm in die Augen sieht, binnen eines Blicks ganz (und der steht dann still, schlägt
 * nicht zu und nimmt weniger Schaden); ein erhobener Schild wirft den Blick zurück, bis er selbst zu Stein wird (spröde, reglos – dann
 * springt der Stein wieder auf). Der Stein bröckelt nach dem Blick von selbst. Das Basiliskenauge lässt Feinde vor sich zu Stein werden
 * und nutzt sich ab. Ein Steinbild steht fest, nimmt keinen Schaden außer dem Schlag eines Spielers und zerfällt dann zu Schutt. Der
 * Brunnen entsteht mit dem Basilisken, sieben Steinbildern, dem Hort, dem Becken unter dem Schacht, der Leiter bis ins Wasser und dem
 * Schild.
 */
final class BasiliskGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GAZE =
            ModGameTests.TEST_FUNCTIONS.register("basilisk_gaze", () -> BasiliskGameTests::gaze);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MIRROR =
            ModGameTests.TEST_FUNCTIONS.register("basilisk_mirror", () -> BasiliskGameTests::mirror);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STONE =
            ModGameTests.TEST_FUNCTIONS.register("basilisk_stone", () -> BasiliskGameTests::stone);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FADE =
            ModGameTests.TEST_FUNCTIONS.register("basilisk_fade", () -> BasiliskGameTests::fade);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EYE =
            ModGameTests.TEST_FUNCTIONS.register("basilisk_eye", () -> BasiliskGameTests::eye);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STATUE =
            ModGameTests.TEST_FUNCTIONS.register("basilisk_statue", () -> BasiliskGameTests::statue);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WELL =
            ModGameTests.TEST_FUNCTIONS.register("basilisk_well", () -> BasiliskGameTests::well);

    private BasiliskGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(GAZE, MIRROR, STONE, FADE, EYE, STATUE, WELL)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Testspieler im Überlebensmodus (der Testspieler von Minecraft ist immer im Kreativmodus – dem kann der Blick nichts). */
    private static ServerPlayer player(GameTestHelper helper, Vec3 at, float yaw) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-basilisk", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);     // (sonst nutzen sich Schild und Auge nicht ab)
        move(player, at, yaw);
        return player;
    }

    private static void move(ServerPlayer player, Vec3 at, float yaw) {
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), yaw, 0.0f, true);
        player.setYHeadRot(yaw);
        player.level().getChunkSource().move(player);
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    /** Ein Wüstenzombie der Mod ohne eigene Gedanken (die Zombies von Minecraft ersetzt die Mod beim Erscheinen). */
    private static Mob husk(GameTestHelper helper, BlockPos rel) {
        return helper.spawnWithNoFreeWill(ModEntities.HUSK.get(), rel);
    }

    /** Ein Basilisk bei {@code rel} (Blick nach {@code yaw}), ohne eigene Gedanken (die Tests lösen seinen Blick selbst aus). */
    private static Basilisk basilisk(GameTestHelper helper, BlockPos rel, float yaw) {
        Basilisk basilisk = Legends.BASILISK.get().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        BlockPos at = helper.absolutePos(rel);
        basilisk.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0f);
        basilisk.setYHeadRot(yaw);
        basilisk.setYBodyRot(yaw);
        helper.getLevel().addFreshEntity(basilisk);
        return basilisk;
    }

    // =====================================================================================
    // Der Blick
    // =====================================================================================

    /** Wer ihm in die Augen sieht, ist nach einem Blick ganz zu Stein; er selbst rührt sich beim Blick nicht von der Stelle. */
    private static void gaze(GameTestHelper helper) {
        Basilisk basilisk = basilisk(helper, new BlockPos(2, 1, 2), 0.0f);
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(2.5, 1, 8.5)), 180.0f);
        Vec3[] start = new Vec3[2];
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            basilisk.setTarget(player);
            basilisk.rear();
            start[0] = basilisk.position();
            helper.assertTrue(basilisk.phase() == Basilisk.REARING, "Der Basilisk richtet sich nicht auf");
        }).thenIdle(Basilisk.REAR_TICKS + 15).thenExecute(() -> {
            start[1] = basilisk.position();
            helper.assertTrue(basilisk.phase() == Basilisk.STARING, "Der Basilisk starrt nicht: Phase " + basilisk.phase());
            Vec3 to = player.getEyePosition().subtract(basilisk.eyes());
            helper.assertTrue(StoneGaze.stone(player) > 0 || StoneGaze.petrified(player), "Kein Stein auf dem Spieler im Blick (Abstand "
                    + String.format("%.2f", to.length()) + ", Blickwinkel " + String.format("%.2f", to.normalize().dot(basilisk.getViewVector(1.0f)))
                    + ", Sicht " + basilisk.hasLineOfSight(player) + ", gefeit " + StoneGaze.immune(player) + ", Ziel " + (basilisk.getTarget() == player)
                    + ", gefunden " + helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                            basilisk.getBoundingBox().inflate(Basilisk.RANGE), e -> e == player).size() + ")");
            helper.assertTrue(player.hasEffect(ModEffects.PETRIFYING) || StoneGaze.petrified(player), "Keine Versteinerung im Blick");
        }).thenIdle(Basilisk.STARE_TICKS - 20).thenExecute(() -> {
            // (der Blick dauert noch an)
            helper.assertTrue(StoneGaze.petrified(player), "Wer ihm in die Augen sah, ist nach einem Blick nicht zu Stein (Stein "
                    + StoneGaze.stone(player) + ")");
            helper.assertTrue(basilisk.phase() == Basilisk.STARING && basilisk.position().distanceTo(start[1]) < 0.2
                            && basilisk.position().multiply(1, 0, 1).distanceTo(start[0].multiply(1, 0, 1)) < 0.3,
                    "Der Basilisk wandert beim Blick umher: Phase " + basilisk.phase() + ", " + start[0] + " → " + start[1] + " → "
                            + basilisk.position());
            helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0E-4, "Als Stein kann der Spieler noch gehen");
            basilisk.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Der erhobene Schild wirft den Blick zurück: er wird zu Stein, der Spieler nicht; danach springt sein Stein wieder auf. */
    private static void mirror(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Basilisk basilisk = basilisk(helper, new BlockPos(2, 1, 2), 0.0f);
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(2.5, 1, 8.5)), 180.0f);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 8 && !player.isBlocking(); i++) {
            player.doTick();                                // (die Verbindung des Testspielers tickt ihn sonst nicht)
        }
        move(player, helper.absoluteVec(new Vec3(2.5, 1, 8.5)), 180.0f);
        helper.assertTrue(player.isBlocking(), "Der Spieler hält den Schild nicht");
        float[] health = new float[1];
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            basilisk.setTarget(player);
            basilisk.rear();
        }).thenIdle(Basilisk.REAR_TICKS + Basilisk.MIRROR_TICKS + 8).thenExecute(() -> {
            helper.assertTrue(basilisk.isStone(), "Der zurückgeworfene Blick versteinert ihn nicht: Phase " + basilisk.phase());
            helper.assertTrue(StoneGaze.stone(player) == 0 && !StoneGaze.petrified(player), "Hinter dem Schild wird der Spieler zu Stein");
            helper.assertTrue(player.getOffhandItem().getDamageValue() > 0, "Der Blick nagt nicht am Schild");
            AdvancementHolder mirror = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/basilisk_mirror"));
            helper.assertTrue(mirror != null && player.getAdvancements().getOrStartProgress(mirror).isDone(),
                    "Kein Erfolg „Spieglein, Spieglein“");
            // als Stein ist er spröde: ein Treffer nimmt ihm mehr als ohne Rüstung (ein Drittel mehr, die Rüstung frisst etwas)
            health[0] = basilisk.getHealth();
            basilisk.hurtServer(level, level.damageSources().generic(), 9.0f);
            helper.assertTrue(health[0] - basilisk.getHealth() > 9.0f, "Als Stein ist er nicht spröde: " + (health[0] - basilisk.getHealth()));
        }).thenIdle(Basilisk.STONE_TICKS + 5).thenExecute(() -> {
            helper.assertTrue(basilisk.phase() == Basilisk.CALM, "Sein Stein springt nicht wieder auf: Phase " + basilisk.phase());
            basilisk.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Wer ganz zu Stein ist, steht still, schlägt nicht zu und nimmt ein Viertel weniger Schaden; danach ist er wieder frei. */
    private static void stone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(2.5, 1, 2.5)), 0.0f);
        Mob zombie = husk(helper, new BlockPos(2, 1, 4));
        StoneGaze.petrify(level, player, StoneGaze.PLAYER_TICKS);
        helper.assertTrue(StoneGaze.petrified(player), "Der Spieler wird nicht zu Stein");
        helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0E-4 && player.getAttributeValue(Attributes.JUMP_STRENGTH) < 1.0E-4,
                "Als Stein kann er noch gehen oder springen");
        float zombieHealth = zombie.getHealth();
        player.attack(zombie);
        helper.assertTrue(zombie.getHealth() >= zombieHealth, "Als Stein schlägt er noch zu");
        float before = player.getHealth();
        player.hurtServer(level, level.damageSources().generic(), 8.0f);
        float lost = before - player.getHealth();
        helper.assertTrue(Math.abs(lost - 8.0f * (1.0f - StoneGaze.SHELL)) < 0.01f, "Der Stein hält kein Viertel ab: " + lost);
        player.removeEffect(ModEffects.PETRIFIED);
        helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05, "Nach dem Stein kann er nicht wieder gehen");
        zombie.discard();
        leave(player);
        helper.succeed();
    }

    /** Der Stein bröckelt nach dem Blick von selbst; die Versteinerung folgt seiner Stufe. Ein Wesen ganz zu Stein denkt nicht mehr. */
    private static void fade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Mob zombie = husk(helper, new BlockPos(3, 1, 3));
        StoneGaze.gaze(level, zombie, 60);
        helper.assertTrue(StoneGaze.stone(zombie) == 60, "Der Blick legt keinen Stein auf: " + StoneGaze.stone(zombie));
        MobEffectInstance stage = zombie.getEffect(ModEffects.PETRIFYING);
        helper.assertTrue(stage != null && stage.getAmplifier() == 1, "Bei 60 Stein keine Versteinerung II");
        helper.startSequence().thenIdle(StoneGaze.FADE_DELAY + 40).thenExecute(() -> {
            int left = StoneGaze.stone(zombie);
            helper.assertTrue(left < 60 && left > 30, "Der Stein bröckelt nicht wie er soll: " + left);
            zombie.setNoAi(false);
            StoneGaze.gaze(level, zombie, StoneGaze.FULL);
            helper.assertTrue(StoneGaze.petrified(zombie) && zombie.isNoAi(), "Ganz zu Stein denkt das Wesen weiter");
            helper.assertTrue(zombie.hasData(ModAttachments.STONE_FROZEN), "Kein Merkzeichen für den Stein");
            zombie.removeEffect(ModEffects.PETRIFIED);
            helper.assertTrue(!zombie.isNoAi() && !zombie.hasData(ModAttachments.STONE_FROZEN), "Nach dem Stein denkt es nicht wieder");
            zombie.discard();
        }).thenSucceed();
    }

    /** Das Auge lässt die Feinde vor sich zu Stein werden (nicht die hinter einem), nutzt sich ab und ruht danach. */
    private static void eye(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(4.5, 1, 1.5)), 0.0f);
        Mob front = husk(helper, new BlockPos(4, 1, 6));
        Mob behind = husk(helper, new BlockPos(4, 1, 0));
        ItemStack eye = new ItemStack(Legends.BASILISK_EYE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, eye);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            move(player, helper.absoluteVec(new Vec3(4.5, 1, 1.5)), 0.0f);
            // (die Wüstenzombies stehen ohne eigene Gedanken; der vordere bekommt sie zurück, damit der Stein sie ihm nimmt)
            front.setNoAi(false);
            eye.use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(StoneGaze.petrified(front), "Der Zombie vor dem Auge wird nicht zu Stein");
            helper.assertTrue(!StoneGaze.petrified(behind), "Auch der Zombie hinter dem Spieler wird zu Stein");
            ItemStack held = player.getMainHandItem();
            helper.assertTrue(held.is(Legends.BASILISK_EYE.get()) && held.getDamageValue() == 1, "Das Auge nutzt sich nicht ab");
            helper.assertTrue(held.getMaxDamage() == BasiliskEyeItem.USES, "Das Auge blickt nicht dreimal");
            helper.assertTrue(player.getCooldowns().isOnCooldown(held), "Das Auge ruht danach nicht");
            front.discard();
            behind.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Ein Steinbild steht fest, nimmt keinen Schaden außer dem Schlag eines Spielers und zerfällt dann zu Schutt. */
    private static void statue(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StoneStatue statue = Legends.STONE_STATUE.get().create(level, EntitySpawnReason.COMMAND);
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        statue.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        statue.setup(StoneStatue.HIDING, 2, 90.0f);
        level.addFreshEntity(statue);
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(3.5, 1, 5.5)), 180.0f);
        helper.assertTrue(statue.statuePose() == StoneStatue.HIDING && statue.look() == 2, "Das Steinbild merkt sich Haltung oder Gestalt nicht");
        helper.assertTrue(!statue.isPushable() && statue.canBeCollidedWith(player) && statue.isNoAi(), "Das Steinbild steht nicht fest");
        helper.assertTrue(!statue.hurtServer(level, level.damageSources().generic(), 50.0f) && statue.isAlive(), "Das Steinbild nimmt Schaden");
        helper.assertTrue(!statue.addEffect(new MobEffectInstance(ModEffects.PETRIFIED, 40)), "Auf das Steinbild wirkt ein Zustand");
        statue.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            helper.assertTrue(statue.isRemoved(), "Der Schlag lässt das Steinbild nicht zerfallen");
            List<ItemEntity> rubble = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2.0),
                    e -> e.getItem().is(Items.COBBLESTONE));
            helper.assertTrue(!rubble.isEmpty(), "Kein Schutt vom Steinbild");
            rubble.forEach(Entity::discard);
            leave(player);
        }).thenSucceed();
    }

    // =====================================================================================
    // Der Brunnen
    // =====================================================================================

    private static void well(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(81_000, 120, 81_000);
        List<long[]> forced = new ArrayList<>();
        for (int cx = (o.getX() - 24) >> 4; cx <= (o.getX() + 24) >> 4; cx++) {
            for (int cz = (o.getZ() - 24) >> 4; cz <= (o.getZ() + 28) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
                level.getChunk(cx, cz);
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -22; dx <= 22; dx++) {
            for (int dz = -22; dz <= 26; dz++) {
                for (int dy = -24; dy <= 14; dy++) {
                    pos.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : dy > -4 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2 | 16);
                }
            }
        }
        SitePiece piece = BasiliskWell.piece(o, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(o), o);
        BoundingBox area = BasiliskWell.area(piece);
        // (die Wesen eben geladener Chunks zeigen sich erst nach einer Weile)
        helper.runAfterDelay(40, () -> {
            List<String> problems = new ArrayList<>();
            List<Basilisk> basilisks = level.getEntitiesOfClass(Basilisk.class, AABB.of(area).inflate(4.0), Entity::isAlive);
            List<StoneStatue> statues = level.getEntitiesOfClass(StoneStatue.class, AABB.of(area).inflate(4.0), Entity::isAlive);
            if (basilisks.size() != 1) {
                problems.add(basilisks.size() + " Basilisken");
            } else if (basilisks.getFirst().getY() > o.getY() + BasiliskWell.CEILING) {
                problems.add("der Basilisk ist nicht unten in der Zisterne");
            }
            long below = statues.stream().filter(s -> s.getY() < o.getY() + BasiliskWell.CEILING).count();
            if (statues.size() != 7 || below != 5) {
                problems.add(statues.size() + " Steinbilder (" + below + " unten)");
            }
            int hoard = 0;
            for (BlockPos p : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                BlockEntity be = level.getBlockEntity(p);
                if (be instanceof RandomizableContainerBlockEntity c && ModLootTables.SITE_BASILISK_HOARD.equals(c.getLootTable())) {
                    hoard++;
                }
                if (be instanceof SignBlockEntity sign && !(sign.getText(SignTextSlot.FRONT).getMessages(false).get(0).getContents()
                        instanceof TranslatableContents t && t.getKey().equals("sign.kingdomsatwar.basilisk_well.1"))) {
                    problems.add("ein Schild ohne Warnung");
                }
            }
            if (hoard != 1) {
                problems.add(hoard + " Horte");
            }
            if (!level.getFluidState(o.offset(0, BasiliskWell.FLOOR, 0)).isSource()
                    || !level.getFluidState(o.offset(0, BasiliskWell.FLOOR - 1, 0)).isSource()) {
                problems.add("kein Wasser im Becken unter dem Schacht");
            }
            for (int y = BasiliskWell.FLOOR - 1; y <= 0; y++) {
                if (!(level.getBlockState(o.offset(0, y, -1)).getBlock() instanceof LadderBlock)) {
                    problems.add("die Leiter fehlt bei y = " + y);
                    break;
                }
            }
            for (int y = BasiliskWell.CEILING; y <= -1; y++) {
                if (!level.getBlockState(o.offset(0, y, 0)).isAir()) {
                    problems.add("der Schacht ist bei y = " + y + " zu");
                    break;
                }
            }
            basilisks.forEach(Entity::discard);
            statues.forEach(Entity::discard);
            for (long[] c : forced) {
                level.setChunkForced((int) c[0], (int) c[1], false);
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }
}
