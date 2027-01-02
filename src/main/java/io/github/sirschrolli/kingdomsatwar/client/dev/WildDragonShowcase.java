package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonGrapple;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildDragon;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairBlockEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildTestAccess;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.DragonCrag;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Vorführungen der wilden Drachen: ihre Felsen, ihr Schlaf, ihr Kampf. */
final class WildDragonShowcase {
    private WildDragonShowcase() {}

    /** {@code drachenfels[fire+ice]}: die Horte dieser Arten (ohne Angabe: aller), je von vorn, von der Seite und ins Nest hinein. */
    static void crags(Deque<Step> steps, String which) {
        List<DragonBreed> breeds = new ArrayList<>();
        for (DragonBreed breed : DragonBreed.values()) {
            if (breed != DragonBreed.PYGMY && (which.isEmpty() || List.of(which.replaceAll("[\\[\\]]", "").split("\\+")).contains(breed.id()))) {
                breeds.add(breed);
            }
        }
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (int i = 0; i < breeds.size(); i++) {
            DragonBreed breed = breeds.get(i);
            int dx = 160 * (i + 1);
            boolean[] ready = {false};
            steps.add(RulerShowcase.at(stage, dx - 27.0, 17.0, 45.0, dx, 9.0, 0.0));
            steps.add(Step.waitTicks(20));
            steps.add(Step.server(level -> {
                build(level, new BlockPos(OX + dx, stage.y, OZ), breed, true, i(breed) % 2 == 0);
                ready[0] = true;
            }));
            steps.add(Step.until(() -> ready[0], 2000));
            steps.add(Step.waitTicks(30));
            steps.add(Step.waitForChunks(1000));
            String name = "fels_" + breed.id().toLowerCase(Locale.ROOT);
            steps.add(Step.screenshot(name + "_ganz"));
            steps.add(RulerShowcase.at(stage, dx + 1.5, 14.5, 18.5, dx, 5.0, -2.5));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot(name + "_nest"));
            if (breeds.size() < 5) {
                steps.add(RulerShowcase.at(stage, dx - 1.0, 3.2, 27.0, dx, 6.5, 0.0));
                steps.add(Step.waitTicks(25));
                steps.add(Step.screenshot(name + "_weg"));
                steps.add(RulerShowcase.at(stage, dx + 40.0, 14.0, -20.0, dx, 9.0, 0.0));
                steps.add(Step.waitTicks(25));
                steps.add(Step.screenshot(name + "_hinten"));
            }
        }
    }

    /** Ein Ritter, der nur dasteht. */
    private static SoldierEntity knight(ServerLevel level, Vec3 at, float yaw) {
        SoldierEntity knight = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
        knight.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.COMMAND, null);
        RulerShowcase.place(level, knight, at, yaw, true);
        knight.setHealth(knight.getMaxHealth());
        return knight;
    }

    /** Er schläft, erwacht, brüllt, kämpft am Boden, hebt ab, stößt herab, packt den Ritter und lässt ihn fallen. */
    static void fight(Deque<Step> steps, DragonBreed breed) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        int dx = 160;
        DragonEntity[] who = {null};
        SoldierEntity[] foe = {null};
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(62);
        }));
        steps.add(RulerShowcase.at(stage, dx + 3.0, 9.5, 14.0, dx, 6.0, -2.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            who[0] = build(level, new BlockPos(OX + dx, stage.y, OZ), breed, true, true);
            foe[0] = knight(level, new Vec3(OX + dx + 0.5, stage.y, OZ + 31.5), 180.0f);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.waitTicks(20));
        int[] tick = {0};
        Vec3[] eye = {null};
        Vec3[] aim = {null};
        steps.add(Step.record("film_wild_kampf", 560, minecraft -> {
            DragonEntity d = who[0];
            if (d == null) {
                return;
            }
            int t = tick[0]++;
            minecraft.getSingleplayerServer().execute(() -> {
                ServerLevel level = (ServerLevel) d.level();
                if (t == 46) {
                    d.wild().awake(level, foe[0]);
                } else if (t == 210) {
                    WildTestAccess.restless(d);
                }
                if (t > 60 && !foe[0].isAlive()) {
                    foe[0] = knight(level, new Vec3(OX + dx + 0.5, stage.y, OZ + 34.5), 180.0f);
                    d.setTarget(foe[0]);
                } else if (t > 60 && d.getTarget() == null && !d.grips()) {
                    d.setTarget(foe[0]);
                }
                foe[0].setHealth(foe[0].getMaxHealth());
            });
            if (minecraft.level.getEntity(d.getId()) instanceof DragonEntity shown) {
                Vec3 at = shown.position().add(0.0, 2.2, 0.0);
                Vec3 base = new Vec3(OX + dx, stage.y, OZ);
                Vec3 wanted = t < 40 ? base.add(3.0 - t * 0.04, 9.5 - t * 0.03, 14.0 + t * 0.05) : t < 130 ? base.add(6.0, 8.0, 27.0) : new Vec3(at.x + 14.0, Math.max(at.y + 3.0, stage.y + 4.0), Math.max(at.z + 13.0, base.z + 26.0));
                eye[0] = eye[0] == null ? wanted : eye[0].lerp(wanted, 0.05);
                aim[0] = aim[0] == null ? at : aim[0].lerp(at, 0.22);
                RulerShowcase.look(minecraft, eye[0], aim[0]);
            }
        }));
    }

    /** Er stößt herab, packt den Ritter mit den Klauen, trägt ihn hinauf und lässt ihn fallen. */
    static void grab(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonEntity[] who = {null};
        SoldierEntity[] foe = {null};
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(58)));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            foe[0] = knight(level, new Vec3(OX + 0.5, stage.y, OZ + 4.5), 90.0f);
            DragonEntity d = WildDragon.create(level, DragonBreed.LIGHTNING, DragonStage.ADULT, java.util.UUID.randomUUID(), 1.0f);
            RulerShowcase.place(level, d, new Vec3(OX - 34.0, stage.y + 17.0, OZ - 4.0), -80.0f, false);
            d.setNoAi(true);
            d.setFlying(true);
            who[0] = d;
        }));
        steps.add(RulerShowcase.at(stage, 4.0, 5.0, 22.0, -14.0, 11.0, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        int[] tick = {0};
        Vec3[] aim = {null};
        Vec3[] eye = {null};
        steps.add(Step.record("film_wild_griff", 330, minecraft -> {
            DragonEntity d = who[0];
            if (d == null) {
                return;
            }
            int t = tick[0]++;
            minecraft.getSingleplayerServer().execute(() -> {
                ServerLevel level = (ServerLevel) d.level();
                if (t == 0) {
                    d.setNoAi(false);
                    d.setFlying(true);
                    WildTestAccess.restless(d);
                }
                if (!foe[0].isAlive()) {
                    foe[0] = knight(level, new Vec3(OX + 0.5, stage.y, OZ + 4.5), 90.0f);
                    WildTestAccess.restless(d);
                }
                foe[0].setHealth(foe[0].getMaxHealth());
                if (d.getTarget() == null && !d.grips()) {
                    d.setTarget(foe[0]);
                }
            });
            if (minecraft.level.getEntity(d.getId()) instanceof DragonEntity shown) {
                Vec3 at = shown.position().add(0.0, 1.0, 0.0);
                Vec3 side = Vec3.directionFromRotation(0.0f, shown.getYRot() + 70.0f).scale(13.0);
                Vec3 wanted = at.add(side.x, -1.0, side.z);
                wanted = new Vec3(wanted.x, Math.max(wanted.y, stage.y + 2.0), wanted.z);
                eye[0] = eye[0] == null ? wanted : eye[0].lerp(wanted, 0.10);
                aim[0] = aim[0] == null ? at : aim[0].lerp(at, 0.35);
                RulerShowcase.look(minecraft, eye[0], aim[0]);
            }
        }));
    }

    /** Zwei Drachen verkrallen sich über der Ebene. */
    static void grapple(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonEntity[] pair = new DragonEntity[2];
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int k = 0; k < 2; k++) {
                DragonEntity d = ModEntities.dragonType(k == 0 ? DragonBreed.FIRE : DragonBreed.ICE).create(level, EntitySpawnReason.COMMAND);
                d.applyStage(DragonStage.ADULT, false);
                d.setHealth(d.getMaxHealth());
                d.removeAllGoals(goal -> true);
                RulerShowcase.place(level, d, new Vec3(OX + (k == 0 ? -16.0 : 16.0), stage.y + 27.0, OZ), k == 0 ? -90.0f : 90.0f, false);
                d.setFlying(true);
                d.setNoAi(true);
                pair[k] = d;
            }
        }));
        steps.add(RulerShowcase.at(stage, 6.0, 20.0, 27.0, 0.0, 25.0, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        int[] tick = {0};
        Vec3[] aim = {null};
        steps.add(Step.record("film_drachen_knaeuel", 210, minecraft -> {
            int t = tick[0]++;
            if (pair[1] == null) {
                return;
            }
            minecraft.getSingleplayerServer().execute(() -> {
                ServerLevel level = (ServerLevel) pair[0].level();
                if (t == 0) {
                    for (DragonEntity d : pair) {
                        d.setNoAi(false);
                        d.setFlying(true);
                    }
                }
                if (t < 60 && !pair[0].isLocked()) {
                    for (DragonEntity d : pair) {
                        d.setDeltaMovement(Vec3.directionFromRotation(0.0f, d.getYRot()).scale(0.62));
                    }
                    if (pair[0].distanceTo(pair[1]) < 6.4f) {
                        DragonGrapple.begin(pair[0], pair[1]);
                    }
                }
            });
            if (minecraft.level.getEntity(pair[0].getId()) instanceof DragonEntity a && minecraft.level.getEntity(pair[1].getId()) instanceof DragonEntity b) {
                Vec3 at = a.position().add(b.position()).scale(0.5).add(0.0, 2.0, 0.0);
                aim[0] = aim[0] == null ? at : aim[0].lerp(at, 0.3);
                double turn = t * 0.006;
                RulerShowcase.look(minecraft, new Vec3(OX + 6.0 + Math.sin(turn) * 6.0, Math.max(stage.y + 5.0, aim[0].y - 3.0), OZ + 24.0), aim[0]);
            }
        }));
    }

    /** Ein Drachenreiter stößt auf zwei Ritter herab. */
    static void rider(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        RealmWarriorEntity[] rider = {null};
        SoldierEntity[] foe = new SoldierEntity[2];
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            foe[0] = knight(level, new Vec3(OX - 2.0, stage.y, OZ + 6.0), 200.0f);
            foe[1] = knight(level, new Vec3(OX + 3.0, stage.y, OZ + 8.0), 160.0f);
            RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(WarriorRole.DRAGON_RIDER).get().create(level, EntitySpawnReason.EVENT);
            man.setRealm(Realm.DORNFELS);
            man.snapTo(OX - 30.0, stage.y + 16.0, OZ - 26.0, -50.0f, 0.0f);
            man.addTag("kaw_ruler_show");
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.EVENT, null);
            level.addFreshEntity(man);
            rider[0] = man;
        }));
        steps.add(RulerShowcase.at(stage, 14.0, 7.0, 20.0, -8.0, 9.0, -8.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.waitForChunks(1500));
        int[] tick = {0};
        Vec3[] aim = {null};
        Vec3[] eye = {null};
        steps.add(Step.record("film_drachenreiter", 300, minecraft -> {
            int t = tick[0]++;
            if (rider[0] == null) {
                return;
            }
            minecraft.getSingleplayerServer().execute(() -> {
                if (rider[0].getVehicle() instanceof DragonEntity d) {
                    LivingEntity at = foe[t / 90 % 2];
                    at.setHealth(at.getMaxHealth());
                    rider[0].setTarget(at);
                    if (t % 90 == 0) {
                        d.setTarget(at);
                    }
                }
            });
            if (rider[0].getVehicle() instanceof DragonEntity d && minecraft.level.getEntity(d.getId()) instanceof DragonEntity shown) {
                Vec3 at = shown.position().add(0.0, 3.0, 0.0);
                Vec3 center = new Vec3(OX, stage.y, OZ + 6.0);
                Vec3 away = at.subtract(center).multiply(1.0, 0.0, 1.0);
                away = away.lengthSqr() < 1.0 ? new Vec3(0.0, 0.0, 1.0) : away.normalize();
                Vec3 wanted = at.add(away.yRot(0.9f).scale(13.0)).add(0.0, 3.0, 0.0);
                wanted = new Vec3(wanted.x, Math.max(wanted.y, stage.y + 3.0), wanted.z);
                eye[0] = eye[0] == null ? wanted : eye[0].lerp(wanted, 0.06);
                aim[0] = aim[0] == null ? at : aim[0].lerp(at, 0.3);
                RulerShowcase.look(minecraft, eye[0], aim[0]);
            }
        }));
    }

    /** Raubzug: Ein Dorf, die Glocke läutet, die Leute rennen in die Häuser, zwei Ritter stellen sich ihm, am Ende trägt er ein Schaf davon. */
    static void raid(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        int x = OX + 900;
        int z = OZ + 40;
        BlockPos[] center = {null};
        DragonEntity[] who = {null};
        SoldierEntity[] foe = new SoldierEntity[2];
        steps.add(Step.command("tp @s " + x + " 90 " + z));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(62);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand("place structure minecraft:village_plains " + x + " " + (int) stage.y + " " + z)));
        steps.add(Step.waitTicks(100));
        steps.add(Step.server(level -> {
            BlockPos here = new BlockPos(x, (int) stage.y, z);
            BlockPos bell = here;
            double least = Double.MAX_VALUE;
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(-70, -8, -70), here.offset(70, 14, 70))) {
                if (pos.distSqr(here) < least && level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BELL)) {
                    least = pos.distSqr(here);
                    bell = pos.immutable();
                }
            }
            center[0] = bell;
            int people = 0;
            for (var villager : level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(center[0]).inflate(80.0))) {
                people++;
            }
            for (int i = people; i < 9; i++) {
                var villager = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
                villager.snapTo(center[0].getX() + 3.5 - i * 1.4, center[0].getY(), center[0].getZ() + 4.5 + i % 3, 0.0f, 0.0f);
                level.addFreshEntity(villager);
            }
            for (int i = 0; i < 5; i++) {
                var sheep = net.minecraft.world.entity.EntityTypes.SHEEP.create(level, EntitySpawnReason.COMMAND);
                sheep.snapTo(center[0].getX() - 9.5 + i * 1.6, center[0].getY(), center[0].getZ() + 11.5, 0.0f, 0.0f);
                level.addFreshEntity(sheep);
            }
            foe[0] = knight(level, Vec3.atBottomCenterOf(center[0].offset(4, 0, 7)), 180.0f);
            foe[1] = knight(level, Vec3.atBottomCenterOf(center[0].offset(-4, 0, 8)), 180.0f);
            foe[0].setNoAi(false);
            foe[1].setNoAi(false);
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] AUGE Dorf bei {}, {} Leute", center[0], people);
        }));
        steps.add(Step.once(minecraft -> {
            if (center[0] != null) {
                RulerShowcase.look(minecraft, Vec3.atCenterOf(center[0]).add(15.0, 10.0, 24.0), Vec3.atCenterOf(center[0]).add(0.0, 3.0, 0.0));
            }
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(3000));
        int[] tick = {0};
        Vec3[] aim = {null};
        Vec3[] eye = {null};
        steps.add(Step.record("film_wild_raubzug", 560, minecraft -> {
            if (center[0] == null) {
                return;
            }
            int t = tick[0]++;
            minecraft.getSingleplayerServer().execute(() -> {
                ServerLevel level = minecraft.getSingleplayerServer().overworld();
                if (t == 24) {
                    var lair = WildTestAccess.settle(level, center[0].offset(-700, 0, -160), DragonBreed.FIRE, false);
                    who[0] = WildTestAccess.raid(level, lair, center[0]);
                }
                for (SoldierEntity knight : foe) {
                    if (knight != null && knight.isAlive()) {
                        knight.setHealth(knight.getMaxHealth());
                    }
                }
            });
            Vec3 middle = Vec3.atCenterOf(center[0]);
            Vec3 at = middle.add(0.0, 3.0, 0.0);
            Vec3 wanted = middle.add(15.0, 10.0, 24.0);
            if (who[0] != null && minecraft.level.getEntity(who[0].getId()) instanceof DragonEntity shown) {
                Vec3 dragon = shown.position().add(0.0, 2.0, 0.0);
                at = dragon.lerp(middle, Math.min(0.35, dragon.distanceTo(middle) * 0.004));
                Vec3 away = dragon.subtract(middle).multiply(1.0, 0.0, 1.0);
                away = away.lengthSqr() < 4.0 ? new Vec3(0.4, 0.0, 0.9) : away.normalize();
                wanted = middle.subtract(away.yRot(0.5f).scale(24.0)).add(0.0, 11.0, 0.0);
            }
            eye[0] = eye[0] == null ? wanted : eye[0].lerp(wanted, 0.018);
            aim[0] = aim[0] == null ? at : aim[0].lerp(at, 0.14);
            RulerShowcase.look(minecraft, eye[0], aim[0]);
        }));
    }

    private static int i(DragonBreed breed) {
        return breed.ordinal();
    }

    private static Block land(DragonBreed breed) {
        return switch (breed) {
            case FIRE -> Blocks.COARSE_DIRT;
            case ICE, TWIN -> Blocks.SNOW_BLOCK;
            case WATER -> Blocks.SAND;
            default -> Blocks.GRASS_BLOCK;
        };
    }

    /** Baut den Hort und legt seinen Herrn schlafen. */
    static DragonEntity build(ServerLevel level, BlockPos origin, DragonBreed breed, boolean elder, boolean egg) {
        SitePiece piece = DragonCrag.sample(origin, breed, elder, egg);
        BoundingBox box = piece.getBoundingBox();
        for (int cx = (box.minX() >> 4) - 2; cx <= (box.maxX() >> 4) + 2; cx++) {
            for (int cz = (box.minZ() >> 4) - 2; cz <= (box.maxZ() >> 4) + 2; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-52, -3, -52), origin.offset(52, -1, 52))) {
            double far = Math.hypot(pos.getX() - origin.getX(), pos.getZ() - origin.getZ());
            if (far < 52.0) {
                level.setBlock(pos, land(breed).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), box, ChunkPos.containing(origin), origin);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, 0, -4), origin.offset(2, 6, 2))) {
            if (level.getBlockEntity(pos) instanceof WildLairBlockEntity core) {
                return core.call(level);
            }
        }
        return null;
    }
}
