package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.datafixers.util.Pair;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleAct;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleKind;
import io.github.sirschrolli.kingdomsatwar.registry.Whales;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Die Wale in einem echten, tiefen Meer: über Wasser (Sprung, Blas, Fluke, Flosse, Rudel) und darunter (jede Art aus der Nähe, Gesang). */
final class WhaleShowcase {
    private static final class Sea {
        double x;
        double z;
        int top;
        volatile boolean ready;
        final WhaleEntity[] pod = new WhaleEntity[6];
        /** Woran die Kamera hängt (weich nachgeführt). */
        Vec3 seen;
    }

    private WhaleShowcase() {}

    /** Sucht das nächste Meer dieser Art und darin eine weite, tiefe Stelle. */
    private static void locate(Deque<Step> steps, Sea sea, ResourceKey<Biome> key, int depth) {
        steps.add(Step.command("gamerule spawn_mobs false"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(9);
            minecraft.options.fov().set(62);
        }));
        steps.add(Step.server(level -> {
            Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(biome -> biome.is(key), new BlockPos(0, 50, 0), 6400, 32, 64);
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            sea.top = generator.getSeaLevel();
            BlockPos at = found == null ? BlockPos.ZERO : found.getFirst();
            int best = -1;
            for (int r = 0; r <= 360; r += 24) {
                for (int k = 0; k < Math.max(1, r / 6); k++) {
                    double a = k * Math.PI * 2.0 / Math.max(1, r / 6);
                    int x = at.getX() + (int) (Math.cos(a) * r);
                    int z = at.getZ() + (int) (Math.sin(a) * r);
                    int least = 99;
                    for (int i = 0; i < 9 && least > best; i++) {
                        int dx = i == 8 ? 0 : (int) (Math.cos(i * Math.PI / 4.0) * 44);
                        int dz = i == 8 ? 0 : (int) (Math.sin(i * Math.PI / 4.0) * 44);
                        least = Math.min(least, sea.top - generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random));
                    }
                    if (least > best) {
                        best = least;
                        sea.x = x + 0.5;
                        sea.z = z + 0.5;
                    }
                }
                if (best >= depth) {
                    break;
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Meer {} bei {} {}, mindestens {} tief", key.identifier(), (int) sea.x, (int) sea.z, best);
            sea.ready = true;
        }));
        steps.add(Step.until(() -> sea.ready, 6000));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.1f %d %.1f", sea.x, sea.top + 4, sea.z))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(3000));
    }

    private static void clear(ServerLevel level, Sea sea) {
        for (WhaleEntity whale : level.getEntitiesOfClass(WhaleEntity.class, new AABB(sea.x, sea.top, sea.z, sea.x, sea.top, sea.z).inflate(200.0, 100.0, 200.0))) {
            whale.discard();
        }
    }

    /** Setzt einen Wal aus: {@code down} Blöcke unter der Oberfläche, {@code yaw} wohin er schaut. */
    private static WhaleEntity put(ServerLevel level, Sea sea, WhaleKind kind, double dx, double down, double dz, float yaw, float size) {
        WhaleEntity whale = Whales.type(kind).create(level, EntitySpawnReason.COMMAND);
        whale.snapTo(sea.x + dx, sea.top - down - kind.height * 0.5, sea.z + dz, yaw, 0.0f);
        whale.yBodyRot = whale.yHeadRot = yaw;
        whale.grow(size);
        whale.setPersistenceRequired();
        whale.holdBreath(6000);
        level.addFreshEntity(whale);
        return whale;
    }

