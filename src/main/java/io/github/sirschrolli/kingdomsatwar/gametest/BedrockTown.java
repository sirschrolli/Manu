package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.entity.merfolk.MermaidProfession;
import io.github.sirschrolli.kingdomsatwar.entity.merfolk.MermaidTrades;
import io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerProfession;
import io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerTrades;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Archaeologist;
import io.github.sirschrolli.kingdomsatwar.entity.villager.DungeonTrader;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageTrades;
import io.github.sirschrolli.kingdomsatwar.trade.MarketPrices;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Kein Test, sondern ein Werkzeug für die Bedrock-Fassung (seit 22. Dezember 2026): Mit {@code -Dkingdomsatwar.siedlung=ORDNER} schreibt
 * „bedrock_town“ alles auf, was die Siedlung auf Bedrock wissen muss:
 * <ul>
 * <li>{@code plans/ART_n.json} – jeder Entwurf jedes Gebäudes: die Blöcke in Baureihenfolge, je Zustand der Palette die vier Drehungen (jede
 * wirklich gebaut und dann abgelesen, so stimmen die Anschlüsse von Zäunen, Scheiben und Treppen), Baustoff je Zustand, Fundament, Hof,
 * Betten, Truhe, Arbeitsplatz, Eingang und benannte Stellen;</li>
 * <li>{@code offers.json} – die Angebote aller Händler (wechselnde Waren in mehreren Spielarten);</li>
 * <li>{@code goods.json} – was ein Gegenstand als Baustoff, als Essen und auf dem Markt wert ist.</li>
 * </ul>
 * Gelesen wird das von {@code bedrock/tools/kaw/town.py}.
 */
final class BedrockTown {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EXPORT =
            ModGameTests.TEST_FUNCTIONS.register("bedrock_town", () -> BedrockTown::export);
    private static final BlockPos ORIGIN = new BlockPos(48008, 140, 52008);
    private static final String[] ANCHORS = {"anvil", "bench", "furnace", "shaft_top", "shaft_bottom", "shaft_entry"};
    /** So viele Spielarten der wechselnden Waren je Händler. */
    private static final int SEEDS = 12;

