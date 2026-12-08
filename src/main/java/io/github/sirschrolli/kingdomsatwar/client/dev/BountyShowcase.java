package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.bounty.Wanted;
import io.github.sirschrolli.kingdomsatwar.bounty.WantedBoardBlock;
import io.github.sirschrolli.kingdomsatwar.client.bounty.WantedBoardScreen;
import io.github.sirschrolli.kingdomsatwar.client.bounty.WantedPosterScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.trade.MapTableScreen;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenWantedPayload;
import io.github.sirschrolli.kingdomsatwar.network.WantedBoardPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import io.github.sirschrolli.kingdomsatwar.trade.Caravan;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableBlock;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der gesuchten Banditen (2.3.2, {@code steckbrief}): die Steckbrieftafel auf dem Platz eines echten Dorfs, ihr Fenster mit
 * drei Steckbriefen (einer danach vergeben), ein Steckbrief groß, das Lager der Bande dort, wo es der Steckbrief sagt (Zelte, Feuer,
 * der Hauptmann mit seinen Leuten), der Hauptmann aus der Nähe, sein Siegelring nach dem Sieg, das Kopfgeld an der Tafel, die Lager
 * auf dem Kartentisch (eins nach einem Überfall auf die Karawane) und Steckbrief, Ring und Tafel in der Hand.
 */
