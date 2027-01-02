package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.CyclopsEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Foes;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.CyclopsIsle;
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
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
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
 * Tests des Zyklopen (3.5.1): Ein Pfeil von vorn ins Auge blendet ihn (einer in den Rücken nicht); geblendet nimmt er doppelten
 * Schaden, sieht nach einer Weile wieder und ist danach auf der Hut. Wen er gepackt hat, den hält er vor sein Auge – ein Hieb von dort
 * blendet ihn, und er lässt los. Und die Zyklopeninsel steht: Hügel mit Höhle, Feuer, Truhe, Schild, Schafe im Pferch und Polyphem, der
 * am Feuer schläft. Die Künste (Felswurf, Keulenschlag, Zupacken, Felsregen) prüfen die Tests der Mini-Bosse.
 */
final class CyclopsGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARROW =
            ModGameTests.TEST_FUNCTIONS.register("cyclops_blind_arrow", () -> CyclopsGameTests::arrow);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GRAB =
            ModGameTests.TEST_FUNCTIONS.register("cyclops_blind_grab", () -> CyclopsGameTests::grab);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE =
            ModGameTests.TEST_FUNCTIONS.register("cyclops_isle", () -> CyclopsGameTests::isle);

    private CyclopsGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(ARROW, GRAB, SITE)) {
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

    /** Der Zyklop in der Mitte, wach, mit dem Blick nach Süden; seine Künste hält er zurück, seine Hiebe tun nichts. */
    private static CyclopsEntity cyclops(GameTestHelper helper, LivingEntity foe) {
        CyclopsEntity cyclops = (CyclopsEntity) helper.spawn(Foes.CYCLOPS.get(), new BlockPos(24, 1, 24));
        Vec3 at = helper.absoluteVec(new Vec3(24.5, 1.0, 24.5));
        cyclops.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        cyclops.setYBodyRot(0.0f);
        cyclops.setYHeadRot(0.0f);
        cyclops.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0.0);
        cyclops.miniBoss().wake(helper.getLevel(), foe);
        cyclops.miniBoss().hold(400);
        return cyclops;
    }

    /** Ein Ritter, der viel aushält und still steht – {@code distance} Blöcke südlich des Zyklopen. */
    private static LivingEntity knight(GameTestHelper helper, double distance) {
        LivingEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(24, 1, 24));
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800.0);
        knight.setHealth(800.0f);
        // kein Hieb stößt ihn fort (sonst steht er nicht mehr, wo der Zyklop zugreift)
        knight.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        Vec3 at = helper.absoluteVec(new Vec3(24.5, 1.0, 24.5 + distance));
        knight.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        return knight;
    }

    /** Ein Pfeil, der von {@code from} geradewegs auf {@code to} fliegt. */
    private static Arrow shoot(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 to) {
        Arrow arrow = new Arrow(EntityTypes.ARROW, level);
        arrow.setOwner(owner);
        arrow.setPos(from.x, from.y, from.z);
        arrow.setDeltaMovement(to.subtract(from).normalize().scale(2.2));
        arrow.setNoGravity(true);
        level.addFreshEntity(arrow);
        return arrow;
    }

    // =====================================================================================

    /**
     * Pfeile: einer in den Rücken (in Augenhöhe) blendet ihn nicht, einer von vorn ins Auge schon. Geblendet trifft ihn ein Schlag
     * doppelt; nach {@link CyclopsEntity#BLIND_TICKS} sieht er wieder, und ein weiterer Pfeil ins Auge blendet ihn (noch) nicht.
     */
    private static void arrow(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        LivingEntity knight = knight(helper, 7.0);
        CyclopsEntity cyclops = cyclops(helper, knight);
        // er bleibt stehen (der Ritter steht vor ihm), so treffen die Pfeile, wohin sie sollen
        cyclops.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        helper.runAfterDelay(5, () -> {
            // ein Schlag, solange er sieht (zum Vergleich)
            float start = cyclops.getHealth();
            cyclops.hurtServer(level, level.damageSources().magic(), 10.0f);
            float seeing = start - cyclops.getHealth();
            Vec3 eye0 = cyclops.eyePoint();
            Vec3 back = cyclops.position().add(0.0, eye0.y - cyclops.getY(), -5.0);
            shoot(level, knight, back, new Vec3(cyclops.getX(), eye0.y, cyclops.getZ()));
            helper.runAfterDelay(12, () -> {
                helper.assertFalse(cyclops.isBlind(), "ein Pfeil in den Rücken hat ihn geblendet");
                Vec3 eye = cyclops.eyePoint();
                Vec3 ahead = eye.subtract(cyclops.position()).multiply(1.0, 0.0, 1.0).normalize();
                Arrow front = shoot(level, knight, eye.add(ahead.scale(5.0)), eye);
                ModGameTests.await(helper, cyclops::isBlind, 20, () -> "ein Pfeil ins Auge blendet ihn nicht (Pfeil " + front.position()
                        + (front.isAlive() ? " fliegt" : " fort") + ", Auge " + eye + ", Zyklop bei " + cyclops.position() + " Blick "
                        + cyclops.yBodyRot + ")", () -> {
                    helper.assertTrue(cyclops.heldId() == null, "geblendet hält er noch jemanden");
                    float before = cyclops.getHealth();
                    cyclops.damageCooldownTime = 0;
                    cyclops.hurtServer(level, level.damageSources().magic(), 10.0f);
                    float lost = before - cyclops.getHealth();
                    helper.assertTrue(seeing > 0.0f && Math.abs(lost - 2.0f * seeing) < 0.6f,
                            "geblendet nimmt er " + lost + " statt " + 2.0f * seeing + " Schaden");
                    ModGameTests.await(helper, () -> !cyclops.isBlind(), CyclopsEntity.BLIND_TICKS + 20, () -> "er sieht nicht wieder", () -> {
                        helper.assertTrue(cyclops.guardTicks() > 0, "er ist danach nicht auf der Hut");
                        Vec3 eye2 = cyclops.eyePoint();
                        Vec3 fwd = eye2.subtract(cyclops.position()).multiply(1.0, 0.0, 1.0).normalize();
                        shoot(level, knight, eye2.add(fwd.scale(5.0)), eye2);
                        helper.runAfterDelay(12, () -> {
                            helper.assertFalse(cyclops.isBlind(), "auf der Hut lässt er sich gleich wieder blenden");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Zupacken: er hält den Ritter vor sein Auge; schlägt der zu, ist der Zyklop geblendet und lässt los. */
    private static void grab(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        LivingEntity knight = knight(helper, 2.6);
        CyclopsEntity cyclops = cyclops(helper, knight);
        // er bleibt stehen und drängt den Ritter nicht fort
        cyclops.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(cyclops.miniBoss().force(level, "grab", knight), "kein Zupacken");
            ModGameTests.await(helper, () -> knight.getUUID().equals(cyclops.heldId()), CyclopsEntity.GRAB_CATCH + 10,
                    () -> "er packt den Ritter nicht (Ritter bei " + knight.position() + ", Zyklop bei " + cyclops.position() + " Blick "
                            + cyclops.yBodyRot + ", Kunst " + (cyclops.miniBoss().current() == null ? "-" : cyclops.miniBoss().current().id())
                            + ")", () -> helper.runAfterDelay(4, () -> {
                        Vec3 eye = cyclops.eyePoint();
                        helper.assertTrue(Math.abs(knight.getEyeY() - eye.y) < 0.5, "der Ritter ist nicht vor seinem Auge: "
                                + knight.getEyeY() + " statt " + eye.y);
                        helper.assertTrue(knight.position().distanceTo(cyclops.position()) > 1.4, "der Ritter steckt in ihm");
                        cyclops.damageCooldownTime = 0;
                        cyclops.hurtServer(level, level.damageSources().mobAttack(knight), 4.0f);
                        helper.assertTrue(cyclops.isBlind(), "ein Hieb aus seiner Faust blendet ihn nicht");
                        helper.assertTrue(cyclops.heldId() == null, "geblendet hält er den Ritter noch");
                        helper.assertTrue(cyclops.miniBoss().current() == null, "geblendet packt er weiter zu");
                        helper.succeed();
                    }));
        });
    }

    /**
     * Die Zyklopeninsel: Insel und Höhle, Polyphem schlafend auf seinem Platz (sein Heimplatz) mit Raum zum Aufstehen, das Feuer
     * brennt, eine Truhe, ein Schild am Strand, die Schafe im Pferch, der Eingang frei.
     */
    private static void isle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(84_000, 120, 84_000);
        List<long[]> forced = new ArrayList<>();
        for (int cx = (o.getX() - 34) >> 4; cx <= (o.getX() + 34) >> 4; cx++) {
            for (int cz = (o.getZ() - 34) >> 4; cz <= (o.getZ() + 34) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
                level.getChunk(cx, cz);
            }
        }
        // ein Stück Meer: Wasser über Sand, darüber Luft
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -32; dx <= 32; dx++) {
            for (int dz = -32; dz <= 32; dz++) {
                for (int dy = -12; dy <= 20; dy++) {
                    pos.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy >= -10 ? Blocks.WATER.defaultBlockState()
                            : Blocks.SAND.defaultBlockState(), 2 | 16);
                }
            }
        }
        SitePiece piece = CyclopsIsle.piece(o, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(o), o);
        BoundingBox area = CyclopsIsle.area(piece);
        // (die Wesen eben geladener Chunks zeigen sich erst nach einer Weile)
        helper.runAfterDelay(40, () -> {
            List<String> problems = new ArrayList<>();
            BlockPos seat = CyclopsIsle.local(piece, CyclopsIsle.SEAT.getX(), CyclopsIsle.SEAT.getY(), CyclopsIsle.SEAT.getZ());
            List<CyclopsEntity> giants = level.getEntitiesOfClass(CyclopsEntity.class, AABB.of(area).inflate(4.0), Entity::isAlive);
            if (giants.size() != 1) {
                problems.add(giants.size() + " Zyklopen");
            } else {
                CyclopsEntity cyclops = giants.getFirst();
                if (cyclops.isAwake()) {
                    problems.add("der Zyklop ist wach");
                }
                if (cyclops.blockPosition().distManhattan(seat) > 1) {
                    problems.add("der Zyklop sitzt nicht an seinem Platz: " + cyclops.blockPosition() + " statt " + seat);
                }
                if (!seat.equals(cyclops.miniBoss().home())) {
                    problems.add("sein Heimplatz ist " + cyclops.miniBoss().home() + " statt " + seat);
                }
            }
            for (int dy = 0; dy < 5; dy++) {
                BlockPos p = seat.above(dy);
                if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                    problems.add("über seinem Platz ist bei " + p + " kein Raum (" + level.getBlockState(p).getBlock() + ")");
                    break;
                }
            }
            if (!level.getBlockState(seat.below()).isSolid()) {
                problems.add("unter seinem Platz ist kein Boden");
            }
            BlockPos fire = CyclopsIsle.local(piece, CyclopsIsle.FIRE.getX(), CyclopsIsle.FIRE.getY(), CyclopsIsle.FIRE.getZ());
            BlockState campfire = level.getBlockState(fire);
            if (!campfire.is(Blocks.CAMPFIRE) || !campfire.getValue(CampfireBlock.LIT)) {
                problems.add("kein brennendes Feuer bei " + fire + " (" + campfire.getBlock() + ")");
            }
            // der Eingang: vom Hof in die Höhle frei (so groß wie er)
            for (int z = -2; z <= 4; z++) {
                for (int y = 2; y <= 5; y++) {
                    BlockPos p = CyclopsIsle.local(piece, 0, y, z);
                    if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                        problems.add("der Eingang ist bei " + p + " zu (" + level.getBlockState(p).getBlock() + ")");
                        z = 99;
                        break;
                    }
                }
            }
            int chests = 0;
            int signs = 0;
            for (BlockPos p : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                BlockEntity be = level.getBlockEntity(p);
                if (be instanceof RandomizableContainerBlockEntity c && ModLootTables.SITE_CYCLOPS_CAVE.equals(c.getLootTable())) {
                    chests++;
                }
                if (be instanceof SignBlockEntity sign && sign.getText(SignTextSlot.FRONT).getMessages(false).get(0).getContents()
                        instanceof TranslatableContents t && t.getKey().equals("sign.kingdomsatwar.cyclops_isle.1")) {
                    signs++;
                }
            }
            if (chests != 1) {
                problems.add(chests + " Truhen in der Höhle");
            }
            if (signs != 1) {
                problems.add(signs + " Warnschilder am Strand");
            }
            BlockPos pen0 = CyclopsIsle.local(piece, 3, 2, -8);
            BlockPos pen1 = CyclopsIsle.local(piece, 6, 4, -3);
            List<Sheep> penned = level.getEntitiesOfClass(Sheep.class, AABB.encapsulatingFullBlocks(pen0, pen1), Entity::isAlive);
            if (penned.size() < 3) {
                problems.add(penned.size() + " Schafe im Pferch");
            }
            BlockPos beach = CyclopsIsle.local(piece, 0, -1, 13);
            if (!level.getBlockState(beach).isSolid()) {
                problems.add("kein Strand bei " + beach + " (" + level.getBlockState(beach).getBlock() + ")");
            }
            giants.forEach(Entity::discard);
            level.getEntitiesOfClass(Sheep.class, AABB.of(area).inflate(4.0), Entity::isAlive).forEach(Entity::discard);
            for (long[] c : forced) {
                level.setChunkForced((int) c[0], (int) c[1], false);
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }
}
