package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCollapse;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShape;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.registry.Armory;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Einsturz und Zusehen im Bild ({@code einsturz}, 3.2.13): ein Schlund in der Oberwelt, davor sein Dungeon mit dem Fluch „Einsturz“ und
 * zwei Gefährten darin (Brunhild mit Drachenschild und Draconiumschwert, Falko mit dem Bogen) vor einem Grabwächter. Man sieht ihnen
 * durch ihre Augen zu – mit ihren Händen, ihren Herzen und dem Hinweis unten –, Brunhild holt aus, Falko spannt den Bogen. Dann die letzte
 * Minute: die Warnung, Staub und Steine aus der Decke; der Einsturz begräbt alle; draußen ist der Schlund verschüttet.
 */
final class CollapseShowcase {
    /** Der Schlund in der Oberwelt (hoch über dem Land, auf einem Streifen Wiese). */
    private static final BlockPos SITE = new BlockPos(5200, 180, -7400);
    /** Die Nummer des vorgeführten Dungeons. */
    private static final int INDEX = 995;

    private CollapseShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile DungeonWorlds.Dungeon dungeon;
        /** Die Kamera vor dem Schlund (vorher und nachher). */
        volatile String gateCam = "say kein Schlund";
        /** Wo man in der letzten Minute steht (hinter den beiden, den Blick auf sie und den Wächter). */
        volatile String quakeCam = "say kein Saal";
        volatile ServerPlayer brunhild;
        volatile ServerPlayer falko;
        volatile Mob warden;
        volatile java.util.UUID self;
    }

    /** Man selbst (auf dem Server). */
    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void einsturz(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            // (nach dem Wiederbeleben steht man in der Spielerliste nicht mehr vorn – also nach der Kennung suchen)
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 6000", "weather clear",
                "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (SITE.getX() + 12) + " " + (SITE.getY() + 6) + " " + (SITE.getZ() + 14) + " 150 15"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Einsturz: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(40));

        // ---- der Schlund, noch offen
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.gateCam)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("einsturz_schlund_vorher"));

        // ---- selbst im Dungeon: der Grabwächter fällt einen – und auf dem Todesbildschirm die Wahl
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            self.setGameMode(GameType.SURVIVAL);
            self.getInventory().clearContent();
            self.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.quakeCam)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            if (stage.warden != null && self.level() instanceof ServerLevel realm) {
                self.hurtServer(realm, realm.damageSources().mobAttack(stage.warden), Float.MAX_VALUE);
            }
        }));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof DeathScreen, 400));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("einsturz_wahl"));
        // „Den Gefährten zusehen“ – durch Brunhilds Augen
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
        steps.add(Step.screenshot("einsturz_zusehen"));
        // sie holt aus – angehalten, dann genau drei Ticks weiter: mitten im Hieb
        steps.add(Step.command("tick freeze"));
        steps.add(Step.frozen());
        steps.add(Step.once(minecraft -> {
            if (minecraft.level != null) {
                for (var entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof net.minecraft.world.entity.player.Player player && "Brunhild".equals(player.getScoreboardName())) {
                        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
                    }
                }
            }
        }));
        steps.add(Step.command("tick step 3"));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("einsturz_zusehen_hieb"));
        steps.add(Step.thaw());

        // ---- Schleichen: zu Falko, der den Bogen spannt
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            DungeonWatch.switchNext(self);
            if (stage.falko != null) {
                stage.falko.startUsingItem(InteractionHand.MAIN_HAND);
            }
        }));
        steps.add(Step.until(() -> watching("Falko"), 400));
        steps.add(Step.waitTicks(28));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("einsturz_zusehen_bogen"));

        // ---- die letzte Minute: selbst mitten darin (mit einer Fackel)
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            if (DungeonWatch.watching(self)) {
                DungeonWatch.stop(self, stage.dungeon, "watch_left");
            }
            if (stage.falko != null) {
                stage.falko.stopUsingItem();
            }
            self.setGameMode(GameType.SURVIVAL);
            self.getInventory().clearContent();
            self.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
            self.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
            self.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 600, 2, false, false));
            self.addEffect(new MobEffectInstance(MobEffects.SATURATION, 20 * 600, 0, false, false));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.quakeCam)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        // (gleich über die Schwelle der letzten Minute: die Warnung, das Beben, der erste Staub)
        steps.add(Step.server(level -> {
            if (stage.dungeon != null) {
                stage.dungeon.setClock(DungeonCollapse.COLLAPSE_TICKS - 1205);
            }
        }));
        steps.add(Step.waitTicks(34));
        steps.add(Step.screenshot("einsturz_warnung"));
        // die letzten Augenblicke: Steine fallen ringsum (angehalten, solange sie in der Luft sind)
        steps.add(Step.server(level -> {
            if (stage.dungeon != null) {
                stage.dungeon.setClock(DungeonCollapse.COLLAPSE_TICKS - 58);
                ShowcaseRunner.freezeAt(level.getGameTime() + 31);
            }
        }));
        steps.add(Step.frozen());
        steps.add(Step.hud(false));
        steps.add(Step.screenshot("einsturz_beben"));
        steps.add(Step.hud(true));
        steps.add(Step.thaw());
        // der Einsturz begräbt alle
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof DeathScreen, 400));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("einsturz_tod"));
        steps.add(Step.once(minecraft -> {
            if (minecraft.player != null) {
                minecraft.player.respawn();
            }
            minecraft.gui.setScreen(null);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                if (guest != null) {
                    ShowcaseGuest.leave(level, guest);
                }
            }
        }));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.command("gamemode spectator"));

        // ---- draußen: der Schlund ist verschüttet (sobald seine Gegend wieder geladen ist)
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.gateCam)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.until(() -> stage.dungeon != null && stage.dungeon.gateBuried(), 600));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("einsturz_schlund_staub"));
        steps.add(Step.waitTicks(160));
        steps.add(Step.screenshot("einsturz_schlund_nachher"));
        steps.add(Step.quit());
    }

    /** Sieht man gerade durch die Augen dieses Gefährten? */
    private static boolean watching(String name) {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.isSpectator() && minecraft.getCameraEntity() instanceof net.minecraft.world.entity.player.Player p
                && p != minecraft.player && name.equals(p.getScoreboardName());
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel overworld, Stage stage) {
        // ein Streifen Wiese, darauf die Dungeonstätte der Gruft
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
        BlockPos gate = gate(overworld, SITE);
        if (gate == null) {
            KingdomsAtWar.LOGGER.error("[Showcase] Einsturz: kein Schlund in der Stätte");
            stage.lit = true;
            return;
        }
        stage.gateCam = "execute in minecraft:overworld run tp @s " + look(new Vec3(gate.getX() + 7.5, gate.getY() + 3.2, gate.getZ() + 11.5),
                new Vec3(gate.getX() + 0.5, gate.getY() + 2.3, gate.getZ() + 0.5));
        // der Dungeon dahinter: Einsturz
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), DungeonTheme.CRYPT);
        if (realm == null) {
            stage.lit = true;
            return;
        }
        DungeonWorlds.Dungeon dungeon = worlds.createAt(INDEX, overworld.dimension(), gate, DungeonTheme.CRYPT, pick(), DungeonBane.COLLAPSE);
        DungeonWorlds.build(realm, dungeon, 0);
        worlds.save(overworld.getServer());
        stage.dungeon = dungeon;
        DungeonPlan plan = dungeon.plan();
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(0);
        int size = plan.grid * DungeonRealm.CELL;
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, new AABB(corner.getX(), y0 - 12, corner.getZ(), corner.getX() + size + 1, y0 + 16,
                corner.getZ() + size + 1), m -> m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
            mob.discard();
        }
        // der Saal: der größte der obersten Ebene; darin die beiden und vor ihnen ein Grabwächter
        Room room = plan.rooms(0).stream().filter(r -> r.kind == Kind.HALL || r.kind == Kind.CHAMBER)
                .max(Comparator.comparingInt(r -> (r.i1 - r.i0 + 1) * (r.j1 - r.j0 + 1))).orElse(null);
        if (room == null || !cast(realm, stage, corner, y0, room)) {
            KingdomsAtWar.LOGGER.error("[Showcase] Einsturz: kein Platz im Saal");
        }
        List<CompletableFuture<?>> pending = new ArrayList<>();
        var light = realm.getChunkSource().getLightEngine();
        for (int cx = (corner.getX() - 8) >> 4; cx <= (corner.getX() + size + 8) >> 4; cx++) {
            for (int cz = (corner.getZ() - 8) >> 4; cz <= (corner.getZ() + size + 8) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
        var overLight = overworld.getChunkSource().getLightEngine();
        for (int cx = (SITE.getX() - 32) >> 4; cx <= (SITE.getX() + 32) >> 4; cx++) {
            for (int cz = (SITE.getZ() - 32) >> 4; cz <= (SITE.getZ() + 32) >> 4; cz++) {
                pending.add(overLight.waitForPendingTasks(cx, cz));
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** Der unterste Block in der Mitte des Schlunds der Stätte – oder keiner. */
    private static BlockPos gate(ServerLevel level, BlockPos site) {
        BlockPos best = null;
        List<BlockPos> portal = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(site.offset(-18, -6, -26), site.offset(18, 12, 16))) {
            if (level.getBlockState(pos).getBlock() instanceof DungeonGateBlock block && !block.isExit()) {
                portal.add(pos.immutable());
            }
        }
        if (portal.isEmpty()) {
            return null;
        }
        int minY = portal.stream().mapToInt(BlockPos::getY).min().orElse(0);
        double midX = portal.stream().mapToInt(BlockPos::getX).average().orElse(0.0);
        double midZ = portal.stream().mapToInt(BlockPos::getZ).average().orElse(0.0);
        for (BlockPos pos : portal) {
            if (pos.getY() == minY && (best == null || Math.abs(pos.getX() - midX) + Math.abs(pos.getZ() - midZ)
                    < Math.abs(best.getX() - midX) + Math.abs(best.getZ() - midZ))) {
                best = pos;
            }
        }
        return best;
    }

    /** Ein Samen ohne Inseln, dessen oberste Ebene einen großen Saal hat. */
    private static long pick() {
        for (int k = 0; k < 5000; k++) {
            long seed = 0x3213E000L + k * 7919L;
            DungeonPlan plan = DungeonPlan.of(seed);
            if (plan.shape != DungeonShape.ISLANDS && plan.rooms(0).stream().anyMatch(r -> r.kind == Kind.HALL && r.i1 > r.i0 && r.j1 > r.j0)) {
                return seed;
            }
        }
        return 0x3213E000L;
    }

    /**
     * Stellt die beiden Gefährten und den Grabwächter auf: Brunhild nahe der Mitte, den Wächter vier Schritte vor ihr, Falko daneben;
     * und die Stelle für die letzte Minute ein Stück hinter ihnen.
     */
    private static boolean cast(ServerLevel realm, Stage stage, BlockPos corner, int y0, Room room) {
        Vec3 middle = new Vec3(corner.getX() + (DungeonBuilder.x0(room) + DungeonBuilder.x1(room)) / 2.0 + 0.5, y0,
                corner.getZ() + (DungeonBuilder.z0(room) + DungeonBuilder.z1(room)) / 2.0 + 0.5);
        // erst mit viel Platz ringsum und Falko rechts hinter ihr (so ist sie links in seinem Bild, sein Bogen rechts), dann bescheidener
        for (int pass = 0; pass < 3; pass++) {
            boolean wide = pass < 2;
            double s = pass == 1 ? 1.0 : -1.0;
            for (int r = 0; r <= 12; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        Vec3 at = middle.add(dx, 0.0, dz);
                        if (!free(realm, at, 3, wide)) {
                            continue;
                        }
                        for (int k = 0; k < 4; k++) {
                            double angle = Math.PI * k / 2.0;
                            Vec3 dir = new Vec3(Math.sin(angle), 0.0, Math.cos(angle));
                            // (side zeigt nach links)
                            Vec3 side = new Vec3(dir.z, 0.0, -dir.x);
                            Vec3 warden = at.add(dir.scale(4.0));
                            Vec3 falko = at.add(side.scale(2.6 * s)).add(dir.scale(-1.6));
                            Vec3 quake = at.add(dir.scale(-5.5)).add(side.scale(-0.6 * s));
                            if (free(realm, warden, 3, wide) && free(realm, falko, 3, wide) && free(realm, quake, 3, wide)
                                    && clear(realm, at.add(0.0, 1.6, 0.0), warden.add(0.0, 1.4, 0.0))
                                    && clear(realm, falko.add(0.0, 1.6, 0.0), warden.add(0.0, 1.4, 0.0))
                                    && clear(realm, quake.add(0.0, 1.6, 0.0), warden.add(0.0, 1.4, 0.0))
                                    && clear(realm, quake.add(0.0, 1.6, 0.0), at.add(0.0, 1.0, 0.0))
                                    && clear(realm, quake.add(0.0, 1.6, 0.0), falko.add(0.0, 1.0, 0.0))
                                    && free(realm, at.add(dir.scale(2.0)), 3, wide) && free(realm, falko.add(dir.scale(2.0)), 3, wide)) {
                                place(realm, stage, at, warden, falko, quake);
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private static void place(ServerLevel realm, Stage stage, Vec3 at, Vec3 warden, Vec3 falko, Vec3 quake) {
        Mob mob = ModEntities.GRAVE_WARDEN.get().create(realm, EntitySpawnReason.COMMAND);
        if (mob != null) {
            float yaw = yaw(warden, at);
            mob.snapTo(warden.x, warden.y, warden.z, yaw, 0.0f);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
            mob.setNoAi(true);
            mob.setPersistenceRequired();
            mob.setSilent(true);
            realm.addFreshEntity(mob);
            stage.warden = mob;
        }
        ServerPlayer brunhild = ShowcaseGuest.join(realm, "Brunhild", at, yaw(at, warden), new ItemStack(ModItems.DRACONIUM_SWORD.get()),
                GameType.SURVIVAL);
        brunhild.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Armory.DRAGON_SHIELD.get()));
        brunhild.setXRot(8.0f);
        ServerPlayer archer = ShowcaseGuest.join(realm, "Falko", falko, yaw(falko, warden), new ItemStack(Items.BOW), GameType.SURVIVAL);
        archer.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 16));
        archer.setXRot(4.0f);
        for (ServerPlayer guest : new ServerPlayer[] {brunhild, archer}) {
            guest.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
            guest.setHealth(guest.getMaxHealth() - 5.0f);
        }
        stage.brunhild = brunhild;
        stage.falko = archer;
        Vec3 look = at.add(warden).scale(0.5).add(0.0, 1.3, 0.0);
        stage.quakeCam = String.format(Locale.ROOT, "execute in %s run tp @s %s", DungeonTheme.CRYPT.level().identifier(),
                look(quake.add(0.0, 1.62, 0.0), look));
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

    /** Ist hier Platz – mit {@code wide} auch ringsum ein Schritt (so viele Blöcke hoch frei, kein Wasser, darunter fester Boden)? */
    private static boolean free(ServerLevel level, Vec3 feet, int height, boolean wide) {
        BlockPos center = BlockPos.containing(feet.x, feet.y + 0.1, feet.z);
        int reach = wide ? 1 : 0;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                for (int k = 0; k < height; k++) {
                    if (!level.getBlockState(pos.above(k)).getCollisionShape(level, pos.above(k)).isEmpty()
                            || !level.getFluidState(pos.above(k)).isEmpty()) {
                        return false;
                    }
                }
                if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() || !level.getFluidState(pos.below()).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType()
                == HitResult.Type.MISS;
    }
}
