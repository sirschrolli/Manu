package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCollapse;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonStyle;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.JackalWardenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.SandPharaohEntity;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.TrapTemple;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Das Sandgrab im Bild ({@code sandgrab}, 3.3.3): der Schlund in der Wüste, drinnen die drei Bauweisen – eine Halle der Pharaonen, eine
 * Grabkammer im roten Sandstein, die Galerie der Hieroglyphen –, die Skarabäengrube voller Treibsand (Falko steckt bis zum Bauch darin,
 * Skarabäen und ein Sandgeist kommen), der Schakalwächter und der Sandpharao, wach und mit ihren Leisten, im Fallentempel der Treibsand
 * am Anfang des Pfeilgangs, und die Beute: der Chepesch in der Hand, das Skarabäus-Amulett, die Trophäe – und die rote Sanduhr mit den
 * zehn Minuten nach dem Sieg.
 */
final class SandTombShowcase {
    /** Der Schlund in der Oberwelt (hoch über dem Land) und der Fallentempel daneben. */
    private static final BlockPos GATE = new BlockPos(7300, 150, -8900);
    private static final BlockPos TEMPLE = new BlockPos(7300, 150, -8700);
    /** Die Nummern der vorgeführten Dungeons: A (mit Gegnern, Wächter und Endgegner), B (Rotsandgruft), C (Pharaonenhalle). */
    private static final int A = 993;
    private static final int B = 994;
    private static final int C = 995;