    private BedrockTown() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(EXPORT.getId(), new FunctionGameTestInstance(EXPORT.key(), new TestData<>(environment, Level.OVERWORLD,
                KingdomsAtWar.id("test_arena"), 1_000_000, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    private static void export(GameTestHelper helper) {
        String folder = System.getProperty("kingdomsatwar.siedlung", "");
        if (folder.isBlank()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        Path out = Path.of(folder);
        List<Runnable> work = new ArrayList<>();
        // (nur die Königsburg: -Dkingdomsatwar.siedlung.nur=royal)
        boolean all = System.getProperty("kingdomsatwar.siedlung.nur", "").isBlank();
        work.add(() -> write(out.resolve("royal.json"), royal(level)));
        for (BuildingType type : all ? BuildingType.standard() : List.<BuildingType>of()) {
            for (int d = 0; d < type.designs(); d++) {
                int design = d;
                work.add(() -> write(out.resolve("plans/" + type.id() + "_" + design + ".json"), plan(level, type, design)));
            }
        }
        if (all) {
            work.add(() -> write(out.resolve("offers.json"), offers(level)));
            work.add(() -> write(out.resolve("goods.json"), goods()));
        }
        int[] next = {0};
        helper.onEachTick(() -> {
            if (next[0] < work.size()) {
                try {
                    work.get(next[0]).run();
                } catch (RuntimeException e) {
                    KingdomsAtWar.LOGGER.error("[Siedlung für Bedrock] Schritt {} geht nicht", next[0], e);
                }
                next[0]++;
            } else if (next[0] == work.size()) {
                next[0]++;
                KingdomsAtWar.LOGGER.info("[Siedlung für Bedrock] fertig: {} Dateien", work.size());
                helper.succeed();
            }
        });
    }

    private static void write(Path file, JsonElement json) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonArray ints(int... values) {
        JsonArray list = new JsonArray();
        for (int v : values) {
            list.add(v);
        }
        return list;
    }

    private static JsonElement at(@Nullable BlockPos p) {
        return p == null ? JsonNull.INSTANCE : ints(p.getX(), p.getY(), p.getZ());
    }

    private static JsonArray all(List<BlockPos> list) {
        JsonArray out = new JsonArray();
        for (BlockPos p : list) {
            out.add(at(p));
        }
        return out;
    }

    // =====================================================================================
    // Baupläne
    // =====================================================================================

    private static JsonObject plan(ServerLevel level, BuildingType type, int design) {
        Blueprint plan = type.blueprint(design);
        List<Blueprint.Entry> blocks = plan.blocks();
        BlockState[][] built = new BlockState[4][blocks.size()];
        for (Rotation rotation : Rotation.values()) {
            BoundingBox box = plan.worldBounds(ORIGIN, rotation).inflatedBy(4);
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    level.getChunk(cx, cz, ChunkStatus.FULL, true);
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                level.setBlock(pos, (pos.getY() < ORIGIN.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            plan.placeAll(level, ORIGIN, rotation);
            for (int i = 0; i < blocks.size(); i++) {
                BlockState there = level.getBlockState(Blueprint.world(ORIGIN, rotation, blocks.get(i).pos()));
                BlockState want = Blueprint.world(blocks.get(i).state(), rotation);
                // (was beim Bauen wieder abfiel, steht im Plan trotzdem so, wie es gedacht ist)
                built[rotation.ordinal()][i] = there.getBlock() == want.getBlock() ? there : want;
            }
        }
        JsonObject root = new JsonObject();
        root.addProperty("type", type.id());
        root.addProperty("design", design);
        Map<String, Integer> palette = new LinkedHashMap<>();
        JsonArray states = new JsonArray();
        JsonArray cells = new JsonArray();
        for (int i = 0; i < blocks.size(); i++) {
            BlockState state = blocks.get(i).state();
            JsonArray four = new JsonArray();
            StringBuilder key = new StringBuilder();
            for (int r = 0; r < 4; r++) {
                String name = BlockStateParser.serialize(built[r][i]);
                four.add(name);
                key.append(name).append('|');
            }
            Integer number = palette.get(key.toString());
            if (number == null) {
                number = palette.size();
                palette.put(key.toString(), number);
                JsonObject entry = new JsonObject();
                entry.add("states", four);
                Material material = Material.of(state);
                entry.addProperty("material", material == null ? -1 : material.ordinal());
                if (state.isAir()) {
                    entry.addProperty("air", true);
                }
                if (state.getBlock() instanceof VegetationBlock) {
                    entry.addProperty("plant", true);
                }
                if (traps(state)) {
                    entry.addProperty("traps", true);
                }
                states.add(entry);
            }
            BlockPos p = blocks.get(i).pos();
            cells.add(p.getX());
            cells.add(p.getY());
            cells.add(p.getZ());
            cells.add(number);
        }
        root.add("palette", states);
        root.add("blocks", cells);
        root.add("footprint", all(plan.footprint()));
        root.add("yard", all(plan.yard()));
        root.addProperty("foundation", BlockStateParser.serialize(plan.foundation()));
        root.add("beds", all(plan.beds()));
        root.add("chest", at(plan.chest()));
        root.add("work", at(plan.workSpot()));
        root.add("entrance", at(plan.entrance()));
        root.add("marks", all(plan.marks()));
        JsonObject anchors = new JsonObject();
        for (String name : ANCHORS) {
            BlockPos none = new BlockPos(999, 999, 999);
            BlockPos p = plan.anchor(name, none);
            if (p != none) {
                anchors.add(name, at(p));
            }
        }
        root.add("anchors", anchors);
        root.add("costs", ints(plan.costs()));
        BoundingBox b = plan.bounds();
        root.add("bounds", ints(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
        KingdomsAtWar.LOGGER.info("[Siedlung für Bedrock] {} {}: {} Blöcke, {} Zustände", type.id(), design, blocks.size(), states.size());
        return root;
    }

    /**
     * Die Königsburg des Dragon Architect, vermessen wie eine eingelesene Schematik: Palette wie bei den Bauplänen (gedreht wird hier nur der
     * Zustand, gebaut wird sie nicht), die Blöcke als Läufe „x y z Nummer Länge“ von West nach Ost, dazu Fundament, Betten und Eingang.
     */
    private static JsonObject royal(ServerLevel level) {
        var castle = io.github.sirschrolli.kingdomsatwar.architect.castle.CastleGenerator.royalCastle();
        var scan = io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.toScan(castle.volume(), castle.ground(), level.registryAccess());
        Map<BlockState, Integer> numbers = new LinkedHashMap<>();
        JsonArray palette = new JsonArray();
        StringBuilder runs = new StringBuilder();
        int blocks = 0;
        for (int y = 0; y < scan.sizeY; y++) {
            for (int z = 0; z < scan.sizeZ; z++) {
                int last = -1;
                int length = 0;
                for (int x = 0; x <= scan.sizeX; x++) {
                    int number = -1;
                    if (x < scan.sizeX && scan.meaningful(x, y, z)) {
                        BlockState state = scan.get(x, y, z);
                        Integer known = numbers.get(state);
                        if (known == null) {
                            known = numbers.size();
                            numbers.put(state, known);
                            palette.add(royalEntry(state));
                        }
                        number = known;
                        blocks++;
                    }
                    if (number != last) {
                        if (last >= 0) {
                            BlockPos from = scan.local(x - length, y, z);
                            runs.append(runs.isEmpty() ? "" : ",").append(from.getX()).append(' ').append(from.getY()).append(' ').append(from.getZ())
                                    .append(' ').append(last).append(' ').append(length);
                        }
                        last = number;
                        length = 0;
                    }
                    length++;
                }
            }
        }
        JsonObject root = new JsonObject();
        root.add("palette", palette);
        root.addProperty("runs", runs.toString());
        JsonArray footprint = new JsonArray();
        for (int z = 0; z < scan.sizeZ; z++) {
            for (int x = 0; x < scan.sizeX; x++) {
                if (scan.footprintColumn(x, z)) {
                    BlockPos p = scan.local(x, scan.ground, z);
                    footprint.add(p.getX());
                    footprint.add(p.getZ());
                }
            }
        }
        root.add("footprint", footprint);
        root.addProperty("foundation", BlockStateParser.serialize(scan.foundation()));
        root.add("beds", all(scan.beds()));
        root.add("entrance", at(scan.entrance()));
        root.add("costs", ints(scan.costs().units()));
        root.addProperty("count", scan.costs().blocks());
        BoundingBox b = scan.localBounds();
        root.add("bounds", ints(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
        KingdomsAtWar.LOGGER.info("[Siedlung für Bedrock] Königsburg: {} Stellen, {} Zustände, {}", blocks, palette.size(), b);
        return root;
    }

    private static JsonObject royalEntry(BlockState state) {
        JsonObject entry = new JsonObject();
        JsonArray four = new JsonArray();
        for (Rotation rotation : Rotation.values()) {
            four.add(BlockStateParser.serialize(state.rotate(rotation)));
        }
        entry.add("states", four);
        Material material = io.github.sirschrolli.kingdomsatwar.architect.BuildRules.material(state);
        entry.addProperty("material", material == null ? -1 : material.ordinal());
        var item = io.github.sirschrolli.kingdomsatwar.architect.BuildRules.precious(state, true);
        if (item != null) {
            entry.addProperty("item", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString());
        }
        if (state.isAir()) {
            entry.addProperty("air", true);
        }
        if (state.getBlock() instanceof VegetationBlock) {
            entry.addProperty("plant", true);
        }
        if (traps(state)) {
            entry.addProperty("traps", true);
        }
        return entry;
    }

    /** Würde dieser Block den Baumeister einschließen (wie {@code Jobs.traps})? */
    private static boolean traps(BlockState state) {
        try {
            var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            return !shape.isEmpty() && shape.max(Direction.Axis.Y) > 0.25;
        } catch (RuntimeException e) {
            return true;
        }
    }

    // =====================================================================================
    // Angebote und Waren
    // =====================================================================================

    private static JsonElement stack(ServerLevel level, ItemStack stack) {
        if (stack.isEmpty()) {
            return JsonNull.INSTANCE;
        }
        DynamicOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
    }

    private static JsonArray list(ServerLevel level, List<Trading.Offer> offers) {
        JsonArray out = new JsonArray();
        for (Trading.Offer o : offers) {
            JsonObject e = new JsonObject();
            e.add("give", stack(level, o.give()));
            e.addProperty("giveCoins", o.giveCoins());
            e.add("get", stack(level, o.get()));
            e.addProperty("getCoins", o.getCoins());
            if (!o.special().isEmpty()) {
                e.addProperty("special", o.special());
            }
            out.add(e);
        }
        return out;
    }

    private static JsonArray seeds(ServerLevel level, int count, LongFunction<List<Trading.Offer>> make) {
        JsonArray out = new JsonArray();
        for (int seed = 0; seed < count; seed++) {
            out.add(list(level, make.apply(seed * 7919L + 17L)));
        }
        return out;
    }

    private static JsonObject offers(ServerLevel level) {
        JsonObject root = new JsonObject();
        JsonObject citizens = new JsonObject();
        for (Profession p : Profession.values()) {
            if (p.trader()) {
                citizens.add(p.id(), list(level, Trading.baseOffers(p)));
            }
        }
        root.add("citizen", citizens);
        JsonObject villagers = new JsonObject();
        for (VillageProfession p : VillageProfession.values()) {
            villagers.add(p.id(), seeds(level, SEEDS, seed -> VillageTrades.offers(p, level.registryAccess(), seed)));
        }
        root.add("villager", villagers);
        root.add("wanderer", seeds(level, 2 * SEEDS, seed -> VillageTrades.traveler(level.registryAccess(), seed)));
        JsonObject inn = new JsonObject();
        for (String kind : new String[] {"pilgrim", "merchant", "mercenary"}) {
            inn.add(kind, seeds(level, SEEDS, seed -> VillageTrades.innTraveler(kind, level.registryAccess(), seed)));
        }
        root.add("traveler", inn);
        JsonObject mermaids = new JsonObject();
        for (MermaidProfession p : MermaidProfession.values()) {
            mermaids.add(p.name().toLowerCase(java.util.Locale.ROOT), seeds(level, SEEDS, seed -> MermaidTrades.offers(p, level.registryAccess(), seed)));
        }
        root.add("mermaid", mermaids);
        root.add("dungeon_trader", list(level, DungeonTrader.offers()));
        root.add("archaeologist", list(level, Archaeologist.offers()));
        JsonObject umbrer = new JsonObject();
        for (UmbrerProfession p : UmbrerProfession.values()) {
            JsonArray variants = new JsonArray();
            for (int seed = 0; seed < SEEDS; seed++) {
                JsonArray offers = new JsonArray();
                for (MerchantOffer o : UmbrerTrades.create(p, level, RandomSource.create(seed * 7919L + 17L))) {
                    JsonObject e = new JsonObject();
                    e.add("a", stack(level, o.getBaseCostA()));
                    e.add("b", stack(level, o.getCostB()));
                    e.add("get", stack(level, o.getResult()));
                    e.addProperty("uses", o.getMaxUses());
                    offers.add(e);
                }
                variants.add(offers);
            }
            umbrer.add(p.name().toLowerCase(java.util.Locale.ROOT), variants);
        }
        root.add("umbrer", umbrer);
        return root;
    }

    /** Je Gegenstand: Einheiten als Baustoff [Holz, Stein, Metall], Nährwert, Marktposten [Stück, Bronze, Warengruppe]. */
    private static JsonObject goods() {
        JsonObject root = new JsonObject();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            JsonObject e = new JsonObject();
            for (Material m : Material.values()) {
                if (m.units(stack) > 0) {
                    e.add("material", ints(m.ordinal(), m.units(stack)));
                }
            }
            int food = TownFood.nutrition(stack);
            if (food > 0) {
                e.addProperty("food", food);
            }
            MarketPrices.Lot lot = MarketPrices.lot(stack);
            MarketPrices.Category category = MarketPrices.category(stack);
            if (lot != null && category != null) {
                e.add("market", ints(lot.count(), lot.bronze(), category.ordinal()));
            }
            if (e.size() > 0) {
                root.add(BuiltInRegistries.ITEM.getKey(item).toString(), e);
            }
        }
        return root;
    }
}
