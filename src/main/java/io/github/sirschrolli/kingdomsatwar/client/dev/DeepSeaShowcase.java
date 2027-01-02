package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.DeepFishEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.DeepFish;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerBiomes;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerTerrain;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.BlackSmokerFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeaArchFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.WhaleFallFeature;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Das tiefe Urmeer im Bild (seit 2.0): jede Landschaft ganz unten, der Abbruch am Schelf, Tiefenschlinger und Blitzaal. */
final class DeepSeaShowcase {
    /** Ein Ort: sein Name, sein Biom, woran man ihn erkennt, wie weit und hoch die Kamera davon steht. */
    private record Place(String name, ResourceKey<Biome> biome, Predicate<BlockState> mark, double far, double high) {}

    private static final List<Place> PLACES = List.of(
            new Place("schlot", UrmeerBiomes.VENT_FIELDS, s -> s.is(SeaBlocks.VENT_ROCK.get()) || s.is(SeaBlocks.HYDROTHERMAL_VENT.get()), 21.0, 9.0),
            new Place("knochen", UrmeerBiomes.BONE_FIELDS, s -> s.is(Blocks.BONE_BLOCK), 20.0, 7.0),
            new Place("laternen", UrmeerBiomes.LANTERN_GARDENS, s -> s.is(DeepBlocks.LANTERN_KELP_PLANT.get()), 17.0, 6.0),
            new Place("kristall", UrmeerBiomes.CRYSTAL_CHASM, s -> s.is(DeepBlocks.DEEP_CRYSTAL.get()), 23.0, 9.0),
            new Place("graben", UrmeerBiomes.TRENCH, s -> s.is(SeaBlocks.HYDROTHERMAL_VENT.get()) || s.is(SeaBlocks.GLOW_ALGAE.get()), 16.0, 6.0),
            new Place("leuchttiefe", UrmeerBiomes.GLOW_DEPTHS, s -> s.is(SeaBlocks.GLOW_ALGAE.get()), 16.0, 4.0));

    /** Was die Kamera gerade ansieht. */
    private static final class Stage {
        volatile boolean ready;
        BlockPos spot = BlockPos.ZERO;
        Vec3 look = Vec3.ZERO;
        Vec3 eye = Vec3.ZERO;
        DeepFishEntity fish;
        LivingEntity prey;
    }

    private DeepSeaShowcase() {}

    private static ServerLevel sea(ServerLevel any) {
        return any.getServer().getLevel(UrmeerDimension.LEVEL);
    }

