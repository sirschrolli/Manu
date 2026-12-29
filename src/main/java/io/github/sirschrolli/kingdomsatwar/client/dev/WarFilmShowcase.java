package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Kurze Filme der neuen Truppen (seit 2.0), je Vorführung einer ({@code film_lager}, {@code film_marsch}, {@code film_plan}, {@code film_getuemmel},
 * {@code film_reiter}, {@code film_hunde}): eine Wiese mit Bäumen und sanften Hügeln am Rand, darauf Heere der Reiche. Jeder Spieltick ist
 * ein Bild ({@link Step#record}), so laufen sie in Echtzeit, egal wie langsam der Rechner zeichnet.
 */
final class WarFilmShowcase {
    private static final int OX = 1500;
    private static final int OZ = -1500;
    private static final int WIDE = 88;

    private WarFilmShowcase() {}

    /** Wo die Kamera steht und wohin sie blickt, wenn der Film zu {@code u} (0 bis 1) gelaufen ist. */
    private record View(Vec3 eye, Vec3 target) {}

    static void scene(Deque<Step> steps, String which) {
        int[] ground = {Integer.MIN_VALUE};
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_wardens false", "difficulty normal", "gamerule advance_time false",
                "weather clear", "gamemode spectator", "tp @s " + OX + " 100 " + OZ, "time set " + (which.equals("film_lager") ? "12500" : which.equals("film_marsch") ? "800" : "2600")}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(0.8);
            minecraft.options.fov().set(56);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> ground[0] = meadow(level, which.equals("film_lager"))));
        steps.add(Step.until(() -> ground[0] != Integer.MIN_VALUE, 2400));
        steps.add(Step.waitTicks(20));
        switch (which) {
            case "film_lager" -> camp(steps, ground);
            case "film_marsch" -> march(steps, ground);
            case "film_plan" -> plan(steps, ground);
            case "film_getuemmel" -> melee(steps, ground);
            case "film_reiter" -> riders(steps, ground);
            case "film_wagen" -> chariots(steps, ground);
            default -> hounds(steps, ground);
        }
    }

    // =====================================================================================
    // Die Filme
    // =====================================================================================

    /** Das Heerlager dreier Reiche in der Dämmerung: Die Kamera fliegt durch das Tor bis zum Feuer. */
    private static void camp(Deque<Step> steps, int[] ground) {
        double[] at = new double[4];
        boolean[] ready = {false};
        steps.add(Step.server(level -> {
            var player = level.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos banner = new BlockPos(OX, ground[0], OZ);
            BlockState lower = io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.TOWN_BANNER.get().defaultBlockState();
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            io.github.sirschrolli.kingdomsatwar.economy.town.TownManager.placeBanner(player, level, banner);
            var town = io.github.sirschrolli.kingdomsatwar.economy.town.Towns.of(level.getServer()).byOwner(player.getUUID());
            var war = io.github.sirschrolli.kingdomsatwar.war.WarPlans.force(level, player.getUUID(), town, List.of(Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS),
                    io.github.sirschrolli.kingdomsatwar.war.WarState.Stage.CAMP, 168);
            BlockPos camp = war.camp() == null ? banner : war.camp();
            at[0] = camp.getX() + 0.5 - OX;
            at[1] = camp.getZ() + 0.5 - OZ;
            at[2] = Math.atan2(-at[1], -at[0]);
            RandomSource random = RandomSource.create(5L);
            for (int i = 0; i < 260; i++) {
                int x = random.nextInt(2 * WIDE - 8) - WIDE + 4;
                int z = random.nextInt(2 * WIDE - 8) - WIDE + 4;
                double off = Math.hypot(x - at[0], z - at[1]);
                // vor dem Tor bleibt es frei
                double side = Math.abs((x - at[0]) * -Math.sin(at[2]) + (z - at[1]) * Math.cos(at[2]));
                boolean lane = (x - at[0]) * Math.cos(at[2]) + (z - at[1]) * Math.sin(at[2]) > 0.0 && side < 11.0;
                if (off > 21.0 && !lane && Math.hypot(x, z) > 12.0) {
                    tree(level, new BlockPos(OX + x, ground[0], OZ + z), random);
                }
            }
            ready[0] = true;
        }));
        steps.add(Step.until(() -> ready[0], 1200));
        steps.add(Step.waitTicks(40));
        film(steps, "film_lager", ground, 170, u -> {
            double run = 1.0 - Math.pow(1.0 - u, 1.6);
            double far = 33.0 - run * 28.5;
            double a = at[2] + Math.sin(u * Math.PI) * 0.12;
            Vec3 eye = new Vec3(at[0] + Math.cos(a) * far, 5.5 - Math.sin(Math.min(1.0, u * 1.35) * Math.PI * 0.5) * 3.0 + Math.max(0.0, u - 0.74) * 6.0, at[1] + Math.sin(a) * far);
            double look = at[2] + Math.PI - Math.max(0.0, u - 0.6) * 1.5;
            return new View(eye, new Vec3(at[0] + Math.cos(look) * 8.0, 2.6, at[1] + Math.sin(look) * 8.0));
        }, 30);
    }

    private static final List<WarriorRole> VAN = List.of(WarriorRole.KNIGHT, WarriorRole.CAPTAIN, WarriorRole.BANNERMAN, WarriorRole.KNIGHT);
    private static final List<WarriorRole> DRUMS = List.of(WarriorRole.FOOTMAN, WarriorRole.DRUMMER, WarriorRole.DRUMMER, WarriorRole.FOOTMAN);

    /** Ein Heer Eisenmarks auf dem Marsch: vorn Hauptmann und Banner, Trommler, Schilde, Piken, Doppelsöldner, Schützen; daneben Reiter und Hunde. */
    private static void march(Deque<Step> steps, int[] ground) {
        steps.add(Step.server(level -> {
            clear(level, ground[0]);
            List<List<WarriorRole>> rows = List.of(VAN, DRUMS, rank(WarriorRole.FOOTMAN), rank(WarriorRole.FOOTMAN), rank(WarriorRole.PIKEMAN), rank(WarriorRole.PIKEMAN), rank(WarriorRole.GREATSWORD),
                    rank(WarriorRole.HALBERDIER), rank(WarriorRole.CROSSBOWMAN), rank(WarriorRole.LONGBOWMAN));
            for (int r = 0; r < rows.size(); r++) {
                for (int c = 0; c < 4; c++) {
                    marcher(level, ground[0], rows.get(r).get(c), Realm.EISENMARK, (c - 1.5) * 1.5, -14.0 - r * 1.9);
                }
            }
            for (int i = 0; i < 4; i++) {
                marcher(level, ground[0], i % 2 == 0 ? WarriorRole.LANCER : WarriorRole.HORSE_ARCHER, Realm.EISENMARK, i < 2 ? -6.0 : 6.0, -16.0 - i % 2 * 5.0);
            }
            marcher(level, ground[0], WarriorRole.HOUND, Realm.EISENMARK, -4.2, -12.0).setVariant(0);
            marcher(level, ground[0], WarriorRole.HOUND, Realm.EISENMARK, 4.2, -12.6).setVariant(3);
        }));
        film(steps, "film_marsch", ground, 170, u -> {
            double z = -5.5 + u * 17.5;
            return new View(new Vec3(4.6 - u * 8.0, 1.5 + u * 1.5, z), new Vec3(-0.6 * (1.0 - u), 1.35, z - 8.0));
        }, 20);
    }

    /** Der Plan des Hauptmanns: aufstellen, vorrücken, stürmen. */
    private static void plan(Deque<Step> steps, int[] ground) {
        steps.add(Step.server(level -> {
            clear(level, ground[0]);
            army(level, ground[0], Realm.EISENMARK, 15.0, 180.0f, 22);
            army(level, ground[0], Realm.RABENSTEIN, -15.0, 0.0f, 22);
            fight(level, ground[0]);
        }));
        film(steps, "film_plan", ground, 180, u -> new View(new Vec3(15.0 - u * 3.5, 5.6 - u * 2.6, 23.0 - u * 17.0), new Vec3(-2.0 + u * 1.5, 1.2, 4.0 - u * 5.0)), 6);
    }

    /** Mitten im Gefecht. */
    private static void melee(Deque<Step> steps, int[] ground) {
        steps.add(Step.server(level -> {
            clear(level, ground[0]);
            army(level, ground[0], Realm.DORNFELS, 6.5, 180.0f, 20);
            army(level, ground[0], Realm.SILBERAU, -6.5, 0.0f, 20);
            fight(level, ground[0]);
        }));
        film(steps, "film_getuemmel", ground, 170, u -> {
            double a = Math.toRadians(20.0 + u * 95.0);
            double r = 11.0 - Math.sin(u * Math.PI) * 3.6;
            return new View(new Vec3(Math.cos(a) * r, 2.2 + u * 0.8, Math.sin(a) * r), new Vec3(0.0, 1.2, 0.0));
        }, 50);
    }

    /** Reiter brechen in eine Reihe ein. */
    private static void riders(Deque<Step> steps, int[] ground) {
        steps.add(Step.server(level -> {
            clear(level, ground[0]);
            for (int i = 0; i < 7; i++) {
                man(level, ground[0], i == 3 ? WarriorRole.CAPTAIN : i % 3 == 0 ? WarriorRole.PIKEMAN : WarriorRole.FOOTMAN, Realm.RABENSTEIN, (i - 3) * 1.7, 4.0, 180.0f);
                man(level, ground[0], i % 2 == 0 ? WarriorRole.ARCHER : WarriorRole.HALBERDIER, Realm.RABENSTEIN, (i - 3) * 1.7, 7.0, 180.0f);
            }
            for (int i = 0; i < 6; i++) {
                man(level, ground[0], i % 3 == 2 ? WarriorRole.HORSE_ARCHER : WarriorRole.LANCER, Realm.DORNFELS, (i - 2.5) * 2.4, -30.0 - Math.abs(i - 2.5) * 1.6, 0.0f);
            }
            fight(level, ground[0]);
        }));
        film(steps, "film_reiter", ground, 160, u -> new View(new Vec3(8.5 - u * 3.0, 1.7 + u * 1.4, 1.5 + u * 2.0), new Vec3(-0.5, 1.6, -13.0 * (1.0 - Mth.smoothstep(Mth.clamp((float) u * 1.5f, 0.0f, 1.0f))))), 8);
    }

    /** Drei Streitwagen: Die Rosse steigen, dann brechen sie durch die Reihe und wenden in weitem Bogen. */
    private static void chariots(Deque<Step> steps, int[] ground) {
        steps.add(Step.server(level -> {
            clear(level, ground[0]);
            for (int i = 0; i < 9; i++) {
                man(level, ground[0], i == 4 ? WarriorRole.CAPTAIN : i % 2 == 0 ? WarriorRole.FOOTMAN : WarriorRole.HALBERDIER, Realm.RABENSTEIN, (i - 4) * 1.9, 6.0, 180.0f);
            }
            for (int i = 0; i < 3; i++) {
                man(level, ground[0], WarriorRole.CHARIOT, Realm.DORNFELS, (i - 1) * 6.5, -25.0 - Math.abs(i - 1) * 3.0, 0.0f).setVariant(i == 1 ? 0 : i + 1);
            }
            fight(level, ground[0]);
        }));
        // die Kamera fährt neben dem mittleren Wagen mit, bis er in die Reihe bricht, dann bleibt sie stehen und folgt ihm mit dem Blick
        Vec3[] eye = {new Vec3(7.0, 1.7, -19.0)};
        Vec3[] look = {new Vec3(0.0, 1.5, -25.0)};
        int[] frame = {0};
        steps.add(Step.once(minecraft -> camera(minecraft, ground[0], new View(eye[0], look[0]))));
        steps.add(Step.waitTicks(3));
        steps.add(Step.waitForChunks(100));
        steps.add(Step.record("film_wagen", 230, minecraft -> {
            Vec3 lead = null;
            for (net.minecraft.world.entity.Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.WarChariotEntity wagon && wagon.variant() == 0) {
                    lead = wagon.position().subtract(OX, ground[0], OZ);
                }
            }
            if (lead != null) {
                look[0] = look[0].lerp(lead.add(0.0, 1.5, 0.0), 0.30);
                if (frame[0] < 86) {
                    eye[0] = eye[0].lerp(new Vec3(lead.x + 7.0, 1.7, Math.min(2.0, lead.z + 6.5)), 0.13);
                }
            }
            if (frame[0] >= 86) {
                eye[0] = eye[0].add(0.0, 0.012, 0.0);
            }
            frame[0]++;
            camera(minecraft, ground[0], new View(eye[0], look[0]));
        }));
    }

    /** Die Hunde: Sie laufen mit, umkreisen, springen und verbeißen sich. */
    private static void hounds(Deque<Step> steps, int[] ground) {
        steps.add(Step.server(level -> {
            clear(level, ground[0]);
            for (int i = 0; i < 4; i++) {
                man(level, ground[0], WarriorRole.HOUND, i < 2 ? Realm.EISENMARK : Realm.DORNFELS, -17.0 - i % 2 * 1.6, (i - 1.5) * 1.8, -90.0f).setVariant(i);
            }
            for (int i = 0; i < 3; i++) {
                Mob soldier = ModEntities.SOLDIERS.get(i == 1 ? io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType.SWORDSMAN : io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType.KNIGHT)
                        .get().create(level, EntitySpawnReason.COMMAND);
                soldier.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
                soldier.setHealth(200.0f);
                soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(soldier.blockPosition()), EntitySpawnReason.COMMAND, null);
                place(level, soldier, new Vec3(OX + 1.5, ground[0], OZ + (i - 1) * 2.6), 90.0f);
            }
            AABB box = box(ground[0]);
            List<Mob> prey = new ArrayList<>(level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity.class, box));
            int next = 0;
            for (RealmWarriorEntity hound : level.getEntitiesOfClass(RealmWarriorEntity.class, box)) {
                hound.setTarget(prey.get(next++ % prey.size()));
            }
        }));
        film(steps, "film_hunde", ground, 170, u -> {
            float run = Mth.smoothstep(Mth.clamp((float) u * 2.6f, 0.0f, 1.0f));
            return new View(new Vec3(-10.0 + run * 9.5, 1.5 + u * 1.4, 9.4 + u * 1.2), new Vec3(-13.0 + run * 13.6, 0.8, 0.0));
        }, 4);
    }

    /** Der Film: erst laufen {@code warmup} Ticks ohne Bild, dann ist jeder Tick eins. */
    private static void film(Deque<Step> steps, String name, int[] ground, int frames, DoubleFunction<View> path, int warmup) {
        int[] frame = {0};
        steps.add(Step.once(minecraft -> camera(minecraft, ground[0], path.apply(0.0))));
        steps.add(Step.waitTicks(warmup));
        steps.add(Step.waitForChunks(warmup > 0 ? 100 : 400));
        steps.add(Step.record(name, frames, minecraft -> camera(minecraft, ground[0], path.apply(frame[0]++ / (double) (frames - 1)))));
    }

    private static void camera(net.minecraft.client.Minecraft minecraft, int ground, View view) {
        Vec3 d = view.target.subtract(view.eye);
        double yaw = Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0;
        double pitch = -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.3f %.3f", OX + view.eye.x, ground + view.eye.y - 1.62, OZ + view.eye.z, yaw, pitch));
    }

    // =====================================================================================
    // Heere
    // =====================================================================================

    private static List<WarriorRole> rank(WarriorRole role) {
        return List.of(role, role, role, role);
    }

    private static final List<WarriorRole> ARMY = List.of(WarriorRole.CAPTAIN, WarriorRole.BANNERMAN, WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.PIKEMAN, WarriorRole.HALBERDIER,
            WarriorRole.GREATSWORD, WarriorRole.KNIGHT, WarriorRole.BERSERKER, WarriorRole.FOOTMAN, WarriorRole.ARCHER, WarriorRole.LONGBOWMAN, WarriorRole.CROSSBOWMAN, WarriorRole.PAVISIER,
            WarriorRole.DRUMMER, WarriorRole.HEALER, WarriorRole.FIREPOT, WarriorRole.BATTLEMAGE, WarriorRole.LANCER, WarriorRole.HORSE_ARCHER, WarriorRole.GUARD, WarriorRole.HOUND);

    private static void army(ServerLevel level, int ground, Realm realm, double z, float yaw, int size) {
        int behind = z > 0.0 ? 1 : -1;
        int front = 0;
        int back = 0;
        for (int i = 0; i < size; i++) {
            WarriorRole role = ARMY.get(i % ARMY.size());
            boolean far = role.ranged() || role.support();
            int n = far ? back++ : front++;
            double x = (n % 2 == 0 ? 1 : -1) * (n + 1) / 2 * 1.6;
            man(level, ground, role, realm, x, z + (far ? behind * 3.4 : 0.0), yaw);
        }
    }

    private static RealmWarriorEntity marcher(ServerLevel level, int ground, WarriorRole role, Realm realm, double x, double z) {
        RealmWarriorEntity man = man(level, ground, role, realm, x, z, 0.0f);
        man.joinRaid(RealmWarriorEntity.PATROL, BlockPos.containing(OX + x, ground, OZ + z + 70.0));
        return man;
    }

    private static RealmWarriorEntity man(ServerLevel level, int ground, WarriorRole role, Realm realm, double x, double z, float yaw) {
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.COMMAND);
        man.setRealm(realm);
        man.snapTo(OX + x, ground, OZ + z, yaw, 0.0f);
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.EVENT, null);
        man.setRealm(realm);
        place(level, man, new Vec3(OX + x, ground, OZ + z), yaw);
        if (man.getVehicle() instanceof Mob horse) {
            horse.snapTo(OX + x, ground, OZ + z, yaw, 0.0f);
            horse.setYBodyRot(yaw);
            horse.setYHeadRot(yaw);
        }
        return man;
    }

    private static void place(ServerLevel level, Mob mob, Vec3 at, float yaw) {
        mob.setPersistenceRequired();
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        level.addFreshEntity(mob);
    }

    private static AABB box(int ground) {
        return new AABB(OX - WIDE, ground - 10, OZ - WIDE, OX + WIDE, ground + 40, OZ + WIDE);
    }

    private static void fight(ServerLevel level, int ground) {
        List<RealmWarriorEntity> all = level.getEntitiesOfClass(RealmWarriorEntity.class, box(ground));
        for (RealmWarriorEntity man : all) {
            all.stream().filter(other -> other.realm() != man.realm()).min(Comparator.comparingDouble(man::distanceToSqr)).ifPresent(man::setTarget);
        }
    }

    private static void clear(ServerLevel level, int ground) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, box(ground), e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
            e.discard();
        }
    }

    // =====================================================================================
    // Die Wiese
    // =====================================================================================

    /** Eine Wiese mit Gras und Blumen, am Rand sanfte Hügel mit Bäumen: Gibt die Höhe zurück, auf der man in der Mitte steht. */
    private static int meadow(ServerLevel level, boolean flat) {
        for (int cx = (OX - WIDE) >> 4; cx <= (OX + WIDE) >> 4; cx++) {
            for (int cz = (OZ - WIDE) >> 4; cz <= (OZ + WIDE) >> 4; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
            }
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, OX, OZ);
        RandomSource random = RandomSource.create(77L);
        BlockState[] flowers = {Blocks.DANDELION.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState()};
        List<BlockPos> trees = new ArrayList<>();
        for (int x = -WIDE; x <= WIDE; x++) {
            for (int z = -WIDE; z <= WIDE; z++) {
                double r = Math.sqrt(x * x + z * z);
                double wave = Math.sin(x * 0.07 + 1.0) * Math.cos(z * 0.06) * 2.2 + Math.sin((x + z) * 0.045) * 1.6 + 2.6;
                int high = flat ? 0 : (int) Math.round(Mth.clamp((r - 40.0) / 38.0, 0.0, 1.0) * Math.max(0.0, wave) * 1.7);
                for (int dy = -3; dy <= high; dy++) {
                    level.setBlock(new BlockPos(OX + x, y + dy - 1, OZ + z), dy == high ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                BlockPos top = new BlockPos(OX + x, y + high, OZ + z);
                double roll = random.nextDouble();
                if (roll < 0.2) {
                    level.setBlock(top, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (roll < 0.225) {
                    level.setBlock(top, flowers[random.nextInt(flowers.length)], Block.UPDATE_CLIENTS);
                } else if (!flat && r > 46.0 && r < WIDE - 5 && roll > 0.975) {
                    trees.add(top);
                }
            }
        }
        for (BlockPos at : trees) {
            tree(level, at, random);
        }
        return y;
    }

    private static void tree(ServerLevel level, BlockPos at, RandomSource random) {
        int trunk = 4 + random.nextInt(4);
        BlockState log = (random.nextInt(4) == 0 ? Blocks.BIRCH_LOG : Blocks.OAK_LOG).defaultBlockState();
        BlockState leaves = (log.is(Blocks.BIRCH_LOG) ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT, true);
        double size = 2.3 + random.nextDouble() * 0.9;
        for (int x = -3; x <= 3; x++) {
            for (int y = -2; y <= 3; y++) {
                for (int z = -3; z <= 3; z++) {
                    if (Math.sqrt(x * x + y * y * 1.3 + z * z) < size - random.nextDouble() * 0.5) {
                        BlockPos pos = at.offset(x, trunk + y, z);
                        if (level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, leaves, Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
        for (int y = 0; y <= trunk; y++) {
            level.setBlock(at.above(y), log, Block.UPDATE_CLIENTS);
        }
    }
}
