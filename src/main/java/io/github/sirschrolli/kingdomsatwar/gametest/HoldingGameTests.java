package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.serialization.DynamicOps;
import io.github.sirschrolli.kingdomsatwar.army.ArmyRoster;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.network.HoldingViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import io.github.sirschrolli.kingdomsatwar.war.holding.Holding;
import io.github.sirschrolli.kingdomsatwar.war.holding.HoldingTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.holding.Holdings;
import io.github.sirschrolli.kingdomsatwar.war.holding.InsurgentEntity;
import io.github.sirschrolli.kingdomsatwar.war.holding.StewardEntity;
import io.github.sirschrolli.kingdomsatwar.war.holding.StewardKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Eroberte Burgen verwalten (Teil 10): Steuern, Lohn und Stimmung, Statthalter und Burgmannen in der Burg, der Aufstand und sein Ende – gut oder schlecht. */
final class HoldingGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DAYS = test("holding_days", HoldingGameTests::days);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PEOPLE = test("holding_people", HoldingGameTests::people);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> UPRISING = test("holding_uprising", HoldingGameTests::uprising);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PEASANT = test("holding_peasant", HoldingGameTests::peasant);

    private HoldingGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, DAYS, "holding_days", 100);
        TownGameTests.own(event, PEOPLE, "holding_people", 400);
        TownGameTests.own(event, UPRISING, "holding_uprising", 400);
        TownGameTests.own(event, PEASANT, "holding_peasant", 400);
    }

    private static Holding before(GameTestHelper helper, ServerPlayer player, Realm realm) {
        ServerLevel level = helper.getLevel();
        Holdings.reset(level);
        RealmState.of(level).reset(realm);
        return HoldingTestAccess.own(level, player, realm);
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        TownGameTests.clearArea(helper);
        return Fix11WesenGameTests.player(helper, name, helper.absoluteVec(new Vec3(10.5, TownGameTests.ground(helper), 24.5)), 0.0f);
    }

    private static void after(GameTestHelper helper, ServerPlayer player, Realm realm) {
        ServerLevel level = helper.getLevel();
        Holdings.reset(level);
        RealmState.of(level).reset(realm);
        Fix11WesenGameTests.leave(player);
    }

    /** Ohne Statthalter sinkt die Stimmung; mit ihm kommen Steuern herein, Sold geht hinaus, und was man befiehlt, wirkt. */
    private static void days(GameTestHelper helper) {
        ServerPlayer player = player(helper, "Burgherr");
        ServerLevel level = helper.getLevel();
        Realm realm = Realm.SILBERAU;
        Holding holding = before(helper, player, realm);
        helper.assertTrue(holding.mood() == Holdings.START_MOOD && Holdings.trend(holding) == Holdings.LORDLESS && Holdings.income(holding) == 0, "Ohne Statthalter stimmt schon der Anfang nicht");
        HoldingTestAccess.days(level, holding, 3);
        helper.assertTrue(holding.mood() == Holdings.START_MOOD - 6 && holding.coffers() == 0, "Nach drei Tagen: Stimmung " + holding.mood());
        HoldingViewPayload vacant = HoldingTestAccess.view(level, holding, player);
        helper.assertTrue(vacant.steward() < 0 && vacant.candidates().size() == 4, "Es bewerben sich " + vacant.candidates().size());
        // mit Kaufmann
        HoldingTestAccess.order(level, holding, player, Holdings.APPOINT, StewardKind.MERCHANT.ordinal());
        helper.assertTrue(holding.steward() != null && holding.steward().kind() == StewardKind.MERCHANT && !holding.steward().name().isEmpty() && Holdings.governed(level, realm), "Kein Statthalter");
        int income = Holdings.income(holding);
        int costs = Holdings.costs(holding);
        helper.assertTrue(income >= 15 && costs == StewardKind.MERCHANT.wage(), "Einkommen " + income + ", Kosten " + costs);
        int mood = holding.mood();
        HoldingTestAccess.days(level, holding, 1);
        helper.assertTrue(holding.coffers() == income - costs && holding.mood() == mood - 1, "Nach einem Tag " + holding.coffers() + " Bronze, Stimmung " + holding.mood());
        // erdrückende Steuern: mehr Geld, schlechte Stimmung
        HoldingTestAccess.order(level, holding, player, Holdings.TAX, ReignState.Tax.CRUSHING.ordinal());
        helper.assertTrue(Holdings.income(holding) > income * 3 / 2 && Holdings.trend(holding) == -7, "Erdrückend: " + Holdings.income(holding) + ", " + Holdings.trend(holding));
        HoldingTestAccess.order(level, holding, player, Holdings.TAX, ReignState.Tax.FAIR.ordinal());
        // Burgmannen kosten Handgeld und Sold; ist die Kasse leer, geht die Hälfte
        HoldingTestAccess.coffers(holding, 100);
        HoldingTestAccess.order(level, holding, player, Holdings.GUARDS, 6);
        helper.assertTrue(holding.guards() == 6 && holding.coffers() == 100 - 54 && Holdings.costs(holding) == costs + 6, "Sechs Mann: Kasse " + holding.coffers() + ", Kosten " + Holdings.costs(holding));
        HoldingTestAccess.coffers(holding, 0);
        HoldingTestAccess.order(level, holding, player, Holdings.GUARDS, 40);
        helper.assertTrue(holding.guards() == 6, "Ohne Geld kamen " + holding.guards());
        HoldingTestAccess.order(level, holding, player, Holdings.TAX, ReignState.Tax.NONE.ordinal());
        HoldingTestAccess.days(level, holding, 1);
        helper.assertTrue(holding.guards() == 3 && holding.coffers() == 0, "Ohne Sold blieben " + holding.guards());
        // ein Fest, aber nicht jeden Tag
        HoldingTestAccess.coffers(holding, 60);
        mood = holding.mood();
        HoldingTestAccess.order(level, holding, player, Holdings.FEAST, 0);
        HoldingTestAccess.order(level, holding, player, Holdings.FEAST, 0);
        helper.assertTrue(holding.mood() == Math.min(100, mood + 12) && holding.coffers() == 33, "Nach dem Fest: Stimmung " + holding.mood() + ", Kasse " + holding.coffers());
        // es übersteht das Speichern, und das Fenster die Leitung
        DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Holdings.Book now = level.getServer().overworld().getData(ModAttachments.HOLDINGS);
        Tag tag = Holdings.Book.CODEC.encodeStart(ops, now).getOrThrow();
        helper.assertTrue(tag.equals(Holdings.Book.CODEC.encodeStart(ops, Holdings.Book.CODEC.parse(ops, tag).getOrThrow()).getOrThrow()), "Nach dem Laden steht es anders um die Burg");
        HoldingViewPayload view = HoldingTestAccess.view(level, holding, player);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        HoldingViewPayload.STREAM_CODEC.encode(buffer, view);
        HoldingViewPayload back = HoldingViewPayload.STREAM_CODEC.decode(buffer);
        helper.assertTrue(back.equals(view) && buffer.readableBytes() == 0, "Das Fenster kommt anders an: " + back);
        // entlassen: Beim nächsten Mal bewerben sich andere
        String name = holding.steward().name();
        HoldingTestAccess.order(level, holding, player, Holdings.DISMISS, 0);
        HoldingTestAccess.order(level, holding, player, Holdings.APPOINT, StewardKind.MERCHANT.ordinal());
        helper.assertTrue(holding.steward() != null && !holding.steward().name().equals(name), "Es ist wieder " + name);
        // wer nicht dazugehört, hat hier nichts zu sagen
        helper.assertTrue(!Holdings.may(holding, UUID.randomUUID()), "Ein Fremder darf befehlen");
        after(helper, player, realm);
        helper.succeed();
    }

    /** Statthalter und Burgmannen stehen in der Burg; der begnadigte Herrscher dient, bis er es nicht mehr tut. */
    private static void people(GameTestHelper helper) {
        ServerPlayer player = player(helper, "Lehnsherr");
        ServerLevel level = helper.getLevel();
        Realm realm = Realm.RABENSTEIN;
        Holding holding = before(helper, player, realm);
        RealmCastlePiece piece = WarGameTests.buildCastle(helper, realm, Rotation.NONE, 9000, 3000);
        level.getEntitiesOfClass(RealmWarriorEntity.class, net.minecraft.world.phys.AABB.of(piece.getBoundingBox()).inflate(8.0)).forEach(Entity::discard);
        HoldingTestAccess.order(level, holding, player, Holdings.APPOINT, StewardKind.ELDER.ordinal());
        HoldingTestAccess.settle(level, holding, piece);
        helper.assertTrue(HoldingTestAccess.steward(level, holding) instanceof StewardEntity elder && elder.trade().equals("steward_elder") && elder.realm().equals(realm)
                && elder.position().distanceTo(Vec3.atBottomCenterOf(piece.world(piece.plan().envoy()))) < 4.0, "Der Statthalter steht nicht neben dem Thron");
        // er ist da: Ein zweites Mal kommt kein zweiter
        Entity first = HoldingTestAccess.steward(level, holding);
        HoldingTestAccess.settle(level, holding, piece);
        helper.assertTrue(HoldingTestAccess.steward(level, holding) == first, "Zwei Statthalter in einer Burg");
        HoldingTestAccess.coffers(holding, 200);
        HoldingTestAccess.order(level, holding, player, Holdings.GUARDS, 5);
        int added = HoldingTestAccess.muster(level, holding, piece);
        int men = 0;
        for (UUID id : HoldingTestAccess.men(holding)) {
            if (level.getEntity(id) instanceof SoldierEntity man && man.isKeeper() && player.getUUID().equals(man.getOwnerId()) && man.getPost() != null) {
                men++;
                helper.assertTrue(!ArmyRoster.of(level.getServer()).contains(player.getUUID(), id), "Ein Burgmann steht in der Stammrolle");
                man.rationTick(level);
                helper.assertTrue(!ArmyRoster.of(level.getServer()).contains(player.getUUID(), id), "Nach dem Essen steht er in der Stammrolle");
            }
        }
        helper.assertTrue(added == 5 && men == 5, added + " Burgmannen kamen, " + men + " stehen auf Posten");
        // einer fällt: Er fehlt, bis der Herr einen neuen anwirbt
        LivingEntity man = (LivingEntity) level.getEntity(HoldingTestAccess.men(holding).getFirst());
        man.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(holding.guards() == 4 && HoldingTestAccess.men(holding).size() == 4, "Nach einem Toten sind es " + holding.guards());
        // der alte Herrscher dient nur, wenn er begnadigt ist
        HoldingTestAccess.order(level, holding, player, Holdings.DISMISS, 0);
        HoldingTestAccess.order(level, holding, player, Holdings.APPOINT, StewardKind.LORD.ordinal());
        helper.assertTrue(holding.steward() == null, "Er dient, obwohl er noch Feind ist");
        RealmState.of(level).throne(realm).fate = RealmState.Fate.PARDONED;
        HoldingTestAccess.order(level, holding, player, Holdings.APPOINT, StewardKind.LORD.ordinal());
        HoldingTestAccess.settle(level, holding, piece);
        helper.assertTrue(HoldingTestAccess.steward(level, holding) instanceof RealmLordEntity lord && lord.fate() == RealmLordEntity.SERVES, "Der alte Herrscher steht nicht im Dienst");
        RealmLordEntity lord = (RealmLordEntity) HoldingTestAccess.steward(level, holding);
        helper.assertTrue(!lord.hurtServer(level, level.damageSources().playerAttack(player), 20.0f), "Man kann seinen eigenen Statthalter schlagen");
        // er bricht seinen Schwur
        HoldingTestAccess.rise(level, holding, true);
        helper.assertTrue(holding.risen() && holding.led() && holding.steward() == null && lord.fate() == RealmLordEntity.FREE && lord.getUUID().equals(HoldingTestAccess.head(holding)), "Er verrät nur auf dem Papier");
        helper.assertTrue(RealmState.of(level).atWar(realm, player.getUUID()), "Im Verrat herrscht Frieden");
        helper.assertTrue(HoldingTestAccess.order(level, holding, player, Holdings.YIELD, 0) != null && holding.risen(), "Er ließ mit sich reden");
        level.getEntitiesOfClass(Entity.class, net.minecraft.world.phys.AABB.of(piece.getBoundingBox()).inflate(8.0), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
        after(helper, player, realm);
        helper.succeed();
    }

    /** Die Aufständischen besetzen die Burg; besiegt kehrt Ruhe ein, wer nachgibt, zahlt, und wer nichts tut, verliert sie. */
    private static void uprising(GameTestHelper helper) {
        ServerPlayer player = player(helper, "Bedrängter");
        ServerLevel level = helper.getLevel();
        Realm realm = Realm.DORNFELS;
        Holding holding = before(helper, player, realm);
        RealmCastlePiece piece = WarGameTests.buildCastle(helper, realm, Rotation.NONE, 12_000, 3000);
        level.getEntitiesOfClass(RealmWarriorEntity.class, net.minecraft.world.phys.AABB.of(piece.getBoundingBox()).inflate(8.0)).forEach(Entity::discard);
        HoldingTestAccess.order(level, holding, player, Holdings.APPOINT, StewardKind.MERCHANT.ordinal());
        HoldingTestAccess.settle(level, holding, piece);
        HoldingTestAccess.mood(holding, 10);
        helper.assertTrue(Holdings.danger(holding) > 40, "Bei Stimmung 10 droht nur mit " + Holdings.danger(holding) + " % ein Aufstand");
        HoldingTestAccess.rise(level, holding, false);
        HoldingTestAccess.place(level, holding, piece);
        int peasants = 0;
        int loyal = 0;
        for (UUID id : HoldingTestAccess.rebels(holding)) {
            Entity one = level.getEntity(id);
            peasants += one instanceof InsurgentEntity ? 1 : 0;
            loyal += one instanceof RealmWarriorEntity ? 1 : 0;
        }
        helper.assertTrue(peasants >= 6 && loyal >= 4 && HoldingTestAccess.head(holding) != null, "In der Burg stehen " + peasants + " Bauern und " + loyal + " Getreue");
        helper.assertTrue(HoldingTestAccess.steward(level, holding) instanceof StewardEntity steward && steward.isCaptive(), "Der Statthalter läuft frei herum");
        helper.assertTrue(Holdings.income(holding) == 0 && Holdings.revolt(level, realm) && RealmState.of(level).atWar(realm, player.getUUID()), "Im Aufstand kommen Steuern herein");
        // alle besiegt: Die Bauern geben auf, die Getreuen fallen
        for (UUID id : HoldingTestAccess.rebels(holding)) {
            if (level.getEntity(id) instanceof LivingEntity one) {
                one.hurtServer(level, level.damageSources().playerAttack(player), one instanceof InsurgentEntity ? 50.0f : 100_000.0f);
                helper.assertTrue(!(one instanceof InsurgentEntity peasant) || peasant.isAlive() && peasant.hasSurrendered(), "Ein Bauer ist gefallen statt aufzugeben");
                if (!(one instanceof InsurgentEntity) && one.isAlive()) {
                    one.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
                }
            }
        }
        HoldingTestAccess.count(level, holding, player, piece);
        helper.assertTrue(!holding.risen() && holding.mood() >= 40 && !RealmState.of(level).atWar(realm, player.getUUID()), "Der Aufstand ist nicht vorbei: noch " + holding.standing());
        helper.assertTrue(HoldingTestAccess.steward(level, holding) instanceof StewardEntity freed && !freed.isCaptive(), "Der Statthalter sitzt noch gefangen");
        // nachgeben
        HoldingTestAccess.order(level, holding, player, Holdings.TAX, ReignState.Tax.HIGH.ordinal());
        HoldingTestAccess.rise(level, holding, false);
        HoldingTestAccess.coffers(holding, 0);
        int purse = Coins.total(player);
        helper.assertTrue(purse == 0 && HoldingTestAccess.order(level, holding, player, Holdings.YIELD, 0) != null && holding.risen(), "Man kann ohne Geld nachgeben");
        HoldingTestAccess.coffers(holding, 400);
        HoldingTestAccess.order(level, holding, player, Holdings.YIELD, 0);
        helper.assertTrue(!holding.risen() && holding.tax() == ReignState.Tax.LOW && holding.steward() == null && holding.coffers() < 400 && holding.mood() >= 45, "Nach dem Nachgeben: Steuer " + holding.tax()
                + ", Kasse " + holding.coffers() + ", Stimmung " + holding.mood());
        // nichts tun: Die Burg ist verloren
        HoldingTestAccess.rise(level, holding, false);
        HoldingTestAccess.second(level, holding, player, 10);
        RealmState state = RealmState.of(level);
        helper.assertTrue(!HoldingTestAccess.known(level, holding) && !state.isConquered(realm) && !state.isLordFallen(realm) && state.throne(realm).vacant && state.atWar(realm, player.getUUID())
                && state.fallen(realm) > 10, "Die Burg gehört noch dem Spieler");
        level.getEntitiesOfClass(Entity.class, net.minecraft.world.phys.AABB.of(piece.getBoundingBox()).inflate(8.0), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
        after(helper, player, realm);
        helper.succeed();
    }

    /** Ein Bauer greift den Herrn an, gibt auf, wenn es genug ist, und läuft danach heim. */
    private static void peasant(GameTestHelper helper) {
        ServerPlayer player = player(helper, "Steuereintreiber");
        ServerLevel level = helper.getLevel();
        Realm realm = Realm.EISENMARK;
        Holding holding = before(helper, player, realm);
        HoldingTestAccess.rise(level, holding, false);
        int ground = TownGameTests.ground(helper);
        BlockPos at = helper.absolutePos(new BlockPos(16, ground, 24));
        InsurgentEntity one = HoldingTestAccess.peasant(level, holding, at);
        helper.assertTrue(one != null && one.isRebel() && !one.getMainHandItem().isEmpty(), "Kein Bauer, oder er kommt mit leeren Händen");
        ModGameTests.await(helper, () -> one.getTarget() == player, 160, () -> "Er greift niemanden an (" + one.getTarget() + ")", () -> {
            one.hurtServer(level, level.damageSources().playerAttack(player), 60.0f);
            helper.assertTrue(one.isAlive() && one.hasSurrendered() && one.getTarget() == null && one.getMainHandItem().isEmpty(), "Er gibt nicht auf");
            float health = one.getHealth();
            one.damageCooldownTime = 0;
            one.hurtServer(level, level.damageSources().playerAttack(player), 60.0f);
            helper.assertTrue(one.isAlive() && one.getHealth() == health, "Man kann einen Besiegten weiter schlagen");
            after(helper, player, realm);
            one.discard();
            helper.succeed();
        });
    }
}