    private static void eye(Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Mth.atan2(d.x, d.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.snapTo(eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static Vec3 middle(Sea sea, int who, double t) {
        WhaleEntity whale = sea.pod[who];
        Entity seen = whale == null ? null : Minecraft.getInstance().level.getEntity(whale.getId());
        return seen == null ? new Vec3(sea.x, sea.top - 2.0, sea.z) : seen.getPosition((float) (t - Math.floor(t))).add(0.0, seen.getBbHeight() * 0.5, 0.0);
    }

    /** Die Kamera hält sich neben dem Wal: {@code angle} (Grad um ihn herum), {@code far}, {@code high} über der Oberfläche; {@code keep}: So hoch schaut sie mindestens. */
    private static void film(Deque<Step> steps, Sea sea, String name, int ticks, int who, double angle, double turn, double far, double high, double keep) {
        steps.add(Step.once(minecraft -> sea.seen = null));
        steps.add(Step.record(name, ticks, f -> { }, f -> 2, t -> {
            Vec3 now = middle(sea, who, t);
            sea.seen = sea.seen == null ? now : sea.seen.add(now.subtract(sea.seen).scale(0.10));
            double a = (angle + turn * t / ticks) * Mth.DEG_TO_RAD;
            Vec3 eye = new Vec3(sea.seen.x + Math.cos(a) * far, sea.top + high, sea.seen.z + Math.sin(a) * far);
            eye(eye, new Vec3(sea.seen.x, Math.max(sea.top + keep, sea.seen.y), sea.seen.z));
        }));
    }

    private static void look(Deque<Step> steps, Sea sea, double dx, double high, double dz, double tx, double ty, double tz) {
        steps.add(Step.once(minecraft -> {
            eye(new Vec3(sea.x + dx, sea.top + high, sea.z + dz), new Vec3(sea.x + tx, sea.top + ty, sea.z + tz));
            LocalPlayer p = minecraft.player;
            p.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
        }));
    }

    /** Über Wasser, am Nachmittag. */
    static void surface(Deque<Step> steps) {
        Sea sea = new Sea();
        locate(steps, sea, Biomes.DEEP_LUKEWARM_OCEAN, 26);
        steps.add(Step.command("time set 8200"));
        // der Buckelwal springt
        look(steps, sea, 14.0, 2.4, 6.0, 0.0, 1.0, 0.0);
        steps.add(Step.waitTicks(120));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.server(level -> {
            clear(level, sea);
            sea.pod[0] = put(level, sea, WhaleKind.HUMPBACK, 0.0, 9.0, -14.0, 0.0f, 1.0f);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> sea.pod[0].perform(level, WhaleAct.BREACH)));
        film(steps, sea, "film_wal_sprung", 190, 0, 18.0, 14.0, 15.0, 2.2, 1.6);
        steps.add(Step.screenshot("wal_gischt"));
        // er taucht auf, bläst und hebt beim Abtauchen die Fluke
        steps.add(Step.server(level -> {
            clear(level, sea);
            sea.pod[0] = put(level, sea, WhaleKind.HUMPBACK, 0.0, 3.0, -10.0, 0.0f, 1.0f);
            sea.pod[0].holdBreath(0);
        }));
        steps.add(Step.until(() -> sea.pod[0] != null && sea.pod[0].isResting(), 300));
        film(steps, sea, "film_wal_blas", 130, 0, 30.0, 16.0, 13.0, 2.6, 0.4);
        steps.add(Step.server(level -> sea.pod[0].perform(level, WhaleAct.DIVE)));
        film(steps, sea, "film_wal_fluke", 130, 0, 132.0, -14.0, 13.0, 2.6, 0.6);
        // er winkt und schlägt mit der Fluke
        for (WhaleAct act : new WhaleAct[] {WhaleAct.WAVE, WhaleAct.SLAP}) {
            steps.add(Step.server(level -> {
                clear(level, sea);
                sea.pod[0] = put(level, sea, WhaleKind.HUMPBACK, 0.0, 1.0, -6.0, 0.0f, 1.0f);
                sea.pod[0].perform(level, act);
            }));
            film(steps, sea, act == WhaleAct.WAVE ? "film_wal_winken" : "film_wal_schlag", act == WhaleAct.WAVE ? 110 : 60, 0, act == WhaleAct.WAVE ? 12.0 : 140.0, 10.0, 11.0, 2.6, 0.4);
        }
        // ein Rudel Schwertwale
        steps.add(Step.server(level -> {
            clear(level, sea);
            for (int i = 0; i < 4; i++) {
                sea.pod[i] = put(level, sea, WhaleKind.ORCA, (i - 1.5) * 3.6, 2.4, -12.0 - (i % 2) * 4.0, 0.0f, i == 3 ? 0.55f : 1.0f);
                sea.pod[i].holdBreath(i * 12);
            }
        }));
        steps.add(Step.until(() -> sea.pod[0] != null && sea.pod[0].isResting(), 300));
        film(steps, sea, "film_wal_rudel", 150, 1, 24.0, 20.0, 12.0, 2.3, 0.4);
        steps.add(Step.server(level -> {
            clear(level, sea);
            sea.pod[0] = put(level, sea, WhaleKind.ORCA, 0.0, 7.0, -10.0, 0.0f, 1.0f);
            sea.pod[0].perform(level, WhaleAct.BREACH);
        }));
        film(steps, sea, "film_wal_orca", 130, 0, 10.0, 12.0, 11.0, 1.9, 1.2);
        // der Größte bläst
        steps.add(Step.server(level -> {
            clear(level, sea);
            sea.pod[0] = put(level, sea, WhaleKind.BLUE, 0.0, 3.4, -12.0, 0.0f, 1.0f);
            sea.pod[0].holdBreath(0);
        }));
        steps.add(Step.until(() -> sea.pod[0] != null && sea.pod[0].isResting(), 400));
        film(steps, sea, "film_wal_blau", 130, 0, 30.0, 14.0, 20.0, 3.4, 1.4);
        steps.add(Step.server(level -> clear(level, sea)));
        steps.add(Step.hud(true));
        steps.add(Step.command("gamerule spawn_mobs true"));
    }

    /** Unter Wasser, bei Tag: jede Art zieht an der Kamera vorbei. */
    static void below(Deque<Step> steps) {
        Sea sea = new Sea();
        locate(steps, sea, Biomes.DEEP_OCEAN, 26);
        steps.add(Step.command("time set 6000"));
        look(steps, sea, 10.0, -9.0, 4.0, 0.0, -9.0, 0.0);
        steps.add(Step.waitTicks(200));                                                         // (die Augen gewöhnen sich ans Wasser)
        steps.add(Step.waitForChunks(3000));
        for (WhaleKind kind : WhaleKind.values()) {
            steps.add(Step.server(level -> {
                clear(level, sea);
                sea.pod[0] = put(level, sea, kind, 0.0, 9.0, -10.0, 0.0f, 1.0f);
                if (kind == WhaleKind.HUMPBACK) {
                    sea.pod[1] = put(level, sea, kind, 2.6, 8.6, -10.5, 0.0f, 0.5f);
                } else if (kind == WhaleKind.ORCA || kind == WhaleKind.NARWHAL) {
                    sea.pod[1] = put(level, sea, kind, 3.4, 9.6, -13.0, 0.0f, 1.0f);
                    sea.pod[2] = put(level, sea, kind, -3.4, 8.0, -14.0, 0.0f, 1.0f);
                }
            }));
            steps.add(Step.waitTicks(30));
            double far = 4.0 + kind.length * 0.62;
            film(steps, sea, "film_tiefe_" + kind.shape, 130, 0, 58.0, -56.0, far, -8.6, -40.0);
            steps.add(Step.screenshot("tiefe_" + kind.shape));
        }
        // der Sänger hängt mit dem Kopf nach unten im Blauen
        steps.add(Step.server(level -> {
            clear(level, sea);
            sea.pod[0] = put(level, sea, WhaleKind.HUMPBACK, 0.0, 10.0, 0.0, 0.0f, 1.0f);
            sea.pod[0].perform(level, WhaleAct.SING);
        }));
        steps.add(Step.waitTicks(90));
        film(steps, sea, "film_tiefe_gesang", 140, 0, 20.0, 50.0, 11.0, -10.0, -40.0);
        steps.add(Step.server(level -> clear(level, sea)));
        steps.add(Step.hud(true));
        steps.add(Step.command("gamerule spawn_mobs true"));
    }
}
