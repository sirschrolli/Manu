package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.inn.Inn;
import io.github.sirschrolli.kingdomsatwar.inn.RoomKeyItem;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerNews;
import io.github.sirschrolli.kingdomsatwar.inn.Travelers;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Herberge (seit 3.2.6) und ihre Reisenden (seit 3.2.12): ein Zimmer mieten (das erste freie Gästebett, Schlüssel und Preis; ein Bett,
 * das sich ein Reisender genommen hat, wird nicht vermietet; voll ist voll; ausgeruht aufwachen); abends kehren Reisende ein (verschiedene
 * Arten, jeder in seinem eigenen Gästebett, nur einmal je Abend, höchstens drei im Haus); die Gästebücher als Merkpunkte (auch die aus
 * älteren Welten); die Karte mit dem roten X und der Söldner, der sich für einen Tag anheuern lässt.
 */
final class InnGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_town");
    /** Die Mitte der Testfläche – hier steht das Gästebuch. */
    private static final BlockPos MIDDLE = new BlockPos(24, 2, 24);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROOMS = test("inn_rooms", InnGameTests::rooms);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARRIVAL = test("inn_traveler_arrival", InnGameTests::arrival);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> INDEX = test("inn_traveler_index", InnGameTests::index);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRADE = test("inn_traveler_trade", InnGameTests::trade);

    private InnGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test : List.of(ROOMS, ARRIVAL, INDEX, TRADE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein freier Platz mit Steinboden um {@code center} (Halbmesser {@code r}, fünf Blöcke hoch frei). */
    private static void clear(ServerLevel level, BlockPos center, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                level.setBlock(center.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
                for (int dy = 0; dy <= 4; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    /** Ein kleines Gasthaus: das Gästebuch und {@code beds} Gästebetten östlich davon (Kopfende nach Osten); gibt die Kopfenden zurück. */
    private static List<BlockPos> inn(ServerLevel level, BlockPos register, int beds) {
        clear(level, register, 8);
        level.setBlock(register, Inns.INN_REGISTER.get().defaultBlockState(), 3);
        List<BlockPos> heads = new ArrayList<>();
        BlockState bed = Blocks.BED.green().defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
        for (int i = 0; i < beds; i++) {
            BlockPos foot = register.offset(4, 0, -3 + 2 * i);
            level.setBlock(foot.east(), bed.setValue(BedBlock.PART, BedPart.HEAD), 3);
            level.setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT), 3);
            heads.add(foot.east());
        }
        return heads;
    }

    private static List<TravelerEntity> travelers(ServerLevel level, BlockPos at) {
        return level.getEntitiesOfClass(TravelerEntity.class, new AABB(at).inflate(40.0), Entity::isAlive);
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        return player;
    }

    private static String key(Component component) {
        return component != null && component.getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(component);
    }

    private static int offer(List<Trading.Offer> offers, String special) {
        for (int i = 0; i < offers.size(); i++) {
            if (offers.get(i).special().equals(special)) {
                return i;
            }
        }
        return -1;
    }

    // =====================================================================================
    // Zimmer
    // =====================================================================================

    /**
     * Drei Gästebetten, das erste hat sich ein Reisender genommen: Der erste Gast bekommt Zimmer 2 (Schlüssel mit der Nummer, sechs Bronze),
     * der zweite Zimmer 3, der dritte findet alles belegt und zahlt nichts. Wer noch einmal kommt, sieht sein Zimmer und zahlt nicht noch
     * einmal; am Morgen ist er ausgeruht, das Zimmer frei und der Schlüssel abgegeben.
     */
    private static void rooms(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos register = helper.absolutePos(MIDDLE);
        List<BlockPos> beds = inn(level, register, 3);
        // heute Abend kehrt niemand von selbst ein (der Takt der Herbergen soll nicht dazwischenfunken)
        Travelers.forget(level, register);
        Travelers.arrive(level, register, 0, true, false);
        long now = level.getOverworldClockTime();
        TravelerEntity guest = Travelers.spawn(level, register, register.west(2), beds.getFirst(), TravelerEntity.Kind.PILGRIM, now + 24000L);
        ServerPlayer first = player(helper, register.north(2));
        ServerPlayer second = player(helper, register.north(2));
        ServerPlayer third = player(helper, register.north(2));
        Runnable cleanup = () -> {
            travelers(level, register).forEach(Entity::discard);
            for (ServerPlayer player : List.of(first, second, third)) {
                player.setData(ModAttachments.INN_ROOM, Inn.Room.NONE);
                player.getInventory().clearContent();
                level.getServer().getPlayerList().remove(player);
            }
            Travelers.forget(level, register);
            clear(level, register, 8);
        };
        DungeonGameTests.check(helper, cleanup, guest != null && beds.getFirst().equals(guest.bed()), "der Reisende hat sein Bett nicht");
        DungeonGameTests.check(helper, cleanup, Inn.beds(level, register).equals(beds), "die Gästebetten werden nicht gefunden: " + Inn.beds(level, register));
        DungeonGameTests.check(helper, cleanup, !Inn.free(level, beds.getFirst()) && Inn.free(level, beds.get(1)), "frei/belegt stimmt nicht");

        Coins.give(first, Inn.PRICE + 4);
        Inn.use(first, register);
        Inn.Room room = first.getData(ModAttachments.INN_ROOM);
        DungeonGameTests.check(helper, cleanup, room.valid(level) && room.bed().equals(beds.get(1)), "der erste Gast bekommt nicht Zimmer 2: " + room);
        DungeonGameTests.check(helper, cleanup, Coins.total(first) == 4, "Preis falsch: " + Coins.total(first) + " übrig (erwartet: 4)");
        ItemStack key = ItemStack.EMPTY;
        for (ItemStack stack : first.getInventory()) {
            if (stack.is(Inns.ROOM_KEY.get())) {
                key = stack;
            }
        }
        DungeonGameTests.check(helper, cleanup, !key.isEmpty() && RoomKeyItem.number(key) == 2, "kein Schlüssel für Zimmer 2");
        DungeonGameTests.check(helper, cleanup, RoomKeyItem.until(key) == room.until() && room.until() > now, "der Schlüssel gilt nicht bis zum Morgen");

        Coins.give(second, Inn.PRICE);
        Inn.use(second, register);
        DungeonGameTests.check(helper, cleanup, second.getData(ModAttachments.INN_ROOM).bed().equals(beds.get(2)) && Coins.total(second) == 0,
                "der zweite Gast bekommt nicht Zimmer 3");
        Coins.give(third, Inn.PRICE);
        Inn.use(third, register);
        DungeonGameTests.check(helper, cleanup, !third.getData(ModAttachments.INN_ROOM).valid(level) && Coins.total(third) == Inn.PRICE,
                "trotz voller Herberge ein Zimmer vermietet (oder bezahlt)");

        // wer noch einmal ans Gästebuch kommt, sieht sein Zimmer – und zahlt nicht noch einmal
        Inn.use(first, register);
        DungeonGameTests.check(helper, cleanup, Coins.total(first) == 4 && first.getData(ModAttachments.INN_ROOM).bed().equals(beds.get(1)),
                "zweimal bezahlt oder ein anderes Zimmer bekommen");
        // am Morgen: ausgeruht, das Zimmer frei, der Schlüssel abgegeben
        Inn.rest(first);
        DungeonGameTests.check(helper, cleanup, first.hasEffect(ModEffects.WELL_RESTED), "nicht ausgeruht");
        DungeonGameTests.check(helper, cleanup, !first.getData(ModAttachments.INN_ROOM).valid(level) && Inn.free(level, beds.get(1)),
                "das Zimmer ist am Morgen nicht wieder frei");
        DungeonGameTests.check(helper, cleanup, first.getInventory().countItem(Inns.ROOM_KEY.get()) == 0, "der Schlüssel ist noch da");
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Einkehr
    // =====================================================================================

    /**
     * Abends kommen zwei Reisende verschiedener Art in die Schankstube, jeder nimmt sich ein eigenes Gästebett und zieht am nächsten Morgen
     * weiter; noch einmal am selben Abend kommt niemand. Am nächsten Abend kommt nur noch einer – höchstens drei sind im Haus, alle drei
     * Arten. Wer weiterzieht, gibt sein Bett frei.
     */
    private static void arrival(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos register = helper.absolutePos(MIDDLE);
        List<BlockPos> beds = inn(level, register, 4);
        Travelers.forget(level, register);
        travelers(level, register).forEach(Entity::discard);
        Runnable cleanup = () -> {
            travelers(level, register).forEach(Entity::discard);
            Travelers.forget(level, register);
            clear(level, register, 8);
        };
        long now = level.getOverworldClockTime();
        long day = Math.floorDiv(now, 24000L);
        List<TravelerEntity> first = Travelers.arrive(level, register, 2, true, false);
        DungeonGameTests.check(helper, cleanup, first.size() == 2, first.size() + " Reisende kamen (erwartet: zwei)");
        Set<TravelerEntity.Kind> kinds = EnumSet.noneOf(TravelerEntity.Kind.class);
        Set<BlockPos> taken = new HashSet<>();
        for (TravelerEntity traveler : first) {
            kinds.add(traveler.kind());
            DungeonGameTests.check(helper, cleanup, traveler.bed() != null && beds.contains(traveler.bed()) && taken.add(traveler.bed()),
                    "kein eigenes Gästebett: " + traveler.bed());
            DungeonGameTests.check(helper, cleanup, register.equals(traveler.register()), "falsche Herberge: " + traveler.register());
            DungeonGameTests.check(helper, cleanup, traveler.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(register)) < 6.0 * 6.0, "nicht in der Schankstube");
            DungeonGameTests.check(helper, cleanup, traveler.departure() > (day + 1) * 24000L && traveler.departure() < (day + 2) * 24000L,
                    "zieht nicht am nächsten Morgen weiter: " + traveler.departure());
            DungeonGameTests.check(helper, cleanup, !traveler.personName().isEmpty() && key(traveler.title()).startsWith(
                    "entity.kingdomsatwar.traveler." + traveler.kind().id() + ".titled"), "kein Name: " + traveler.title());
            DungeonGameTests.check(helper, cleanup, !Inn.free(level, traveler.bed()), "sein Bett gilt als frei");
        }
        DungeonGameTests.check(helper, cleanup, kinds.size() == 2, "zweimal dieselbe Art: " + kinds);
        DungeonGameTests.check(helper, cleanup, Travelers.arrive(level, register, 2, true, false).isEmpty(), "am selben Abend kamen noch mehr");
        DungeonGameTests.check(helper, cleanup, Travelers.lastArrival(level, register) == day, "der Abend ist nicht gemerkt");

        // der nächste Abend: höchstens drei im Haus – es kommt nur noch einer, und zwar die dritte Art
        Travelers.forget(level, register);
        List<TravelerEntity> second = Travelers.arrive(level, register, 3, true, false);
        DungeonGameTests.check(helper, cleanup, second.size() == 1, second.size() + " kamen dazu (erwartet: einer)");
        kinds.add(second.getFirst().kind());
        DungeonGameTests.check(helper, cleanup, kinds.size() == 3, "nicht alle drei Arten im Haus: " + kinds);
        DungeonGameTests.check(helper, cleanup, Travelers.guests(level, register).size() == 3, "nicht drei Gäste");

        // wer weiterzieht, gibt sein Bett frei
        TravelerEntity leaving = first.getFirst();
        BlockPos bed = leaving.bed();
        leaving.depart();
        DungeonGameTests.check(helper, cleanup, leaving.isLeaving() && leaving.bed() == null && Inn.free(level, bed),
                "beim Weiterziehen bleibt das Bett belegt");
        DungeonGameTests.check(helper, cleanup, Travelers.guests(level, register).size() == 2, "wer weiterzieht, zählt noch als Gast");
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Merkpunkte
    // =====================================================================================

    /**
     * Ein aufgestelltes Gästebuch ist sofort ein Merkpunkt; eines ohne Merkpunkt (aus der Weltentstehung oder einer älteren Welt) wird
     * es, sobald sein Chunk lädt – genau einmal; ein abgebautes ist keiner mehr.
     */
    private static void index(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos register = helper.absolutePos(MIDDLE);
        clear(level, register, 3);
        Runnable cleanup = () -> clear(level, register, 3);
        level.setBlock(register, Inns.INN_REGISTER.get().defaultBlockState(), 3);
        PoiManager poi = level.getPoiManager();
        DungeonGameTests.check(helper, cleanup, poi.existsAtPosition(Inns.INN_POI.getKey(), register), "kein Merkpunkt nach dem Aufstellen");
        DungeonGameTests.check(helper, cleanup, Travelers.registers(level, register, 16).contains(register), "das Gästebuch wird nicht gefunden");
        poi.remove(register);
        DungeonGameTests.check(helper, cleanup, !Travelers.registers(level, register, 16).contains(register), "Merkpunkt nicht entfernt");
        int added = Travelers.index(level, level.getChunkAt(register));
        DungeonGameTests.check(helper, cleanup, added >= 1 && Travelers.registers(level, register, 16).contains(register),
                "beim Laden des Chunks kein Merkpunkt nachgetragen");
        DungeonGameTests.check(helper, cleanup, Travelers.index(level, level.getChunkAt(register)) == 0, "Merkpunkt doppelt eingetragen");
        level.setBlock(register, Blocks.AIR.defaultBlockState(), 3);
        DungeonGameTests.check(helper, cleanup, !poi.existsAtPosition(Inns.INN_POI.getKey(), register), "der Merkpunkt bleibt nach dem Abbauen");
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Handel
    // =====================================================================================

    /**
     * Der Söldner zeichnet gegen Münzen den Ort, von dem er erzählt, mit einem roten X auf eine Karte und lässt sich für einen Tag
     * anheuern: Dann trägt er sein Schwert, gehört dem, der ihn bezahlt hat, und dessen Schläge treffen ihn nicht; am Ende des Tages zieht
     * er weiter. Der Pilger lässt sich nicht anheuern.
     */
    private static void trade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(MIDDLE);
        clear(level, spot, 4);
        long now = level.getOverworldClockTime();
        ServerPlayer player = player(helper, spot);
        TravelerEntity mercenary = Inns.TRAVELER.get().create(level, EntitySpawnReason.COMMAND);
        TravelerEntity pilgrim = Inns.TRAVELER.get().create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(mercenary != null && pilgrim != null, "der Reisende lässt sich nicht erzeugen");
        mercenary.setup(TravelerEntity.Kind.MERCENARY, 0, "Ulf", null, null, now + TravelerEntity.SERVICE);
        pilgrim.setup(TravelerEntity.Kind.PILGRIM, 2, "Hedwig", null, null, now + TravelerEntity.SERVICE);
        mercenary.snapTo(spot.getX() + 2.5, spot.getY(), spot.getZ() + 0.5, 90.0f, 0.0f);
        pilgrim.snapTo(spot.getX() - 1.5, spot.getY(), spot.getZ() + 0.5, -90.0f, 0.0f);
        mercenary.setNoAi(true);
        pilgrim.setNoAi(true);
        level.addFreshEntity(mercenary);
        level.addFreshEntity(pilgrim);
        Runnable cleanup = () -> {
            mercenary.discard();
            pilgrim.discard();
            player.getInventory().clearContent();
            level.getServer().getPlayerList().remove(player);
        };
        DungeonGameTests.check(helper, cleanup, key(pilgrim.title()).equals("entity.kingdomsatwar.traveler.pilgrim.titled_female"),
                "die Pilgerin heißt nicht so: " + pilgrim.title());
        DungeonGameTests.check(helper, cleanup, mercenary.getMaxHealth() > pilgrim.getMaxHealth() && mercenary.getArmorValue() > 0,
                "der Söldner ist nicht zäher als der Pilger");
        // was er erzählt: eine Bande ein Stück weiter östlich
        BlockPos camp = spot.offset(400, 0, -300);
        mercenary.learn(new TravelerNews.News(Component.literal("Ulf lagert im Osten."), camp, Component.literal("das Lager von Ulf")));
        List<Trading.Offer> offers = Trading.offers(player, mercenary);
        int map = offer(offers, TravelerEntity.RUMOR_MAP);
        int hire = offer(offers, TravelerEntity.HIRE_OFFER);
        DungeonGameTests.check(helper, cleanup, map >= 0 && hire >= 0, "die Karte oder das Anheuern fehlt im Angebot");
        List<Trading.Offer> pilgrimOffers = Trading.offers(player, pilgrim);
        DungeonGameTests.check(helper, cleanup, offer(pilgrimOffers, TravelerEntity.HIRE_OFFER) < 0 && offer(pilgrimOffers, TravelerEntity.RUMOR_MAP) < 0,
                "der Pilger (ohne Neuigkeit) bietet Karte oder Schwert an");
        DungeonGameTests.check(helper, cleanup, pilgrim.hireRefusal(player) != null
                && key(pilgrim.hireRefusal(player)).equals("traveler.kingdomsatwar.hire.not_for_hire"), "der Pilger lässt sich anheuern");

        // die Karte mit dem roten X
        Coins.give(player, offers.get(map).giveCoins());
        Trading.Result bought = Trading.trade(player, mercenary.getId(), map);
        DungeonGameTests.check(helper, cleanup, bought == Trading.Result.DONE, "Kauf der Karte: " + bought);
        ItemStack rumor = ItemStack.EMPTY;
        for (ItemStack stack : player.getInventory()) {
            if (stack.is(Items.FILLED_MAP)) {
                rumor = stack;
            }
        }
        DungeonGameTests.check(helper, cleanup, !rumor.isEmpty() && key(rumor.get(DataComponents.ITEM_NAME)).equals("item.kingdomsatwar.map.rumor"),
                "keine Karte oder falscher Name");
        MapDecorations decorations = rumor.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY);
        DungeonGameTests.check(helper, cleanup, decorations.decorations().values().stream().anyMatch(entry -> entry.type().is(MapDecorationTypes.TARGET_X)
                && (int) entry.x() == camp.getX() && (int) entry.z() == camp.getZ()), "das rote X fehlt oder sitzt falsch: " + decorations);

        // für einen Tag anheuern
        offers = Trading.offers(player, mercenary);
        hire = offer(offers, TravelerEntity.HIRE_OFFER);
        Coins.give(player, offers.get(hire).giveCoins());
        Trading.Result hired = Trading.trade(player, mercenary.getId(), hire);
        DungeonGameTests.check(helper, cleanup, hired == Trading.Result.DONE, "Anheuern: " + hired);
        DungeonGameTests.check(helper, cleanup, mercenary.isEmployed() && player.getUUID().equals(mercenary.employerId()),
                "der Söldner gehört nicht dem, der ihn bezahlt hat");
        DungeonGameTests.check(helper, cleanup, mercenary.getMainHandItem().is(Items.IRON_SWORD), "kein Schwert in der Hand");
        DungeonGameTests.check(helper, cleanup, Math.abs(mercenary.serviceUntil() - now - TravelerEntity.SERVICE) <= 20L, "dient nicht einen Tag");
        DungeonGameTests.check(helper, cleanup, key(mercenary.hireRefusal(player)).equals("traveler.kingdomsatwar.hire.already_yours"),
                "lässt sich zweimal anheuern");
        DungeonGameTests.check(helper, cleanup, !mercenary.hurtServer(level, level.damageSources().playerAttack(player), 4.0f),
                "der eigene Herr trifft ihn");
        // der Tag ist um
        mercenary.dismiss(level);
        DungeonGameTests.check(helper, cleanup, !mercenary.isEmployed() && mercenary.isLeaving() && mercenary.getMainHandItem().isEmpty(),
                "nach dem Dienst bleibt er (oder sein Schwert)");
        cleanup.run();
        helper.succeed();
    }
}
