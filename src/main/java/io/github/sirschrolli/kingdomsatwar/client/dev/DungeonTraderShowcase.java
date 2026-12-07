package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMaps;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraders;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.DungeonTrader;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Der Dungeonhändler ({@code haendler}, 3.2.9): in einem echten Dorf der Welt baut er sich seinen Stand am Dorfplatz (so, wie es im Spiel
 * geschieht) – der Stand von vorn und aus der Nähe, der Platz von oben, seine drei Gesichter, das Handelsfenster, die gekaufte Karte in
 * der Hand und zuletzt am Ziel: die Karte füllt sich, und vor dem Schlund wartet Manuel.
 */
final class DungeonTraderShowcase {
    private DungeonTraderShowcase() {}

    private static final class Stage {
        volatile BlockPos center;
        volatile String village = "?";
        volatile DungeonTraders.Stand stand;
        volatile int trader = -1;
        volatile BlockPos gate;
        final List<Integer> faces = new ArrayList<>();
    }

    static void haendler(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty normal", "gamerule advance_time false", "time set 2600",
                "weather clear", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        // ---- ein Dorf (kein Vampirdorf) nicht weit vom Ursprung; die Kamera darüber, damit es lädt
        steps.add(sync(level -> {
            for (BlockPos from : new BlockPos[] {BlockPos.ZERO, new BlockPos(2400, 64, 1800), new BlockPos(-2200, 64, -1600)}) {
                VillageLocator.Found found = VillageLocator.nearest(level, from, null, 8);
                if (found != null && !found.night()) {
                    stage.center = found.center();
                    stage.village = found.name();
                    break;
                }
            }
            if (stage.center == null) {
                KingdomsAtWar.LOGGER.error("[Showcase] Dungeonhändler: kein Dorf gefunden");
                return;
            }
            BlockPos c = stage.center;
            player(level).teleportTo(level, c.getX() + 0.5, c.getY() + 26.0, c.getZ() + 0.5, Set.of(), 0.0f, 80.0f, true);
            KingdomsAtWar.LOGGER.info("[Showcase] Dungeonhändler: Dorf {} bei {}", stage.village, c);
        }));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(60));
        // ---- der Stand: wie im Spiel (der Takt tut es nur für Spieler, die nicht zuschauen – hier von Hand, bis die Wesen geladen sind)
        for (int attempt = 0; attempt < 15; attempt++) {
            steps.add(sync(level -> {
                if (stage.center == null || stage.trader >= 0) {
                    return;
                }
                BlockPos c = stage.center;
                for (int cx = (c.getX() >> 4) - 2; cx <= (c.getX() >> 4) + 2; cx++) {
                    for (int cz = (c.getZ() >> 4) - 2; cz <= (c.getZ() >> 4) + 2; cz++) {
                        level.getChunk(cx, cz, ChunkStatus.FULL, true);
                    }
                }
                DungeonTrader trader = DungeonTraders.settle(level, c);
                if (trader != null) {
                    stage.trader = trader.getId();
                    stage.stand = DungeonTraders.stand(level, c);
                    KingdomsAtWar.LOGGER.info("[Showcase] Dungeonhändler {} am Stand {} (Blick {}, Stand: {})", trader.getName().getString(),
                            stage.stand.home(), stage.stand.facing(), stage.stand.stall());
                }
            }));
            steps.add(Step.waitTicks(20));
        }
        steps.add(settle());

