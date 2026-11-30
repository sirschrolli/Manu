package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.sky.MeteorSky;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorBladeItem;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.sky.MeteoriteEntity;
import io.github.sirschrolli.kingdomsatwar.sky.Meteorites;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung der Sternschnuppen und Meteoriten (2.4.2, {@code meteor}): Sternschnuppen über einem Dorf, ein Meteorit im Fall, der
 * Einschlag, der Krater bei Nacht und bei Tag, Meteoreisen und die Meteorklinge (im Fenster und in der Hand) und ihre Druckwelle.
 */
final class MeteorShowcase {
    private MeteorShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /**
     * Eine Stelle für den Einschlag nahe dem Dorf (freies, natürliches Land) und ein Standort für die Kamera 36 Blöcke davon, mit
     * freier Sicht darauf: {@code out[0]} das Ziel, {@code out[1]} die Kamera.
     */
    private static void stage(ServerLevel level, double[] c, BlockPos[] out) {
        int cx = Mth.floor(c[0]);
        int cz = Mth.floor(c[1]);
        for (int r = 30; r < 110; r += 3) {
            for (int k = 0; k < 24; k++) {
                double a = k * Math.PI * 2.0 / 24;
                int x = cx + (int) Math.round(Math.cos(a) * r);
                int z = cz + (int) Math.round(Math.sin(a) * r);
                level.getChunk(x >> 4, z >> 4);
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
                if (!Meteorites.site(level, top)) {
                    continue;
                }
                for (int d = 0; d < 8; d++) {
                    double b = d * Math.PI / 4.0;
                    BlockPos camera = camera(level, top, b);
                    if (camera != null) {
                        out[0] = top;
                        out[1] = camera;
                        return;
                    }
                }
            }
        }
    }

