package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.item.BlueprintItem;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Entwürfe der Siedlung (seit 1.0 Beta 17): Die alten Entwürfe bleiben Block für Block, was sie waren – daran hängen gebaute Häuser und
 * laufende Baustellen in bestehenden Welten –, neu ausgegeben werden nur noch die schöneren.
 */
final class TownDesignGameTests {
    private static final Identifier PLATFORM = KingdomsAtWar.id("test_platform");

    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    private TownDesignGameTests() {}

    private static void test(String name, Consumer<GameTestHelper> body) {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register(name, () -> body));
    }

    static {
        test("town_old_designs", TownDesignGameTests::oldDesigns);
        test("town_design_offer", TownDesignGameTests::offer);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, PLATFORM, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Alle Entwürfe, die es bis 1.0 Beta 16 gab, mit der Prüfsumme ihres Plans. Diese Liste ändert sich nie – neue Entwürfe kommen hinten dazu. */
    private static final String[] OLD = {
            "house 0 -1734890112", "house 1 883089212", "house 2 -8594093", "house 3 -976316456",
            "field 0 -1408398642", "field 1 768187915", "lumber_hut 0 -1638660570", "lumber_hut 1 1450797204",
            "storehouse 0 -1853783650", "storehouse 1 382691892", "well 0 1738583586", "well 1 -332788697",
            "smithy 0 -1165807634", "smithy 1 1123568206", "mine 0 2048537524", "mine 1 -2037044851",
            "market 0 1107120919", "market 1 344719129", "tavern 0 1356320777", "tavern 1 -16341542",
            "jail 0 -140494162", "inn 0 1723601836", "glassworks 0 -227583416", "townhouse 0 -411822441",
            "townhouse 1 1318417416", "townhouse 2 1769223626", "barracks 0 -1056713700", "barracks 1 749627337",
            "map_house 0 -1426819898", "map_house 1 1923142802", "throne_hall 0 1060430769", "castle 0 -1300177306",
            "castle 1 -108277228", "castle 2 1799948513", "castle 3 802849877", "castle 4 -741206800",
            "herb_garden 0 180987305", "rose_garden 0 1297258823", "hedge_garden 0 -1056214930",
    };

    /** Prüfsumme eines Plans: jeder Block an seiner Stelle, dazu Grundfläche, Betten, Truhe, Arbeitsplatz, Eingang und Marken. */
    private static int checksum(Blueprint plan) {
        List<Blueprint.Entry> blocks = new ArrayList<>(plan.blocks());
        blocks.sort(Comparator.<Blueprint.Entry>comparingInt(e -> e.pos().getY()).thenComparingInt(e -> e.pos().getZ()).thenComparingInt(e -> e.pos().getX()));
        int h = 1;
        for (Blueprint.Entry e : blocks) {
            // (die Tischdecke gibt es erst seit 2.0: Ein Tisch ohne Decke ist derselbe wie vorher)
            h = 31 * h + (e.pos().toShortString() + " " + BlockStateParser.serialize(e.state()).replace("cloth=none,", "")).hashCode();
        }
        List<net.minecraft.core.BlockPos> ground = new ArrayList<>(plan.footprint());
        ground.sort(Comparator.<net.minecraft.core.BlockPos>comparingInt(p -> p.getZ()).thenComparingInt(p -> p.getX()));
        String rest = ground + " " + plan.beds() + " " + plan.chest() + " " + plan.workSpot() + " " + plan.entrance() + " " + plan.marks();
        return 31 * h + rest.hashCode();
    }

    private static void oldDesigns(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        StringBuilder table = new StringBuilder();
        for (BuildingType type : BuildingType.standard()) {
            for (int design = 0; design < type.designs(); design++) {
                table.append("\n            \"").append(type.id()).append(' ').append(design).append(' ').append(checksum(type.blueprint(design))).append("\",");
            }
        }
        KingdomsAtWar.LOGGER.info("[Test] Prüfsummen der Entwürfe:{}", table);
        for (String line : OLD) {
            String[] part = line.split(" ");
            BuildingType type = BuildingType.valueOf(part[0].toUpperCase(java.util.Locale.ROOT));
            int design = Integer.parseInt(part[1]);
            if (design >= type.designs()) {
                problems.add(part[0] + " " + design + " gibt es nicht mehr");
            } else if (checksum(type.blueprint(design)) != Integer.parseInt(part[2])) {
                problems.add(part[0] + " " + design + " hat sich geändert");
            }
        }
        helper.assertTrue(OLD.length == 39, "Es fehlen alte Entwürfe: " + OLD.length);
        helper.assertTrue(problems.isEmpty(), "Alte Entwürfe verändert – gebaute Häuser stimmten nicht mehr: " + String.join(", ", problems));
        helper.succeed();
    }

    private static void offer(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        RandomSource random = RandomSource.create(17);
        // was die Entwürfe seit je enthalten, obwohl es mehr wert ist als der Baustoff, den es kostet
        java.util.Set<net.minecraft.world.item.Item> allowed = java.util.Set.of(net.minecraft.world.item.Items.CAULDRON,
                net.minecraft.world.item.Items.ANVIL, net.minecraft.world.item.Items.BLAST_FURNACE, net.minecraft.world.item.Items.BELL,
                net.minecraft.world.item.Items.BREWING_STAND,
                io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.THRONE.get().asItem());
        for (BuildingType type : BuildingType.standard()) {
            int first = type.firstOffered();
            if (type.offered() < 1 || first < 0) {
                problems.add(type.id() + ": kein Entwurf zur Wahl");
                continue;
            }
            BitSet seen = new BitSet();
            for (int i = 0; i < 400; i++) {
                seen.set(BlueprintItem.design(BlueprintItem.random(type, random)));
            }
            if (seen.nextSetBit(0) < first) {
                problems.add(type.id() + ": ein alter Entwurf wird noch ausgegeben (" + seen + ")");
            }
            int expected = type.castle() ? 1 : type.offered();
            if (seen.cardinality() != expected) {
                problems.add(type.id() + ": von " + expected + " Entwürfen kamen nur " + seen);
            }
            // ein Bauplan von früher behält seinen Entwurf, und der ist noch derselbe Bau
            for (int design = 0; design < first; design++) {
                ItemStack stack = BlueprintItem.of(type, design);
                if (BlueprintItem.design(stack) != design) {
                    problems.add(type.id() + ": der alte Bauplan " + design + " zeigt jetzt Entwurf " + BlueprintItem.design(stack));
                }
            }
            // nichts Kostbares, das ein paar Steine kostet und beim Abreißen Barren oder Honigwaben einbringt (seit je dabei: Kessel, Amboss,
            // Hochofen, Glocke, der Braustand der alten Taverne, der Thron und die Erze an der Wand der Mine)
            for (int design = first; design < type.designs(); design++) {
                java.util.Set<String> gifts = new java.util.TreeSet<>();
                for (var entry : type.blueprint(design).blocks()) {
                    net.minecraft.world.item.Item item = io.github.sirschrolli.kingdomsatwar.architect.BuildRules.precious(entry.state(), true);
                    boolean ore = type == BuildingType.MINE && entry.state().is(net.neoforged.neoforge.common.Tags.Blocks.ORES);
                    if (item != null && !ore && !allowed.contains(item)) {
                        gifts.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath());
                    }
                }
                if (!gifts.isEmpty()) {
                    problems.add(type.id() + "/" + design + ": kostbare Blöcke " + gifts);
                }
            }
            // die Anzeige nennt nur, was heute zur Wahl steht
            int[] max = type.maxCosts();
            for (int i = 0; i < max.length; i++) {
                int most = 0;
                for (int design = first; design < type.designs(); design++) {
                    most = Math.max(most, type.costs(design)[i]);
                }
                if (most != max[i]) {
                    problems.add(type.id() + ": höchste Baukosten " + max[i] + " statt " + most);
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }
}
