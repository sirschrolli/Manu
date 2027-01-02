package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.datafixers.util.Pair;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.abyss.AbyssBiomes;
import io.github.sirschrolli.kingdomsatwar.abyss.AbyssGate;
import io.github.sirschrolli.kingdomsatwar.client.ambience.BiomeAmbience;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.fae.FaeBiomes;
import io.github.sirschrolli.kingdomsatwar.fae.FaeGate;
import io.github.sirschrolli.kingdomsatwar.shadow.ShadowBiomes;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerBiomes;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidBiomes;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate;
import io.github.sirschrolli.kingdomsatwar.world.ShadowGate;
import io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Happening;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Landmark;
import io.github.sirschrolli.kingdomsatwar.world.ambience.PlantTone;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Voice;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Voices;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Die Hörreise durch die anderen Welten (seit 2.0, {@code klangwelten}): Nether, End, Schattenwelt, Leere, Feenreich, Abgrund, ein Dungeon und unter Wasser.
 * Läuft mit {@code TON=1} und nimmt auf, was das Spiel wirklich spielt; mit {@code klangwelten_nether+riff} nur diese Orte. Aufbau wie
 * {@link SoundscapeShowcase}.
 */
final class WorldSoundShowcase {
    /** Wo man steht. */
    private enum Spot {
        /** im Freien auf festem Boden */
        LAND,
        /** im Nether: irgendwo mit weiter Sicht */
        CAVERN,
        /** in einem Bauwerk aus diesem Stoff ({@link Stop#structure}) */
        BUILT,
        /** unter Wasser */
        WATER
    }

    /**
     * Ein Ort.
     *
     * @param calls     was sicher zu hören sein soll: eine {@link Voice}, ein {@link Happening} oder der Name eines Höhlenklangs; „gehen“: ein Stück laufen
     * @param structure dieses Bauwerk wird vorher hingestellt (leer: keins)
     * @param pause     Ticks je Eintrag
     */
    private record Stop(String name, ResourceKey<Level> world, ResourceKey<Biome> biome, Spot spot, String structure, int time, int pause, List<Object> calls) {}

