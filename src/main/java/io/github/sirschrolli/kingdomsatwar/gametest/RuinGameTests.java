package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;

import io.github.sirschrolli.kingdomsatwar.war.ruin.DisplacedEntity;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Ruin;
import io.github.sirschrolli.kingdomsatwar.war.ruin.RuinTestAccess;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Geplünderte Dörfer und Flüchtlinge (Teil 10): Ein Haus brennt ab, ohne dass etwas in der Luft hängt, und steht nach dem Aufbau wieder genau so da; wer flieht, findet ein neues Zuhause. */
final class RuinGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BURN = test("ruin_burn", RuinGameTests::burn);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFUGEES = test("ruin_refugees", RuinGameTests::refugees);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHILDREN = test("ruin_children", RuinGameTests::children);

    private RuinGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, BURN, "ruin_burn", 200);
        TownGameTests.own(event, REFUGEES, "ruin_refugees", 2600);
        TownGameTests.own(event, CHILDREN, "ruin_children", 1500);
    }

    /** Zwei Kinder auf einer Wiese fangen an zu spielen, und einer fängt den anderen. */
    private static void children(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);

        List<DisplacedEntity> kids = RuinTestAccess.kids(level, helper.absoluteVec(new Vec3(20.5, TownGameTests.ground(helper), 20.5)), 5.0);
        boolean[] caught = {false};
        ModGameTests.await(helper, () -> RuinTestAccess.plays(kids.get(0)) && RuinTestAccess.plays(kids.get(1)), 500, () -> "Die Kinder spielen nicht", () ->
                ModGameTests.await(helper, () -> {
                    caught[0] |= "jubelt".equals(kids.get(0).posture()) || "jubelt".equals(kids.get(1).posture());
                    return caught[0];
                }, 800, () -> "Keiner fängt den anderen: " + Math.sqrt(kids.get(0).distanceToSqr(kids.get(1))), () -> {
                    kids.forEach(net.minecraft.world.entity.Entity::discard);
                    helper.succeed();
                }));
    }

    private static void burn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (VillageStyle style : VillageStyle.values()) {
            for (VillageBuilding kind : List.of(VillageBuilding.HOUSE, VillageBuilding.HOUSE_LARGE, VillageBuilding.BAKERY, VillageBuilding.SMITHY)) {
                TownGameTests.clearArea(helper);
                KingdomVillagePiece piece = VillageGameTests.build(helper, style, kind, new BlockPos(20, TownGameTests.ground(helper), 18), Rotation.NONE);
                BoundingBox box = piece.house();
                String what = style.id() + "/" + kind.id();
                helper.assertTrue(box != null, what + ": ohne Grundfläche");
                Map<BlockPos, BlockState> before = new HashMap<>();
                int roof = 0;
                int chests = 0;
                for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 3, box.minY() - 1, box.minZ() - 3, box.maxX() + 3, box.maxY() + 2, box.maxZ() + 3)) {
                    BlockState state = level.getBlockState(pos);
                    before.put(pos.immutable(), state);
                    roof += pos.getY() > box.minY() + 9 && !state.isAir() ? 1 : 0;
                    chests += state.hasBlockEntity() && box.isInside(pos) ? 1 : 0;
                }
                Ruin ruin = RuinTestAccess.burn(level, box, kind.id());
                Ruin.House house = ruin.houses().getFirst();
                int left = 0;
                int charred = 0;
                int kept = 0;
                for (BlockPos pos : before.keySet()) {
                    BlockState state = level.getBlockState(pos);
                    left += pos.getY() > box.minY() + 9 && !state.isAir() ? 1 : 0;
                    charred += state.is(ModBlocks.CHARRED_LOG.get()) || state.is(ModBlocks.CHARRED_PLANKS.base().get()) || state.is(ModBlocks.CHARRED_PLANKS.slab().get()) ? 1 : 0;
                    kept += state.hasBlockEntity() && box.isInside(pos) ? 1 : 0;
                    // nichts schwebt: Ein voller Block hat mindestens einen festen Nachbarn
                    if (!state.isAir() && state.isCollisionShapeFullBlock(level, pos) && pos.getY() > box.minY() + 3) {
                        boolean held = false;
                        for (Direction side : Direction.values()) {
                            held |= level.getBlockState(pos.relative(side)).isSolid();
                        }
                        helper.assertTrue(held, what + ": " + state + " schwebt bei " + pos.subtract(new BlockPos(box.minX(), box.minY(), box.minZ())).toShortString());
                    }
                }
                helper.assertTrue(house.size() > 150 && charred >= 20, what + ": nur " + house.size() + " Blöcke verändert, " + charred + " verkohlt");
                helper.assertTrue(roof == 0 || left < roof * 0.3, what + ": vom Dach stehen noch " + left + " von " + roof);
                helper.assertTrue(kept >= chests - 3, what + ": " + (chests - kept) + " Truhen und Ähnliches sind fort");
                helper.assertTrue(house.need(Ruin.WOOD) >= 16 && house.need(Ruin.STONE) >= 8 && house.need(Ruin.BREAD) >= 3 && !house.supplied() && !house.stands(), what + ": braucht nichts");
                // mitten im Bau speichern und laden
                RuinTestAccess.supply(house);
                RuinTestAccess.build(level, ruin, house, house.size() / 3);
                ruin = RuinTestAccess.reload(level, ruin);
                house = ruin.houses().getFirst();
                helper.assertTrue(house.supplied() && !house.stands() && house.built() > 0.1f, what + ": nach dem Laden bei " + house.built());
                for (int i = 0; i < 4000 && !house.stands(); i++) {
                    RuinTestAccess.build(level, ruin, house, 8);
                }
                helper.assertTrue(house.stands(), what + ": wird nicht fertig (" + house.built() + ")");
                int wrong = 0;
                String first = "";
                for (Map.Entry<BlockPos, BlockState> entry : before.entrySet()) {
                    BlockState state = level.getBlockState(entry.getKey());
                    if (state != entry.getValue() && !state.is(Blocks.GRASS_BLOCK) && !state.is(Blocks.DIRT)) {
                        wrong++;
                        first = entry.getValue() + " → " + state;
                    }
                }
                helper.assertTrue(wrong == 0, what + ": " + wrong + " Blöcke stehen anders da als vorher, etwa " + first);
                level.getEntitiesOfClass(LivingEntity.class, AABB.of(box).inflate(20.0), e -> e instanceof io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity)
                        .forEach(LivingEntity::discard);
            }
        }
        TownGameTests.clearArea(helper);
        helper.succeed();
    }

    private static List<DisplacedEntity> people(GameTestHelper helper, DisplacedEntity.Role role) {
        return helper.getLevel().getEntitiesOfClass(DisplacedEntity.class, new AABB(helper.absolutePos(new BlockPos(24, 2, 24))).inflate(110.0, 40.0, 110.0), e -> e.role() == role);
    }

    private static void refugees(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        Refugees.reset(level);
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Zuflucht", helper.absoluteVec(new Vec3(24.5, y, 30.5)), 180.0f);
        Town town = TownGameTests.found(helper, lord, new BlockPos(24, y, 24));
        TownManager.buildInstantly(level, town, BuildingType.HOUSE, TownGameTests.originFor(helper, BuildingType.HOUSE, 12, 12), Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.HOUSE, TownGameTests.originFor(helper, BuildingType.HOUSE, 36, 12), Rotation.NONE);
        int beds = town.freeBeds();
        helper.assertTrue(beds >= 3, "Nur " + beds + " Betten");
        Refugees.edge = 21.0;
        helper.assertTrue(Refugees.force(level, town) && Refugees.first(level) == Refugees.Stage.ROAD, "Niemand kommt");
        int adults = people(helper, DisplacedEntity.Role.REFUGEE).size();
        int children = people(helper, DisplacedEntity.Role.CHILD).size();
        helper.assertTrue(adults >= 2 && children >= 1, adults + " Erwachsene, " + children + " Kinder");
        int points = Reputation.points(lord);
        ModGameTests.await(helper, () -> Refugees.first(level) == Refugees.Stage.ASKING, 1500, () -> "Sie kommen nicht an: " + Refugees.first(level) + " " + Refugees.describe(level), () -> {
            DisplacedEntity speaker = Refugees.speaker(level);
            helper.assertTrue(speaker != null && speaker.asks() && Math.sqrt(speaker.blockPosition().distSqr(town.banner())) < 12.0, "Der Sprecher steht nicht am Banner");
            lord.snapTo(speaker.getX() + 1.5, speaker.getY(), speaker.getZ(), 90.0f, 0.0f);
            helper.assertTrue(RuinTestAccess.talk(lord, speaker), "Mit dem Sprecher lässt sich nicht reden");
            int citizens = town.residents().size();
            Refugees.answerFirst(lord, Refugees.TAKE_IN);
            helper.assertTrue(town.residents().size() == citizens + adults && people(helper, DisplacedEntity.Role.REFUGEE).isEmpty(), "Aufgenommen, aber nur " + (town.residents().size() - citizens)
                    + " von " + adults + " sind Bürger");
            helper.assertTrue(Refugees.kids(level) == children && Refugees.first(level) == null, "Die Kinder wohnen nirgends: " + Refugees.kids(level));
            helper.assertTrue(Reputation.points(lord) > points, "Kein Ansehen fürs Aufnehmen");
            // die nächsten bekommen zu essen und ziehen weiter
            helper.assertTrue(Refugees.force(level, town), "Die zweite Gruppe kommt nicht");
            ModGameTests.await(helper, () -> Refugees.first(level) == Refugees.Stage.ASKING, 900, () -> "Die zweite Gruppe kommt nicht an: " + Refugees.first(level) + " " + Refugees.describe(level), () -> {
                DisplacedEntity second = Refugees.speaker(level);
                lord.snapTo(second.getX() + 1.5, second.getY(), second.getZ(), 90.0f, 0.0f);
                int before = Reputation.points(lord);
                lord.getInventory().clearContent();
                Refugees.answerFirst(lord, Refugees.FEED);
                helper.assertTrue(Refugees.first(level) == Refugees.Stage.ASKING && Reputation.points(lord) == before, "Ohne Essen verpflegt");
                lord.getInventory().add(new ItemStack(Items.BREAD, 20));
                Refugees.answerFirst(lord, Refugees.FEED);
                Refugees.edge = 64.0;
                helper.assertTrue(Refugees.first(level) == Refugees.Stage.LEAVING && Reputation.points(lord) > before && lord.getInventory().countItem(Items.BREAD) < 20, "Nicht verpflegt: " + Refugees.first(level));
                Refugees.reset(level);
                level.getEntitiesOfClass(DisplacedEntity.class, new AABB(town.banner()).inflate(120.0), e -> true).forEach(DisplacedEntity::discard);
                TownManager.disband(level.getServer(), town);
                Fix11WesenGameTests.leave(lord);
                TownGameTests.clearArea(helper);
                helper.succeed();
            });
        });
    }
}
