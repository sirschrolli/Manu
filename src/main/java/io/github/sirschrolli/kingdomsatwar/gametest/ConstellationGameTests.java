package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.fortune.Tarot;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Starlore;
import io.github.sirschrolli.kingdomsatwar.sky.Constellation;
import io.github.sirschrolli.kingdomsatwar.sky.Stargazing;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.joml.Vector3f;

/**
 * Tests der Sternbilder (3.6.4): wo sie am Himmel stehen (jedes zu seiner Stunde hoch oben, mittags unter dem Horizont, nicht gespiegelt,
 * weit genug auseinander) und das Zielen; das Finden (der Segen des ersten jeder Nacht, die anderen nur auf die Karte, eine neue Nacht, die
 * Erfolge); zwei Sekunden Hinschauen; die Sternkarte (Rezept, Truhe der Sterndeuter, Aufschlagen). Seit 3.7.3 der Himmelskalender: selten,
 * höchstens zwei in einer Nacht, jedes einmal im Lauf, um Neumond eher zwei; ein erzwungener Himmel, und getroffen wird nur, was am Himmel
 * steht.
 */
final class ConstellationGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SKY =
            ModGameTests.TEST_FUNCTIONS.register("constellation_sky", () -> ConstellationGameTests::sky);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIND =
            ModGameTests.TEST_FUNCTIONS.register("constellation_find", () -> ConstellationGameTests::find);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATCH =
            ModGameTests.TEST_FUNCTIONS.register("constellation_watch", () -> ConstellationGameTests::watch);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHART =
            ModGameTests.TEST_FUNCTIONS.register("constellation_chart", () -> ConstellationGameTests::chart);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NIGHTS =
            ModGameTests.TEST_FUNCTIONS.register("constellation_nights", () -> ConstellationGameTests::nights);

    private ConstellationGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SKY, FIND, WATCH, CHART, NIGHTS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static float degrees(Vector3f a, Vector3f b) {
        return (float) Math.toDegrees(Math.acos(Mth.clamp(new Vector3f(a).normalize().dot(new Vector3f(b).normalize()), -1.0f, 1.0f)));
    }

    private static Vec3 vec(Vector3f v) {
        return new Vec3(v.x, v.y, v.z);
    }

    private static ServerPlayer gazer(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 4), 0.0f);
        player.setData(Starlore.STARGAZER, Stargazing.Stargazer.NONE);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    // =====================================================================================

    /** Wo die Sternbilder stehen, wie man sie trifft – und dass keines gespiegelt ist. */
    private static void sky(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        Constellation[] all = Constellation.values();
        for (Constellation c : all) {
            Vector3f center = c.center();
            // zu seiner Stunde hoch oben – so hoch, wie es geneigt ist; mittags unter dem Horizont
            Vector3f top = Stargazing.direction(c, c.hour());
            if (Math.abs(top.y - Mth.cos(c.tilt() * Mth.DEG_TO_RAD)) > 0.01f) {
                problems.add(c + " steht zu seiner Stunde nicht hoch (" + top.y + ")");
            }
            if (Stargazing.direction(c, 0.0f).y > 0.0f) {
                problems.add(c + " steht mittags am Himmel");
            }
            // oben im Bild ist Norden, rechts × oben zeigt zum Betrachter (nicht gespiegelt)
            Vector3f right = c.offset(3.0f, 0.0f).sub(center);
            Vector3f up = c.offset(0.0f, 3.0f).sub(center);
            if (up.x >= 0.0f) {
                problems.add(c + ": oben ist nicht Norden");
            }
            if (new Vector3f(right).cross(up).dot(center) >= 0.0f) {
                problems.add(c + " ist gespiegelt");
            }
            // die Sterne liegen um die Mitte, die Linien verbinden zwei verschiedene
            for (int i = 0; i < c.stars().length; i++) {
                float away = degrees(c.star(i), center);
                if (away > 15.0f) {
                    problems.add(c + ": Stern " + i + " liegt " + away + "° draußen");
                }
            }
            for (int[] line : c.lines()) {
                if (line.length != 2 || line[0] == line[1] || line[0] >= c.stars().length || line[1] >= c.stars().length) {
                    problems.add(c + ": falsche Linie");
                }
            }
            // getroffen, wer auf die Mitte schaut – nicht, wer daneben schaut
            if (Stargazing.aimed(vec(top), c.hour()) != c) {
                problems.add(c + " wird nicht getroffen");
            }
            Vector3f aside = Constellation.sky(c.offset(12.0f, 0.0f), c.hour());
            if (Stargazing.aimed(vec(aside), c.hour()) == c) {
                problems.add(c + " wird auch daneben getroffen");
            }
            // am besten zu sehen zwischen acht Uhr abends und vier Uhr morgens
            int best = c.bestHour();
            if (best > 4 && best < 20) {
                problems.add(c + " steht um " + best + " Uhr am höchsten");
            }
        }
        // weit genug auseinander, dass das Fernrohr sie nie verwechselt
        for (int i = 0; i < all.length; i++) {
            for (int j = i + 1; j < all.length; j++) {
                float apart = degrees(all[i].center(), all[j].center());
                if (apart < 2.0f * Stargazing.AIM_DEGREES + 6.0f) {
                    problems.add(all[i] + " und " + all[j] + " stehen zu nah (" + apart + "°)");
                }
            }
        }
        // in den Boden oder mittags: nichts
        helper.assertTrue(Stargazing.aimed(new Vec3(0, -1, 0), 180.0f) == null, "Unter dem Horizont wird ein Sternbild getroffen");
        helper.assertTrue(Stargazing.aimed(vec(Stargazing.direction(Constellation.DRAGON, 0.0f)), 0.0f) == null,
                "Mittags wird ein Sternbild getroffen");
        helper.assertTrue(Constellation.DRAGON.bestHour() == 0 && Constellation.SHIP.bestHour() == 20 && Constellation.WOLF.bestHour() == 3,
                "Falsche Stunden: " + Constellation.DRAGON.bestHour() + "/" + Constellation.SHIP.bestHour() + "/" + Constellation.WOLF.bestHour());
        helper.assertTrue(problems.isEmpty(), "Am Himmel: " + problems.subList(0, Math.min(4, problems.size())));
        helper.succeed();
    }

    /** Das erste Sternbild der Nacht segnet bis zum Morgen, die anderen kommen nur auf die Karte; eine neue Nacht, ein neuer Segen. */
    private static void find(GameTestHelper helper) {
        ServerPlayer player = gazer(helper);
        helper.runAfterDelay(2, () -> {
            try {
                ServerLevel level = helper.getLevel();
                long night = Stargazing.night(level);
                helper.assertFalse(done(player, "adventure/constellation"), "Der Erfolg ist schon da");
                // der Drache: der erste der Nacht – Feuerresistenz bis zum Morgen
                helper.assertTrue(Stargazing.find(player, Constellation.DRAGON), "Der Drache segnet nicht");
                MobEffectInstance fire = player.getEffect(MobEffects.FIRE_RESISTANCE);
                int dawn = Tarot.untilDawn(level);
                helper.assertTrue(fire != null && Math.abs(fire.getDuration() - dawn) <= 2 && fire.isAmbient(),
                        "Der Segen hält nicht bis zum Morgen: " + fire + " statt " + dawn);
                Stargazing.Stargazer gazer = player.getData(Starlore.STARGAZER);
                helper.assertTrue(gazer.has(Constellation.DRAGON) && gazer.count() == 1 && gazer.blessedBy(night) == Constellation.DRAGON,
                        "Der Drache fehlt auf der Karte: " + gazer);
                helper.assertTrue(done(player, "adventure/constellation") && !done(player, "adventure/all_constellations")
                        && !done(player, "adventure/star_hour"), "Falsche Erfolge nach dem ersten Sternbild");
                // die Eule in derselben Nacht: auf die Karte, aber kein zweiter Segen – zwei in einer Nacht: eine Sternstunde
                helper.assertFalse(Stargazing.find(player, Constellation.OWL), "Die Eule segnet in derselben Nacht noch einmal");
                gazer = player.getData(Starlore.STARGAZER);
                helper.assertTrue(gazer.has(Constellation.OWL) && gazer.count() == 2 && gazer.blessedBy(night) == Constellation.DRAGON,
                        "Die Eule fehlt auf der Karte: " + gazer);
                helper.assertTrue(player.getEffect(MobEffects.NIGHT_VISION) == null, "Die Eule segnet doch");
                helper.assertTrue(done(player, "adventure/star_hour"), "Zwei Sternbilder in einer Nacht – keine Sternstunde");
                // noch einmal der Drache: nichts Neues
                helper.assertFalse(Stargazing.find(player, Constellation.DRAGON), "Der Drache segnet zweimal");
                helper.assertTrue(player.getData(Starlore.STARGAZER).count() == 2, "Der Drache zählt doppelt");
                // eine neue Nacht: wieder ein Segen
                player.setData(Starlore.STARGAZER, new Stargazing.Stargazer(gazer.found(), night - 1, Constellation.DRAGON.ordinal()));
                helper.assertTrue(player.getData(Starlore.STARGAZER).blessedBy(night) == null, "Der Segen von gestern gilt noch");
                helper.assertTrue(Stargazing.find(player, Constellation.OWL), "In einer neuen Nacht segnet die Eule nicht");
                helper.assertTrue(player.getEffect(MobEffects.NIGHT_VISION) != null
                        && player.getData(Starlore.STARGAZER).blessedBy(night) == Constellation.OWL, "Der Segen der Eule fehlt");
                // alle achtzehn: der große Erfolg
                helper.assertTrue(Constellation.values().length == 18, "Nicht achtzehn Sternbilder: " + Constellation.values().length);
                for (Constellation c : Constellation.values()) {
                    Stargazing.find(player, c);
                }
                helper.assertTrue(player.getData(Starlore.STARGAZER).count() == Constellation.values().length,
                        "Nicht alle auf der Karte: " + player.getData(Starlore.STARGAZER));
                helper.assertTrue(done(player, "adventure/all_constellations"), "Der Erfolg für alle Sternbilder fehlt");
                // die Strahlkraft: nichts stärker als Stufe I
                for (Constellation c : Constellation.values()) {
                    helper.assertTrue(c.amplifier() == 0, c + " segnet zu stark");
                }
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }

    /** Erst nach zwei Sekunden ruhigem Hinschauen ist ein Sternbild gefunden; wer abschweift, fängt von vorn an. */
    private static void watch(GameTestHelper helper) {
        ServerPlayer player = gazer(helper);
        helper.runAfterDelay(2, () -> {
            try {
                for (int t = 1; t < Stargazing.WATCH_TICKS; t++) {
                    helper.assertFalse(Stargazing.watch(player, Constellation.BEAR), "Schon nach " + t + " Takten gefunden");
                }
                helper.assertTrue(Stargazing.watching(player, Constellation.BEAR) == Stargazing.WATCH_TICKS - 1, "Das Hinschauen zählt nicht");
                // abgeschweift: von vorn
                Stargazing.watch(player, null);
                helper.assertTrue(Stargazing.watching(player, Constellation.BEAR) == 0, "Das Abschweifen setzt nicht zurück");
                for (int t = 1; t < Stargazing.WATCH_TICKS; t++) {
                    Stargazing.watch(player, Constellation.BEAR);
                }
                // ein anderes Sternbild: auch von vorn
                helper.assertFalse(Stargazing.watch(player, Constellation.STAG), "Der Hirsch ist sofort gefunden");
                helper.assertTrue(Stargazing.watching(player, Constellation.STAG) == 1 && !player.getData(Starlore.STARGAZER).has(Constellation.BEAR),
                        "Der Wechsel zählt weiter");
                for (int t = 2; t < Stargazing.WATCH_TICKS; t++) {
                    Stargazing.watch(player, Constellation.STAG);
                }
                helper.assertTrue(Stargazing.watch(player, Constellation.STAG), "Nach zwei Sekunden ist der Hirsch nicht gefunden");
                helper.assertTrue(player.getData(Starlore.STARGAZER).has(Constellation.STAG) && player.getEffect(MobEffects.SPEED) != null,
                        "Der Hirsch fehlt auf der Karte oder segnet nicht");
                // ohne Fernrohr schaut er nicht; mit dem Fernrohr am Auge, wenn es Nacht ist und über ihm nur Himmel (die Werte des Himmels
                // hängen am Ort – fragen muss immer gehen)
                helper.assertFalse(Stargazing.canWatch(player), "Ohne Fernrohr kann er Sterne schauen");
                ServerLevel level = helper.getLevel();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPYGLASS));
                player.startUsingItem(InteractionHand.MAIN_HAND);
                helper.assertTrue(player.isScoping(), "Das Fernrohr ist nicht am Auge");
                boolean night = Stargazing.brightness(level, player.getEyePosition()) >= Stargazing.MIN_BRIGHTNESS;
                boolean open = level.canSeeSky(BlockPos.containing(player.getEyePosition()));
                helper.assertTrue(Stargazing.canWatch(player) == (night && open), "Sterne schauen: Nacht " + night + ", Himmel " + open);
                float angle = Stargazing.starAngle(level, player.getEyePosition());
                helper.assertTrue(angle >= 0.0f && angle < 360.0f, "Falscher Sternenwinkel: " + angle);
                Stargazing.watch(player);
                player.stopUsingItem();
                helper.succeed();
            } finally {
                Stargazing.watch(player, null);
                leave(player);
            }
        });
    }

    private static ItemStack craft(GameTestHelper helper, Item... items) {
        List<ItemStack> grid = new ArrayList<>();
        for (Item item : items) {
            grid.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
        }
        CraftingInput input = CraftingInput.of(2, 2, grid);
        return helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    /** Die Sternkarte: aus Papier, leuchtender Tinte und Amethyst; in der Truhe der Sterndeuter; sie schlägt sich auf. */
    private static void chart(GameTestHelper helper) {
        ItemStack chart = craft(helper, Items.PAPER, Items.GLOW_INK_SAC, Items.AMETHYST_SHARD, Items.PAPER);
        helper.assertTrue(chart.is(Starlore.STAR_CHART.get()) && chart.getCount() == 1, "Kein Rezept für die Sternkarte: " + chart);
        helper.assertTrue(chart.getMaxStackSize() == 1, "Sternkarten stapeln sich");
        // die Truhe der Sterndeuter am Sternensturz (je 200 Truhen)
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(ModLootTables.SITE_FALLEN_STAR_CAMP);
        Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
        int found = 0;
        for (long seed = 0; seed < 200; seed++) {
            LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST);
            for (ItemStack stack : table.getRandomItems(params, seed)) {
                if (stack.is(Starlore.STAR_CHART.get())) {
                    found++;
                }
            }
        }
        helper.assertTrue(found >= 4 && found <= 90, "Sternkarten in 200 Truhen der Sterndeuter: " + found);
        // aufschlagen
        ServerPlayer player = gazer(helper);
        helper.runAfterDelay(2, () -> {
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Starlore.STAR_CHART.get()));
                InteractionResult result = player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
                helper.assertTrue(result.consumesAction(), "Die Sternkarte schlägt sich nicht auf: " + result);
                helper.assertTrue(player.getMainHandItem().is(Starlore.STAR_CHART.get()), "Die Sternkarte ist nach dem Aufschlagen weg");
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }

    /**
     * Der Himmelskalender: In jedem Lauf (achtzehn Nächte) steht jedes Sternbild genau einmal am Himmel, fünf Nächte zeigen zwei, fünf
     * keins, die anderen eins – nie mehr als zwei; um Neumond eher zwei, um Vollmond eher keins; derselbe Samen gibt denselben Himmel, ein
     * anderer einen anderen. Ein erzwungener Himmel gilt für diese Nacht, und das Fernrohr trifft nur, was dort steht.
     */
    private static void nights(GameTestHelper helper) {
        int nights = Stargazing.cycle();
        helper.assertTrue(nights == Constellation.values().length && nights == 18, "Ein Lauf dauert nicht achtzehn Nächte: " + nights);
        List<String> problems = new ArrayList<>();
        double pairLight = 0.0;
        double emptyLight = 0.0;
        int pairNights = 0;
        int emptyNights = 0;
        for (long seed : new long[] {0L, 12345L, -987654321L, helper.getLevel().getSeed()}) {
            for (long run = 0; run < 30; run++) {
                int[] counts = new int[3];
                int union = 0;
                int total = 0;
                for (int i = 0; i < nights; i++) {
                    long night = run * nights + i;
                    int mask = Stargazing.schedule(seed, night);
                    int n = Integer.bitCount(mask);
                    if (n > 2) {
                        problems.add("Nacht " + night + " zeigt " + n);
                        continue;
                    }
                    if (mask != Stargazing.schedule(seed, night)) {
                        problems.add("Nacht " + night + " ist nicht immer gleich");
                    }
                    counts[n]++;
                    union |= mask;
                    total += n;
                    double light = Math.abs(4 - Math.floorMod(night, 8)) / 4.0;
                    if (n == 2) {
                        pairLight += light;
                        pairNights++;
                    } else if (n == 0) {
                        emptyLight += light;
                        emptyNights++;
                    }
                }
                if (counts[0] != Stargazing.PAIRS || counts[2] != Stargazing.PAIRS || counts[1] != nights - 2 * Stargazing.PAIRS) {
                    problems.add("Lauf " + run + ": " + counts[0] + "/" + counts[1] + "/" + counts[2] + " Nächte mit 0/1/2");
                }
                if (union != Stargazing.ALL || total != nights) {
                    problems.add("Lauf " + run + ": nicht jedes genau einmal (" + Integer.bitCount(union) + ", " + total + ")");
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), "Der Kalender: " + problems.subList(0, Math.min(4, problems.size())));
        // um Neumond eher zwei, um Vollmond eher keins
        double pair = pairLight / Math.max(1, pairNights);
        double empty = emptyLight / Math.max(1, emptyNights);
        helper.assertTrue(pair + 0.2 < empty, "Der Mond zählt nicht: zwei bei " + pair + ", keins bei " + empty);
        // ein anderer Samen, ein anderer Himmel
        int same = 0;
        for (long night = 0; night < 36; night++) {
            if (Stargazing.schedule(1L, night) == Stargazing.schedule(2L, night)) {
                same++;
            }
        }
        helper.assertTrue(same < 30, "Zwei Welten, derselbe Himmel: " + same + " von 36 Nächten gleich");
        // heute Nacht: der Kalender dieser Welt – oder, was erzwungen ist; das Fernrohr trifft nur, was am Himmel steht
        ServerLevel level = helper.getLevel();
        try {
            Stargazing.force(level, -1);
            helper.assertTrue(Stargazing.tonight(level) == Stargazing.schedule(level.getSeed(), Stargazing.night(level)),
                    "Heute Nacht gilt nicht der Kalender");
            Stargazing.force(level, Constellation.WHALE.bit());
            helper.assertTrue(Stargazing.tonight(level) == Constellation.WHALE.bit(), "Der erzwungene Himmel gilt nicht");
            int mask = Stargazing.tonight(level);
            Vec3 whale = vec(Stargazing.direction(Constellation.WHALE, Constellation.WHALE.hour()));
            Vec3 dragon = vec(Stargazing.direction(Constellation.DRAGON, Constellation.DRAGON.hour()));
            helper.assertTrue(Stargazing.aimed(whale, Constellation.WHALE.hour(), mask) == Constellation.WHALE, "Der Wal wird nicht getroffen");
            helper.assertTrue(Stargazing.aimed(dragon, Constellation.DRAGON.hour(), mask) == null, "Der Drache wird getroffen, obwohl er fehlt");
            helper.assertTrue(Stargazing.aimed(dragon, Constellation.DRAGON.hour()) == Constellation.DRAGON, "Unter allen fehlt der Drache");
            helper.assertTrue(Stargazing.of(Constellation.WHALE.bit() | Constellation.HARP.bit())
                    .equals(List.of(Constellation.WHALE, Constellation.HARP)), "Die Liste der Sternbilder stimmt nicht");
            Stargazing.force(level, 0);
            helper.assertTrue(Stargazing.tonight(level) == 0 && Stargazing.aimed(whale, Constellation.WHALE.hour(), 0) == null,
                    "Ein leerer Himmel zeigt doch etwas");
        } finally {
            Stargazing.force(level, -1);
        }
        // die neuen segnen sanft: nichts über Stufe I, jedes ein anderer Segen
        java.util.Set<Object> blessings = new java.util.HashSet<>();
        for (Constellation c : Constellation.values()) {
            blessings.add(c.blessing());
        }
        helper.assertTrue(blessings.size() == Constellation.values().length, "Zwei Sternbilder segnen gleich");
        helper.succeed();
    }
}