    private static final List<Stop> STOPS = List.of(
            new Stop("nether", Level.NETHER, Biomes.NETHER_WASTES, Spot.CAVERN, "", 6000, 130, List.of("nether_scream", Happening.QUAKE)),
            new Stop("seelental", Level.NETHER, Biomes.SOUL_SAND_VALLEY, Spot.CAVERN, "", 6000, 70, List.of("soul_whisper", Voices.SOUL_WAIL, Voices.SOUL_WHISPER)),
            new Stop("festung", Level.NETHER, Biomes.NETHER_WASTES, Spot.BUILT, "minecraft:fortress", 6000, 75, List.of(Voices.CHAIN, Voices.HAMMER, "nether_scream")),
            new Stop("karmesin", Level.NETHER, Biomes.CRIMSON_FOREST, Spot.CAVERN, "", 6000, 90, List.of("piglin_grunt", Voices.GROT_CREAK)),
            new Stop("wirrwald", Level.NETHER, Biomes.WARPED_FOREST, Spot.CAVERN, "", 6000, 90, List.of("end_chatter", "end_blink")),
            new Stop("bastion", Level.NETHER, Biomes.CRIMSON_FOREST, Spot.BUILT, "minecraft:bastion_remnant", 6000, 90, List.of(Voices.PIGLIN_DRUM, Voices.PIGLIN_GRUNT)),
            new Stop("end", Level.END, Biomes.END_HIGHLANDS, Spot.LAND, "", 6000, 150, List.of(Happening.ENDERMEN, Happening.BOULDER)),
            new Stop("endstadt", Level.END, Biomes.END_HIGHLANDS, Spot.BUILT, "minecraft:end_city", 6000, 70, List.of(Voices.PURPUR_CHIME, Voices.SHULKER_CLACK, Voices.PURPUR_CHIME)),
            new Stop("schatten", ShadowGate.SHADOW_WORLD, ShadowBiomes.SHADOW_FOREST, Spot.LAND, "", 18000, 250, List.of(Happening.CALLING)),
            new Stop("verfolger", ShadowGate.SHADOW_WORLD, ShadowBiomes.PALE_WASTES, Spot.LAND, "", 18000, 60, List.of("gehen")),
            new Stop("riese", ShadowGate.SHADOW_WORLD, ShadowBiomes.PALE_WASTES, Spot.LAND, "", 18000, 330, List.of(Happening.GIANT)),
            new Stop("leere", VoidGate.THE_VOID, VoidBiomes.EXPANSE, Spot.LAND, "", 18000, 380, List.of(Happening.BREAK)),
            new Stop("feen_nacht", FaeGate.FAE_REALM, FaeBiomes.GLIMMERWOOD, Spot.LAND, "", 18000, 380, List.of(Happening.FAE_CHOIR)),
            new Stop("feen_blumen", FaeGate.FAE_REALM, FaeBiomes.FAE_MEADOWS, Spot.LAND, "", 6000, 130, List.of("gehen")),
            new Stop("abgrund", AbyssGate.THE_ABYSS, AbyssBiomes.THE_SEAM, Spot.LAND, "", 18000, 120, List.of(Voices.WORLD_TEAR, Voices.WHISPER)),
            new Stop("riff", Level.OVERWORLD, Biomes.WARM_OCEAN, Spot.WATER, "", 6000, 80, List.of(Voices.DOLPHIN_PASS, Voices.FISH_PASS, "gehen")),
            new Stop("tiefsee", Level.OVERWORLD, Biomes.DEEP_OCEAN, Spot.WATER, "", 6000, 130, List.of(Voices.WHALE_SONG, Happening.DEEP_GIANT, Voices.PRESSURE)),
            new Stop("eismeer", Level.OVERWORLD, Biomes.DEEP_FROZEN_OCEAN, Spot.WATER, "", 6000, 80, List.of(Voices.ICE_OVERHEAD, Voices.ICE_SONG_OVERHEAD, Voices.ICE_GROAN_OVERHEAD)),
            new Stop("fluss", Level.OVERWORLD, Biomes.RIVER, Spot.WATER, "", 6000, 80, List.of(Voices.PEBBLE_ROLL, "boot", "regen")),
            new Stop("ruine", Level.OVERWORLD, Biomes.LUKEWARM_OCEAN, Spot.WATER, "minecraft:ocean_ruin_warm", 6000, 170, List.of(Voices.SUNKEN_SONG)),
            new Stop("sumpfwasser", Level.OVERWORLD, Biomes.SWAMP, Spot.WATER, "", 13000, 80, List.of(Voices.MUD_BELOW, Voices.FROGS_OVERHEAD, Voices.GURGLE_BELOW)),
            new Stop("flut", Level.OVERWORLD, Biomes.PLAINS, Spot.WATER, "", 6000, 80, List.of(Voices.DRIPS_OVERHEAD, Voices.PRESSURE, Voices.DRIPS_OVERHEAD)),
            new Stop("urmeer", UrmeerDimension.LEVEL, UrmeerBiomes.TRENCH, Spot.WATER, "", 18000, 150, List.of(Voices.WHALE_SONG, Happening.DEEP_GIANT)));