    /** Ein Standort 36 Blöcke vom Ziel in Richtung {@code angle}, von dem aus man es frei sieht – oder {@code null}. */
    private static BlockPos camera(ServerLevel level, BlockPos target, double angle) {
        int x = target.getX() + (int) Math.round(Math.cos(angle) * 36.0);
        int z = target.getZ() + (int) Math.round(Math.sin(angle) * 36.0);
        level.getChunk(x >> 4, z >> 4);
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos eye = new BlockPos(x, Math.max(ground, target.getY()) + 4, z);
        for (int i = 2; i < 34; i += 2) {
            double f = i / 36.0;
            int px = (int) Math.round(eye.getX() + (target.getX() - eye.getX()) * f);
            int pz = (int) Math.round(eye.getZ() + (target.getZ() - eye.getZ()) * f);
            double sight = eye.getY() + 1.6 + (target.getY() + 1.0 - eye.getY() - 1.6) * f;
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, px, pz) > sight - 1.0) {
                return null;
            }
        }
        return eye;
    }

    /** Der fallende Meteorit, wie ihn der Client sieht (oder {@code null}). */
    private static @Nullable MeteoriteEntity meteor(Minecraft minecraft) {
        if (minecraft.level != null) {
            for (var entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof MeteoriteEntity meteorite && !meteorite.isRemoved()) {
                    return meteorite;
                }
            }
        }
        return null;
    }

    /** Wann die Welt anhalten soll (Spielzeit der Oberwelt). */
    private static volatile long freezeAt = Long.MAX_VALUE;
    private static boolean hooked;

    /**
     * Hält die Welt an, sobald die Spielzeit {@code at} erreicht ist – auf dem Server und damit auch beim Zuschauer: Flug, Funken,
     * Rauch und Staub stehen still. So ist genau der richtige Augenblick im Bild, egal wie langsam der Rechner zeichnet.
     */
    private static void freezeAt(long at) {
        freezeAt = at;
        if (!hooked) {
            hooked = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, event -> {
                if (event.getServer().overworld().getGameTime() >= freezeAt) {
                    freezeAt = Long.MAX_VALUE;
                    event.getServer().tickRateManager().setFrozen(true);
                }
            });
        }
    }

    /** Wartet, bis die Welt auch beim Zuschauer steht. */
    private static Step frozen() {
        return Step.until(() -> Minecraft.getInstance().level != null && Minecraft.getInstance().level.tickRateManager().isFrozen(), 600);
    }

    /** Die Welt läuft weiter. */
    private static Step thaw() {
        return Step.server(level -> level.getServer().tickRateManager().setFrozen(false));
    }

    private static void aim(ServerPlayer player, BlockPos from, Vec3 at) {
        CaravanShowcase.look(player, from.getX() + 0.5, from.getY(), from.getZ() + 0.5, at.x, at.y, at.z);
    }

    static void meteors(Deque<Step> steps) {
        double[] c = new double[6];
        BlockPos[] stage = new BlockPos[2];
        List<BlockPos> core = new ArrayList<>();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 16000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty easy", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Sky.METEOR_BLADE.get()));
            player.getInventory().setItem(1, new ItemStack(Sky.RAW_METEORIC_IRON.get(), 4));
            player.getInventory().setItem(2, new ItemStack(Sky.METEORIC_IRON_INGOT.get(), 2));
            player.getInventory().setItem(3, new ItemStack(Sky.METEORITE.get()));
            player.getInventory().setItem(4, new ItemStack(Sky.METEORIC_IRON_BLOCK.get()));
            player.getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.server(level -> VillageShowcase.locate(level, VillageStyle.TIMBER, c)));
        steps.add(Step.until(() -> c[3] != 0, 4000));
        steps.add(Step.server(any -> {
            stage(any.getServer().overworld(), c, stage);
            KingdomsAtWar.LOGGER.info("[Showcase] Einschlag bei {}, Kamera bei {}", stage[0], stage[1]);
        }));
        steps.add(Step.until(() -> stage[0] != null, 200));
        // die Kamera schaut zum Ziel und ein Stück in den Himmel
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            aim(player, stage[1], Vec3.atBottomCenterOf(stage[0]).add(0.0, 14.0, 0.0));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(20));
        // Sternschnuppen
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.getChat().clearMessages(false);
            MeteorSky.boost = 25.0f;
        }));
        steps.add(Step.command("kaw meteor an"));
        steps.add(Step.until(MeteorSky::active, 200));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            aim(player, stage[1], Vec3.atBottomCenterOf(stage[0]).add(0.0, 30.0, 0.0));
        }));
        steps.add(Step.waitTicks(36));
        steps.add(Step.screenshot("meteor_1_himmel"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> MeteorSky.boost = 2.0f));
        // ein Meteorit fällt – fast von der Seite her, schräg durchs Bild; nach zwei Dritteln des Wegs hält die Welt an
        long[] impact = new long[1];
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            aim(player, stage[1], Vec3.atBottomCenterOf(stage[0]).add(0.0, 16.0, 0.0));
            double view = Math.atan2(stage[0].getZ() - stage[1].getZ(), stage[0].getX() - stage[1].getX());
            MeteoriteEntity meteorite = Meteorites.fall(level, stage[0], view + 1.35);
            impact[0] = level.getGameTime() + meteorite.flight();
            freezeAt(level.getGameTime() + Math.round(meteorite.flight() * 0.66f));
        }));
        steps.add(frozen());
        steps.add(Step.screenshot("meteor_2_fall"));
        // der Einschlag: die Kamera schaut tiefer; sieben Ticks nach dem Einschlag hält die Welt an (der Lichtblitz breitet sich
        // aus, Feuer und Staub fliegen – so lange braucht der Zuschauer, um sie zu zeigen)
        steps.add(Step.server(any -> {
            aim(player(any), stage[1], Vec3.atBottomCenterOf(stage[0]).add(0.0, 6.0, 0.0));
            freezeAt(impact[0] + 7);
        }));
        steps.add(thaw());
        steps.add(Step.until(() -> Minecraft.getInstance().level != null && !Minecraft.getInstance().level.tickRateManager().isFrozen(), 200));
        steps.add(frozen());
        steps.add(Step.until(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || stage[0] == null) {
                return false;
            }
            for (BlockPos pos : BlockPos.betweenClosed(stage[0].offset(-1, -6, -1), stage[0].offset(1, 0, 1))) {
                if (minecraft.level.getBlockState(pos).is(Sky.METEORITE.get())) {
                    return true;
                }
            }
            return false;
        }, 300));
        steps.add(Step.screenshot("meteor_3_einschlag"));
        steps.add(thaw());
        // der Krater bei Nacht aus der Nähe, mit der Nachricht
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            Vec3 t = Vec3.atBottomCenterOf(stage[0]);
            Vec3 dir = Vec3.atBottomCenterOf(stage[1]).subtract(t).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 eye = t.add(dir.scale(10.0)).add(0.0, 5.0, 0.0);
            CaravanShowcase.look(player, eye.x, eye.y, eye.z, t.x, t.y - 2.0, t.z);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(25));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.kingdomsatwar.meteor.impact",
                    io.github.sirschrolli.kingdomsatwar.bounty.Bounties.direction(stage[1], stage[0])).withStyle(net.minecraft.ChatFormatting.GOLD));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("meteor_4_nacht"));
        steps.add(Step.hud(false));
        // bei Tag aus der Nähe
        steps.add(Step.command("time set 5000"));
        steps.add(Step.command("kaw meteor aus"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            Vec3 t = Vec3.atBottomCenterOf(stage[0]);
            Vec3 dir = Vec3.atBottomCenterOf(stage[1]).subtract(t).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 eye = t.add(dir.scale(8.5)).add(0.0, 4.5, 0.0);
            CaravanShowcase.look(player, eye.x, eye.y, eye.z, t.x, t.y - 3.0, t.z);
            core.clear();
            for (BlockPos pos : BlockPos.betweenClosed(stage[0].offset(-2, -7, -2), stage[0].offset(2, 1, 2))) {
                if (level.getBlockState(pos).is(Sky.METEORITE.get())) {
                    core.add(pos.immutable());
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Meteorit aus {} Blöcken", core.size());
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("meteor_5_krater"));
        // Meteoreisen und die Klinge im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        int[] slots = {1, 2, 0};
        String[] names = {"meteor_6_brocken", "meteor_7_barren", "meteor_8_klinge"};
        for (int i = 0; i < 3; i++) {
            int slot = slots[i];
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 * slot + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(names[i]));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
        // die Druckwelle der Klinge: vier Untote (mit Helmen, die Sonne scheint) am Rand des Kraters
        Mob[] target = new Mob[1];
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            Vec3 t = Vec3.atBottomCenterOf(stage[0]);
            Vec3 dir = Vec3.atBottomCenterOf(stage[1]).subtract(t).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 spot = t.add(dir.scale(7.5));
            double[][] offsets = {{0.0, 0.0}, {1.6, 0.9}, {-1.5, 1.1}, {0.4, -1.6}};
            Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
            for (int i = 0; i < offsets.length; i++) {
                Vec3 at = spot.add(side.scale(offsets[i][0])).add(dir.scale(offsets[i][1]));
                if (!(ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND) instanceof Mob mob)) {
                    continue;
                }
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
                mob.snapTo(at.x, y, at.z, 0.0f, 0.0f);
                mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
                mob.setNoAi(true);
                mob.setPersistenceRequired();
                level.addFreshEntity(mob);
                if (i == 0) {
                    target[0] = mob;
                }
            }
            // die Kamera schwebt seitlich davor und schaut ein wenig hinunter (so ist der Ring am Boden zu sehen)
            Vec3 eye = spot.add(dir.scale(6.5)).add(side.scale(3.0));
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(spot.x), Mth.floor(spot.z));
            CaravanShowcase.look(player, eye.x, ground + 1.6, eye.z, spot.x, ground + 0.6, spot.z);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(any -> {
            if (target[0] != null) {
                ServerLevel level = any.getServer().overworld();
                // jetzt dürfen sie fliegen
                for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(target[0].blockPosition()).inflate(6.0), Mob::isNoAi)) {
                    mob.setNoAi(false);
                }
                int hit = MeteorBladeItem.shock(level, player(any), target[0]);
                KingdomsAtWar.LOGGER.info("[Showcase] Die Druckwelle trifft {}", hit);
                // acht Ticks danach (die Untoten fliegen noch, Feuer und Staub sind beim Zuschauer angekommen) hält die Welt an
                freezeAt(level.getGameTime() + 8);
            }
        }));
        steps.add(frozen());
        steps.add(Step.until(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.level != null && target[0] != null && !minecraft.level.getEntitiesOfClass(Mob.class,
                    new AABB(target[0].blockPosition()).inflate(6.0), mob -> mob.hurtTime > 0).isEmpty();
        }, 80));
        steps.add(Step.screenshot("meteor_9_druckwelle"));
        steps.add(thaw());
        steps.add(Step.waitTicks(40));
        // in der Hand: auf freiem Grund zwölf Blöcke vor dem Krater, mit Blick darauf
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(stage[0]).inflate(30.0), m -> m.getType() == ModEntities.ZOMBIE.get())) {
                mob.discard();
            }
            ServerPlayer player = player(any);
            Vec3 t = Vec3.atBottomCenterOf(stage[0]);
            Vec3 dir = Vec3.atBottomCenterOf(stage[1]).subtract(t).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 eye = t.add(dir.scale(12.0));
            BlockPos stand = BlockPos.containing(eye.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(eye.x), Mth.floor(eye.z)), eye.z);
            for (BlockPos pos : BlockPos.betweenClosed(stand.offset(-5, -1, -5), stand.offset(5, 2, 5))) {
                if (level.getBlockState(pos).canBeReplaced() && level.getFluidState(pos).isEmpty() && !level.getBlockState(pos).isAir()) {
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(eye.x), Mth.floor(eye.z));
            // geradeaus zum Krater (nicht hinunter): so sitzt die Kamera von vorn und von hinten gut
            CaravanShowcase.look(player, eye.x, ground, eye.z, t.x, ground + 1.62, t.z);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.player.getInventory().setSelectedSlot(0);
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(20));
        // in der Hand: aus eigener Sicht, von vorn, von hinten
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("meteor_10_hand"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("meteor_11_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("meteor_12_hinten"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
            MeteorSky.boost = 1.0f;
        }));
        steps.add(Step.waitTicks(10));
    }
}
