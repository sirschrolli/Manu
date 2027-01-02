package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.campfire.WandererEntity;
import io.github.sirschrolli.kingdomsatwar.curse.PriestEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import io.github.sirschrolli.kingdomsatwar.registry.Cursed;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Bürger, Dorfbewohner und Reisende in 3D (seit 2.0): Jeder Beruf findet seine Kleider, sein Gerät und seine Handgriffe, und jeder weiß, wie er gerade dasteht. */
final class CivilGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WARDROBE = test("civil_wardrobe", CivilGameTests::wardrobe);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PEOPLE = test("civil_people", CivilGameTests::people);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAT = test("civil_seat", CivilGameTests::seat);

    private CivilGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, WARDROBE, "civil_wardrobe", 40);
        TownGameTests.own(event, PEOPLE, "civil_people", 60);
        TownGameTests.own(event, SEAT, "civil_seat", 900);
    }

    private static JsonObject file(String name) {
        try (InputStream raw = CivilGameTests.class.getResourceAsStream("/assets/kingdomsatwar/troop/" + name + ".json")) {
            return JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    private static void wears(GameTestHelper helper, Set<String> pieces, String who, JsonArray row) {
        for (JsonElement group : row) {
            for (String piece : group.getAsString().split("\\+")) {
                helper.assertTrue(piece.isEmpty() || pieces.contains(piece), who + " sucht " + piece);
            }
        }
    }

    private static RulerTimes.Move move(GameTestHelper helper, String who, String name) {
        RulerTimes.Table moves = TroopTimes.of("alltag");
        helper.assertTrue(moves.has(name), who + " kennt die Bewegung " + name + " nicht");
        return moves.get(name);
    }

    /** Jeder Beruf: Kleider für Mann und Frau, Farben, und wer arbeitet, hat ein Gerät, eine Haltung und einen Handgriff, der irgendwann trifft. */
    private static void wardrobe(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        JsonObject civil = file("civil");
        JsonObject troops = file("troops");
        Set<String> pieces = new HashSet<>(civil.getAsJsonObject("civil").keySet());
        pieces.addAll(troops.getAsJsonObject("gear").keySet());
        pieces.addAll(troops.getAsJsonObject("folk").keySet());
        JsonObject palettes = civil.getAsJsonObject("palettes");
        Set<String> trades = new HashSet<>(List.of("peddler", "scholar", "dungeon_trader", "pilgrim", "mercenary", "herald", "wanderer", "priest", "drover", "gardener"));
        for (Profession profession : Profession.values()) {
            trades.add(profession.id());
        }
        for (VillageProfession profession : VillageProfession.values()) {
            trades.add(profession.id());
        }
        for (String trade : trades) {
            for (String sex : List.of("_m", "_f")) {
                JsonObject outfit = civil.getAsJsonObject("roles").getAsJsonObject(trade + sex);
                helper.assertTrue(outfit != null, "Nichts anzuziehen für " + trade + sex);
                wears(helper, pieces, trade + sex, outfit.getAsJsonArray("wear"));
                outfit.getAsJsonArray("pick").forEach(row -> wears(helper, pieces, trade, row.getAsJsonArray()));
            }
            JsonArray colors = civil.getAsJsonObject("colors").getAsJsonArray(trade);
            helper.assertTrue(colors != null && !colors.isEmpty(), "Keine Farben für " + trade);
            colors.forEach(name -> helper.assertTrue(palettes.has(name.getAsString()), trade + " sucht die Farben " + name.getAsString()));
        }
        helper.assertTrue(palettes.has("nacht") && palettes.has("blutnacht"), "Den Vampiren fehlen ihre Farben");
        for (Map.Entry<String, JsonElement> entry : civil.getAsJsonObject("work").entrySet()) {
            JsonObject work = entry.getValue().getAsJsonObject();
            String who = entry.getKey();
            helper.assertTrue(trades.contains(who), who + " arbeitet, aber niemand hat diesen Beruf");
            if (!work.get("tool").isJsonNull()) {
                String tool = work.get("tool").getAsString();
                helper.assertTrue(tool.equals("-") || pieces.contains(tool), who + " sucht sein Gerät " + tool);
            }
            if (!work.get("stance").isJsonNull()) {
                helper.assertTrue(move(helper, who, work.get("stance").getAsString()).loop(), who + " kann so nicht dastehen");
            }
            RulerTimes.Move stroke = move(helper, who, work.get("stroke").getAsString());
            helper.assertTrue(stroke.loop() || stroke.at("hit") != null && stroke.at("hit").length > 0 || who.equals("merchant"), who + " holt aus und trifft nie");
        }
        for (String name : List.of("steht", "geht", "weicht", "links", "rechts", "rennt", "flieht", "wartet_huefte", "wartet_ruecken", "wartet_arme", "wartet_guertel", "schaut", "kratzt", "streckt", "gaehnt",
                "stirn", "nickt", "winkt", "redet_a", "redet_b", "redet_c", "lacht", "zeigt", "sitzt_da", "sitzt_krug", "sitzt_boden", "traegt", "traegt_geht", "steht_stab", "geht_stab", "betet", "segnet", "droht",
                "hieb", "ergeben", "trinkt", "trinkt_sitzend", "faellt", "faellt2")) {
            move(helper, "Jeder", name);
        }
        helper.succeed();
    }

    private static <T extends Mob> T person(GameTestHelper helper, EntityType<T> type, double x, double z) {
        ServerLevel level = helper.getLevel();
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        Vec3 pos = helper.absoluteVec(new Vec3(x, 2.0, z));
        mob.snapTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
        mob.setNoAi(true);
        level.addFreshEntity(mob);
        return mob;
    }

    /** Am Feierabend setzt er sich auf einen freien Stuhl und steht wieder auf; auf den Thron setzt er sich nie, und wer ohne Grund sitzt (nach dem Laden der Welt), steht auf. */
    private static void seat(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int floor = TownGameTests.ground(helper);
        BlockPos chair = new BlockPos(7, floor, 7);
        BlockPos at = helper.absolutePos(chair);
        BoundingBox area = BoundingBox.fromCorners(at.offset(-3, -1, -3), at.offset(3, 1, 3));
        VillagerEntity villager = person(helper, ModEntities.VILLAGER.get(), 4.5, 4.5);
        Vec3 stand = helper.absoluteVec(new Vec3(4.5, floor, 4.5));
        villager.snapTo(stand.x, stand.y, stand.z, 0.0f, 0.0f);
        villager.setNoAi(false);
        helper.setBlock(chair, ModBlocks.THRONE.get());
        helper.assertTrue(!villager.seating().choose(area, pos -> true), "Er will auf den Thron");
        helper.setBlock(chair, ModBlocks.OAK_CHAIR.get());
        // (er hat sich eben erst umgesehen: mit einem anderen Ausschnitt sieht er neu nach)
        BoundingBox wider = BoundingBox.fromCorners(at.offset(-4, -1, -4), at.offset(3, 1, 3));
        helper.assertTrue(villager.seating().choose(wider, pos -> true) && villager.seated(), "Er findet den Stuhl nicht");
        VillagerEntity late = person(helper, ModEntities.VILLAGER.get(), 9.5, 9.5);
        helper.assertTrue(!late.seating().choose(area, pos -> true), "Zwei wollen auf denselben Stuhl");
        ModGameTests.await(helper, () -> {
            villager.seating().tick();
            return villager.seating().sits();
        }, 400, () -> "Er setzt sich nicht (steht bei " + villager.position() + ")", () -> {
            helper.assertTrue(villager.getVehicle() instanceof SeatEntity && SeatEntity.isOccupied(level, at), "Er sitzt nicht auf dem Stuhl");
            villager.seating().rise();
            helper.assertTrue(!villager.isPassenger() && !villager.seated(), "Er steht nicht auf");
            ModGameTests.await(helper, () -> !SeatEntity.isOccupied(level, at), 60, () -> "Der Stuhl bleibt besetzt", () -> {
                // (wer eben erst aufstand, kann sich drei Sekunden lang nirgends wieder hinsetzen: darum der andere)
                helper.assertTrue(SeatEntity.sit(level, at, 0.5625, Direction.NORTH, late) && late.isPassenger(), "Man kann ihn nicht hinsetzen");
                ModGameTests.await(helper, () -> !late.isPassenger(), 80, () -> "Ohne Grund bleibt er sitzen", helper::succeed);
            });
        });
    }

    private static void is(GameTestHelper helper, Mob mob, String trade) {
        helper.assertTrue(mob instanceof Townsfolk, mob.getType() + " gehört nicht zu den Leuten");
        helper.assertTrue(((Townsfolk) mob).trade().equals(trade), mob.getType() + " ist " + ((Townsfolk) mob).trade() + " statt " + trade);
    }

    /** Die zehn Arten von Leuten nennen ihren Beruf und ihre Haltung. */
    private static void people(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        is(helper, person(helper, ModEntities.WANDERING_TRADER.get(), 1.5, 1.5), "peddler");
        is(helper, person(helper, Archaeology.ARCHAEOLOGIST.get(), 2.5, 1.5), "scholar");
        is(helper, person(helper, ModEntities.DUNGEON_TRADER.get(), 3.5, 1.5), "dungeon_trader");
        is(helper, person(helper, ModEntities.GUILD_HERALD.get(), 4.5, 1.5), "herald");
        is(helper, person(helper, Trade.CARAVAN_LEADER.get(), 5.5, 1.5), "drover");
        is(helper, person(helper, Inns.TRAVELER.get(), 1.5, 3.5), "pilgrim");
        WandererEntity wanderer = person(helper, ModEntities.WANDERER.get(), 2.5, 3.5);
        is(helper, wanderer, "wanderer");
        helper.assertTrue(wanderer.posture() == null, "Der Wanderer sitzt, ehe er ein Feuer hat");
        wanderer.camp(BlockPos.containing(wanderer.position()).north(2), List.of(), wanderer.position());
        helper.assertTrue("sitzt_boden".equals(wanderer.posture()), "Am Feuer setzt sich der Wanderer nicht");
        PriestEntity priest = person(helper, Cursed.PRIEST.get(), 3.5, 3.5);
        is(helper, priest, "priest");
        helper.assertTrue("betet".equals(priest.posture()), "Der Priester faltet die Hände nicht");
        CitizenEntity citizen = person(helper, ModEntities.CITIZEN.get(), 4.5, 3.5);
        citizen.setProfession(Profession.SMITH);
        citizen.setVariant(Profession.SMITH.variants() - 1);
        is(helper, citizen, "smith");
        helper.assertTrue(citizen.isFeminine() && !citizen.isWorking() && !citizen.tradeItem().isEmpty(), "Die Schmiedin ist nicht, wer sie sein soll");
        VillagerEntity villager = person(helper, ModEntities.VILLAGER.get(), 5.5, 3.5);
        villager.setProfession(VillageProfession.BAKER);
        villager.setWorking(true);
        is(helper, villager, "baker");
        helper.assertTrue(((Townsfolk) villager).isWorking() && !((Townsfolk) villager).isVampire() && !((Townsfolk) villager).isRebel(), "Der Bäcker arbeitet nicht");
        helper.succeed();
    }
}
