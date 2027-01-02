package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.siege.PowderKegEntity;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeTestAccess;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeType;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.siege.WallCollapse;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Drachenkanone, Pulverfass und einstürzende Burgmauern (seit 2.0, Teil 10). */
final class CannonGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MATHS = test("wall_collapse_maths", CannonGameTests::maths);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHOT = test("cannon_shot", CannonGameTests::shot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AIM = test("cannon_aim", CannonGameTests::aim);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BREACH = test("wall_collapse_breach", CannonGameTests::breach);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KEG = test("powder_keg", CannonGameTests::keg);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GUARD = test("castle_guns", CannonGameTests::guns);

    private CannonGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, MATHS, "wall_collapse_maths", 20);
        TownGameTests.own(event, SHOT, "cannon_shot", 200);
        TownGameTests.own(event, AIM, "cannon_aim", 40);
        TownGameTests.own(event, BREACH, "wall_collapse_breach", 300);
        TownGameTests.own(event, KEG, "powder_keg", 300);
        TownGameTests.own(event, GUARD, "castle_guns", 600);
    }

    private static Vec3 at(GameTestHelper helper, double x, double z) {
        return helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
    }

    private static SiegeWeaponEntity cannon(ServerLevel level, Vec3 at, float yaw) {
        SiegeWeaponEntity cannon = ModEntities.CANNON.get().create(level, EntitySpawnReason.COMMAND);
        cannon.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        cannon.setHealthFraction(1.0f);
        level.addFreshEntity(cannon);
        return cannon;
    }

    /** Schmale Löcher trägt die Mauer, breite nicht; solange dahinter noch eine Schicht steht, hält sie auch. */
    private static void maths(GameTestHelper helper) {
        helper.assertTrue(SiegeTestAccess.wall(3, 0, 0) == 0, "Die heile Mauer fällt um");
        helper.assertTrue(SiegeTestAccess.wall(3, 3, 3) == 0, "Schon ein Loch von drei Blöcken bringt sie zu Fall");
        helper.assertTrue(SiegeTestAccess.wall(3, 7, 1) == 0, "Sie fällt, obwohl dahinter noch zwei Schichten stehen");
        int breach = SiegeTestAccess.wall(3, 7, 3);
        helper.assertTrue(breach >= 60 && breach <= 150, "Ein Loch von sieben Blöcken: " + breach + " fallen");
        helper.succeed();
    }

    /** Sie schießt, wohin sie zeigt: Die Kugel schlägt ein Loch in die Mauer vor ihr, und eine Kugel ist verbraucht. */
    private static void shot(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = at(helper, 12.5, 24.5);
        SiegeWeaponEntity cannon = cannon(level, stand, -90.0f);                              // (nach Osten)
        helper.assertTrue(cannon.siege() == SiegeType.CANNON && cannon.isAmmo(new ItemStack(ModItems.CANNONBALL.get())), "Sie nimmt keine Kugeln");
        cannon.setAmmo(3);
        BlockPos foot = BlockPos.containing(at(helper, 30.5, 24.5));
        for (int z = -4; z <= 4; z++) {
            for (int y = 0; y < 6; y++) {
                level.setBlockAndUpdate(foot.offset(0, y, z), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        helper.runAfterDelay(8, () -> {
            cannon.aimAt(Vec3.atCenterOf(foot.above(2)));
            helper.assertTrue(cannon.fire(level, null), "Sie feuert nicht");
            helper.assertTrue(cannon.ammo() == 2 && !cannon.ready(), "Vorrat " + cannon.ammo());
        });
        ModGameTests.await(helper, () -> level.getBlockState(foot.above(2)).isAir(), 80, () -> "Kein Loch in der Mauer (" + level.getBlockState(foot.above(2)) + ")", () -> {
            int gone = 0;
            for (int z = -4; z <= 4; z++) {
                for (int y = 0; y < 6; y++) {
                    gone += level.getBlockState(foot.offset(0, y, z)).isAir() ? 1 : 0;
                }
            }
            helper.assertTrue(gone >= 5 && gone <= 20, gone + " Blöcke fehlen");
            cannon.discard();
            helper.succeed();
        });
    }

    /** Sie lässt sich hoch genug richten, um Drachen zu treffen, und hält auf weite Ziele etwas höher. */
    private static void aim(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SiegeWeaponEntity cannon = cannon(level, at(helper, 24.5, 24.5), 0.0f);
        cannon.aimAt(cannon.position().add(0.0, 30.0, 30.0));
        helper.assertTrue(cannon.aim() > 40.0f, "Neigung " + cannon.aim());
        cannon.aimAt(cannon.launchPoint().add(0.0, 0.0, 60.0));
        float far = cannon.aim();
        helper.assertTrue(far > 0.5f && far < 12.0f, "Auf sechzig Blöcke " + far + " Grad");
        cannon.aimAt(cannon.position().add(0.0, -30.0, 20.0));
        helper.assertTrue(cannon.aim() >= -14.01f, "Sie schießt sich in den Fuß: " + cannon.aim());
        cannon.discard();
        helper.succeed();
    }

    /** Die Mauer einer Reichsburg stürzt ein, Schutt bleibt liegen, über den man hinaufkommt – und nach ruhigen Tagen steht sie wieder wie zuvor. */
    private static void breach(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        BlockPos foot = BlockPos.containing(at(helper, 24.5, 24.5));
        for (int x = -12; x <= 12; x++) {
            for (int z = 0; z < 3; z++) {
                for (int y = 0; y < 11; y++) {
                    level.setBlockAndUpdate(foot.offset(x, y, z), Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
        }
        WallCollapse.devCastle(Realm.SILBERAU, new BoundingBox(foot.getX() - 14, foot.getY() - 3, foot.getZ() - 14, foot.getX() + 14, foot.getY() + 30, foot.getZ() + 14));
        // dieselbe Mauer außerhalb einer Burg darf nie einstürzen: dafür sorgt schon, dass nur Burgen gemerkt werden (siehe unten)
        PowderKegEntity[] kegs = new PowderKegEntity[3];
        for (int i = 0; i < 3; i++) {
            kegs[i] = PowderKegEntity.place(level, Vec3.atBottomCenterOf(foot.offset(i * 2 - 2, 0, -1)), 0.0f, null);
            helper.assertTrue(kegs[i] != null, "Kein Platz für das Fass");
        }
        helper.runAfterDelay(3, () -> kegs[1].light(level, 2));
        BlockPos high = foot.offset(0, 9, 1);
        ModGameTests.await(helper, () -> level.getBlockState(high).isAir() && !WallCollapse.running(), 200, () -> "Die Mauer steht noch (" + WallCollapse.damage(level, Realm.SILBERAU) + " Blöcke fehlen)", () -> {
            int rubble = 0;
            int climb = 0;
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 11; z++) {
                    for (int y = 0; y < 6; y++) {
                        boolean wall = z >= 0 && z < 3;
                        rubble += !wall && !level.getBlockState(foot.offset(x, y, z)).isAir() ? 1 : 0;
                    }
                }
            }
            for (int z = -6; z <= 8; z++) {
                int now = top(level, foot.offset(0, 0, z));
                int next = top(level, foot.offset(0, 0, z + 1));
                climb = Math.max(climb, Math.abs(next - now));
            }
            helper.assertTrue(rubble >= 12, "Nur " + rubble + " Blöcke Schutt");
            helper.assertTrue(climb <= 1, "Man kommt nicht hinauf: eine Stufe von " + climb + " Blöcken");
            int changed = WallCollapse.damage(level, Realm.SILBERAU);
            helper.assertTrue(changed > 60, "Gemerkt sind nur " + changed + " Blöcke");
            helper.assertTrue(SiegeTestAccess.repair(level) == changed, "Nicht alles wird ausgebessert");
            for (int x = -12; x <= 12; x++) {
                for (int z = -9; z <= 11; z++) {
                    for (int y = 0; y < 11; y++) {
                        boolean wall = z >= 0 && z < 3;
                        helper.assertTrue(level.getBlockState(foot.offset(x, y, z)).is(wall ? Blocks.STONE_BRICKS : Blocks.AIR), "Nach dem Ausbessern steht bei " + x + "/" + y + "/" + z + " "
                                + level.getBlockState(foot.offset(x, y, z)));
                    }
                }
            }
            WallCollapse.devCastle(null, null);
            helper.succeed();
        });
    }

    private static int top(ServerLevel level, BlockPos foot) {
        for (int y = 10; y >= 0; y--) {
            if (!level.getBlockState(foot.above(y)).isAir()) {
                return y + 1;
            }
        }
        return 0;
    }

    /** Ein Tritt, und es rollt; die Lunte brennt ab, und es sprengt das Tor auf. */
    private static void keg(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = at(helper, 14.5, 24.5);
        BlockPos gate = BlockPos.containing(at(helper, 24.5, 24.5));
        for (int z = -2; z <= 2; z++) {
            for (int y = 0; y < 4; y++) {
                level.setBlockAndUpdate(gate.offset(0, y, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        PowderKegEntity keg = PowderKegEntity.place(level, stand, 0.0f, null);
        helper.assertTrue(keg != null && !keg.lies() && !keg.lit(), "Es steht nicht ruhig da");
        helper.runAfterDelay(3, () -> keg.kick(level, new Vec3(1.0, 0.0, 0.0)));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(keg.lies() && keg.getX() > stand.x + 5.0, "Es rollt nicht: " + (keg.getX() - stand.x) + " Blöcke");
            keg.light(level, 40);
        });
        ModGameTests.await(helper, keg::isRemoved, 120, () -> "Es explodiert nicht (Lunte " + keg.fuse() + ")", () -> {
            helper.assertTrue(level.getBlockState(gate.above(1)).isAir(), "Das Tor steht noch; das Fass lag bei " + (keg.getX() - gate.getX()));
            helper.succeed();
        });
    }

    /** Auf dem Turm: Die Mannschaft schießt auf den Feind vor der Burg; ist sie gefallen, gehört die Kanone dem, der danach greift. */
    private static void guns(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        BlockPos tower = BlockPos.containing(at(helper, 10.5, 24.5));
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlockAndUpdate(tower.offset(x, 5, z), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        BlockPos post = tower.above(6);
        SiegeWeaponEntity gun = SiegeTestAccess.gun(level, Realm.SILBERAU, post, tower.offset(-20, 0, 0));
        helper.assertTrue(gun != null && "silberau".equals(gun.garrison()), "Kein Platz auf dem Turm");
        RealmWarriorEntity gunner = ModEntities.REALM_WARRIORS.get(WarriorRole.CROSSBOWMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        gunner.setRealm(Realm.SILBERAU);
        gunner.snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.0f, 0.0f);
        gunner.setPersistenceRequired();
        gunner.setNoAi(true);
        level.addFreshEntity(gunner);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-kanone", at(helper, 40.5, 24.5), 90.0f);
        player.setPermanentlyInvulnerable(true);
        RealmState state = RealmState.of(level);
        state.hush(Realm.SILBERAU, 0L);
        boolean before = state.atWar(Realm.SILBERAU, player.getUUID());
        helper.assertTrue(SiegeTestAccess.manned(level, gun), "Niemand bedient sie");
        SiegeTestAccess.seize(level, gun, player);
        helper.assertTrue(gun.garrison() != null, "Man bekommt sie, obwohl die Mannschaft noch steht");
        io.github.sirschrolli.kingdomsatwar.war.Diplomacy.war(level, Realm.SILBERAU, player.getUUID());
        ModGameTests.await(helper, () -> gun.sinceFired(0.0f) < 60.0f, 300, () -> "Sie schießt nicht (Krieg vorher " + before + ", jetzt " + state.atWar(Realm.SILBERAU, player.getUUID())
                + ", Drehung " + gun.getYRot() + ")", () -> {
            gunner.discard();
            SiegeTestAccess.seize(level, gun, player);
            helper.assertTrue(gun.garrison() == null && player.getUUID().equals(gun.owner()), "Erobert gehört sie ihm nicht");
            gun.discard();
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }
}
