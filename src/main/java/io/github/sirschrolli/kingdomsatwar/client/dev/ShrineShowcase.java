package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.registry.Armory;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Der Wiederbelebungsschrein im Bild ({@code schrein}, 3.3.0): die Ankunft eines Dungeons der Gruft, mitten auf dem Muster im Boden der
 * Schrein mit leuchtendem Herzkristall; davor Brunhild und Falko. Man fällt, wählt „Den Gefährten zusehen“, sieht durch Brunhilds Augen
 * auf den Schrein – sie benutzt ihn, und man steht wieder da: vor dem erloschenen Schrein, mit halber Gesundheit.
 */
final class ShrineShowcase {
    /** Der Schlund in der Oberwelt (hoch über dem Land, auf einem Streifen Wiese). */
    private static final BlockPos SITE = new BlockPos(5600, 180, -7800);
    /** Die Nummer des vorgeführten Dungeons. */
    private static final int INDEX = 996;

    private ShrineShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile BlockPos shrine;
        volatile ServerPlayer brunhild;
        volatile ServerPlayer falko;
        volatile java.util.UUID self;
        volatile String overview = "say kein Schrein";
        volatile String close = "say kein Schrein";
        volatile String inside = "say kein Schrein";
    }

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void schrein(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 6000", "weather clear",
                "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + SITE.getX() + " " + (SITE.getY() + 6) + " " + (SITE.getZ() + 14) + " 150 15"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Schrein: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(20));

        // ---- die Ankunft: der Schrein auf dem Muster im Boden, davor die beiden
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.overview)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("schrein_ankunft"));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.close)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("schrein_nah"));

        // ---- selbst im Dungeon: man fällt – und wählt „Den Gefährten zusehen“
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.inside)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            self.setGameMode(GameType.SURVIVAL);
            self.getInventory().clearContent();
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            if (self.level() instanceof ServerLevel realm) {
                self.hurtServer(realm, realm.damageSources().genericKill(), Float.MAX_VALUE);
            }
        }));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof DeathScreen, 400));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("schrein_wahl"));
        steps.add(Step.once(minecraft -> {
            io.github.sirschrolli.kingdomsatwar.client.dungeon.DungeonWatchClient.chooseWatching(minecraft);
            minecraft.gui.setScreen(null);
        }));
        steps.add(Step.until(() -> watching("Brunhild") || watching("Falko"), 400));
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            if (DungeonWatch.watching(self) && DungeonWatch.target(self) != stage.brunhild) {
                DungeonWatch.switchNext(self);
            }
        }));
        steps.add(Step.until(() -> watching("Brunhild"), 400));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("schrein_zusehen"));

        // ---- Brunhild benutzt den Schrein: man steht wieder da
        steps.add(Step.server(level -> {
            ServerPlayer brunhild = stage.brunhild;
            if (brunhild != null && stage.shrine != null && brunhild.level() instanceof ServerLevel realm) {
                brunhild.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                BlockState state = realm.getBlockState(stage.shrine);
                if (state.getBlock() instanceof ReviveShrineBlock) {
                    ReviveShrineBlock.activate(realm, stage.shrine, state, brunhild);
                }
            }
        }));
        steps.add(Step.until(() -> {
            var minecraft = net.minecraft.client.Minecraft.getInstance();
            return minecraft.player != null && !minecraft.player.isSpectator() && minecraft.getCameraEntity() == minecraft.player;
        }, 400));
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            self.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
        }));
        steps.add(Step.waitTicks(14));
        steps.add(Step.screenshot("schrein_zurueck"));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.hud(false));
        steps.add(Step.screenshot("schrein_erloschen"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.server(level -> {
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                if (guest != null) {
                    ShowcaseGuest.leave(level, guest);
                }
            }
        }));
        steps.add(Step.quit());
    }

    /** Sieht man gerade durch die Augen dieses Gefährten? */
    private static boolean watching(String name) {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.isSpectator() && minecraft.getCameraEntity() instanceof net.minecraft.world.entity.player.Player p
                && p != minecraft.player && name.equals(p.getScoreboardName());
    }

    private static void build(ServerLevel overworld, Stage stage) {
        for (BlockPos pos : BlockPos.betweenClosed(SITE.offset(-30, -5, -30), SITE.offset(30, -2, 30))) {
            overworld.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
        }
        for (BlockPos pos : BlockPos.betweenClosed(SITE.offset(-30, -1, -30), SITE.offset(30, -1, 30))) {
            overworld.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        for (BlockPos pos : BlockPos.betweenClosed(SITE.offset(-30, 0, -30), SITE.offset(30, 18, 30))) {
            overworld.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        SitePiece piece = SiteSamples.dungeon(SITE, DungeonTheme.CRYPT);
        piece.postProcess(overworld, overworld.structureManager(), overworld.getChunkSource().getGenerator(), overworld.getRandom(),
                BoundingBox.fromCorners(SITE.offset(-18, -12, -26), SITE.offset(18, 16, 16)), ChunkPos.containing(SITE), SITE);
        BlockPos gate = null;
        for (BlockPos pos : BlockPos.betweenClosed(SITE.offset(-18, -6, -26), SITE.offset(18, 12, 16))) {
            if (overworld.getBlockState(pos).getBlock() instanceof DungeonGateBlock block && !block.isExit()) {
                gate = pos.immutable();
                break;
            }
        }
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), DungeonTheme.CRYPT);
        if (gate == null || realm == null) {
            KingdomsAtWar.LOGGER.error("[Showcase] Schrein: kein Schlund oder keine Gruft");
            stage.lit = true;
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        // (ein Fluch muss sein – Katzenaugen ändert am Bild nichts)
        DungeonWorlds.Dungeon dungeon = worlds.createAt(INDEX, overworld.dimension(), gate, DungeonTheme.CRYPT, 0x3300_5C4EL,
                io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane.CAT_EYES);
        DungeonWorlds.build(realm, dungeon, 0);
        worlds.save(overworld.getServer());
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(0);
        int size = dungeon.plan().grid * DungeonRealm.CELL;
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, new AABB(corner.getX(), y0 - 12, corner.getZ(), corner.getX() + size + 1, y0 + 16,
                corner.getZ() + size + 1), m -> m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
            mob.discard();
        }
        BlockPos arrival = DungeonBuilder.arrival(dungeon.index(), dungeon.plan());
        for (BlockPos pos : BlockPos.betweenClosed(arrival.offset(-7, -1, -4), arrival.offset(7, 2, 10))) {
            if (realm.getBlockState(pos).is(Dungeons.REVIVE_SHRINE.get())) {
                stage.shrine = pos.immutable();
            }
        }
        if (stage.shrine == null) {
            KingdomsAtWar.LOGGER.error("[Showcase] Schrein: kein Schrein in der Ankunft");
            stage.lit = true;
            return;
        }
        Vec3 shrine = Vec3.atBottomCenterOf(stage.shrine);
        String realmId = DungeonTheme.CRYPT.level().identifier().toString();
        // die beiden: Brunhild vor dem Schrein (zum Tor hin), Falko schräg daneben
        Vec3 brunhildAt = shrine.add(0.0, 0.0, -2.2);
        Vec3 falkoAt = shrine.add(2.4, 0.0, -2.6);
        ServerPlayer brunhild = ShowcaseGuest.join(realm, "Brunhild", brunhildAt, yaw(brunhildAt, shrine),
                new ItemStack(ModItems.DRACONIUM_SWORD.get()), GameType.SURVIVAL);
        brunhild.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Armory.DRAGON_SHIELD.get()));
        brunhild.setXRot(22.0f);
        ServerPlayer falko = ShowcaseGuest.join(realm, "Falko", falkoAt, yaw(falkoAt, shrine), new ItemStack(Items.BOW), GameType.SURVIVAL);
        falko.setXRot(12.0f);
        for (ServerPlayer guest : new ServerPlayer[] {brunhild, falko}) {
            guest.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
        }
        stage.brunhild = brunhild;
        stage.falko = falko;
        stage.overview = String.format(Locale.ROOT, "execute in %s run tp @s %s", realmId,
                look(shrine.add(-4.6, 3.4, -5.8), shrine.add(0.4, 0.6, 0.0)));
        stage.close = String.format(Locale.ROOT, "execute in %s run tp @s %s", realmId, look(shrine.add(1.5, 1.55, -1.7), shrine.add(0.0, 0.75, 0.0)));
        stage.inside = String.format(Locale.ROOT, "execute in %s run tp @s %s", realmId, look(shrine.add(-2.5, 1.62, -1.0), shrine.add(0.0, 0.8, 0.0)));
        List<CompletableFuture<?>> pending = new ArrayList<>();
        var light = realm.getChunkSource().getLightEngine();
        for (int cx = (corner.getX() - 8) >> 4; cx <= (corner.getX() + size + 8) >> 4; cx++) {
            for (int cz = (corner.getZ() - 8) >> 4; cz <= (corner.getZ() + size + 8) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    private static float yaw(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        return (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
    }

    private static String look(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "%.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }
}
