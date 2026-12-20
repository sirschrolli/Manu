package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterTable;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.MasterDieEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Manuel der Dungeon Master (seit 3.2.8): mehrere Flüche je Dungeon (ohne Doppelte und ohne Widersprüche), seine Stufen vor dem Schlund
 * (was gewählt ist, gilt für den Dungeon dahinter; auf der höchsten Stufe verschwindet er), was die Stufen bewirken (Gegnerleben,
 * Erfahrung), sein Auftritt am Ende, der Kampf, sein Würfel – und dass er dort steht, wo noch keiner drin war.
 */
final class DungeonMasterGameTests {
    /** Die große Testfläche (48 x 48): Manuels der Nachbartests stehen so weit weg, dass keiner den anderen sieht. */
    private static final Identifier ARENA = KingdomsAtWar.id("test_town");
    /** Die Mitte der Testfläche (dort spielt alles). */
    private static final BlockPos MIDDLE = new BlockPos(24, 2, 24);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BANES = test("dungeon_master_banes", DungeonMasterGameTests::banes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOICE = test("dungeon_master_choice",
            DungeonMasterGameTests::choice);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAX_STAGE = test("dungeon_master_max_stage",
            DungeonMasterGameTests::maxStage);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STAGES = test("dungeon_master_stages",
            DungeonMasterGameTests::stages);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ENDGAME = test("dungeon_master_endgame",
            DungeonMasterGameTests::endgame);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DIE = test("dungeon_master_die", DungeonMasterGameTests::die);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SINGLE = test("dungeon_master_single",
            DungeonMasterGameTests::single);

    private DungeonMasterGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test : List.of(BANES, CHOICE, MAX_STAGE, STAGES, ENDGAME, DIE, SINGLE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Schlund (der unterste Block eines Tors) an dieser Stelle der Testfläche, mit festem Boden davor. */
    private static BlockPos gate(GameTestHelper helper, BlockPos local) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(local);
        clear(level, gate, 6);
        level.setBlock(gate, Dungeons.DUNGEON_GATE.get().defaultBlockState().setValue(DungeonGateBlock.AXIS, Direction.Axis.X), 3);
        return gate;
    }

    /** Ein freier Platz mit Steinboden um {@code center} (Halbmesser {@code r}, vier Blöcke hoch frei). */
    private static void clear(ServerLevel level, BlockPos center, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                level.setBlock(center.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
                for (int dy = 0; dy <= 4; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    /** Wartet (höchstens {@code max} Ticks), bis {@code ready} gilt, und tut dann {@code then} (einmal). */
    private static void waitFor(GameTestHelper helper, java.util.function.BooleanSupplier ready, int max, Runnable then) {
        int[] waited = {0};
        boolean[] fired = {false};
        helper.onEachTick(() -> {
            if (!fired[0] && (ready.getAsBoolean() || ++waited[0] >= max)) {
                fired[0] = true;
                then.run();
            }
        });
    }

    private static List<DungeonMasterEntity> manuels(ServerLevel level, BlockPos at, double range) {
        return level.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(at).inflate(range), Entity::isAlive);
    }

    // =====================================================================================
    // Mehrere Flüche je Dungeon
    // =====================================================================================

    /** Die Extra-Flüche: so viele wie verlangt, keiner doppelt, keiner, der einem anderen widerspricht; die Ids gehen hin und zurück. */
    private static void banes(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int curses = 0;
        int total = 0;
        for (long seed = 0; seed < 400; seed++) {
            for (boolean group : new boolean[] {false, true}) {
                DungeonBane main = DungeonBane.roll(seed, group);
                for (int count = 1; count <= DungeonMastery.extraBanes(DungeonMastery.MAX); count++) {
                    List<DungeonBane> extra = DungeonBane.rollExtra(seed, List.of(main), count, group);
                    if (extra.size() != count) {
                        problems.add("Samen " + seed + ": " + extra.size() + " statt " + count + " Extra-Flüche");
                        continue;
                    }
                    List<DungeonBane> all = new ArrayList<>(extra);
                    all.add(0, main);
                    Set<DungeonBane> seen = new HashSet<>(all);
                    if (seen.size() != all.size()) {
                        problems.add("Samen " + seed + ": doppelt " + all);
                    }
                    for (int i = 0; i < all.size(); i++) {
                        for (int j = i + 1; j < all.size(); j++) {
                            if (all.get(i).clashes(all.get(j))) {
                                problems.add("Samen " + seed + ": " + all.get(i) + " widerspricht " + all.get(j));
                            }
                        }
                    }
                    if (!group && extra.stream().anyMatch(DungeonBane::group)) {
                        problems.add("Samen " + seed + ": ein Fluch für Gruppen, obwohl allein gespielt wird: " + extra);
                    }
                    for (DungeonBane bane : extra) {
                        total++;
                        if (bane.curse()) {
                            curses++;
                        }
                    }
                    if (!DungeonBane.parse(DungeonBane.ids(all)).equals(all)) {
                        problems.add("Samen " + seed + ": die Ids gehen nicht hin und zurück: " + DungeonBane.ids(all));
                    }
                }
            }
        }
        // meist Flüche, manchmal ein Segen (drei von vier)
        float share = curses / (float) Math.max(1, total);
        if (share < 0.6f || share > 0.9f) {
            problems.add("Anteil der Flüche unter den Extras " + share + " (erwartet um 0,75)");
        }
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(problems.size() + " Probleme, z. B. " + problems.subList(0, Math.min(4, problems.size())));
        }
    }

    // =====================================================================================
    // Vor dem Schlund
    // =====================================================================================

    /**
     * Vor einen Schlund ohne Dungeon stellt sich Manuel (nur einer); was man bei ihm wählt, gilt für den Dungeon, der dahinter entsteht –
     * Stufe 2: zwei Extra-Flüche. Steht der Dungeon, verschwindet Manuel; vor einen Schlund mit Dungeon kommt er nicht wieder.
     */
    private static void choice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.standIn(Level.OVERWORLD);
        BlockPos gate = gate(helper, MIDDLE);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        worlds.forget(level.dimension(), gate);
        manuels(level, gate, 24.0).forEach(Entity::discard);
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Manuel-Wahl", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        Runnable cleanup = () -> {
            manuels(level, gate, 24.0).forEach(Entity::discard);
            level.setBlock(gate, Blocks.AIR.defaultBlockState(), 3);
            worlds.forget(level.dimension(), gate);
            level.getServer().getPlayerList().remove(player);
        };
        try {
            DungeonMasterTable.ensure(level, gate);
            DungeonMasterTable.ensure(level, gate);
            List<DungeonMasterEntity> found = manuels(level, gate, 16.0);
            DungeonGameTests.check(helper, cleanup, found.size() == 1, found.size() + " Manuels vor dem Schlund (erwartet: einer)");
            DungeonMasterEntity manuel = found.get(0);
            DungeonGameTests.check(helper, cleanup, manuel.mode() == DungeonMasterEntity.Mode.GATE && manuel.isInvulnerable()
                    && gate.equals(manuel.gate()), "Manuel steht nicht als unverwundbarer Spielleiter vor seinem Schlund");
            DungeonGameTests.check(helper, cleanup, manuel.position().distanceTo(Vec3.atBottomCenterOf(gate)) < 6.0,
                    "Manuel steht nicht vor dem Schlund (" + manuel.blockPosition().toShortString() + ")");
            DungeonGameTests.teleport(player, manuel.blockPosition().east(2));
            // zu weit weg: die Wahl gilt nicht
            DungeonMasterTable.choose(player, manuel.getId(), 7);
            DungeonGameTests.check(helper, cleanup, worlds.choice(level.dimension(), gate) == 0, "eine Stufe über der höchsten wurde angenommen");
            DungeonMasterTable.choose(player, manuel.getId(), 2);
            DungeonGameTests.check(helper, cleanup, worlds.choice(level.dimension(), gate) == 2,
                    "die Wahl (Stufe 2) wurde nicht gemerkt: " + worlds.choice(level.dimension(), gate));
            DungeonGameTests.check(helper, cleanup, manuel.isAlive(), "Manuel ist schon auf Stufe 2 verschwunden");
            // der Dungeon entsteht: mit der gewählten Stufe
            DungeonWorlds.Dungeon dungeon = worlds.create(level.dimension(), gate, DungeonTheme.CRYPT, 8128L, false);
            DungeonGameTests.check(helper, cleanup, dungeon.mastery() == 2 && dungeon.banes().size() == 1 + DungeonMastery.extraBanes(2),
                    "der Dungeon hat Stufe " + dungeon.mastery() + " und " + dungeon.banes().size() + " Flüche " + dungeon.banes());
            DungeonGameTests.check(helper, cleanup, worlds.choice(level.dimension(), gate) == 0, "die Wahl gilt nach dem Entstehen noch");
            for (DungeonBane bane : dungeon.banes()) {
                DungeonGameTests.check(helper, cleanup, dungeon.has(bane), "has(" + bane + ") stimmt nicht");
            }
            // Manuel geht (sein Takt prüft jede Sekunde), und kommt nicht wieder
            helper.runAfterDelay(45, () -> {
                DungeonGameTests.check(helper, cleanup, !manuel.isAlive() || manuel.isRemoved(), "Manuel steht noch vor dem Schlund, obwohl der Dungeon steht");
                DungeonMasterTable.ensure(level, gate);
                DungeonGameTests.check(helper, cleanup, manuels(level, gate, 16.0).isEmpty(), "vor einem Schlund mit Dungeon steht wieder ein Manuel");
                cleanup.run();
                helper.succeed();
            });
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
    }

    /**
     * Nur einer je Schlund: Steht ein zweiter Manuel vor demselben Schlund (wie ihn früher das Laden eines Chunks hinstellen konnte, solange
     * der erste noch nicht wieder geladen war), geht einer von beiden – und der Schlund behält seinen Spielleiter.
     */
    private static void single(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.standIn(Level.OVERWORLD);
        BlockPos gate = gate(helper, MIDDLE);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        worlds.forget(level.dimension(), gate);
        manuels(level, gate, 24.0).forEach(Entity::discard);
        Runnable cleanup = () -> {
            manuels(level, gate, 24.0).forEach(Entity::discard);
            level.setBlock(gate, Blocks.AIR.defaultBlockState(), 3);
            worlds.forget(level.dimension(), gate);
        };
        try {
            DungeonMasterTable.ensure(level, gate);
            DungeonMasterEntity twin = ModEntities.DUNGEON_MASTER.get().create(level, EntitySpawnReason.TRIGGERED);
            DungeonGameTests.check(helper, cleanup, twin != null, "kein zweiter Manuel");
            DungeonMasterTable.place(twin, DungeonMasterTable.spotBefore(level, gate).add(1.5, 0.0, 0.0), gate);
            twin.guard(level.dimension(), gate);
            level.addFreshEntity(twin);
            List<DungeonMasterEntity> two = manuels(level, gate, 16.0);
            DungeonGameTests.check(helper, cleanup, two.size() == 2, two.size() + " Manuels vor dem Schlund (erwartet zu Beginn: zwei)");
            helper.runAfterDelay(45, () -> {
                List<DungeonMasterEntity> left = manuels(level, gate, 16.0);
                DungeonGameTests.check(helper, cleanup, left.size() == 1, left.size() + " Manuels vor dem Schlund (erwartet: einer)");
                DungeonGameTests.check(helper, cleanup, left.get(0).mode() == DungeonMasterEntity.Mode.GATE && gate.equals(left.get(0).gate()),
                        "der verbliebene Manuel hütet den Schlund nicht mehr");
                cleanup.run();
                helper.succeed();
            });
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
    }

    /** Auf der höchsten Stufe verschwindet Manuel lachend – und stellt sich nicht wieder vor diesen Schlund. */
    private static void maxStage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.standIn(Level.OVERWORLD);
        BlockPos gate = gate(helper, MIDDLE);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        worlds.forget(level.dimension(), gate);
        manuels(level, gate, 24.0).forEach(Entity::discard);
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Manuel-Hoch", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        Runnable cleanup = () -> {
            manuels(level, gate, 24.0).forEach(Entity::discard);
            level.setBlock(gate, Blocks.AIR.defaultBlockState(), 3);
            worlds.forget(level.dimension(), gate);
            level.getServer().getPlayerList().remove(player);
        };
        try {
            DungeonMasterTable.ensure(level, gate);
            List<DungeonMasterEntity> found = manuels(level, gate, 16.0);
            DungeonGameTests.check(helper, cleanup, found.size() == 1, found.size() + " Manuels vor dem Schlund");
            DungeonMasterEntity manuel = found.get(0);
            DungeonGameTests.teleport(player, manuel.blockPosition().east(2));
            DungeonMasterTable.choose(player, manuel.getId(), DungeonMastery.MAX);
            DungeonGameTests.check(helper, cleanup, worlds.choice(level.dimension(), gate) == DungeonMastery.MAX, "die höchste Stufe wurde nicht gemerkt ("
                    + worlds.choice(level.dimension(), gate) + ", Dungeon dahinter: " + (worlds.byGate(level.dimension(), gate) != null) + ", Abstand "
                    + Math.sqrt(player.distanceToSqr(manuel)) + ", " + manuel.mode() + ")");
            DungeonGameTests.check(helper, cleanup, manuel.isRemoved(), "Manuel ist auf der höchsten Stufe nicht verschwunden");
            DungeonMasterTable.ensure(level, gate);
            DungeonGameTests.check(helper, cleanup, manuels(level, gate, 16.0).isEmpty(), "nach der höchsten Stufe steht wieder ein Manuel da");
            DungeonWorlds.Dungeon dungeon = worlds.create(level.dimension(), gate, DungeonTheme.FORGE, 8129L, true);
            DungeonGameTests.check(helper, cleanup, dungeon.mastery() == DungeonMastery.MAX
                    && dungeon.banes().size() == 1 + DungeonMastery.extraBanes(DungeonMastery.MAX), "der Dungeon hat Stufe " + dungeon.mastery()
                    + " und Flüche " + dungeon.banes());
            DungeonGameTests.check(helper, cleanup, dungeon.masteryState().manuel() == 0, "Manuel wartet schon, bevor der Endgegner fiel");
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Was die Stufen bewirken
    // =====================================================================================

    /**
     * Seit 1.0 Beta 6: die Gegner mit +50 %, +100 %, +200 % Leben und (Stufe 2 und 3) +25 % und +50 % Schaden, 1, 3 und 4 Extra-Würfe;
     * je Stufe mehr Erfahrung, Stufe 3 bringt doppelt so viel.
     */
    private static void stages(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Entity> spawned = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        try {
            for (int stage = 0; stage <= DungeonMastery.MAX; stage++) {
                // (nicht in die Welt gesetzt: dort würde die Mod ihn gegen einen eigenen Untoten tauschen)
                Zombie zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, EntitySpawnReason.TRIGGERED);
                if (zombie == null) {
                    throw new IllegalStateException("kein Zombie");
                }
                spawned.add(zombie);
                double base = zombie.getAttributeValue(Attributes.MAX_HEALTH);
                DungeonMastery.toughen(zombie, stage);
                DungeonMastery.toughen(zombie, stage);          // zweimal: zählt nur einmal
                double now = zombie.getAttributeValue(Attributes.MAX_HEALTH);
                double expected = base * new double[] {1.0, 1.5, 2.0, 3.0}[stage];
                if (Math.abs(now - expected) > 0.01) {
                    problems.add("Stufe " + stage + ": Leben " + now + " statt " + expected);
                }
                if (zombie.getHealth() < now - 0.01) {
                    problems.add("Stufe " + stage + ": nicht voll geheilt (" + zombie.getHealth() + "/" + now + ")");
                }
                float harder = new float[] {0.0f, 0.0f, 0.25f, 0.5f}[stage];
                if (DungeonMastery.harder(zombie) != harder || DungeonMastery.damage(stage) != harder) {
                    problems.add("Stufe " + stage + ": Schaden +" + DungeonMastery.harder(zombie) + " statt +" + harder);
                }
            }
            float last = 0.0f;
            for (int stage = 0; stage <= DungeonMastery.MAX; stage++) {
                float xp = DungeonMastery.experience(stage);
                if (xp <= last) {
                    problems.add("Stufe " + stage + " bringt nicht mehr Erfahrung als die davor (" + xp + ")");
                }
                last = xp;
            }
            if (DungeonMastery.experience(0) != 1.0f || DungeonMastery.experience(DungeonMastery.MAX) != 2.0f) {
                problems.add("Erfahrung: Stufe 0 " + DungeonMastery.experience(0) + ", Stufe 3 " + DungeonMastery.experience(DungeonMastery.MAX));
            }
            if (DungeonMastery.extraBanes(0) != 0 || DungeonMastery.extraBanes(1) != 1 || DungeonMastery.extraBanes(2) != 3
                    || DungeonMastery.extraBanes(3) != 4) {
                problems.add("Extra-Flüche: " + DungeonMastery.extraBanes(0) + "/" + DungeonMastery.extraBanes(1) + "/" + DungeonMastery.extraBanes(2)
                        + "/" + DungeonMastery.extraBanes(3));
            }
            if (DungeonMastery.blessingOdds(1) != 4 || DungeonMastery.blessingOdds(2) != 5 || DungeonMastery.blessingOdds(3) != 6) {
                problems.add("Segen: jeder " + DungeonMastery.blessingOdds(1) + "./" + DungeonMastery.blessingOdds(2) + "./"
                        + DungeonMastery.blessingOdds(3) + ".");
            }
        } finally {
            spawned.forEach(Entity::discard);
        }
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(String.join("; ", problems));
        }
    }

