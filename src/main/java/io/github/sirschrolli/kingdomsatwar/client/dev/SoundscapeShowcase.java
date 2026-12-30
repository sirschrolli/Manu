package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.datafixers.util.Pair;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.ambience.BiomeAmbience;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.sound.Echoes;
import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Voice;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Voices;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Die Hörreise (seit 2.0, {@code klangreise}): in echter Landschaft an viele Orte, je zu passender Stunde und Jahreszeit – und jedes Mal
 * aufnehmen, was das Spiel wirklich spielt. Läuft mit {@code TON=1} ({@code tools/werkstatt/java_cloud.sh}): Dann schreibt OpenAL alles in
 * {@code /tmp/spielton.wav}, und die Zeilen „[TON] NAME von/bis SEKUNDE“ sagen, wo im Band der Ausschnitt liegt. Mit
 * {@code klangreise_wald+hoehle} nur diese Orte.
 */
final class SoundscapeShowcase {
    private static final Path TAPE = Path.of("/tmp/spielton.wav");
    /** 44 100 Hz, zwei Ohren, 16 Bit. */
    private static final double BYTES_PER_SECOND = 44100.0 * 4.0;

    /** Ein Ort: Name, Biom, Jahreszeit, Uhrzeit, Regen, so lange aufnehmen (Ticks), Stimmen, die sicher dabei sein sollen. */
    private record Stop(String name, ResourceKey<Biome> biome, String season, int time, boolean rain, int ticks, List<Voice> voices) {}

    private static final List<Stop> STOPS = List.of(
            new Stop("wald", Biomes.FOREST, "fruehling", 23400, false, 320, List.of(Voices.BLACKBIRD, Voices.WOODPECKER, Voices.CHAFFINCH)),
            new Stop("blumenwald", Biomes.FLOWER_FOREST, "sommer", 3000, false, 280, List.of(Voices.BUMBLEBEE_PASS, Voices.BLACKCAP, Voices.BEE_PASS)),
            new Stop("ebene", Biomes.PLAINS, "sommer", 12600, false, 240, List.of(Voices.CRICKET, Voices.QUAIL.when(io.github.sirschrolli.kingdomsatwar.world.ambience.When.ALWAYS))),
            new Stop("sumpf", Biomes.SWAMP, "fruehling", 16000, false, 280, List.of(Voices.FROG, Voices.TOAD, Voices.OWL)),
            new Stop("dschungel", Biomes.JUNGLE, "sommer", 4000, false, 280, List.of(Voices.PARROTS, Voices.JUNGLE_BIRD, Voices.MONKEYS)),
            new Stop("strand", Biomes.BEACH, "sommer", 5000, false, 280, List.of(Voices.GULL, Voices.GULL_PASS)),
            new Stop("wueste", Biomes.DESERT, "sommer", 18000, false, 260, List.of(Voices.COYOTES)),
            new Stop("savanne", Biomes.SAVANNA, "sommer", 18000, false, 240, List.of(Voices.LION, Voices.HYENA)),
            new Stop("eis", Biomes.ICE_SPIKES, "winter", 6000, false, 260, List.of(Voices.ICE_SONG, Voices.ICE_GROAN)),
            new Stop("taiga", Biomes.TAIGA, "winter", 18000, false, 260, List.of(Voices.WOLVES, Voices.OWL)),
            new Stop("blassergarten", Biomes.PALE_GARDEN, "herbst", 18000, false, 240, List.of(Voices.CREAK)),
            new Stop("regenwald", Biomes.FOREST, "sommer", 6000, true, 220, List.of()));

    private SoundscapeShowcase() {}

