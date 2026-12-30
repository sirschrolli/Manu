package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfiles;
import io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Chorus;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Habitat;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Happening;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Landmark;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Landmarks;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Matter;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Moment;
import io.github.sirschrolli.kingdomsatwar.world.ambience.PlantTone;
import io.github.sirschrolli.kingdomsatwar.world.ambience.RainAhead;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Realm;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Surroundings;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Voice;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Voices;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Waters;
import io.github.sirschrolli.kingdomsatwar.world.ambience.When;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Klanglandschaft (seit 2.0): Wege des Schalls, Plätze der Tiere, wer wann singt, Höhlen, Wasserfälle und Regenflächen. */
final class SoundscapeGameTests {
    /** 9 × 6 × 9 Blöcke. */
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    /** 14 × 32 × 14 Blöcke. */
    private static final Identifier MEADOW = KingdomsAtWar.id("test_village");
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DOORS =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_doors", () -> SoundscapeGameTests::doors);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CORNERS =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_corners", () -> SoundscapeGameTests::corners);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HABITATS =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_habitats", () -> SoundscapeGameTests::habitats);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOMENTS =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_moments", () -> SoundscapeGameTests::moments);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAVES =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_caves", () -> SoundscapeGameTests::caves);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LAND =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_land", () -> SoundscapeGameTests::land);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHORUS =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_chorus", () -> SoundscapeGameTests::chorus);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORLDS =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_worlds", () -> SoundscapeGameTests::worlds);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARKS =
            ModGameTests.TEST_FUNCTIONS.register("soundscape_marks", () -> SoundscapeGameTests::marks);

    private SoundscapeGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(DOORS, CORNERS, HABITATS, MOMENTS, CAVES, LAND, CHORUS, WORLDS, MARKS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.getKey(), new TestData<>(environment, Level.OVERWORLD,
                    test == HABITATS || test == LAND || test == DOORS || test == MARKS ? MEADOW : ARENA, 80, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Jede Welt hat ihre seltenen Ereignisse, jedes Gewässer und jeder Ort seinen Klang; im Dungeon ist jede Ebene unheimlicher als die darüber. */
    private static void worlds(GameTestHelper helper) {
        helper.assertTrue(Realm.of(Level.OVERWORLD) == Realm.OVERWORLD && Realm.of(Level.NETHER) == Realm.NETHER && Realm.of(Level.END) == Realm.END
                && Realm.of(io.github.sirschrolli.kingdomsatwar.world.ShadowGate.SHADOW_WORLD) == Realm.SHADOW
                && Realm.of(io.github.sirschrolli.kingdomsatwar.fae.FaeGate.FAE_REALM) == Realm.FAE
                && Realm.of(io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension.LEVEL) == Realm.SEA
                && Realm.of(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme.CRYPT.level()) == Realm.DUNGEON
                && Realm.of(io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.KING.level()) == Realm.ARENA, "Eine Welt wird falsch erkannt");
        for (Happening what : Happening.values()) {
            helper.assertTrue(java.util.Arrays.stream(Realm.values()).anyMatch(realm -> realm.happenings().containsKey(what)), "Geschieht nirgends: " + what);
            for (String sound : what.sounds()) {
                helper.assertTrue(AmbientSounds.has("ambient.spot." + sound), "Klang fehlt: " + sound + " für " + what);
            }
        }
        helper.assertTrue(Realm.FAE.happenings().keySet().stream().noneMatch(Happening::eerie), "Das Feenreich ist unheimlich");
        helper.assertTrue(Realm.ARENA.happenings().isEmpty() && Realm.ARENA.scare(60.0, 70.0, 0) == 0.0f, "In der Arena spukt es");
        float last = 0.0f;
        for (int floor = 0; floor < 5; floor++) {
            float scare = Realm.DUNGEON.scare(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm.floorY(floor) + 1.6, 230.0, 0);
            helper.assertTrue(scare > last, "Ebene " + (floor + 1) + " ist nicht unheimlicher als die darüber: " + scare + " / " + last);
            last = scare;
        }
        // Gewässer: jedes klingt anders, und nur mit Klängen, die es gibt
        java.util.Set<Object> different = new java.util.HashSet<>();
        for (Waters water : Waters.values()) {
            check(helper, AmbienceProfiles.under(water), "Gewässer " + water, 1);
            helper.assertTrue(different.add(AmbienceProfiles.under(water)), "Zwei Gewässer klingen gleich: " + water);
        }
        check(helper, AmbienceProfiles.gloom(), "Tiefe", 1);
        for (Landmark mark : Landmark.values()) {
            check(helper, AmbienceProfiles.place(mark), "Ort " + mark, mark.sunken() ? 0 : 1);
        }
        helper.assertTrue(Waters.gloom(3.0f) == 0.0f && Waters.gloom(20.0f) > 0.3f && Waters.gloom(40.0f) == 1.0f, "In der Tiefe wird es nicht unheimlicher");
        // die Blumen sind gestimmt, und jede behält ihren Ton
        for (int i = 0; i < 40; i++) {
            BlockPos pos = new BlockPos(i * 3, 64, i * 7);
            float tone = PlantTone.pitch(pos);
            helper.assertTrue(tone >= 0.5f && tone <= 2.0f && tone == PlantTone.pitch(pos), "Ein Ton außerhalb dessen, was Minecraft spielen kann: " + tone);
            double half = Math.log(tone) / Math.log(2.0) * 12.0;
            helper.assertTrue(Math.abs(half - Math.round(half)) < 0.001, "Verstimmt: " + half);
        }
        helper.assertTrue(PlantTone.of(Blocks.POPPY.defaultBlockState()) == PlantTone.FLOWER && PlantTone.of(Blocks.RED_MUSHROOM.defaultBlockState()) == PlantTone.MUSHROOM
                && PlantTone.of(Blocks.STONE.defaultBlockState()) == null, "Pflanzen falsch erkannt");
        helper.succeed();
    }

    private static void check(GameTestHelper helper, AmbienceProfile profile, String what, int beds) {
        helper.assertTrue(profile != null && profile.beds().size() >= beds && !profile.spots().isEmpty(), what + " ist stumm");
        for (AmbienceProfile.Bed bed : profile.beds()) {
            helper.assertTrue(AmbientSounds.LOOPS.contains(bed.sound()), what + ": Schleife fehlt: " + bed.sound());
        }
        for (AmbienceProfile.Spot spot : profile.spots()) {
            helper.assertTrue(AmbientSounds.SPOTS.contains(spot.sound()), what + ": Stimme fehlt: " + spot.sound());
        }
    }

    /** Festung, Endstadt, Riff und Ruine werden erkannt, und ihr Klang kommt von dort; unter Wasser weiß man, wie tief man ist; hinter der Tür scharrt es hinter der Tür. */
    private static void marks(GameTestHelper helper) {
        Level level = helper.getLevel();
        RandomSource random = RandomSource.create(21L);
        Vec3 ear = new Vec3(6.5, 2.5, 6.5);
        box(helper, Blocks.NETHER_BRICKS, 2);
        Landmarks marks = new Landmarks();
        look(marks, level, helper.absoluteVec(ear), false, random);
        helper.assertTrue(marks.strength(Landmark.FORTRESS) > 0.4f && marks.strength(Landmark.END_CITY) == 0.0f, "Festung nicht erkannt: " + marks.strength(Landmark.FORTRESS));
        Vec3 wall = marks.spot(Landmark.FORTRESS, helper.absoluteVec(ear), false, random);
        helper.assertTrue(wall != null && level.getBlockState(BlockPos.containing(wall)).is(Blocks.NETHER_BRICKS), "Der Klang kommt nicht von der Mauer: " + wall);
        box(helper, Blocks.PURPUR_BLOCK, 2);
        look(marks, level, helper.absoluteVec(ear), false, random);
        helper.assertTrue(marks.strength(Landmark.END_CITY) > 0.4f && marks.strength(Landmark.FORTRESS) < 0.1f, "Endstadt nicht erkannt: " + marks.strength(Landmark.END_CITY) + " / "
                + marks.strength(Landmark.FORTRESS));
        // die Gänge: Es geht nach allen Seiten bis zur Wand
        AirField room = flood(helper, ear);
        helper.assertTrue(room.reaches().size() == 4 && room.reaches().stream().allMatch(r -> r.path() > 2.0f && r.path() < 9.0f), "Wie weit es geht: " + room.reaches());
        helper.assertTrue(room.behindDoor(20, random) == null, "Eine Tür, wo keine ist");
        // eine geschlossene Tür in einer Zwischenwand: dahinter ist ein Platz
        for (int x = 3; x <= 9; x++) {
            for (int y = 1; y <= 4; y++) {
                helper.setBlock(new BlockPos(x, y, 8), Blocks.PURPUR_BLOCK);
            }
        }
        var leaf = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.SOUTH);
        level.setBlock(helper.absolutePos(new BlockPos(6, 1, 8)), leaf, 2 | 16);
        level.setBlock(helper.absolutePos(new BlockPos(6, 2, 8)), leaf.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
        Vec3 behind = flood(helper, ear).behindDoor(20, random);
        helper.assertTrue(behind != null && behind.z >= helper.absoluteVec(new Vec3(0, 0, 8.0)).z - 0.01, "Hinter der Tür ist kein Platz: " + behind);
        // ein Becken mit Korallen auf der einen und Prismarin auf der anderen Seite
        for (int x = 0; x <= 13; x++) {
            for (int z = 0; z <= 13; z++) {
                for (int y = 1; y <= 9; y++) {
                    boolean edge = x == 0 || x == 13 || z == 0 || z == 13 || y == 1;
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (edge ? Blocks.STONE : Blocks.WATER).defaultBlockState(), 2 | 16);
                }
            }
        }
        for (int z = 2; z <= 11; z++) {
            for (int y = 2; y <= 6; y++) {
                level.setBlock(helper.absolutePos(new BlockPos(1, y, z)), Blocks.TUBE_CORAL_BLOCK.defaultBlockState(), 2 | 16);
                level.setBlock(helper.absolutePos(new BlockPos(12, y, z)), Blocks.PRISMARINE.defaultBlockState(), 2 | 16);
            }
        }
        Vec3 diver = helper.absoluteVec(new Vec3(7.0, 4.5, 7.0));
        helper.assertTrue(Waters.depth(level, BlockPos.containing(diver)) == 6, "Tiefe falsch gemessen: " + Waters.depth(level, BlockPos.containing(diver)));
        helper.assertTrue(Waters.of(level, BlockPos.containing(diver)) != Waters.CAVE, "Ein offenes Becken gilt als Höhle");
        marks.reset();
        look(marks, level, diver, true, random);
        helper.assertTrue(marks.strength(Landmark.REEF) > 0.1f && marks.strength(Landmark.RUIN) > 0.3f, "Riff und Ruine nicht erkannt: " + marks.strength(Landmark.REEF) + " / "
                + marks.strength(Landmark.RUIN));
        Vec3 reef = marks.spot(Landmark.REEF, diver, true, random);
        Vec3 ruin = marks.spot(Landmark.RUIN, diver, false, random);
        helper.assertTrue(reef != null && reef.x < diver.x - 4.0 && ruin != null && ruin.x > diver.x + 4.0, "Riff links, Ruine rechts: " + reef + " / " + ruin);
        helper.assertTrue(Landmark.of(Blocks.DEAD_TUBE_CORAL_BLOCK.defaultBlockState()) == null, "Tote Korallen knistern");
        // mit Steindecke darüber ist es eine geflutete Höhle, mit Eisdecke nicht
        for (int x = 0; x <= 13; x++) {
            for (int z = 0; z <= 13; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 10, z)), Blocks.STONE.defaultBlockState(), 2 | 16);
            }
        }
        helper.assertTrue(Waters.of(level, BlockPos.containing(diver)) == Waters.CAVE, "Unter Fels gilt es nicht als geflutete Höhle");
        for (int x = 0; x <= 13; x++) {
            for (int z = 0; z <= 13; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 10, z)), Blocks.ICE.defaultBlockState(), 2 | 16);
            }
        }
        helper.assertTrue(Waters.of(level, BlockPos.containing(diver)) != Waters.CAVE, "Eine Eisdecke gilt als Höhle");
        Vec3 top = Habitat.SURFACE.find(level, diver, 1, 4, random);
        helper.assertTrue(top != null && Math.abs(top.y - helper.absoluteVec(new Vec3(0, 10.1, 0)).y) < 0.05, "Das Eis liegt nicht über einem: " + top);
        // aufräumen: Das Wasser soll nicht in den nächsten Test laufen
        for (int x = 0; x <= 13; x++) {
            for (int z = 0; z <= 13; z++) {
                for (int y = 10; y >= 1; y--) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
        }
        helper.succeed();
    }

    private static void look(Landmarks marks, Level level, Vec3 ear, boolean sunken, RandomSource random) {
        for (int i = 0; i < 260; i++) {
            marks.look(level, ear, sunken, random);
        }
    }

    /** Einer im Chor der Rechnung unten. */
    private static final class One {
        private final Voice voice;
        private int left;
        private int wait;
        private int sounding;

        private One(Voice voice, int left) {
            this.voice = voice;
            this.left = left;
        }
    }

    /** Was man in sechs Minuten hört: Laute je Minute, die längste Stille (Sekunden), wie viele Arten, Anteil der häufigsten, die meisten zugleich. */
    private record Minutes(float calls, float silence, int kinds, float most, String often, int crowd) {}

    /** Dieselbe Auswahl wie im Spiel ({@code Singers}), nur ohne Orte: Jeder findet einen Platz. */
    private static Minutes listen(AmbienceProfile profile, Moment moment, RandomSource random) {
        Chorus chorus = new Chorus();
        List<One> active = new ArrayList<>();
        Map<String, Integer> heard = new HashMap<>();
        int ticks = 6 * 1200;
        int next = 0;
        int quiet = 0;
        int longest = 0;
        int calls = 0;
        int crowd = 0;
        for (int tick = 0; tick < ticks; tick++) {
            boolean sound = false;
            List<One> more = new ArrayList<>();
            for (Iterator<One> it = active.iterator(); it.hasNext();) {
                One one = it.next();
                if (one.sounding > 0) {
                    one.sounding--;
                    sound = true;
                    chorus.heard(tick);
                    continue;
                }
                if (one.left <= 0) {
                    it.remove();
                    chorus.ends(one.voice);
                    continue;
                }
                if (--one.wait > 0) {
                    continue;
                }
                one.left--;
                one.sounding = 36;
                one.wait = Math.round((one.voice.pause() + random.nextFloat() * (one.voice.rest() - one.voice.pause())) * 20.0f);
                calls++;
                heard.merge(one.voice.sound(), 1, Integer::sum);
                if (random.nextFloat() < one.voice.answer() * 0.12f && chorus.room(one.voice)) {
                    One second = new One(one.voice, 1 + random.nextInt(Math.max(1, one.voice.max() - 1)));
                    second.wait = 20 + random.nextInt(30);
                    more.add(second);
                    chorus.begins(one.voice, tick);
                }
            }
            active.addAll(more);
            quiet = sound ? 0 : quiet + 1;
            longest = Math.max(longest, quiet);
            crowd = Math.max(crowd, active.size());
            if (tick < next) {
                continue;
            }
            for (AmbienceProfile.Spot spot : profile.spots()) {
                Voice voice = spot.voice();
                if (random.nextFloat() >= spot.perMinute() / 1200.0f * voice.when().weight(moment) * chorus.eager(voice, tick)) {
                    continue;
                }
                if (voice.speed() > 0.0f) {
                    chorus.passes(voice, tick);
                    calls++;
                    heard.merge(voice.sound(), 1, Integer::sum);
                    quiet = 0;
                } else {
                    active.add(new One(voice, voice.min() + random.nextInt(voice.max() - voice.min() + 1)));
                    chorus.begins(voice, tick);
                }
                next = tick + 6 + random.nextInt(14);
                break;
            }
        }
        String often = heard.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("-");
        return new Minutes(calls / 6.0f, longest / 20.0f, heard.size(), calls == 0 ? 0.0f : heard.getOrDefault(often, 0) / (float) calls, often, crowd);
    }

    /**
     * In jeder Landschaft meldet sich zu jeder Zeit etwas, es wechselt sich ab, und nie schreien alle durcheinander: Die Auswahl läuft für jedes Biom
     * sechs Minuten lang (morgens, tags, abends, nachts, im Frühling, Sommer und Winter). In den Höhlenbiomen und Dungeons kommen die Höhlenklänge
     * dazu ({@code CaveAmbience}), dort darf es hier still sein.
     */
    private static void chorus(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        AmbienceProfiles.all().forEach((key, profile) -> {
            if (profile.spots().isEmpty()) {
                return;
            }
            // jede Landschaft mit eigenem Zufall: Die Reihenfolge der Tafel ist bei jedem Start eine andere
            RandomSource random = RandomSource.create(2026L + key.identifier().toString().hashCode());
            boolean sun = biomes.get(key).map(holder -> holder.is(net.minecraft.tags.BiomeTags.IS_OVERWORLD)).orElse(false);
            boolean seasonal = sun && biomes.get(key).map(holder -> io.github.sirschrolli.kingdomsatwar.season.Seasons.seasonal(holder.value())).orElse(false);
            boolean under = List.of(net.minecraft.world.level.biome.Biomes.DEEP_DARK, net.minecraft.world.level.biome.Biomes.LUSH_CAVES, net.minecraft.world.level.biome.Biomes.DRIPSTONE_CAVES,
                    net.minecraft.world.level.biome.Biomes.SULFUR_CAVES).contains(key)
                    || java.util.Arrays.stream(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme.values()).anyMatch(theme -> theme.biome().equals(key));
            StringBuilder line = new StringBuilder();
            for (Season season : seasonal ? List.of(Season.SPRING, Season.SUMMER, Season.WINTER) : List.of(Season.SPRING)) {
                for (int hour : sun ? new int[] {0, 6000, 12700, 18000} : new int[] {-1}) {
                    Minutes result = listen(profile, hour < 0 ? Moment.TIMELESS : Moment.of(hour, season, seasonal, 0.0f, 0.0f), random);
                    line.append(String.format(java.util.Locale.ROOT, " %s%d:%.0f/%.0f/%d/%s/%.0f/%d", seasonal ? season.name().substring(0, 2) : "", hour / 1000, result.calls(),
                            result.silence(), result.kinds(), result.often().replace("bird_", ""), result.most() * 100.0f, result.crowd()));
                    String where = key.identifier().getPath() + " " + season + " " + hour + ": " + result;
                    if (!under && (result.calls() < 1.5f || result.silence() > 90.0f)) {
                        wrong.add("zu still: " + where);
                    }
                    if (result.crowd() > Chorus.MOST || result.calls() > 60.0f) {
                        wrong.add("zu viel: " + where);
                    }
                    if (result.kinds() >= 5 && result.most() > 0.75f) {
                        wrong.add("eintönig: " + where);
                    }
                }
            }
            // je Tageszeit: Laute je Minute / längste Stille (Sekunden) / Arten / die häufigste / ihr Anteil (%) / höchstens zugleich
            KingdomsAtWar.LOGGER.info("MESSUNG Chor {}{}", key.identifier().getPath(), line);
        });
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " Landschaften klingen nicht ausgewogen: " + wrong.subList(0, Math.min(12, wrong.size())));
        helper.succeed();
    }

    /** Ein hohler Kasten von 9 × 6 × 9 Blöcken, um {@code in} Blöcke eingerückt (an den Seiten des Testplatzes stehen Barrieren). */
    private static void box(GameTestHelper helper, Block wall, int in) {
        for (int x = 0; x <= 8; x++) {
            for (int y = 0; y <= 5; y++) {
                for (int z = 0; z <= 8; z++) {
                    boolean edge = x == 0 || x == 8 || z == 0 || z == 8 || y == 0 || y == 5;
                    helper.setBlock(new BlockPos(x + in, y, z + in), edge ? wall : Blocks.AIR);
                }
            }
        }
    }

    private static AirField flood(GameTestHelper helper, Vec3 ear) {
        AirField field = new AirField();
        field.start(helper.getLevel(), helper.absoluteVec(ear));
        field.advance(helper.getLevel(), AirField.LIMIT);
        helper.assertTrue(field.finished(), "Die Flut wird nicht fertig: " + field.size());
        return field;
    }

    /** Drinnen kommt der Wind durch die Tür – nicht durch die Wand; durch ein Fenster nur dumpf; ist alles zu, gar nicht. */
    private static void doors(GameTestHelper helper) {
        Vec3 ear = new Vec3(6.5, 2.5, 6.5);
        box(helper, Blocks.STONE_BRICKS, 2);
        AirField shut = flood(helper, ear);
        helper.assertTrue(!shut.outdoors() && shut.openings().isEmpty() && shut.exposure() == 0.0f, "Durch geschlossene Wände kommt etwas: " + shut.openings());
        helper.assertTrue(shut.natural() == 0.0f, "Ein gemauerter Raum gilt als Höhle: " + shut.natural());
        // ein Fenster nach Westen
        helper.setBlock(new BlockPos(2, 2, 6), Blocks.GLASS);
        AirField window = flood(helper, ear);
        helper.assertTrue(window.openings().size() == 1 && window.openings().getFirst().dull() > 0.4f, "Das Fenster: " + window.openings());
        helper.assertTrue(window.openings().getFirst().seen().x < helper.absoluteVec(new Vec3(4.0, 0, 0)).x, "Das Fenster liegt nicht im Westen: " + window.openings());
        // eine offene Tür nach Osten: lauter und klarer als das Fenster
        helper.setBlock(new BlockPos(10, 1, 6), Blocks.AIR);
        helper.setBlock(new BlockPos(10, 2, 6), Blocks.AIR);
        AirField door = flood(helper, ear);
        helper.assertTrue(door.openings().size() == 2, "Tür und Fenster erwartet: " + door.openings());
        AirField.Opening first = door.openings().getFirst();
        helper.assertTrue(first.dull() < 0.1f && first.seen().x > helper.absoluteVec(new Vec3(8.5, 0, 0)).x && first.gain() > window.openings().getFirst().gain(),
                "Die Tür ist nicht die beste Öffnung: " + door.openings());
        helper.assertTrue(door.exposure() > window.exposure() && door.exposure() < 0.9f, "Draußen kommt an: " + window.exposure() + " / " + door.exposure());
        // ein Vordach macht die Tür nicht breiter
        for (int z = 3; z <= 9; z++) {
            helper.setBlock(new BlockPos(11, 4, z), Blocks.OAK_PLANKS);
        }
        AirField porch = flood(helper, ear);
        helper.assertTrue(porch.openings().getFirst().width() <= 2, "Unter dem Vordach ist die Tür breiter: " + porch.openings());
        // geschlossen: nur noch ein dumpfer Rest
        var leaf = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.EAST);
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(10, 1, 6)), leaf, 2 | 16);
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(10, 2, 6)), leaf.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
        AirField closed = flood(helper, ear);
        helper.assertTrue(closed.exposure() < porch.exposure() * 0.6f && closed.openings().stream().allMatch(o -> o.dull() > 0.4f),
                "Durch die geschlossene Tür kommt zu viel: " + closed.exposure() + " statt " + porch.exposure() + ": " + closed.openings());
        // ohne Dach ist man draußen
        for (int x = 3; x <= 9; x++) {
            for (int z = 3; z <= 9; z++) {
                helper.setBlock(new BlockPos(x, 5, z), Blocks.AIR);
            }
        }
        helper.assertTrue(flood(helper, ear).outdoors(), "Ohne Dach gilt es als drinnen");
        helper.succeed();
    }

    /** Hinter einer Wand mit einem Durchgang kommt der Klang aus dem Durchgang, und der Weg dorthin zählt. */
    private static void corners(GameTestHelper helper) {
        box(helper, Blocks.STONE, 0);
        for (int y = 1; y <= 4; y++) {
            for (int z = 1; z <= 7; z++) {
                helper.setBlock(new BlockPos(4, y, z), Blocks.STONE);
            }
        }
        helper.setBlock(new BlockPos(4, 1, 7), Blocks.AIR);
        helper.setBlock(new BlockPos(4, 2, 7), Blocks.AIR);
        Vec3 ear = new Vec3(2.5, 2.5, 1.5);
        AirField field = flood(helper, ear);
        Vec3 source = helper.absoluteVec(new Vec3(6.5, 1.5, 1.5));
        AirField.Route route = field.route(helper.getLevel(), source);
        helper.assertTrue(route != null, "Kein Weg durch den Durchgang");
        double straight = source.distanceTo(helper.absoluteVec(ear));
        helper.assertTrue(route.path() > straight * 1.8 && route.path() < straight * 4.5, "Der Weg ist " + route.path() + " Blöcke lang, geradeaus wären es " + straight);
        Vec3 seen = route.seen().subtract(helper.absoluteVec(Vec3.ZERO));
        helper.assertTrue(seen.z > 4.5, "Der Klang kommt nicht vom Durchgang her: " + seen);
        // was man sieht, kommt geradewegs
        AirField.Route direct = field.route(helper.getLevel(), helper.absoluteVec(new Vec3(2.5, 1.5, 6.5)));
        helper.assertTrue(direct != null && direct.dull() < 0.05f && direct.path() < 6.5f, "Bei freier Sicht: " + direct);
        // gewachsener Stein: eine Höhle; versteckte Plätze liegen hinter der Wand
        helper.assertTrue(field.natural() > 0.9f, "Fels gilt nicht als gewachsen: " + field.natural());
        RandomSource random = RandomSource.create(4L);
        int hidden = 0;
        for (int i = 0; i < 20; i++) {
            Vec3 at = field.somewhere(helper.getLevel(), 5, 18, true, random);
            if (at != null) {
                hidden++;
                helper.assertTrue(at.x > helper.absoluteVec(new Vec3(4.0, 0, 0)).x, "Ein versteckter Platz vor der Wand: " + at);
            }
        }
        helper.assertTrue(hidden > 8, "Zu wenige versteckte Plätze: " + hidden);
        Vec3 drop = field.underCeiling(helper.getLevel(), 1, 8, random);
        helper.assertTrue(drop != null && Math.abs(drop.y - helper.absoluteVec(new Vec3(0, 1.1, 0)).y) < 0.05, "Der Tropfen fällt nicht auf den Boden: " + drop);
        helper.succeed();
    }

    /** Der Platz ist klein und die Suche zufällig: ein paar Versuche. */
    private static Vec3 somewhere(Habitat home, Level level, Vec3 ear, RandomSource random) {
        Vec3 at = null;
        for (int i = 0; i < 25 && at == null; i++) {
            at = home.find(level, ear, 1, 6, random);
        }
        return at;
    }

    /** Die Amsel sitzt im Baum, der Frosch am Ufer, die Biene an der Blume – und ohne Baum keine Amsel. */
    private static void habitats(GameTestHelper helper) {
        for (int x = 0; x <= 13; x++) {
            for (int z = 0; z <= 13; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
                for (int y = 2; y <= 8; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        Level level = helper.getLevel();
        Vec3 ear = helper.absoluteVec(new Vec3(7.0, 3.6, 7.0));
        RandomSource random = RandomSource.create(11L);
        helper.assertTrue(Habitat.TREE.find(level, ear, 1, 6, random) == null, "Ein Vogel im Baum, wo keiner steht");
        helper.assertTrue(Habitat.WATER.find(level, ear, 1, 6, random) == null && Habitat.SHORE.find(level, ear, 1, 6, random) == null, "Ein Ufer ohne Wasser");
        helper.assertTrue(Habitat.GRASS.find(level, ear, 1, 6, random) != null, "Auf der Wiese kein Platz für eine Grille");
        // ein Baum, ein Teich, eine Blume
        for (int y = 2; y <= 6; y++) {
            helper.setBlock(new BlockPos(4, y, 4), Blocks.OAK_LOG);
        }
        for (int x = 2; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, 7, z), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
            }
        }
        for (int x = 9; x <= 12; x++) {
            for (int z = 9; z <= 12; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
            }
        }
        helper.setBlock(new BlockPos(10, 2, 4), Blocks.POPPY);
        helper.setBlock(new BlockPos(11, 2, 4), Blocks.POPPY);
        helper.setBlock(new BlockPos(10, 2, 5), Blocks.POPPY);
        for (int i = 0; i < 8; i++) {
            Vec3 tree = somewhere(Habitat.TREE, level, ear, random);
            helper.assertTrue(tree != null && level.getBlockState(BlockPos.containing(tree.x, helper.absoluteVec(new Vec3(0, 7.5, 0)).y, tree.z)).is(BlockTags.LEAVES),
                    "Der Vogel sitzt nicht im Baum: " + tree);
            Vec3 trunk = somewhere(Habitat.TRUNK, level, ear, random);
            helper.assertTrue(trunk != null && level.getBlockState(BlockPos.containing(trunk)).is(BlockTags.LOGS), "Der Specht sitzt nicht am Stamm: " + trunk);
            Vec3 water = somewhere(Habitat.WATER, level, ear, random);
            helper.assertTrue(water != null && level.getFluidState(BlockPos.containing(water)).is(FluidTags.WATER), "Der Fisch springt an Land: " + water);
            Vec3 shore = somewhere(Habitat.SHORE, level, ear, random);
            helper.assertTrue(shore != null && !level.getFluidState(BlockPos.containing(shore).below()).is(FluidTags.WATER), "Der Frosch sitzt nicht am Ufer: " + shore);
            Vec3 flower = Habitat.FLOWER.find(level, ear, 1, 6, random);
            helper.assertTrue(flower == null || level.getBlockState(BlockPos.containing(flower)).is(BlockTags.FLOWERS), "Die Biene fliegt nicht zur Blume: " + flower);
        }
        helper.succeed();
    }

    /** Morgens das Konzert, im Winter Stille, vor dem Regen wird es ruhig – und Frösche mögen ihn. */
    private static void moments(GameTestHelper helper) {
        for (long clock = 0; clock < 24000; clock += 250) {
            Moment m = Moment.of(clock, Season.SPRING, true, 0.0f, 0.0f);
            float sum = m.night() + m.dawn() + m.day() + m.dusk();
            helper.assertTrue(Math.abs(sum - 1.0f) < 0.001f && m.night() >= 0.0f && m.day() >= 0.0f, "Um " + clock + " ergibt der Tag " + sum + ": " + m);
        }
        Moment dawn = Moment.of(23600, Season.SPRING, true, 0.0f, 0.0f);
        Moment noon = Moment.of(6000, Season.SPRING, true, 0.0f, 0.0f);
        Moment evening = Moment.of(12800, Season.SUMMER, true, 0.0f, 0.0f);
        Moment night = Moment.of(18000, Season.SPRING, true, 0.0f, 0.0f);
        helper.assertTrue(dawn.dawn() > 0.9f && noon.day() > 0.99f && evening.dusk() > 0.9f && night.night() > 0.99f, "Tageszeiten: " + dawn + noon + evening + night);
        helper.assertTrue(When.SONG.weight(dawn) > When.SONG.weight(noon) * 2.5f && When.SONG.weight(night) == 0.0f, "Kein Vogelkonzert am Morgen");
        helper.assertTrue(When.OWLS.weight(night) > 0.5f && When.OWLS.weight(noon) == 0.0f, "Eulen rufen am Mittag");
        helper.assertTrue(When.CRICKETS.weight(evening) > 1.0f && When.CRICKETS.weight(noon) < 0.1f, "Grillen zirpen nicht am Abend");
        Moment winter = Moment.of(6000, Season.WINTER, true, 0.0f, 0.0f);
        Moment jungle = Moment.of(6000, Season.WINTER, false, 0.0f, 0.0f);
        helper.assertTrue(When.SONG.weight(winter) == 0.0f && When.RESIDENT.weight(winter) > 0.2f && When.SONG.weight(jungle) > 0.5f, "Der Winter ist nicht still");
        helper.assertTrue(When.PASSAGE.weight(Moment.of(6000, Season.AUTUMN, true, 0.0f, 0.0f)) > 1.0f && When.PASSAGE.weight(winter) == 0.0f, "Gänse ziehen im Winter");
        Moment before = Moment.of(6000, Season.SPRING, true, 0.0f, 1.0f);
        Moment pouring = Moment.of(18000, Season.SPRING, true, 1.0f, 0.0f);
        helper.assertTrue(When.SONG.weight(before) < When.SONG.weight(noon) * 0.1f, "Vor dem Regen singen die Vögel weiter");
        helper.assertTrue(When.FROGS.weight(pouring) > When.FROGS.weight(night), "Der Regen macht die Frösche nicht munter");
        helper.assertTrue(RainAhead.ahead(false, 0, 500) == 500 && RainAhead.ahead(false, 0, RainAhead.NOTICE + 1) == -1 && RainAhead.ahead(false, 200, 500) == -1
                && RainAhead.ahead(true, 0, 500) == -1, "Der Regen wird falsch angesagt");
        // jede Stimme gibt es, und jede ist vernünftig eingestellt
        for (var entry : Voices.all().entrySet()) {
            Voice voice = entry.getValue();
            helper.assertTrue(AmbientSounds.has("ambient.spot." + voice.sound()) || AmbientSounds.has("ambient.loop." + voice.sound()), "Stimme ohne Klang: " + entry.getKey());
            helper.assertTrue(voice.near() < voice.far() && voice.volume() > 0.0f && voice.volume() <= 1.0f, "Stimme falsch eingestellt: " + voice);
        }
        helper.succeed();
    }

    /** Je tiefer, desto unheimlicher; jede Gegend klingt anders; wer es abschaltet, hört nichts Unheimliches. */
    private static void caves(GameTestHelper helper) {
        float last = -1.0f;
        for (int y = 60; y >= -60; y -= 10) {
            float scare = CaveFlavor.scare(y, 70.0, 0);
            helper.assertTrue(scare >= last, "Weiter unten wird es weniger unheimlich: " + y + " " + scare);
            last = scare;
        }
        helper.assertTrue(CaveFlavor.scare(50.0, 64.0, 7) < 0.15f && CaveFlavor.scare(-40.0, 64.0, 0) > 0.85f, "Oben ruhig, unten schlimm: "
                + CaveFlavor.scare(50.0, 64.0, 7) + " / " + CaveFlavor.scare(-40.0, 64.0, 0));
        helper.assertTrue(CaveFlavor.scare(-20.0, 64.0, 15) < CaveFlavor.scare(-20.0, 64.0, 0), "Licht hilft nicht");
        for (CaveFlavor flavor : CaveFlavor.ALL) {
            for (CaveFlavor.Sound sound : flavor.own()) {
                helper.assertTrue(AmbientSounds.has("ambient.spot." + sound.sound()), "Höhlenklang fehlt: " + sound.sound() + " in " + flavor.name());
            }
            helper.assertTrue(flavor.loop().isEmpty() || AmbientSounds.has("ambient.loop." + flavor.loop()), "Schleife fehlt: " + flavor.loop());
            var above = flavor.rates(0.05f, 0.3f, true);
            var below = flavor.rates(0.95f, 0.3f, true);
            helper.assertTrue(above.keySet().stream().noneMatch(s -> s.kind() == CaveFlavor.Kind.EERIE && s.from() > 0.0f), "Oben schon unheimlich: " + flavor.name());
            helper.assertTrue(flavor == CaveFlavor.NONE || below.keySet().stream().filter(s -> s.kind() == CaveFlavor.Kind.EERIE).count() >= 6,
                    "Unten nicht unheimlich: " + flavor.name() + " " + below.keySet());
            helper.assertTrue(flavor.rates(0.95f, 0.3f, false).keySet().stream().noneMatch(s -> s.kind() == CaveFlavor.Kind.EERIE), "Abgeschaltet und doch unheimlich: " + flavor.name());
        }
        for (CaveFlavor.Sound sound : CaveFlavor.EVERYWHERE) {
            helper.assertTrue(sound.where() == CaveFlavor.Where.TRAIL || AmbientSounds.has("ambient.spot." + sound.sound()), "Höhlenklang fehlt: " + sound.sound());
        }
        helper.assertTrue(CaveFlavor.SAND.drips() < CaveFlavor.PLAIN.drips() * 0.3f && CaveFlavor.DRIPSTONE.drips() > CaveFlavor.PLAIN.drips() * 3.0f, "Überall tropft es gleich viel");
        helper.assertTrue(CaveFlavor.NONE.rates(0.9f, 1.0f, true).isEmpty(), "In gebauten Welten klingen Höhlen");
        helper.succeed();
    }

    /** Ein Wasserfall, ein Lavasee und ein Baum: Die Umgebung weiß, wo sie sind und worauf es regnet. */
    private static void land(GameTestHelper helper) {
        for (int x = 0; x <= 13; x++) {
            for (int z = 0; z <= 13; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 8; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        // sechs Blöcke fallendes Wasser, drei Säulen breit (jede zweite Säule wird angesehen)
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                for (int y = 2; y <= 7; y++) {
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8), 2 | 16);
                }
            }
        }
        for (int x = 9; x <= 12; x++) {
            for (int z = 1; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
            }
        }
        for (int x = 0; x <= 5; x++) {
            for (int z = 9; z <= 13; z++) {
                helper.setBlock(new BlockPos(x, 6, z), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
            }
        }
        Vec3 ear = helper.absoluteVec(new Vec3(7.0, 3.6, 7.0));
        Surroundings land = new Surroundings();
        int rounds = 0;
        while (!land.advance(helper.getLevel(), ear, 40)) {
            helper.assertTrue(++rounds < 200, "Die Umgebung wird nie fertig abgetastet");
        }
        Surroundings.View view = land.view();
        Vec3 fall = helper.absoluteVec(new Vec3(2.5, 3.0, 2.5));
        Vec3 lava = helper.absoluteVec(new Vec3(11.0, 2.0, 3.0));
        helper.assertTrue(view.places().stream().anyMatch(p -> p.kind() == Surroundings.Kind.WATERFALL && p.at().closerThan(fall, 4.0)), "Kein Wasserfall: " + view.places());
        helper.assertTrue(view.places().stream().anyMatch(p -> p.kind() == Surroundings.Kind.LAVA && p.at().closerThan(lava, 4.0)), "Keine Lava: " + view.places());
        helper.assertTrue(view.trees() > 0.0f && java.util.Arrays.asList(view.rain()).contains(Matter.LEAVES), "Kein Laub, auf das es regnet: " + java.util.Arrays.toString(view.rain()));
        helper.assertTrue(Matter.of(Blocks.STONE.defaultBlockState()) == Matter.ROCK && Matter.of(Blocks.STONE_BRICKS.defaultBlockState()) == Matter.MASONRY
                && Matter.of(Blocks.OAK_PLANKS.defaultBlockState()) == Matter.WOOD && Matter.of(Blocks.GLASS.defaultBlockState()) == Matter.GLASS
                && Matter.of(Blocks.IRON_ORE.defaultBlockState()) == Matter.ROCK && Matter.of(Blocks.IRON_BLOCK.defaultBlockState()) == Matter.METAL
                && Matter.of(Blocks.SAND.defaultBlockState()) == Matter.SAND && Matter.of(Blocks.PACKED_ICE.defaultBlockState()) == Matter.ICE
                && Matter.of(Blocks.SNOW.defaultBlockState()) == Matter.SNOW && Matter.of(Blocks.SHORT_GRASS.defaultBlockState()) == Matter.PLANT
                && Matter.of(Blocks.GRASS_BLOCK.defaultBlockState()) == Matter.EARTH && Matter.of(Blocks.WATER.defaultBlockState()) == Matter.LIQUID, "Material falsch erkannt");
        helper.succeed();
    }
}