    private SandTombShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        final long[] seeds = new long[3];
        final DungeonPlan[] plans = new DungeonPlan[3];
        volatile DungeonWorlds.Dungeon full;
        volatile JackalWardenEntity jackal;
        volatile SandPharaohEntity pharaoh;
        volatile ServerPlayer brunhild;
        volatile ServerPlayer falko;
    }

    static void sandgrab(Deque<Step> steps) {
        Stage stage = new Stage();
        // die Samen: A mit möglichst wenigen Ebenen und einer Skarabäengrube oben, B eine Rotsandgruft mit Grabkammer, C eine
        // Pharaonenhalle mit Hieroglyphengalerie und Halle
        stage.seeds[0] = pick(-1, 6, false, 3);
        stage.seeds[1] = pick(1, 0, false, 0);
        stage.seeds[2] = pick(2, 4, true, 0);
        for (int k = 0; k < 3; k++) {
            stage.plans[k] = DungeonPlan.of(stage.seeds[k]);
        }
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 9500", "weather clear",
                "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (GATE.getX() + 2000) + " " + (GATE.getY() + 6) + " " + GATE.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            long started = System.currentTimeMillis();
            try {
                build(level, stage);
                KingdomsAtWar.LOGGER.info("[Showcase] Sandgrab gebaut: {} ms", System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Sandgrab: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(40));

        // ---- der Schlund in der Wüste
        shot(steps, "sandgrab_schlund", "execute in minecraft:overworld run tp @s " + look(new Vec3(GATE.getX() + 10.5, GATE.getY() + 5.0,
                GATE.getZ() + 17.5), new Vec3(GATE.getX() + 0.5, GATE.getY() + 3.0, GATE.getZ() - 1.5)), 60);
        shot(steps, "sandgrab_schlund_nah", "execute in minecraft:overworld run tp @s " + look(new Vec3(GATE.getX() - 6.5, GATE.getY() + 3.2,
                GATE.getZ() + 10.5), new Vec3(GATE.getX() + 0.5, GATE.getY() + 2.4, GATE.getZ() - 1.0)), 25);

        // ---- die drei Bauweisen
        String dim = DungeonTheme.TOMB.level().identifier().toString();
        DungeonPlan planC = stage.plans[2];
        Room hall = first(planC, Kind.HALL, -1, false);
        if (hall != null) {
            shot(steps, "sandgrab_halle", along(dim, C, hall), 40);
        }
        Room gallery = first(planC, Kind.CHAMBER, 4, false);
        if (gallery != null) {
            shot(steps, "sandgrab_hieroglyphen", cell(dim, C, gallery, 12.8, 3.0, 1.6, 2.5, 1.4, 11.0), 30);
        }
        Room burial = first(stage.plans[1], Kind.CHAMBER, 0, true);
        if (burial != null) {
            shot(steps, "sandgrab_grabkammer", cell(dim, B, burial, 7.0, 4.0, 13.2, 7.0, 0.8, 6.0), 40);
            shot(steps, "sandgrab_grabkammer2", cell(dim, B, burial, 1.6, 3.6, 1.6, 8.0, 0.6, 8.0), 25);
        }

        // ---- die Skarabäengrube: Falko steckt im Treibsand, Skarabäen und ein Sandgeist kommen
        Room pit = first(stage.plans[0], Kind.CHAMBER, 6, false);
        if (pit != null) {
            steps.add(Step.server(level -> stagePit(level, stage, pit)));
            double c = pit.form.center ? 3.5 : 7.0;
            shot(steps, "sandgrab_skarabaeen", cell(dim, A, pit, c - 4.6, 3.3, c + 5.4, c, 0.3, c - 0.2), 40);
            shot(steps, "sandgrab_skarabaeen2", cell(dim, A, pit, c + 5.0, 2.6, c + 3.6, c - 0.4, 0.6, c - 0.2), 25);
        }

        // ---- der Schakalwächter, wach und mit Leiste – dann seine Kunst
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> stageBoss(level, stage, stage.jackal, 0)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("sandgrab_schakal"));
        steps.add(Step.server(level -> art(level, stage.jackal, "judgement", stage.brunhild)));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("sandgrab_schakal_kunst"));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("sandgrab_schakal_kunst2"));

        // ---- der Sandpharao in seiner Halle – dann die Sandsäulen
        steps.add(Step.server(level -> {
            if (stage.jackal != null) {
                stage.jackal.discard();
            }
            stageBoss(level, stage, stage.pharaoh, stage.plans[0].floors - 1);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("sandgrab_pharao"));
        steps.add(Step.server(level -> art(level, stage.pharaoh, "sand_pillars", stage.falko)));
        steps.add(Step.waitTicks(14));
        steps.add(Step.screenshot("sandgrab_pharao_kunst"));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("sandgrab_pharao_kunst2"));

        // ---- die Beute: der Pharao ist gefallen – Trophäe, Chepesch, Amulett, und die rote Sanduhr mit den zehn Minuten
        steps.add(Step.server(level -> loot(level, stage)));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("sandgrab_beute"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("sandgrab_beute_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("sandgrab_beute_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));

        // ---- der Fallentempel: Treibsand am Anfang des Pfeilgangs (Brunhild steckt darin)
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.server(level -> temple(level, stage)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("sandgrab_tempel_treibsand"));
        steps.add(Step.server(level -> {
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                if (guest != null) {
                    ShowcaseGuest.leave(level, guest);
                }
            }
        }));
        steps.add(Step.quit());
    }

    private static void shot(Deque<Step> steps, String name, String command, int wait) {
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(command)));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    /**
     * Ein Samen fürs Sandgrab: in der Bauweise {@code build} (−1: egal), oben eine Kammer mit Einrichtung {@code furnish} (nicht in der
     * Mitte bebaut), {@code hall}: dazu eine Halle; höchstens {@code maxFloors} Ebenen (0: egal).
     */
    private static long pick(int build, int furnish, boolean hall, int maxFloors) {
        long best = 0x3330_0000L;
        int bestFloors = Integer.MAX_VALUE;
        for (int k = 0; k < 20000; k++) {
            long seed = 0x3330_0000L + (build + 2) * 1_000_003L + k * 7919L;
            if (build >= 0 && DungeonStyle.buildOf(seed) != build) {
                continue;
            }
            DungeonPlan plan = DungeonPlan.of(seed);
            if (plan.grid > 13 || maxFloors > 0 && plan.floors > maxFloors) {
                continue;
            }
            if (first(plan, Kind.CHAMBER, furnish, true) == null || hall && first(plan, Kind.HALL, -1, false) == null) {
                continue;
            }
            if (maxFloors == 0) {
                return seed;
            }
            if (plan.floors < bestFloors) {
                bestFloors = plan.floors;
                best = seed;
                if (plan.floors <= 2) {
                    return seed;
                }
            }
        }
        return best;
    }

    /** Der erste Raum dieser Art auf der obersten Ebene ({@code furnish} ≥ 0: mit dieser Einrichtung; {@code open}: ohne Mittelbau). */
    private static Room first(DungeonPlan plan, Kind kind, int furnish, boolean open) {
        for (Room room : plan.rooms(0)) {
            if (room.kind != kind || room.cells() != 1 && kind == Kind.CHAMBER) {
                continue;
            }
            if (furnish >= 0 && Math.floorMod(room.furnish, DungeonForms.furnishings(kind)) != furnish) {
                continue;
            }
            if (open && room.form.center) {
                continue;
            }
            return room;
        }
        return null;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel overworld, Stage stage) {
        // der Schlund: ein Streifen Wüste, darauf das Tor mit Obelisken, Laternen und Krügen
        fill(overworld, GATE.offset(-34, -6, -30), GATE.offset(34, -2, 30), Blocks.SANDSTONE.defaultBlockState());
        fill(overworld, GATE.offset(-34, -1, -30), GATE.offset(34, -1, 30), Blocks.SAND.defaultBlockState());
        fill(overworld, GATE.offset(-34, 0, -30), GATE.offset(34, 20, 30), Blocks.AIR.defaultBlockState());
        SitePiece gate = SiteSamples.dungeon(GATE, DungeonTheme.TOMB);
        gate.postProcess(overworld, overworld.structureManager(), overworld.getChunkSource().getGenerator(), overworld.getRandom(),
                BoundingBox.fromCorners(GATE.offset(-18, -12, -26), GATE.offset(18, 16, 16)), ChunkPos.containing(GATE), GATE);
        // ringsum ein paar Kakteen und tote Büsche
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(3303L);
        for (int k = 0; k < 40; k++) {
            int x = random.nextInt(66) - 33;
            int z = random.nextInt(58) - 29;
            if (Math.abs(x) < 15 && z > -24 && z < 14) {
                continue;
            }
            BlockPos at = GATE.offset(x, 0, z);
            if (!overworld.getBlockState(at).isAir() || !overworld.getBlockState(at.below()).is(Blocks.SAND)) {
                continue;
            }
            if (random.nextInt(3) == 0) {
                for (int y = 0; y < 1 + random.nextInt(3); y++) {
                    overworld.setBlock(at.above(y), Blocks.CACTUS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            } else {
                overworld.setBlock(at, Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // der Fallentempel daneben (auf festem Sandstein)
        BoundingBox all = BoundingBox.fromCorners(TEMPLE.offset(-30, -17, -38), TEMPLE.offset(31, 24, 41));
        fill(overworld, new BlockPos(all.minX(), all.minY(), all.minZ()), new BlockPos(all.maxX(), TEMPLE.getY() - 2, all.maxZ()),
                Blocks.SANDSTONE.defaultBlockState());
        fill(overworld, new BlockPos(all.minX(), TEMPLE.getY() - 1, all.minZ()), new BlockPos(all.maxX(), TEMPLE.getY() - 1, all.maxZ()),
                Blocks.SAND.defaultBlockState());
        fill(overworld, new BlockPos(all.minX(), TEMPLE.getY(), all.minZ()), new BlockPos(all.maxX(), all.maxY(), all.maxZ()),
                Blocks.AIR.defaultBlockState());
        SitePiece temple = SiteSamples.trapTemple(TEMPLE);
        temple.postProcess(overworld, overworld.structureManager(), overworld.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(5),
                all, ChunkPos.containing(TEMPLE), TEMPLE);

        List<CompletableFuture<?>> pending = new ArrayList<>();
        lightOf(overworld, GATE, 40, pending);
        lightOf(overworld, TEMPLE, 48, pending);
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), DungeonTheme.TOMB);
        if (realm == null) {
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        int[] indices = {A, B, C};
        for (int k = 0; k < 3; k++) {
            DungeonWorlds.Dungeon dungeon = worlds.createAt(indices[k], overworld.dimension(), GATE.offset(200 + k * 40, 0, 0), DungeonTheme.TOMB,
                    stage.seeds[k], DungeonBane.CAT_EYES);
            DungeonPlan plan = dungeon.plan();
            if (k == 0) {
                // mit allem: Gegner, Wächter, Endgegner (die gewöhnlichen Gegner gehen wieder)
                DungeonWorlds.build(realm, dungeon, plan.floors - 1);
                stage.full = dungeon;
            } else {
                DungeonWorlds.buildBare(realm, dungeon, 0);
            }
            BlockPos corner = DungeonRealm.corner(dungeon.index());
            int half = plan.grid * DungeonRealm.CELL / 2;
            lightOf(realm, corner.offset(half, DungeonRealm.TOP_Y, half), half + 8, pending);
            KingdomsAtWar.LOGGER.info("[Showcase] Sandgrab {}: Bauweise {}, {}", dungeon.index(), DungeonStyle.buildOf(stage.seeds[k]), plan.describe());
        }
        worlds.save(overworld.getServer());
        DungeonWorlds.Dungeon full = stage.full;
        if (full != null) {
            BlockPos corner = DungeonRealm.corner(full.index());
            int size = full.plan().grid * DungeonRealm.CELL;
            AABB box = new AABB(corner.getX(), DungeonRealm.floorY(full.plan().floors - 1) - 8, corner.getZ(), corner.getX() + size + 1,
                    DungeonRealm.floorY(0) + 20, corner.getZ() + size + 1);
            for (Mob mob : realm.getEntitiesOfClass(Mob.class, box)) {
                if (mob instanceof JackalWardenEntity jackal && stage.jackal == null) {
                    stage.jackal = jackal;
                } else if (mob instanceof SandPharaohEntity pharaoh && stage.pharaoh == null) {
                    stage.pharaoh = pharaoh;
                } else if (mob.entityTags().contains(DungeonFurnisher.MOB_TAG) && !mob.entityTags().contains(DungeonFurnisher.BOSS_TAG)) {
                    mob.discard();
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Sandgrab: Schakal {}, Pharao {}", stage.jackal, stage.pharaoh);
            Vec3 arrival = Vec3.atBottomCenterOf(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder.arrival(full.index(), full.plan()));
            stage.brunhild = ShowcaseGuest.join(realm, "Brunhild", arrival.add(1.5, 0.0, 2.0), 0.0f, new ItemStack(DungeonSpoils.KHOPESH.get()),
                    GameType.SURVIVAL);
            stage.falko = ShowcaseGuest.join(realm, "Falko", arrival.add(-1.5, 0.0, 2.0), 0.0f, new ItemStack(Items.BOW), GameType.SURVIVAL);
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                guest.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 900, 4, false, false));
                guest.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
                guest.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** In der Skarabäengrube: Falko bis zum Bauch im Treibsand, vier Skarabäen, ein Sandgeist und eine Mumie. */
    private static void stagePit(ServerLevel level, Stage stage, Room pit) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.TOMB);
        if (realm == null) {
            return;
        }
        BlockPos corner = DungeonRealm.corner(A);
        double x0 = corner.getX() + pit.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + pit.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(pit.floor);
        double c = pit.form.center ? 3.5 : 7.0;
        if (stage.falko != null) {
            place(realm, stage.falko, new Vec3(x0 + c + 0.3, y0 - 0.95, z0 + c + 0.6), 150.0f);
            stage.falko.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        }
        spawn(realm, ModEntities.SCARAB::get, new Vec3(x0 + c - 1.4, y0, z0 + c - 1.0), 40.0f);
        spawn(realm, ModEntities.SCARAB::get, new Vec3(x0 + c + 1.2, y0, z0 + c - 1.3), 200.0f);
        spawn(realm, ModEntities.SCARAB::get, new Vec3(x0 + c - 1.6, y0 + 0.5, z0 + c + 1.9), 120.0f);
        spawn(realm, ModEntities.SCARAB::get, new Vec3(x0 + c + 2.6, y0 + 0.5, z0 + c + 0.4), 260.0f);
        spawn(realm, ModEntities.SAND_WRAITH::get, new Vec3(x0 + c + 0.2, y0, z0 + c - 3.6), 10.0f);
        spawn(realm, ModEntities.HUSK::get, new Vec3(x0 + c - 4.2, y0, z0 + c - 2.2), 60.0f);
        tp(level, self(level, stage), new Vec3(x0 + c - 4.6, y0 + 3.3, z0 + c + 5.4), new Vec3(x0 + c, y0 + 0.3, z0 + c - 0.2));
    }

    /** Ein Wesen ohne eigenen Willen, mit Blick nach {@code yaw}. */
    private static void spawn(ServerLevel realm, Supplier<? extends EntityType<? extends Mob>> type, Vec3 at, float yaw) {
        Mob mob = type.get().create(realm, EntitySpawnReason.COMMAND);
        if (mob == null) {
            return;
        }
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        realm.addFreshEntity(mob);
    }

    /** Ein Endgegner erwacht; die beiden Gefährten stehen vor ihm, die Kamera hinter ihnen. */
    private static void stageBoss(ServerLevel level, Stage stage, Mob boss, int floor) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.TOMB);
        if (realm == null || boss == null || stage.full == null) {
            return;
        }
        DungeonPlan plan = stage.full.plan();
        Room room = plan.lair(floor);
        BlockPos corner = DungeonRealm.corner(A);
        Vec3 at = boss.position();
        Vec3 dir;
        if (room != null) {
            double cx = corner.getX() + (room.i0 + room.i1 + 1) * DungeonRealm.CELL / 2.0;
            double cz = corner.getZ() + (room.j0 + room.j1 + 1) * DungeonRealm.CELL / 2.0;
            dir = new Vec3(cx - at.x, 0.0, cz - at.z);
        } else {
            dir = Vec3.directionFromRotation(0.0f, boss.getYRot());
        }
        dir = dir.lengthSqr() < 4.0 ? Vec3.directionFromRotation(0.0f, boss.getYRot()) : dir.normalize();
        Vec3 side = new Vec3(dir.z, 0.0, -dir.x);
        float toBoss = (float) (Math.atan2(dir.z, dir.x) * 180.0 / Math.PI) + 90.0f;
        place(realm, stage.brunhild, at.add(dir.scale(4.0)).add(side.scale(1.4)), toBoss);
        place(realm, stage.falko, at.add(dir.scale(4.6)).add(side.scale(-1.6)), toBoss);
        if (stage.falko != null) {
            stage.falko.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        }
        boss.setYRot(toBoss + 180.0f);
        boss.setYHeadRot(toBoss + 180.0f);
        boss.setYBodyRot(toBoss + 180.0f);
        if (boss instanceof MiniBoss mini) {
            mini.miniBoss().wake(realm, stage.brunhild);
        }
        double distance = boss instanceof SandPharaohEntity ? 10.5 : 8.5;
        double lift = boss instanceof SandPharaohEntity ? 4.2 : 3.4;
        tp(level, self(level, stage), at.add(dir.scale(distance)).add(side.scale(0.6)).add(0.0, lift, 0.0),
                at.add(0.0, boss instanceof SandPharaohEntity ? 2.2 : 1.6, 0.0));
    }

    /** Eine Kunst des Endgegners gegen einen der Gefährten. */
    private static void art(ServerLevel level, Mob boss, String id, ServerPlayer target) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.TOMB);
        if (realm != null && boss instanceof MiniBoss mini && target != null) {
            boolean ok = mini.miniBoss().force(realm, id, target);
            KingdomsAtWar.LOGGER.info("[Showcase] Sandgrab: {} wirkt {}: {}", boss.getName().getString(), id, ok);
        }
    }

    /**
     * Der Pharao ist gefallen: Die zehn Minuten laufen (rote Sanduhr), auf dem Boden steht seine Trophäe, und Dev hält den Chepesch und
     * das Skarabäus-Amulett.
     */
    private static void loot(ServerLevel level, Stage stage) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.TOMB);
        if (realm == null || stage.full == null) {
            return;
        }
        Vec3 at = stage.pharaoh != null ? stage.pharaoh.position() : Vec3.atBottomCenterOf(DungeonRealm.cellCenter(A, stage.full.plan().floors - 1, 1, 1));
        Vec3 dir = Vec3.directionFromRotation(0.0f, stage.pharaoh != null ? stage.pharaoh.getYRot() : 0.0f);
        if (stage.pharaoh != null) {
            stage.pharaoh.discard();
        }
        DungeonCollapse.conquered(realm, stage.full);
        // die Trophäe dort, wo er stand, zum Betrachter gedreht
        BlockPos spot = BlockPos.containing(at);
        Direction facing = Direction.getApproximateNearest(dir.x, 0.0, dir.z);
        realm.setBlock(spot, DungeonSpoils.SAND_PHARAOH_TROPHY.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing),
                Block.UPDATE_ALL);
        ServerPlayer self = self(level, stage);
        self.setGameMode(GameType.SURVIVAL);
        self.getInventory().clearContent();
        self.removeAllEffects();
        self.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
        self.getAbilities().mayfly = true;
        self.getAbilities().flying = true;
        self.onUpdateAbilities();
        self.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DungeonSpoils.KHOPESH.get()));
        self.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AccessoryItems.get(Accessory.SCARAB_AMULET)));
        self.getInventory().add(new ItemStack(DungeonSpoils.SAND_PHARAOH_TROPHY.get()));
        Vec3 eye = at.add(dir.scale(3.6)).add(0.0, 1.62, 0.0);
        tp(level, self, eye, at.add(0.0, 0.5, 0.0));
        // die Gefährten ein Stück weiter weg (sie stören den Blick nicht)
        place(realm, stage.brunhild, at.add(dir.scale(3.0)).add(new Vec3(dir.z, 0.0, -dir.x).scale(2.4)), 0.0f);
        place(realm, stage.falko, at.add(dir.scale(3.4)).add(new Vec3(dir.z, 0.0, -dir.x).scale(-2.6)), 0.0f);
    }

    /** Im Fallentempel: Brunhild steckt in der Treibsandverwehung am Anfang des Pfeilgangs; der Blick aus dem Durchgang der Vorhalle. */
    private static void temple(ServerLevel level, Stage stage) {
        ServerPlayer self = self(level, stage);
        self.setGameMode(GameType.SPECTATOR);
        int w = TrapTemple.W;
        Vec3 sand = new Vec3(TEMPLE.getX() - 10.6, TEMPLE.getY() + w - 0.9, TEMPLE.getZ() - 3.6);
        if (stage.brunhild != null) {
            stage.brunhild.teleportTo(level, sand.x, sand.y, sand.z, java.util.Set.of(), 60.0f, 0.0f, true);
            stage.brunhild.setYHeadRot(60.0f);
            stage.brunhild.setYBodyRot(60.0f);
        }
        Vec3 eye = new Vec3(TEMPLE.getX() - 6.8, TEMPLE.getY() + w + 2.4, TEMPLE.getZ() - 1.6);
        tpIn(level, self, "minecraft:overworld", eye, sand.add(0.0, 0.8, 0.0));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Stellt einen Gast an eine andere Stelle (im Sandgrab), mit Blick nach {@code yaw}. */
    private static void place(ServerLevel realm, ServerPlayer guest, Vec3 pos, float yaw) {
        if (guest == null) {
            return;
        }
        guest.teleportTo(realm, pos.x, pos.y, pos.z, java.util.Set.of(), yaw, 0.0f, true);
        guest.setYHeadRot(yaw);
        guest.setYBodyRot(yaw);
    }

    private static void tp(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 target) {
        tpIn(level, player, DungeonTheme.TOMB.level().identifier().toString(), eye, target);
    }

    private static void tpIn(ServerLevel level, ServerPlayer player, String dim, Vec3 eye, Vec3 target) {
        String command = String.format(Locale.ROOT, "execute in %s run tp %s %s", dim, player.getScoreboardName(), look(eye, target));
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static String look(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "%.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    /** Kamera in einem Feld des Raums (Versatz vom Nordwesteck des Felds), Blick auf einen Punkt desselben Felds. */
    private static String cell(String dim, int index, Room room, double ex, double ey, double ez, double tx, double ty, double tz) {
        BlockPos corner = DungeonRealm.corner(index);
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        return "execute in " + dim + " run tp @s " + look(new Vec3(x0 + ex, y0 + ey, z0 + ez), new Vec3(x0 + tx, y0 + ty, z0 + tz));
    }

    /** Eine Halle von einem Ende der Länge nach. */
    private static String along(String dim, int index, Room room) {
        BlockPos corner = DungeonRealm.corner(index);
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        boolean alongX = room.width() > room.length();
        double far = Math.max(room.width(), room.length()) * DungeonRealm.CELL - 2.0;
        Vec3 eye = alongX ? new Vec3(x0 + 1.8, y0 + 4.6, z0 + 7.0) : new Vec3(x0 + 7.0, y0 + 4.6, z0 + 1.8);
        Vec3 target = alongX ? new Vec3(x0 + far, y0 + 1.0, z0 + 7.0) : new Vec3(x0 + 7.0, y0 + 1.0, z0 + far);
        return "execute in " + dim + " run tp @s " + look(eye, target);
    }

    private static void lightOf(ServerLevel level, BlockPos center, int radius, List<CompletableFuture<?>> pending) {
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++) {
            for (int cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }
}