final class BountyShowcase {
    private BountyShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        CaravanShowcase.look(player, x, y, z, tx, ty, tz);
    }

    private static double ground(ServerLevel level, Vec3 at, double nearY) {
        return CaravanShowcase.CaravanLeaderGround.y(level, at, nearY);
    }

    /** Die Steckbrieftafel des Dorfplatzes suchen (oder, falls das Dorf keine hat, eine aufstellen). */
    private static BlockPos board(ServerLevel level, double[] c) {
        int cx = (int) Math.floor(c[0]);
        int cy = (int) Math.floor(c[2]);
        int cz = (int) Math.floor(c[1]);
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(cx - 48, cy - 8, cz - 48, cx + 48, cy + 10, cz + 48)) {
            if (level.getBlockState(p).is(Bounty.WANTED_BOARD.get())
                    && (best == null || p.distSqr(new BlockPos(cx, cy, cz)) < best.distSqr(new BlockPos(cx, cy, cz)))) {
                best = p.immutable();
            }
        }
        if (best != null) {
            KingdomsAtWar.LOGGER.info("[Showcase] Steckbrieftafel des Dorfs bei {} (Blick {})", best,
                    level.getBlockState(best).getValue(WantedBoardBlock.FACING));
            return best;
        }
        BlockPos spot = CaravanShowcase.spot(level, c);
        double tx = c[0] - spot.getX();
        double tz = c[1] - spot.getZ();
        Direction facing = Math.abs(tx) > Math.abs(tz) ? (tx > 0 ? Direction.EAST : Direction.WEST) : (tz > 0 ? Direction.SOUTH : Direction.NORTH);
        level.setBlockAndUpdate(spot, Bounty.WANTED_BOARD.get().defaultBlockState().setValue(WantedBoardBlock.FACING, facing));
        KingdomsAtWar.LOGGER.warn("[Showcase] Keine Steckbrieftafel im Dorf – eine aufgestellt bei {}", spot);
        return spot;
    }

    /** Vor die Tafel stellen (ein Stück zur Seite), Blick auf die Steckbriefe. */
    private static void atBoard(ServerPlayer player, BlockPos board, double out, double side, double up) {
        ServerLevel level = player.level();
        Direction facing = level.getBlockState(board).getOptionalValue(WantedBoardBlock.FACING).orElse(Direction.SOUTH);
        Vec3 center = Vec3.atBottomCenterOf(board);
        Direction right = facing.getClockWise();
        Vec3 at = center.add(facing.getStepX() * out + right.getStepX() * side, 0.0, facing.getStepZ() * out + right.getStepZ() * side);
        double y = ground(level, at, center.y) + up;
        look(player, at.x, y, at.z, center.x, center.y + 0.55, center.z);
    }

    /** Die Kamera schräg vor die Tafel: frei, ohne Dach über sich, mit freiem Blick auf die Steckbriefe. */
    private static void frameBoard(ServerLevel level, ServerPlayer player, BlockPos board) {
        Direction facing = level.getBlockState(board).getOptionalValue(WantedBoardBlock.FACING).orElse(Direction.SOUTH);
        Direction right = facing.getClockWise();
        Vec3 center = Vec3.atBottomCenterOf(board);
        Vec3 target = center.add(0.0, 0.55, 0.0);
        for (double out : new double[] {2.3, 2.8, 1.9, 3.4}) {
            for (double side : new double[] {0.9, -0.9, 1.5, -1.5, 0.4, -0.4, 0.0}) {
                for (double up : new double[] {0.3, 0.0, 0.7}) {
                    Vec3 at = center.add(facing.getStepX() * out + right.getStepX() * side, 0.0, facing.getStepZ() * out + right.getStepZ() * side);
                    double y = ground(level, at, center.y) + up;
                    BlockPos foot = BlockPos.containing(at.x, y, at.z);
                    boolean open = true;
                    for (int h = 0; h <= 4 && open; h++) {
                        open = level.getBlockState(foot.above(h)).isAir();
                    }
                    if (!open) {
                        continue;
                    }
                    Vec3 eye = new Vec3(at.x, y + 1.62, at.z);
                    var hit = level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
                    if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(board)) {
                        look(player, at.x, y, at.z, target.x, target.y, target.z);
                        return;
                    }
                }
            }
        }
        atBoard(player, board, 3.0, 1.0, 0.4);
    }

    /** Die Kamera schräg über das Lager (Feuer und beide Zelte im Bild), wo frei ist und man alles sieht. */
    private static void frameCamp(ServerLevel level, ServerPlayer player, BlockPos center) {
        Vec3 aim = Vec3.atBottomCenterOf(center).add(0.5, 0.6, -0.8);
        Vec3[] targets = {Vec3.atBottomCenterOf(center).add(0.0, 0.5, 0.0), Vec3.atBottomCenterOf(center).add(-2.0, 0.6, -3.0),
                Vec3.atBottomCenterOf(center).add(3.0, 0.6, -1.0)};
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        for (double distance : new double[] {7.5, 9.0, 11.0, 13.0}) {
            for (double up : new double[] {6.0, 4.5, 7.5, 3.0}) {
                for (int k = 0; k < 16; k++) {
                    // zuerst von Südwesten (beide Zelte hinter dem Feuer), dann ringsum
                    double angle = Math.toRadians(135.0) + Math.toRadians(22.5) * ((k + 1) / 2) * ((k & 1) == 0 ? 1 : -1);
                    Vec3 cam = aim.add(Math.cos(angle) * distance, 0.0, Math.sin(angle) * distance);
                    double y = aim.y + up - 1.62;
                    BlockPos foot = BlockPos.containing(cam.x, y, cam.z);
                    if (!level.getBlockState(foot).isAir() || !level.getBlockState(foot.above()).isAir()) {
                        continue;
                    }
                    Vec3 eye = new Vec3(cam.x, y + 1.62, cam.z);
                    boolean clear = true;
                    for (Vec3 target : targets) {
                        clear &= level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType()
                                == HitResult.Type.MISS || level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                                player)).getBlockPos().closerThan(BlockPos.containing(target), 1.5);
                    }
                    if (clear) {
                        look(player, cam.x, y, cam.z, aim.x, aim.y, aim.z);
                        KingdomsAtWar.LOGGER.info("[Showcase] Lager von {} Blöcken, {} hoch, Winkel {}", distance, up, Math.round(Math.toDegrees(angle)));
                        return;
                    }
                }
            }
        }
        look(player, aim.x - 8.0, aim.y + 12.0, aim.z + 8.0, aim.x, aim.y, aim.z);
    }

    /** Die Kamera vor den Hauptmann (das Feuer hinter ihm, wo frei ist), er blickt zu ihr. */
    private static void frameCaptain(ServerLevel level, ServerPlayer player, BanditCaptain captain, BlockPos center) {
        Vec3 p = captain.position();
        Vec3 away = new Vec3(p.x - (center.getX() + 0.5), 0.0, p.z - (center.getZ() + 0.5));
        double base = away.lengthSqr() < 0.01 ? 0.0 : Math.atan2(away.z, away.x);
        Vec3 head = p.add(0.0, 1.5, 0.0);
        Vec3[] body = {p.add(0.0, 0.7, 0.0), p.add(0.0, 1.1, 0.0), head, p.add(0.0, 1.85, 0.0)};
        for (double[] pose : new double[][] {{2.8, -0.2}, {3.4, 0.4}, {2.8, 0.6}, {4.0, 0.8}, {3.4, 1.2}, {4.6, 1.4}}) {
            double distance = pose[0];
            for (int k = 0; k < 24; k++) {
                double angle = base + Math.toRadians(15.0) * ((k + 1) / 2) * ((k & 1) == 0 ? 1 : -1);
                Vec3 cam = p.add(Math.cos(angle) * distance, 0.0, Math.sin(angle) * distance);
                double y = p.y + pose[1];
                BlockPos foot = BlockPos.containing(cam.x, y, cam.z);
                if (!level.getBlockState(foot).isAir() && !level.getBlockState(foot).canBeReplaced() || !level.getBlockState(foot.above()).isAir()
                        || !level.getBlockState(foot.above(2)).isAir()) {
                    continue;
                }
                Vec3 eye = new Vec3(cam.x, y + 1.62, cam.z);
                boolean hidden = false;
                Vec3 side = new Vec3(-(p.z - cam.z), 0.0, p.x - cam.x).normalize().scale(0.25);
                for (Vec3 point : body) {
                    for (Vec3 target : new Vec3[] {point, point.add(side), point.subtract(side)}) {
                        hidden |= level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType()
                                != HitResult.Type.MISS;
                        for (net.minecraft.world.entity.Entity other : level.getEntities(captain, new AABB(eye, target).inflate(1.0),
                                e -> e != player && !e.isInvisible())) {
                            hidden |= other.getBoundingBox().inflate(0.1).clip(eye, target).isPresent() || other.getBoundingBox().contains(eye);
                        }
                    }
                }
                if (hidden) {
                    continue;
                }
                float yaw = (float) (Math.atan2(-(cam.x - p.x), cam.z - p.z) * 180.0 / Math.PI);
                captain.setYRot(yaw);
                captain.setYHeadRot(yaw);
                captain.setYBodyRot(yaw);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                // ein wenig zur Seite gedreht, damit der Umhang zu sehen ist
                look(player, cam.x, y, cam.z, p.x, p.y + 1.2, p.z);
                KingdomsAtWar.LOGGER.info("[Showcase] Hauptmann von {} Blöcken, {} hoch", distance, pose[1]);
                return;
            }
        }
        look(player, p.x + 3.0, p.y + 0.5, p.z + 3.0, p.x, p.y + 1.2, p.z);
    }

    /** Wer vor der Tafel steht (Herold, Wache, Dorfbewohner), tritt für das Bild ein paar Schritte zur Seite. */
    private static void clearFront(ServerLevel level, BlockPos board) {
        Direction facing = level.getBlockState(board).getOptionalValue(WantedBoardBlock.FACING).orElse(Direction.SOUTH);
        Vec3 front = Vec3.atBottomCenterOf(board).add(facing.getStepX() * 2.0, 0.0, facing.getStepZ() * 2.0);
        Direction side = facing.getCounterClockWise();
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                new AABB(front, front).inflate(3.5, 2.0, 3.5))) {
            Vec3 to = mob.position().add(side.getStepX() * 5.0, 0.0, side.getStepZ() * 5.0);
            mob.teleportTo(to.x, ground(level, to, mob.getY()), to.z);
            mob.setNoAi(true);
        }
    }

    /**
     * Ein Platz für die Bilder mit etwas in der Hand: frei, eben, mit Blick auf das Lager bei {@code center} und vier Blöcken Luft
     * dahinter (für die Kamera von hinten). Gibt die Füße und das Ziel des Blicks.
     */
    private static Vec3[] handSpot(ServerLevel level, BlockPos center) {
        Vec3 aim = Vec3.atBottomCenterOf(center).add(0.0, 1.2, 0.0);
        for (double distance : new double[] {7.5, 9.0, 6.0, 11.0}) {
            for (int k = 0; k < 16; k++) {
                double angle = Math.toRadians(135.0) + Math.toRadians(22.5) * ((k + 1) / 2) * ((k & 1) == 0 ? 1 : -1);
                Vec3 dir = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
                Vec3 at = Vec3.atBottomCenterOf(center).add(dir.scale(distance));
                double y = ground(level, at, center.getY());
                boolean free = true;
                for (double back = 0.0; back <= 4.5 && free; back += 0.5) {
                    Vec3 p = at.add(dir.scale(back));
                    for (int h = 0; h <= 2 && free; h++) {
                        free = level.getBlockState(BlockPos.containing(p.x, y + h, p.z)).isAir();
                    }
                }
                if (free) {
                    return new Vec3[] {new Vec3(at.x, y, at.z), aim};
                }
            }
        }
        Vec3 at = Vec3.atBottomCenterOf(center).add(-6.0, 0.0, 6.0);
        return new Vec3[] {new Vec3(at.x, ground(level, at, center.getY()), at.z), aim};
    }

    private static Gang gang(ServerLevel any, int[] id) {
        return id[0] > 0 ? Gangs.of(any.getServer()).get(id[0]) : null;
    }

    static void wanted(Deque<Step> steps) {
        double[] c = new double[6];
        BlockPos[] board = new BlockPos[1];
        BlockPos[] table = new BlockPos[1];
        int[] gangId = {0};
        double[] mouse = {0, 0, 0};
        ItemStack[] ring = {ItemStack.EMPTY};
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 4200", "gamerule advance_time false", "weather clear", "gamerule spawn_mobs false",
                "difficulty normal", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> VillageShowcase.locate(level, VillageStyle.TIMBER, c)));
        steps.add(Step.until(() -> c[3] != 0, 4000));
        // die Tafel auf dem Dorfplatz
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            board[0] = board(level, c);
            clearFront(level, board[0]);
            ServerPlayer player = player(any);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            frameBoard(level, player, board[0]);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.until(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.level != null && minecraft.player != null && board[0] != null
                    && minecraft.player.blockPosition().distSqr(board[0]) < 100.0
                    && minecraft.level.getChunkSource().hasChunk(board[0].getX() >> 4, board[0].getZ() >> 4);
        }, 1200));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.server(any -> clearFront(any.getServer().overworld(), board[0])));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("steckbrief_1_tafel"));
        // das Fenster der Tafel: drei Steckbriefe
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            atBoard(player, board[0], 1.8, 0.0, 0.0);
            ModNetwork.send(player, WantedBoardPayload.of(level, board[0]));
            for (Bounties.Offer offer : Bounties.offers(level, board[0])) {
                KingdomsAtWar.LOGGER.info("[Showcase] Steckbrief {} {}: Lager {} ({} Blöcke), {} Bronze", offer.first(), offer.epithet(), offer.camp(),
                        Math.round(Math.sqrt(offer.camp().distSqr(board[0]))), offer.reward());
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof WantedBoardScreen, 600));
        steps.add(Step.waitTicks(12));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 400, 200)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("steckbrief_2_fenster"));
        // einen nehmen: Stempel „vergeben“, der Steckbrief in der Hand
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            player.getInventory().clearContent();
            List<Bounties.Offer> offers = Bounties.offers(level, board[0]);
            int index = offers.size() > 1 ? 1 : 0;
            Bounties.take(player, board[0], index);
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                Wanted wanted = player.getInventory().getItem(slot).get(Bounty.WANTED.get());
                if (wanted != null) {
                    gangId[0] = wanted.gang();
                }
            }
            ModNetwork.send(player, WantedBoardPayload.of(level, board[0]));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 400, 200)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("steckbrief_3_vergeben"));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            Gang gang = gang(any, gangId);
            if (gang != null) {
                ModNetwork.send(player, new OpenWantedPayload(Wanted.of(gang), gang.state()));
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof WantedPosterScreen, 600));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("steckbrief_4_steckbrief"));
        steps.add(Step.screen(minecraft -> null));
        // zum Lager: Es entsteht, sobald jemand in die Nähe kommt
        steps.add(Step.hud(false));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            Gang gang = gang(any, gangId);
            if (gang == null) {
                return;
            }
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            BlockPos camp = gang.camp();
            look(player, camp.getX() - 60.5, camp.getY() + 40.0, camp.getZ() + 60.5, camp.getX(), camp.getY(), camp.getZ());
            KingdomsAtWar.LOGGER.info("[Showcase] Zum Lager der Bande {} bei {}", gang.id(), camp);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(2400));
        steps.add(Step.until(() -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            Gang gang = server == null ? null : gang(server.overworld(), gangId);
            return gang != null && gang.state() == Gang.CAMPED;
        }, 2400));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            Gang gang = gang(any, gangId);
            if (gang != null) {
                // die Bande am Feuer halten (für das Bild)
                for (BanditEntity bandit : level.getEntitiesOfClass(BanditEntity.class, new AABB(gang.camp()).inflate(40), b -> b.gang() == gang.id())) {
                    bandit.setNoAi(true);
                }
                frameCamp(level, player(any), gang.camp());
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("steckbrief_5_lager"));
        // der Hauptmann aus der Nähe
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            Gang gang = gang(any, gangId);
            if (gang == null || gang.captain().isEmpty() || !(level.getEntity(gang.captain().get()) instanceof BanditCaptain captain)) {
                KingdomsAtWar.LOGGER.warn("[Showcase] Kein Hauptmann im Lager");
                return;
            }
            captain.setNoAi(true);
            // seine Leute treten für das Bild weit zur Seite, damit niemand vor ihm steht
            for (BanditEntity bandit : level.getEntitiesOfClass(BanditEntity.class, new AABB(gang.camp()).inflate(40), b -> b.gang() == gang.id())) {
                if (bandit != captain) {
                    Vec3 away = Vec3.atBottomCenterOf(gang.camp()).add(0.0, 0.0, -24.0);
                    bandit.teleportTo(away.x, ground(level, away, gang.camp().getY()), away.z);
                }
            }
            frameCaptain(level, player(any), captain, gang.camp());
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("steckbrief_6_hauptmann"));
        // besiegt: sein Ring
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            Gang gang = gang(any, gangId);
            if (gang == null || gang.captain().isEmpty() || !(level.getEntity(gang.captain().get()) instanceof BanditCaptain captain)) {
                return;
            }
            for (BanditEntity bandit : level.getEntitiesOfClass(BanditEntity.class, new AABB(gang.camp()).inflate(40), b -> b.gang() == gang.id())) {
                bandit.setNoAi(false);
            }
            Vec3 at = captain.position();
            captain.hurtServer(level, level.damageSources().playerAttack(player), 10000.0f);
            for (BanditEntity bandit : level.getEntitiesOfClass(BanditEntity.class, new AABB(gang.camp()).inflate(32), b -> b.gang() == gang.id())) {
                if (bandit != captain) {
                    bandit.discard();
                }
            }
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(6))) {
                if (item.getItem().is(Bounty.CAPTAIN_RING.get())) {
                    ring[0] = item.getItem().copy();
                }
                item.discard();
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Siegelring: {}", !ring[0].isEmpty());
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().setItem(0, ring[0].copy());
            player.getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.hud(true));
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(6));
        // Platz 0 der Schnellleiste: links unten im Fenster (176 × 166)
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 8, -83 + 142 + 8)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("steckbrief_7_ring"));
        steps.add(Step.screen(minecraft -> null));
        // Steckbrief, Ring und Tafel in der Hand – beim Lager, mit Blick darauf
        Vec3[] stand = new Vec3[2];
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            Gang gang = gang(any, gangId);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, gang != null ? Bounties.poster(gang) : new ItemStack(Bounty.WANTED_POSTER.get()));
            player.getInventory().setItem(1, ring[0].isEmpty() ? new ItemStack(Bounty.CAPTAIN_RING.get()) : ring[0].copy());
            player.getInventory().setItem(2, new ItemStack(Bounty.WANTED_BOARD.get()));
            player.getInventory().setSelectedSlot(0);
            Vec3[] found = handSpot(level, gang != null ? gang.camp() : player.blockPosition());
            stand[0] = found[0];
            stand[1] = found[1];
            look(player, stand[0].x, stand[0].y, stand[0].z, stand[1].x, stand[1].y, stand[1].z);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        String[] names = {"steckbrief", "ring", "tafel"};
        for (int slot = 0; slot < 3; slot++) {
            int s = slot;
            steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(s)));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("steckbrief_10_hand_" + names[s]));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("steckbrief_11_vorn_" + names[s]));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("steckbrief_12_hinten_" + names[s]));
        }
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        // an der Tafel: das Kopfgeld (mit Chat – sonst schickt der Server die Meldung gar nicht)
        steps.add(Step.hud(true));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, ring[0].copy());
            player.getInventory().setSelectedSlot(0);
            clearFront(player.level(), board[0]);
            atBoard(player, board[0], 2.0, 0.6, 0.0);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            player.setGameMode(GameType.SURVIVAL);
            ItemStack held = player.getInventory().getItem(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            Direction facing = level.getBlockState(board[0]).getOptionalValue(WantedBoardBlock.FACING).orElse(Direction.SOUTH);
            level.getBlockState(board[0]).useItemOn(held, level, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(board[0]), facing, board[0], false));
            KingdomsAtWar.LOGGER.info("[Showcase] Kopfgeld: {} Bronze im Beutel", io.github.sirschrolli.kingdomsatwar.economy.Coins.total(player));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("steckbrief_8_kopfgeld"));
        // der Kartentisch: ein Überfall auf die Karawane – und die Lager der Banden auf der Karte
        steps.add(Step.hud(false));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            player.setGameMode(GameType.CREATIVE);
            // noch ein Steckbrief (der dritte Platz an der Tafel)
            List<Bounties.Offer> offers = Bounties.offers(level, board[0]);
            for (int i = offers.size() - 1; i >= 0; i--) {
                if (offers.get(i).state() < 0) {
                    Bounties.take(player, board[0], i);
                    break;
                }
            }
            double[] near = {board[0].getX() + 6.0, board[0].getZ() + 6.0};
            BlockPos spot = CaravanShowcase.spot(level, new double[] {near[0], near[1], 0, 1});
            level.setBlockAndUpdate(spot, Trade.MAP_TABLE.get().defaultBlockState().setValue(MapTableBlock.FACING, Direction.SOUTH));
            table[0] = spot;
            if (!(level.getBlockEntity(spot) instanceof MapTableBlockEntity map)) {
                return;
            }
            map.setOwner(player);
            List<VillageLocator.Found> villages = map.villagesNow(level);
            BlockPos target = spot.offset(700, 0, 260);
            String name = "Eichenfurt";
            for (VillageLocator.Found v : villages) {
                if (map.distance(v.center()) >= 400 && map.reachable(v.center())) {
                    target = v.center();
                    name = v.name();
                    break;
                }
            }
            long now = level.getGameTime();
            map.setTrip(new Caravan.Trip(target, name, List.of(new ItemStack(Items.WHEAT, 64), new ItemStack(Items.LEATHER, 24)), now - 9000L, now - 1L,
                    false, 46, true, List.of()));
            map.arrive(level);
            Gang robbed = null;
            for (Gang g : Gangs.of(level.getServer()).all()) {
                if (g.table().filter(spot::equals).isPresent()) {
                    robbed = g;
                }
            }
            if (robbed != null) {
                mouse[0] = -178 + 10 + 84 + (robbed.camp().getX() - spot.getX()) / (double) io.github.sirschrolli.kingdomsatwar.trade.TerrainMap.STEP;
                mouse[1] = -98 + 18 + 84 + (robbed.camp().getZ() - spot.getZ()) / (double) io.github.sirschrolli.kingdomsatwar.trade.TerrainMap.STEP;
                mouse[2] = 1;
                KingdomsAtWar.LOGGER.info("[Showcase] Überfallen: Bande {} bei {} (Beute {})", robbed.id(), robbed.camp(), robbed.loot());
            }
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            Vec3 tp = Vec3.atBottomCenterOf(spot);
            look(player, tp.x, ground(level, tp.add(0, 0, 1.8), tp.y), tp.z + 1.8, tp.x, tp.y + 0.9, tp.z);
            player.openMenu(map);
            map.opened(player);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof MapTableScreen screen && screen.ready(), 1200));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> {
            if (mouse[2] > 0) {
                CaravanShowcase.hover(minecraft, mouse[0], mouse[1]);
            }
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("steckbrief_9_karte"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
    }
}
