package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.MimicLairs;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.magic.SpellTabletItem;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.BuriedTreasurePieces;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zu Version 1.1.4: Mimiken lauern nur in Bauwerken, genau dort, wo eine Truhe stand; Soldaten greifen Creeper an und weichen der Lunte aus;
 * Zaubertafeln liegen so gut wie nie in einer Truhe.
 */
final class Fix114GameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHEST =
            ModGameTests.TEST_FUNCTIONS.register("fix114_mimic_chest", () -> Fix114GameTests::mimicChest);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLACES =
            ModGameTests.TEST_FUNCTIONS.register("fix114_mimic_places", () -> Fix114GameTests::mimicPlaces);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SWORD =
            ModGameTests.TEST_FUNCTIONS.register("fix114_creeper_sword", () -> Fix114GameTests::creeperSword);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOW =
            ModGameTests.TEST_FUNCTIONS.register("fix114_creeper_bow", () -> Fix114GameTests::creeperBow);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HEAVY =
            ModGameTests.TEST_FUNCTIONS.register("fix114_creeper_heavy", () -> Fix114GameTests::creeperHeavy);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLETS =
            ModGameTests.TEST_FUNCTIONS.register("fix114_tablets", () -> Fix114GameTests::tablets);

    private Fix114GameTests() {}

    static void init() {}

    /** Jeder in einem eigenen Durchgang und auf einem großen Platz: Kein fremder Spieler sieht hin, und niemand steht im Weg. */
    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, CHEST, "fix114_mimic_chest", 400);
        TownGameTests.own(event, PLACES, "fix114_mimic_places", 200);
        TownGameTests.own(event, SWORD, "fix114_creeper_sword", 2400);
        TownGameTests.own(event, BOW, "fix114_creeper_bow", 2400);
        TownGameTests.own(event, HEAVY, "fix114_creeper_heavy", 2400);
        TownGameTests.own(event, TABLETS, "fix114_tablets", 100);
    }

    // =====================================================================================
    // Mimiken
    // =====================================================================================

    /** Die Beute der Truhen hier (nicht die der Kammern mit einem Spawner: Die gehören zu keinem Bauwerk). */
    static final net.minecraft.resources.ResourceKey<LootTable> LOOT = BuiltInLootTables.STRONGHOLD_CORRIDOR;

    private static ChestBlockEntity chest(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos);
        chest.setLootTable(LOOT, 7L);
        return chest;
    }

    static ChestBlockEntity chest(ServerLevel level, BlockPos pos) {
        return chest(level, pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
    }

    /** Bleibt die Truhe eine Truhe, mit ihrer Beute? */
    private static boolean honest(ServerLevel level, ChestBlockEntity chest) {
        return MimicLairs.lurk(level, chest, 1.0) == null && untouched(level, chest);
    }

    static boolean untouched(ServerLevel level, ChestBlockEntity chest) {
        return level.getBlockEntity(chest.getBlockPos()) == chest && level.getBlockState(chest.getBlockPos()).is(Blocks.CHEST);
    }

    /**
     * Aus der Truhe wird an derselben Stelle eine Mimik, die genauso dasteht, mit der Beute im Bauch – aber nicht vor aller Augen, nicht neben
     * jemandem, nicht neben einer anderen Mimik und nicht aus einer leeren, doppelten, verbauten oder überfluteten. Gezähmt trägt sie die Beute in
     * sich; im friedlichen Spiel steht dort wieder die Truhe.
     */
    private static void mimicChest(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        // er steht im Westen und schaut fort: Die Truhen hinter ihm sieht er nicht
        Vec3 stand = helper.absoluteVec(new Vec3(8.5, y, 24.5));
        ServerPlayer player = Fix11WesenGameTests.player(helper, "test-mimic-chest", stand, 90.0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT, 64));
        BlockPos at = helper.absolutePos(new BlockPos(24, y, 24));
        BlockPos other = helper.absolutePos(new BlockPos(40, y, 24));
        Mimic[] mimic = {null};
        Difficulty before = level.getDifficulty();
        boolean[] back = {false};
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            mimic[0] = MimicLairs.lurk(level, chest(level, at), 6.0);
            helper.assertTrue(mimic[0] != null, "aus der Truhe wird keine Mimik");
            helper.assertTrue(mimic[0].isDisguised() && at.equals(mimic[0].blockPosition()) && level.getBlockState(at).isAir(),
                    "sie steht nicht als Truhe dort, wo die Truhe stand, sondern bei " + mimic[0].blockPosition() + " statt " + at);
            helper.assertTrue(Math.abs(Mth.wrapDegrees(mimic[0].getYRot() - Direction.EAST.toYRot())) < 1.0f,
                    "sie schaut nicht wie die Truhe (" + mimic[0].getYRot() + " Grad)");
            helper.assertTrue(mimic[0].belly() == LOOT && !mimic[0].removeWhenFarAway(1.0E6),
                    "sie hat die Beute der Truhe nicht oder verschwindet mit ihr");
            ChestBlockEntity next = chest(level, at.offset(4, 0, 0));
            helper.assertTrue(MimicLairs.lurk(level, next, 6.0) == null && untouched(level, next), "neben einer Mimik lauert gleich die nächste");
            helper.assertTrue(honest(level, chest(level, helper.absolutePos(new BlockPos(13, y, 24)))), "sie entsteht fünf Blöcke neben einem Spieler");
            ChestBlockEntity empty = chest(level, helper.absolutePos(new BlockPos(24, y, 32)));
            empty.setLootTable(null);
            helper.assertTrue(honest(level, empty), "auch aus einer leeren Truhe wird eine Mimik");
            BlockPos built = helper.absolutePos(new BlockPos(28, y, 32));
            level.setBlock(built.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(honest(level, chest(level, built)), "auch aus einer Truhe, die gar nicht aufginge, wird eine Mimik");
            BlockPos twin = helper.absolutePos(new BlockPos(32, y, 32));
            BlockState half = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
            ChestBlockEntity left = chest(level, twin, half.setValue(ChestBlock.TYPE, ChestType.LEFT));
            chest(level, twin.east(), half.setValue(ChestBlock.TYPE, ChestType.RIGHT));
            helper.assertTrue(honest(level, left), "auch aus einer halben Doppeltruhe wird eine Mimik");
            helper.assertTrue(honest(level, chest(level, helper.absolutePos(new BlockPos(38, y, 32)), half.setValue(ChestBlock.WATERLOGGED, true))),
                    "auch aus einer Truhe unter Wasser wird eine Mimik");
            // jetzt sieht er hin
            ChestBlockEntity watched = chest(level, helper.absolutePos(new BlockPos(22, y, 18)));
            player.teleportTo(level, stand.x, stand.y, stand.z, java.util.Set.of(), -90.0f, 0.0f, true);
            helper.assertTrue(honest(level, watched), "sie entsteht vor den Augen eines Spielers");
            player.teleportTo(level, stand.x, stand.y, stand.z, java.util.Set.of(), 90.0f, 0.0f, true);
            // gezähmt: Die Beute der Truhe liegt in ihr
            for (int i = 0; i < 64 && !mimic[0].isTame(); i++) {
                mimic[0].mobInteract(player, InteractionHand.MAIN_HAND);
            }
            helper.assertTrue(mimic[0].isTame() && mimic[0].belly() == null && !mimic[0].pack().isEmpty(), "gezähmt trägt sie die Beute der Truhe nicht in sich");
            mimic[0].discard();
            // im friedlichen Spiel steht dort wieder die Truhe
            helper.assertTrue(MimicLairs.lurk(level, chest(level, other), 6.0) != null, "aus der zweiten Truhe wird keine Mimik");
            level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
        }).thenIdle(4).thenExecute(() -> {
            back[0] = level.getBlockEntity(other) instanceof ChestBlockEntity chest && chest.getLootTable() == LOOT
                    && level.getBlockState(other).getValue(ChestBlock.FACING) == Direction.EAST;
            level.getServer().setDifficulty(before, true);
            Fix11WesenGameTests.leave(player);
            helper.assertTrue(back[0], "im friedlichen Spiel kommt die Truhe nicht wieder: " + level.getBlockState(other));
        }).thenSucceed();
    }

    /** Die Stellen {@code places} liegen in einem Bauwerk der Art {@code structure}. */
    static void mark(ServerLevel level, Structure structure, BlockPos... places) {
        ChunkPos home = ChunkPos.containing(places[0]);
        List<StructurePiece> pieces = new ArrayList<>();
        for (BlockPos at : places) {
            pieces.add(new BuriedTreasurePieces.BuriedTreasurePiece(at));
            level.getChunkAt(at).addReferenceForStructure(structure, home.pack());
        }
        level.getChunkAt(places[0]).setStartForStructure(structure, new StructureStart(structure, home, 0, new PiecesContainer(pieces)));
    }

    static void unmark(ServerLevel level, Structure structure, BlockPos... places) {
        level.getChunkAt(places[0]).setStartForStructure(structure, StructureStart.INVALID_START);
        for (BlockPos at : places) {
            var chunk = level.getChunkAt(at);
            Map<Structure, it.unimi.dsi.fastutil.longs.LongSet> references = new HashMap<>(chunk.getAllReferences());
            references.remove(structure);
            chunk.setAllReferences(references);
        }
    }

    /**
     * Von selbst erscheint in keiner Gegend mehr eine Mimik. Im Freien und in einem Dorf bleibt jede Truhe eine Truhe; in einem Hügelgrab wird aus der,
     * die es treffen soll, eine Mimik – und nur aus der.
     */
    private static void mimicPlaces(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        level.registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(biome -> {
            MobSpawnSettings spawns = biome.value().getModifiedEnvironmentAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS,
                    EnvironmentAttributes.NATURAL_MOB_SPAWNS.defaultValue());
            helper.assertTrue(spawns.getMobsToSpawn(Legends.MIMIC.get().getCategory()).unwrap().stream()
                    .noneMatch(w -> w.value().type() == Legends.MIMIC.get()), "In " + biome.key().identifier() + " erscheint die Mimik noch von selbst");
        });
        int y = TownGameTests.ground(helper);
        BlockPos lair = null;
        BlockPos plain = null;
        int hits = 0;
        for (int x = 20; x < 44; x++) {
            for (int z = 4; z < 44; z++) {
                BlockPos at = helper.absolutePos(new BlockPos(x, y, z));
                if (MimicLairs.chosen(level, at)) {
                    hits++;
                    lair = lair == null ? at : lair;
                } else if (lair != null && plain == null && !at.closerThan(lair, 3.0)) {
                    plain = at;
                }
            }
        }
        helper.assertTrue(lair != null && plain != null && hits > 190 && hits < 290, "statt jeder vierten Truhe trifft es " + hits + " von 960");
        BlockPos[] both = {lair, plain};
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Structure village = structures.getValue(ModStructures.VAMPIRE_VILLAGE);
        Structure barrow = structures.getValue(ModStructures.site(SiteKind.BARROW));
        helper.assertTrue(village != null && barrow != null, "Vampirdorf oder Hügelgrab fehlt unter den Bauwerken");
        ServerPlayer player = Fix11WesenGameTests.player(helper, "test-mimic-places", helper.absoluteVec(new Vec3(8.5, y, 24.5)), 90.0f);
        try {
            ChestBlockEntity first = chest(level, both[0]);
            ChestBlockEntity second = chest(level, both[1]);
            MimicLairs.search(level, player);
            helper.assertTrue(untouched(level, first) && untouched(level, second), "auch im Freien wird aus einer Truhe eine Mimik");
            mark(level, village, both);
            MimicLairs.search(level, player);
            boolean calm = untouched(level, first) && untouched(level, second);
            unmark(level, village, both);
            helper.assertTrue(calm, "auch in einem Dorf wird aus einer Truhe eine Mimik");
            mark(level, barrow, both);
            MimicLairs.search(level, player);
            unmark(level, barrow, both);
            List<Mimic> mimics = level.getEntitiesOfClass(Mimic.class, new AABB(both[0]));
            helper.assertTrue(mimics.size() == 1 && mimics.getFirst().isDisguised() && level.getBlockState(both[0]).isAir(),
                    "im Hügelgrab lauert keine Mimik (" + mimics.size() + ")");
            helper.assertTrue(untouched(level, second), "im Hügelgrab wird aus jeder Truhe eine Mimik");
            mimics.forEach(net.minecraft.world.entity.Entity::discard);
        } finally {
            Fix11WesenGameTests.leave(player);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Soldaten gegen Creeper
    // =====================================================================================

    private static void creeperSword(GameTestHelper helper) {
        creeper(helper, SoldierType.SWORDSMAN);
    }

    private static void creeperBow(GameTestHelper helper) {
        creeper(helper, SoldierType.ARCHER);
    }

    /** Der langsamste von allen: Auch er kommt zum Hieb und trotzdem rechtzeitig fort. */
    private static void creeperHeavy(GameTestHelper helper) {
        creeper(helper, SoldierType.MAN_AT_ARMS);
    }

    /** Ein einzelner Soldat nimmt es mit einem Creeper auf: Er greift ihn an, weicht der Lunte aus und erledigt ihn, bevor er in die Luft geht. */
    private static void creeper(GameTestHelper helper, SoldierType type) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        Vec3 at = helper.absoluteVec(new Vec3(24.5, y, 16.5));
        soldier.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(soldier.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        level.addFreshEntity(soldier);
        Creeper creeper = helper.spawn(ModEntities.CREEPER.get(), new BlockPos(24, y, 28));
        creeper.setPersistenceRequired();
        // (ohne die besonderen Angriffe des Kriechers: Hier geht es um die Lunte)
        Combat.setStyle(creeper, new Style(Temper.LAUERND, List.of(), 1.0f));
        Combat.pause(creeper, 1_000_000);
        boolean[] seen = {false, false};
        float[] fuse = {0.0f};
        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (creeper.isAlive()) {
                ticks[0]++;
                seen[0] |= soldier.getTarget() == creeper;
                fuse[0] = Math.max(fuse[0], creeper.getSwelling(1.0f));
            } else {
                seen[1] |= creeper.isRemoved() && creeper.getHealth() > 0.0f;
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!creeper.isAlive(), "der Creeper lebt noch: " + creeper.getHealth() + " Leben, Lunte bis "
                        + fuse[0] + ", " + (seen[0] ? "er wird bekämpft" : "der Soldat beachtet ihn nicht")))
                .thenIdle(1)
                .thenExecute(() -> {
                    KingdomsAtWar.LOGGER.info("[Test] {} gegen Creeper: {} Ticks, Lunte bis {}, Leben {} von {}, gesprengt {}", type.id(), ticks[0],
                            fuse[0], soldier.getHealth(), soldier.getMaxHealth(), seen[1]);
                    helper.assertTrue(seen[0], "der Soldat nimmt den Creeper nicht ins Visier");
                    helper.assertTrue(!seen[1], "der Creeper ist in die Luft gegangen, statt vorher zu fallen");
                    helper.assertTrue(soldier.isAlive() && soldier.getHealth() > soldier.getMaxHealth() * 0.5f, "der Soldat ist schwer verletzt: "
                            + soldier.getHealth() + " von " + soldier.getMaxHealth());
                    soldier.discard();
                    creeper.discard();
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Zaubertafeln
    // =====================================================================================

    /**
     * In jeder Truhentabelle, in der Zaubertafeln stehen, haben sie ihren eigenen Griff, und der gelingt nur mit 0,0001 %. (Die Erzmagier lassen
     * ihre weiterhin fallen, siehe {@link BossLootGameTests}.)
     */
    private static void tablets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        int[] pools = {0};
        level.getServer().getResourceManager().listResources("loot_table", id -> id.getPath().endsWith(".json")
                && !id.getPath().startsWith("loot_table/entities/")).forEach((id, file) -> {
            try (var reader = file.openAsReader()) {
                JsonObject table = JsonParser.parseReader(reader).getAsJsonObject();
                if (!table.has("pools")) {
                    return;
                }
                for (JsonElement element : table.getAsJsonArray("pools")) {
                    if (element.toString().contains("_spell_tablet\"")) {
                        pools[0]++;
                        JsonObject pool = element.getAsJsonObject();
                        JsonObject when = pool.has("condition") ? pool.getAsJsonObject("condition") : new JsonObject();
                        if (!when.toString().contains("random_chance") || Math.abs(when.get("chance").getAsDouble() - 1.0E-6) > 1.0E-9
                                || pool.get("rolls").getAsInt() != 1) {
                            wrong.add(id + " " + when);
                        }
                    }
                }
            } catch (IOException | RuntimeException e) {
                wrong.add("nicht lesbar: " + id + " " + e);
            }
        });
        helper.assertTrue(wrong.isEmpty() && pools[0] == 3, "Zaubertafeln in " + pools[0] + " Truhentabellen, falsch: " + wrong);
        // (mit festen Zahlen gezogen: Der Test geht immer gleich aus)
        for (var key : List.of(ModLootTables.MAGE_TOWER_LIBRARY, ModLootTables.STORM_WATCHTOWER_CHEST, ModLootTables.SUNKEN_GROTTO_CHEST)) {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
            int stacks = 0;
            for (int seed = 1; seed <= 400; seed++) {
                LootParams params = new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO)).create(LootContextParamSets.CHEST);
                for (ItemStack stack : table.getRandomItems(params, seed)) {
                    stacks++;
                    helper.assertFalse(stack.getItem() instanceof SpellTabletItem, "Zaubertafel in " + key.identifier() + " (Zahl " + seed + ")");
                }
            }
            helper.assertTrue(stacks > 400, "fast nichts in " + key.identifier() + ": " + stacks + " Stapel in 400 Truhen");
        }
        helper.succeed();
    }
}