    private WorldSoundShowcase() {}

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
        if (wanted.isEmpty() || wanted.contains("gruft")) {
            crypt(steps);
        }
        if (wanted.isEmpty() || wanted.contains("mc")) {
            vanilla(steps);
        }
        if (wanted.isEmpty() || wanted.contains("arena")) {
            BossArenaShowcase.listen(steps, io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.KING);
        }
        steps.add(Step.command("weather clear"));
        steps.add(Step.hud(true));
    }

    private static void visit(Deque<Step> steps, Stop stop) {
        double[] c = new double[4];
        BlockPos[] around = new BlockPos[1];
        String dim = stop.world().identifier().toString();
        boolean diving = stop.spot() == Spot.WATER;
        steps.add(Step.command("time set " + stop.time()));
        steps.add(Step.command("kaw jahreszeit sommer"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.server(any -> around[0] = region(any.getServer().getLevel(stop.world()), stop)));
        steps.add(Step.until(() -> around[0] != null, 2400));
        if (!stop.structure().isEmpty()) {
            // hinfliegen, damit die Gegend geladen ist, dann das Bauwerk hinstellen
            steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run tp @s %d %d %d", dim, around[0].getX(),
                    around[0].getY() + (stop.world() == Level.NETHER ? 0 : 40), around[0].getZ()))));
            steps.add(Step.waitForChunks(700));
            steps.add(Step.waitTicks(60));
            steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run place structure %s %d %d %d", dim, stop.structure(),
                    around[0].getX(), around[0].getY(), around[0].getZ()))));
            steps.add(Step.waitTicks(60));
        }
        steps.add(Step.server(any -> stand(any.getServer().getLevel(stop.world()), stop, around[0], c)));
        steps.add(Step.until(() -> c[3] != 0.0, 2400));
        if (stop.name().equals("verfolger")) {
            // ein ebener Weg nach Süden
            steps.add(Step.server(any -> {
                ServerLevel level = any.getServer().getLevel(stop.world());
                BlockPos feet = BlockPos.containing(c[0], c[1], c[2]);
                BlockState ground = level.getBlockState(feet.below());
                for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-2, -1, -1), feet.offset(2, 4, 44))) {
                    level.setBlock(pos, pos.getY() < feet.getY() ? ground : Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }));
        }
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f 0 -4", dim, c[0], c[1], c[2]))));
        if (stop.world() != Level.NETHER) {
            // im Nether macht Nachtsicht den Dunst grell
            steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        }
        if (diving) {
            steps.add(Step.command("effect give @s minecraft:water_breathing infinite 0 true"));
            steps.add(Step.once(minecraft -> minecraft.player.getAbilities().flying = true));
        }
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(120));
        SoundscapeShowcase.views(steps, "ton_" + stop.name());
        steps.add(Step.waitTicks(200));
        steps.add(SoundscapeShowcase.mark(stop.name(), true));
        steps.add(Step.waitTicks(50));
        for (Object call : stop.calls()) {
            if ("gehen".equals(call)) {
                walk(steps, stop, diving);
            } else if ("boot".equals(call)) {
                boat(steps, stop, c);
            } else if ("regen".equals(call)) {
                steps.add(Step.command("weather rain"));
                steps.add(Step.waitTicks(200));
            } else {
                steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Klang] {} ruft {}: {}", stop.name(), name(call), ring(call))));
                steps.add(Step.waitTicks(stop.pause()));
            }
        }
        steps.add(SoundscapeShowcase.turn(120));
        steps.add(SoundscapeShowcase.mark(stop.name(), false));
        steps.add(Step.command("effect clear @s"));
    }

    private static String name(Object call) {
        return call instanceof Voice voice ? voice.sound() : call.toString().toLowerCase(Locale.ROOT);
    }

    private static boolean ring(Object call) {
        if (call instanceof Voice voice) {
            return BiomeAmbience.call(voice);
        }
        if (call instanceof Happening what) {
            return BiomeAmbience.call(what);
        }
        for (CaveFlavor flavor : CaveFlavor.ALL) {
            for (CaveFlavor.Sound sound : flavor.own()) {
                if (sound.sound().equals(call)) {
                    return BiomeAmbience.call(sound);
                }
            }
        }
        return false;
    }

    /** Ein Stück laufen (oder schwimmen); in der Schattenwelt folgt danach etwas. */
    private static void walk(Deque<Step> steps, Stop stop, boolean diving) {
        steps.add(Step.once(minecraft -> {
            minecraft.player.setYRot(diving ? SoundscapeShowcase.widest(minecraft, 0) : 0.0f);
            minecraft.player.setXRot(diving ? -14.0f : 0.0f);
            if (!diving) {
                minecraft.player.getAbilities().flying = false;
                minecraft.player.onUpdateAbilities();
            }
        }));
        if (!diving) {
            steps.add(Step.command("gamemode adventure"));
            // über Stufen und Büsche hinweg, statt daran hängen zu bleiben
            steps.add(Step.command("attribute @s minecraft:step_height base set 1.6"));
        }
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.options.keyUp.setDown(true)));
        steps.add(Step.waitTicks(70));
        if (stop.name().equals("verfolger")) {
            steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Klang] verfolger: {}", BiomeAmbience.call(Happening.STALKER))));
        }
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(minecraft -> minecraft.options.keyUp.setDown(false)));
        steps.add(Step.waitTicks(stop.name().equals("verfolger") ? 130 : 30));
        steps.add(Step.command("gamemode creative"));
    }

    /** Ein Boot fährt über einen hinweg. */
    private static void boat(Deque<Step> steps, Stop stop, double[] c) {
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().getLevel(stop.world());
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(c[0]), (int) Math.floor(c[2]));
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), String.format(Locale.ROOT,
                    "summon minecraft:oak_boat %.2f %.2f %.2f {Tags:[\"klangboot\"]}", c[0] - 24.0, top + 0.1, c[2] + 2.0));
        }));
        // so schnell, wie man rudert
        for (int i = 0; i < 56; i++) {
            steps.add(Step.command("execute as @e[tag=klangboot] at @s run tp @s ~0.85 ~ ~"));
            steps.add(Step.waitTicks(1));
        }
        steps.add(Step.command("kill @e[tag=klangboot]"));
    }

    // =====================================================================================
    // Wohin?
    // =====================================================================================

    private static BlockPos region(ServerLevel level, Stop stop) {
        int from = stop.world() == Level.END ? 1400 : stop.name().equals("bastion") ? 900 : 0;
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(biome -> biome.is(stop.biome()), new BlockPos(from, 70, stop.name().equals("bastion") ? 900 : 0), 9000, 32, 64);
        KingdomsAtWar.LOGGER.info("[Klang] {} {}", stop.biome().identifier(), found == null ? "nicht gefunden" : found.getFirst().toShortString());
        return found == null ? new BlockPos(0, 70, 0) : found.getFirst();
    }

    private static void stand(ServerLevel level, Stop stop, BlockPos around, double[] c) {
        if (stop.name().equals("flut")) {
            // eine geflutete Höhle im Fels, oben ein wenig Luft
            BlockPos middle = new BlockPos(around.getX(), 24, around.getZ());
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.getChunk((middle.getX() >> 4) + dx, (middle.getZ() >> 4) + dz);
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-16, -10, -16), middle.offset(16, 10, 16))) {
                double way = Math.sqrt(pos.distSqr(middle));
                level.setBlock(pos, (way > 9.0 ? Blocks.STONE : pos.getY() > middle.getY() + 5 ? Blocks.CAVE_AIR : Blocks.WATER).defaultBlockState(), 2 | 16);
            }
            c[0] = middle.getX() + 0.5;
            c[1] = middle.getY() - 2.0;
            c[2] = middle.getZ() + 0.5;
            c[3] = 1.0;
            return;
        }
        BlockPos best = null;
        int most = -1;
        boolean wide = stop.spot() != Spot.BUILT;
        int reach = stop.structure().isEmpty() ? 50 : 60;
        for (int i = 0; i < 900; i++) {
            RandomSource random = RandomSource.create(i * 7919L + 5L);
            int x = around.getX() + random.nextInt(reach * 2) - reach;
            int z = around.getZ() + random.nextInt(reach * 2) - reach;
            level.getChunk(x >> 4, z >> 4);
            int score = -1;
            BlockPos at = null;
            switch (stop.spot()) {
                case LAND -> {
                    int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    at = new BlockPos(x, top, z);
                    if (top > level.getMinY() && level.getBiome(at).is(stop.biome()) && level.getFluidState(at.below()).isEmpty()
                            && !level.getBlockState(at.below()).is(net.minecraft.tags.BlockTags.LEAVES) && PlantTone.of(level.getBlockState(at.below())) == null) {
                        score = sight(level, at, 24) + plants(level, at) * (stop.name().equals("feen_blumen") ? 30 : 0);
                    }
                }
                case CAVERN, BUILT -> {
                    boolean end = stop.world() == Level.END;
                    int y = end ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - random.nextInt(24) : 34 + random.nextInt(66);
                    if (!wide) {
                        // im Bauwerk: von oben den ersten Boden aus seinem Stoff, über dem man stehen kann
                        y = end ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : 100;
                        for (int down = 0; down < 70 && y > level.getMinY() + 3 && (Landmark.of(level.getBlockState(new BlockPos(x, y - 1, z))) == null
                                || !level.getBlockState(new BlockPos(x, y, z)).isAir() || !level.getBlockState(new BlockPos(x, y + 1, z)).isAir()); down++) {
                            y--;
                        }
                    }
                    at = new BlockPos(x, y, z);
                    BlockState floor = level.getBlockState(at.below());
                    if (y > level.getMinY() + 2 && level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir() && floor.isSolid() && level.getFluidState(at.below()).isEmpty()) {
                        // im Bauwerk: auf seinem Boden, mit seinen Mauern ringsum
                        score = wide ? sight(level, at, 24) : Landmark.of(floor) == null ? 0 : built(level, at) * 20 + Math.min(160, sight(level, at, 14));
                    }
                }
                case WATER -> {
                    int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                    int bottom = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
                    int depth = top - bottom;
                    int y = stop.structure().isEmpty() ? stop.name().equals("tiefsee") || stop.name().equals("urmeer") ? bottom + 8 : bottom + (stop.name().equals("sumpfwasser") ? 0 : 2)
                            : bottom + 3;
                    at = new BlockPos(x, y, z);
                    boolean river = stop.name().equals("fluss");
                    if (depth >= (stop.name().equals("sumpfwasser") ? 2 : 4) && (!river || depth <= 11) && level.getBiome(at).is(stop.biome()) && level.getFluidState(at).is(FluidTags.WATER)
                            && level.getFluidState(at.above()).is(FluidTags.WATER)) {
                        score = river ? sight(level, at, 20) : depth * (stop.name().equals("riff") || !stop.structure().isEmpty() ? 1 : 6)
                                + marks(level, at, stop.structure().isEmpty() ? Landmark.REEF : Landmark.RUIN) * 12;
                    }
                }
            }
            if (score > most) {
                most = score;
                best = at;
            }
        }
        BlockPos at = best == null ? around : best;
        KingdomsAtWar.LOGGER.info("[Klang] {} steht bei {} ({} Punkte)", stop.name(), at.toShortString(), most);
        c[0] = at.getX() + 0.5;
        c[1] = at.getY() + 0.1;
        c[2] = at.getZ() + 0.5;
        c[3] = 1.0;
    }

    private static int sight(ServerLevel level, BlockPos at, int far) {
        int sum = 0;
        for (int k = 0; k < 16; k++) {
            sum += Math.min(far, SoundscapeShowcase.sight(level, Vec3.atCenterOf(at).add(0.0, 1.1, 0.0), k * 22.5f, far));
        }
        return sum;
    }

    /** Wie viel Gebautes gleich ringsum ist (Boden, Decke, Wände). */
    private static int built(ServerLevel level, BlockPos at) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-4, -1, -4), at.offset(4, 5, 4))) {
            count += Landmark.of(level.getBlockState(pos)) == null ? 0 : 1;
        }
        return Math.min(count, 130) / 10;
    }

    /** Korallen oder Mauern in der Nähe. */
    private static int marks(ServerLevel level, BlockPos at, Landmark wanted) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-7, -3, -7), at.offset(7, 4, 7))) {
            count += Landmark.of(level.getBlockState(pos)) == wanted ? 1 : 0;
        }
        return Math.min(count, 60);
    }

    /** Blumen und Pilze vor der Nase (Blick nach Süden, dorthin geht es). */
    private static int plants(ServerLevel level, BlockPos at) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, 0), at.offset(1, 1, 14))) {
            count += PlantTone.of(level.getBlockState(pos)) == null ? 0 : 1;
        }
        return count;
    }

    // =====================================================================================
    // Der Dungeon
    // =====================================================================================

    /** Eine Gruft: Der Wächter atmet hinter der Mauer, etwas kratzt an der Tür, weiter hinten stöhnt es. */
    private static void crypt(Deque<Step> steps) {
        double[] c = new double[4];
        String dim = DungeonTheme.CRYPT.level().identifier().toString();
        steps.add(Step.server(any -> {
            ServerLevel overworld = any.getServer().overworld();
            ServerLevel realm = DungeonWorlds.realm(any.getServer(), DungeonTheme.CRYPT);
            DungeonWorlds worlds = DungeonWorlds.of(any.getServer());
            DungeonWorlds.Dungeon dungeon = worlds.createAt(7, overworld.dimension(), new BlockPos(0, 80, 0), DungeonTheme.CRYPT, 4711L, DungeonBane.CAT_EYES);
            DungeonWorlds.build(realm, dungeon, 0);
            DungeonPlan plan = dungeon.plan();
            DungeonPlan.Room lair = plan.lair(0);
            DungeonPlan.Room best = null;
            double fit = 1000.0;
            for (DungeonPlan.Room room : plan.rooms(0)) {
                double way = lair == null ? 3.0 : Math.hypot((room.i0 + room.i1 - lair.i0 - lair.i1) / 2.0, (room.j0 + room.j1 - lair.j0 - lair.j1) / 2.0);
                if (room != lair && room.kind != DungeonPlan.Kind.TRAP && Math.abs(way - 2.2) < fit) {
                    fit = Math.abs(way - 2.2);
                    best = room;
                }
            }
            BlockPos corner = DungeonRealm.corner(7);
            c[0] = corner.getX() + best.i0 * DungeonRealm.CELL + 7.5;
            c[1] = DungeonRealm.floorY(0);
            c[2] = corner.getZ() + best.j0 * DungeonRealm.CELL + 7.5;
            c[3] = 1.0;
            KingdomsAtWar.LOGGER.info("[Klang] gruft: Raum {} ({}), {} Felder vom Wächter", best.id, best.kind, fit + 2.2);
        }));
        steps.add(Step.until(() -> c[3] != 0.0, 2400));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f 0 0", dim, c[0], c[1], c[2]))));
        steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(120));
        SoundscapeShowcase.views(steps, "ton_gruft");
        steps.add(Step.waitTicks(160));
        steps.add(SoundscapeShowcase.mark("gruft", true));
        for (String sound : List.of("door_scratch", "dungeon_moan", "door_snort", "chain")) {
            steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Klang] gruft ruft {}: {}", sound, ring(sound))));
            steps.add(Step.waitTicks(90));
        }
        steps.add(SoundscapeShowcase.turn(120));
        steps.add(SoundscapeShowcase.mark("gruft", false));
        steps.add(Step.command("effect clear @s"));
    }

    /**
     * Klänge von Minecraft, die in Stereo aufgenommen sind, zehn Blöcke rechts vom Spieler ({@code klangwelten_mc}): Jeder wird für sich aufgenommen, damit sich
     * messen lässt, ob er wirklich von rechts kommt.
     */
    private static void vanilla(Deque<Step> steps) {
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("execute in minecraft:overworld run tp @s 0 200 0 0 0"));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getAbilities().flying = true;
            minecraft.options.getSoundSourceOptionInstance(SoundSource.AMBIENT).set(0.0);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(500));
        steps.add(Step.waitTicks(80));
        for (String sound : List.of("entity.wither.spawn", "item.goat_horn.sound.3", "entity.ender_dragon.death", "block.end_portal.spawn", "music_disc.cat", "block.anvil.land")) {
            String name = "mc_" + sound.replace("entity.", "").replace("block.", "").replace("item.", "").replace('.', '_');
            steps.add(SoundscapeShowcase.mark(name, true));
            steps.add(Step.once(minecraft -> {
                Vec3 at = io.github.sirschrolli.kingdomsatwar.client.sound.Hearing.ear(minecraft).add(-10.0, 0.0, 0.0);
                minecraft.getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(net.minecraft.resources.Identifier.withDefaultNamespace(sound), SoundSource.RECORDS,
                        1.0f, 1.0f, RandomSource.create(3L), false, 0, net.minecraft.client.resources.sounds.SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false));
            }));
            steps.add(Step.waitTicks(80));
            steps.add(SoundscapeShowcase.mark(name, false));
            steps.add(Step.once(minecraft -> minecraft.getSoundManager().stop()));
            steps.add(Step.waitTicks(30));
        }
        steps.add(Step.once(minecraft -> minecraft.options.getSoundSourceOptionInstance(SoundSource.AMBIENT).set(1.0)));
    }

    /** Nichts rufen, nur lauschen ({@code klangweltruhe}): jede Welt eine Minute – so zeigt sich, was sich von selbst meldet und wie laut es ist. */
    static void quiet(Deque<Step> steps, String only) {
        List<String> wanted = only.isEmpty() ? List.of() : List.of(only.split("\\+"));
        List<Stop> stops = new ArrayList<>();
        for (Stop stop : STOPS) {
            if (wanted.isEmpty() ? !stop.name().equals("verfolger") && !stop.name().equals("feen_blumen") : wanted.contains(stop.name())) {
                stops.add(new Stop(stop.name(), stop.world(), stop.biome(), stop.spot(), stop.structure(), stop.time(), 1100, List.of("nichts")));
            }
        }
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("gamerule doMobSpawning false"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0)));
        stops.forEach(stop -> visit(steps, stop));
        steps.add(Step.hud(true));
    }
}
