package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import io.github.sirschrolli.kingdomsatwar.registry.Expeditions;
import io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionLeg;
import io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionTrails;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.ExpeditionCamp;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die verschollene Expedition (3.3.10): Alle vier Lager entstehen mit ihrer Truhe (in den ersten drei das Kartenblatt der nächsten
 * Etappe, in den Lagern 2 und 3 und im letzten Aldrics Tagebuch; im Basislager liegt es auf dem Lesepult), das Grab im dritten trägt ein
 * Schild. Die Spur: vier Lager, jede Etappe gut 170 bis 230 Blöcke (notfalls kürzer), immer gleich geplant; ein entziffertes Kartenblatt
 * ist eine Karte mit dem X am nächsten Lager, und sobald dessen Gelände geladen ist, steht es da. In Aldrics Truhe liegt immer genau ein
 * Bruchstück der Krone.
 */
final class ExpeditionGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAMPS =
            ModGameTests.TEST_FUNCTIONS.register("expedition_camps", () -> ExpeditionGameTests::camps);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRAIL =
            ModGameTests.TEST_FUNCTIONS.register("expedition_trail", () -> ExpeditionGameTests::trail);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT =
            ModGameTests.TEST_FUNCTIONS.register("expedition_loot", () -> ExpeditionGameTests::loot);

    private ExpeditionGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(CAMPS, TRAIL, LOOT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Eine Wiese fern der anderen Tests: Gras obenauf (y = origin.y - 1), darunter Erde, darüber Luft; die Chunks bleiben geladen. */
    private static List<long[]> meadow(ServerLevel level, BlockPos origin, int reach) {
        List<long[]> forced = new ArrayList<>();
        for (int cx = (origin.getX() - reach) >> 4; cx <= (origin.getX() + reach) >> 4; cx++) {
            for (int cz = (origin.getZ() - reach) >> 4; cz <= (origin.getZ() + reach) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
                level.getChunk(cx, cz);
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -10; dy <= 12; dy++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), 2 | 16);
                }
            }
        }
        for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(origin).inflate(reach + 2, 16, reach + 2),
                e -> !(e instanceof ServerPlayer))) {
            entity.discard();
        }
        return forced;
    }

    private static void release(ServerLevel level, List<long[]> forced) {
        for (long[] c : forced) {
            level.setChunkForced((int) c[0], (int) c[1], false);
        }
    }

    private static void build(ServerLevel level, SitePiece piece, BlockPos origin) {
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(origin), origin);
    }

    /** Alle Blockdaten einer Art im Bereich. */
    private static <T extends BlockEntity> List<T> all(ServerLevel level, BoundingBox box, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (type.isInstance(be)) {
                out.add(type.cast(be));
            }
        }
        return out;
    }

    /** Ein Tagebuch dieses Lagers (Titel und Zahl der Seiten). */
    private static boolean diary(ItemStack stack, int stage) {
        WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        return stack.is(Items.WRITTEN_BOOK) && book != null && book.pages().size() == ExpeditionCamp.PAGES[stage - 1]
                && name != null && name.getContents() instanceof TranslatableContents t && t.getKey().equals("book.kingdomsatwar.expedition." + stage + ".title");
    }

    // =====================================================================================
    // Die Lager
    // =====================================================================================

    private static void camps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<long[]> forced = new ArrayList<>();
        BlockPos trailOrigin = new BlockPos(76_000, 120, 76_000);
        long trailSeed = 0x3310L;
        String[] names = {"Basislager", "Lager im Regen", "Lager in Eile", "letztes Lager"};
        for (int stage = ExpeditionCamp.BASE; stage <= ExpeditionCamp.LAST; stage++) {
            BlockPos o = new BlockPos(76_000 + (stage - 1) * 48, 120, 76_000);
            forced.addAll(meadow(level, o, 20));
            SitePiece piece = ExpeditionCamp.piece(o, trailSeed + stage, stage, trailOrigin, trailSeed);
            build(level, piece, o);
            BoundingBox area = ExpeditionCamp.area(piece);
            String name = names[stage - 1];
            List<ChestBlockEntity> chests = all(level, area, ChestBlockEntity.class);
            if (chests.size() != 1) {
                problems.add(name + ": " + chests.size() + " Truhen");
                continue;
            }
            ChestBlockEntity chest = chests.getFirst();
            ResourceKey<LootTable> expected = stage == ExpeditionCamp.LAST ? ModLootTables.SITE_EXPEDITION_LAST : ModLootTables.SITE_EXPEDITION;
            if (!expected.equals(chest.getLootTable())) {
                problems.add(name + ": Beute " + chest.getLootTable());
            }
            // (das Öffnen zieht die Beute; was schon darin lag, bleibt)
            boolean note = false;
            boolean book = false;
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                ItemStack stack = chest.getItem(slot);
                ExpeditionLeg leg = stack.get(Expeditions.LEG.get());
                if (stack.is(Expeditions.EXPEDITION_NOTE.get()) && leg != null && leg.leg() == stage && leg.origin().equals(trailOrigin)
                        && leg.seed() == trailSeed) {
                    note = true;
                }
                book |= diary(stack, stage);
            }
            if (note != (stage < ExpeditionCamp.LAST)) {
                problems.add(name + ": Kartenblatt " + (note ? "da, sollte fehlen" : "fehlt"));
            }
            if (stage == ExpeditionCamp.BASE) {
                List<LecternBlockEntity> lecterns = all(level, area, LecternBlockEntity.class);
                if (lecterns.size() != 1 || !lecterns.getFirst().hasBook() || !diary(lecterns.getFirst().getBook(), stage)) {
                    problems.add(name + ": kein Tagebuch auf dem Lesepult");
                }
                if (book) {
                    problems.add(name + ": das Tagebuch liegt in der Truhe statt auf dem Pult");
                }
            } else if (!book) {
                problems.add(name + ": kein Tagebuch in der Truhe");
            }
            if (stage == ExpeditionCamp.HASTE) {
                List<SignBlockEntity> signs = all(level, area, SignBlockEntity.class);
                if (signs.size() != 1 || !(signs.getFirst().getText(SignTextSlot.FRONT).getMessages(false).get(1).getContents()
                        instanceof TranslatableContents t && t.getKey().equals("sign.kingdomsatwar.expedition.grave.1"))) {
                    problems.add(name + ": kein Schild am Grab");
                }
            }
            int canvas = 0;
            for (BlockPos pos : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                BlockState state = level.getBlockState(pos);
                canvas += state.is(net.minecraft.tags.BlockTags.WOOL) || state.getBlock() instanceof net.minecraft.world.level.block.StairBlock ? 1 : 0;
            }
            if (stage < ExpeditionCamp.LAST && canvas < 8) {
                problems.add(name + ": kein Zelt (" + canvas + ")");
            }
            KingdomsAtWar.LOGGER.info("[Test] Expedition {}: Leinwand {}", name, canvas);
        }
        release(level, forced);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Die Spur
    // =====================================================================================

    private static void trail(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        BlockPos origin = new BlockPos(77_000, 120, 77_000);
        long seed = 0x3310_0001L;
        List<BlockPos> plan = ExpeditionTrails.plan(level, origin, seed);
        if (plan.size() != ExpeditionTrails.CAMPS || !plan.equals(ExpeditionTrails.plan(level, origin, seed))) {
            helper.fail("die Spur ist nicht immer dieselbe: " + plan);
            return;
        }
        for (int i = 1; i < plan.size(); i++) {
            double dx = plan.get(i).getX() - plan.get(i - 1).getX();
            double dz = plan.get(i).getZ() - plan.get(i - 1).getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 110 || d > ExpeditionTrails.MAX_LEG + 15) {
                problems.add("Etappe " + i + ": " + Math.round(d) + " Blöcke");
            }
        }
        // das erste Kartenblatt entziffern: eine Karte mit dem X am zweiten Lager, die Spur ist aufgenommen
        ItemStack map = ExpeditionTrails.decipher(level, new ExpeditionLeg(origin, seed, 1));
        var name = map.get(DataComponents.ITEM_NAME);
        if (!map.is(Items.FILLED_MAP) || name == null || !(name.getContents() instanceof TranslatableContents t
                && t.getKey().equals("item.kingdomsatwar.map.expedition.2"))) {
            problems.add("keine Karte zum zweiten Lager: " + map + " " + name);
        }
        BlockPos second = plan.get(1);
        MapDecorations decorations = map.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY);
        if (decorations.decorations().values().stream().noneMatch(e -> e.type().value() == MapDecorationTypes.RED_X.value()
                && (int) e.x() == second.getX() && (int) e.z() == second.getZ())) {
            problems.add("das rote X sitzt nicht am zweiten Lager " + second + ": " + decorations);
        }
        ExpeditionTrails.Trail registered = ExpeditionTrails.of(level).find(origin);
        if (registered == null || !registered.camps().get(0).built() || registered.camps().get(1).built()) {
            problems.add("die Spur ist nicht (richtig) aufgenommen: " + registered);
        }
        if (!problems.isEmpty()) {
            ExpeditionTrails.forget(level, origin);
            helper.fail(String.join("; ", problems));
            return;
        }
        // sobald das Gelände am zweiten Lager geladen ist, steht es da – mit dem nächsten Kartenblatt
        BlockPos at = new BlockPos(second.getX(), 120, second.getZ());
        List<long[]> forced = meadow(level, at, 26);
        helper.runAfterDelay(60, () -> {
            ExpeditionTrails.Trail now = ExpeditionTrails.of(level).find(origin);
            boolean built = now != null && now.camps().get(1).built() && !now.camps().get(2).built();
            boolean note = false;
            for (ChestBlockEntity chest : all(level, new BoundingBox(at.getX() - 12, at.getY() - 2, at.getZ() - 12, at.getX() + 12,
                    at.getY() + 6, at.getZ() + 12), ChestBlockEntity.class)) {
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    ExpeditionLeg leg = chest.getItem(slot).get(Expeditions.LEG.get());
                    note |= leg != null && leg.leg() == 2 && leg.origin().equals(origin);
                }
            }
            ExpeditionTrails.forget(level, origin);
            release(level, forced);
            helper.assertTrue(built, "das zweite Lager wurde nicht gebaut: " + now);
            helper.assertTrue(note, "im zweiten Lager liegt kein Kartenblatt zum dritten");
            helper.succeed();
        });
    }

    // =====================================================================================
    // Aldrics Truhe
    // =====================================================================================

    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,
                net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)))).create(LootContextParamSets.CHEST);
        LootTable last = level.getServer().reloadableRegistries().getLootTable(ModLootTables.SITE_EXPEDITION_LAST);
        LootTable supplies = level.getServer().reloadableRegistries().getLootTable(ModLootTables.SITE_EXPEDITION);
        int crystals = 0;
        for (int i = 0; i < 300; i++) {
            int fragments = 0;
            for (ItemStack stack : last.getRandomItems(params, 0x3310L + i)) {
                for (var fragment : Archaeology.fragments()) {
                    fragments += stack.is(fragment.get()) ? stack.getCount() : 0;
                }
                crystals += stack.is(io.github.sirschrolli.kingdomsatwar.registry.ModItems.HEART_CRYSTAL.get()) ? 1 : 0;
            }
            helper.assertTrue(fragments == 1, "Aldrics Truhe: " + fragments + " Bruchstücke (Wurf " + i + ")");
            for (ItemStack stack : supplies.getRandomItems(params, 0x3310L + i)) {
                for (var fragment : Archaeology.fragments()) {
                    helper.assertFalse(stack.is(fragment.get()), "ein Bruchstück bei den Vorräten");
                }
            }
        }
        helper.assertTrue(crystals < 60, "zu viele Herzkristalle: " + crystals + " in 300");
        helper.succeed();
    }
}