    static void travel(Deque<Step> steps, String only) {
        List<String> wanted = only.isEmpty() ? List.of() : List.of(only.split("\\+"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("gamerule doMobSpawning false"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(1.0);
        }));
        for (Stop stop : STOPS) {
            if (wanted.isEmpty() || wanted.contains(stop.name())) {
                visit(steps, stop);
            }
        }
        if (wanted.isEmpty() || wanted.contains("haus")) {
            house(steps);
        }
        if (wanted.isEmpty() || wanted.contains("wasserfall")) {
            waterfall(steps);
        }
        if (wanted.isEmpty() || wanted.contains("echo")) {
            echo(steps);
        }
        if (wanted.isEmpty() || wanted.contains("hoehle_oben")) {
            cave(steps, "hoehle_oben", 34, Biomes.PLAINS, List.of("cave_drip", "cave_pebble", "bat_wings", "cave_wind"));
        }
        if (wanted.isEmpty() || wanted.contains("hoehle_unten")) {
            cave(steps, "hoehle_unten", -44, Biomes.PLAINS, List.of("cave_drip", "cave_knock", "cave_roar_far", "cave_whisper", "cave_collapse", "cave_breath"));
        }
        if (wanted.isEmpty() || wanted.contains("hoehle_schritte")) {
            cave(steps, "hoehle_schritte", -44, Biomes.PLAINS, List.of("cave_drip", "trail"));
        }
        if (wanted.isEmpty() || wanted.contains("hoehle_wueste")) {
            cave(steps, "hoehle_wueste", 30, Biomes.DESERT, List.of("cave_sand", "snake_rattle", "cave_sand"));
        }
        if (wanted.isEmpty() || wanted.contains("hoehle_eis")) {
            cave(steps, "hoehle_eis", 28, Biomes.SNOWY_PLAINS, List.of("cave_ice", "ice_sing", "cave_drip"));
        }
        if (wanted.isEmpty() || wanted.contains("hoehle_dschungel")) {
            cave(steps, "hoehle_dschungel", 30, Biomes.JUNGLE, List.of("cave_frog", "cave_trickle", "cave_cricket"));
        }
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("kaw jahreszeit fruehling"));
        steps.add(Step.hud(true));
    }

    /**
     * Nichts wird gerufen, nur gelauscht ({@code klangruhe}): derselbe Wald zu vier Tageszeiten, dann eine Höhle dicht unter der Oberfläche und eine
     * tief unten – so zeigt sich, wie oft sich wirklich etwas meldet.
     */
    static void quiet(Deque<Step> steps) {
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("gamerule doMobSpawning false"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(1.0);
        }));
        String[] names = {"ruhe_morgen", "ruhe_tag", "ruhe_abend", "ruhe_nacht"};
        int[] times = {23400, 6000, 12800, 18000};
        double[] c = new double[3];
        steps.add(Step.server(level -> find(level, Biomes.FOREST, c)));
        steps.add(Step.until(() -> c[1] != 0.0, 1200));
        steps.add(go(c, 0, 0.1, 0, 0));
        steps.add(Step.waitForChunks(600));
        for (int i = 0; i < names.length; i++) {
            steps.add(Step.command("time set " + times[i]));
            steps.add(Step.command("kaw jahreszeit " + (i == 3 ? "sommer" : "fruehling")));
            steps.add(Step.waitTicks(200));
            steps.add(mark(names[i], true));
            steps.add(Step.waitTicks(600));
            steps.add(mark(names[i], false));
        }
        cave(steps, "ruhe_hoehle_oben", 34, Biomes.PLAINS, List.of());
        cave(steps, "ruhe_hoehle_unten", -44, Biomes.PLAINS, List.of());
        steps.add(Step.hud(true));
    }

    /** Wie viele Sekunden schon auf dem Band sind. */
    private static double tape() {
        try {
            return Files.exists(TAPE) ? Math.max(0.0, (Files.size(TAPE) - 44) / BYTES_PER_SECOND) : 0.0;
        } catch (java.io.IOException e) {
            return 0.0;
        }
    }

    private static Step mark(String name, boolean start) {
        return Step.once(minecraft -> {
            KingdomsAtWar.LOGGER.info("[TON] {} {} {}", name, start ? "von" : "bis", String.format(Locale.ROOT, "%.2f", tape()));
            if (start) {
                io.github.sirschrolli.kingdomsatwar.client.sound.Trace.mark(name, tape());
            }
            KingdomsAtWar.LOGGER.info("[Klang] {}: {} | Echo {} | Raum {}", name, BiomeAmbience.report(), Echoes.walls(), io.github.sirschrolli.kingdomsatwar.client.sound.SpatialSound.room());
        });
    }

    /** Dreht den Kopf langsam einmal ganz herum: So hört man, dass alles seinen Ort behält. */
    private static Step turn(int ticks) {
        return (minecraft, tick) -> {
            if (minecraft.player != null) {
                minecraft.player.setYRot(minecraft.player.getYRot() + 360.0f / ticks);
            }
            return tick >= ticks;
        };
    }

    /** Die Regler und Schalter in „Musik & Geräusche“, ans Ende gescrollt ({@code klangregler}). */
    static void settings(Deque<Step> steps) {
        steps.add(Step.screen(minecraft -> new net.minecraft.client.gui.screens.options.SoundOptionsScreen(null, minecraft.options)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> {
            for (var child : minecraft.gui.screen().children()) {
                if (child instanceof net.minecraft.client.gui.components.OptionsList list) {
                    list.setScrollAmount(list.maxScrollAmount());
                }
            }
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("ton_regler"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }

    /** Drei Blicke zur Auswahl. */
    private static void views(Deque<Step> steps, String name) {
        for (int i = 0; i < 3; i++) {
            int view = i;
            steps.add(Step.once(minecraft -> {
                minecraft.player.setYRot(widest(minecraft, view));
                minecraft.player.setXRot(-5.0f);
            }));
            steps.add(Step.waitTicks(4));
            steps.add(Step.screenshot(name + "_" + i));
        }
    }

    /** Die Richtung mit der weitesten Sicht, dann die nächstbeste, die woandershin zeigt. */
    private static float widest(Minecraft minecraft, int rank) {
        List<Float> chosen = new ArrayList<>();
        for (int n = 0; n <= rank; n++) {
            float best = n * 120.0f + 30.0f;
            int most = -1;
            for (int k = 0; k < 24; k++) {
                float yaw = k * 15.0f;
                if (chosen.stream().anyMatch(old -> Math.abs(net.minecraft.util.Mth.wrapDegrees(old - yaw)) < 70.0f)) {
                    continue;
                }
                int open = 0;
                for (int side = -2; side <= 2; side++) {
                    open += Math.min(28, sight(minecraft.level, minecraft.player.getEyePosition(), yaw + side * 14.0f, 28)) * (3 - Math.abs(side));
                }
                if (open > most) {
                    most = open;
                    best = yaw;
                }
            }
            chosen.add(best);
        }
        return chosen.getLast();
    }

    private static void visit(Deque<Step> steps, Stop stop) {
        double[] c = new double[3];
        boolean dawn = stop.time() >= 23000;
        boolean dark = stop.time() >= 13000 && !dawn;
        steps.add(Step.command("time set " + (dawn ? 600 : stop.time())));
        steps.add(Step.command("kaw jahreszeit " + stop.season()));
        steps.add(Step.command(stop.rain() ? "weather rain" : "weather clear"));
        if (dark) {
            steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        }
        steps.add(Step.server(level -> find(level, stop.biome(), c)));
        steps.add(Step.until(() -> c[1] != 0.0, 1200));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 0 -4", c[0], c[1], c[2]))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(500));
        steps.add(Step.waitTicks(100));
        views(steps, "ton_" + stop.name());
        if (dark) {
            steps.add(Step.command("effect clear @s"));
        }
        if (dawn) {
            steps.add(Step.command("time set " + stop.time()));
            steps.add(Step.command("kaw jahreszeit " + stop.season()));
        }
        steps.add(Step.waitTicks(120));
        steps.add(mark(stop.name(), true));
        int pause = Math.max(20, (stop.ticks() - 40) / (stop.voices().size() + 1));
        for (Voice voice : stop.voices()) {
            steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Klang] {} ruft {}: {}", stop.name(), voice.sound(), BiomeAmbience.call(voice))));
            steps.add(Step.waitTicks(pause));
        }
        steps.add(turn(pause + 40));
        steps.add(mark(stop.name(), false));
    }

    /** Das Biom suchen und darin eine Stelle mit freiem Boden (keine Krone gleich über dem Kopf, kein Wasser). */
    /** Ein Tal, in dem ringsum Felswände stehen – weit genug weg, dass ein Ruf als Echo zurückkommt (gleiche Regel wie in {@link Echoes}). */
    private static void valley(ServerLevel level, double[] c) {
        RandomSource random = RandomSource.create(4711L);
        BlockPos best = null;
        int most = -1;
        for (ResourceKey<Biome> key : List.of(Biomes.JAGGED_PEAKS, Biomes.WINDSWEPT_HILLS, Biomes.ERODED_BADLANDS)) {
            Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(biome -> biome.is(key), new BlockPos(0, 90, 0), 6000, 32, 64);
            if (found == null) {
                continue;
            }
            int here = -1;
            for (int i = 0; i < 60; i++) {
                int x = found.getFirst().getX() + random.nextInt(150) - 75;
                int z = found.getFirst().getZ() + random.nextInt(150) - 75;
                level.getChunk(x >> 4, z >> 4);
                BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
                if (!level.getFluidState(at.below()).isEmpty() || level.getBlockState(at.below()).is(net.minecraft.tags.BlockTags.LEAVES)) {
                    continue;
                }
                int walls = 0;
                for (int k = 0; k < 16; k++) {
                    walls += cliff(level, Vec3.atCenterOf(at).add(0.0, 1.9, 0.0), k * 22.5f) ? 1 : 0;
                }
                here = Math.max(here, walls);
                if (walls > most) {
                    most = walls;
                    best = at;
                }
            }
            KingdomsAtWar.LOGGER.info("[Klang] Tal in {}: bis zu {} Wände", key.identifier().getPath(), here);
            if (most >= 9) {
                break;
            }
        }
        c[0] = (best == null ? 0 : best.getX()) + 0.5;
        c[2] = (best == null ? 0 : best.getZ()) + 0.5;
        c[1] = (best == null ? 120 : best.getY()) + 0.1;
    }

    private static boolean cliff(ServerLevel level, Vec3 eye, float yaw) {
        double dx = -Math.sin(Math.toRadians(yaw));
        double dz = Math.cos(Math.toRadians(yaw));
        int low = 0;
        for (int i = 1; i <= 84; i++) {
            BlockPos pos = BlockPos.containing(eye.x + dx * i, eye.y + 0.05 * i, eye.z + dz * i);
            level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
            BlockState state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty()) {
                var matter = io.github.sirschrolli.kingdomsatwar.world.ambience.Matter.of(state);
                boolean hard = switch (matter) {
                    case ROCK, MASONRY, ICE, EARTH, SAND -> true;
                    default -> false;
                };
                if (i < 22 || !hard) {
                    return false;
                }
                low = i;
                break;
            }
        }
        for (int i = 1; low > 0 && i <= low + 30; i++) {
            BlockPos pos = BlockPos.containing(eye.x + dx * i, eye.y + 0.24 * i, eye.z + dz * i);
            level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Eine gewachsene Höhle unter diesem Biom, möglichst weit, mit ein paar Fackeln für die Bilder; {@code false}: keine gefunden. */
    private static boolean cavern(ServerLevel level, ResourceKey<Biome> key, int from, int to, double[] c, List<BlockPos> torches) {
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(biome -> biome.is(key), new BlockPos(0, (from + to) / 2, 0), 6000, 32, 64);
        BlockPos start = found == null ? new BlockPos(0, 70, 0) : found.getFirst();
        RandomSource random = RandomSource.create(99L);
        BlockPos best = null;
        int most = 0;
        for (int i = 0; i < 9000; i++) {
            BlockPos at = new BlockPos(start.getX() + random.nextInt(110) - 55, from + random.nextInt(Math.max(1, to - from)), start.getZ() + random.nextInt(110) - 55);
            level.getChunk(at.getX() >> 4, at.getZ() >> 4);
            if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir() || !level.getBlockState(at.below()).isSolidRender()) {
                continue;
            }
            Vec3 eye = Vec3.atCenterOf(at).add(0.0, 1.1, 0.0);
            int sum = 0;
            for (int k = 0; k < 16; k++) {
                sum += sight(level, eye, k * 22.5f, 26);
            }
            // nicht gleich neben Lava, sonst hört man nur sie
            if (sum > most && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at) < 3 && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at) == 0) {
                most = sum;
                best = at;
            }
        }
        KingdomsAtWar.LOGGER.info("[Klang] Höhle unter {}: {} (Sicht {})", key.identifier().getPath(), best == null ? "keine" : best.toShortString(), most);
        if (best == null) {
            return false;
        }
        Vec3 eye = Vec3.atCenterOf(best).add(0.0, 1.1, 0.0);
        for (int i = 0; i < 900 && torches.size() < 9; i++) {
            BlockPos at = best.offset(random.nextInt(29) - 14, random.nextInt(9) - 5, random.nextInt(29) - 14);
            if (at.closerThan(best, 3.5) || !level.getBlockState(at).isAir() || !level.getBlockState(at.below()).isSolidRender() || torches.stream().anyMatch(o -> o.closerThan(at, 5.0))
                    || level.clip(new net.minecraft.world.level.ClipContext(eye, Vec3.atCenterOf(at), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()
                            != net.minecraft.world.phys.HitResult.Type.MISS) {
                continue;
            }
            level.setBlockAndUpdate(at, Blocks.TORCH.defaultBlockState());
            torches.add(at);
        }
        c[0] = best.getX() + 0.5;
        c[2] = best.getZ() + 0.5;
        c[1] = best.getY();
        return true;
    }

    /** Wie weit man in diese Richtung sieht, ehe Fels, Holz oder Laub kommt. */
    private static int sight(net.minecraft.world.level.Level level, Vec3 eye, float yaw, int most) {
        double dx = -Math.sin(Math.toRadians(yaw));
        double dz = Math.cos(Math.toRadians(yaw));
        for (int i = 1; i <= most; i++) {
            BlockPos pos = BlockPos.containing(eye.x + dx * i, eye.y, eye.z + dz * i);
            if (level instanceof ServerLevel) {
                level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
            }
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return i;
            }
        }
        return most;
    }

    private static void find(ServerLevel level, ResourceKey<Biome> key, double[] c) {
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(biome -> biome.is(key), new BlockPos(0, 70, 0), 9000, 32, 64);
        BlockPos start = found == null ? new BlockPos(0, 70, 0) : found.getFirst();
        KingdomsAtWar.LOGGER.info("[Klang] {} {}", key.identifier(), found == null ? "nicht gefunden" : start.toShortString());
        BlockPos best = null;
        int most = -1;
        for (int i = 0; i < 90; i++) {
            RandomSource random = RandomSource.create(i * 7919L);
            int x = start.getX() + random.nextInt(90) - 45;
            int z = start.getZ() + random.nextInt(90) - 45;
            level.getChunk(x >> 4, z >> 4);
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos at = new BlockPos(x, top, z);
            if (!level.getBiome(at).is(key) || !level.getFluidState(at.below()).isEmpty() || level.getBlockState(at.below()).is(net.minecraft.tags.BlockTags.LEAVES)) {
                continue;
            }
            // je mehr Laub ringsum, desto lieber (im Wald), sonst egal
            int leaves = 0;
            for (int k = 0; k < 40; k++) {
                int lx = x + random.nextInt(33) - 16;
                int lz = z + random.nextInt(33) - 16;
                level.getChunk(lx >> 4, lz >> 4);
                BlockPos crown = new BlockPos(lx, level.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz) - 1, lz);
                leaves += level.getBlockState(crown).is(net.minecraft.tags.BlockTags.LEAVES) ? 1 : level.getFluidState(crown).isEmpty() ? 0 : 1;
            }
            // und mit freier Sicht, sonst steckt man mitten im Laub
            int sight = 0;
            for (int k = 0; k < 16; k++) {
                sight += Math.min(24, sight(level, Vec3.atCenterOf(at).add(0.0, 1.1, 0.0), k * 22.5f, 24));
            }
            int score = leaves * 6 + sight;
            if (score > most) {
                most = score;
                best = at;
            }
        }
        if (best == null) {
            best = new BlockPos(start.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, start.getX(), start.getZ()), start.getZ());
        }
        c[0] = best.getX() + 0.5;
        c[2] = best.getZ() + 0.5;
        c[1] = best.getY() + 0.1;
    }

    // =====================================================================================
    // Gebaute Orte
    // =====================================================================================

    /** Ein Holzhaus im Regenwald: draußen im Regen, dann durch die offene Tür hinein, dann fällt die Tür zu. */
    private static void house(Deque<Step> steps) {
        double[] c = new double[3];
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("kaw jahreszeit sommer"));
        steps.add(Step.command("weather rain"));
        steps.add(Step.server(level -> {
            find(level, Biomes.FOREST, c);
            int x = (int) Math.floor(c[0]);
            int y = (int) Math.floor(c[1]);
            int z = (int) Math.floor(c[2]);
            Showcase.fill(level, new BlockPos(x - 7, y, z - 7), new BlockPos(x + 7, y + 10, z + 14), Blocks.AIR.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 7, y - 1, z - 7), new BlockPos(x + 7, y - 1, z + 14), Blocks.GRASS_BLOCK.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 4, y - 1, z - 4), new BlockPos(x + 4, y + 3, z + 4), Blocks.SPRUCE_PLANKS.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 3, y, z - 3), new BlockPos(x + 3, y + 3, z + 3), Blocks.AIR.defaultBlockState());
            for (int side = 0; side < 4; side++) {
                Showcase.fill(level, new BlockPos(x + (side < 2 ? -4 : 4), y - 1, z + (side % 2 == 0 ? -4 : 4)), new BlockPos(x + (side < 2 ? -4 : 4), y + 3, z + (side % 2 == 0 ? -4 : 4)),
                        Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            }
            // Fenster zu beiden Seiten der Tür und an den Längsseiten
            for (int[] at : new int[][] {{-2, 4}, {2, 4}, {-4, 0}, {4, 0}, {-4, 1}, {4, 1}}) {
                level.setBlockAndUpdate(new BlockPos(x + at[0], y + 1, z + at[1]), Blocks.GLASS.defaultBlockState());
            }
            // ein Satteldach
            for (int i = 0; i <= 5; i++) {
                for (int dz = -5; dz <= 5; dz++) {
                    for (int side = -1; side <= 1; side += 2) {
                        level.setBlockAndUpdate(new BlockPos(x + side * (5 - i), y + 3 + i, z + dz), i == 5 ? Blocks.DARK_OAK_SLAB.defaultBlockState()
                                : Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING,
                                        side < 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST));
                    }
                }
                if (i < 4) {
                    for (int end = -4; end <= 4; end += 8) {
                        Showcase.fill(level, new BlockPos(x - 3 + i, y + 4 + i, z + end), new BlockPos(x + 3 - i, y + 4 + i, z + end), Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                }
            }
            Showcase.fill(level, new BlockPos(x, y - 1, z + 5), new BlockPos(x, y - 1, z + 13), Blocks.DIRT_PATH.defaultBlockState());
            door(level, new BlockPos(x, y, z + 4), true);
            Showcase.fill(level, new BlockPos(x - 3, y + 4, z - 3), new BlockPos(x + 3, y + 4, z + 3), Blocks.SPRUCE_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x - 1, y + 2, z + 5), Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING,
                    net.minecraft.core.Direction.SOUTH));
            level.setBlockAndUpdate(new BlockPos(x, y + 3, z), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
            level.setBlockAndUpdate(new BlockPos(x - 3, y, z - 3), Blocks.BOOKSHELF.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x - 3, y + 1, z - 3), Blocks.BOOKSHELF.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x + 3, y, z - 3), Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x + 2, y, z - 3), Blocks.CRAFTING_TABLE.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 1, y, z - 1), new BlockPos(x + 1, y, z + 1), Blocks.CARPET.red().defaultBlockState());
        }));
        steps.add(Step.until(() -> c[1] != 0.0, 1200));
        steps.add(go(c, 0, 0, 7.5, 180));
        steps.add(Step.waitForChunks(500));
        steps.add(Step.waitTicks(60));
        steps.add(go(c, 3.5, 0, 12.5, 160));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("ton_haus_draussen"));
        steps.add(go(c, 2.2, 0, 2.2, 135));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("ton_haus_drinnen"));
        steps.add(go(c, 0, 0, 7.5, 180));
        steps.add(Step.waitTicks(120));
        steps.add(mark("haus", true));
        steps.add(Step.waitTicks(100));
        for (int i = 0; i <= 30; i++) {
            steps.add(go(c, 0, 0, 7.5 - i * 0.27, 180));
            steps.add(Step.waitTicks(2));
        }
        steps.add(Step.waitTicks(20));
        steps.add(turn(100));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Klang] haus offen: {}", BiomeAmbience.report())));
        steps.add(Step.server(level -> door(level, new BlockPos((int) Math.floor(c[0]), (int) Math.floor(c[1]), (int) Math.floor(c[2]) + 4), false)));
        steps.add(Step.waitTicks(130));
        steps.add(mark("haus", false));
        steps.add(Step.command("weather clear"));
    }

    private static void door(ServerLevel level, BlockPos at, boolean open) {
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, open);
        level.setBlock(at, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2 | 16);
        level.setBlock(at.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
    }

    private static Step go(double[] c, double dx, double dy, double dz, float yaw) {
        return Step.once(minecraft -> minecraft.player.connection.sendCommand(
                String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %s 0", c[0] + dx, c[1] + dy, c[2] + dz, yaw)));
    }

    /** Ein Wasserfall: von weit weg heran, dann im Kreis. */
    private static void waterfall(Deque<Step> steps) {
        double[] c = new double[3];
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("kaw jahreszeit sommer"));
        steps.add(Step.server(level -> {
            find(level, Biomes.PLAINS, c);
            int x = (int) Math.floor(c[0]);
            int y = (int) Math.floor(c[1]);
            int z = (int) Math.floor(c[2]);
            Showcase.fill(level, new BlockPos(x - 4, y - 1, z - 26), new BlockPos(x + 4, y + 14, z - 22), Blocks.STONE.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 6, y - 1, z - 21), new BlockPos(x + 6, y + 14, z + 4), Blocks.AIR.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 6, y - 1, z - 21), new BlockPos(x + 6, y - 1, z + 4), Blocks.GRASS_BLOCK.defaultBlockState());
            for (int i = -2; i <= 2; i++) {
                level.setBlockAndUpdate(new BlockPos(x + i, y + 14, z - 22), Blocks.WATER.defaultBlockState());
            }
        }));
        steps.add(Step.until(() -> c[1] != 0.0, 1200));
        steps.add(go(c, 0, 0, 3.0, 180));
        steps.add(Step.waitForChunks(500));
        steps.add(Step.waitTicks(240));
        steps.add(mark("wasserfall", true));
        for (int i = 0; i <= 60; i++) {
            steps.add(go(c, 0, 0.2, 3.0 - i * 0.3, 180));
            steps.add(Step.waitTicks(2));
        }
        steps.add(Step.screenshot("ton_wasserfall"));
        steps.add(turn(110));
        steps.add(mark("wasserfall", false));
    }

    /** Ein Talkessel aus Fels: Ein Drache brüllt, ein Wolf heult – und die Wände antworten. */
    private static void echo(Deque<Step> steps) {
        double[] c = new double[3];
        steps.add(Step.command("time set 9000"));
        steps.add(Step.command("kaw jahreszeit herbst"));
        steps.add(Step.server(level -> valley(level, c)));
        steps.add(Step.until(() -> c[1] != 0.0, 6000));
        steps.add(go(c, 0, 0.1, 0, 180));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(200));
        views(steps, "ton_echo");
        steps.add(mark("echo", true));
        for (String sound : List.of("ambient.spot.dragon_far", "ambient.spot.wolf_howl", "ambient.spot.thunder_far")) {
            steps.add(Step.once(minecraft -> {
                Vec3 at = Hearing.ear(minecraft).add(12.0, 2.0, 8.0);
                io.github.sirschrolli.kingdomsatwar.client.sound.Trace.sound(sound.replace("ambient.", ""), at, 1.0f, 0.0f);
                minecraft.getSoundManager().play(new SimpleSoundInstance(KingdomsAtWar.id(sound), SoundSource.HOSTILE, 1.0f, 1.0f, RandomSource.create(3L), false, 0,
                        SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false));
            }));
            steps.add(Step.waitTicks(110));
        }
        steps.add(mark("echo", false));
    }

    /** Eine Höhle in gewachsenem Fels unter dieser Gegend: ein Gang mit Nebengängen und einer Halle, ein See darin. */
    private static void cave(Deque<Step> steps, String name, int y, ResourceKey<Biome> biome, List<String> sounds) {
        double[] c = new double[3];
        List<BlockPos> torches = new ArrayList<>();
        boolean[] grown = new boolean[1];
        steps.add(Step.command("time set 6000"));
        steps.add(Step.server(level -> {
            if (!sounds.contains("trail") && cavern(level, biome, y - 14, y + 12, c, torches)) {
                grown[0] = true;
                return;
            }
            find(level, biome, c);
            int x = (int) Math.floor(c[0]);
            int z = (int) Math.floor(c[2]);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    level.getChunk((x >> 4) + dx, (z >> 4) + dz);
                }
            }
            BlockState rock = (y < 0 ? Blocks.DEEPSLATE : biome == Biomes.DESERT ? Blocks.SANDSTONE : Blocks.STONE).defaultBlockState();
            Showcase.fill(level, new BlockPos(x - 36, y - 6, z - 36), new BlockPos(x + 36, y + 13, z + 36), rock);
            RandomSource random = RandomSource.create(17L);
            // die Halle und drei Gänge, die sich winden
            ball(level, new Vec3(x, y + 1.5, z), 4.6);
            for (int way = 0; way < 3; way++) {
                Vec3 at = new Vec3(x, y + 1.5, z);
                double angle = way * Math.PI * 2.0 / 3.0 + 0.4;
                for (int i = 0; i < 20; i++) {
                    angle += (random.nextDouble() - 0.5) * 0.9;
                    at = at.add(Math.cos(angle) * 1.6, (random.nextDouble() - 0.5) * 0.7, Math.sin(angle) * 1.6);
                    ball(level, at, 1.8 + random.nextDouble() * 0.8);
                }
            }
            if (sounds.contains("trail")) {
                // ein gerader Stollen, lang genug für den Weg mit den Schritten im Rücken
                Showcase.fill(level, new BlockPos(x + 1, y - 2, z - 1), new BlockPos(x + 33, y - 2, z + 1), rock);
                Showcase.fill(level, new BlockPos(x + 1, y - 1, z - 1), new BlockPos(x + 33, y + 1, z + 1), Blocks.AIR.defaultBlockState());
            }
            Showcase.fill(level, new BlockPos(x - 2, y - 4, z + 1), new BlockPos(x + 1, y - 4, z + 3), rock);
            Showcase.fill(level, new BlockPos(x - 2, y - 3, z + 1), new BlockPos(x + 1, y - 3, z + 3), Blocks.WATER.defaultBlockState());
            c[1] = y - 1.0;
        }));
        steps.add(Step.until(() -> c[1] == y - 1.0 || grown[0], 6000));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(
                String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 90 0", c[0], c[1], c[2] - (grown[0] ? 0.0 : 1.0)))));
        steps.add(Step.once(minecraft -> {
            if (!grown[0]) {
                minecraft.player.connection.sendCommand("effect give @s minecraft:night_vision infinite 0 true");
            }
        }));
        steps.add(Step.waitForChunks(500));
        steps.add(Step.waitTicks(60));
        views(steps, "ton_" + name);
        // im Dunkeln weiter: Licht nimmt der Höhle ihren Schrecken
        steps.add(Step.server(level -> torches.forEach(at -> level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()))));
        steps.add(Step.waitTicks(200));
        steps.add(mark(name, true));
        if (sounds.isEmpty()) {
            steps.add(Step.waitTicks(1200));
        }
        for (String sound : sounds) {
            steps.add(Step.once(minecraft -> {
                List<CaveFlavor.Sound> all = new ArrayList<>(CaveFlavor.EVERYWHERE);
                CaveFlavor.ALL.forEach(flavor -> all.addAll(flavor.own()));
                all.stream().filter(s -> s.sound().equals(sound)).findFirst()
                        .ifPresent(s -> KingdomsAtWar.LOGGER.info("[Klang] {} ruft {}: {}", name, sound, BiomeAmbience.call(s)));
            }));
            steps.add(Step.waitTicks(sounds.size() > 5 ? 75 : 90));
        }
        if (sounds.contains("trail")) {
            // ein Stück gehen, dann folgt jemand
            steps.add(go(c, 2, 0, 0, -90));
            steps.add(Step.command("gamemode adventure"));
            steps.add(Step.waitTicks(20));
            steps.add(Step.once(minecraft -> {
                minecraft.player.setYRot(-90.0f);
                minecraft.player.setXRot(0.0f);
                minecraft.options.keyUp.setDown(true);
            }));
            steps.add(Step.waitTicks(60));
            steps.add(Step.once(minecraft -> {
                CaveFlavor.EVERYWHERE.stream().filter(s -> s.sound().equals("trail")).findFirst()
                        .ifPresent(s -> KingdomsAtWar.LOGGER.info("[Klang] {} Schritte hinter dir: {} (gegangen bis {})", name, BiomeAmbience.call(s), minecraft.player.position()));
            }));
            steps.add(Step.waitTicks(30));
            // stehen bleiben: Die Schritte kommen noch ein Stück näher, dann ist Ruhe
            steps.add(Step.once(minecraft -> minecraft.options.keyUp.setDown(false)));
            steps.add(Step.waitTicks(50));
            steps.add(Step.once(minecraft -> minecraft.options.keyUp.setDown(false)));
            steps.add(Step.command("gamemode creative"));
        }
        steps.add(Step.waitTicks(40));
        steps.add(mark(name, false));
        steps.add(Step.command("effect clear @s"));
    }

    private static void ball(ServerLevel level, Vec3 at, double radius) {
        int r = (int) Math.ceil(radius);
        BlockPos middle = BlockPos.containing(at);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (Vec3.atCenterOf(pos).distanceToSqr(at) <= radius * radius) {
                level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), 2 | 16);
            }
        }
    }
}