    // =====================================================================================
    // Am Ende des Dungeons
    // =====================================================================================

    /**
     * Auf Stufe 3: Ist der Endgegner gefallen, wartet Manuel in seiner Halle (einmal). Angesprochen beginnt der Kampf – er ist nicht
     * mehr unverwundbar, die Bossleiste zeigt sich. Besiegt lässt er seinen Würfel fallen, der Fortschritt „Natürliche Zwanzig“ ist da,
     * und er kommt nicht wieder.
     */
    private static void endgame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.standIn(Level.OVERWORLD);
        BlockPos gate = helper.absolutePos(new BlockPos(8, 2, 8));
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        DungeonWorlds.Dungeon dungeon = worlds.createAt(393, level.dimension(), gate, DungeonTheme.CRYPT, 7393L, DungeonBane.CAT_EYES);
        dungeon.setMastery(DungeonMastery.MAX, List.of(DungeonBane.THICK_FOG, DungeonBane.IRON_SKIN));
        BlockPos hall = DungeonMastery.hall(dungeon);
        if (hall == null) {
            helper.fail("der Dungeon hat keine Halle des Endgegners");
            return;
        }
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Manuel-Ende", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        int cx = hall.getX() >> 4;
        int cz = hall.getZ() >> 4;
        level.getChunk(cx, cz);
        level.setChunkForced(cx, cz, true);
        // der Kampf selbst auf der Prüffläche (die Halle liegt weit draußen, dort tickt ohne Spieler nichts)
        BlockPos arena = helper.absolutePos(MIDDLE);
        clear(level, arena, 7);
        DungeonGameTests.teleport(player, arena.east(3));
        Runnable cleanup = () -> {
            manuels(level, hall, 24.0).forEach(Entity::discard);
            manuels(level, arena, 16.0).forEach(Entity::discard);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(arena).inflate(12.0)).forEach(Entity::discard);
            level.setChunkForced(cx, cz, false);
            level.getServer().getPlayerList().remove(player);
        };
        // ---- der Auftritt in der Halle: warten, bis ihr Chunk samt Wesen geladen ist
        waitFor(helper, () -> level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(cx, cz)), 300, () -> {
            try {
                manuels(level, hall, 24.0).forEach(Entity::discard);       // (aus einem früheren Lauf)
                DungeonMastery.endgame(level, dungeon, List.of(player));
                DungeonMastery.endgame(level, dungeon, List.of(player));
                List<DungeonMasterEntity> found = manuels(level, hall, 6.0);
                DungeonGameTests.check(helper, cleanup, found.size() == 1, found.size() + " Manuels in der Halle (erwartet: einer; Halle "
                        + hall.toShortString() + ", Stand " + dungeon.masteryState() + ")");
                DungeonGameTests.check(helper, cleanup, dungeon.masteryState().manuel() == DungeonWorlds.Mastery.WAITING,
                        "der Dungeon merkt sich nicht, dass Manuel wartet");
                DungeonMasterEntity waiting = found.get(0);
                DungeonGameTests.check(helper, cleanup, waiting.mode() == DungeonMasterEntity.Mode.WAITING && waiting.isInvulnerable()
                        && waiting.dungeonIndex() == dungeon.index(), "Manuel wartet nicht (unverwundbar) am Ende");
                waiting.discard();
                // ---- derselbe Manuel, hier auf der Prüffläche
                DungeonMasterEntity manuel = ModEntities.DUNGEON_MASTER.get().create(level, EntitySpawnReason.TRIGGERED);
                if (manuel == null) {
                    throw new IllegalStateException("kein Manuel");
                }
                manuel.snapTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5, 0.0f, 0.0f);
                manuel.waitAtEnd(dungeon.index());
                level.addFreshEntity(manuel);
                // angesprochen: der Kampf beginnt
                manuel.interact(player, InteractionHand.MAIN_HAND, manuel.position());
                DungeonGameTests.check(helper, cleanup, manuel.mode() == DungeonMasterEntity.Mode.BOSS && !manuel.isInvulnerable(),
                        "angesprochen beginnt kein Kampf (" + manuel.mode() + ")");
                DungeonGameTests.check(helper, cleanup, dungeon.masteryState().manuel() == DungeonWorlds.Mastery.FIGHTING,
                        "der Dungeon merkt sich den Kampf nicht");
                double designed = io.github.sirschrolli.kingdomsatwar.entity.boss.BossHealth.designed(manuel);
                DungeonGameTests.check(helper, cleanup, designed >= DungeonMasterEntity.MAX_HEALTH * 0.99,
                        "Manuel hat nur " + designed + " Leben");
                // nach seinem Lachen ist er verwundbar – und dann besiegt
                helper.runAfterDelay(36, () -> {
                    try {
                        float before = manuel.getHealth();
                        manuel.hurtServer(level, level.damageSources().playerAttack(player), 40.0f);
                        DungeonGameTests.check(helper, cleanup, manuel.getHealth() < before, "ein Hieb trifft Manuel im Kampf nicht ("
                                + manuel.currentAttack() + ")");
                        manuel.kill(level);
                        DungeonGameTests.check(helper, cleanup, manuel.isDeadOrDying(), "Manuel stirbt nicht");
                        DungeonGameTests.check(helper, cleanup, dungeon.masteryState().manuel() == DungeonWorlds.Mastery.BEATEN,
                                "der Dungeon merkt sich den Sieg nicht");
                        DungeonGameTests.check(helper, cleanup, !level.getEntitiesOfClass(ItemEntity.class, new AABB(arena).inflate(10.0),
                                e -> e.getItem().is(DungeonSpoils.MASTER_DIE.get())).isEmpty(), "Manuels Würfel liegt nicht da");
                        var holder = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/dungeon_master"));
                        DungeonGameTests.check(helper, cleanup, holder != null && player.getAdvancements().getOrStartProgress(holder).isDone(),
                                "der Fortschritt „Natürliche Zwanzig“ fehlt");
                        DungeonMastery.endgame(level, dungeon, List.of(player));
                        DungeonGameTests.check(helper, cleanup, manuels(level, hall, 6.0).isEmpty(), "nach dem Sieg kommt Manuel wieder");
                    } catch (RuntimeException e) {
                        cleanup.run();
                        throw e;
                    }
                    cleanup.run();
                    helper.succeed();
                });
            } catch (RuntimeException e) {
                cleanup.run();
                throw e;
            }
        });
    }

    /**
     * Manuels Würfel: Er fliegt im Bogen, bleibt liegen, zeigt eine Zahl von 1 bis 20 – und platzt. Wen er trifft, den schmerzt es
     * (außer bei einer 1: ein Patzer). Und Manuels Würfel als Gegenstand: geworfen bringt er einen Segen (oder einen Patzer).
     */
    private static void die(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(MIDDLE);
        clear(level, at, 7);
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);   // (auf „Friedlich“ schmerzt nichts)
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Manuel-Wurf", new EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();   // sonst ist er unverwundbar wie ein Spieler, der gerade erst die Welt lädt
        player.getAbilities().invulnerable = false;   // (der Testserver gibt neuen Spielern die Fähigkeiten des Kreativmodus)
        DungeonGameTests.teleport(player, at);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 600, 3));
        player.setHealth(player.getMaxHealth());
        DungeonMasterEntity manuel = ModEntities.DUNGEON_MASTER.get().create(level, EntitySpawnReason.TRIGGERED);
        MasterDieEntity die = ModEntities.MASTER_DIE.get().create(level, EntitySpawnReason.TRIGGERED);
        if (manuel == null || die == null) {
            helper.fail("Manuel oder sein Würfel fehlt");
            return;
        }
        manuel.snapTo(at.getX() + 4.5, at.getY(), at.getZ() + 0.5, 90.0f, 0.0f);
        manuel.waitAtEnd(-1);
        boolean added = level.addFreshEntity(manuel);
        // (von schräg oben auf den Spieler: Er bleibt an ihm hängen)
        die.launch(manuel, player.position().add(1.0, 4.0, 0.0), player.position(), false);
        boolean thrown = level.addFreshEntity(die);
        int[] roll = {0};
        int[] ticks = {0};
        boolean[] done = {false};
        Runnable cleanup = () -> {
            manuel.discard();
            die.discard();
            level.getServer().getPlayerList().remove(player);
        };
        helper.onEachTick(() -> {
            if (die.roll() > 0) {
                roll[0] = die.roll();
            }
            if (done[0]) {
                return;
            }
            if (++ticks[0] > 200) {
                done[0] = true;
                cleanup.run();
                helper.fail("der Würfel platzt nicht (Manuel in der Welt " + added + ", Würfel " + thrown + ", lebt " + manuel.isAlive()
                        + ", Würfel bei " + die.blockPosition().toShortString() + ", Zahl " + die.roll() + ", Alter " + die.tickCount + ")");
                return;
            }
            if (!die.isRemoved()) {
                return;
            }
            done[0] = true;
            List<String> problems = new ArrayList<>();
            if (roll[0] < 1 || roll[0] > 20) {
                problems.add("der Würfel zeigte " + roll[0]);
            }
            if (roll[0] > 1 && player.getHealth() >= player.getMaxHealth()) {
                problems.add("eine " + roll[0] + " hat den Spieler nicht getroffen (Leben " + player.getHealth() + "/" + player.getMaxHealth()
                        + ", Absorption " + player.getAbsorptionAmount() + ", zuletzt " + player.getLastDamageSource() + ", Würfel bei "
                        + die.position() + ", Spieler bei " + player.position() + ", unverwundbar " + player.isInvulnerableTo(level,
                        level.damageSources().magic()) + ")");
            }
            // der Gegenstand: eine 20 macht stark, eine 1 langsam
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.MasterDieItem.roll(level, player, 20);
            if (!player.hasEffect(MobEffects.STRENGTH) || !player.hasEffect(MobEffects.REGENERATION)) {
                problems.add("eine geworfene 20 macht nicht stark");
            }
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.MasterDieItem.roll(level, player, 1);
            if (!player.hasEffect(MobEffects.SLOWNESS)) {
                problems.add("eine geworfene 1 ist kein Patzer");
            }
            cleanup.run();
            if (problems.isEmpty()) {
                helper.succeed();
            } else {
                helper.fail(String.join("; ", problems));
            }
        });
    }
}
