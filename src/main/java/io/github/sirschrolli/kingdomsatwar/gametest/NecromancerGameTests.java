package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.BoneCaller;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBossCore;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.NecromancerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Foes;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Graveyard;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Nekromanten (3.5.0): Die Toten steigen aus den Gräbern seines Friedhofs (erst stecken sie reglos in der Erde, dann stehen
 * sie auf dem Grab, mit Helm, ohne Beute), die Seelenernte heilt ihn an seinen Dienern, der Schattenschritt bringt ihn fort von dem,
 * der ihm auf den Leib rückt – und der Totenacker steht mit Mauer, Gräbern, Gruft, Truhe, Schild und dem schlafenden Nekromanten im
 * Ritualkreis, der jedes Grab kennt. Die Künste, die treffen (Seelenblitz, Griff der Toten) und rufen, prüfen auch die Tests der
 * Mini-Bosse.
 */
final class NecromancerGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RISE =
            ModGameTests.TEST_FUNCTIONS.register("necromancer_graves_rise", () -> NecromancerGameTests::rise);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HARVEST =
            ModGameTests.TEST_FUNCTIONS.register("necromancer_harvest", () -> NecromancerGameTests::harvest);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLINK =
            ModGameTests.TEST_FUNCTIONS.register("necromancer_blink", () -> NecromancerGameTests::blink);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE =
            ModGameTests.TEST_FUNCTIONS.register("necromancer_graveyard", () -> NecromancerGameTests::graveyard);

    private NecromancerGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(RISE, HARVEST, BLINK, SITE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein ebener Steinboden mit Luft darüber. */
    private static void arena(GameTestHelper helper) {
        for (int x = 2; x <= 45; x++) {
            for (int z = 2; z <= 45; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                for (int y = 1; y <= 12; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
        helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
    }

    /** Der Nekromant in der Mitte; sein Stab richtet keinen Schaden an (nur seine Künste sollen zählen). */
    private static NecromancerEntity boss(GameTestHelper helper) {
        NecromancerEntity necro = (NecromancerEntity) helper.spawn(Foes.NECROMANCER.get(), new BlockPos(24, 1, 24));
        Vec3 at = helper.absoluteVec(new Vec3(24.5, 1.0, 24.5));
        necro.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        necro.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0.0);
        return necro;
    }

    /** Ein Ritter, der viel aushält und still steht – {@code distance} Blöcke südlich des Nekromanten. */
    private static LivingEntity knight(GameTestHelper helper, double distance) {
        LivingEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(24, 1, 24));
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800.0);
        knight.setHealth(800.0f);
        Vec3 at = helper.absoluteVec(new Vec3(24.5, 1.0, 24.5 + distance));
        knight.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        return knight;
    }

    private static List<Mob> dead(ServerLevel level, NecromancerEntity necro) {
        return level.getEntitiesOfClass(Mob.class, necro.getBoundingBox().inflate(30.0), m -> m.isAlive() && necro.miniBoss().isMinion(m));
    }

    // =====================================================================================

    /**
     * Der Totenruf: drei Tote, jeder aus einem der Gräber – erst liegen sie reglos und unverwundbar in der Erde, dann stehen sie auf
     * ihrem Grab, frei, mit Helm (gegen die Sonne) und als Gerufene (ohne Beute).
     */
    private static void rise(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        NecromancerEntity necro = boss(helper);
        LivingEntity knight = knight(helper, 7.0);
        List<BlockPos> graves = new ArrayList<>();
        for (int[] d : new int[][] {{-4, 3}, {4, 3}, {-4, -3}, {4, -3}, {0, 5}}) {
            BlockPos g = helper.absolutePos(new BlockPos(24 + d[0], 1, 31 + d[1]));
            level.setBlock(g.below(), Blocks.COARSE_DIRT.defaultBlockState(), 3);
            graves.add(g);
        }
        necro.setGraves(graves);
        helper.runAfterDelay(5, () -> {
            MiniBossCore core = necro.miniBoss();
            helper.assertTrue(core.force(level, "raise", knight), "kein Totenruf");
            helper.runAfterDelay(30, () -> {
                List<Mob> dead = dead(level, necro);
                helper.assertTrue(dead.size() == 3, dead.size() + " Tote statt drei");
                for (Mob m : dead) {
                    helper.assertTrue(m.isNoAi() && m.isInvulnerable(), "ein Toter ist los, bevor er aus dem Grab ist");
                    helper.assertTrue(m.getY() < graves.getFirst().getY() - 0.5, "ein Toter steckt nicht in der Erde (y " + m.getY() + ")");
                }
                // (gleich nachdem sie heraus sind – danach gehen sie los)
                helper.runAfterDelay(17, () -> {
                    for (Mob m : dead) {
                        helper.assertTrue(m.isAlive(), "ein Toter ist vergangen");
                        helper.assertFalse(m.isNoAi() || m.isInvulnerable() || m.noPhysics || m.isNoGravity(), "ein Toter steckt noch fest");
                        helper.assertTrue(graves.stream().anyMatch(g -> Math.abs(g.getX() + 0.5 - m.getX()) < 1.2
                                && Math.abs(g.getZ() + 0.5 - m.getZ()) < 1.2 && Math.abs(g.getY() - m.getY()) < 0.6),
                                "ein Toter steht nicht auf einem Grab: " + m.position());
                        helper.assertTrue(m.entityTags().contains(BoneCaller.SUMMON_TAG), "ein Toter würde Beute fallen lassen");
                        helper.assertFalse(m.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "ein Toter ohne Helm");
                        helper.assertTrue(m.getTarget() == knight, "ein Toter geht nicht auf den Ritter los");
                    }
                    helper.succeed();
                });
            });
        });
    }

    /** Die Seelenernte: seine Toten zerfallen, und jeder heilt ihn. */
    private static void harvest(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        NecromancerEntity necro = boss(helper);
        LivingEntity knight = knight(helper, 8.0);
        helper.runAfterDelay(5, () -> {
            MiniBossCore core = necro.miniBoss();
            helper.assertTrue(core.force(level, "raise", knight), "kein Totenruf");
            helper.runAfterDelay(62, () -> {
                int count = dead(level, necro).size();
                helper.assertTrue(count >= 2, "nur " + count + " Tote");
                core.hold(300);
                necro.setHealth(60.0f);
                helper.assertTrue(core.force(level, "harvest", knight), "keine Seelenernte");
                helper.runAfterDelay(36, () -> {
                    helper.assertTrue(dead(level, necro).isEmpty(), "die Toten sind nicht zerfallen");
                    float expected = 60.0f + NecromancerEntity.HARVEST_HEAL * count;
                    helper.assertTrue(necro.getHealth() >= expected - 0.5f, "nicht geheilt: " + necro.getHealth() + " statt " + expected);
                    helper.succeed();
                });
            });
        });
    }

    /** Der Schattenschritt: wer ihm auf den Leib rückt, dem entgleitet er – danach steht er gut sechs Blöcke weiter. */
    private static void blink(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        NecromancerEntity necro = boss(helper);
        LivingEntity knight = knight(helper, 2.0);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(necro.miniBoss().force(level, "blink", knight), "kein Schattenschritt");
            helper.runAfterDelay(12, () -> {
                double d = necro.distanceTo(knight);
                helper.assertTrue(d >= 6.0, "er ist nicht fort (Abstand " + d + ")");
                helper.assertTrue(necro.onGround() || level.getBlockState(necro.blockPosition().below()).isSolid(), "er steht nicht auf dem Boden");
                helper.succeed();
            });
        });
    }

    // =====================================================================================
    // Der Totenacker
    // =====================================================================================

    /**
     * Der Totenacker: der Nekromant schläft im Ritualkreis vor der Gruft (sein Heimplatz) und kennt jedes Grab; unter jedem Grab liegt
     * die Erde des Grabhügels, darüber ist Platz; in der Gruft die Truhe mit den Grabbeigaben; am Tor das Schild.
     */
    private static void graveyard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(83_000, 120, 83_000);
        List<long[]> forced = new ArrayList<>();
        for (int cx = (o.getX() - 30) >> 4; cx <= (o.getX() + 30) >> 4; cx++) {
            for (int cz = (o.getZ() - 30) >> 4; cz <= (o.getZ() + 30) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
                level.getChunk(cx, cz);
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -28; dx <= 28; dx++) {
            for (int dz = -28; dz <= 28; dz++) {
                for (int dy = -6; dy <= 16; dy++) {
                    pos.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), 2 | 16);
                }
            }
        }
        SitePiece piece = Graveyard.piece(o, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(o), o);
        BoundingBox area = Graveyard.area(piece);
        // (die Wesen eben geladener Chunks zeigen sich erst nach einer Weile)
        helper.runAfterDelay(40, () -> {
            List<String> problems = new ArrayList<>();
            List<NecromancerEntity> necros = level.getEntitiesOfClass(NecromancerEntity.class, AABB.of(area).inflate(4.0), Entity::isAlive);
            BlockPos circle = Graveyard.local(piece, Graveyard.CIRCLE.getX(), Graveyard.CIRCLE.getY(), Graveyard.CIRCLE.getZ());
            if (necros.size() != 1) {
                problems.add(necros.size() + " Nekromanten");
            } else {
                NecromancerEntity necro = necros.getFirst();
                if (necro.isAwake()) {
                    problems.add("der Nekromant ist wach");
                }
                if (necro.blockPosition().distManhattan(circle) > 1) {
                    problems.add("der Nekromant steht nicht im Ritualkreis: " + necro.blockPosition() + " statt " + circle);
                }
                if (!circle.equals(necro.miniBoss().home())) {
                    problems.add("sein Heimplatz ist " + necro.miniBoss().home() + " statt " + circle);
                }
                if (necro.graves().size() != Graveyard.graveCount()) {
                    problems.add("er kennt " + necro.graves().size() + " von " + Graveyard.graveCount() + " Gräbern");
                }
            }
            List<BlockPos> graves = Graveyard.graves(piece);
            for (BlockPos g : graves) {
                BlockState mound = level.getBlockState(g.below());
                if (!mound.is(Blocks.ROOTED_DIRT) && !mound.is(Blocks.COARSE_DIRT)) {
                    problems.add("unter dem Grab bei " + g + " liegt " + mound.getBlock());
                    break;
                }
                if (!level.getBlockState(g).getCollisionShape(level, g).isEmpty() || !level.getBlockState(g.above()).getCollisionShape(level,
                        g.above()).isEmpty()) {
                    problems.add("über dem Grab bei " + g + " ist kein Platz");
                    break;
                }
            }
            int chests = 0;
            int signs = 0;
            for (BlockPos p : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                BlockEntity be = level.getBlockEntity(p);
                if (be instanceof RandomizableContainerBlockEntity c && ModLootTables.SITE_GRAVEYARD_CRYPT.equals(c.getLootTable())) {
                    chests++;
                }
                if (be instanceof SignBlockEntity sign && sign.getText(SignTextSlot.FRONT).getMessages(false).get(0).getContents()
                        instanceof TranslatableContents t && t.getKey().equals("sign.kingdomsatwar.graveyard.1")) {
                    signs++;
                }
            }
            if (chests != 1) {
                problems.add(chests + " Truhen mit Grabbeigaben");
            }
            if (signs != 1) {
                problems.add(signs + " Schilder am Tor");
            }
            necros.forEach(Entity::discard);
            for (long[] c : forced) {
                level.setChunkForced((int) c[0], (int) c[1], false);
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }
}