    private static void prepare(Deque<Step> steps, int distance) {
        steps.add(Step.command("gamerule spawn_mobs false"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(distance);
            minecraft.options.fov().set(70);
        }));
    }

    /** Sucht einen Ort, an dem dieses Biom den Grund bedeckt (mit Platz ringsum), und schickt den Spieler darüber. */
    private static void locate(Deque<Step> steps, Stage stage, ResourceKey<Biome> key, int nr) {
        steps.add(Step.server(any -> {
            stage.ready = false;
            ServerLevel level = sea(any);
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            var resolver = generator.getBiomeSource().createUncachedResolver(random);
            BlockPos at = null;
            int skip = nr;
            search:
            for (int r = 0; r < 6000; r += 48) {
                int count = Math.max(1, (int) (Mth.TWO_PI * r / 48));
                for (int i = 0; i < count; i++) {
                    double a = Mth.TWO_PI * i / count;
                    int x = (int) (Math.cos(a) * r);
                    int z = (int) (Math.sin(a) * r);
                    int h = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    if (h > -60 || !resolver.getNoiseBiome(x >> 2, h + 2 >> 2, z >> 2).is(key)) {
                        continue;
                    }
                    boolean wide = true;
                    for (int k = 0; k < 6 && wide; k++) {
                        int dx = x + (int) (Math.cos(k * 1.047) * 36);
                        int dz = z + (int) (Math.sin(k * 1.047) * 36);
                        int g = generator.getBaseHeight(dx, dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                        wide = Math.abs(g - h) < 26 && resolver.getNoiseBiome(dx >> 2, g + 2 >> 2, dz >> 2).is(key);
                    }
                    if (wide && skip-- == 0) {
                        at = new BlockPos(x, h, z);
                        break search;
                    }
                }
            }
            stage.spot = at == null ? BlockPos.ZERO : at;
            KingdomsAtWar.LOGGER.info("[Showcase] {} bei {}", key.identifier(), at);
            stage.ready = true;
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in kingdomsatwar:urmeer run tp @s %d %d %d",
                stage.spot.getX(), stage.spot.getY() + 20, stage.spot.getZ()))));
        steps.add(Step.until(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.level != null && minecraft.player != null && minecraft.level.dimension() == UrmeerDimension.LEVEL
                    && minecraft.player.distanceToSqr(stage.spot.getX(), stage.spot.getY() + 20, stage.spot.getZ()) < 9.0;
        }, 2400));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(4000));
        steps.add(Step.waitTicks(60));
    }

    private static boolean wet(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    /** Wo in der Nähe am meisten davon steht – und von wo man es frei sieht. */
    private static void frame(Deque<Step> steps, Stage stage, Place place) {
        steps.add(Step.server(any -> {
            stage.ready = false;
            ServerLevel level = sea(any);
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            int best = 0;
            Vec3 middle = Vec3.atCenterOf(stage.spot.above(4));
            for (int cx = -5; cx <= 5; cx++) {
                for (int cz = -5; cz <= 5; cz++) {
                    int n = 0;
                    double sx = 0.0;
                    double sy = 0.0;
                    double sz = 0.0;
                    for (int dx = 0; dx < 16; dx += 1) {
                        for (int dz = 0; dz < 16; dz += 1) {
                            int x = stage.spot.getX() + cx * 12 + dx;
                            int z = stage.spot.getZ() + cz * 12 + dz;
                            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) > 0 ? level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) + 24 : 0;
                            for (int y = top; y > top - 52; y -= 2) {
                                if (place.mark().test(level.getBlockState(at.set(x, y, z)))) {
                                    n++;
                                    sx += x;
                                    sy += y;
                                    sz += z;
                                }
                            }
                        }
                    }
                    if (n > best) {
                        best = n;
                        middle = new Vec3(sx / n + 0.5, sy / n + 0.5, sz / n + 0.5);
                    }
                }
            }
            double most = sight(level, stage, middle, place.far(), place.high());
            KingdomsAtWar.LOGGER.info("[Showcase] {}: {} Blöcke, Mitte {}, Sicht {}", place.name(), best, BlockPos.containing(middle), most);
            stage.ready = true;
        }));
        steps.add(Step.until(() -> stage.ready, 2400));
    }

    /** Von welcher Seite man {@code middle} am freiesten sieht. */
    private static double sight(ServerLevel level, Stage stage, Vec3 middle, double far, double high) {
        stage.look = middle;
        double most = -1000.0;
        for (int i = 0; i < 24; i++) {
            double a = Mth.TWO_PI * i / 24;
            Vec3 eye = middle.add(Math.cos(a) * far, high, Math.sin(a) * far);
            int free = 0;
            for (int k = 0; k <= 24; k++) {
                BlockPos p = BlockPos.containing(eye.lerp(middle, k / 28.0));
                free += wet(level, p) && level.getBlockState(p).getCollisionShape(level, p).isEmpty() ? 1 : k < 8 ? -6 : 0;
            }
            if (free > most) {
                most = free;
                stage.eye = eye;
            }
        }
        return most;
    }

    /** Ein großer Bau für sich, auf dem ebensten Fleck seines Bioms. */
    static void landmark(Deque<Step> steps, String name) {
        prepare(steps, 9);
        Stage stage = new Stage();
        ResourceKey<Biome> key = switch (name) {
            case "gerippe" -> UrmeerBiomes.BONE_FIELDS;
            case "raucher" -> UrmeerBiomes.VENT_FIELDS;
            default -> UrmeerBiomes.TRENCH;
        };
        int views = name.equals("bogen") ? 3 : 2;
        for (int view = 0; view < views; view++) {
            int nr = view;
            if (view == 0) {
                locate(steps, stage, key, 0);
            }
            steps.add(Step.server(any -> {
                stage.ready = false;
                ServerLevel level = sea(any);
                BlockPos at = stage.spot;
                int least = 99;
                for (int i = 0; i < 500; i++) {
                    double a = i * 2.39996 + nr * 1.3;
                    double r = Math.sqrt(i) * 2.2 + nr * 9.0;
                    int x = Mth.floor(stage.spot.getX() + Math.cos(a) * r);
                    int z = Mth.floor(stage.spot.getZ() + Math.sin(a) * r);
                    int low = 9999;
                    int top = -9999;
                    for (int dx = -14; dx <= 14; dx += 4) {
                        for (int dz = -14; dz <= 14; dz += 4) {
                            int h = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x + dx, z + dz);
                            low = Math.min(low, h);
                            top = Math.max(top, h);
                        }
                    }
                    if (top - low < least) {
                        least = top - low;
                        at = new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
                    }
                }
                var generator = level.getChunkSource().getGenerator();
                RandomSource random = RandomSource.create(31L + nr * 17L);
                boolean made = switch (name) {
                    case "gerippe" -> new WhaleFallFeature().place(level, generator, random, at);
                    case "raucher" -> new BlackSmokerFeature().place(level, generator, random, at);
                    default -> new SeaArchFeature(SeaBlocks.TIDE_STONE.base().get().defaultBlockState(), ModBlocks.ABYSSAL_STONE.base().get().defaultBlockState())
                            .place(level, generator, random, at);
                };
                double far = name.equals("raucher") ? 30.0 : 22.0;
                double most = sight(level, stage, Vec3.atCenterOf(at).add(0.0, name.equals("raucher") ? 11.0 : 3.5, 0.0), far, name.equals("gerippe") ? 9.0 : 4.0);
                KingdomsAtWar.LOGGER.info("[Showcase] {} bei {}: gebaut {}, Unebenheit {}, Sicht {}", name, at, made, least, most);
                stage.ready = true;
            }));
            steps.add(Step.until(() -> stage.ready, 2400));
            steps.add(Step.command("effect clear @s"));
            stand(steps, stage);
            steps.add(Step.waitTicks(140));
            steps.add(Step.screenshot("bau_" + name + view));
            steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("bau_" + name + view + "_hell"));
        }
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

    private static void stand(Deque<Step> steps, Stage stage) {
        steps.add(Step.once(minecraft -> {
            eye(stage.eye, stage.look);
            LocalPlayer p = minecraft.player;
            p.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(3000));
    }

    /** Jede Landschaft ganz unten: erst so dunkel, wie sie ist, dann mit Nachtsicht (damit man die Gestalt beurteilen kann). {@code only}: nur dieser Ort. */
    static void places(Deque<Step> steps, String only) {
        prepare(steps, 9);
        for (Place place : PLACES) {
            if (!only.isEmpty() && !place.name().equals(only)) {
                continue;
            }
            Stage stage = new Stage();
            locate(steps, stage, place.biome(), 0);
            frame(steps, stage, place);
            steps.add(Step.command("effect clear @s"));
            stand(steps, stage);
            steps.add(Step.waitTicks(160));                                                  // (die Augen gewöhnen sich an die Tiefe)
            steps.add(Step.screenshot("tiefsee_" + place.name()));
            steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("tiefsee_" + place.name() + "_hell"));
            steps.add(Step.command("effect clear @s"));
            steps.add(Step.waitTicks(20));
            steps.add(Step.record("film_" + place.name(), 90, f -> { }, f -> 2, t -> {
                Vec3 d = stage.eye.subtract(stage.look);
                double a = (t / 90.0 - 0.5) * 0.5;
                Vec3 turned = new Vec3(d.x * Math.cos(a) - d.z * Math.sin(a), d.y * (1.0 - t / 300.0), d.x * Math.sin(a) + d.z * Math.cos(a));
                eye(stage.look.add(turned.scale(1.0 - t / 420.0)), stage.look);
            }));
        }
    }

    private static <T extends Mob> T put(ServerLevel level, EntityType<T> type, Vec3 at, float yaw) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.yBodyRot = mob.yHeadRot = yaw;
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static Vec3 seen(Entity server, double t, Vec3 otherwise) {
        Entity e = server == null ? null : Minecraft.getInstance().level.getEntity(server.getId());
        return e == null ? otherwise : e.getPosition((float) (t - Math.floor(t))).add(0.0, e.getBbHeight() * 0.5, 0.0);
    }

    /** Ein Taucher vor dem Tiefenschlinger: Lauern, Warnung, Sprung, Festhalten – erst von der Seite, dann von vorn. */
    static void gulper(Deque<Step> steps) {
        prepare(steps, 7);
        Stage stage = new Stage();
        locate(steps, stage, UrmeerBiomes.LANTERN_GARDENS, 0);
        frame(steps, stage, PLACES.get(2));
        for (int view = 0; view < 2; view++) {
            boolean front = view == 1;
            steps.add(Step.server(any -> {
                ServerLevel level = sea(any);
                clear(level, stage);
                Vec3 c = open(level, stage);
                stage.look = c;
                stage.fish = put(level, DeepFish.GULPER.get(), c.add(0.0, 0.0, -9.5), 0.0f);
                stage.prey = diver(level, c.add(0.0, 0.3, 5.0));
                stage.fish.hunt(stage.prey);
            }));
            if (view == 0) {
                // (erst dorthin, damit der Blick von Anfang an stimmt und sich das Auge an die Tiefe gewöhnt)
                steps.add(Step.once(minecraft -> eye(stage.look.add(12.5, 2.0, -1.0), stage.look)));
            }
            steps.add(Step.waitTicks(4));
            steps.add(Step.record(front ? "film_maul" : "film_schlinger", 150, f -> { }, f -> 2, t -> {
                Vec3 fish = seen(stage.fish, t, stage.look);
                if (front) {
                    // aus den Augen des Tauchers
                    eye(stage.look.add(0.35, 1.1, 4.2), stage.look.add(0.0, 0.4, -9.0).lerp(fish, 0.85));
                } else {
                    eye(stage.look.add(12.5, 2.0, -1.0), stage.look.add(0.0, 0.2, -1.5).lerp(fish, 0.35));
                }
            }));
        }
    }

    /** Der Blitzaal umkreist den Taucher, lädt sich auf und schlägt zu. */
    static void eel(Deque<Step> steps) {
        prepare(steps, 7);
        Stage stage = new Stage();
        locate(steps, stage, UrmeerBiomes.CRYSTAL_CHASM, 0);
        frame(steps, stage, PLACES.get(3));
        steps.add(Step.server(any -> {
            ServerLevel level = sea(any);
            clear(level, stage);
            Vec3 c = open(level, stage);
            stage.look = c;
            stage.prey = diver(level, c);
            stage.fish = put(level, DeepFish.STORM_EEL.get(), c.add(5.0, 0.0, -3.0), 60.0f);
            stage.fish.hunt(stage.prey);
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.record("film_aal", 200, f -> { }, f -> 2, t -> {
            Vec3 fish = seen(stage.fish, t, stage.look);
            eye(stage.look.add(7.5, 2.0, 5.5), stage.look.lerp(fish, 0.3));
        }));
    }

    private static LivingEntity diver(ServerLevel level, Vec3 at) {
        LivingEntity diver = net.minecraft.world.entity.decoration.Mannequin.create(EntityTypes.MANNEQUIN, level);
        diver.snapTo(at.x, at.y, at.z, 200.0f, 0.0f);
        diver.setNoGravity(true);
        var health = diver.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(400.0);
            diver.setHealth(400.0f);
        }
        level.addFreshEntity(diver);
        return diver;
    }

    private static void clear(ServerLevel level, Stage stage) {
        for (Entity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(stage.look, stage.look).inflate(64.0), e -> e instanceof Mob || e.getType() == EntityTypes.MANNEQUIN)) {
            e.discard();
        }
    }

    /** Ein Stück freies Wasser in der Nähe: Die Bahn vom Fisch zum Taucher muss ganz frei sein, der Platz der Kamera daneben möglichst auch. */
    private static Vec3 open(ServerLevel level, Stage stage) {
        Vec3 best = stage.look.add(0.0, 8.0, 0.0);
        int most = -1;
        for (int i = 0; i < 700; i++) {
            double a = i * 2.39996;
            double r = Math.sqrt(i) * 2.4;
            int x = Mth.floor(stage.look.x + Math.cos(a) * r);
            int z = Mth.floor(stage.look.z + Math.sin(a) * r);
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) + 6;
            int free = 0;
            for (BlockPos p : BlockPos.betweenClosed(x - 3, y - 2, z - 16, x + 3, y + 4, z + 8)) {
                free += level.getBlockState(p).is(Blocks.WATER) ? 6 : 0;
            }
            for (BlockPos p : BlockPos.betweenClosed(x + 4, y - 1, z - 8, x + 14, y + 4, z + 7)) {
                free += level.getBlockState(p).is(Blocks.WATER) ? 1 : 0;
            }
            if (free > most) {
                most = free;
                best = new Vec3(x + 0.5, y + 0.5, z + 0.5);
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] freies Wasser bei {}: {} von {}", BlockPos.containing(best), most, 7 * 7 * 25 * 6 + 11 * 6 * 16);
        return best;
    }

    /** Wie hoch die Kamera ist: erst langsam, dann immer schneller, unten fängt sie sich. */
    private static double height(double k, double deep) {
        double s = Math.pow(k, 1.25);
        return Mth.lerp(s * s * (3.0 - 2.0 * s), UrmeerTerrain.SEA_LEVEL - 9.0, deep);
    }

    /** Ragt in diesem Umkreis etwas bis an die Kamera heran? */
    private static boolean near(ServerLevel level, double x, double y, double z, double room) {
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI / 4.0;
            double r = i == 8 ? 0.0 : room;
            if (level.getHeight(Heightmap.Types.OCEAN_FLOOR, Mth.floor(x + Math.cos(a) * r), Mth.floor(z + Math.sin(a) * r)) > y - 4.0) {
                return true;
            }
        }
        return false;
    }

    /** Über den Rand des Schelfs und an der Wand entlang hinab bis auf den Grund. */
    static void dive(Deque<Step> steps) {
        prepare(steps, 11);
        Stage stage = new Stage();
        double[] way = new double[2];
        int ticks = 230;
        double[][] path = new double[ticks * 2 + 2][];
        steps.add(Step.server(any -> {
            stage.ready = false;
            ServerLevel level = sea(any);
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            search:
            for (int r = 64; r < 4000; r += 40) {
                int count = (int) (Mth.TWO_PI * r / 40);
                for (int i = 0; i < count; i++) {
                    int x = (int) (Math.cos(Mth.TWO_PI * i / count) * r);
                    int z = (int) (Math.sin(Mth.TWO_PI * i / count) * r);
                    int top = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    if (top < 30 || top > 70) {
                        continue;
                    }
                    for (int k = 0; k < 8; k++) {
                        double a = k * Math.PI / 4.0;
                        int mid = generator.getBaseHeight(x + (int) (Math.cos(a) * 30), z + (int) (Math.sin(a) * 30), Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                        if (mid < -50 && generator.getBaseHeight(x + (int) (Math.cos(a) * 62), z + (int) (Math.sin(a) * 62), Heightmap.Types.OCEAN_FLOOR_WG, level, random) < -130) {
                            stage.spot = new BlockPos(x, top, z);
                            way[0] = Math.cos(a);
                            way[1] = Math.sin(a);
                            break search;
                        }
                    }
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Kante bei {}, hinab nach {} {}", stage.spot, way[0], way[1]);
            stage.ready = true;
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in kingdomsatwar:urmeer run tp @s %.1f %d %.1f",
                stage.spot.getX() + way[0] * 60.0, -60, stage.spot.getZ() + way[1] * 60.0))));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(5000));
        steps.add(Step.waitTicks(80));
        steps.add(Step.server(any -> {
            stage.ready = false;
            ServerLevel level = sea(any);
            int n = path.length;
            // wie tief es vor der Wand ist (bis ganz hinab, mit Abstand zum Grund)
            double deep = 0.0;
            for (int out = 60; out <= 150; out += 6) {
                deep = Math.min(deep, level.getHeight(Heightmap.Types.OCEAN_FLOOR, Mth.floor(stage.spot.getX() + way[0] * out + way[1] * 34.0), Mth.floor(stage.spot.getZ() + way[1] * out - way[0] * 34.0)) + 20.0);
            }
            double[] outs = new double[n];
            double[] least = new double[n];
            double out = -14.0;
            for (int i = 0; i < n; i++) {
                double k = i / (double) (n - 1);
                double y = height(k, deep);
                double side = 16.0 - 62.0 * k;
                double room = Mth.lerp(k, 5.0, 15.0);
                while (out < 170.0 && near(level, stage.spot.getX() + way[0] * out - way[1] * side, y, stage.spot.getZ() + way[1] * out + way[0] * side, room)) {
                    out += 0.5;
                }
                least[i] = outs[i] = out;
            }
            // (wo die Wand vorspringt, darf die Kamera nicht springen)
            for (int pass = 0; pass < 900; pass++) {
                for (int i = 1; i < n - 1; i++) {
                    outs[i] = Math.max(least[i], (outs[i - 1] + outs[i + 1]) * 0.5);
                }
            }
            for (int i = 0; i < n; i++) {
                double k = i / (double) (n - 1);
                double side = 16.0 - 62.0 * k;
                double x = stage.spot.getX() + way[0] * outs[i] - way[1] * side;
                double z = stage.spot.getZ() + way[1] * outs[i] + way[0] * side;
                double a = 24.0 * (1.0 - 0.5 * k);
                double c = -28.0;
                path[i] = new double[] {x, height(k, deep), z, x + way[0] * a - way[1] * c, height(k, deep) - 13.0 - 9.0 * Math.sin(Math.PI * k), z + way[1] * a + way[0] * c};
            }
            KingdomsAtWar.LOGGER.info("[Showcase] hinab bis {}, {} Blöcke hinaus", (int) deep, (int) outs[n - 1]);
            stage.ready = true;
        }));
        steps.add(Step.until(() -> stage.ready, 2400));
        steps.add(Step.record("film_hinab", ticks, f -> { }, f -> 2, t -> {
            double[] p = path[Math.clamp((int) Math.round(t * 2.0), 0, path.length - 1)];
            eye(new Vec3(p[0], p[1], p[2]), new Vec3(p[3], p[4], p[5]));
        }));
    }
}
