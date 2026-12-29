package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerOrders;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Herrscher (seit 2.0): {@code herrscher} zeigt die vier großen Herrscher in beiden Phasen, {@code herrscher_kampf} ihre
 * Attacken im Augenblick des Treffers (die Welt läuft dabei Tick für Tick, damit Umhang und Leuchtspur stimmen), {@code herrscher_film}
 * einen Zweikampf als Bildfolge.
 */
final class RulerShowcase {
    private static final String TAG = "kaw_ruler_stage";
    private static final int OX = 0;
    private static final int OZ = 3200;

    private RulerShowcase() {}

    private static final class Stage {
        int y;
        int lord = -1;
        int foe = -1;
        boolean ready;
    }

    private static void prepare(Deque<Step> steps, Stage stage) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(0.8);
            minecraft.options.fov().set(50);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_wardens false", "difficulty normal", "gamerule advance_time false",
                "time set 2200", "weather clear", "gamemode spectator", "tp @s " + OX + " 100 " + OZ}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            build(level, stage);
            stage.ready = true;
        }));
        steps.add(Step.until(() -> stage.ready, 2000));
        steps.add(Step.waitTicks(20));
    }

    /** Der Hof, auf dem sie stehen: heller Stein, dahinter eine Mauer mit Laternen. */
    private static void build(ServerLevel level, Stage stage) {
        stage.y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, OX, OZ);
        BlockState[] floor = {Blocks.POLISHED_ANDESITE.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()};
        for (int x = -18; x <= 18; x++) {
            for (int z = -12; z <= 14; z++) {
                BlockPos pos = new BlockPos(OX + x, stage.y - 1, OZ + z);
                level.setBlock(pos, floor[(x + 100) % 3 == 0 && (z + 100) % 3 == 0 ? 0 : Math.floorMod(x * 7 + z * 13 + x * z, 5) == 0 ? 2 : 1], Block.UPDATE_CLIENTS);
                for (int y = 0; y < 14; y++) {
                    level.setBlock(pos.above(1 + y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int x = -18; x <= 18; x++) {
            for (int y = 0; y < 6; y++) {
                boolean pillar = Math.floorMod(x, 6) == 0;
                BlockState state = pillar ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : y == 5 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                level.setBlock(new BlockPos(OX + x, stage.y + y, OZ - 12), state, Block.UPDATE_CLIENTS);
            }
            if (Math.floorMod(x, 6) == 0) {
                level.setBlock(new BlockPos(OX + x, stage.y + 6, OZ - 12), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static Realm realm(RulerLook look) {
        for (Realm realm : Realm.values()) {
            if (RulerLook.of(realm) == look && realm.great()) {
                return realm;
            }
        }
        return Realm.values()[0];
    }

    private static RealmLordEntity lord(ServerLevel level, Stage stage, RulerLook look, double x, double z, float yaw, boolean still) {
        RealmLordEntity lord = (RealmLordEntity) ModEntities.REALM_WARRIORS.get(WarriorRole.LORD).get().create(level, EntitySpawnReason.COMMAND);
        lord.setRealm(realm(look));
        place(level, lord, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        return lord;
    }

    private static void place(ServerLevel level, Mob mob, Vec3 at, float yaw, boolean still) {
        mob.setNoAi(still);
        mob.setPersistenceRequired();
        mob.addTag(TAG);
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        level.addFreshEntity(mob);
    }

    private static void clear(ServerLevel level, Stage stage) {
        AABB box = new AABB(OX - 60, stage.y - 10, OZ - 60, OX + 60, stage.y + 60, OZ + 60);
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
            e.discard();
        }
        stage.lord = -1;
        stage.foe = -1;
    }

    private static Step at(Stage stage, double x, double y, double z, double tx, double ty, double tz) {
        return Step.once(minecraft -> look(minecraft, new Vec3(OX + x, stage.y + y, OZ + z), new Vec3(OX + tx, stage.y + ty, OZ + tz)));
    }

    private static void look(Minecraft minecraft, Vec3 eye, Vec3 target) {
        Vec3 look = target.subtract(eye);
        float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
        minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch));
    }

    /** Die Welt läuft {@code ticks} Ticks, einen nach dem anderen (jeder wird gezeichnet); bei den genannten Ticks entsteht ein Bild. */
    private static Step stepwise(int ticks, Map<Integer, String> shots, Consumer<Minecraft> before) {
        int[] state = new int[3];
        return (minecraft, t) -> {
            switch (state[1]) {
                case 0 -> {
                    before.accept(minecraft);
                    minecraft.player.connection.sendCommand("tick step 1");
                    state[1] = 1;
                    state[2] = 0;
                }
                case 1 -> {
                    if (++state[2] >= 3) {
                        state[1] = 2;
                    }
                }
                default -> {
                    String name = shots.get(state[0]);
                    if (name != null) {
                        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> { });
                    }
                    state[0]++;
                    state[1] = 0;
                }
            }
            return state[0] >= ticks;
        };
    }

    // =====================================================================================
    // Die vier in beiden Phasen
    // =====================================================================================

    static void portraits(Deque<Step> steps) {
        Stage stage = new Stage();
        prepare(steps, stage);
        for (int phase = 1; phase <= 2; phase++) {
            int p = phase;
            steps.add(Step.server(level -> {
                clear(level, stage);
                double x = -5.4;
                for (RulerLook look : RulerLook.values()) {
                    lord(level, stage, look, x, 0.0, (float) (x * -3.0), true).forcePhase(p);
                    x += 3.6;
                }
            }));
            steps.add(at(stage, 0.0, 2.6, 13.5, 0.0, 1.35, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("herrscher_alle_" + phase));
            double x = -5.4;
            for (RulerLook look : RulerLook.values()) {
                steps.add(at(stage, x + 1.2, 1.9, 4.6, x + 0.1, 1.42, 0.0));
                steps.add(Step.waitTicks(16));
                steps.add(Step.screenshot("herrscher_" + look.id() + "_" + phase));
                x += 3.6;
            }
        }
    }

    // =====================================================================================
    // Attacken
    // =====================================================================================

    /** Attacke, Tick des Bilds (0: der erste Treffer), Winkel der Kamera zur Linie Herrscher–Gegner (Grad), Abstand, Höhe, Abstand des Gegners. */
    private record Shot(RulerLook look, int phase, String clip, int tick, double angle, double distance, double height, double foe) {}

    private static final Shot[] SHOTS = {
            new Shot(RulerLook.HARALD, 1, "hieb", 0, 62, 6.6, 1.9, 2.8),
            new Shot(RulerLook.HARALD, 1, "beben", 0, 55, 8.0, 3.0, 3.0),
            new Shot(RulerLook.HARALD, 1, "hakenzug", 12, 62, 7.0, 2.2, 3.4),
            new Shot(RulerLook.HARALD, 1, "schildkante", 9, 60, 6.6, 1.9, 2.4),
            new Shot(RulerLook.HARALD, 2, "fallbeil", 18, 60, 7.4, 2.0, 3.0),
            new Shot(RulerLook.HARALD, 2, "geroell", 19, 58, 10.0, 3.4, 8.0),
            new Shot(RulerLook.HARALD, 2, "pendel", 24, 62, 7.4, 2.2, 3.0),
            new Shot(RulerLook.HARALD, 2, "sprung", 0, 70, 10.0, 3.0, 7.0),
            new Shot(RulerLook.MORWEN, 1, "maehen", 0, 58, 7.2, 2.0, 2.8),
            new Shot(RulerLook.MORWEN, 1, "gegenschwung", 0, 60, 7.2, 2.2, 2.8),
            new Shot(RulerLook.MORWEN, 1, "nackenhieb", 12, 60, 7.4, 2.2, 3.4),
            new Shot(RulerLook.MORWEN, 1, "stabrad", 12, 58, 7.0, 2.0, 3.4),
            new Shot(RulerLook.MORWEN, 2, "todesrad", 0, 62, 7.6, 2.2, 3.0),
            new Shot(RulerLook.MORWEN, 2, "aufspiessen", 25, 62, 8.4, 2.6, 3.2),
            new Shot(RulerLook.MORWEN, 2, "sensenwurf", 18, 65, 11.0, 3.2, 8.0),
            new Shot(RulerLook.KASIMIR, 1, "doppelschlag", 0, 60, 6.8, 2.0, 2.6),
            new Shot(RulerLook.KASIMIR, 1, "rad", 18, 58, 7.0, 1.9, 3.4),
            new Shot(RulerLook.KASIMIR, 1, "stabsprung", 12, 62, 7.6, 2.2, 5.0),
            new Shot(RulerLook.KASIMIR, 2, "scherenlauf", 0, 62, 7.6, 2.0, 4.6),
            new Shot(RulerLook.KASIMIR, 2, "fontaene", 0, 60, 7.0, 2.2, 2.6),
            new Shot(RulerLook.KASIMIR, 2, "doppelstoss", 0, 60, 7.0, 2.0, 3.4),
            new Shot(RulerLook.ANSGAR, 1, "ausfall", 0, 60, 6.8, 1.9, 3.8),
            new Shot(RulerLook.ANSGAR, 1, "kreuzhieb", 0, 58, 6.4, 1.9, 2.6),
            new Shot(RulerLook.ANSGAR, 1, "rolle", 7, 62, 6.8, 1.6, 3.6),
            new Shot(RulerLook.ANSGAR, 2, "acht", 0, 60, 6.6, 1.9, 2.6),
            new Shot(RulerLook.ANSGAR, 2, "sturzflug", 0, 66, 8.4, 2.6, 6.0),
            new Shot(RulerLook.ANSGAR, 2, "schwanengesang", 30, 60, 7.6, 2.4, 2.8)};

    static void attacks(Deque<Step> steps) {
        Stage stage = new Stage();
        prepare(steps, stage);
        steps.add(at(stage, 5.0, 2.2, 6.0, 0.0, 1.3, 0.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        for (Shot shot : SHOTS) {
            String name = shot.look.id() + "_" + shot.clip;
            if (!Step.wanted(name)) {
                continue;
            }
            duel(steps, stage, shot.look, shot.phase, shot.foe);
            steps.add(Step.server(level -> {
                if (level.getEntity(stage.lord) instanceof RealmLordEntity lord) {
                    lord.start(level, shot.clip);
                }
            }));
            RulerTimes.Move move = shot.look.moves().get(shot.clip);
            int tick = shot.tick > 0 ? shot.tick : Math.round(move.at("hit")[0]);
            Map<Integer, String> shots = new TreeMap<>();
            shots.put(tick, name);
            steps.add(camera(stage, shot));
            steps.add(stepwise(tick + 1, shots, minecraft -> { }));
            steps.add(Step.command("tick unfreeze"));
            steps.add(Step.waitTicks(4));
        }
        // die Befehle: Pfeilregen, Raben
        order(steps, stage, RulerLook.KASIMIR, "arrows", 46, "kasimir_pfeilregen", 9.0);
        order(steps, stage, RulerLook.MORWEN, "ravens", 54, "morwen_raben", 6.0);
    }

    private static void duel(Deque<Step> steps, Stage stage, RulerLook look, int phase, double foe) {
        steps.add(Step.server(level -> {
            clear(level, stage);
            RealmLordEntity lord = lord(level, stage, look, 0.0, 0.0, -90.0f, false);
            lord.forcePhase(phase);
            stage.lord = lord.getId();
            Mob soldier = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
            soldier.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
            soldier.setHealth(1000.0f);
            place(level, soldier, new Vec3(OX + foe, stage.y, OZ), 90.0f, true);
            stage.foe = soldier.getId();
            lord.setTarget(soldier);
        }));
        steps.add(Step.command("tick freeze"));
        steps.add(Step.waitTicks(8));
    }

    /** Neben die Linie Herrscher (0) – Gegner (nach Osten). */
    private static Step camera(Stage stage, Shot shot) {
        double mid = Math.min(shot.foe * 0.45, 3.4);
        double a = Math.toRadians(shot.angle);
        return at(stage, mid + Math.cos(a) * shot.distance, shot.height, Math.sin(a) * shot.distance, mid * 0.8, 1.25, 0.0);
    }

    private static void order(Deque<Step> steps, Stage stage, RulerLook look, String order, int tick, String name, double foe) {
        if (!Step.wanted(name)) {
            return;
        }
        duel(steps, stage, look, 1, foe);
        steps.add(Step.server(level -> {
            if (level.getEntity(stage.lord) instanceof RealmLordEntity lord) {
                RulerOrders.force(lord, level, order);
            }
        }));
        steps.add(camera(stage, new Shot(look, 1, order, tick, 58, 11.0, 4.2, foe)));
        Map<Integer, String> shots = new TreeMap<>();
        shots.put(tick, name);
        steps.add(stepwise(tick + 1, shots, minecraft -> { }));
        steps.add(Step.command("tick unfreeze"));
        steps.add(Step.waitTicks(4));
    }

    // =====================================================================================
    // Der Thron
    // =====================================================================================

    static void throne(Deque<Step> steps) {
        Stage stage = new Stage();
        prepare(steps, stage);
        for (RulerLook look : RulerLook.values()) {
            steps.add(Step.server(level -> {
                clear(level, stage);
                BlockPos seat = new BlockPos(OX, stage.y, OZ - 2);
                BlockState stairs = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
                level.setBlockAndUpdate(seat, stairs);
                level.setBlockAndUpdate(seat.north(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(seat.north().above(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                RealmLordEntity lord = lord(level, stage, look, 0.0, 0.0, 0.0f, false);
                stage.lord = lord.getId();
                lord.sitOn(level, seat, Direction.SOUTH);
            }));
            steps.add(at(stage, 2.0, 2.2, 3.4, 0.0, 1.35, -1.6));
            steps.add(Step.waitTicks(40));
            steps.add(Step.waitForChunks(400));
            steps.add(Step.screenshot("herrscher_thron_" + look.id()));
        }
    }

    /** Ein Zweikampf als Bildfolge ({@code -Dkingdomsatwar.herrscher=harald}). */
    static void film(Deque<Step> steps) {
        Stage stage = new Stage();
        prepare(steps, stage);
        RulerLook look = RulerLook.byId(System.getProperty("kingdomsatwar.herrscher", "harald"));
        duel(steps, stage, look, 1, 5.0);
        steps.add(at(stage, 5.0, 2.4, 9.0, 1.5, 1.2, 0.0));
        steps.add(Step.record("herrscher_film", 400, minecraft -> {
            Entity lord = minecraft.level == null ? null : minecraft.level.getEntity(stage.lord);
            Entity foe = minecraft.level == null ? null : minecraft.level.getEntity(stage.foe);
            if (lord instanceof LivingEntity && foe instanceof LivingEntity) {
                Vec3 mid = lord.position().lerp(foe.position(), 0.5);
                look(minecraft, mid.add(1.5, 2.4, 8.5), mid.add(0.0, 1.2, 0.0));
            }
        }));
    }
}
