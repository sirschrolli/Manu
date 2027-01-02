package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.serialization.DynamicOps;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.fall.FallTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.fall.Hold;
import io.github.sirschrolli.kingdomsatwar.war.fall.Strifes;
import io.github.sirschrolli.kingdomsatwar.war.fall.Successions;
import io.github.sirschrolli.kingdomsatwar.war.fall.Takeover;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feud;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import io.github.sirschrolli.kingdomsatwar.war.feud.Vassals;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Alte Reiche gehen unter, neue entstehen (seit 2.0): Namen und Wappen der Nachfolger, was beim Umsturz umzieht, der Streit um den Thron und der Einzug in die Burg. */
final class FallGameTests {
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NAMES = test("fall_names", FallGameTests::names);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HOLD = test("fall_hold", FallGameTests::hold);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REALM = test("fall_realm", FallGameTests::realm);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRIFE = test("fall_strife", FallGameTests::strife);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAKEOVER = test("fall_takeover", FallGameTests::takeover);

    private FallGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, NAMES, "fall_names", 60);
        TownGameTests.own(event, HOLD, "fall_hold", 60);
        TownGameTests.own(event, REALM, "fall_realm", 120);
        TownGameTests.own(event, STRIFE, "fall_strife", 120);
        TownGameTests.own(event, TAKEOVER, "fall_takeover", 900);
    }

    /** Ein Nachfolger heißt anders und sieht anders aus, hat aber dieselbe Burg; aus seiner Kennung wird er immer wieder derselbe. */
    private static void names(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Set<String> names = new HashSet<>();
        for (long s = 1; s <= 200; s++) {
            Realm old = Realm.lesser(7, -3, s * 0x9E3779B1L);
            Realm next = Realm.successor(old, s * 7919L);
            helper.assertTrue(Realm.byId(next.id()) == next, "Aus der Kennung wird ein anderes Reich: " + next.id());
            helper.assertTrue(next != old && next.origin() == old && old.origin() == old && !next.great(), "Falscher Ursprung: " + next.id());
            helper.assertTrue(next.seat() == old.seat() && CastlePlan.of(next) == CastlePlan.of(old), "Eine andere Burg: " + next.id());
            helper.assertTrue(CastleStyle.of(next, CastleStyle.Climate.TEMPERATE) == CastleStyle.of(old, CastleStyle.Climate.TEMPERATE), "Eine andere Bauweise: " + next.id());
            helper.assertTrue(Realm.successor(next, 5L).origin() == old, "Der Nachfolger des Nachfolgers vergisst, wer die Burg baute");
            names.add(next.shortName().getString());
        }
        helper.assertTrue(names.size() > 120, "Immer dieselben Namen: " + names.size());
        // gespeichert und geladen
        Successions.reset(level);
        Realm old = Realm.lesser(8, -3, 4711L);
        Successions.fall(level, old, Realm.successor(old, 99L), 2);
        DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag tag = Successions.Book.CODEC.encodeStart(ops, FallTestAccess.book(level)).getOrThrow();
        Tag again = Successions.Book.CODEC.encodeStart(ops, Successions.Book.CODEC.parse(ops, tag).getOrThrow()).getOrThrow();
        helper.assertTrue(tag.equals(again), "Nach dem Laden ist etwas anders: " + tag + " / " + again);
        over(level);
        helper.succeed();
    }

    private static void over(ServerLevel level) {
        Takeover.stop();
        Successions.reset(level);
        Feuds.reset(level);
    }

    /** Der innere Halt: Unglück zehrt daran, Geschenke helfen, und die großen Reiche ficht nichts an. */
    private static void hold(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Successions.reset(level);
        Realm realm = Realm.lesser(9, -4, 815L);
        int born = Hold.of(level, realm);
        helper.assertTrue(born >= 60 && Hold.mood(level, realm) == Hold.Mood.FIRM, "Am ersten Tag: " + born);
        Hold.shake(level, realm, 30, Hold.Cause.TAXES);
        helper.assertTrue(Hold.mood(level, realm) == Hold.Mood.RESTLESS && Hold.trouble(level, realm) == Hold.Cause.TAXES, "Nach dem ersten Unglück: " + Hold.of(level, realm));
        Hold.shake(level, realm, 90, Hold.Cause.HARVEST);
        helper.assertValueEqual(Hold.of(level, realm), 0, "tiefer geht es nicht");
        helper.assertTrue(Hold.mood(level, realm) == Hold.Mood.BRITTLE, "Es wankt nicht");
        Hold.mend(level, realm, 70);
        helper.assertTrue(Hold.mood(level, realm) == Hold.Mood.FIRM, "Es erholt sich nicht");
        Hold.shake(level, Realm.DORNFELS, 90, Hold.Cause.HARVEST);
        helper.assertValueEqual(Hold.of(level, Realm.DORNFELS), 100, "Halt eines großen Reichs");
        over(level);
        helper.succeed();
    }

    private static RealmWarriorEntity man(GameTestHelper helper, WarriorRole role, Realm realm, double x, double z) {
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(helper.getLevel(), EntitySpawnReason.EVENT);
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        man.setRealm(realm);
        man.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        man.setNoAi(true);
        helper.getLevel().addFreshEntity(man);
        return man;
    }

    /** Was beim Umsturz umzieht (die Burg, die Besatzung, der Gesandte) und was nicht mehr gilt (Krieg, Verträge, das Wohlwollen). */
    private static void realm(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        over(level);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Zeuge", helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 24.5)), 0.0f);
        Realm old = Realm.lesser(9, -5, 4242L);
        RealmState state = RealmState.of(level);
        state.reset(old);
        BlockPos castle = helper.absolutePos(new BlockPos(24, 4, 24));
        state.setCastle(old, castle, 1);
        state.pact(old, player.getUUID()).setTreaty(RealmState.Treaty.ALLIANCE);
        state.declareWar(old, java.util.UUID.randomUUID());
        Goodwill.set(level, old, player.getUUID(), 50);
        RealmWarriorEntity guard = man(helper, WarriorRole.FOOTMAN, old, 14.5, 14.5);
        RealmWarriorEntity lord = man(helper, WarriorRole.LORD, old, 18.5, 14.5);
        RealmEnvoyEntity envoy = Envoys.REALM_ENVOY.get().create(level, EntitySpawnReason.EVENT);
        envoy.snapTo(helper.absoluteVec(new Vec3(22.5, TownGameTests.ground(helper), 14.5)));
        envoy.setRealm(old);
        envoy.setNoAi(true);
        level.addFreshEntity(envoy);
        helper.runAfterDelay(3, () -> {
            Realm now = FallTestAccess.pretender(level, old);
            helper.assertTrue(now.field() != old.field() && !now.namesake(old), "Das neue Reich sieht aus wie das alte");
            Successions.fall(level, old, now, 1);
            helper.assertTrue(Successions.now(old) == now && Successions.gone(old) && !Successions.gone(now), "Dort herrscht noch das alte Reich");
            helper.assertTrue(castle.equals(state.castle(now)) && state.castle(old) == null, "Die Burg ist nicht mitgekommen");
            helper.assertTrue(!Diplomacy.allied(level, now, player.getUUID()) && Goodwill.of(level, now, player.getUUID()) == 0, "Der alte Bund gilt noch");
            helper.assertTrue(guard.realm() == now && !guard.isRemoved(), "Die Wache dient noch dem alten Reich");
            helper.assertTrue(lord.isRemoved(), "Der alte Herrscher sitzt noch da");
            helper.assertTrue(envoy.realm() == now, "Der Gesandte spricht noch für das alte Reich");
            helper.assertTrue(Takeover.awaits(level, now) && Successions.last(level, now).old() == old && Hold.mood(level, now) == Hold.Mood.FIRM, "Niemand hält Einzug");
            // und noch einmal
            Realm next = FallTestAccess.pretender(level, now);
            Successions.fall(level, now, next, 3);
            helper.assertTrue(Successions.now(old) == next && Successions.now(now) == next && next.origin() == old && !next.namesake(old) && !next.namesake(now), "Der zweite Umsturz ging schief");
            helper.assertTrue(guard.realm() == next && !Takeover.awaits(level, now) && Takeover.awaits(level, next), "Nach dem zweiten Umsturz stimmt etwas nicht");
            guard.discard();
            envoy.discard();
            player.discard();
            over(level);
            helper.succeed();
        });
    }

    /** Eine einzige Schlacht entscheidet über den Thron, und jeder erinnert sich, auf welcher Seite man stand. */
    private static void strife(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        over(level);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Zuenglein", helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 24.5)), 0.0f);
        BlockPos field = helper.absolutePos(new BlockPos(24, 4, 24));
        Realm old = Realm.lesser(9, -6, 77L);
        Realm rebel = FallTestAccess.pretender(level, old);
        Hold.set(level, old, 0, Hold.Cause.TAXES);
        Feud feud = Feuds.forceCivil(level, rebel, old, field, 0.0f, Hold.Cause.TAXES.ordinal());
        helper.assertTrue(feud.civil() && Strifes.torn(level, old) && Hold.mood(level, old) == Hold.Mood.TORN, "Niemand streitet um den Thron");
        Feuds.devSide(level, feud, player.getUUID(), 1);
        Feuds.devFinish(level, feud, 1);
        helper.assertTrue(Successions.now(old) == rebel && Feuds.all(level).isEmpty(), "Der Anwärter hat gewonnen und sitzt doch nicht auf dem Thron");
        helper.assertTrue(Goodwill.of(level, rebel, player.getUUID()) >= 50 && Feuds.favour(level, rebel, player.getUUID(), false), "Er dankt es nicht: " + Goodwill.of(level, rebel, player.getUUID()));
        // beim nächsten Mal hilft er dem Falschen: Der Herrscher behält seinen Thron
        Realm second = FallTestAccess.pretender(level, rebel);
        Feud again = Feuds.forceCivil(level, second, rebel, field, 0.0f, Hold.Cause.HEIRS.ordinal());
        Feuds.devSide(level, again, player.getUUID(), 1);
        Feuds.devFinish(level, again, -1);
        helper.assertTrue(Successions.now(old) == rebel && Hold.of(level, rebel) == FallTestAccess.saved(), "Der Herrscher hat gewonnen und verliert trotzdem");
        helper.assertTrue(Goodwill.of(level, rebel, player.getUUID()) <= -50, "Den Verrat nimmt ihm niemand übel: " + Goodwill.of(level, rebel, player.getUUID()));
        player.discard();
        over(level);
        helper.succeed();
    }

    /** Der Einzug: Ein Banner nach dem anderen wechselt die Farben, der neue Herrscher steht im Hof, und die Teppiche folgen. */
    /** Sobald die ganze Burg geladen ist. */
    private static void whenLoaded(GameTestHelper helper, BoundingBox box, int tries, Runnable then) {
        if (Vassals.loaded(helper.getLevel(), box)) {
            then.run();
            return;
        }
        helper.assertTrue(tries > 0, "Die Burg wird nicht geladen");
        helper.runAfterDelay(10, () -> whenLoaded(helper, box, tries - 1, then));
    }

    private static void takeover(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        over(level);
        Realm old = RealmsGameTests.pick(Realm.Seat.KEEP, r -> !r.has(Realm.Trait.UNDERMANNED));
        RealmCastlePiece piece = WarGameTests.buildCastle(helper, old, Rotation.CLOCKWISE_90, 3400, 2600, helper.absolutePos(BlockPos.ZERO).getY() + 4);   // (unter freiem Himmel)
        BoundingBox box = piece.getBoundingBox();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                level.setChunkForced(x, z, true);
            }
        }
        List<BlockPos> banners = Vassals.banners(level, box);
        helper.assertTrue(banners.size() > 4, "In der Burg hängen nur " + banners.size() + " Banner");
        Realm now = FallTestAccess.pretender(level, old);
        Successions.fall(level, old, now, 0);
        helper.assertTrue(piece.realm() == now, "Die Burg gehört noch dem alten Reich");
        whenLoaded(helper, box, 20, () -> {
            net.minecraft.world.phys.Vec3 mid = net.minecraft.world.phys.Vec3.atBottomCenterOf(piece.center()).add(0.0, 1.0, 0.0);
            helper.assertTrue(FallTestAccess.enter(level, piece, old, now), "Im Hof ist kein Platz: Mitte " + mid + ", Boden " + io.github.sirschrolli.kingdomsatwar.court.Court.ground(level, mid, 3)
                    + ", Höhe " + level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, piece.center().getX(), piece.center().getZ()));
            helper.runAfterDelay(60, () -> helper.assertTrue(Takeover.progress(now)[1] < banners.size(), "Alle Banner wechseln auf einmal"));
            helper.runAfterDelay(420, () -> {
                int wrong = 0;
                for (BlockPos pos : banners) {
                    Block block = level.getBlockState(pos).getBlock();
                    wrong += block == (block instanceof WallBannerBlock ? now.wallBanner() : now.standingBanner()) ? 0 : 1;
                }
                helper.assertValueEqual(wrong, 0, "Banner mit alten Farben");
                helper.assertTrue(!Takeover.awaits(level, now) && !RealmState.of(level).throne(now).vacant, "Der Thron ist noch leer");
                List<RealmLordEntity> lords = level.getEntitiesOfClass(RealmLordEntity.class, net.minecraft.world.phys.AABB.of(box));
                helper.assertTrue(lords.size() == 1 && lords.getFirst().realm() == now, "Herrscher in der Burg: " + lords.size());
                int carpets = 0;
                for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    carpets += level.getBlockState(pos).is(Blocks.CARPET.pick(old.field())) && now.field() != old.field() && now.charge() != old.field() ? 1 : 0;
                }
                helper.assertValueEqual(carpets, 0, "Teppiche in den alten Farben");
                level.getEntitiesOfClass(RealmWarriorEntity.class, net.minecraft.world.phys.AABB.of(box).inflate(8.0)).forEach(net.minecraft.world.entity.Entity::discard);
                level.getEntitiesOfClass(RealmEnvoyEntity.class, net.minecraft.world.phys.AABB.of(box).inflate(8.0)).forEach(net.minecraft.world.entity.Entity::discard);
                for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                    for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                        level.setChunkForced(x, z, false);
                    }
                }
                over(level);
                helper.succeed();
            });
        });
    }
}
