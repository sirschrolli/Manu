package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.CENTER;
import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.citizen;
import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.clearArea;
import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.clearTowns;
import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.found;
import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.leave;
import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.originFor;
import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.player;
import static io.github.sirschrolli.kingdomsatwar.gametest.TownGameTests.sum;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CatchUp;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Idle;
import io.github.sirschrolli.kingdomsatwar.economy.town.Advice;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownTier;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownView;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.economy.town.Upkeep;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das Leben in der eigenen Siedlung (seit 1.0 Beta 17): Spielstände älterer Versionen, Ausbessern und Abreißen, Ruinen, Betten, Alarm und
 * Wache, Zuzug, Schmied, Baustoffe auf Zuruf, der Rat des Vogts vom Lager bis zur Stadt, warum eine Baustelle ruht, zwei Siedlungen
 * nebeneinander und das Nachholen.
 */
final class TownLifeGameTests {
    private record Entry(DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test, String name, int ticks) {}

    private static final List<Entry> TESTS = new ArrayList<>();

    static {
        test("town_life_old_save", 200, TownLifeGameTests::oldSave);
        test("town_life_repair", 4000, TownLifeGameTests::repair);
        test("town_life_demolish", 6000, TownLifeGameTests::demolish);
        test("town_life_ruin", 1200, TownLifeGameTests::ruin);
        test("town_life_beds", 1600, TownLifeGameTests::beds);
        test("town_life_alarm", 1600, TownLifeGameTests::alarm);
        test("town_life_night", 1600, TownLifeGameTests::night);
        test("town_life_settlers", 4000, TownLifeGameTests::settlers);
        test("town_life_mood", 800, TownLifeGameTests::mood);
        test("town_life_smith", 4000, TownLifeGameTests::smith);
        test("town_life_needs", 4000, TownLifeGameTests::needs);
        test("town_life_worried_builder", 3000, TownLifeGameTests::worriedBuilder);
        test("town_life_shaft", 7000, TownLifeGameTests::shaft);
        test("town_life_guard", 1600, TownLifeGameTests::guard);
        test("town_life_storage_site", 200, TownLifeGameTests::storageSite);
        test("town_life_stray_chest", 2400, TownLifeGameTests::strayChest);
        test("town_life_miner", 4000, TownLifeGameTests::miner);
        test("town_life_advice_path", 200, TownLifeGameTests::advicePath);
        test("town_life_pause", 1200, TownLifeGameTests::pause);
        test("town_life_wounded", 2000, TownLifeGameTests::wounded);
        test("town_life_banner", 600, TownLifeGameTests::banner);
        test("town_life_two_towns", 400, TownLifeGameTests::twoTowns);
        test("town_life_catch_up", 1200, TownLifeGameTests::catchUp);
        test("town_life_texts", 100, TownLifeGameTests::texts);
    }

    private TownLifeGameTests() {}

