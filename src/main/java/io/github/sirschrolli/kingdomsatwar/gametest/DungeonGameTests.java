package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBaneEvents;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonHaunts;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMap;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShifts;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonEnchantments;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Die Dungeons (seit 3.2.5): der Grundriss (für viele Samen), der Weg hinein, am Wächter vorbei und wieder hinaus, die Regel beim Tod,
 * die Flüche und Segen, die am Gemäuer, an den Truhen und an den Wesen etwas ändern, und dass ihre Beute nur dort zu finden ist. Der
 * Testserver lädt nur die Grunddimensionen: Die Dungeons entstehen dann hoch über der Oberwelt ({@link DungeonWorlds#standIn}) – weit
 * draußen, jeder Test mit eigener Nummer, damit sie einander und den anderen Tests nicht im Weg stehen.
 */
final class DungeonGameTests {
    /** Ein Platz von 48 × 30 × 48 Blöcken (für das Tor und den Heimweg). */
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLAN = test("dungeon_plan", DungeonGameTests::plan);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEATH = test("dungeon_death", DungeonGameTests::death);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPOILS = test("dungeon_spoils_only_here", DungeonGameTests::spoils);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JOURNEY = test("dungeon_journey", DungeonGameTests::journey);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WALLS = test("dungeon_bane_walls", DungeonGameTests::walls);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GROUND = test("dungeon_bane_ground", DungeonGameTests::ground);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHESTS = test("dungeon_bane_chests", DungeonGameTests::chests);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILD = test("dungeon_bane_build", DungeonGameTests::build);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUNTS = test("dungeon_bane_haunts", DungeonGameTests::haunts);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PURSUER = test("dungeon_bane_pursuer", DungeonGameTests::pursuer);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE = test("site_dungeon", DungeonGameTests::site);

    private DungeonGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(PLAN, DEATH, SPOILS, SITE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        for (var test : List.of(JOURNEY, WALLS, GROUND, CHESTS, BUILD, HAUNTS, PURSUER)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 1200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Dungeon mit fester Nummer (weit draußen) und festem Fluch, seine oberste Ebene gebaut. */
    private static DungeonWorlds.Dungeon dungeon(ServerLevel level, int index, long seed, DungeonBane bane, BlockPos gate) {
        DungeonWorlds.standIn(Level.OVERWORLD);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        DungeonWorlds.Dungeon dungeon = worlds.createAt(index, level.dimension(), gate, DungeonTheme.CRYPT, seed, bane);
        DungeonWorlds.build(level, dungeon, 0);
        worlds.save(level.getServer());
        return dungeon;
    }

    /** Hat der Spieler diesen Fortschritt? */
    private static boolean done(ServerPlayer player, String path) {
        var holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /**
     * Ein Samen, dessen Grundriss die Bedingung erfüllt (der erste ab {@code from}) – seit 3.2.6 einer der kleineren Dungeons (höchstens
     * 13 × 13 Felder), damit die Tests nicht ganze Riesen bauen.
     */
    static long seed(long from, Predicate<DungeonPlan> wanted) {
        for (long seed = from; seed < from + 4000; seed++) {
            DungeonPlan plan = DungeonPlan.create(seed);
            if (plan.grid <= 13 && wanted.test(plan)) {
                return seed;
            }
        }
        throw new IllegalStateException("kein passender Grundriss ab " + from);
    }

    private static @Nullable Room first(DungeonPlan plan, int floor, Predicate<Room> wanted) {
        for (Room room : plan.rooms(floor)) {
            if (wanted.test(room)) {
                return room;
            }
        }
        return null;
    }

    /** Die Bögen eines Raums zu seinen Nachbarn (Feld, Richtung). */
    private static List<int[]> arches(DungeonPlan plan, Room room) {
        List<int[]> out = new ArrayList<>();
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (!room.covers(i + dir.getStepX(), j + dir.getStepZ()) && plan.link(room.floor, i, j, dir) == Link.ARCH) {
                        out.add(new int[] {i, j, dir.get3DDataValue()});
                    }
                }
            }
        }
        return out;
    }

    /** Der Innenraum eines Raums (Weltkoordinaten; seit 3.2.6 bis unter seine Decke, so hoch er ist). */
    static AABB inside(DungeonWorlds.Dungeon dungeon, Room room) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(room.floor);
        return new AABB(corner.getX() + room.i0 * DungeonRealm.CELL + 1, y0 - 4, corner.getZ() + room.j0 * DungeonRealm.CELL + 1,
                corner.getX() + (room.i1 + 1) * DungeonRealm.CELL, y0 + Math.max(9, room.height + 1), corner.getZ() + (room.j1 + 1) * DungeonRealm.CELL);
    }

    /** Die ganze oberste Ebene (Weltkoordinaten). */
    static AABB area(DungeonWorlds.Dungeon dungeon) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int size = dungeon.plan().grid * DungeonRealm.CELL;
        int y0 = DungeonRealm.floorY(0);
        return new AABB(corner.getX(), y0 - 4, corner.getZ(), corner.getX() + size + 1, y0 + 18, corner.getZ() + size + 1);
    }

    /** Eine Stelle zum Stehen nahe der Mitte des Raums. */
    static BlockPos spot(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int cx = corner.getX() + (room.i0 + room.i1 + 1) * DungeonRealm.CELL / 2;
        int cz = corner.getZ() + (room.j0 + room.j1 + 1) * DungeonRealm.CELL / 2;
        int y = DungeonRealm.floorY(room.floor);
        // (seit 3.2.6 auch in Höhlen mit unebenem Boden und in abgesenkten Räumen)
        for (int dy : new int[] {0, 1, -1, 2}) {
            for (int r = 0; r <= 5; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        BlockPos p = new BlockPos(cx + dx, y + dy, cz + dz);
                        if (standable(level, p)) {
                            return p;
                        }
                    }
                }
            }
        }
        return new BlockPos(cx, y, cz);
    }

    static boolean standable(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.getFluidState(p).isEmpty()
                && !(level.getBlockState(p).getBlock() instanceof DungeonSpikesBlock);
    }

    static void teleport(ServerPlayer player, BlockPos pos) {
        player.teleportTo(player.level(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Set.of(), player.getYRot(), 0.0f, true);
        player.level().getChunkSource().move(player);
    }

    static boolean near(Entity entity, BlockPos pos, double distance) {
        return entity.position().distanceToSqr(Vec3.atBottomCenterOf(pos)) < distance * distance;
    }

    /** Rechtsklick (mit dem, was er gerade hält) auf einen Block – wie im Spiel. */
    private static void use(ServerPlayer player, ServerLevel level, BlockPos pos) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** Räumt die Gegner eines Raums fort (damit sie den Test nicht stören). */
    static void clear(ServerLevel level, AABB box) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, m -> m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
            mob.discard();
        }
    }

    /** Ein Testspieler, den man verletzen kann (sonst gilt er als einer, der die Welt noch lädt – oder als Kreativspieler). */
    static void vulnerable(ServerPlayer player) {
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        player.connection.markClientLoaded();
    }

    static void check(GameTestHelper helper, Runnable cleanup, boolean ok, String problem) {
        if (!ok) {
            cleanup.run();
            helper.fail(problem);
        }
    }

    private static Holder<Enchantment> enchantment(ServerLevel level, net.minecraft.resources.ResourceKey<Enchantment> key) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    // =====================================================================================
    // Der Grundriss
    // =====================================================================================

    /**
     * Für 120 Samen: so groß und so tief, wie ihre Bauform es will (seit 3.2.6 bis 20 × 20 Felder und sieben Ebenen; alle acht
     * Bauformen kommen vor), je eine Wächterhalle (unten die 2 × 2 große Halle des Endgegners) mit dem großen Tor davor und einem
     * Gitter dahinter, die Treppe hinab mit ihrem Fuß auf der Ebene darunter, die Schatzkammer unten, die Ankunft oben – und jeder Raum
     * jeder Ebene vom Eingang aus erreichbar, keiner höher, als zwischen zwei Ebenen Platz ist, jeder in einer Form, die zu seiner Art
     * passt. Derselbe Samen gibt denselben Dungeon. Dazu die Flüche und Segen: alle gebaut, drei von vier ein Fluch, die für Gruppen
     * nur, wenn mehrere spielen.
     */
    private static void plan(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        Set<io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShape> shapes = new HashSet<>();
        for (long n = 1; n <= 120; n++) {
            long seed = n * 7919L;
            DungeonPlan plan = DungeonPlan.create(seed);
            String name = "Samen " + seed;
            shapes.add(plan.shape);
            if (plan.floors < plan.shape.minFloors || plan.floors > plan.shape.maxFloors || plan.floors > DungeonPlan.MAX_FLOORS
                    || plan.grid < plan.shape.minGrid - 1 || plan.grid > plan.shape.maxGrid || plan.grid > DungeonPlan.MAX_GRID) {
                problems.add(name + ": " + plan.describe());
            }
            for (Room room : plan.rooms()) {
                if (room.height > 17 || room.height < 4) {
                    problems.add(name + ": " + room + " ist " + room.height + " hoch");
                }
                boolean special = room.form == io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms.Form.COURT
                        || room.form == io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms.Form.ATRIUM
                        || room.form == io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms.Form.KEEP;
                if (!special && !io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms.forms(room.kind, plan.shape, room.cells()).contains(room.form)) {
                    problems.add(name + ": " + room + " in der Form " + room.form);
                }
            }
            if (!plan.describe().equals(DungeonPlan.create(seed).describe()) || plan.rooms().size() != DungeonPlan.create(seed).rooms().size()) {
                problems.add(name + ": nicht wiederholbar");
            }
            for (int f = 0; f < plan.floors; f++) {
                boolean last = f == plan.floors - 1;
                Room lair = plan.lair(f);
                if (lair == null) {
                    problems.add(name + ": Ebene " + f + " ohne Wächterhalle");
                    continue;
                }
                if (last ? lair.kind != Kind.BOSS || lair.width() != 2 || lair.length() != 2 : lair.kind != Kind.LAIR) {
                    problems.add(name + ": Ebene " + f + " hat als Wächterhalle " + lair);
                }
                if (plan.gate(f) == null) {
                    problems.add(name + ": Ebene " + f + " ohne Gitter hinter dem Wächter");
                }
                if (plan.bossDoor(f) == null) {
                    problems.add(name + ": Ebene " + f + " ohne großes Tor in die Wächterhalle");
                }
                if (!last) {
                    int[] stairs = plan.stairs(f);
                    Room top = stairs != null ? plan.roomAt(f, stairs[0], stairs[1]) : null;
                    Room foot = stairs != null ? plan.roomAt(f + 1, stairs[0], stairs[1]) : null;
                    if (top == null || top.kind != Kind.STAIRS || foot == null || foot.kind != Kind.LANDING) {
                        problems.add(name + ": Ebene " + f + " ohne Treppe hinab (" + top + " / " + foot + ")");
                    }
                }
                int floor = f;
                Room entry = first(plan, floor, r -> r.kind == (floor == 0 ? Kind.START : Kind.LANDING));
                if (entry == null) {
                    problems.add(name + ": Ebene " + f + " ohne Eingang");
                    continue;
                }
                Set<Integer> reached = reach(plan, floor, entry, (i, j, dir) -> plan.link(floor, i, j, dir) != null);
                if (reached.size() != plan.rooms(f).size()) {
                    List<String> missing = new ArrayList<>();
                    for (Room room : plan.rooms(f)) {
                        if (!reached.contains(room.id) && missing.size() < 4) {
                            missing.add(room.toString());
                        }
                    }
                    problems.add(name + " (" + plan.shape.id() + "): Ebene " + f + " – nur " + reached.size() + " von " + plan.rooms(f).size()
                            + " Räumen erreichbar, nicht " + missing);
                }
            }
            Room vault = plan.first(Kind.VAULT);
            Room start = plan.first(Kind.START);
            if (vault == null || vault.floor != plan.floors - 1 || start == null || start.floor != 0) {
                problems.add(name + ": Schatzkammer " + vault + ", Ankunft " + start);
            }
        }
        if (shapes.size() != io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShape.values().length) {
            problems.add("nur diese Bauformen kommen vor: " + shapes);
        }
        int curses = 0;
        boolean group = false;
        for (long n = 1; n <= 400; n++) {
            DungeonBane solo = DungeonBane.roll(n * 31L, false);
            if (solo.group()) {
                problems.add("allein gewürfelt: " + solo);
            }
            if (solo.curse()) {
                curses++;
            }
            group |= DungeonBane.roll(n * 31L, true).group();
        }
        if (curses < 260 || curses > 340) {
            problems.add(curses + " von 400 Würfen sind Flüche (erwartet drei von vier)");
        }
        if (!group) {
            problems.add("für Gruppen wird nie ein Gruppenfluch gewürfelt");
        }
        for (DungeonBane bane : DungeonBane.values()) {
            if (!bane.ready()) {
                problems.add("nicht gebaut: " + bane);
            }
        }
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            for (String problem : problems) {
                KingdomsAtWar.LOGGER.warn("[Test] Grundriss: {}", problem);
            }
            helper.fail(problems.size() + " Probleme: " + String.join("; ", problems.subList(0, Math.min(6, problems.size()))));
        }
    }

    private interface Passage {
        boolean open(int i, int j, Direction dir);
    }

    /** Welche Räume der Ebene von {@code start} aus zu erreichen sind (über die Felder, wo {@code passage} es erlaubt). */
    private static Set<Integer> reach(DungeonPlan plan, int floor, Room start, Passage passage) {
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<Room> queue = new ArrayDeque<>();
        seen.add(start.id);
        queue.add(start);
        while (!queue.isEmpty()) {
            Room room = queue.poll();
            for (int i = room.i0; i <= room.i1; i++) {
                for (int j = room.j0; j <= room.j1; j++) {
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        Room next = plan.roomAt(floor, i + dir.getStepX(), j + dir.getStepZ());
                        if (next != null && next != room && !seen.contains(next.id) && passage.open(i, j, dir)) {
                            seen.add(next.id);
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return seen;
    }

    // =====================================================================================
    // Sterben im Dungeon
    // =====================================================================================

    /**
     * Die Abrechnung beim Tod: Beute aus den Truhen ist fort, ein Stapel des Mitgebrachten halbiert, was Grabesruhe trägt, bleibt ganz –
     * und das Gepäck ist danach leer (nichts bleibt im Dungeon liegen). Unter der Gnade bleibt alles Mitgebrachte.
     */
    private static void death(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-death", new EmbeddedChannel[1], 0);
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(enchantment(level, DungeonEnchantments.GRAVE_REST), 1);
        for (boolean mercy : new boolean[] {false, true}) {
            ItemStack loot = new ItemStack(Items.DIAMOND, 4);
            loot.set(Dungeons.DUNGEON_LOOT.get(), Unit.INSTANCE);
            var inventory = player.getInventory();
            inventory.clearContent();
            inventory.setItem(0, loot);
            inventory.setItem(1, new ItemStack(Items.BREAD, 10));
            inventory.setItem(2, sword.copy());
            List<DungeonLoot.Slot> kept = DungeonLoot.settle(player, RandomSource.create(3), mercy);
            check(helper, cleanup, inventory.isEmpty(), "nach der Abrechnung liegt noch etwas im Gepäck");
            int diamonds = 0;
            int bread = 0;
            boolean graveSword = false;
            for (DungeonLoot.Slot slot : kept) {
                if (slot.stack().is(Items.DIAMOND)) {
                    diamonds += slot.stack().getCount();
                } else if (slot.stack().is(Items.BREAD)) {
                    bread += slot.stack().getCount();
                } else if (slot.stack().is(Items.IRON_SWORD)) {
                    graveSword = true;
                }
            }
            String how = mercy ? "unter der Gnade: " : "";
            check(helper, cleanup, diamonds == 0, how + "Beute aus dem Dungeon bleibt erhalten (" + diamonds + ")");
            check(helper, cleanup, bread == (mercy ? 10 : 5), how + bread + " von 10 Brot bleiben");
            check(helper, cleanup, graveSword, how + "das Schwert mit Grabesruhe ist fort");
        }
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Nur in den Dungeons
    // =====================================================================================

    /**
     * Die Beute der Dungeons gibt es nur dort: kein Rezept für eins der Stücke, jedes als Dungeonbeute erkannt, das Zubehör „besonders“
     * (kein Rezept, kein Auftrag, kein Glücksfund), die Bücher der Tiefe nie am Zaubertisch, nie beim Händler, nie als Zufallsbeute.
     */
    private static void spoils(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        var recipes = level.getServer().getRecipeManager().getRecipes();
        for (Item item : DungeonSpoils.items()) {
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (recipes.stream().anyMatch(holder -> holder.id().identifier().getPath().equals(path))) {
                problems.add("Rezept für " + path);
            }
            if (!DungeonSpoils.isSpoil(new ItemStack(item))) {
                problems.add("nicht als Dungeonbeute erkannt: " + path);
            }
        }
        for (Accessory accessory : Accessory.values()) {
            if (accessory.dungeon() && (!accessory.special() || accessory.relic())) {
                problems.add("Zubehör aus dem Dungeon nicht besonders: " + accessory);
            }
        }
        for (var key : DungeonEnchantments.ALL) {
            Holder<Enchantment> holder = enchantment(level, key);
            if (holder.is(EnchantmentTags.IN_ENCHANTING_TABLE) || holder.is(EnchantmentTags.TRADEABLE) || holder.is(EnchantmentTags.ON_RANDOM_LOOT)) {
                problems.add("Buch der Tiefe auch außerhalb: " + key.identifier());
            }
        }
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(String.join("; ", problems));
        }
    }

    // =====================================================================================
    // Hinein, am Wächter vorbei, hinaus
    // =====================================================================================

    /** Ein Wächter der Ebene {@code floor}, der noch steht – oder keiner. */
    static @Nullable LivingEntity guardian(ServerLevel level, DungeonWorlds.Dungeon dungeon, int floor) {
        List<LivingEntity> found = level.getEntitiesOfClass(LivingEntity.class, inside(dungeon, dungeon.plan().lair(floor)).inflate(4.0),
                e -> e.isAlive() && e.entityTags().contains(DungeonFurnisher.BOSS_TAG) && e.entityTags().contains(DungeonFurnisher.FLOOR_TAG + floor));
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * Der Weg: Ein Spieler tritt vor den Schlund und durch ihn hinein – er steht in der Ankunft, der Segen (Katzenaugen) liegt auf ihm.
     * In der Halle des Wächters fällt der Wächter: Das Gitter hebt sich, die Ebene darunter entsteht. Durch den hellen Schlund geht es
     * heim, vor den Schlund, durch den er kam – und was er aus den Truhen hatte, gehört ihm jetzt.
     */
    private static void journey(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 1, 24));
        long seed = seed(4242L, plan -> true);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 300, seed, DungeonBane.CAT_EYES, gate);
        DungeonPlan plan = dungeon.plan();
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Dungeonwanderer", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        ItemStack gold = new ItemStack(Items.GOLD_INGOT, 3);
        gold.set(Dungeons.DUNGEON_LOOT.get(), Unit.INSTANCE);
        player.getInventory().setItem(5, gold);
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        teleport(player, gate.south(2));
        DungeonWorlds.enter(player, level, gate);
        check(helper, cleanup, near(player, DungeonBuilder.arrival(dungeon.index(), plan), 1.5), "nicht in der Ankunft angekommen, sondern bei "
                + player.blockPosition().toShortString());
        check(helper, cleanup, "cat_eyes".equals(player.getData(ModAttachments.DUNGEON_BANE)), "der Segen liegt nicht auf dem Spieler: "
                + player.getData(ModAttachments.DUNGEON_BANE));
        check(helper, cleanup, done(player, "adventure/dungeon") && !done(player, "adventure/dungeon_loot"),
                "der Fortschritt „Hinab ins Dunkel“ fehlt (oder „Mit heiler Haut“ kam zu früh)");
        // seit 2.0 hört man den Wächter durch die Wände: Er wartet in seiner Halle, auch wenn er noch nicht erschienen ist
        Vec3 waiting = DungeonWorlds.waiting(level, dungeon, 0);
        check(helper, cleanup, waiting != null && DungeonRealm.room(plan, dungeon.index(), waiting.x, waiting.y, waiting.z) == plan.lair(0),
                "der Wächter wartet nicht in seiner Halle: " + waiting);
        teleport(player, spot(level, dungeon, plan.lair(0)));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(guardian(level, dungeon, 0) != null, "kein Wächter in der Halle der obersten Ebene"))
                .thenWaitUntil(() -> helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "Katzenaugen: keine Nachtsicht"))
                .thenExecute(() -> {
                    LivingEntity guardian = guardian(level, dungeon, 0);
                    if (guardian != null) {
                        guardian.kill(level);
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(dungeon.gateOpen(0) && dungeon.floorsBuilt() >= 2, "das Gitter hebt sich nicht"))
                .thenExecute(() -> {
                    for (BlockPos bar : DungeonBuilder.gateBars(plan, dungeon.index(), 0)) {
                        check(helper, cleanup, level.getBlockState(bar).isAir(), "im Gitter steht noch " + level.getBlockState(bar));
                    }
                    check(helper, cleanup, !dungeon.bossSlain(), "nach dem ersten Wächter gilt der Endgegner als gefallen");
                    check(helper, cleanup, DungeonWorlds.waiting(level, dungeon, 0) == null, "der besiegte Wächter ist noch zu hören");
                })
                // (durch denselben Schlund nicht gleich wieder: kurz warten)
                .thenIdle(45)
                .thenExecute(() -> {
                    DungeonWorlds.leave(player);
                    check(helper, cleanup, player.blockPosition().distManhattan(gate) <= 4, "nicht vor den Schlund heimgekehrt, sondern nach "
                            + player.blockPosition().toShortString());
                    check(helper, cleanup, player.getData(ModAttachments.DUNGEON_BANE).isEmpty(), "der Segen liegt noch auf dem Spieler");
                    ItemStack kept = player.getInventory().getItem(5);
                    check(helper, cleanup, kept.is(Items.GOLD_INGOT) && !DungeonLoot.marked(kept), "die Beute trägt noch das Zeichen des Dungeons");
                    check(helper, cleanup, done(player, "adventure/dungeon_loot"), "der Fortschritt „Mit heiler Haut“ fehlt");
                    cleanup.run();
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Versiegelte Hallen und wandernde Mauern
    // =====================================================================================

    /** Ist jeder Raum der Ebene in der Welt (nicht nur im Plan) vom Eingang aus zu erreichen? */
    private static boolean connected(ServerLevel level, DungeonWorlds.Dungeon dungeon, int floor) {
        DungeonPlan plan = dungeon.plan();
        Room entry = first(plan, floor, r -> r.kind == Kind.START || r.kind == Kind.LANDING);
        if (entry == null) {
            return false;
        }
        Set<Integer> reached = reach(plan, floor, entry, (i, j, dir) -> {
            Link link = plan.link(floor, i, j, dir);
            if (link == Link.ARCH) {
                return level.getBlockState(DungeonBuilder.opening(dungeon.index(), floor, i, j, dir, Link.ARCH).get(1)).isAir();
            }
            if (link == null) {
                return level.getBlockState(DungeonBuilder.breach(dungeon.index(), floor, i, j, dir).get(1)).isAir();
            }
            return true;
        });
        return reached.size() == plan.rooms(floor).size();
    }

    /**
     * Versiegelte Hallen: Steht ein Gegner im Raum, fallen Gitter in alle seine Bögen; liegt er, heben sie sich. Wandernde Mauern: über
     * sechs Zeitabschnitte verschieben sich die Gänge – mal geht eine Mauer auf, mal ein Bogen zu –, aber jeder Raum bleibt erreichbar.
     */
    private static void walls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Predicate<Room> sealable = r -> (r.kind == Kind.CHAMBER || r.kind == Kind.GUARD || r.kind == Kind.SHRINE) && r.floor == 0;
        long seed = seed(1100L, plan -> {
            Room room = first(plan, 0, sealable);
            return room != null && !arches(plan, room).isEmpty();
        });
        DungeonWorlds.Dungeon sealed = dungeon(level, 301, seed, DungeonBane.SEALED_HALLS, helper.absolutePos(new BlockPos(4, 1, 4)));
        Room room = first(sealed.plan(), 0, r -> sealable.test(r) && !arches(sealed.plan(), r).isEmpty());
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-walls", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        BlockPos at = spot(level, sealed, room);
        teleport(player, at);
        clear(level, inside(sealed, room));
        Mob foe = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (foe == null) {
            cleanup.run();
            helper.fail("kein Gegner");
            return;
        }
        BlockPos foeAt = spot(level, sealed, room).offset(1, 0, 1);
        foe.snapTo(foeAt.getX() + 0.5, foeAt.getY(), foeAt.getZ() + 0.5, 0.0f, 0.0f);
        foe.setNoAi(true);
        foe.addTag(DungeonFurnisher.MOB_TAG);
        level.addFreshEntity(foe);
        DungeonShifts.seal(level, sealed, player);
        for (int[] arch : arches(sealed.plan(), room)) {
            BlockPos pos = DungeonBuilder.opening(sealed.index(), 0, arch[0], arch[1], Direction.from3DDataValue(arch[2]), Link.ARCH).get(1);
            check(helper, cleanup, level.getBlockState(pos).is(Blocks.IRON_BARS), "Versiegelte Hallen: kein Gitter im Bogen bei " + pos.toShortString()
                    + " (" + level.getBlockState(pos) + ")");
        }
        foe.discard();
        DungeonShifts.seal(level, sealed, player);
        for (int[] arch : arches(sealed.plan(), room)) {
            for (BlockPos pos : DungeonBuilder.opening(sealed.index(), 0, arch[0], arch[1], Direction.from3DDataValue(arch[2]), Link.ARCH)) {
                check(helper, cleanup, !level.getBlockState(pos).is(Blocks.IRON_BARS), "Versiegelte Hallen: das Gitter hebt sich nicht ("
                        + pos.toShortString() + ")");
            }
        }
        cleanup.run();
        // wandernde Mauern
        DungeonWorlds.Dungeon wander = dungeon(level, 302, seed(2200L, plan -> true), DungeonBane.WANDERING_WALLS,
                helper.absolutePos(new BlockPos(8, 1, 4)));
        clear(level, area(wander));
        int changes = 0;
        for (long epoch = 1; epoch <= 6; epoch++) {
            DungeonShifts.shift(level, wander, 0, epoch);
            if (!connected(level, wander, 0)) {
                helper.fail("Wandernde Mauern: im Zeitabschnitt " + epoch + " sind nicht mehr alle Räume erreichbar");
                return;
            }
            DungeonPlan plan = wander.plan();
            for (int i = 0; i < plan.grid; i++) {
                for (int j = 0; j < plan.grid; j++) {
                    for (Direction dir : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                        Room a = plan.roomAt(0, i, j);
                        Room b = plan.roomAt(0, i + dir.getStepX(), j + dir.getStepZ());
                        if (a == null || b == null || a == b) {
                            continue;
                        }
                        Link link = plan.link(0, i, j, dir);
                        if (link == Link.ARCH && !level.getBlockState(DungeonBuilder.opening(wander.index(), 0, i, j, dir, Link.ARCH).get(1)).isAir()
                                || link == null && level.getBlockState(DungeonBuilder.breach(wander.index(), 0, i, j, dir).get(1)).isAir()) {
                            changes++;
                        }
                    }
                }
            }
        }
        if (changes == 0) {
            helper.fail("Wandernde Mauern: in sechs Zeitabschnitten hat sich nichts verschoben");
            return;
        }
        helper.succeed();
    }

    // =====================================================================================
    // Bröckelnder Boden und Steinschlag
    // =====================================================================================

    /**
     * Bröckelnder Boden: Eine Platte bricht kurz nach dem Knirschen weg (eine flache Grube) und kommt später wieder – aber nicht, solange
     * jemand in der Grube steht. Steinschlag: Ein Stein fällt aus der Decke auf den Spieler und verletzt ihn – und bleibt nicht liegen.
     */
    private static void ground(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = seed(3300L, plan -> first(plan, 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD) != null);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 303, seed, DungeonBane.CRUMBLING_GROUND, helper.absolutePos(new BlockPos(4, 1, 8)));
        Room room = first(dungeon.plan(), 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD);
        clear(level, inside(dungeon, room));
        BlockPos stand = spot(level, dungeon, room);
        BlockPos plate = null;
        for (BlockPos pos : BlockPos.betweenClosed(stand.offset(-3, -1, -3), stand.offset(3, -1, 3))) {
            if (DungeonShifts.plate(level, pos)) {
                plate = pos.immutable();
                break;
            }
        }
        if (plate == null) {
            helper.fail("Bröckelnder Boden: keine Platte, die wegbrechen kann, nahe " + stand.toShortString());
            return;
        }
        BlockPos hole = plate;
        BlockState before = level.getBlockState(hole);
        if (!DungeonShifts.breakPlate(level, hole)) {
            helper.fail("Bröckelnder Boden: die Platte bricht nicht");
            return;
        }
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-ground", new EmbeddedChannel[1], 0);
        vulnerable(player);
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        ArmorStand[] standing = new ArmorStand[1];
        BlockPos[] under = new BlockPos[1];
        BlockPos[] tops = new BlockPos[1];
        float[] health = new float[1];
        helper.startSequence()
                .thenIdle(DungeonShifts.CRUMBLE_DELAY + 3)
                .thenExecute(() -> {
                    check(helper, cleanup, level.getBlockState(hole).isAir(), "Bröckelnder Boden: die Platte bricht nicht weg");
                    standing[0] = new ArmorStand(level, hole.getX() + 0.5, hole.getY(), hole.getZ() + 0.5);
                    standing[0].setNoGravity(true);
                    level.addFreshEntity(standing[0]);
                })
                .thenIdle(DungeonShifts.CRUMBLE_BACK + 5)
                .thenExecute(() -> {
                    check(helper, cleanup, level.getBlockState(hole).isAir(), "Bröckelnder Boden: die Platte mauert ein, was in der Grube steht");
                    standing[0].discard();
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, cleanup, level.getBlockState(hole).equals(before), "Bröckelnder Boden: die Platte kommt nicht wieder ("
                            + level.getBlockState(hole) + ")");
                    // Steinschlag: genau über dem Spieler (wo die Decke hoch genug ist, dass der Stein Fahrt aufnimmt)
                    BlockPos center = spot(level, dungeon, room);
                    BlockPos at = center;
                    BlockPos top = null;
                    for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, 0, -4), center.offset(4, 0, 4))) {
                        if (!standable(level, pos)) {
                            continue;
                        }
                        BlockPos up = pos.above(2);
                        while (up.getY() < pos.getY() + 14 && level.getBlockState(up).isAir()) {
                            up = up.above();
                        }
                        if (up.getY() - pos.getY() >= 5) {
                            at = pos.immutable();
                            top = up.immutable();
                            break;
                        }
                    }
                    check(helper, cleanup, top != null, "Steinschlag: keine Stelle mit hoher Decke nahe " + center.toShortString());
                    // (fern vom Testplatz laufen Wesen nur in festgehaltenen Feldern – auch der fallende Stein)
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            level.setChunkForced((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz, true);
                        }
                    }
                    teleport(player, at);
                    under[0] = at;
                    tops[0] = top;
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    player.setHealth(20.0f);
                    health[0] = player.getHealth();
                    DungeonShifts.dropRock(level, tops[0].below(), DungeonTheme.CRYPT);
                })
                .thenWaitUntil(() -> helper.assertTrue(player.getHealth() < health[0], "Steinschlag: der Stein trifft nicht"))
                .thenIdle(5)
                .thenExecute(() -> {
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            level.setChunkForced((under[0].getX() >> 4) + dx, (under[0].getZ() >> 4) + dz, false);
                        }
                    }
                    check(helper, cleanup, level.getBlockState(under[0]).isAir(), "Steinschlag: der Stein bleibt liegen ("
                            + level.getBlockState(under[0]) + ")");
                    cleanup.run();
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Truhenmonster und Schatztruhen
    // =====================================================================================

    /** Eine volle Truhe an einer Stelle nahe {@code near}, die (nicht) ein Truhenmonster ist. */
    private static @Nullable BlockPos chest(ServerLevel level, BlockPos near, boolean mimic) {
        for (BlockPos pos : BlockPos.betweenClosed(near.offset(-3, 0, -3), near.offset(3, 0, 3))) {
            if (DungeonBaneEvents.mimic(pos) == mimic && !pos.equals(near) && standable(level, pos)) {
                BlockPos at = pos.immutable();
                level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
                if (level.getBlockEntity(at) instanceof ChestBlockEntity chest) {
                    chest.setLootTable(ModLootTables.DUNGEON_ROOM, 5L);
                }
                return at;
            }
        }
        return null;
    }

    /**
     * Truhenmonster: Jede dritte volle Truhe springt als Mimik auf, wenn man sie öffnen will – sie beißt, und ihre Beute steckt in ihr
     * (seit 3.4.1). Truhenjäger: Dieselben Truhen sind Schatztruhen (doppelt gewürfelt), die anderen nicht.
     */
    private static void chests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = seed(4400L, plan -> first(plan, 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD) != null);
        DungeonWorlds.Dungeon mimics = dungeon(level, 304, seed, DungeonBane.MIMICS, helper.absolutePos(new BlockPos(4, 1, 12)));
        Room room = first(mimics.plan(), 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD);
        clear(level, inside(mimics, room));
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-chests", new EmbeddedChannel[1], 0);
        vulnerable(player);
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        BlockPos stand = spot(level, mimics, room);
        teleport(player, stand);
        BlockPos biter = chest(level, stand, true);
        check(helper, cleanup, biter != null, "keine Stelle für ein Truhenmonster");
        player.setHealth(20.0f);
        use(player, level, biter);
        // seit 3.4.1 wird die Truhe zur Mimik: Sie beißt, die Truhe ist fort, ihre Beute steckt in der Mimik
        java.util.List<io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic> risen = level.getEntitiesOfClass(
                io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic.class, new AABB(biter).inflate(1.0));
        player.closeContainer();
        check(helper, cleanup, player.getHealth() < 20.0f, "Truhenmonster: die Mimik beißt nicht");
        check(helper, cleanup, !(level.getBlockEntity(biter) instanceof ChestBlockEntity), "Truhenmonster: die Truhe bleibt stehen");
        check(helper, cleanup, risen.size() == 1 && risen.getFirst().belly() == ModLootTables.DUNGEON_ROOM && !risen.getFirst().isDisguised(),
                "Truhenmonster: keine wache Mimik mit der Beute der Truhe");
        risen.forEach(Entity::discard);
        // Truhenjäger
        DungeonWorlds.Dungeon hunter = dungeon(level, 305, seed, DungeonBane.MIMIC_HUNTER, helper.absolutePos(new BlockPos(8, 1, 12)));
        Room same = first(hunter.plan(), 0, r -> r.kind == Kind.CHAMBER || r.kind == Kind.GUARD);
        clear(level, inside(hunter, same));
        BlockPos there = spot(level, hunter, same);
        teleport(player, there);
        BlockPos rich = chest(level, there, true);
        BlockPos plain = chest(level, there, false);
        check(helper, cleanup, rich != null && plain != null, "keine Stellen für die Truhen des Truhenjägers");
        use(player, level, rich);
        player.closeContainer();
        use(player, level, plain);
        player.closeContainer();
        ChestBlockEntity treasure = (ChestBlockEntity) level.getBlockEntity(rich);
        ChestBlockEntity normal = (ChestBlockEntity) level.getBlockEntity(plain);
        check(helper, cleanup, treasure != null && treasure.getPersistentData().getBooleanOr(DungeonBaneEvents.RICH, false) && !treasure.isEmpty(),
                "Truhenjäger: die Schatztruhe wird nicht doppelt gewürfelt");
        check(helper, cleanup, normal != null && !normal.getPersistentData().getBooleanOr(DungeonBaneEvents.RICH, false),
                "Truhenjäger: auch eine gewöhnliche Truhe wird zur Schatztruhe");
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Was der Bau anders macht: falsche Türen, Heilquellen, Trugbilder
    // =====================================================================================

    /**
     * Falsche Türen: In einer Mauer sitzt eine Tür, dahinter eine Kammer aus Stachelplatten mit einer Truhe – wer hineintritt, unter dem
     * schnellen die Stacheln hervor. Heilquellen: Ein sprudelndes Becken, in dem das Leben schnell heilt. Trugbilder: Jeder zweite Gegner
     * ist falsch – er zerstiebt beim ersten Treffer und verletzt niemanden.
     */
    private static void build(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = seed(5500L, plan -> {
            Room spring = first(plan, 0, r -> r.id % 3 == 0 && (r.kind == Kind.CHAMBER || r.kind == Kind.GUARD || r.kind == Kind.SHRINE
                    || r.kind == Kind.TREASURE || r.kind == Kind.HALL));
            return spring != null;
        });
        // falsche Türen
        DungeonWorlds.Dungeon doors = dungeon(level, 306, seed, DungeonBane.FALSE_DOORS, helper.absolutePos(new BlockPos(4, 1, 16)));
        BlockPos door = null;
        BlockPos spike = null;
        int y0 = DungeonRealm.floorY(0);
        AABB area = area(doors);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(area.minX, y0, area.minZ), BlockPos.containing(area.maxX, y0, area.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 0, 3))) {
                    if (level.getBlockState(near).getBlock() instanceof DungeonSpikesBlock) {
                        door = pos.immutable();
                        spike = near.immutable();
                        break;
                    }
                }
                if (door != null) {
                    break;
                }
            }
        }
        if (door == null) {
            helper.fail("Falsche Türen: keine Tür mit einer Stachelkammer dahinter");
            return;
        }
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-build", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(player);
        BlockPos trap = spike;
        teleport(player, trap);
        DungeonWorlds.Dungeon[] springs = new DungeonWorlds.Dungeon[1];
        BlockPos[] spring = new BlockPos[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(trap).getBlock() instanceof DungeonSpikesBlock
                        && level.getBlockState(trap).getValue(DungeonSpikesBlock.EXTENDED), "Falsche Türen: die Stacheln schnellen nicht hervor"))
                .thenExecute(() -> {
                    // Heilquellen
                    springs[0] = dungeon(level, 307, seed, DungeonBane.HEALING_SPRINGS, helper.absolutePos(new BlockPos(8, 1, 16)));
                    AABB box = area(springs[0]);
                    for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, y0, box.minZ), BlockPos.containing(box.maxX, y0, box.maxZ))) {
                        if (level.getBlockState(pos).is(Blocks.BUBBLE_COLUMN) && level.getBlockState(pos.below()).is(Blocks.SOUL_SAND)) {
                            spring[0] = pos.immutable();
                            break;
                        }
                    }
                    check(helper, cleanup, spring[0] != null, "Heilquellen: keine Quelle auf der obersten Ebene");
                    clear(level, new AABB(spring[0]).inflate(20.0));
                    vulnerable(player);
                    teleport(player, spring[0]);
                    player.setHealth(6.0f);
                })
                .thenWaitUntil(() -> helper.assertTrue(player.getHealth() > 9.0f, "Heilquellen: in der Quelle heilt nichts"))
                .thenExecute(() -> {
                    player.getAbilities().invulnerable = true;
                    // Trugbilder
                    DungeonWorlds.Dungeon phantoms = dungeon(level, 308, seed, DungeonBane.PHANTOMS, helper.absolutePos(new BlockPos(12, 1, 16)));
                    List<Mob> mobs = level.getEntitiesOfClass(Mob.class, area(phantoms), m -> m.isAlive()
                            && m.entityTags().contains(DungeonFurnisher.MOB_TAG) && !m.entityTags().contains(DungeonFurnisher.BOSS_TAG));
                    List<Mob> fakes = mobs.stream().filter(m -> m.entityTags().contains(DungeonHaunts.PHANTOM_TAG)).toList();
                    int real = mobs.size() - fakes.size();
                    check(helper, cleanup, !fakes.isEmpty() && fakes.size() <= real, "Trugbilder: " + fakes.size() + " falsche unter " + real + " echten");
                    Mob fake = fakes.getFirst();
                    teleport(player, fake.blockPosition());
                    vulnerable(player);
                    player.setHealth(20.0f);
                    fake.doHurtTarget(level, player);
                    check(helper, cleanup, player.getHealth() >= 20.0f, "Trugbilder: ein falscher Gegner verletzt");
                    fake.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
                    check(helper, cleanup, fake.isRemoved(), "Trugbilder: ein falscher Gegner zerstiebt nicht beim Treffer");
                    cleanup.run();
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Irrlicht, Kartograph, Tote Magie, Doppelgänger
    // =====================================================================================

    /**
     * Irrlicht: Der Weg von der Ankunft führt zur Halle des Wächters, und ein Licht schwebt herbei. Kartograph: Der Spieler bekommt eine
     * feste Karte seines Dungeons mit einem Kreuz. Tote Magie: Im Dungeon schweigt die Schärfe des Schwerts, draußen wirkt sie wieder.
     * Doppelgänger: Im großen Saal tritt dem Spieler sein Schatten entgegen.
     */
    private static void haunts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = seed(6600L, plan -> first(plan, 0, r -> r.kind == Kind.HALL) != null);
        // Irrlicht
        DungeonWorlds.Dungeon wisp = dungeon(level, 309, seed, DungeonBane.WILL_O_WISP, helper.absolutePos(new BlockPos(4, 1, 20)));
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-haunts", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        Runnable cleanup = () -> {
            DungeonBane bane = DungeonBane.byId(player.getData(ModAttachments.DUNGEON_BANE));
            if (bane != null) {
                bane.leave(player);
            }
            level.getServer().getPlayerList().remove(player);
        };
        BlockPos arrival = DungeonBuilder.arrival(wisp.index(), wisp.plan());
        teleport(player, arrival);
        DungeonBane.WILL_O_WISP.enter(player);
        List<Vec3> path = DungeonHaunts.guideFor(player, wisp);
        Room lair = wisp.plan().lair(0);
        check(helper, cleanup, !path.isEmpty(), "Irrlicht: kein Weg von der Ankunft");
        int[] end = DungeonRealm.cell(wisp.index(), path.getLast().x, path.getLast().z);
        check(helper, cleanup, end != null && lair.covers(end[0], end[1]), "Irrlicht: der Weg endet nicht in der Halle des Wächters");
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Holder<Enchantment> sharpness = enchantment(level, Enchantments.SHARPNESS);
        sword.enchant(sharpness, 5);
        DungeonWorlds.Dungeon[] dead = new DungeonWorlds.Dungeon[1];
        DungeonWorlds.Dungeon[] map = new DungeonWorlds.Dungeon[1];
        DungeonWorlds.Dungeon[] twin = new DungeonWorlds.Dungeon[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!level.getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(24.0),
                        e -> e.entityTags().contains(DungeonHaunts.WISP_TAG)).isEmpty(), "Irrlicht: kein Licht schwebt herbei"))
                .thenExecute(() -> {
                    DungeonBane.WILL_O_WISP.leave(player);
                    check(helper, cleanup, level.getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(24.0),
                            e -> e.entityTags().contains(DungeonHaunts.WISP_TAG) && e.isAlive()).isEmpty(), "Irrlicht: das Licht bleibt nach dem Gehen");
                    // Kartograph
                    map[0] = dungeon(level, 310, seed, DungeonBane.CARTOGRAPHER, helper.absolutePos(new BlockPos(8, 1, 20)));
                    teleport(player, DungeonBuilder.arrival(map[0].index(), map[0].plan()));
                    DungeonBane.CARTOGRAPHER.enter(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(mapOf(player, 310) != null, "Kartograph: keine Karte"))
                .thenExecute(() -> {
                    ItemStack stack = mapOf(player, 310);
                    MapItemSavedData data = MapItem.getSavedData(stack, level);
                    check(helper, cleanup, data != null && data.locked, "Kartograph: die Karte zeichnet die Welt selbst nach");
                    int painted = 0;
                    for (byte color : data.colors) {
                        painted += color != 0 ? 1 : 0;
                    }
                    check(helper, cleanup, painted > 1000, "Kartograph: auf der Karte ist kaum etwas (" + painted + " Punkte)");
                    var marks = stack.get(DataComponents.MAP_DECORATIONS);
                    check(helper, cleanup, marks != null && !marks.decorations().isEmpty(), "Kartograph: kein Kreuz auf der Karte");
                    DungeonBane.CARTOGRAPHER.leave(player);
                    check(helper, cleanup, mapOf(player, 310) == null, "Kartograph: die Karte geht mit hinaus");
                    // Tote Magie
                    dead[0] = dungeon(level, 311, seed, DungeonBane.DEAD_MAGIC, helper.absolutePos(new BlockPos(12, 1, 20)));
                    player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                    teleport(player, DungeonBuilder.arrival(dead[0].index(), dead[0].plan()));
                    DungeonBane.DEAD_MAGIC.enter(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(sharpness, player.getMainHandItem()) == 0,
                        "Tote Magie: die Schärfe wirkt im Dungeon"))
                .thenExecute(() -> {
                    DungeonBane.DEAD_MAGIC.leave(player);
                    teleport(player, helper.absolutePos(new BlockPos(24, 1, 24)));
                })
                .thenWaitUntil(() -> helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(sharpness, player.getMainHandItem()) == 5,
                        "Tote Magie: draußen wirkt die Schärfe nicht wieder"))
                .thenExecute(() -> {
                    // Doppelgänger
                    twin[0] = dungeon(level, 312, seed, DungeonBane.DOPPELGANGER, helper.absolutePos(new BlockPos(16, 1, 20)));
                    Room hall = first(twin[0].plan(), 0, r -> r.kind == Kind.HALL);
                    clear(level, inside(twin[0], hall));
                    teleport(player, spot(level, twin[0], hall));
                    DungeonBane.DOPPELGANGER.enter(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(!level.getEntitiesOfClass(MirrorImageEntity.class, player.getBoundingBox().inflate(20.0),
                        e -> e.isAlive() && e.isShade() && player.getUUID().equals(e.original())).isEmpty(),
                        "Doppelgänger: im großen Saal tritt kein Schatten entgegen"))
                .thenExecute(() -> {
                    level.getEntitiesOfClass(MirrorImageEntity.class, player.getBoundingBox().inflate(20.0), MirrorImageEntity::isShade)
                            .forEach(Entity::discard);
                    cleanup.run();
                })
                .thenSucceed();
    }

    private static @Nullable ItemStack mapOf(ServerPlayer player, int index) {
        var inventory = player.getInventory();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (stack.is(Items.FILLED_MAP) && DungeonMap.index(stack) == index) {
                return stack;
            }
        }
        return null;
    }

    // =====================================================================================
    // Der Verfolger
    // =====================================================================================

    /**
     * Der Verfolger: Nach einer halben Minute im Dungeon tritt ein Schatten auf die Spur des Spielers – unverwundbar. Trifft er, zerfließt
     * er. Geht der Spieler hinaus, ist er fort.
     */
    private static void pursuer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonWorlds.Dungeon dungeon = dungeon(level, 313, seed(7700L, plan -> true), DungeonBane.THE_PURSUER,
                helper.absolutePos(new BlockPos(20, 1, 20)));
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-dungeon-pursuer", new EmbeddedChannel[1], 0);
        vulnerable(player);
        Runnable cleanup = () -> {
            DungeonBane.THE_PURSUER.leave(player);
            level.getServer().getPlayerList().remove(player);
        };
        Room start = dungeon.plan().first(Kind.START);
        clear(level, inside(dungeon, start).inflate(16.0));
        teleport(player, DungeonBuilder.arrival(dungeon.index(), dungeon.plan()));
        DungeonBane.THE_PURSUER.enter(player);
        Predicate<Entity> pursuer = e -> e.isAlive() && e.entityTags().contains(DungeonHaunts.PURSUER_TAG);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48.0), pursuer::test).isEmpty()
                        || player.getHealth() < player.getMaxHealth(), "Der Verfolger: nach einer halben Minute folgt niemand"))
                .thenExecute(() -> {
                    for (Mob shade : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48.0), pursuer::test)) {
                        check(helper, cleanup, !shade.hurtServer(level, level.damageSources().mobAttack(player), 100.0f) && shade.isAlive(),
                                "Der Verfolger: er lässt sich verwunden");
                    }
                    DungeonBane.THE_PURSUER.leave(player);
                    check(helper, cleanup, level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48.0), pursuer::test).isEmpty(),
                            "Der Verfolger: er bleibt, obwohl der Spieler geht");
                    level.getServer().getPlayerList().remove(player);
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Die Eingänge
    // =====================================================================================

    /**
     * Die vier Eingänge (Gruftportal, Glutportal, Frosttor, Flutentor) nacheinander auf ebenem Grund: der Schlund drei breit und fünf hoch
     * aus dem Tor der richtigen Art, Pfeiler und Sturz drumherum, davor Platz zum Stehen, dahinter der Hügel – höher als das Tor, und
     * nichts an ihm schwebt.
     */
    private static void site(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int base = helper.absolutePos(BlockPos.ZERO).getY();
        BlockPos from = helper.absolutePos(new BlockPos(0, 1, 0));
        BlockPos to = helper.absolutePos(new BlockPos(47, 29, 47));
        List<String> problems = new ArrayList<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
                int y = pos.getY() - base;
                level.setBlock(pos, y < 12 ? Blocks.DIRT.defaultBlockState() : y == 12 ? Blocks.GRASS_BLOCK.defaultBlockState()
                        : Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            BlockPos o = helper.absolutePos(new BlockPos(24, 13, 30));
            SitePiece piece = SiteSamples.dungeon(o, theme);
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5),
                    BoundingBox.fromCorners(from, to), ChunkPos.containing(o), o);
            String name = theme.id();
            for (int x = -1; x <= 1; x++) {
                for (int y = 0; y <= 4; y++) {
                    BlockState state = level.getBlockState(o.offset(x, y, 0));
                    if (!state.is(Dungeons.DUNGEON_GATE.get()) || state.getValue(DungeonGateBlock.THEME) != theme) {
                        problems.add(name + ": im Schlund steht bei (" + x + ", " + y + ") " + state);
                    }
                }
                for (int z = 1; z <= 3; z++) {
                    BlockPos foot = o.offset(x, 0, z);
                    if (!level.getBlockState(foot).getCollisionShape(level, foot).isEmpty()
                            || !level.getBlockState(foot.above()).getCollisionShape(level, foot.above()).isEmpty()
                            || level.getBlockState(foot.below()).getCollisionShape(level, foot.below()).isEmpty()) {
                        problems.add(name + ": vor dem Schlund kein Platz zum Stehen bei (" + x + ", 0, " + z + ")");
                    }
                }
            }
            for (int y = 0; y <= 5; y++) {
                for (int x : new int[] {-2, 2}) {
                    if (y < 5 && level.getBlockState(o.offset(x, y, 0)).isAir()) {
                        problems.add(name + ": dem Tor fehlt ein Pfeiler bei (" + x + ", " + y + ")");
                    }
                }
            }
            for (int x = -2; x <= 2; x++) {
                if (level.getBlockState(o.offset(x, 5, 0)).isAir()) {
                    problems.add(name + ": dem Tor fehlt der Sturz bei (" + x + ", 5)");
                }
            }
            int top = -1;
            for (int y = 0; y <= 16; y++) {
                BlockPos at = o.offset(0, y, -8);
                if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                    top = y;
                }
            }
            if (top < 6) {
                problems.add(name + ": hinter dem Tor ist der Hügel nur " + (top + 1) + " hoch");
            }
            // nichts schwebt: Alles über dem Boden hängt mit ihm zusammen, auch über Ecken (seit 1.0 Beta 17 ragen über den Toren Kronen,
            // Pilzhüte und Spinnenbeine frei hinaus – vorher durfte über Luft überhaupt nichts mehr sein)
            Set<BlockPos> held = new HashSet<>();
            ArrayDeque<BlockPos> open = new ArrayDeque<>();
            BoundingBox area = BoundingBox.fromCorners(o.offset(-15, 0, -22), o.offset(15, 16, 13));
            for (BlockPos pos : BlockPos.betweenClosed(o.offset(-15, 0, -22), o.offset(15, 0, 13))) {
                if (!level.getBlockState(pos).isAir()) {
                    held.add(pos.immutable());
                    open.add(pos.immutable());
                }
            }
            while (!open.isEmpty()) {
                BlockPos pos = open.poll();
                for (BlockPos next : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                    if (area.isInside(next) && !level.getBlockState(next).isAir() && !held.contains(next)) {
                        held.add(next.immutable());
                        open.add(next.immutable());
                    }
                }
            }
            int floating = 0;
            for (BlockPos pos : BlockPos.betweenClosed(o.offset(-15, 0, -22), o.offset(15, 16, 13))) {
                if (!level.getBlockState(pos).isAir() && !held.contains(pos) && ++floating <= 3) {
                    problems.add(name + ": es schwebt " + level.getBlockState(pos) + " bei " + pos.subtract(o).toShortString());
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems.subList(0, Math.min(8, problems.size()))));
        helper.succeed();
    }
}