        // ---- der Stand von vorn (schräg), aus der Nähe, der Platz von oben
        steps.add(standCamera(stage, 5.6, 2.2, 1.8, 0.9));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("haendler_stand"));
        steps.add(standCamera(stage, 3.0, -1.0, 1.75, 1.35));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("haendler_nah"));
        steps.add(standCamera(stage, 13.0, 7.0, 9.0, 1.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("haendler_platz"));

        // ---- seine drei Gesichter (vor dem Stand, zur Kamera gewandt)
        steps.add(sync(level -> {
            DungeonTraders.Stand stand = stage.stand;
            if (stand == null) {
                return;
            }
            Direction facing = stand.facing();
            Direction side = facing.getClockWise();
            for (int k = 0; k < DungeonTrader.VARIANTS; k++) {
                DungeonTrader face = ModEntities.DUNGEON_TRADER.get().create(level, EntitySpawnReason.COMMAND);
                if (face == null) {
                    continue;
                }
                Vec3 at = Vec3.atBottomCenterOf(stand.home()).add(facing.getStepX() * 4.2, 0.0, facing.getStepZ() * 4.2)
                        .add(side.getStepX() * (k - 1) * 1.35, 0.0, side.getStepZ() * (k - 1) * 1.35);
                face.setup(k, new String[] {"Konrad", "Wendel", "Greta"}[k], BlockPos.containing(at));
                float yaw = facing.toYRot();
                face.snapTo(at.x, ground(level, at), at.z, yaw, 0.0f);
                face.setYHeadRot(yaw);
                face.setYBodyRot(yaw);
                face.setNoAi(true);
                level.addFreshEntity(face);
                stage.faces.add(face.getId());
            }
        }));
        steps.add(standCamera(stage, 7.6, 0.0, 1.45, 1.2, 4.2));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("haendler_gesichter"));
        steps.add(sync(level -> {
            for (int id : stage.faces) {
                if (level.getEntity(id) != null) {
                    level.getEntity(id).discard();
                }
            }
        }));

        // ---- das Handelsfenster (als Kunde vor der Theke, mit vier Gold und etwas Silber)
        steps.add(sync(level -> {
            DungeonTraders.Stand stand = stage.stand;
            if (stand == null || !(level.getEntity(stage.trader) instanceof DungeonTrader trader)) {
                return;
            }
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 at = Vec3.atBottomCenterOf(stand.home()).add(stand.facing().getStepX() * 2.2, 0.0, stand.facing().getStepZ() * 2.2);
            look(player, at.x, ground(level, at), at.z, trader.getX(), trader.getY() + 1.5, trader.getZ());
            player.getInventory().clearContent();
            Coins.give(player, 4 * 81 + 5 * 9);
            Trading.open(player, trader);
        }));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen()
                instanceof io.github.sirschrolli.kingdomsatwar.client.town.TradeScreen, 100));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("haendler_handel"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));

        // ---- die gekaufte Karte in der Hand (der Eingang ist das Zeichen in der Mitte)
        steps.add(sync(level -> {
            if (stage.center == null) {
                return;
            }
            ServerPlayer player = player(level);
            ItemStack map = DungeonMaps.create(level, stage.center);
            if (map == null) {
                KingdomsAtWar.LOGGER.warn("[Showcase] Dungeonhändler: kein Dungeon in Reichweite – eine Karte zum Schein");
                map = DungeonMaps.map(level, stage.center.offset(380, 0, -260), DungeonTheme.CRYPT);
            }
            MapDecorations marks = map.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY);
            MapDecorations.Entry mark = marks.decorations().get("kaw_dungeon");
            if (mark != null) {
                stage.gate = BlockPos.containing(mark.x(), stage.center.getY(), mark.z());
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Dungeonhändler: Karte {} zu {}", map.getHoverName().getString(), stage.gate);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, map);
            // den Blick auf die Karte senken (die Drehung gehört dem Spieler: darum ein Sprung an dieselbe Stelle)
            player.teleportTo(level, player.getX(), player.getY(), player.getZ(), Set.of(), player.getYRot(), 42.0f, true);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("haendler_karte"));

        // ---- am Ziel: vor dem Schlund (Manuel wartet dort), die Karte füllt sich
        steps.add(sync(level -> {
            BlockPos gate = stage.gate;
            if (gate == null) {
                return;
            }
            for (int cx = (gate.getX() >> 4) - 3; cx <= (gate.getX() >> 4) + 3; cx++) {
                for (int cz = (gate.getZ() >> 4) - 3; cz <= (gate.getZ() >> 4) + 3; cz++) {
                    level.getChunk(cx, cz, ChunkStatus.FULL, true);
                }
            }
            // vor das Tor: dorthin, wo Manuel steht (er steht vor der offenen Seite), sonst nach Süden
            Vec3 front = new Vec3(0.0, 0.0, 1.0);
            for (DungeonMasterEntity manuel : level.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(gate).inflate(16.0))) {
                Vec3 d = manuel.position().subtract(Vec3.atBottomCenterOf(gate)).multiply(1.0, 0.0, 1.0);
                if (d.lengthSqr() > 0.5) {
                    front = d.normalize();
                }
            }
            Vec3 at = Vec3.atBottomCenterOf(gate).add(front.scale(9.0));
            double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
            ServerPlayer player = player(level);
            look(player, at.x, y, at.z, gate.getX() + 0.5, gate.getY() + 2.0, gate.getZ() + 0.5);
            player.teleportTo(level, player.getX(), player.getY(), player.getZ(), Set.of(), player.getYRot(), 20.0f, true);
        }));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(240));
        steps.add(Step.screenshot("haendler_karte_ziel"));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Kameras
    // =====================================================================================

    /**
     * Kamera vor dem Stand: {@code front} Blöcke vor dem Händler (zur Mitte des Platzes), {@code side} zur Seite, {@code up} über seinen
     * Füßen; Blick auf seine Brust ({@code focusUp}) – {@code focusFront} Blöcke vor ihm.
     */
    private static Step standCamera(Stage stage, double front, double side, double up, double focusUp) {
        return standCamera(stage, front, side, up, focusUp, 0.6);
    }

    private static Step standCamera(Stage stage, double front, double side, double up, double focusUp, double focusFront) {
        return sync(level -> {
            DungeonTraders.Stand stand = stage.stand;
            if (stand == null) {
                return;
            }
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SPECTATOR);
            Direction facing = stand.facing();
            Direction right = facing.getClockWise();
            Vec3 home = Vec3.atBottomCenterOf(stand.home());
            Vec3 eye = home.add(facing.getStepX() * front + right.getStepX() * side, up, facing.getStepZ() * front + right.getStepZ() * side);
            Vec3 focus = home.add(facing.getStepX() * focusFront, focusUp, facing.getStepZ() * focusFront);
            for (int i = 0; i < 10 && blocked(level, eye, focus); i++) {
                eye = eye.add(0.0, 0.6, 0.0);
            }
            Vec3 d = focus.subtract(eye);
            float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
            player.teleportTo(level, eye.x, eye.y - 1.62, eye.z, Set.of(), yaw, pitch, true);
        });
    }

    /** Der Spieler bei ({@code x}, {@code y}, {@code z}), der Blick auf ({@code tx}, {@code ty}, {@code tz}). */
    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    /** Die Höhe des Bodens unter {@code at} (der erste freie Block über dem Boden). */
    private static double ground(ServerLevel level, Vec3 at) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
    }

    private static boolean blocked(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType()
                != HitResult.Type.MISS;
    }

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
    private static Step sync(java.util.function.Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Dungeonhändler: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 2400;
        };
    }

    /** Wartet, bis der Server wieder im Takt ist (ein Tick unter 40 ms im Mittel, höchstens eine Minute). */
    private static Step settle() {
        return (minecraft, ticks) -> {
            var server = minecraft.getSingleplayerServer();
            return ticks > 1200 || ticks > 40 && server != null && server.getAverageTickTimeNanos() < 40_000_000L;
        };
    }
}