    private static void test(String name, int ticks, Consumer<GameTestHelper> function) {
        TESTS.add(new Entry(ModGameTests.TEST_FUNCTIONS.register(name, () -> function), name, ticks));
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        for (Entry entry : TESTS) {
            TownGameTests.own(event, entry.test(), entry.name(), entry.ticks());
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private record Setup(ServerLevel level, MinecraftServer server, ServerPlayer owner, Town town) {
        void end(GameTestHelper helper) {
            helper.setTime(1000);
            clearTowns(this.server);
            leave(helper, this.owner);
        }
    }

    /** Eine leere Testfläche am Vormittag, ein Herr mit Münzen und seine Siedlung (Banner in der Mitte). */
    private static Setup setup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearTowns(level.getServer());
        clearArea(helper);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 27));
        Town town = found(helper, owner, CENTER);
        Coins.give(owner, 9000);
        return new Setup(level, level.getServer(), owner, town);
    }

    /** Eine Truhe am Banner (das Lager) mit diesen Sachen. */
    private static Container chest(GameTestHelper helper, ItemStack... stacks) {
        BlockPos pos = helper.absolutePos(CENTER.offset(3, 0, 0));
        helper.getLevel().setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        Container chest = (Container) helper.getLevel().getBlockEntity(pos);
        for (int i = 0; i < stacks.length; i++) {
            chest.setItem(i, stacks[i]);
        }
        return chest;
    }

    private static CitizenEntity spawn(GameTestHelper helper, Town town, Profession profession) {
        CitizenEntity citizen = TownManager.spawnCitizen(helper.getLevel(), town, profession);
        helper.assertTrue(citizen != null, "Kein " + profession.id());
        return citizen;
    }

    private static int count(ServerLevel level, Town town, Item item) {
        return TownStorage.count(level, town, item);
    }

    private static List<String> advice(ServerLevel level, Town town) {
        return Advice.of(level, town, TownFood.pantry(level, town)).stream().map(Advice::id).toList();
    }

    // =====================================================================================
    // Ältere Spielstände
    // =====================================================================================

    private static String ints(UUID id) {
        return "[I;" + (int) (id.getMostSignificantBits() >> 32) + "," + (int) id.getMostSignificantBits() + ","
                + (int) (id.getLeastSignificantBits() >> 32) + "," + (int) id.getLeastSignificantBits() + "]";
    }

    /**
     * Eine Siedlung, wie 1.0 Beta 16 sie gespeichert hat (Wort für Wort): Alles ist nach dem Laden da – Bewohner mit Bett und Werkstatt,
     * Gebäude mit Entwurf, die laufende Baustelle mit ihrem Fortschritt, der Rat –, und was es damals noch nicht gab, hat seine
     * Vorgabe. Noch einmal gespeichert und geladen, ist sie dieselbe. Auch die ältesten Daten (nur Pflichtangaben) laden.
     */
    private static void oldSave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 27));
        UUID hans = new UUID(7L, 1L);
        UUID grete = new UUID(7L, 2L);
        String saved = "{towns:[{id:" + ints(new UUID(3L, 4L)) + ",owner:" + ints(owner.getUUID()) + ",owner_name:\"Anna\",name:\"Lindenau\","
                + "dimension:\"minecraft:overworld\",banner:[I;50000,64,50000],founded:1234L,queen:1b,"
                + "residents:[{entity:" + ints(hans) + ",profession:\"builder\",name:\"Hans\",variant:1,bed:[I;50012,65,50003]},"
                + "{entity:" + ints(grete) + ",profession:\"farmer\",name:\"Grete\",variant:2,work:[I;49990,64,49990]}],"
                + "buildings:[{type:\"house\",origin:[I;50010,64,50000],rotation:\"clockwise_90\",design:2},{type:\"field\",origin:[I;49990,64,49990],"
                + "rotation:\"none\"}],projects:[{type:\"lumber_hut\",origin:[I;50020,64,50020],rotation:\"180\",progress:57,design:1,fast:1b},"
                + "{type:\"house\",origin:[I;49970,64,50020],rotation:\"none\"}],co_rulers:[{id:" + ints(new UUID(5L, 5L)) + ",name:\"Bert\"}],"
                + "last_active:48000L},"
                + "{id:" + ints(new UUID(3L, 5L)) + ",owner:" + ints(new UUID(9L, 9L)) + ",owner_name:\"Otto\",name:\"Altdorf\","
                + "dimension:\"minecraft:overworld\",banner:[I;60000,64,60000]}]}";
        CompoundTag tag;
        try {
            tag = TagParser.parseCompoundFully(saved);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        Towns towns = Towns.CODEC.parse(NbtOps.INSTANCE, tag.get("towns")).getOrThrow();
        for (int pass = 0; pass < 2; pass++) {
            String what = pass == 0 ? "aus der älteren Version" : "neu gespeichert";
            helper.assertValueEqual(towns.all().size(), 2, "Siedlungen " + what);
            Town town = towns.all().getFirst();
            helper.assertTrue(town.name().equals("Lindenau") && town.owner().equals(owner.getUUID()) && town.hasBanner() && town.queen()
                    && !town.crowned() && town.founded() == 1234L && town.lastActive() == 48000L, "Grunddaten " + what);
            helper.assertValueEqual(town.residents().size(), 2, "Bewohner " + what);
            Town.Resident first = town.resident(hans);
            Town.Resident second = town.resident(grete);
            helper.assertTrue(first != null && first.profession() == Profession.BUILDER && first.bed().isPresent()
                    && first.bed().get().equals(new BlockPos(50012, 65, 50003)) && first.work().isEmpty(), "Hans " + what + ": " + first);
            helper.assertTrue(second != null && second.profession() == Profession.FARMER && second.variant() == 2 && second.work().isPresent()
                    && second.bed().isEmpty(), "Grete " + what + ": " + second);
            helper.assertValueEqual(town.buildings().size(), 2, "Gebäude " + what);
            Town.Building house = town.buildings().getFirst();
            helper.assertTrue(house.type() == BuildingType.HOUSE && house.design() == 2 && house.rotation() == Rotation.CLOCKWISE_90
                    && house.custom().isEmpty() && house.print() == 0, "Wohnhaus " + what + ": " + house);
            helper.assertValueEqual(town.projects().size(), 2, "Baustellen " + what);
            Town.Project hut = town.projects().getFirst();
            helper.assertTrue(hut.type == BuildingType.LUMBER_HUT && hut.progress == 57 && hut.design == 1 && hut.fast
                    && hut.kind() == Town.Kind.BUILD && hut.rotation == Rotation.CLOCKWISE_180, "Laufende Baustelle " + what);
            helper.assertTrue(town.isCoRuler(new UUID(5L, 5L)) && town.coRulers().getFirst().name().equals("Bert"), "Rat " + what);
            helper.assertTrue(town.life().settlers && town.life().dismissed.isEmpty() && town.life().griefDay == Town.Life.NEVER, "Vorgaben " + what);
            Town oldest = towns.all().get(1);
            helper.assertTrue(oldest.hasBanner() && oldest.residents().isEmpty() && oldest.lastActive() == 0L, "Älteste Daten " + what);
            // das Fenster geht auch für eine Siedlung auf, die gerade nicht geladen ist
            TownView view = TownView.of(owner, town);
            helper.assertTrue(view.residents().size() == 2 && view.projects().size() == 2 && view.care().buildings().size() == 2,
                    "Fenster " + what);
            towns = Towns.CODEC.parse(NbtOps.INSTANCE, Towns.CODEC.encodeStart(NbtOps.INSTANCE, towns).getOrThrow()).getOrThrow();
        }
        leave(helper, owner);
        helper.succeed();
    }

    // =====================================================================================
    // Ausbessern, abreißen, Ruinen
    // =====================================================================================

    /** Schlägt ein Loch in ein Gebäude (bis zu {@code most} Blöcke über dem Boden, von einer Ecke her); gibt zurück, was die Blöcke kosten. */
    private static int hole(ServerLevel level, Town.Building building, int most) {
        int broken = 0;
        int cost = 0;
        for (Blueprint.Entry e : building.plan().blocks()) {
            Block block = e.state().getBlock();
            if (broken >= most || e.pos().getY() < 1 || e.state().isAir() || block instanceof VegetationBlock || block instanceof BedBlock
                    || block instanceof net.minecraft.world.level.block.DoorBlock || block instanceof net.minecraft.world.level.block.ChestBlock) {
                continue;
            }
            BlockPos pos = building.world(e.pos());
            if (level.getBlockState(pos).getBlock() == block) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                broken++;
                cost += Material.of(e.state()) == null ? 0 : 1;
            }
        }
        return cost;
    }

    /** Eine freie Stelle auf festem Boden im Haus (unter seinem Dach), an der der Bauplan nichts vorsieht. */
    private static BlockPos freeInside(GameTestHelper helper, Town.Building building) {
        ServerLevel level = helper.getLevel();
        BoundingBox b = building.bounds();
        for (int y = building.origin().getY(); y <= building.origin().getY() + 2; y++) {
            for (BlockPos p : BlockPos.betweenClosed(b.minX() + 1, y, b.minZ() + 1, b.maxX() - 1, y, b.maxZ() - 1)) {
                if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                        && level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) > y + 2
                        && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                    return p.immutable();
                }
            }
        }
        throw new IllegalStateException("kein freier Platz im Haus");
    }

    /** Welche Blöcke des Bauplans fehlen oder andere sind (Pflanzen und Luft zählen nicht). */
    private static List<String> wrong(ServerLevel level, Town.Building building) {
        List<String> wrong = new ArrayList<>();
        for (Blueprint.Entry e : building.plan().blocks()) {
            BlockState now = level.getBlockState(building.world(e.pos()));
            if (!e.state().isAir() && !(e.state().getBlock() instanceof VegetationBlock) && now.getBlock() != e.state().getBlock()) {
                wrong.add(e.pos().toShortString() + ": " + now.getBlock() + " statt " + e.state().getBlock());
            }
        }
        return wrong;
    }

    /**
     * Ein Creeper hat ein Loch ins Wohnhaus gesprengt: Das Fenster zeigt, wie viel fehlt, der Rat empfiehlt, es auszubessern. Der
     * Baumeister ersetzt nur, was fehlt – die Truhe des Spielers in der Stube bleibt samt Inhalt –, nimmt genau diese Baustoffe aus dem
     * Lager (was er zu viel geholt hat, bringt er zurück) und verlangt keine Münzen.
     */
    private static void repair(GameTestHelper helper) {
        Setup s = setup(helper);
        BlockPos origin = originFor(helper, BuildingType.HOUSE, 11, 11);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.HOUSE, origin, Rotation.NONE);
        Town.Building house = s.town().building(origin);
        BlockPos own = freeInside(helper, house);
        s.level().setBlock(own, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        ((Container) s.level().getBlockEntity(own)).setItem(4, new ItemStack(Items.DIAMOND, 3));
        helper.assertValueEqual(Upkeep.repair(s.owner(), s.town(), origin), Upkeep.Result.WHOLE, "Ausbessern, obwohl nichts fehlt");
        int cost = hole(s.level(), house, 60);
        TownStorage.supply(s.level(), helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.HOUSE.costs());
        chestFood(helper, s);
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        helper.assertValueEqual(Upkeep.repair(s.owner(), s.town(), origin), Upkeep.Result.REPAIR, "Ausbessern");
        TownView view = TownView.of(s.owner(), s.town());
        helper.assertValueEqual(view.projects().getFirst().kindValue(), Town.Kind.REPAIR, "Baustelle im Fenster");
        TownView.BuildingView shown = view.care().buildings().getFirst();
        helper.assertTrue(shown.damaged() && shown.missing() >= 50 && shown.busy() == 1, "Schaden im Fenster: " + shown);
        helper.assertValueEqual(Upkeep.repair(s.owner(), s.town(), origin), Upkeep.Result.BUSY, "Zweimal ausbessern");
        helper.assertValueEqual(Upkeep.demolish(s.owner(), s.town(), origin), Upkeep.Result.BUSY, "Abreißen, während ausgebessert wird");
        int before = sum(TownStorage.counts(s.level(), s.town()));
        int coins = Coins.total(s.owner());
        helper.succeedWhen(() -> {
            helper.assertTrue(s.town().projects().isEmpty(), "Noch nicht ausgebessert: "
                    + (s.town().projects().isEmpty() ? "" : s.town().projects().getFirst().progress));
            helper.assertTrue(wrong(s.level(), house).isEmpty(), "Nach dem Ausbessern fehlt noch etwas: " + wrong(s.level(), house));
            helper.assertTrue(s.level().getBlockEntity(own) instanceof Container c && c.getItem(4).is(Items.DIAMOND) && c.getItem(4).getCount() == 3,
                    "Die Truhe des Spielers ist fort");
            for (Material m : Material.values()) {
                helper.assertValueEqual(builder.stock(m), 0, "Der Baumeister trägt noch " + m.id());
            }
            helper.assertValueEqual(before - sum(TownStorage.counts(s.level(), s.town())), cost, "Verbrauchte Baustoffe");
            helper.assertValueEqual(Coins.total(s.owner()), coins, "Ausbessern hat Münzen gekostet");
            helper.assertValueEqual(s.town().count(BuildingType.HOUSE), 1, "Wohnhäuser");
            s.end(helper);
        });
    }

    /** Brot in ein eigenes Fass am Banner – damit in langen Tests niemand hungert. */
    private static void chestFood(GameTestHelper helper, Setup s) {
        BlockPos pos = helper.absolutePos(CENTER.offset(-3, 0, 0));
        s.level().setBlock(pos, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        ((Container) s.level().getBlockEntity(pos)).setItem(0, new ItemStack(Items.BREAD, 64));
    }

    /**
     * Abreißen: Die Hütte gehört sofort nicht mehr zur Siedlung (wer dort schlief und arbeitete, verliert beides), der Baumeister trägt sie
     * ab, was in ihrer Truhe lag, kommt ins Lager, dazu die Hälfte der Baustoffe. Danach ist der Platz eben und wieder frei. Und ein
     * halbfertiger Bau, den man aufgibt, bleibt nicht als Ruine stehen.
     */
    private static void demolish(GameTestHelper helper) {
        Setup s = setup(helper);
        BlockPos origin = originFor(helper, BuildingType.LUMBER_HUT, 12, 12);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.LUMBER_HUT, origin, Rotation.NONE);
        Town.Building hut = s.town().building(origin);
        Container storage = chest(helper);
        chestFood(helper, s);
        CitizenEntity lumberjack = spawn(helper, s.town(), Profession.LUMBERJACK);
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        helper.assertTrue(lumberjack.getBed() != null && lumberjack.getWork() != null, "Der Holzfäller wohnt nicht in seiner Hütte");
        ((Container) s.level().getBlockEntity(hut.world(hut.plan().chest()))).setItem(0, new ItemStack(Items.EMERALD, 10));
        // ein ausgetauschter Block: Gold statt Wand – das gehört dem Spieler
        BlockPos swapped = hut.world(hut.plan().blocks().stream().filter(e -> e.pos().getY() == 1 && Material.of(e.state()) == Material.WOOD
                && e.state().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)).findFirst().orElseThrow().pos());
        s.level().setBlock(swapped, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        int[] costs = BuildingType.LUMBER_HUT.costs();
        lumberjack.setNoAi(true);
        helper.assertValueEqual(Upkeep.demolish(s.owner(), s.town(), origin), Upkeep.Result.DEMOLISH, "Abreißen");
        helper.assertValueEqual(s.town().count(BuildingType.LUMBER_HUT), 0, "Die Hütte zählt noch");
        Town.Resident homeless = s.town().resident(lumberjack.getUUID());
        helper.assertTrue(homeless != null && homeless.bed().isEmpty() && homeless.work().isEmpty() && lumberjack.getBed() == null,
                "Der Holzfäller hat noch Bett oder Werkstatt");
        helper.assertTrue(advice(s.level(), s.town()).contains("no_workplace"), "Der Rat sagt nicht, dass dem Holzfäller die Hütte fehlt: "
                + advice(s.level(), s.town()));
        BlockPos second = originFor(helper, BuildingType.HOUSE, 36, 12);
        int[] coins = {0};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(s.town().projects().isEmpty(), "Noch nicht abgerissen: "
                        + (s.town().projects().isEmpty() ? "" : s.town().projects().getFirst().progress)))
                .thenExecute(() -> {
                    for (Blueprint.Entry e : hut.plan().blocks()) {
                        BlockPos p = hut.world(e.pos());
                        BlockState now = s.level().getBlockState(p);
                        helper.assertTrue(p.getY() < origin.getY() ? !now.isAir() : now.isAir() || now.canBeReplaced(),
                                "Nach dem Abriss steht hier noch " + now + " bei " + e.pos());
                    }
                })
                .thenWaitUntil(() -> {
                    for (Material m : Material.values()) {
                        helper.assertValueEqual(builder.stock(m), 0, "Der Baumeister trägt noch " + m.id());
                    }
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(count(s.level(), s.town(), Items.EMERALD), 10, "Was in der Truhe lag");
                    helper.assertValueEqual(count(s.level(), s.town(), Items.GOLD_BLOCK), 1, "Der ausgetauschte Block");
                    int back = sum(TownStorage.counts(s.level(), s.town()));
                    helper.assertTrue(back >= sum(costs) * 0.35 && back <= sum(costs) * 0.55, "Zurückgewonnene Baustoffe: " + back + " von " + sum(costs));
                    helper.assertValueEqual(TownManager.check(s.level(), s.town(), BuildingType.HOUSE, 0, originFor(helper, BuildingType.HOUSE, 12, 12),
                            Rotation.NONE), TownManager.PlaceResult.PLACED, "Neuer Bau an derselben Stelle");
                    // ein halbfertiger Bau, der aufgegeben wird
                    storage.clearContent();
                    TownStorage.supply(s.level(), helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.HOUSE.costs());
                    helper.assertValueEqual(TownManager.placeProject(s.owner(), BuildingType.HOUSE, second, Rotation.NONE),
                            TownManager.PlaceResult.PLACED, "Baustelle");
                })
                .thenWaitUntil(() -> helper.assertTrue(s.town().projects().getFirst().fraction() > 0.25f, "Der Bau kommt nicht voran"))
                .thenExecute(() -> {
                    coins[0] = Coins.total(s.owner());
                    TownActions.handle(s.owner(), s.town().banner(), TownActions.CANCEL, 0, TownActions.place(second));
                    helper.assertTrue(Coins.total(s.owner()) > coins[0], "Keine Münzen zurück");
                    helper.assertValueEqual(s.town().projects().size(), 1, "Baustellen nach dem Aufgeben");
                    helper.assertValueEqual(s.town().projects().getFirst().kind(), Town.Kind.CLEAR, "Der Rohbau bleibt als Ruine stehen");
                })
                .thenWaitUntil(() -> helper.assertTrue(s.town().projects().isEmpty(), "Noch nicht weggeräumt"))
                .thenExecute(() -> {
                    for (Blueprint.Entry e : BuildingType.HOUSE.blueprint().blocks()) {
                        BlockPos p = Blueprint.world(second, Rotation.NONE, e.pos());
                        helper.assertTrue(p.getY() < second.getY() || s.level().getBlockState(p).isAir() || s.level().getBlockState(p).canBeReplaced(),
                                "Vom Rohbau steht noch " + s.level().getBlockState(p) + " bei " + e.pos());
                    }
                    helper.assertValueEqual(s.town().count(BuildingType.HOUSE), 0, "Der aufgegebene Bau zählt als Haus");
                    s.end(helper);
                })
                .thenSucceed();
    }

    /**
     * Von einem Haus steht nichts mehr: Es zählt nicht länger zur Siedlung, seine Betten auch nicht. Ein Haus aus einer älteren Version,
     * dessen Entwurf heute anders aussieht (viele andere Blöcke), gilt dagegen weder als Ruine noch als beschädigt – und niemand flickt
     * den neuen Plan hinein.
     */
    private static void ruin(GameTestHelper helper) {
        Setup s = setup(helper);
        BlockPos blown = originFor(helper, BuildingType.HOUSE, 11, 11);
        BlockPos old = originFor(helper, BuildingType.HOUSE, 37, 11);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.HOUSE, blown, Rotation.NONE);
        CitizenEntity citizen = spawn(helper, s.town(), Profession.BUILDER);
        helper.assertTrue(citizen.getBed() != null, "Kein Bett im Haus");
        // das ältere Haus: gebaut nach dem Entwurf von damals (jeder fünfte Block anders, jeder zwölfte fehlt), ohne Fingerabdruck
        BuildingType.HOUSE.blueprint().placeAll(s.level(), old, Rotation.NONE);
        int n = 0;
        for (Blueprint.Entry e : BuildingType.HOUSE.blueprint().blocks()) {
            BlockPos p = Blueprint.world(old, Rotation.NONE, e.pos());
            if (e.state().isAir() || e.state().getBlock() instanceof BedBlock || e.state().getBlock() instanceof VegetationBlock) {
                continue;
            }
            n++;
            if (n % 12 == 0) {
                s.level().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            } else if (n % 5 == 0) {
                s.level().setBlock(p, Blocks.MUD_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        s.town().addBuilding(new Town.Building(BuildingType.HOUSE, old, Rotation.NONE, 0));
        Upkeep.State state = Upkeep.state(s.level(), s.town(), s.town().building(old));
        helper.assertTrue(!state.damaged() && state.missing() == 0, "Das Haus aus einer älteren Version gilt als beschädigt: " + state);
        helper.assertValueEqual(Upkeep.repair(s.owner(), s.town(), old), Upkeep.Result.WHOLE, "Das alte Haus wird nach dem neuen Plan geflickt");
        for (Blueprint.Entry e : BuildingType.HOUSE.blueprint().blocks()) {
            if (e.pos().getY() >= 0) {
                s.level().setBlock(Blueprint.world(blown, Rotation.NONE, e.pos()), Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(s.town().building(blown) == null, "Das zerstörte Haus zählt noch");
            helper.assertTrue(s.town().building(old) != null, "Das alte Haus zählt nicht mehr");
            Town.Resident r = s.town().resident(citizen.getUUID());
            helper.assertTrue(r != null && r.bed().isPresent() && s.town().building(old).bounds().isInside(r.bed().get()),
                    "Der Baumeister hat kein Bett im stehenden Haus: " + r);
            s.end(helper);
        });
    }

    // =====================================================================================
    // Betten
    // =====================================================================================

    private static void bed(ServerLevel level, BlockPos head, Direction facing, boolean there) {
        BlockState bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, facing);
        BlockPos foot = head.relative(facing.getOpposite());
        BlockState air = Blocks.AIR.defaultBlockState();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        level.setBlock(foot, there ? bed.setValue(BedBlock.PART, BedPart.FOOT) : air, flags);
        level.setBlock(head, there ? bed.setValue(BedBlock.PART, BedPart.HEAD) : air, flags);
    }

    /**
     * Nimmt jemand ein Bett weg, hat sein Besitzer keins mehr (vorher zählte es für immer): Er steht im Fenster ohne Bett, es passt einer
     * weniger in die Siedlung. Kommt das Bett zurück – oder steht es nun woanders im selben Haus –, hat er wieder eins.
     */
    private static void beds(GameTestHelper helper) {
        Setup s = setup(helper);
        BlockPos origin = originFor(helper, BuildingType.HOUSE, 11, 11);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.HOUSE, origin, Rotation.NONE);
        CitizenEntity citizen = spawn(helper, s.town(), Profession.BUILDER);
        CitizenEntity other = spawn(helper, s.town(), Profession.FARMER);
        BlockPos bed = citizen.getBed();
        helper.assertTrue(bed != null && other.getBed() != null, "Zwei Betten im Haus");
        Direction facing = s.level().getBlockState(bed).getValue(BedBlock.FACING);
        int capacity = s.town().capacity();
        bed(s.level(), bed, facing, false);
        BlockPos[] moved = {null};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(s.town().resident(citizen.getUUID()).bed().isEmpty(), "Das weggenommene Bett zählt noch"))
                .thenExecute(() -> {
                    helper.assertValueEqual(s.town().capacity(), capacity - 1, "Plätze ohne das Bett");
                    helper.assertTrue(other.getBed() != null && citizen.getBed() == null, "Falscher Bürger ohne Bett");
                    helper.assertTrue(!TownView.of(s.owner(), s.town()).residents().getFirst().bed(), "Im Fenster hat er noch ein Bett");
                    bed(s.level(), bed, facing, true);
                })
                .thenWaitUntil(() -> helper.assertTrue(bed.equals(citizen.getBed()), "Das Bett ist zurück, aber niemand schläft darin"))
                .thenExecute(() -> {
                    // jetzt steht es woanders im selben Haus
                    bed(s.level(), bed, facing, false);
                    Town.Building house = s.town().building(origin);
                    BoundingBox b = house.bounds();
                    search:
                    for (BlockPos p : BlockPos.betweenClosed(b.minX() + 1, origin.getY(), b.minZ() + 1, b.maxX() - 1, origin.getY() + 5, b.maxZ() - 1)) {
                        for (Direction d : Direction.Plane.HORIZONTAL) {
                            BlockPos foot = p.relative(d.getOpposite());
                            if (!p.equals(bed) && !foot.equals(bed) && p.distManhattan(bed) <= 12 && s.level().getBlockState(p).isAir()
                                    && s.level().getBlockState(foot).isAir() && !s.level().canSeeSky(p)) {
                                moved[0] = p.immutable();
                                bed(s.level(), p.immutable(), d, true);
                                break search;
                            }
                        }
                    }
                    if (moved[0] == null) {
                        // ein voll gestelltes Haus (es gibt viele Entwürfe): dann eben zurück an den alten Platz
                        moved[0] = bed;
                        bed(s.level(), bed, facing, true);
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(moved[0].equals(citizen.getBed()), "Das umgestellte Bett gilt nicht: " + citizen.getBed()))
                .thenExecute(() -> {
                    helper.assertValueEqual(s.town().capacity(), capacity, "Plätze mit dem umgestellten Bett");
                    s.end(helper);
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Gefahr
    // =====================================================================================

    private static Zombie zombie(GameTestHelper helper, Vec3 at) {
        Zombie zombie = EntityTypes.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        zombie.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        zombie.setNoAi(true);
        zombie.setNoGravity(true);
        helper.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    /**
     * Ein Zombie greift einen Bürger an: Die Siedlung schlägt Alarm, die anderen laufen heim an ihr Bett, der Soldat des Herrn geht auf den
     * Angreifer los. Ist die Gefahr vorbei, arbeiten alle weiter. Trifft der Herr selbst einen Bürger (oder stößt ihn eine Ziege), ist das
     * kein Alarm. Und wer stirbt, trägt sich nicht wieder ins Buch der Siedlung ein.
     */
    private static void alarm(GameTestHelper helper) {
        Setup s = setup(helper);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 11, 11), Rotation.NONE);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.FIELD, originFor(helper, BuildingType.FIELD, 38, 38), Rotation.NONE);
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        CitizenEntity farmer = spawn(helper, s.town(), Profession.FARMER);
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(s.level(), EntitySpawnReason.COMMAND);
        soldier.setOwner(s.owner());
        Vec3 post = helper.absoluteVec(new Vec3(30.5, 1.0, 20.5));
        soldier.snapTo(post.x, post.y, post.z, 0.0f, 0.0f);
        soldier.setMode(SoldierEntity.MODE_PATROL, soldier.blockPosition());
        s.level().addFreshEntity(soldier);
        TownLife.forget(s.town());
        // der Herr stößt einen Bürger an: kein Alarm
        builder.hurtServer(s.level(), s.level().damageSources().playerAttack(s.owner()), 1.0f);
        helper.assertTrue(!TownLife.alarm(s.level(), s.town()), "Alarm wegen des eigenen Herrn");
        Zombie zombie = zombie(helper, farmer.position().add(1.0, 0.0, 0.0));
        farmer.hurtServer(s.level(), s.level().damageSources().mobAttack(zombie), 2.0f);
        helper.assertTrue(TownLife.alarm(s.level(), s.town()), "Kein Alarm");
        helper.assertTrue(soldier.getTarget() == zombie, "Der Soldat greift den Zombie nicht an");
        helper.assertValueEqual(builder.idle(), Idle.ALARM, "Der Baumeister merkt nichts vom Alarm");
        helper.assertValueEqual(TownView.of(s.owner(), s.town()).residents().getFirst().state(), 9, "Im Fenster: in Sicherheit");
        helper.assertTrue(advice(s.level(), s.town()).getFirst().equals("alarm"), "Der Rat nennt den Alarm nicht zuerst");
        float hurt = farmer.getHealth();
        boolean[] home = {false};
        helper.onEachTick(() -> home[0] |= TownLife.alarm(s.level(), s.town()) && builder.getBed() != null
                && builder.position().distanceTo(Vec3.atBottomCenterOf(builder.getBed())) < 4.0);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(zombie::discard)
                .thenWaitUntil(() -> helper.assertTrue(home[0], "Der Baumeister läuft bei Alarm nicht heim"))
                .thenWaitUntil(() -> helper.assertTrue(!TownLife.alarm(s.level(), s.town()) && builder.idle() != Idle.ALARM, "Der Alarm hört nicht auf"))
                .thenWaitUntil(() -> helper.assertTrue(farmer.getHealth() > hurt, "Der Verletzte erholt sich nicht"))
                .thenExecute(() -> {
                    // wer stirbt, trägt sich nicht wieder ein (auch wenn er in den letzten Augenblicken nachsieht, wo er wohnt)
                    farmer.tickCount = 100 * (farmer.tickCount / 100 + 2) - Math.floorMod(farmer.getId(), 100) - 6;
                    farmer.kill(s.level());
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(s.town().resident(farmer.getUUID()) == null, "Der Tote steht wieder im Buch der Siedlung");
                    helper.assertValueEqual(s.town().residents().size(), 1, "Bewohner danach");
                    helper.assertTrue(TownLife.comforts(s.level(), s.town()).stream().anyMatch(r -> r.id().equals("grief") && r.value() < 0), "Niemand trauert");
                    soldier.discard();
                    s.end(helper);
                })
                .thenSucceed();
    }

    /**
     * Ein Ungeheuer oder ein Unfall tötet keinen Bürger mehr (sonst war der Baumeister nach einer Begegnung mit einem Zombie fort): Schwer
     * verletzt rettet er sich an sein Bett, erholt sich eine Minute und arbeitet dann weiter. Im Krieg der Reiche fällt er wie bisher.
     */
    private static void wounded(GameTestHelper helper) {
        Setup s = setup(helper);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 11, 11), Rotation.NONE);
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        CitizenEntity farmer = spawn(helper, s.town(), Profession.FARMER);
        Zombie zombie = zombie(helper, builder.position().add(1.0, 0.0, 0.0));
        builder.igniteForSeconds(8.0f);
        builder.hurtServer(s.level(), s.level().damageSources().mobAttack(zombie), 1000.0f);
        zombie.discard();
        helper.assertTrue(builder.isAlive() && builder.getHealth() >= 1.0f && !builder.isOnFire(), "Der Zombie hat den Baumeister getötet");
        helper.assertTrue(s.town().resident(builder.getUUID()) != null, "Der Verletzte steht nicht mehr im Buch der Siedlung");
        helper.assertTrue(builder.getBed() != null && builder.position().distanceTo(Vec3.atBottomCenterOf(builder.getBed())) < 3.0,
                "Er rettet sich nicht an sein Bett, sondern nach " + builder.position());
        helper.assertValueEqual(builder.idle(), Idle.WOUNDED, "Der Grund, warum er nicht arbeitet");
        helper.assertValueEqual(TownView.of(s.owner(), s.town()).residents().getFirst().state(), 9, "Im Fenster: in Sicherheit");
        // ein Sturz: genauso
        farmer.hurtServer(s.level(), s.level().damageSources().fall(), 1000.0f);
        helper.assertTrue(farmer.isAlive() && farmer.restTicks() > 0, "Ein Sturz tötet den Bauern");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(builder.restTicks() <= 0 && builder.idle() != Idle.WOUNDED && builder.getHealth() > 12.0f,
                        "Er kommt nicht wieder auf die Beine: noch " + builder.restTicks() + " Ticks, Leben " + builder.getHealth()))
                .thenExecute(() -> {
                    var warrior = ModEntities.REALM_WARRIORS.get(io.github.sirschrolli.kingdomsatwar.war.WarriorRole.ARCHER).get()
                            .create(s.level(), EntitySpawnReason.COMMAND);
                    warrior.snapTo(farmer.getX() + 2.0, farmer.getY(), farmer.getZ(), 0.0f, 0.0f);
                    farmer.hurtServer(s.level(), s.level().damageSources().mobAttack(warrior), 1000.0f);
                    helper.assertTrue(!farmer.isAlive() && s.town().resident(farmer.getUUID()) == null, "Im Krieg fällt niemand mehr");
                    warrior.discard();
                    TownLife.forget(s.town());
                    s.end(helper);
                })
                .thenSucceed();
    }

    /**
     * Nachts: Wer im Bett liegt, bleibt liegen, auch wenn draußen ein Zombie zu sehen ist (vorher stand er auf und lief hinaus in die
     * Nacht) – und schläft sich gesund. Erst wer angegriffen wird, flieht.
     */
    private static void night(GameTestHelper helper) {
        Setup s = setup(helper);
        BlockPos origin = originFor(helper, BuildingType.HOUSE, 24, 11);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.HOUSE, origin, Rotation.NONE);
        CitizenEntity citizen = spawn(helper, s.town(), Profession.BUILDER);
        BlockPos bed = citizen.getBed();
        helper.assertTrue(bed != null, "Kein Bett");
        citizen.setHealth(8.0f);
        helper.setTime(18100);
        Zombie[] zombie = {null};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(citizen.isSleeping(), "Er schläft nicht"))
                .thenExecute(() -> {
                    // eine Schneise durch die Wand: Der Zombie steht sechs Blöcke weiter, gut zu sehen
                    Direction best = Direction.NORTH;
                    int least = Integer.MAX_VALUE;
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        int blocks = 0;
                        for (int i = 1; i <= 6; i++) {
                            for (int dy = 0; dy <= 2; dy++) {
                                BlockState there = s.level().getBlockState(bed.relative(d, i).above(dy));
                                blocks += there.isAir() ? 0 : there.getBlock() instanceof BedBlock ? 50 : 1;
                            }
                        }
                        if (blocks < least) {
                            least = blocks;
                            best = d;
                        }
                    }
                    for (int i = 1; i <= 7; i++) {
                        for (int dy = 0; dy <= 2; dy++) {
                            BlockPos p = bed.relative(best, i).above(dy);
                            if (!(s.level().getBlockState(p).getBlock() instanceof BedBlock)) {
                                s.level().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                            }
                        }
                    }
                    zombie[0] = zombie(helper, Vec3.atBottomCenterOf(bed.relative(best, 6)));
                    helper.assertTrue(citizen.hasLineOfSight(zombie[0]), "Der Zombie ist nicht zu sehen (Schneise nach " + best + ")");
                })
                .thenExecuteFor(300, () -> helper.assertTrue(citizen.isSleeping(), "Er steht auf und läuft dem Zombie in die Arme"))
                .thenExecute(() -> {
                    helper.assertTrue(citizen.getHealth() > 9.0f, "Schlaf heilt nicht: " + citizen.getHealth());
                    citizen.hurtServer(s.level(), s.level().damageSources().mobAttack(zombie[0]), 1.0f);
                    helper.assertTrue(!citizen.isSleeping(), "Er schläft weiter, während er angegriffen wird");
                    zombie[0].discard();
                    s.end(helper);
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Zuzug
    // =====================================================================================

    private static TownLife.Welcome welcome(Setup s) {
        return TownLife.outlook(s.level(), s.town(), TownFood.pantry(s.level(), s.town())).state();
    }

    /**
     * Fremde ziehen nur zu, wenn in einem Haus ein Bett frei ist, es Arbeit gibt, das Essen reicht und die Stimmung stimmt – das Fenster
     * sagt, woran es liegt. Dann kommt eines Morgens von selbst jemand und nimmt die freie Stelle an; der Herr kann es verbieten.
     */
    private static void settlers(GameTestHelper helper) {
        Setup s = setup(helper);
        TownLife.trial = true;
        helper.runBeforeTestEnd(() -> TownLife.trial = false);
        Container larder = chest(helper);
        helper.assertValueEqual(welcome(s), TownLife.Welcome.NO_BED, "Ohne Haus");
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 11, 11), Rotation.NONE);
        helper.assertValueEqual(welcome(s), TownLife.Welcome.NO_FOOD, "Ohne Essen");
        larder.setItem(0, new ItemStack(Items.BREAD, 64));
        helper.assertValueEqual(welcome(s), TownLife.Welcome.OPEN, "Bett, Arbeit und Essen");
        Reign.rule(s.server(), s.town().id()).setMood(30);
        helper.assertValueEqual(welcome(s), TownLife.Welcome.BAD_MOOD, "Schlechte Stimmung");
        Reign.rule(s.server(), s.town().id()).setMood(100);
        CitizenEntity first = TownLife.settle(s.level(), s.town());
        helper.assertTrue(first != null && first.getProfession() == Profession.BUILDER, "Der Erste wird Baumeister – ohne ihn wird nichts gebaut");
        helper.assertValueEqual(welcome(s), TownLife.Welcome.NO_WORK, "Ohne freie Arbeit");
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.FIELD, originFor(helper, BuildingType.FIELD, 38, 11), Rotation.NONE);
        TownActions.handle(s.owner(), s.town().banner(), TownActions.SETTLERS, 0, "");
        helper.assertValueEqual(welcome(s), TownLife.Welcome.CLOSED, "Der Herr will keinen Zuzug");
        TownActions.handle(s.owner(), s.town().banner(), TownActions.SETTLERS, 0, "");
        helper.assertValueEqual(welcome(s), TownLife.Welcome.OPEN, "Wieder erlaubt");
        TownView view = TownView.of(s.owner(), s.town());
        helper.assertTrue(view.care().settlers() == TownLife.Welcome.OPEN.ordinal() && view.care().chance() >= 20, "Zuzug im Fenster: " + view.care());
        int coins = Coins.total(s.owner());
        // jeder neue Morgen ist ein Versuch
        helper.onEachTick(() -> {
            if (s.town().residents().size() < 2) {
                s.town().life().settlerDay = Math.min(s.town().life().settlerDay, TownLife.day(s.level()) - 1);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertValueEqual(s.town().residents().size(), 2, "Es zieht niemand zu");
            helper.assertValueEqual(s.town().residents().get(1).profession(), Profession.FARMER, "Beruf des Neuen");
            helper.assertTrue(s.town().residents().get(1).bed().isPresent() && s.town().residents().get(1).work().isPresent(), "Der Neue hat Bett und Arbeit");
            helper.assertValueEqual(Coins.total(s.owner()), coins, "Zuzug kostet Münzen");
            helper.assertValueEqual(s.town().life().settlerDay, TownLife.day(s.level()), "Heute kommt noch einer");
            TownLife.trial = false;
            s.end(helper);
        });
    }

    // =====================================================================================
    // Stimmung
    // =====================================================================================

    /** Gebäude weit draußen (nie geladen, also heil): Sie zählen zur Siedlung, ohne dass auf dem Testgelände Platz dafür sein muss. */
    private static void remote(Setup s, BuildingType... types) {
        for (BuildingType type : types) {
            s.town().addBuilding(new Town.Building(type, s.town().banner().offset(20000 + 100 * s.town().buildings().size(), 0, 20000), Rotation.NONE, 0));
        }
        TownManager.assignHomes(s.level(), s.town());
    }

    /** Die Stimmung am nächsten Morgen, wenn sie heute {@code mood} ist. */
    private static int morning(Setup s, int mood) {
        ReignState.Rule rule = Reign.rule(s.server(), s.town().id());
        rule.setMood(mood);
        rule.setDay(Reign.day(s.server()) - 1);
        Reign.tick(s.server().overworld());
        return rule.mood();
    }

    /**
     * Was die Bürger freut und ärgert: Wer kein Bett hat, murrt (im Lager der ersten Tage noch nicht); Brunnen, ein Garten und ein Wirt heben
     * die Stimmung, ein zerstörtes Haus drückt sie. Am Morgen ändert sie sich genau so, wie das Fenster es ankündigt. Gute Laune macht alle
     * schneller, schlechte langsamer.
     */
    private static void mood(GameTestHelper helper) {
        Setup s = setup(helper);
        helper.assertTrue(Reign.setTax(s.owner(), s.town(), ReignState.Tax.FAIR.ordinal()).success(), "Gerechte Steuern");
        BlockPos origin = originFor(helper, BuildingType.HOUSE, 11, 11);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.HOUSE, origin, Rotation.NONE);
        for (int i = 0; i < 3; i++) {
            spawn(helper, s.town(), Profession.BUILDER);
        }
        helper.assertValueEqual(TownLife.comfort(s.level(), s.town()), 0, "Im Lager schläft einer am Feuer");
        spawn(helper, s.town(), Profession.BUILDER);
        helper.assertValueEqual(TownLife.comfort(s.level(), s.town()), -2, "Im Weiler sind zwei von vieren ohne Bett");
        helper.assertValueEqual(morning(s, 50), 48, "Der Morgen danach");
        remote(s, BuildingType.HOUSE);
        helper.assertValueEqual(TownLife.comfort(s.level(), s.town()), 0, "Alle haben ein Bett");
        remote(s, BuildingType.WELL, BuildingType.HERB_GARDEN, BuildingType.ROSE_GARDEN, BuildingType.TAVERN);
        helper.assertValueEqual(TownLife.comfort(s.level(), s.town()), 2, "Brunnen und Garten (eine Taverne ohne Wirt zählt nicht)");
        spawn(helper, s.town(), Profession.INNKEEPER);
        helper.assertValueEqual(TownLife.comfort(s.level(), s.town()), 3, "Ein Wirt dazu");
        ReignState.Rule rule = Reign.rule(s.server(), s.town().id());
        helper.assertValueEqual(TownView.of(s.owner(), s.town()).reign().orElseThrow().trend(), 3, "Was das Fenster ankündigt");
        helper.assertValueEqual(morning(s, 50), 53, "Der Morgen mit Brunnen, Garten und Wirt");
        for (int[] pace : new int[][] {{90, 110}, {60, 100}, {30, 90}, {10, 80}}) {
            rule.setMood(pace[0]);
            helper.assertValueEqual(Math.round(TownLife.pace(s.level(), s.town(), Profession.BUILDER) * 100.0f), pace[1], "Tempo bei Stimmung " + pace[0]);
        }
        rule.setMood(60);
        hole(s.level(), s.town().building(origin), 60);
        helper.startSequence()
                .thenIdle(210)
                .thenExecute(() -> {
                    helper.assertTrue(TownLife.comforts(s.level(), s.town()).stream().anyMatch(r -> r.id().equals("damage") && r.value() < 0),
                            "Das zerstörte Haus stört niemanden");
                    s.end(helper);
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Berufe helfen einander
    // =====================================================================================

    /**
     * Der Schmied holt Eisen, Erz und Kohle selbst aus dem Lager, macht das Werkzeug des Tages (alle arbeiten schneller), schmilzt das Erz
     * und bringt die Barren zurück. Braucht eine Baustelle Metall, lässt er es ihr liegen und nimmt nur, was übrig ist.
     */
    private static void smith(GameTestHelper helper) {
        Setup s = setup(helper);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.SMITHY, originFor(helper, BuildingType.SMITHY, 12, 12), Rotation.NONE);
        Container storage = chest(helper, new ItemStack(Items.RAW_IRON, 3), new ItemStack(Items.RAW_GOLD, 2), new ItemStack(Items.COAL, 1),
                new ItemStack(Items.BREAD, 32));
        CitizenEntity smith = spawn(helper, s.town(), Profession.SMITH);
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        helper.assertValueEqual(TownLife.toolIron(s.town()), 1, "Eisen für das Werkzeug eines Baumeisters");
        int metal = BuildingType.FIELD.costs()[Material.METAL.ordinal()];
        helper.assertTrue(metal > 0, "Ein Feld braucht gar kein Metall");
        float before = TownLife.pace(s.level(), s.town(), Profession.BUILDER);
        Vec3 chest = Vec3.atCenterOf(helper.absolutePos(CENTER.offset(3, 0, 0)));
        int[] visits = {0};
        boolean[] near = {false};
        int[] least = {Integer.MAX_VALUE};
        helper.onEachTick(() -> {
            if (!s.town().projects().isEmpty()) {
                least[0] = Math.min(least[0], TownStorage.counts(s.level(), s.town())[Material.METAL.ordinal()]);
            }
            boolean now = smith.position().distanceTo(chest) < 3.5;
            if (now && !near[0]) {
                visits[0]++;
            }
            near[0] = now;
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(TownLife.tooled(s.level(), s.town()), "Kein Werkzeug (Schmied bei "
                        + helper.relativePos(smith.blockPosition()) + ", trägt " + smith.carried().getItem(0) + ")"))
                .thenExecute(() -> {
                    helper.assertTrue(TownLife.pace(s.level(), s.town(), Profession.BUILDER) > before * 1.15f, "Mit gutem Werkzeug nicht schneller");
                    helper.assertTrue(TownView.of(s.owner(), s.town()).care().tooled(), "Das Werkzeug steht nicht im Fenster");
                    helper.assertTrue(visits[0] >= 1, "Der Schmied war nie am Lager");
                })
                .thenWaitUntil(() -> helper.assertTrue(count(s.level(), s.town(), Items.IRON_INGOT) == 2 && count(s.level(), s.town(), Items.GOLD_INGOT) == 2,
                        "Barren im Lager: " + count(s.level(), s.town(), Items.IRON_INGOT) + " Eisen, " + count(s.level(), s.town(), Items.GOLD_INGOT) + " Gold"))
                .thenExecute(() -> {
                    helper.assertValueEqual(count(s.level(), s.town(), Items.RAW_IRON) + count(s.level(), s.town(), Items.RAW_GOLD)
                            + count(s.level(), s.town(), Items.COAL), 0, "Erz oder Kohle übrig");
                    helper.assertTrue(visits[0] >= 2, "Der Schmied hat die Barren nicht selbst gebracht");
                    // jetzt braucht eine Baustelle Metall: Was sie braucht, bleibt liegen; nur das eine Stück mehr und das Gold nimmt er
                    builder.setNoAi(true);
                    storage.clearContent();
                    storage.setItem(0, new ItemStack(Items.RAW_IRON, metal + 1));
                    storage.setItem(1, new ItemStack(Items.RAW_GOLD, 1));
                    storage.setItem(2, new ItemStack(Items.COAL, 1));
                    helper.assertValueEqual(TownManager.placeProject(s.owner(), BuildingType.FIELD, originFor(helper, BuildingType.FIELD, 37, 12),
                            Rotation.NONE), TownManager.PlaceResult.PLACED, "Baustelle");
                    helper.assertValueEqual(TownLife.needs(s.level(), s.town())[Material.METAL.ordinal()], 0, "Metall, das dem Feld fehlt");
                    helper.assertValueEqual(TownLife.spare(s.level(), s.town(), Material.METAL), 1, "Metall, das übrig ist");
                })
                .thenWaitUntil(() -> helper.assertTrue(count(s.level(), s.town(), Items.GOLD_INGOT) == 1 && count(s.level(), s.town(), Items.IRON_INGOT) >= 1,
                        "Barren neben der Baustelle: " + count(s.level(), s.town(), Items.IRON_INGOT) + " Eisen, " + count(s.level(), s.town(), Items.GOLD_INGOT)
                                + " Gold"))
                .thenExecute(() -> {
                    helper.assertValueEqual(least[0], metal, "So viel Metall lag immer für die Baustelle bereit");
                    s.end(helper);
                })
                .thenSucceed();
    }

    /**
     * Der Baustelle fehlt Holz, in der Truhe des Holzfällers liegt welches: Er bringt es noch am Vormittag ins Lager (vorher erst am
     * Abend), und der Baumeister baut damit fertig. Genauso der Bauer, wenn das Essen ausgeht.
     */
    private static void needs(GameTestHelper helper) {
        Setup s = setup(helper);
        BlockPos hutOrigin = originFor(helper, BuildingType.LUMBER_HUT, 11, 11);
        BlockPos fieldOrigin = originFor(helper, BuildingType.FIELD, 37, 11);
        BlockPos siteOrigin = originFor(helper, BuildingType.FIELD, 37, 37);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.LUMBER_HUT, hutOrigin, Rotation.NONE);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.FIELD, fieldOrigin, Rotation.NONE);
        // im Lager ist alles außer Holz
        int[] costs = BuildingType.FIELD.costs();
        int wood = costs[Material.WOOD.ordinal()];
        costs[Material.WOOD.ordinal()] = 0;
        TownStorage.supply(s.level(), helper.absolutePos(CENTER.offset(3, 0, 0)), costs);
        Town.Building hut = s.town().building(hutOrigin);
        Town.Building field = s.town().building(fieldOrigin);
        ((Container) s.level().getBlockEntity(hut.world(hut.plan().chest()))).setItem(0, new ItemStack(Items.OAK_LOG, wood / 4 + 4));
        ((Container) s.level().getBlockEntity(field.world(field.plan().chest()))).setItem(0, new ItemStack(Items.BREAD, 9));
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        spawn(helper, s.town(), Profession.LUMBERJACK);
        CitizenEntity farmer = spawn(helper, s.town(), Profession.FARMER);
        helper.assertValueEqual(TownManager.placeProject(s.owner(), BuildingType.FIELD, siteOrigin, Rotation.NONE), TownManager.PlaceResult.PLACED,
                "Baustelle");
        // der Bauer hat Hunger: Er erntet trotzdem weiter und bringt, was in seiner Truhe liegt
        long day = TownLife.day(s.level());
        farmer.setFedDay(day - 1);
        farmer.mealTick(s.level());
        helper.assertTrue(farmer.isHungry(), "Der Bauer hungert nicht");
        helper.succeedWhen(() -> {
            helper.assertTrue(Math.floorMod(s.level().getOverworldClockTime(), 24000L) < CitizenEntity.WORK_UNTIL - 900, "Es ist schon Abend");
            helper.assertTrue(!farmer.isHungry(), "Der hungrige Bauer bringt nichts zu essen ins Lager");
            helper.assertTrue(s.town().projects().isEmpty() && s.town().count(BuildingType.FIELD) == 2, "Das zweite Feld ist nicht fertig (wartet auf "
                    + (s.town().projects().isEmpty() ? "" : s.town().projects().getFirst().waiting) + ")");
            helper.assertTrue(!builder.isHungry(), "Der Baumeister hungert");
            s.end(helper);
        });
    }

    /**
     * Der Bergmann kommt mit seiner Ausbeute wieder herauf: Bis 1.0 Beta 17 hing er nach anderthalb Blöcken an der Leiter fest, mit voller
     * Tasche, bis zum Feierabend. Jetzt liegt schon am Vormittag etwas in der Truhe der Mine.
     */
    private static void miner(GameTestHelper helper) {
        Setup s = setup(helper);
        BlockPos origin = originFor(helper, BuildingType.MINE, 10, 38);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.MINE, origin, Rotation.NONE);
        Town.Building mine = s.town().building(origin);
        chestFood(helper, s);
        CitizenEntity miner = spawn(helper, s.town(), Profession.MINER);
        int[] deepest = {0};
        helper.onEachTick(() -> deepest[0] = Math.min(deepest[0], miner.blockPosition().getY() - origin.getY()));
        helper.succeedWhen(() -> {
            helper.assertTrue(TownGameTests.chestItems(s.level(), mine) >= 16, "Der Bergmann bringt nichts herauf: Höhe "
                    + (miner.blockPosition().getY() - origin.getY()) + ", tiefste " + deepest[0] + ", trägt " + miner.carried().getItem(0));
            helper.assertTrue(deepest[0] < -5, "Er war gar nicht unten");
            helper.assertTrue(Math.floorMod(s.level().getOverworldClockTime(), 24000L) < CitizenEntity.WORK_UNTIL - 2000, "Es ist schon fast Feierabend");
            s.end(helper);
        });
    }

    /** Wie es um den Baumeister steht (für die Fehlermeldungen). */
    private static String builder(Setup s, CitizenEntity builder) {
        Town.Project project = s.town().projects().isEmpty() ? null : s.town().projects().getFirst();
        BlockPos at = builder.blockPosition().subtract(s.town().banner());
        return "Baumeister bei " + at.toShortString() + " vom Banner, trägt " + builder.stock(Material.WOOD) + " Holz und " + builder.stock(Material.STONE)
                + " Stein, Grund " + builder.idle() + ", Bau " + (project == null ? "fertig" : project.progress + " Schritte, "
                + Math.round(project.fraction() * 100) + " %, wartet auf " + project.waiting) + ", Lager "
                + java.util.Arrays.toString(TownStorage.counts(s.level(), s.town()));
    }

    /**
     * Beim Ansehen der Bilder aufgefallen: Im „Weiler mit Sorgen“ stand der Baumeister untätig zwei Schritte neben der Truhe, obwohl 20 Holz
     * und 20 Stein darin lagen – und nirgends stand, warum. Rund um das Banner lag Trampelpfad, der galt nicht als Boden, und so war sein
     * „Platz an der Truhe“ außer Reichweite. Dieselbe Siedlung, dieselbe Stelle: Er holt die Baustoffe und baut, bis sie alle sind; dann zeigt
     * das Fenster, was fehlt. Kommt der Rest, baut er weiter – auch hungrig und ohne Bett, dann nur langsamer.
     */
    private static void worriedBuilder(GameTestHelper helper) {
        Setup s = setup(helper);
        ServerLevel level = s.level();
        Town town = s.town();
        BlockPos banner = town.banner();
        // Auf dem Testgelände schweben Banner und Truhe ein paar Blöcke über dem Boden – dort kam der Baumeister nur mit einem Sprung an die
        // Truhe, und der Fehler fiel in keinem Test auf. Hier steht alles auf der Erde, wie im Spiel
        for (BlockPos p : BlockPos.betweenClosed(banner.offset(-23, -5, -23), banner.offset(23, -1, 23))) {
            level.setBlock(p, p.getY() == banner.getY() - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                // (nicht unter dem Banner selbst: Auf Trampelpfad steht es nicht)
                if (dx * dx + dz * dz <= 22 && (dx != 0 || dz != 0)) {
                    level.setBlock(banner.offset(dx, -1, dz), Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        BlockPos home = banner.offset(-13, 0, -8);
        TownManager.buildInstantly(level, town, BuildingType.HOUSE, home, Rotation.CLOCKWISE_90);
        TownManager.buildInstantly(level, town, BuildingType.FIELD, banner.offset(14, 0, -10), Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.LUMBER_HUT, banner.offset(1, 0, -16), Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.SMITHY, banner.offset(-14, 0, 9), Rotation.CLOCKWISE_90);
        chest(helper, new ItemStack(Items.OAK_LOG, 5), new ItemStack(Items.COBBLESTONE, 20), new ItemStack(Items.BREAD, 9));
        CitizenEntity builder = spawn(helper, town, Profession.BUILDER);
        // die anderen stehen still: Wer an ihm vorbeiläuft, schubst ihn sonst zufällig in Reichweite der Truhe (so ging es manchmal doch gut)
        for (Profession p : List.of(Profession.FARMER, Profession.LUMBERJACK, Profession.SMITH, Profession.MERCHANT)) {
            spawn(helper, town, p).setNoAi(true);
        }
        Reign.setTax(s.owner(), town, ReignState.Tax.HIGH.ordinal());
        Reign.rule(s.server(), town.id()).setMood(43);
        hole(level, town.building(home), 70);
        TownManager.startProject(level, town, BuildingType.HOUSE, banner.offset(1, 0, 13), Rotation.NONE);
        helper.assertValueEqual(Upkeep.repair(s.owner(), town, home), Upkeep.Result.REPAIR, "Ausbessern");
        // Genau hier stand er: Früher zählten nur volle Blöcke als Boden – so gerechnet liegt der nächste Platz an der Truhe neben dem Pfad, und
        // von dort reichte sein Arm (2,6 Blöcke) nicht bis zu ihr
        BlockPos box = helper.absolutePos(CENTER.offset(3, 0, 0));
        BlockPos old = null;
        for (int r = 1; r <= 3 && old == null; r++) {
            for (int dx = -r; dx <= r && old == null; dx++) {
                for (int dz = -r; dz <= r && old == null; dz++) {
                    BlockPos p = box.offset(dx, 0, dz);
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == r && level.getBlockState(p).isAir()
                            && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                        old = p;
                    }
                }
            }
        }
        helper.assertTrue(town.hasBanner() && old != null && Vec3.atBottomCenterOf(old).distanceTo(Vec3.atCenterOf(box)) > 2.6,
                "Die Szene stimmt nicht: Banner " + town.hasBanner() + ", alter Platz " + old);
        // dort hält ihn der Test fest, bis er seine Arbeit begonnen hat (in den ersten Augenblicken schlendert er noch und käme sonst zufällig an
        // der Truhe vorbei). Gemessen mit dem alten Code in der ganzen Szene: In zwei von drei Läufen stand er hier 1500 Ticks lang
        BlockPos stand = old;
        helper.onEachTick(() -> {
            if (helper.getTick() < 40) {
                builder.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
            }
        });
        Town.Project house = town.projects().getFirst();
        long start = helper.getTick();
        int[] before = {0};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(TownStorage.counts(level, town)[Material.STONE.ordinal()] == 0 && house.fraction() >= 0.03f,
                        "Der Baumeister kommt nicht voran: " + builder(s, builder)))
                .thenExecute(() -> helper.assertTrue(helper.getTick() - start < 900, "Erst nach " + (helper.getTick() - start) + " Ticks kam er voran"))
                .thenWaitUntil(() -> helper.assertTrue(house.waiting != null && pause(s, 0) == TownView.Pause.MATERIAL
                        && TownView.of(s.owner(), town).projects().getFirst().lack().any(), "Das Fenster sagt nicht, was fehlt: " + builder(s, builder)))
                .thenExecute(() -> {
                    // jetzt liegt alles da – aber zu essen gibt es nichts mehr, und sein Bett ist fort
                    TownStorage.supply(level, helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.HOUSE.costs());
                    builder.setFedDay(TownLife.day(level) - 1);
                    builder.mealTick(level);
                    BlockPos bed = builder.getBed();
                    helper.assertTrue(builder.isHungry() && bed != null, "Der Baumeister ist satt oder hatte kein Bett");
                    bed(level, bed, level.getBlockState(bed).getValue(BedBlock.FACING), false);
                    before[0] = house.progress;
                })
                .thenWaitUntil(() -> helper.assertTrue(builder.getBed() == null && house.progress >= before[0] + 80 && pause(s, 0) == TownView.Pause.HUNGRY,
                        "Hungrig und ohne Bett baut er nicht weiter (seit Schritt " + before[0] + "), das Fenster sagt " + pause(s, 0) + ": " + builder(s, builder)))
                .thenExecute(() -> {
                    helper.assertTrue(builder.isHungry(), "Er hat doch gegessen");
                    s.end(helper);
                })
                .thenSucceed();
    }

    /**
     * Beim Testen gemeldet: „Die Bauarbeiter arbeiten noch nicht zuverlässig.“ In einem Brunnenschacht reicht kein Stehplatz an die Blöcke heran, und
     * vor jedem einzelnen wartete der Baumeister 20 Sekunden – ein Brunnen dauerte Tage. Jetzt ist er in weniger als einem Tag fertig, und er
     * steht nie länger als eine Viertelminute herum.
     */
    private static void shaft(GameTestHelper helper) {
        Setup s = setup(helper);
        ServerLevel level = s.level();
        Town town = s.town();
        BlockPos banner = town.banner();
        for (BlockPos p : BlockPos.betweenClosed(banner.offset(-20, -14, -20), banner.offset(20, -1, 20))) {
            level.setBlock(p, p.getY() == banner.getY() - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        TownStorage.supply(level, helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.WELL.costs(BuildingType.WELL.firstOffered()));
        CitizenEntity builder = spawn(helper, town, Profession.BUILDER);
        Town.Project well = TownManager.startProject(level, town, BuildingType.WELL, BuildingType.WELL.firstOffered(), banner.offset(-10, 0, 8), Rotation.NONE);
        long start = helper.getTick();
        int[] seen = {-1, 0, 0};
        helper.onEachTick(() -> {
            if (town.projects().contains(well) && Math.floorMod(level.getOverworldClockTime(), 24000L) < CitizenEntity.BUILDER_UNTIL - 200) {
                seen[1] = well.progress == seen[0] ? seen[1] + 1 : 0;
                seen[0] = well.progress;
                seen[2] = Math.max(seen[2], seen[1]);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!town.projects().contains(well), "Der Brunnen ist nach " + (helper.getTick() - start) + " Ticks noch nicht fertig: "
                    + builder(s, builder));
            KingdomsAtWar.LOGGER.info("[Test] Brunnen fertig nach {} Ticks, längste Pause {}", helper.getTick() - start, seen[2]);
            helper.assertTrue(seen[2] <= 400, "Er stand " + seen[2] + " Ticks am Stück herum");
            s.end(helper);
        });
    }

    /** Die Sicherung: Hält irgendetwas den Baumeister auf (hier ist er wie gelähmt), wächst die Baustelle mit den Baustoffen des Lagers trotzdem. */
    private static void guard(GameTestHelper helper) {
        Setup s = setup(helper);
        TownStorage.supply(s.level(), helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.HOUSE.costs());
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        builder.setNoAi(true);
        Town.Project house = TownManager.startProject(s.level(), s.town(), BuildingType.HOUSE, s.town().banner().offset(-12, 0, 8), Rotation.NONE);
        int before = CatchUp.rescues();
        int stone = TownStorage.counts(s.level(), s.town())[Material.STONE.ordinal()];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(CatchUp.rescues() >= before + 2 && house.progress > 40,
                        "Die Sicherung greift nicht ein: " + builder(s, builder)))
                .thenExecute(() -> {
                    helper.assertTrue(TownStorage.counts(s.level(), s.town())[Material.STONE.ordinal()] < stone || builder.stock(Material.STONE) > 0,
                            "Sie baut ohne Baustoffe");
                    s.end(helper);
                })
                .thenSucceed();
    }

    /** Über die Truhen des Lagers lässt sich nichts bauen (vorher räumte der Baumeister sie weg und wartete dann für immer auf Baustoffe). */
    private static void storageSite(GameTestHelper helper) {
        Setup s = setup(helper);
        chest(helper, new ItemStack(Items.OAK_LOG, 5));
        BlockPos box = helper.absolutePos(CENTER.offset(3, 0, 0));
        int design = BuildingType.HOUSE.firstOffered();
        BoundingBox plan = BuildingType.HOUSE.blueprint(design).bounds();
        // die Ecke des Hauses liegt auf der Truhe, das Banner daneben
        BlockPos over = new BlockPos(box.getX() - plan.minX(), box.getY(), box.getZ() - plan.minZ());
        helper.assertValueEqual(TownManager.check(s.level(), s.town(), BuildingType.HOUSE.blueprint(design), over, Rotation.NONE),
                TownManager.PlaceResult.STORAGE, "Haus auf der Truhe");
        helper.assertTrue(TownStorage.exists(s.level(), s.town()), "Das Lager ist fort");
        s.end(helper);
        helper.succeed();
    }

    /**
     * Die Baustoffe liegen in einer Truhe, die zu weit vom Banner steht: Der Rat sagt, in welcher (eine ungeöffnete Schatztruhe verrät er
     * nicht). Kommen sie ins Lager, baut der Baumeister los.
     */
    private static void strayChest(GameTestHelper helper) {
        Setup s = setup(helper);
        Container storage = chest(helper);
        BlockPos far = helper.absolutePos(CENTER.offset(-9, 0, 2));
        s.level().setBlock(far, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var box = (net.minecraft.world.level.block.entity.ChestBlockEntity) s.level().getBlockEntity(far);
        helper.assertValueEqual(TownManager.placeProject(s.owner(), BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 37, 37), Rotation.NONE),
                TownManager.PlaceResult.PLACED, "Baustelle");
        spawn(helper, s.town(), Profession.BUILDER);
        Town.Project project = s.town().projects().getFirst();
        int[] before = {0};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(project.waiting != null, "Der Baumeister wartet nicht auf Baustoffe"))
                .thenExecute(() -> {
                    helper.assertTrue(!advice(s.level(), s.town()).contains("stray"), "Der Rat spricht von einer leeren Truhe");
                    box.setItem(3, new ItemStack(Items.COBBLESTONE, 40));
                    box.setItem(4, new ItemStack(Items.OAK_LOG, 40));
                    box.setItem(5, new ItemStack(Items.IRON_INGOT, 40));
                    helper.assertValueEqual(TownStorage.stray(s.level(), s.town(), project.waiting, null), far, "Die Truhe abseits des Lagers");
                    helper.assertTrue(advice(s.level(), s.town()).contains("stray"), "Der Rat sagt nichts zu der Truhe: " + advice(s.level(), s.town()));
                    // im Lager zählt sie nicht als verirrt
                    helper.assertTrue(TownStorage.stray(s.level(), s.town(), null, Items.DIAMOND) == null, "Diamanten, die es nicht gibt");
                    before[0] = project.progress;
                    for (int i = 3; i <= 5; i++) {
                        storage.setItem(i, box.getItem(i).copy());
                    }
                    box.clearContent();
                })
                .thenWaitUntil(() -> helper.assertTrue(project.progress > before[0] + 20, "Mit Baustoffen im Lager baut er nicht weiter"))
                .thenExecute(() -> s.end(helper))
                .thenSucceed();
    }

    // =====================================================================================
    // Der Rat des Vogts
    // =====================================================================================

    /**
     * Wer nur dem Rat im Stadtfenster folgt, kommt vom ersten Banner bis zur Stadt und zum Thronsaal – ohne Sackgasse und ohne dass er je
     * etwas rät, das nicht geht. (Die Häuser entstehen hier im Nu und weit draußen; es geht um die Logik, nicht ums Bauen.)
     */
    private static void advicePath(GameTestHelper helper) {
        Setup s = setup(helper);
        Town town = s.town();
        List<String> path = new ArrayList<>();
        Container[] storage = {null};
        TownTier seen = TownTier.CAMP;
        int steps = 0;
        for (; steps < 160; steps++) {
            List<Component> now = Advice.of(s.level(), town, TownFood.pantry(s.level(), town));
            helper.assertTrue(!now.isEmpty(), "Der Rat verstummt nach " + path);
            Component first = now.getFirst();
            String id = Advice.id(first);
            path.add(id);
            Object[] args = ((net.minecraft.network.chat.contents.TranslatableContents) first.getContents()).getArgs();
            if (town.tier() != seen) {
                KingdomsAtWar.LOGGER.info("[Test] Der Rat führt nach {} Schritten zur Stufe {}", steps, town.tier());
                seen = town.tier();
            }
            switch (id) {
                case "no_builder" -> hire(helper, s, Profession.BUILDER);
                case "no_storage" -> storage[0] = chest(helper, new ItemStack(Items.BREAD, 8));
                case "food_field", "food_no_field" -> build(helper, s, BuildingType.FIELD);
                case "food_farmer" -> hire(helper, s, Profession.FARMER);
                case "food_low", "hungry", "hungry_one" -> storage[0].setItem(0, new ItemStack(Items.BREAD, 64));
                case "homeless", "homeless_one" -> build(helper, s, type(args[args.length - 1]));
                case "vacancy" -> hire(helper, s, profession(args[1]));
                case "next_hire" -> hire(helper, s, profession(args[2]));
                case "next_build" -> build(helper, s, type(args[0]));
                case "next_homes", "next_work" -> build(helper, s, type(args[2]));
                case "all_well" -> {
                    helper.assertValueEqual(town.tier(), TownTier.CITY, "Alles gut, aber keine Stadt");
                    helper.assertValueEqual(town.count(BuildingType.THRONE_HALL), 1, "Alles gut, aber kein Thronsaal");
                    KingdomsAtWar.LOGGER.info("[Test] Der Rat führt in {} Schritten vom Lager zur Stadt mit Thronsaal: {}", steps, path);
                    s.end(helper);
                    helper.succeed();
                    return;
                }
                default -> helper.fail("Unerwarteter Rat „" + id + "“ nach " + path);
            }
            // je mehr Leute, desto mehr Brot
            if (storage[0] != null && TownFood.days(TownFood.pantry(s.level(), town), TownLife.eaters(s.level(), town), TownLife.meal(town)) < 2
                    && town.count(Profession.FARMER) > 0) {
                storage[0].setItem(1, new ItemStack(Items.BREAD, 64));
            }
        }
        helper.fail("Nach " + steps + " Schritten erst " + town.tier() + " mit " + town.residents().size() + " Bewohnern: " + path);
    }

    private static String key(Object name) {
        return name instanceof Component c && c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
    }

    private static BuildingType type(Object name) {
        for (BuildingType type : BuildingType.values()) {
            if (type.translationKey().equals(key(name))) {
                return type;
            }
        }
        throw new IllegalStateException("Kein Gebäude: " + name);
    }

    private static Profession profession(Object name) {
        for (Profession profession : Profession.values()) {
            if (profession.translationKey().equals(key(name))) {
                return profession;
            }
        }
        throw new IllegalStateException("Kein Beruf: " + name);
    }

    private static void hire(GameTestHelper helper, Setup s, Profession profession) {
        helper.assertValueEqual(TownManager.hire(s.owner(), s.town(), profession), TownManager.HireResult.HIRED, "Der Rat rät zu einem "
                + profession.id() + " (" + s.town().residents().size() + " Bewohner)");
    }

    /** Ein Gebäude, das der Rat empfiehlt: Die Stufe muss es erlauben; es steht weit draußen (nicht geladen, also gilt es als heil). */
    private static void build(GameTestHelper helper, Setup s, BuildingType type) {
        helper.assertTrue(type.tier().ordinal() <= s.town().tier().ordinal(), "Der Rat rät zu " + type.id() + ", das ist aber noch nicht erlaubt");
        int n = s.town().buildings().size();
        s.town().addBuilding(new Town.Building(type, s.town().banner().offset(20000 + 100 * n, 0, 20000), Rotation.NONE, 0));
        TownManager.assignHomes(s.level(), s.town());
    }

    // =====================================================================================
    // Warum eine Baustelle ruht
    // =====================================================================================

    private static TownView.Pause pause(Setup s, int index) {
        return TownView.of(s.owner(), s.town()).projects().get(index).pauseValue();
    }

    /**
     * Die Karte einer Baustelle sagt, warum gerade niemand baut: kein Baumeister, noch nicht an der Reihe, Baustoffe fehlen, der Baumeister
     * hungert, es ist Alarm, er hat Feierabend. Und der Herr kann die zweite vorziehen – auch ein Mitregent, aber kein Fremder.
     */
    private static void pause(GameTestHelper helper) {
        Setup s = setup(helper);
        BlockPos one = originFor(helper, BuildingType.HOUSE, 11, 11);
        BlockPos two = originFor(helper, BuildingType.FIELD, 37, 11);
        chest(helper);
        for (var site : List.of(java.util.Map.entry(BuildingType.HOUSE, one), java.util.Map.entry(BuildingType.FIELD, two))) {
            helper.assertValueEqual(TownManager.placeProject(s.owner(), site.getKey(), site.getValue(), Rotation.NONE), TownManager.PlaceResult.PLACED,
                    "Baustelle " + site.getKey().id());
        }
        helper.assertValueEqual(pause(s, 0), TownView.Pause.NO_BUILDER, "Ohne Baumeister");
        helper.assertTrue(advice(s.level(), s.town()).contains("no_builder"), "Der Rat verlangt keinen Baumeister");
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        ServerPlayer guest = player(helper, new BlockPos(22, 1, 27));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(pause(s, 0), TownView.Pause.MATERIAL, "Ohne Baustoffe"))
                .thenExecute(() -> {
                    helper.assertValueEqual(pause(s, 1), TownView.Pause.NEXT, "Die zweite Baustelle");
                    helper.assertTrue(advice(s.level(), s.town()).stream().anyMatch(a -> a.startsWith("waiting")), "Der Rat sagt nicht, worauf gewartet wird");
                    helper.assertTrue(!advice(s.level(), s.town()).contains("waiting_helper") || s.town().tier().ordinal() >= TownTier.VILLAGE.ordinal()
                            || s.town().projects().getFirst().waiting == Material.WOOD, "Der Rat empfiehlt einen Bergmann, obwohl noch keine Mine erlaubt ist");
                    helper.assertTrue(TownView.of(s.owner(), s.town()).residents().getFirst().idle() == Idle.MATERIAL, "Warum der Baumeister wartet");
                    // ein Fremder darf die Reihenfolge nicht ändern, der Herr schon
                    TownActions.handle(guest, s.town().banner(), TownActions.PREFER, 1, TownActions.place(two));
                    helper.assertValueEqual(s.town().projects().getFirst().origin, one, "Ein Fremder ändert die Reihenfolge");
                    TownActions.handle(s.owner(), s.town().banner(), TownActions.PREFER, 1, TownActions.place(two));
                    helper.assertValueEqual(s.town().projects().getFirst().origin, two, "Das Feld kommt nicht zuerst dran");
                    helper.assertValueEqual(TownManager.appoint(s.owner(), s.town(), guest), TownManager.CouncilResult.APPOINTED, "Mitregent");
                    TownActions.handle(guest, s.town().banner(), TownActions.PREFER, 1, TownActions.place(one));
                    helper.assertValueEqual(s.town().projects().getFirst().origin, one, "Der Mitregent darf die Reihenfolge nicht ändern");
                    // ein Knopf für etwas, das es nicht mehr gibt, trifft nie das Nächste in der Liste
                    TownActions.handle(guest, s.town().banner(), TownActions.CANCEL, 0, TownActions.place(one.above(40)));
                    helper.assertValueEqual(s.town().projects().size(), 2, "Falsche Baustelle abgebrochen");
                    // Hunger
                    builder.setFedDay(TownLife.day(s.level()) - 1);
                    builder.mealTick(s.level());
                    // (mit leerem Magen baute er weiter – hier fehlen aber vor allem Baustoffe)
                    helper.assertValueEqual(pause(s, 0), TownView.Pause.MATERIAL, "Hungrig und ohne Baustoffe");
                    helper.assertTrue(advice(s.level(), s.town()).contains("hungry_one"), "Der Rat nennt den Hunger nicht: " + advice(s.level(), s.town()));
                    builder.setFedDay(TownLife.day(s.level()));
                    builder.mealTick(s.level());
                    // Nacht
                    helper.setTime(13000);
                    helper.assertValueEqual(pause(s, 0), TownView.Pause.OFF, "Nachts");
                    helper.assertValueEqual(builder.idle(), Idle.NO_BED, "Nachts ohne Bett");
                    helper.setTime(1000);
                    // Alarm
                    Zombie zombie = zombie(helper, builder.position().add(1.0, 0.0, 0.0));
                    builder.hurtServer(s.level(), s.level().damageSources().mobAttack(zombie), 1.0f);
                    zombie.discard();
                    helper.assertValueEqual(pause(s, 0), TownView.Pause.ALARM, "Bei Alarm");
                    TownLife.forget(s.town());
                    leave(helper, guest);
                    s.end(helper);
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Das Banner
    // =====================================================================================

    /** Setzt ein Stadtbanner, wie ein Spieler es tut (mit allem, was der Block dabei macht); bleibt es stehen? */
    private static boolean plant(ServerLevel level, ServerPlayer player, BlockPos pos) {
        Block banner = ModBlocks.TOWN_BANNER.get();
        level.setBlock(pos, banner.defaultBlockState(), Block.UPDATE_ALL);
        banner.setPlacedBy(level, pos, banner.defaultBlockState(), player, new ItemStack(banner));
        return level.getBlockState(pos).is(banner) && level.getBlockState(pos.above()).is(banner);
    }

    private static int banners(ServerPlayer player) {
        return player.getInventory().countItem(ModBlocks.TOWN_BANNER.get().asItem());
    }

    /** Eine Stelle weit weg vom Testgelände, mit festem Boden und zwei freien Blöcken darüber. */
    private static BlockPos away(ServerLevel level, BlockPos pos) {
        level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        return pos;
    }

    /**
     * Das Banner gehört zu seiner Siedlung: Im Nether und weit weg von ihren Häusern nimmt sie es nicht an (es kommt zurück ins Gepäck).
     * Eine Siedlung, die in einer älteren Version ihr Banner so verlor, bekommt wieder eines. Und ein Lager ohne Häuser zieht um, wohin sein
     * Herr will – seine Leute kommen nach.
     */
    private static void banner(GameTestHelper helper) {
        Setup s = setup(helper);
        ServerLevel level = s.level();
        BlockPos home = s.town().banner();
        ServerLevel nether = s.server().getLevel(Level.NETHER);
        BlockPos hell = away(nether, new BlockPos(40, 70, 40));
        BlockPos far = away(level, home.offset(600, 0, 0));
        TownManager.buildInstantly(level, s.town(), BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 11, 11), Rotation.NONE);
        helper.assertTrue(!plant(level, s.owner(), home.offset(5, 0, 5)) && banners(s.owner()) == 1, "Ein zweites Banner bleibt stehen");
        // ein Haus weit draußen (von früher, als das Banner noch überallhin durfte): Niemand geht hin, es gehört nur nicht mehr dazu
        remote(s, BuildingType.MARKET);
        BlockPos lost = s.town().buildings().getLast().origin();
        helper.assertValueEqual(TownView.of(s.owner(), s.town()).care().buildings().getLast().busy(), 3, "Das Haus weit draußen im Fenster");
        helper.assertValueEqual(Upkeep.demolish(s.owner(), s.town(), lost), Upkeep.Result.RELEASED, "Weit draußen reißt niemand etwas ab");
        helper.assertTrue(s.town().projects().isEmpty() && s.town().buildings().size() == 1, "Das Haus weit draußen gehört noch dazu");
        // so sah es nach dem Fehler aus: Die Siedlung hat „ein Banner“, aber an einer Stelle, an der gar keines steht
        CompoundTag tag = (CompoundTag) Town.CODEC.encodeStart(NbtOps.INSTANCE, s.town()).getOrThrow();
        tag.putIntArray("banner", new int[] {home.getX() + 900, home.getY(), home.getZ()});
        tag.putBoolean("has_banner", true);
        Town broken = Town.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        clearTowns(s.server());
        level.destroyBlock(home, false);
        Towns.of(s.server()).add(broken);
        helper.assertTrue(!plant(nether, s.owner(), hell) && banners(s.owner()) == 2, "Im Nether bleibt das Banner stehen");
        helper.assertTrue(!plant(level, s.owner(), far) && banners(s.owner()) == 3 && !broken.hasBanner(), "Weit weg von den Häusern bleibt es stehen");
        BlockPos beside = home.offset(6, 0, 0);
        helper.assertTrue(plant(level, s.owner(), beside) && broken.hasBanner() && broken.banner().equals(beside), "Neben den Häusern steht es nicht");
        helper.assertTrue(Towns.of(s.server()).byBanner(level.dimension(), beside) == broken, "Das neue Banner gehört nicht zur Siedlung");
        // ein Lager ohne Häuser darf umziehen
        clearTowns(s.server());
        level.destroyBlock(beside, false);
        helper.assertTrue(plant(level, s.owner(), home), "Ein neues Lager");
        Town camp = Towns.of(s.server()).byOwner(s.owner().getUUID());
        CitizenEntity citizen = spawn(helper, camp, Profession.BUILDER);
        level.destroyBlock(home, false);
        helper.assertTrue(!camp.hasBanner() && plant(level, s.owner(), far) && camp.banner().equals(far), "Das Lager zieht nicht um");
        helper.succeedWhen(() -> {
            helper.assertTrue(citizen.blockPosition().closerThan(far, 8.0), "Der Baumeister bleibt zurück: " + helper.relativePos(citizen.blockPosition()));
            helper.assertTrue(camp.residents().size() == 1 && !citizen.isRemoved(), "Der Baumeister gehört nicht mehr dazu");
            level.destroyBlock(far, false);
            s.end(helper);
        });
    }

    // =====================================================================================
    // Zwei Siedlungen
    // =====================================================================================

    /** Zwei Herren, zwei Siedlungen: Alarm, Bedarf, Lager, Hunger und Zuzug der einen gehen die andere nichts an. */
    private static void twoTowns(GameTestHelper helper) {
        Setup s = setup(helper);
        ServerPlayer neighbour = player(helper, new BlockPos(20, 1, 27));
        Town other = Town.found(neighbour.getUUID(), "Nachbar", "Nebenan", Level.OVERWORLD, s.town().banner().offset(400, 0, 0), s.level().getGameTime());
        Towns.of(s.server()).add(other);
        chest(helper, new ItemStack(Items.OAK_LOG, 10), new ItemStack(Items.BREAD, 20));
        helper.assertTrue(TownStorage.counts(s.level(), s.town())[0] == 40 && TownStorage.counts(s.level(), other)[0] == 0, "Das Lager zählt für beide");
        helper.assertTrue(TownFood.pantry(s.level(), s.town()) == 100 && TownFood.pantry(s.level(), other) == 0, "Das Essen zählt für beide");
        TownManager.startProject(s.level(), s.town(), BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 11, 11), Rotation.NONE);
        helper.assertTrue(sum(TownLife.needs(s.level(), s.town())) > 0 && sum(TownLife.needs(s.level(), other)) == 0, "Der Bedarf zählt für beide");
        CitizenEntity mine = spawn(helper, s.town(), Profession.BUILDER);
        Zombie zombie = zombie(helper, mine.position().add(1.0, 0.0, 0.0));
        mine.hurtServer(s.level(), s.level().damageSources().mobAttack(zombie), 1.0f);
        zombie.discard();
        helper.assertTrue(TownLife.alarm(s.level(), s.town()) && !TownLife.alarm(s.level(), other), "Der Alarm gilt für beide");
        // der Nachbar hat hier nichts zu sagen
        BlockPos site = s.town().projects().getFirst().origin;
        TownActions.handle(neighbour, s.town().banner(), TownActions.CANCEL, 0, TownActions.place(site));
        TownActions.handle(neighbour, s.town().banner(), TownActions.DISMISS, 0, mine.getUUID().toString());
        TownActions.handle(neighbour, s.town().banner(), TownActions.SETTLERS, 0, "");
        helper.assertTrue(s.town().projects().size() == 1 && s.town().residents().size() == 1 && s.town().life().settlers, "Der Nachbar regiert mit");
        TownView foreign = TownView.of(neighbour, s.town());
        helper.assertTrue(!foreign.isOwner() && foreign.care().advice().isEmpty() && foreign.reign().isEmpty(), "Der Nachbar sieht den Rat des Vogts");
        // entlassen, während er nicht geladen ist: Er geht, sobald er wieder da ist (und bringt weg, was er trägt)
        mine.addStock(Material.WOOD, 12);
        CompoundTag saved = save(helper, mine);
        UUID id = mine.getUUID();
        mine.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        TownManager.dismiss(s.owner(), s.town(), id);
        helper.assertTrue(s.town().residents().isEmpty() && s.town().life().dismissed.contains(id), "Der Entlassene ist nicht vorgemerkt");
        CitizenEntity back = load(helper, saved);
        helper.succeedWhen(() -> {
            helper.assertTrue(back.isRemoved(), "Der Entlassene arbeitet weiter");
            helper.assertTrue(s.town().residents().isEmpty() && s.town().life().dismissed.isEmpty(), "Der Entlassene steht wieder im Buch");
            helper.assertValueEqual(TownStorage.counts(s.level(), s.town())[0], 52, "Holz, das er bei sich trug");
            leave(helper, neighbour);
            s.end(helper);
        });
    }

    private static CompoundTag save(GameTestHelper helper, CitizenEntity citizen) {
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess());
        citizen.saveWithoutId(out);
        return out.buildResult();
    }

    private static CitizenEntity load(GameTestHelper helper, CompoundTag tag) {
        CitizenEntity citizen = ModEntities.CITIZEN.get().create(helper.getLevel(), EntitySpawnReason.LOAD);
        citizen.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess(), tag));
        helper.assertTrue(helper.getLevel().addFreshEntity(citizen), "Bürger lässt sich nicht wieder in die Welt setzen");
        return citizen;
    }

    // =====================================================================================
    // Nachholen
    // =====================================================================================

    /**
     * Nachholen wie vor Ort: Das Lager ist leer, aber der Holzfäller hat in der Zwischenzeit Bäume gefällt – was die Baustelle braucht,
     * liegt im Lager, und der Baumeister hat damit schon weitergebaut (hungrig halb so schnell). Und wer gearbeitet hat, hat auch gegessen.
     */
    private static void catchUp(GameTestHelper helper) {
        Setup s = setup(helper);
        TownManager.buildInstantly(s.level(), s.town(), BuildingType.LUMBER_HUT, originFor(helper, BuildingType.LUMBER_HUT, 11, 11), Rotation.NONE);
        chest(helper);
        CitizenEntity builder = spawn(helper, s.town(), Profession.BUILDER);
        CitizenEntity lumberjack = spawn(helper, s.town(), Profession.LUMBERJACK);
        builder.setNoAi(true);
        lumberjack.setNoAi(true);
        helper.assertValueEqual(TownManager.placeProject(s.owner(), BuildingType.FIELD, originFor(helper, BuildingType.FIELD, 37, 11), Rotation.NONE),
                TownManager.PlaceResult.PLACED, "Baustelle");
        // er baut mit dem Holz des Holzfällers – auch hungrig
        long now = s.level().getOverworldClockTime() + 24000L * 5;
        builder.setFedDay(TownLife.day(s.level()) - 1);
        builder.mealTick(s.level());
        helper.assertTrue(builder.isHungry(), "Der Baumeister ist satt");
        CatchUp.Result first = CatchUp.run(s.level(), s.town(), now - 24000, now);
        helper.assertTrue(first.wood() > 0 && first.built() > 30, "Der Baumeister hat kaum gebaut: " + first);
        // … aber nur halb so schnell: gleiche Zeit, gleiche Baustelle, alle Baustoffe da
        helper.assertValueEqual(TownManager.placeProject(s.owner(), BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 37, 36), Rotation.NONE),
                TownManager.PlaceResult.PLACED, "Zweite Baustelle");
        helper.assertTrue(s.town().projects().size() == 1 || TownManager.prefer(s.owner(), s.town(), 1), "Das Haus kommt nicht zuerst dran");
        TownStorage.supply(s.level(), helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.HOUSE.costs());
        long morning = Math.floorDiv(now, 24000L) * 24000L + 2000;
        helper.assertValueEqual(CatchUp.run(s.level(), s.town(), morning, morning + 1000).built(), 40, "Bauschritte in tausend Ticks mit leerem Magen");
        builder.setFedDay(TownLife.day(s.level()));
        builder.mealTick(s.level());
        helper.assertValueEqual(CatchUp.run(s.level(), s.town(), morning, morning + 1000).built(), 80, "Bauschritte in tausend Ticks satt");
        // wer gearbeitet hat, hat auch gegessen: zwei Leute an zwei Tagen vier Mahlzeiten – und für heute bleibt immer genug
        Container larder = chest(helper);
        larder.clearContent();
        larder.setItem(0, new ItemStack(Items.BREAD, 20));
        CatchUp.run(s.level(), s.town(), now - 24000L * 5, now);
        helper.assertValueEqual(count(s.level(), s.town(), Items.BREAD), 15, "Brot nach fünf Tagen Abwesenheit");
        CatchUp.run(s.level(), s.town(), now - 24000, now);
        helper.assertValueEqual(count(s.level(), s.town(), Items.BREAD), 15, "Brot nach einem Tag (heute essen sie erst noch)");
        larder.clearContent();
        larder.setItem(0, new ItemStack(Items.BREAD, 4));
        CatchUp.run(s.level(), s.town(), now - 24000L * 5, now);
        helper.assertValueEqual(count(s.level(), s.town(), Items.BREAD), 4, "Das letzte Brot bleibt für heute");
        s.end(helper);
        helper.succeed();
    }

    // =====================================================================================
    // Texte
    // =====================================================================================

    /** Zu jedem Grund, Rat und Ergebnis gibt es einen Text, auf Deutsch und auf Englisch. */
    private static void texts(GameTestHelper helper) {
        List<String> keys = new ArrayList<>();
        for (Idle idle : Idle.values()) {
            keys.add(idle.key());
            if (idle != Idle.NONE) {
                keys.add(idle.key() + ".help");
            }
            if (!idle.icon().isEmpty()) {
                keys.add("entity.kingdomsatwar.citizen.woe." + idle.name().toLowerCase(java.util.Locale.ROOT));
            }
        }
        for (TownView.Pause pause : TownView.Pause.values()) {
            if (pause != TownView.Pause.NONE) {
                keys.addAll(List.of(pause.key(), pause.key() + ".full", pause.key() + ".help"));
            }
        }
        for (TownLife.Welcome welcome : TownLife.Welcome.values()) {
            keys.add(welcome.key());
        }
        for (Upkeep.Result result : Upkeep.Result.values()) {
            keys.add(result.key());
        }
        for (TownManager.FoundResult result : TownManager.FoundResult.values()) {
            keys.add(result.key());
        }
        for (String reason : List.of("well", "garden", "tavern", "homeless", "damage", "grief")) {
            keys.add("reign.kingdomsatwar.reason." + reason);
        }
        for (int state = 0; state <= 9; state++) {
            keys.add("gui.kingdomsatwar.town.state." + state);
        }
        Advice.IDS.forEach(id -> keys.add("advice.kingdomsatwar." + id));
        List<String> missing = new ArrayList<>();
        for (String lang : List.of("de_de", "en_us")) {
            try (var in = KingdomsAtWar.class.getResourceAsStream("/assets/kingdomsatwar/lang/" + lang + ".json")) {
                helper.assertTrue(in != null, "Sprachdatei " + lang + " fehlt");
                var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                keys.stream().filter(k -> !json.has(k) || json.get(k).getAsString().isBlank()).forEach(k -> missing.add(lang + ": " + k));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        helper.assertTrue(missing.isEmpty(), "Texte fehlen: " + missing);
        helper.succeed();
    }
}
