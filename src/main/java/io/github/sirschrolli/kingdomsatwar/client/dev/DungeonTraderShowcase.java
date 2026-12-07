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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Der Dungeonhändler ({@code haendler}, 3.2.9): In einem echten Dorf der Welt baut er sich seinen Stand am Dorfplatz (so, wie es im Spiel
 * geschieht) – der Stand schräg von vorn, aus der Nähe, von oben über den Platz und bei Nacht, seine drei Gesichter, das Handelsfenster
 * (die Karte unter der Maus), die gekaufte Karte in der Hand und zuletzt am Ziel: Die Karte füllt sich, und vor dem Schlund wartet Manuel.
 * Die Kameras suchen sich ihren Platz selbst (in jedem Dorf steht etwas anderes im Weg: Bäume, Brunnen, Häuser).
 */
final class DungeonTraderShowcase {
    private DungeonTraderShowcase() {}

    private static final class Stage {
        volatile BlockPos center;
        volatile String village = "?";
        volatile DungeonTraders.Stand stand;
        volatile int trader = -1;
        volatile BlockPos gate;
        volatile Vec3 standEye;
        volatile Vec3 standFocus;
        final List<Integer> faces = new ArrayList<>();
    }

    /** Ein Kameravorschlag: Drehung aus der Blickrichtung des Stands (Grad), Abstand, Höhe über dem Boden des Stands. */
    private record Option(double angle, double distance, double up) {}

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
            clock(level, 2600);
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
                    KingdomsAtWar.LOGGER.info("[Showcase] Dungeonhändler: {} am Stand {} (Blick {}, Stand: {})", trader.getName().getString(),
                            stage.stand.home(), stage.stand.facing(), stage.stand.stall());
                }
            }));
            steps.add(Step.waitTicks(20));
        }
        steps.add(settle());

        // ---- der Stand schräg von vorn
        // (der Blickpunkt knapp vor dem Händler, nicht in der Theke – in ihr stünde er hinter Kerzen und Laterne)
        steps.add(camera(stage, true, false, 0.4, 1.5, new Option(30, 5.6, 2.3), new Option(-30, 5.6, 2.3), new Option(40, 5.8, 2.3),
                new Option(-40, 5.8, 2.3), new Option(20, 6.6, 2.4), new Option(-20, 6.6, 2.4), new Option(55, 5.4, 2.2),
                new Option(-55, 5.4, 2.2)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("haendler_stand"));
        // ---- aus der Nähe (unter dem Vordach hindurch)
        steps.add(camera(stage, false, false, 0.0, 1.55, new Option(12, 4.0, 1.8), new Option(-12, 4.0, 1.8), new Option(22, 4.2, 1.8),
                new Option(-22, 4.2, 1.8), new Option(0, 4.4, 1.8), new Option(35, 4.2, 1.85), new Option(-35, 4.2, 1.85)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("haendler_nah"));
        // ---- von oben über den Platz
        steps.add(camera(stage, false, true, 1.0, 1.0, new Option(35, 11.0, 7.0), new Option(-35, 11.0, 7.0), new Option(55, 10.0, 6.5),
                new Option(-55, 10.0, 6.5), new Option(20, 13.0, 8.0), new Option(-20, 13.0, 8.0), new Option(70, 10.0, 7.0),
                new Option(-70, 10.0, 7.0)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("haendler_platz"));
        // ---- bei Nacht (wie das erste Bild)
        steps.add(sync(level -> clock(level, 18000)));
        steps.add(Step.once(minecraft -> minecraft.options.gamma().set(0.35)));      // (bei voller Helligkeit wäre die Nacht Tag)
        steps.add(sync(level -> {
            if (stage.standEye != null) {
                aim(level, stage.standEye, stage.standFocus);
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("haendler_nacht"));
        steps.add(sync(level -> clock(level, 2600)));
        steps.add(Step.once(minecraft -> minecraft.options.gamma().set(1.0)));
        steps.add(Step.waitTicks(10));

        // ---- seine drei Gesichter: auf einem Boden hoch über dem Dorf, der Himmel dahinter (so stört nichts – kein Laternenpfahl,
        // kein Baum, keine Wache); danach ist der Boden wieder fort
        steps.add(sync(level -> studio(level, stage)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("haendler_gesichter"));
        steps.add(sync(level -> {
            for (int id : stage.faces) {
                if (level.getEntity(id) != null) {
                    level.getEntity(id).discard();
                }
            }
            if (stage.stand != null) {
                for (BlockPos pos : studioFloor(studioBase(stage.stand))) {
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }));

        // ---- das Handelsfenster (als Kunde vor der Theke, mit acht Gold und etwas Silber); die Maus auf der Karte
        steps.add(sync(level -> {
            DungeonTraders.Stand stand = stage.stand;
            if (stand == null || !(level.getEntity(stage.trader) instanceof DungeonTrader trader)) {
                return;
            }
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 at = Vec3.atBottomCenterOf(stand.home()).add(stand.facing().getStepX() * 2.2, 0.0, stand.facing().getStepZ() * 2.2);
            look(player, at.x, ground(level, at), at.z, trader.getX(), trader.getY() + 1.5, trader.getZ());
            face(trader, player.getEyePosition());
            player.getInventory().clearContent();
            Coins.give(player, 8 * 81 + 3 * 9);
            Trading.open(player, trader);
        }));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen()
                instanceof io.github.sirschrolli.kingdomsatwar.client.town.TradeScreen, 100));
        // (die Maus springt nach dem Öffnen noch einmal in die Mitte: darum mehrmals auf die Karte)
        for (int k = 0; k < 4; k++) {
            steps.add(Step.waitTicks(5));
            steps.add(Step.once(minecraft -> hover(minecraft, -27, -51)));
        }
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("haendler_handel"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));

        // ---- die gekaufte Karte in der Hand (der Eingang ist das Zeichen auf der Karte)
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
            KingdomsAtWar.LOGGER.info("[Showcase] Dungeonhändler: {} zu {}", map.getHoverName().getString(), stage.gate);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, map);
            // den Blick auf die Karte senken (die Drehung gehört dem Spieler: darum ein Sprung an dieselbe Stelle)
            player.teleportTo(level, player.getX(), player.getY(), player.getZ(), Set.of(), player.getYRot(), 42.0f, true);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("haendler_karte"));

        // ---- am Ziel: erst als Zuschauer hin (die Welt dort entsteht erst), dann zu Fuß vor den Schlund, wo Manuel wartet
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            BlockPos gate = stage.gate;
            if (gate == null) {
                return;
            }
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SPECTATOR);
            for (int cx = (gate.getX() >> 4) - 3; cx <= (gate.getX() >> 4) + 3; cx++) {
                for (int cz = (gate.getZ() >> 4) - 3; cz <= (gate.getZ() >> 4) + 3; cz++) {
                    level.getChunk(cx, cz, ChunkStatus.FULL, true);
                }
            }
            double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gate.getX(), gate.getZ());
            player.teleportTo(level, gate.getX() + 0.5, y + 12.0, gate.getZ() + 12.5, Set.of(), 180.0f, 30.0f, true);
        }));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.waitTicks(200));
        steps.add(settle());
        steps.add(Step.waitForChunks(3000));
        steps.add(sync(level -> {
            BlockPos gate = stage.gate;
            if (gate == null) {
                return;
            }
            // vor das Tor: dorthin, wo Manuel steht (er steht vor der offenen Seite), sonst nach Süden
            Vec3 front = new Vec3(0.0, 0.0, 1.0);
            Vec3 manuelAt = null;
            for (DungeonMasterEntity manuel : level.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(gate).inflate(16.0))) {
                Vec3 d = manuel.position().subtract(Vec3.atBottomCenterOf(gate)).multiply(1.0, 0.0, 1.0);
                if (d.lengthSqr() > 0.5) {
                    front = d.normalize();
                    manuelAt = manuel.position();
                }
            }
            Vec3 at = Vec3.atBottomCenterOf(gate).add(front.scale(10.0));
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 target = manuelAt != null ? manuelAt.add(0.0, 1.6, 0.0) : Vec3.atBottomCenterOf(gate).add(0.0, 2.0, 0.0);
            look(player, at.x, ground(level, at), at.z, target.x, target.y, target.z);
            // (so tief, dass die Karte gut zu sehen ist und Manuel noch darüber steht)
            player.teleportTo(level, player.getX(), player.getY(), player.getZ(), Set.of(), player.getYRot(), 13.0f, true);
            KingdomsAtWar.LOGGER.info("[Showcase] Dungeonhändler: am Ziel {} (Manuel: {})", BlockPos.containing(at), manuelAt);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(200));
        // (die Meldung des Reichs, das hier herrscht, verdeckte die Karte)
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("haendler_karte_ziel"));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Kameras
    // =====================================================================================

    /**
     * Die beste freie Kamera aus den Vorschlägen: Ihr Platz ist Luft (kein Laub, keine Wand), und sie sieht den Händler, seine Theke und den
     * Blickpunkt ({@code focusFront} Blöcke vor ihm, {@code focusUp} hoch) – von oben ({@code overview}) statt des Händlers das Segel.
     * {@code remember}: für das Bild bei Nacht merken.
     */
    private static Step camera(Stage stage, boolean remember, boolean overview, double focusFront, double focusUp, Option... options) {
        return sync(level -> {
            DungeonTraders.Stand stand = stage.stand;
            if (stand == null) {
                return;
            }
            Direction facing = stand.facing();
            Vec3 home = Vec3.atBottomCenterOf(stand.home());
            Vec3 forward = new Vec3(facing.getStepX(), 0.0, facing.getStepZ());
            Vec3 focus = home.add(forward.scale(focusFront)).add(0.0, focusUp, 0.0);
            // (der ganze Kopf unter dem Vordach – darum seine Oberkante –, über der Theke Schädel, Kerzen und Laterne; von oben das Segel)
            List<Vec3> mustSee = overview ? List.of(home.add(forward.scale(0.5)).add(0.0, 4.1, 0.0), home.add(forward.scale(2.4)).add(0.0, 3.6, 0.0))
                    : List.of(home.add(0.0, 1.9, 0.0), home.add(0.0, 1.55, 0.0), home.add(forward.scale(1.0)).add(0.0, 1.7, 0.0), focus);
            // (Dorfbewohner und Wachen, die gerade am Stand vorbeigehen, gehören nicht ins Bild)
            for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                    new AABB(stand.home()).inflate(4.0, 2.0, 4.0), m -> m.getId() != stage.trader && !(m instanceof DungeonTrader))) {
                mob.discard();
            }
            Vec3 eye = pick(level, home, forward, options, mustSee, focus);
            if (eye == null) {
                Option last = options[options.length - 1];
                eye = home.add(forward.yRot((float) Math.toRadians(last.angle())).scale(last.distance())).add(0.0, last.up() + 3.0, 0.0);
                KingdomsAtWar.LOGGER.warn("[Showcase] Dungeonhändler: keine freie Kamera – von oben");
            }
            if (remember) {
                stage.standEye = eye;
                stage.standFocus = focus;
            }
            // (der Händler blickt in die Kamera – sonst schaut er gerade zur Seite, wohin ihn sein Umherblicken führt)
            if (!overview && level.getEntity(stage.trader) instanceof DungeonTrader trader) {
                face(trader, eye);
            }
            player(level).setGameMode(GameType.SPECTATOR);
            aim(level, eye, focus);
        });
    }

    /** Das Wesen steht still und blickt nach {@code target}. */
    private static void face(net.minecraft.world.entity.Mob mob, Vec3 target) {
        mob.setNoAi(true);
        Vec3 d = target.subtract(mob.getEyePosition());
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setXRot(pitch);
    }

    /**
     * Die beste freie Kamera: Ihr Platz ist Luft, sie sieht alles in {@code mustSee}, und im Vordergrund steht so wenig wie möglich
     * (Mauern, Stämme, Dächer); sonst zählt, wie nah sie dem ersten Vorschlag kommt (erst die Vorschläge, dann Winkel in Zehnerschritten,
     * Abstand und Höhe etwas mehr). {@code null}, wenn keine frei ist.
     */
    private static @Nullable Vec3 pick(ServerLevel level, Vec3 base, Vec3 forward, Option[] options, List<Vec3> mustSee, Vec3 focus) {
        Option ideal = options[0];
        List<Option> all = new ArrayList<>(List.of(options));
        for (int a = -80; a <= 80; a += 10) {
            for (double d = Math.max(2.5, ideal.distance() - 1.5); d <= ideal.distance() + 3.0; d += 0.75) {
                for (double u = Math.max(1.4, ideal.up() - 0.3); u <= ideal.up() + 2.4; u += 0.3) {
                    all.add(new Option(a, d, u));
                }
            }
        }
        Vec3 best = null;
        double bestScore = Double.MAX_VALUE;
        int bestClutter = -1;
        for (int i = 0; i < all.size(); i++) {
            Option o = all.get(i);
            Vec3 eye = view(level, base, forward, o, mustSee);
            if (eye == null) {
                continue;
            }
            int clutter = clutter(level, eye, focus, base.y);
            double score = clutter * 4.0 + Math.abs(o.angle() - ideal.angle()) / 10.0 + Math.abs(o.distance() - ideal.distance())
                    + Math.abs(o.up() - ideal.up()) * 1.5 + (i < options.length ? i * 0.3 : 2.0);
            if (score < bestScore) {
                bestScore = score;
                best = eye;
                bestClutter = clutter;
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Dungeonhändler: Kamera {} (im Vordergrund {} von 25)", best, bestClutter);
        return best;
    }

    /**
     * Wie viel im Vordergrund steht: 5 × 5 Strahlen über das Bild (in der Tiefe des Blickpunkts), die schon auf dem ersten guten halben
     * Weg an etwas stoßen, das höher ist als der Boden des Stands – eine Mauer, ein Stamm, ein Dach. (Der Boden selbst zählt nicht, und was
     * nah beim Stand steht, gehört zum Bild.)
     */
    private static int clutter(ServerLevel level, Vec3 eye, Vec3 focus, double floor) {
        Vec3 view = focus.subtract(eye);
        double distance = view.length();
        Vec3 dir = view.normalize();
        Vec3 right = dir.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = right.cross(dir).normalize();
        int count = 0;
        for (int sx = -2; sx <= 2; sx++) {
            for (int sy = -2; sy <= 2; sy++) {
                Vec3 target = focus.add(right.scale(sx * 0.45 * distance)).add(up.scale(sy * 0.25 * distance));
                HitResult hit = level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                        CollisionContext.empty()));
                if (hit.getType() != HitResult.Type.MISS && hit.getLocation().y > floor + 0.6
                        && hit.getLocation().distanceTo(eye) < 0.55 * eye.distanceTo(target)) {
                    count++;
                }
            }
        }
        return count;
    }

    /** Die Kamera dieses Vorschlags, wenn ihr Platz frei ist und sie alles in {@code mustSee} sieht. */
    private static @Nullable Vec3 view(ServerLevel level, Vec3 base, Vec3 forward, Option o, List<Vec3> mustSee) {
        Vec3 eye = base.add(forward.yRot((float) Math.toRadians(o.angle())).scale(o.distance())).add(0.0, o.up(), 0.0);
        if (!air(level, eye)) {
            return null;
        }
        for (Vec3 target : mustSee) {
            if (blocked(level, eye, target)) {
                return null;
            }
        }
        return eye;
    }

    /** Wo der Boden für die Gesichter liegt: hoch über dem Stand. */
    private static BlockPos studioBase(DungeonTraders.Stand stand) {
        return new BlockPos(stand.home().getX(), 214, stand.home().getZ());
    }

    /** Der Boden für die Gesichter (so breit und tief, dass die Kamera nirgends über seinen Rand sieht – nur der Himmel dahinter). */
    private static Iterable<BlockPos> studioFloor(BlockPos base) {
        return BlockPos.betweenClosed(base.offset(-8, -1, -5), base.offset(8, -1, 3));
    }

    /** Die drei Gesichter nebeneinander auf einem Boden aus Steinziegeln hoch über dem Dorf, zur Kamera gewandt (nach Süden). */
    private static void studio(ServerLevel level, Stage stage) {
        DungeonTraders.Stand stand = stage.stand;
        if (stand == null) {
            return;
        }
        BlockPos base = studioBase(stand);
        for (BlockPos pos : studioFloor(base)) {
            int dx = pos.getX() - base.getX();
            int dz = pos.getZ() - base.getZ();
            boolean edge = Math.abs(dx) == 8 || dz == -5 || dz == 3;
            level.setBlock(pos, (edge ? net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE
                    : net.minecraft.world.level.block.Blocks.STONE_BRICKS).defaultBlockState(), 3);
        }
        for (int k = 0; k < DungeonTrader.VARIANTS; k++) {
            DungeonTrader face = ModEntities.DUNGEON_TRADER.get().create(level, EntitySpawnReason.COMMAND);
            if (face == null) {
                continue;
            }
            double x = base.getX() + 0.5 + (k - 1) * 1.45;
            face.setup(k, new String[] {"Konrad", "Wendel", "Greta"}[k], BlockPos.containing(x, base.getY(), base.getZ() + 0.5));
            float yaw = (k - 1) * 12.0f;                                    // (die äußeren ein wenig zur Kamera gedreht, wie für ein Bild)
            face.snapTo(x, base.getY(), base.getZ() + 0.5, yaw, 0.0f);
            face.setYHeadRot(yaw);
            face.setYBodyRot(yaw);
            face.setNoAi(true);
            level.addFreshEntity(face);
            stage.faces.add(face.getId());
        }
        player(level).setGameMode(GameType.SPECTATOR);
        aim(level, new Vec3(base.getX() + 0.5, base.getY() + 1.5, base.getZ() + 0.5 + 3.3), new Vec3(base.getX() + 0.5, base.getY() + 1.05,
                base.getZ() + 0.5));
    }

    /** Stellt die Uhr dieser Welt (seit 26.x hat jede Welt ihre Uhren; der Befehl „time set“ vom Spieler aus kam hier nicht an). */
    private static void clock(ServerLevel level, int ticks) {
        level.dimensionTypeRegistration().value().defaultClock().ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    /** Die Kamera (Augen) nach {@code eye}, Blick auf {@code focus}. */
    private static void aim(ServerLevel level, Vec3 eye, Vec3 focus) {
        Vec3 d = focus.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        player(level).teleportTo(level, eye.x, eye.y - 1.62, eye.z, Set.of(), yaw, pitch, true);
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

    /** Die Maus auf eine Stelle im Fenster ({@code fromCenterX}, {@code fromCenterY} in GUI-Punkten von der Mitte). */
    private static void hover(net.minecraft.client.Minecraft minecraft, int fromCenterX, int fromCenterY) {
        double scale = minecraft.getWindow().getGuiScale();
        double x = (minecraft.getWindow().getGuiScaledWidth() / 2.0 + fromCenterX) * scale;
        double y = (minecraft.getWindow().getGuiScaledHeight() / 2.0 + fromCenterY) * scale;
        try {
            for (String name : new String[] {"xpos", "ypos"}) {
                java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, name.equals("xpos") ? x : y);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Die Höhe des Bodens unter {@code at} (der erste freie Block über dem Boden). */
    private static double ground(ServerLevel level, Vec3 at) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
    }

    /** Ist hier Luft (oder etwas ohne Gestalt wie Gras), aber kein Laub? */
    private static boolean air(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        BlockState state = level.getBlockState(pos);
        return !state.is(net.minecraft.tags.BlockTags.LEAVES) && state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean blocked(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty())).getType()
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
