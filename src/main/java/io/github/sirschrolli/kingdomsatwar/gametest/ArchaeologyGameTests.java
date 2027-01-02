package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Archaeologist;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.DigSite;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.DuneRuin;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Archäologie (3.3.9): Die Ausgrabung entsteht auf Gras, Sand und rotem Sand mit ihren zwölf Fundstellen (zwei davon mit den seltenen
 * Funden), dem Archäologen am Feldtisch, dem Fass im Zelt und einem offenen Schnitt mit Mosaik; jede Dünenruine birgt drei Stellen
 * verdächtigen Sand. Die Funde: Tontafeln mit Titel und Geschichte (alle sechs kommen vor), die vier Bruchstücke der Krone – in
 * einer Grabung selten, in den besonderen Stellen oft –, und mit dem Pinsel kommt wirklich etwas heraus. Aus den vier Bruchstücken
 * wird die Krone (auf dem Kopf zu tragen); der Archäologe kauft Tontafeln an.
 */
final class ArchaeologyGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE =
            ModGameTests.TEST_FUNCTIONS.register("dig_site", () -> ArchaeologyGameTests::site);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FINDS =
            ModGameTests.TEST_FUNCTIONS.register("dig_site_finds", () -> ArchaeologyGameTests::finds);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROWN =
            ModGameTests.TEST_FUNCTIONS.register("dig_site_crown", () -> ArchaeologyGameTests::crown);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRADER =
            ModGameTests.TEST_FUNCTIONS.register("dig_site_archaeologist", () -> ArchaeologyGameTests::archaeologist);

    private ArchaeologyGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SITE, FINDS, CROWN, TRADER)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Stück Land fern der anderen Tests: {@code top} obenauf (y = origin.y - 1), darunter {@code fill}, darüber Luft. */
    private static List<long[]> ground(ServerLevel level, BlockPos origin, int reach, BlockState top, BlockState fill) {
        List<long[]> forced = new ArrayList<>();
        for (int cx = (origin.getX() - reach) >> 4; cx <= (origin.getX() + reach) >> 4; cx++) {
            for (int cz = (origin.getZ() - reach) >> 4; cz <= (origin.getZ() + reach) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -14; dy <= 12; dy++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? top : fill, 2 | 16);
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

    /** Baut ein Bauwerk wie die Weltgenerierung (alle Chunks auf einmal, in voller Höhe). */
    private static void build(ServerLevel level, SitePiece piece, BlockPos origin) {
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(origin), origin);
    }

    /** Wie viele Fundstellen (verdächtiger Sand oder Kies) mit welcher Beute im Bereich liegen. */
    private static Map<String, Integer> brushables(ServerLevel level, BoundingBox box) {
        Map<String, Integer> out = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof BrushableBlockEntity be) {
                String loot = be.saveWithoutMetadata(level.registryAccess()).getStringOr("LootTable", "");
                out.merge(loot, 1, Integer::sum);
            }
        }
        return out;
    }

    private static int containers(ServerLevel level, BoundingBox box, ResourceKey<LootTable> loot) {
        return DeepLairGameTests.countIn(level, box, be -> be instanceof RandomizableContainer c && loot.equals(c.getLootTable()));
    }

    private static int count(ServerLevel level, BoundingBox box, java.util.function.Predicate<BlockState> test) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (test.test(level.getBlockState(pos))) {
                n++;
            }
        }
        return n;
    }

    // =====================================================================================
    // Die Ausgrabung
    // =====================================================================================

    private static void site(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<long[]> forced = new ArrayList<>();
        String[] names = {"Gras", "Sand", "roter Sand"};
        BlockState[][] lands = {
                {Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState()},
                {Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState()},
                {Blocks.RED_SAND.defaultBlockState(), Blocks.RED_SANDSTONE.defaultBlockState()}};
        String common = ModLootTables.DIG_SITE.identifier().toString();
        String rare = ModLootTables.DIG_SITE_RARE.identifier().toString();
        List<BoundingBox> areas = new ArrayList<>();
        List<BlockPos> origins = new ArrayList<>();
        for (int ground = 0; ground < 3; ground++) {
            BlockPos o = new BlockPos(74_000 + ground * 64, 120, 74_000);
            forced.addAll(ground(level, o, 24, lands[ground][0], lands[ground][1]));
            SitePiece piece = DigSite.piece(o, Rotation.NONE, 0x3309L + ground * 7919L, ground);
            build(level, piece, o);
            BoundingBox area = DigSite.area(piece);
            String name = names[ground];
            // zwölf Fundstellen, zwei davon mit den seltenen Funden
            Map<String, Integer> finds = brushables(level, area);
            int found = finds.getOrDefault(common, 0);
            int special = finds.getOrDefault(rare, 0);
            if (found != DigSite.FINDS.length - 2 || special != 2) {
                problems.add(name + ": Fundstellen " + finds);
            }
            Block suspicious = ground == DigSite.GRASS ? Blocks.SUSPICIOUS_GRAVEL : Blocks.SUSPICIOUS_SAND;
            if (count(level, area, s -> s.is(suspicious)) != DigSite.FINDS.length) {
                problems.add(name + ": nicht " + DigSite.FINDS.length + " Blöcke " + suspicious);
            }
            // jede Fundstelle in der Wand oder am Boden liegt frei: Von der Grube aus (Luft daneben oder darüber) ist sie zu erreichen
            for (int[] p : DigSite.FINDS) {
                BlockPos at = o.offset(p[0], p[1], p[2]);
                boolean open = false;
                for (Direction d : Direction.values()) {
                    open |= d != Direction.DOWN && level.getBlockState(at.relative(d)).isAir();
                }
                if (!open) {
                    problems.add(name + ": Fundstelle " + p[0] + "," + p[1] + "," + p[2] + " ist eingemauert");
                }
            }
            areas.add(area);
            origins.add(o);
            // das Fass im Zelt, die Krüge
            int camp = containers(level, area, ModLootTables.DIG_SITE_CAMP);
            int pots = containers(level, area, ModLootTables.SITE_DUNE_RUIN_POT);
            if (camp != 1 || pots < 3) {
                problems.add(name + ": " + camp + " Fässer, " + pots + " Krüge");
            }
            // der Schnitt ist offen (Luft über dem Grund), unten das Mosaik
            BoundingBox pit = new BoundingBox(o.getX() + DigSite.X0, o.getY() + DigSite.FLOOR + 1, o.getZ() + DigSite.Z0,
                    o.getX() + DigSite.X1, o.getY() - 1, o.getZ() + DigSite.Z1 - 1);
            int air = count(level, pit, BlockState::isAir);
            if (air < 170) {
                problems.add(name + ": der Schnitt ist nicht offen (" + air + " Luft)");
            }
            int mosaic = count(level, new BoundingBox(o.getX() - 4, o.getY() + DigSite.FLOOR, o.getZ() - 3, o.getX(), o.getY() + DigSite.FLOOR,
                    o.getZ() + 1), s -> s.is(Blocks.GLAZED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE))
                    || s.is(Blocks.GLAZED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.YELLOW)));
            if (mosaic != 9) {
                problems.add(name + ": Mosaik " + mosaic + " Kacheln");
            }
            KingdomsAtWar.LOGGER.info("[Test] Ausgrabung {}: Fundstellen {}, {} Krüge, Schnitt {} Luft", name, finds, pots, air);
        }
        // die Dünenruine (seit 3.3.9): drei Stellen verdächtiger Sand
        BlockPos o = new BlockPos(74_000 + 3 * 64, 120, 74_000);
        forced.addAll(ground(level, o, DuneRuin.REACH + 2, Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState()));
        SitePiece ruin = DuneRuin.piece(o, Rotation.NONE, 0x3309L, DuneRuin.HALL, false);
        build(level, ruin, o);
        int relics = brushables(level, DuneRuin.area(ruin)).getOrDefault(ModLootTables.DUNE_RUIN_ARCHAEOLOGY.identifier().toString(), 0);
        if (relics != DuneRuin.RELICS) {
            problems.add("Dünenruine: " + relics + " Stellen verdächtiger Sand");
        }
        // der Archäologe am Feldtisch, mit dem Pinsel in der Hand (erst nach ein paar Takten zu sehen: Die Wesen der eben geladenen
        // Chunks kommen etwas später hinzu); wer ihn fortschiebt, findet ihn wieder am Feldtisch
        helper.runAfterDelay(40, () -> {
            Archaeologist pushed = null;
            for (int i = 0; i < areas.size(); i++) {
                List<Archaeologist> archaeologists = level.getEntitiesOfClass(Archaeologist.class, AABB.of(areas.get(i)), Entity::isAlive);
                if (archaeologists.size() != 1) {
                    problems.add(names[i] + ": " + archaeologists.size() + " Archäologen");
                    continue;
                }
                Archaeologist a = archaeologists.getFirst();
                if (a.home() == null || a.home().distSqr(origins.get(i).offset(DigSite.DESK)) > 4
                        || !a.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BRUSH) || !a.isPersistenceRequired() || a.getCustomName() == null) {
                    problems.add(names[i] + ": der Archäologe steht nicht am Feldtisch oder hat keinen Pinsel (" + a.home() + ")");
                } else if (pushed == null) {
                    pushed = a;
                }
            }
            if (pushed != null) {
                // (ohne eigenen Willen: Er soll nicht erst selbst ein Stück zurücklaufen – geprüft wird, dass er zurückgeholt wird)
                pushed.setNoAi(true);
                BlockPos home = pushed.home();
                pushed.snapTo(home.getX() + 12.5, home.getY() + 1, home.getZ() + 0.5, 0.0f, 0.0f);
            }
            Archaeologist moved = pushed;
            helper.runAfterDelay(50, () -> {
                if (moved != null && moved.home() != null && moved.distanceToSqr(Vec3.atBottomCenterOf(moved.home())) > 4.0) {
                    problems.add("der Archäologe kehrt nicht an seinen Feldtisch zurück (" + moved.blockPosition() + ")");
                }
                release(level, forced);
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
            });
        });
    }

    // =====================================================================================
    // Die Funde
    // =====================================================================================

    /** Zieht {@code rolls} Funde aus der Tabelle und zählt je Gegenstand (Tontafeln je Titel). */
    private static Map<String, Integer> sample(ServerLevel level, ServerPlayer player, ResourceKey<LootTable> key, int rolls,
            List<String> problems) {
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player).withParameter(LootContextParams.TOOL, new ItemStack(Items.BRUSH))
                .create(LootContextParamSets.ARCHAEOLOGY);
        Map<String, Integer> out = new HashMap<>();
        for (int i = 0; i < rolls; i++) {
            List<ItemStack> loot = table.getRandomItems(params, 0x3309L * 31 + i);
            if (loot.size() != 1) {
                problems.add(key.identifier() + ": " + loot.size() + " Funde auf einmal");
                continue;
            }
            ItemStack stack = loot.getFirst();
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            if (stack.is(Archaeology.CLAY_TABLET.get())) {
                Component name = stack.get(DataComponents.ITEM_NAME);
                ItemLore lore = stack.get(DataComponents.LORE);
                String title = name != null && name.getContents() instanceof TranslatableContents t ? t.getKey() : "?";
                if (lore == null || lore.lines().size() != 4 || !(lore.lines().getFirst().getContents() instanceof TranslatableContents first)
                        || !first.getKey().equals("lore.kingdomsatwar.clay_tablet.number")) {
                    problems.add("Tontafel ohne ihre Zeilen: " + title + " " + lore);
                }
                id = title;
            }
            out.merge(id, 1, Integer::sum);
        }
        return out;
    }

    private static int fragments(Map<String, Integer> counts) {
        int n = 0;
        for (var fragment : Archaeology.fragments()) {
            n += counts.getOrDefault(fragment.getId().getPath(), 0);
        }
        return n;
    }

    private static void finds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        List<String> problems = new ArrayList<>();
        try {
            // gewöhnlich: alle sechs Tontafeln, jedes der vier Bruchstücke – aber selten (etwa jedes zwölfte Mal ein Bruchstück)
            int rolls = 4000;
            Map<String, Integer> common = sample(level, player, ModLootTables.DIG_SITE, rolls, problems);
            for (int i = 1; i <= Archaeology.TABLETS; i++) {
                if (common.getOrDefault("item.kingdomsatwar.clay_tablet." + i, 0) == 0) {
                    problems.add("Tontafel " + i + " kommt nie vor");
                }
            }
            for (var fragment : Archaeology.fragments()) {
                if (common.getOrDefault(fragment.getId().getPath(), 0) == 0) {
                    problems.add(fragment.getId().getPath() + " kommt nie vor");
                }
            }
            double share = fragments(common) / (double) rolls;
            if (share < 0.05 || share > 0.12) {
                problems.add("gewöhnlich: Bruchstücke " + String.format("%.3f", share) + " (erwartet um 0,083)");
            }
            if (common.getOrDefault("ancient_coin", 0) < rolls / 20) {
                problems.add("zu wenige alte Münzen: " + common.get("ancient_coin"));
            }
            // die besonderen Stellen: oft ein Bruchstück (um 40 %)
            Map<String, Integer> special = sample(level, player, ModLootTables.DIG_SITE_RARE, 2000, problems);
            double rareShare = fragments(special) / 2000.0;
            if (rareShare < 0.3 || rareShare > 0.5) {
                problems.add("selten: Bruchstücke " + String.format("%.3f", rareShare) + " (erwartet um 0,4)");
            }
            // die Dünenruine: Goldkrümel, Lapis, hin und wieder ein Bruchstück
            Map<String, Integer> dune = sample(level, player, ModLootTables.DUNE_RUIN_ARCHAEOLOGY, 2000, problems);
            if (dune.getOrDefault("lapis_lazuli", 0) == 0 || fragments(dune) == 0) {
                problems.add("Dünenruine: " + dune);
            }
            // mit dem Pinsel: zehnmal pinseln, dann liegt der Fund daneben und aus dem verdächtigen Kies ist Kies geworden
            BlockPos spot = helper.absolutePos(new BlockPos(4, 2, 4));
            level.setBlock(spot.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(spot, Blocks.SUSPICIOUS_GRAVEL.defaultBlockState(), 3);
            level.setBlock(spot.above(), Blocks.AIR.defaultBlockState(), 3);
            if (level.getBlockEntity(spot) instanceof BrushableBlockEntity be) {
                be.setLootTable(ModLootTables.DIG_SITE_RARE, 77L);
                long time = level.getGameTime() + 1000L;
                for (int i = 0; i < 12 && level.getBlockState(spot).is(Blocks.SUSPICIOUS_GRAVEL); i++) {
                    be.brush(time + i * 20L, level, player, Direction.UP, new ItemStack(Items.BRUSH));
                }
                if (!level.getBlockState(spot).is(Blocks.GRAVEL)) {
                    problems.add("nach dem Pinseln: " + level.getBlockState(spot));
                }
                List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(spot).inflate(2.0), Entity::isAlive);
                if (dropped.isEmpty()) {
                    problems.add("der Pinsel legt nichts frei");
                }
                dropped.forEach(Entity::discard);
            } else {
                problems.add("verdächtiger Kies ohne Blockdaten");
            }
            KingdomsAtWar.LOGGER.info("[Test] Funde: Bruchstücke {} (gewöhnlich) / {} (selten), Dünenruine {}", share, rareShare, dune);
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Die Krone
    // =====================================================================================

    private static ItemStack craft(GameTestHelper helper, Item... items) {
        List<ItemStack> grid = new ArrayList<>();
        for (Item item : items) {
            grid.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
        }
        CraftingInput input = CraftingInput.of(2, 2, grid);
        return helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static void crown(GameTestHelper helper) {
        Item circlet = Archaeology.CROWN_CIRCLET.get();
        Item spike = Archaeology.CROWN_SPIKE.get();
        Item gem = Archaeology.CROWN_GEM.get();
        Item lily = Archaeology.CROWN_LILY.get();
        ItemStack crown = craft(helper, lily, gem, circlet, spike);
        helper.assertTrue(crown.is(Archaeology.ANCIENT_CROWN.get().asItem()), "die vier Bruchstücke geben keine Krone: " + crown);
        helper.assertTrue(craft(helper, lily, gem, circlet, null).isEmpty(), "drei Bruchstücke geben schon eine Krone");
        helper.assertTrue(craft(helper, lily, lily, lily, lily).isEmpty(), "vier Lilien geben eine Krone");
        var equippable = crown.get(DataComponents.EQUIPPABLE);
        helper.assertTrue(equippable != null && equippable.slot() == EquipmentSlot.HEAD, "die Krone ist nicht auf dem Kopf zu tragen");
        // aufgestellt: nur auf festem Grund; fällt der Grund weg, liegt sie als Gegenstand da
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(6, 3, 6));
        level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(at, Archaeology.ANCIENT_CROWN.get().defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(at).is(Archaeology.ANCIENT_CROWN.get()), "die Krone lässt sich nicht aufstellen");
        level.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(at).isAir(), "die Krone schwebt ohne Grund");
        level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(at, Archaeology.STATUETTE.get().defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(at).is(Archaeology.STATUETTE.get()), "die Statuette lässt sich nicht aufstellen");
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3.0), Entity::isAlive)) {
            item.discard();
        }
        helper.succeed();
    }

    // =====================================================================================
    // Der Archäologe
    // =====================================================================================

    private static void archaeologist(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(new BlockPos(8, 2, 8));
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                level.setBlock(spot.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
                for (int dy = 0; dy <= 3; dy++) {
                    level.setBlock(spot.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.0f, 0.0f);
        Archaeologist a = Archaeology.ARCHAEOLOGIST.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        helper.assertTrue(a != null, "der Archäologe lässt sich nicht erzeugen");
        a.setup(2, "Test", spot.east(2));
        a.snapTo(spot.getX() + 2.5, spot.getY(), spot.getZ() + 0.5, 0.0f, 0.0f);
        a.setNoAi(true);
        level.addFreshEntity(a);
        Runnable cleanup = () -> {
            a.discard();
            player.getInventory().clearContent();
            level.getServer().getPlayerList().remove(player);
        };
        List<Trading.Offer> offers = a.baseOffers();
        DungeonGameTests.check(helper, cleanup, offers.size() == 5 && offers.getFirst().special().equals(Archaeologist.MAP_OFFER),
                "Angebote: " + offers.size() + ", zuerst " + offers.getFirst().special());
        DungeonGameTests.check(helper, cleanup, a.isFeminine() && a.title().getContents() instanceof TranslatableContents t
                && t.getKey().endsWith("titled_female"), "das dritte Gesicht ist keine Archäologin");
        int tablet = -1;
        for (int i = 0; i < offers.size(); i++) {
            if (offers.get(i).selling() && offers.get(i).give().is(Archaeology.CLAY_TABLET.get())) {
                tablet = i;
            }
        }
        DungeonGameTests.check(helper, cleanup, tablet >= 0, "er kauft keine Tontafeln");
        // eine Tontafel mit Titel (wie aus der Grabung) wird verkauft
        player.getInventory().clearContent();
        ItemStack named = new ItemStack(Archaeology.CLAY_TABLET.get());
        named.set(DataComponents.ITEM_NAME, Component.translatable("item.kingdomsatwar.clay_tablet.3"));
        player.getInventory().add(named);
        Trading.Result result = Trading.trade(player, a.getId(), tablet);
        DungeonGameTests.check(helper, cleanup, result == Trading.Result.DONE, "Verkauf der Tontafel: " + result);
        DungeonGameTests.check(helper, cleanup, player.getInventory().countItem(Archaeology.CLAY_TABLET.get()) == 0, "die Tontafel ist noch da");
        DungeonGameTests.check(helper, cleanup, Coins.total(player) > 0, "kein Geld für die Tontafel");
        // ohne Tontafel kein Verkauf
        DungeonGameTests.check(helper, cleanup, Trading.trade(player, a.getId(), tablet) == Trading.Result.MISSING_ITEMS, "Verkauf ohne Tafel");
        cleanup.run();
        helper.succeed();
    }
}
