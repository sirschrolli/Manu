package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShape;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Dungeon-Räume (seit 3.2.6): über 400 Raumvarianten, die in den Dungeons wirklich vorkommen; jede der acht Bauformen zu Fuß
 * begehbar – jeder Raum vor dem Gitter des Wächters, auch die oberen Etagen der Galerien, Emporen und Türme; das Fallgitter vor der
 * Wächterhalle (es fällt, es hebt sich wieder, wenn niemand mehr darin lebt, und nach dem Sieg); keine Flügel im Dungeon; der Bau im
 * Hintergrund und die Gegner, die erst erwachen, wenn jemand in die Nähe kommt; der Abgrund zwischen den Inseln.
 */
final class DungeonRoomGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VARIANTS = test("dungeon_room_variants",
            DungeonRoomGameTests::variants);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHAPES = test("dungeon_shapes_walk", DungeonRoomGameTests::shapes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOCK = test("dungeon_lock_in", DungeonRoomGameTests::lockIn);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BACKGROUND = test("dungeon_background_build",
            DungeonRoomGameTests::background);

    private DungeonRoomGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(VARIANTS.getId(), new FunctionGameTestInstance(VARIANTS.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        for (var test : List.of(SHAPES, LOCK, BACKGROUND)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, test == SHAPES ? 2400 : 6000, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Der erste Samen ab {@code from}, dessen Grundriss die Bedingung erfüllt – einer der kleineren seiner Bauform. */
    private static long seed(long from, Predicate<DungeonPlan> wanted) {
        for (long seed = from; seed < from + 8000; seed++) {
            DungeonPlan plan = DungeonPlan.create(seed);
            if (plan.grid <= Math.max(13, plan.shape.minGrid) && wanted.test(plan)) {
                return seed;
            }
        }
        throw new IllegalStateException("kein passender Grundriss ab " + from);
    }

    // =====================================================================================
    // Über 400 Raumvarianten
    // =====================================================================================

    /**
     * Die Varianten: Art, Form und Einrichtung jedes Raums (bei Kammern auch die Dungeonart, bei Fallenräumen die Falle; die zwölf
     * Bauweisen zählen nicht mit). Über 400 kann es geben – und über 400 kommen in 160 Dungeons auch wirklich vor, jede davon eine,
     * die gezählt ist. Jede Bauform hat ihren eigenen Charakter: ihre Größe, ihre Tiefe, ihre Räume.
     */
    private static void variants(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        Set<String> possible = DungeonForms.variants();
        if (possible.size() < 400) {
            problems.add("nur " + possible.size() + " mögliche Raumvarianten");
        }
        Set<String> seen = new HashSet<>();
        Map<DungeonShape, int[]> rooms = new EnumMap<>(DungeonShape.class);
        for (long n = 1; n <= 160; n++) {
            DungeonPlan plan = DungeonPlan.create(n * 104729L);
            int[] counts = rooms.computeIfAbsent(plan.shape, s -> new int[3]);
            counts[0]++;
            for (Room room : plan.rooms()) {
                for (DungeonTheme theme : DungeonTheme.values()) {
                    String variant = DungeonForms.variant(room, theme);
                    seen.add(variant);
                    if (!possible.contains(variant) && problems.size() < 6) {
                        problems.add("nicht gezählt: " + variant);
                    }
                }
                if (room.kind == Kind.PASSAGE) {
                    counts[1]++;
                }
                if (room.form.upper) {
                    counts[2]++;
                }
            }
        }
        if (seen.size() < 400) {
            problems.add("in 160 Dungeons kommen nur " + seen.size() + " Raumvarianten vor");
        }
        int[] labyrinth = rooms.get(DungeonShape.LABYRINTH);
        int[] net = rooms.get(DungeonShape.NET);
        if (labyrinth != null && net != null && labyrinth[1] * net[0] <= net[1] * labyrinth[0]) {
            problems.add("das Labyrinth hat nicht mehr Gänge als das Hallennetz");
        }
        int upper = 0;
        for (int[] counts : rooms.values()) {
            upper += counts[2];
        }
        if (upper < 100) {
            problems.add("nur " + upper + " Räume über mehrere Etagen");
        }
        KingdomsAtWar.LOGGER.info("[Test] Dungeon-Räume: {} Varianten möglich, {} kommen in 160 Dungeons vor, {} Räume über mehrere Etagen",
                possible.size(), seen.size(), upper);
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(String.join("; ", problems));
        }
    }

    // =====================================================================================
    // Jede Bauform begehbar
    // =====================================================================================

    /**
     * Für jede der acht Bauformen ein Dungeon (die oberste Ebene, wie im Spiel ohne Gegner gebaut): Von der Ankunft aus erreicht man zu
     * Fuß – Stufen, Leitern, Brücken, aber kein Springen – jeden Raum vor dem Gitter des Wächters (die verborgenen Kammern ausgenommen)
     * und jede Truhe auf einer oberen Etage. Zwischen den Inseln: Wer in den Abgrund stürzt, landet verletzt wieder in der Ankunft.
     */
    private static void shapes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.standIn(Level.OVERWORLD);
        List<String> problems = new ArrayList<>();
        GameTestSequence sequence = helper.startSequence();
        DungeonWorlds.Dungeon[] islands = new DungeonWorlds.Dungeon[1];
        int index = 330;
        for (DungeonShape shape : DungeonShape.values()) {
            int at = index++;
            sequence = sequence.thenExecute(() -> {
                DungeonWorlds.Dungeon dungeon = walk(helper, level, shape, at, problems);
                if (shape == DungeonShape.ISLANDS) {
                    islands[0] = dungeon;
                }
            }).thenIdle(2);
        }
        ServerPlayer[] player = new ServerPlayer[1];
        BlockPos[] arrival = new BlockPos[1];
        sequence.thenExecute(() -> {
            // der Abgrund: neben einer Insel ins Leere
            DungeonWorlds.Dungeon dungeon = islands[0];
            DungeonPlan plan = dungeon.plan();
            BlockPos void0 = null;
            for (int i = 0; i < plan.grid && void0 == null; i++) {
                for (int j = 0; j < plan.grid && void0 == null; j++) {
                    if (plan.roomAt(0, i, j) == null) {
                        void0 = DungeonRealm.cellCenter(dungeon.index(), 0, i, j).below(4);
                    }
                }
            }
            if (void0 == null) {
                problems.add("zwischen den Inseln ist kein Abgrund");
                return;
            }
            player[0] = MageGameTests.survivalPlayer(helper, "test-dungeon-abyss", new EmbeddedChannel[1], 0);
            DungeonGameTests.vulnerable(player[0]);
            player[0].setHealth(20.0f);
            DungeonGameTests.teleport(player[0], void0);
            player[0].setOnGround(false);
            player[0].setDeltaMovement(0.0, -1.2, 0.0);
            arrival[0] = DungeonBuilder.arrival(dungeon.index(), plan);
        }).thenWaitUntil(() -> {
            if (player[0] == null) {
                return;
            }
            player[0].setOnGround(false);
            if (!DungeonGameTests.near(player[0], arrival[0], 3.0)) {
                player[0].setDeltaMovement(0.0, -1.2, 0.0);
            }
            helper.assertTrue(DungeonGameTests.near(player[0], arrival[0], 3.0), "der Abgrund speit den Stürzenden nicht wieder aus (er ist bei "
                    + player[0].blockPosition().toShortString() + ")");
        }).thenExecute(() -> {
            if (player[0] != null) {
                if (player[0].getHealth() >= 20.0f) {
                    problems.add("der Sturz in den Abgrund tut nicht weh");
                }
                level.getServer().getPlayerList().remove(player[0]);
            }
            helper.assertTrue(problems.isEmpty(), problems.size() + " Probleme: " + String.join("; ", problems.subList(0, Math.min(8, problems.size()))));
        }).thenSucceed();
    }

    /** Baut die oberste Ebene eines Dungeons dieser Bauform und geht sie ab (Probleme in {@code problems}). */
    private static DungeonWorlds.Dungeon walk(GameTestHelper helper, ServerLevel level, DungeonShape shape, int index, List<String> problems) {
        long seed = seed(9000L + shape.ordinal() * 1000L, plan -> plan.shape == shape);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        DungeonTheme theme = DungeonTheme.values()[shape.ordinal() % DungeonTheme.values().length];
        DungeonWorlds.Dungeon dungeon = worlds.createAt(index, level.dimension(), helper.absolutePos(new BlockPos(2 + shape.ordinal() * 5, 1, 44)),
                theme, seed, DungeonBane.CAT_EYES);
        long started = System.currentTimeMillis();
        DungeonWorlds.buildBare(level, dungeon, 0);
        worlds.save(level.getServer());
        DungeonPlan plan = dungeon.plan();
        BlockPos corner = DungeonRealm.corner(index);
        int size = plan.grid * DungeonRealm.CELL;
        int y0 = DungeonRealm.floorY(0);
        BoundingBox box = new BoundingBox(corner.getX(), y0 - 6, corner.getZ(), corner.getX() + size, y0 + 18, corner.getZ() + size);
        BlockPos arrival = DungeonBuilder.arrival(index, plan);
        WalkCheck walk = new WalkCheck(level, box).walkFrom(arrival.getX(), arrival.getZ(), arrival.getY());
        int rooms = 0;
        int uppers = 0;
        int before = problems.size();
        for (Room room : plan.rooms(0)) {
            if (!dungeon.built(room)) {
                problems.add(shape.id() + ": " + room + " steht nicht");
                continue;
            }
            if (room.kind == Kind.SECRET || room.kind == Kind.STAIRS || room.kind == Kind.VAULT) {
                continue;
            }
            rooms++;
            if (!reached(walk, room, index)) {
                String doors = doors(walk, plan, room, index);
                // (zuerst die Räume an der Grenze des Erreichten: dort liegt, was den Weg versperrt)
                problems.add(doors.startsWith("kein") ? problems.size() : before, shape.id() + ": " + room + " (" + room.form.id()
                        + ") ist zu Fuß nicht zu erreichen; " + doors);
                continue;
            }
            if (room.form.upper) {
                for (BlockPos chest : upperChests(level, room, index)) {
                    uppers++;
                    if (!walk.reachesBlock(chest)) {
                        problems.add(shape.id() + ": die Truhe oben in " + room + " (" + room.form.id() + ") bei " + chest.toShortString()
                                + " ist nicht zu erreichen");
                    }
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Test] Bauform {}: {} – {} Räume begangen, {} Truhen oben, gebaut in {} ms; {}", shape.id(), plan.describe(), rooms,
                uppers, System.currentTimeMillis() - started, walk.explain());
        for (String problem : problems.subList(before, Math.min(problems.size(), before + 12))) {
            KingdomsAtWar.LOGGER.warn("[Test] Bauform {}: {}", shape.id(), problem);
        }
        return dungeon;
    }

    /** Steht man irgendwo im Raum (auf dem Boden oder bis drei Blöcke darüber oder darunter)? */
    private static boolean reached(WalkCheck walk, Room room, int index) {
        BlockPos corner = DungeonRealm.corner(index);
        int y0 = DungeonRealm.floorY(room.floor);
        for (int x = DungeonBuilder.x0(room) + 1; x < DungeonBuilder.x1(room); x++) {
            for (int z = DungeonBuilder.z0(room) + 1; z < DungeonBuilder.z1(room); z++) {
                for (int y = y0 - 3; y <= y0 + 3; y++) {
                    if (walk.reachesSpot(new BlockPos(corner.getX() + x, y, corner.getZ() + z))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Für die Fehlersuche: die Durchgänge des Raums zu Nachbarn, die man erreicht – und der Weg von der Mitte des Nachbarfelds durch
     * die Tür bis zur Mitte dieses Felds, Block für Block mit seinen Standhöhen (erreichte mit Stern).
     */
    private static String doors(WalkCheck walk, DungeonPlan plan, Room room, int index) {
        BlockPos corner = DungeonRealm.corner(index);
        List<String> out = new ArrayList<>();
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    DungeonPlan.Link link = plan.link(room.floor, i, j, dir);
                    Room next = plan.roomAt(room.floor, i + dir.getStepX(), j + dir.getStepZ());
                    if (link == null || next == null || next == room || out.size() >= 2 || !reached(walk, next, index)) {
                        continue;
                    }
                    int cx = corner.getX() + i * DungeonRealm.CELL + DungeonRealm.CELL / 2;
                    int cz = corner.getZ() + j * DungeonRealm.CELL + DungeonRealm.CELL / 2;
                    StringBuilder path = new StringBuilder(link + " von " + next + " (" + next.form.id() + "):");
                    for (int k = DungeonRealm.CELL; k >= 0; k--) {
                        path.append(" [").append(walk.column(cx + dir.getStepX() * k, cz + dir.getStepZ() * k)).append(']');
                    }
                    if (next.form == io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms.Form.BRIDGE) {
                        // die Brücke quer: wo man auf ihr steht
                        int bx = cx + dir.getStepX() * DungeonRealm.CELL;
                        int bz = cz + dir.getStepZ() * DungeonRealm.CELL;
                        net.minecraft.core.Direction side = dir.getClockWise();
                        path.append(" quer:");
                        for (int k = -6; k <= 6; k++) {
                            path.append(" [").append(walk.column(bx + side.getStepX() * k, bz + side.getStepZ() * k)).append(']');
                        }
                    }
                    out.add(path.toString());
                }
            }
        }
        return out.isEmpty() ? "kein erreichter Nachbar" : String.join("; ", out);
    }

    /** Die Truhen und Fässer auf den oberen Etagen eines Raums (ab vier Blöcken über dem Boden). */
    private static List<BlockPos> upperChests(ServerLevel level, Room room, int index) {
        BlockPos corner = DungeonRealm.corner(index);
        int y0 = DungeonRealm.floorY(room.floor);
        List<BlockPos> out = new ArrayList<>();
        for (int x = DungeonBuilder.x0(room) + 1; x < DungeonBuilder.x1(room); x++) {
            for (int z = DungeonBuilder.z0(room) + 1; z < DungeonBuilder.z1(room); z++) {
                for (int y = y0 + 4; y < y0 + room.height; y++) {
                    BlockPos pos = new BlockPos(corner.getX() + x, y, corner.getZ() + z);
                    var entity = level.getBlockEntity(pos);
                    if (entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity) {
                        out.add(pos);
                    }
                }
            }
        }
        return out;
    }

    // =====================================================================================
    // Eingesperrt, und keine Flügel
    // =====================================================================================

    /**
     * Wer die Wächterhalle betritt, hinter dem fällt das Fallgitter (im Dungeon trägt er Flügel, aber sie öffnen sich nicht). Lebt
     * niemand mehr in der Halle, hebt es sich, und der Wächter erholt sich ganz. Draußen tragen die Flügel wieder. Beim zweiten Mal
     * fällt das Gitter wieder – und nach dem Sieg hebt es sich, mit dem Gitter hinter dem Wächter.
     */
    /** Der Platz draußen dicht vor der Mitte des Fallgitters (in der untersten Reihe) – oder {@code null}. */
    private static BlockPos front(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room lair, List<BlockPos> bars) {
        int low = bars.stream().mapToInt(BlockPos::getY).min().orElse(0);
        List<BlockPos> bottom = bars.stream().filter(b -> b.getY() == low).toList();
        if (bottom.isEmpty()) {
            return null;
        }
        BlockPos middle = bottom.get(bottom.size() / 2);
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos pos = middle.relative(d);
            if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && DungeonRealm.room(dungeon.plan(), dungeon.index(), pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5) != lair) {
                return pos;
            }
        }
        return null;
    }

    private static void lockIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.standIn(Level.OVERWORLD);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        long seed = seed(8800L, plan -> true);
        DungeonWorlds.Dungeon dungeon = worlds.createAt(340, level.dimension(), helper.absolutePos(new BlockPos(30, 1, 30)), DungeonTheme.FORGE,
                seed, DungeonBane.CAT_EYES);
        DungeonWorlds.buildBare(level, dungeon, 0);
        worlds.save(level.getServer());
        DungeonPlan plan = dungeon.plan();
        Room lair = plan.lair(0);
        List<BlockPos> bars = DungeonBuilder.bossDoorBars(plan, dungeon.index(), 0);
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-lock", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        // (seit 3.3.2: einer, der zu spät kommt – das Gitter lässt ihn ein)
        ServerPlayer[] late = new ServerPlayer[1];
        Runnable cleanup = () -> {
            level.getServer().getPlayerList().remove(player);
            if (late[0] != null) {
                level.getServer().getPlayerList().remove(late[0]);
                late[0] = null;
            }
        };
        DungeonGameTests.check(helper, cleanup, !bars.isEmpty(), "vor der Wächterhalle ist kein großes Tor");
        for (BlockPos bar : bars) {
            DungeonGameTests.check(helper, cleanup, level.getBlockState(bar).isAir(), "das große Tor ist schon zu: " + level.getBlockState(bar));
        }
        BlockPos inside = DungeonGameTests.spot(level, dungeon, lair);
        BlockPos entry = DungeonBuilder.arrival(dungeon.index(), plan);
        AttributeInstance gliding = player.getAttribute(NeoForgeMod.GLIDING_FLIGHT);
        DungeonGameTests.check(helper, cleanup, gliding != null, "kein Gleitflug-Merkmal");
        DungeonGameTests.teleport(player, inside);
        float[] wounded = new float[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(ModGameTests.awaitLoading(dungeon.locked(0)), "das Fallgitter fällt nicht hinter dem, der die Wächterhalle betritt"))
                .thenExecute(() -> {
                    for (BlockPos bar : bars) {
                        DungeonGameTests.check(helper, cleanup, level.getBlockState(bar).is(Blocks.IRON_BARS), "im großen Tor ist eine Lücke bei "
                                + bar.toShortString() + " (" + level.getBlockState(bar) + ")");
                    }
                    DungeonGameTests.check(helper, cleanup, gliding.hasModifier(DungeonWorlds.NO_WINGS) && player.getAttributeValue(NeoForgeMod.GLIDING_FLIGHT) <= 0.0,
                            "im Dungeon öffnen sich die Flügel");
                    player.startFallFlying();
                })
                .thenWaitUntil(() -> helper.assertTrue(!player.isFallFlying(), "im Dungeon gleitet der Spieler mit Elytren"))
                .thenExecute(() -> {
                    // seit 3.3.2: hinein kommt man immer – wer draußen dicht vor dem Gitter steht, den lässt es ein
                    BlockPos front = front(level, dungeon, lair, bars);
                    DungeonGameTests.check(helper, cleanup, front != null, "vor dem Fallgitter ist kein Platz");
                    late[0] = MageGameTests.survivalPlayer(helper, "test-dungeon-late", new EmbeddedChannel[1], 0);
                    late[0].getAbilities().invulnerable = true;
                    DungeonGameTests.teleport(late[0], front);
                })
                .thenWaitUntil(() -> helper.assertTrue(late[0] != null && DungeonRealm.room(plan, dungeon.index(), late[0].getX(),
                        late[0].getY() + 0.1, late[0].getZ()) == lair, "das Fallgitter lässt den, der zu spät kommt, nicht ein"))
                .thenExecute(() -> {
                    DungeonGameTests.check(helper, cleanup, dungeon.locked(0), "das Fallgitter hebt sich, als einer hineinkommt");
                    level.getServer().getPlayerList().remove(late[0]);
                    late[0] = null;
                })
                .thenExecute(() -> {
                    LivingEntity guardian = DungeonGameTests.guardian(level, dungeon, 0);
                    DungeonGameTests.check(helper, cleanup, guardian != null, "kein Wächter in der Halle");
                    guardian.setHealth(guardian.getMaxHealth() / 3.0f);
                    wounded[0] = guardian.getHealth();
                    // alle in der Halle sind gefallen (hier: fort, so weit, dass die Halle nicht mehr geladen bleibt)
                    DungeonGameTests.teleport(player, entry);
                })
                .thenWaitUntil(() -> helper.assertTrue(!dungeon.locked(0), "das Fallgitter hebt sich nicht, als niemand mehr in der Halle lebt"))
                .thenExecute(() -> {
                    for (BlockPos bar : bars) {
                        DungeonGameTests.check(helper, cleanup, !level.getBlockState(bar).is(Blocks.IRON_BARS), "das Fallgitter bleibt bei "
                                + bar.toShortString());
                    }
                    // zurück vor das große Tor: Spätestens jetzt, da die Halle wieder geladen ist, hat sich der Wächter erholt (seit 3.2.7)
                    DungeonPlan.GateSpot door = plan.bossDoor(0);
                    Room before = door != null ? plan.roomAt(0, door.i(), door.j()) : null;
                    DungeonGameTests.teleport(player, before != null ? DungeonGameTests.spot(level, dungeon, before) : entry);
                })
                .thenWaitUntil(() -> {
                    LivingEntity guardian = DungeonGameTests.guardian(level, dungeon, 0);
                    helper.assertTrue(ModGameTests.awaitLoading(guardian != null) && guardian.getHealth() > wounded[0] && guardian.getHealth() >= guardian.getMaxHealth() - 0.01f,
                            "der Wächter erholt sich nicht (" + (guardian == null ? "fort" : guardian.getHealth() + "/" + guardian.getMaxHealth()) + ")");
                })
                .thenExecute(() -> {
                    // draußen tragen die Flügel wieder
                    DungeonGameTests.teleport(player, helper.absolutePos(new BlockPos(24, 1, 24)));
                })
                .thenWaitUntil(() -> helper.assertTrue(!gliding.hasModifier(DungeonWorlds.NO_WINGS), "draußen bleiben die Flügel zu"))
                .thenExecute(() -> DungeonGameTests.teleport(player, inside))
                .thenWaitUntil(() -> helper.assertTrue(ModGameTests.awaitLoading(dungeon.locked(0)), "beim zweiten Mal fällt das Fallgitter nicht"))
                .thenExecute(() -> {
                    LivingEntity guardian = DungeonGameTests.guardian(level, dungeon, 0);
                    if (guardian != null) {
                        guardian.kill(level);
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(dungeon.gateOpen(0) && !dungeon.locked(0), "nach dem Sieg hebt sich das Fallgitter nicht"))
                .thenExecute(() -> {
                    for (BlockPos bar : bars) {
                        DungeonGameTests.check(helper, cleanup, !level.getBlockState(bar).is(Blocks.IRON_BARS), "nach dem Sieg bleibt das Fallgitter bei "
                                + bar.toShortString());
                    }
                    for (BlockPos bar : DungeonBuilder.gateBars(plan, dungeon.index(), 0)) {
                        DungeonGameTests.check(helper, cleanup, level.getBlockState(bar).isAir(), "das Gitter hinter dem Wächter hebt sich nicht");
                    }
                    cleanup.run();
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Der Bau im Hintergrund, die Gegner erwachen in der Nähe
    // =====================================================================================

    /**
     * Wer hineingeht, steht sofort in einer fertigen Ankunft; gleich stehen nur die ersten Räume, der Rest der Ebene entsteht im
     * Hintergrund. Die Gegner erwachen in den Räumen um den Spieler – in einem fernen Wachraum erst, wenn er hinkommt.
     */
    private static void background(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.standIn(Level.OVERWORLD);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        long seed = seed(9900L, plan -> plan.rooms(0).size() > 3 * DungeonWorlds.START_ROOMS && farGuard(plan) != null);
        BlockPos gate = helper.absolutePos(new BlockPos(24, 1, 24));
        DungeonWorlds.Dungeon dungeon = worlds.createAt(341, level.dimension(), gate, DungeonTheme.ICE, seed, DungeonBane.CAT_EYES);
        worlds.save(level.getServer());
        DungeonPlan plan = dungeon.plan();
        Room far = farGuard(plan);
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-background", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        DungeonGameTests.teleport(player, gate.south(2));
        DungeonWorlds.enter(player, level, gate);
        int built = 0;
        for (Room room : plan.rooms(0)) {
            built += dungeon.built(room) ? 1 : 0;
        }
        DungeonGameTests.check(helper, cleanup, DungeonGameTests.near(player, DungeonBuilder.arrival(dungeon.index(), plan), 1.5),
                "nicht in der Ankunft angekommen, sondern bei " + player.blockPosition().toShortString());
        DungeonGameTests.check(helper, cleanup, dungeon.built(plan.entry(0)) && built >= 1 && built <= DungeonWorlds.START_ROOMS,
                built + " Räume stehen gleich (erwartet: die Ankunft und bis zu " + DungeonWorlds.START_ROOMS + ")");
        DungeonGameTests.check(helper, cleanup, DungeonWorlds.building() && dungeon.floorsBuilt() == 0, "die Ebene entsteht nicht im Hintergrund");
        int[] start = DungeonRealm.cell(dungeon.index(), player.getX(), player.getZ());
        helper.startSequence()
                .thenWaitUntil(() -> {
                    boolean awake = false;
                    for (Room room : plan.rooms(0)) {
                        if (dungeon.built(room) && Math.abs(room.i0 - start[0]) <= 1 && Math.abs(room.j0 - start[1]) <= 1 && room != plan.entry(0)) {
                            awake |= dungeon.populated(room);
                        }
                    }
                    helper.assertTrue(awake, "um die Ankunft erwacht nichts");
                })
                .thenWaitUntil(() -> {
                    if (dungeon.floorsBuilt() < 1) {
                        int done = 0;
                        for (Room room : plan.rooms(0)) {
                            done += dungeon.built(room) ? 1 : 0;
                        }
                        helper.assertTrue(false, "die Ebene wird im Hintergrund nicht fertig (" + done + " von " + plan.rooms(0).size() + " Räumen)");
                    }
                })
                .thenExecute(() -> {
                    DungeonGameTests.check(helper, cleanup, dungeon.built(far) && !dungeon.populated(far), "der ferne Wachraum " + far
                            + " ist schon bevölkert, obwohl niemand dort war");
                    DungeonGameTests.check(helper, cleanup, mobs(level, dungeon, far).isEmpty(), "im fernen Wachraum stehen schon Gegner");
                    DungeonGameTests.teleport(player, DungeonGameTests.spot(level, dungeon, far));
                })
                .thenWaitUntil(() -> helper.assertTrue(dungeon.populated(far) && !mobs(level, dungeon, far).isEmpty(),
                        "im Wachraum erwachen keine Gegner, als der Spieler hinkommt"))
                .thenExecute(() -> {
                    DungeonGameTests.clear(level, DungeonGameTests.area(dungeon));
                    cleanup.run();
                })
                .thenSucceed();
    }

    /** Ein Wachraum mindestens fünf Felder von der Ankunft – oder keiner. */
    private static Room farGuard(DungeonPlan plan) {
        Room entry = plan.entry(0);
        if (entry == null) {
            return null;
        }
        Room best = null;
        for (Room room : plan.rooms(0)) {
            int d = Math.abs(room.i0 - entry.i0) + Math.abs(room.j0 - entry.j0);
            if (room.kind == Kind.GUARD && room.cells() == 1 && d >= 5 && (best == null || d > Math.abs(best.i0 - entry.i0) + Math.abs(best.j0 - entry.j0))) {
                best = room;
            }
        }
        return best;
    }

    private static List<Mob> mobs(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room) {
        return level.getEntitiesOfClass(Mob.class, DungeonGameTests.inside(dungeon, room), m -> m.isAlive()
                && m.entityTags().contains(DungeonFurnisher.MOB_TAG));
    }
}
