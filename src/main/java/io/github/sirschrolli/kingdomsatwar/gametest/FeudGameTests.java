package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.serialization.DynamicOps;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Warfields;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleRelicBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleWreckBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.Battlefields;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feud;
import io.github.sirschrolli.kingdomsatwar.war.feud.FeudTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
import io.github.sirschrolli.kingdomsatwar.war.feud.Vassals;
import io.github.sirschrolli.kingdomsatwar.war.feud.WarGraveBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.WarGraveBlockEntity;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Kriege der Reiche untereinander (seit 2.0, Teil 10): Boten und ihr Gold, die Feldschlacht, was von ihr bleibt, und Burgen unter fremdem Banner. */
final class FeudGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVED = test("feud_saved", FeudGameTests::saved);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OFFER = test("feud_offer", FeudGameTests::offer);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BATTLE = test("feud_battle", FeudGameTests::battle);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VASSAL = test("feud_vassal", FeudGameTests::vassal);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LAND = test("feud_land", FeudGameTests::land);

    private FeudGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, SAVED, "feud_saved", 60);
        TownGameTests.own(event, OFFER, "feud_offer", 200);
        TownGameTests.own(event, BATTLE, "feud_battle", 2400);
        TownGameTests.own(event, VASSAL, "feud_vassal", 100);
        TownGameTests.own(event, LAND, "feud_land", 100);
    }

    private static Vec3 at(GameTestHelper helper, double x, double z) {
        return helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
    }

    /** Krieg, Vasallen und Gefallen überstehen das Speichern. */
    private static void saved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Feuds.reset(level);
        BlockPos field = helper.absolutePos(new BlockPos(24, 2, 24));
        Feud feud = Feuds.force(level, Realm.EISENMARK, Realm.RABENSTEIN, field, 30.0f);
        FeudTestAccess.take(level, Realm.lesser(3, 5, 77L), Realm.EISENMARK);
        DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag tag = Feuds.Book.CODEC.encodeStart(ops, Feuds.book(level)).getOrThrow();
        Feuds.Book back = Feuds.Book.CODEC.parse(ops, tag).getOrThrow();
        Tag again = Feuds.Book.CODEC.encodeStart(ops, back).getOrThrow();
        helper.assertTrue(tag.equals(again), "Nach dem Laden ist etwas anders: " + tag + " / " + again);
        helper.assertTrue(tag.toString().contains(feud.id().toString()) || tag.toString().contains("Field"), "Der Krieg ist nicht gespeichert: " + tag);
        helper.assertTrue(FieldBattle.isCamp(feud.camp(1)) && FieldBattle.isCamp(feud.camp(-1)) && FieldBattle.foes(feud.camp(1), feud.camp(-1)) && !FieldBattle.foes(feud.camp(1), feud.camp(1)),
                "Die Kennungen der beiden Seiten passen nicht zusammen");
        helper.assertTrue(!FieldBattle.isCamp(RealmWarriorEntity.PATROL), "Eine Streife gilt als Heer");
        Feuds.reset(level);
        helper.succeed();
    }

    /** Boten beider Seiten: Gold im Voraus, Frieden dazu – und wer beide nimmt und dann zuschlägt, hat einen Feind mehr. */
    private static void offer(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Feuds.reset(level);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Soeldner", at(helper, 24.5, 24.5), 0.0f);
        RealmState state = RealmState.of(level);
        state.declareWar(Realm.EISENMARK, player.getUUID());
        Feud feud = FeudTestAccess.quarrel(level, Realm.EISENMARK, Realm.RABENSTEIN, player.blockPosition());
        MessengerEntity first = FeudTestAccess.dispatch(level, feud, 1, player);
        helper.assertTrue(first != null, "Kein Bote kommt");
        helper.assertTrue(first.realm().equals(Realm.EISENMARK) && player.getUUID().equals(first.seeks()), "Der Bote kommt vom falschen Hof");
        first.snapTo(player.getX() + 1.5, player.getY(), player.getZ());
        int price = FeudTestAccess.price(feud, 1);
        int before = Coins.total(player);
        Feuds.answer(player, first.getId(), Feuds.ACCEPT);
        helper.assertTrue(Coins.total(player) - before == price / 2, "Vorschuss " + (Coins.total(player) - before) + " statt " + price / 2);
        helper.assertTrue(feud.side(player.getUUID()) == 1, "Er kämpft nicht für Eisenmark");
        helper.assertTrue(!state.atWar(Realm.EISENMARK, player.getUUID()), "Trotz Handschlag noch Krieg");
        helper.assertTrue(!first.waits(), "Der Bote wartet weiter");
        Feuds.answer(player, first.getId(), Feuds.ACCEPT);
        helper.assertTrue(Coins.total(player) - before == price / 2, "Er zahlt zweimal");
        // die andere Seite: erst feilschen, dann auch dieses Gold nehmen
        MessengerEntity second = FeudTestAccess.dispatch(level, feud, -1, player);
        helper.assertTrue(second != null, "Der zweite Bote kommt nicht");
        second.snapTo(player.getX() - 1.5, player.getY(), player.getZ());
        int middle = Coins.total(player);
        Feuds.answer(player, second.getId(), Feuds.HAGGLE);
        if (second.waits()) {
            Feuds.answer(player, second.getId(), Feuds.ACCEPT);
            int more = Coins.total(player) - middle;
            helper.assertTrue(more == Math.round(FeudTestAccess.price(feud, -1) * 1.5f) / 2, "Nach dem Feilschen gibt es " + more);
        } else {
            helper.assertTrue(Coins.total(player) == middle, "Er ging, und es klimpert trotzdem");
            MessengerEntity third = FeudTestAccess.dispatch(level, feud, -1, player);
            third.snapTo(player.getX() - 1.5, player.getY(), player.getZ());
            Feuds.answer(player, third.getId(), Feuds.ACCEPT);
            third.discard();
        }
        helper.assertTrue(feud.side(player.getUUID()) == -1, "Das letzte Wort zählt nicht");
        first.discard();
        second.discard();
        Feuds.reset(level);
        Fix11WesenGameTests.leave(player);
        helper.succeed();
    }

    /** Die ganze Schlacht: Aufmarsch, Sturm, der Spieler schlägt sich auf eine Seite, Sieg – und danach Fundstücke, Krähen, Gräber und wieder Gras. */
    private static void battle(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Feuds.reset(level);
        int ground = TownGameTests.ground(helper);
        // breiter als die Testfläche: Die Heere brauchen Platz
        for (int x = -16; x < 64; x++) {
            for (int z = 0; z < 48; z++) {
                BlockPos floor = helper.absolutePos(new BlockPos(x, ground - 1, z));
                level.setBlock(floor.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                level.setBlock(floor, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                for (int y = 1; y < 12; y++) {
                    if (!level.getBlockState(floor.above(y)).isAir()) {
                        level.setBlock(floor.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
        BlockPos center = helper.absolutePos(new BlockPos(24, ground, 24));
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Zuschauer", at(helper, 24.5, 4.5), 0.0f);
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);
        player.setHealth(1000.0f);
        Feud feud = Feuds.force(level, Realm.EISENMARK, Realm.RABENSTEIN, center, 0.0f);
        Battlefields.Field[] field = {null};
        ModGameTests.await(helper, () -> feud.stage() == Feud.Stage.BATTLE, 200, () -> "Die Heere treten nicht an", () -> {
            List<RealmWarriorEntity> a = FeudTestAccess.men(level, feud, 1);
            List<RealmWarriorEntity> b = FeudTestAccess.men(level, feud, -1);
            helper.assertTrue(a.size() >= 14 && b.size() >= 14, "Nur " + a.size() + " gegen " + b.size());
            helper.assertTrue(a.stream().allMatch(man -> man.realm().equals(Realm.EISENMARK)) && b.stream().allMatch(man -> man.realm().equals(Realm.RABENSTEIN)), "Falsche Farben im Heer");
            helper.assertTrue(a.stream().filter(man -> man.role() == WarriorRole.CAPTAIN).count() >= 1, "Niemand führt sie an");
            helper.assertTrue(a.stream().allMatch(man -> man.getX() < center.getX()) && b.stream().allMatch(man -> man.getX() > center.getX()), "Sie stehen nicht einander gegenüber");
            helper.assertTrue(a.stream().allMatch(man -> man.getTarget() == null), "Sie schlagen los, bevor geblasen wird");
            // der Spieler steht noch auf keiner Seite; sein erster Hieb trifft Rabenstein
            RealmWarriorEntity foe = b.getFirst();
            RealmWarriorEntity friend = a.getFirst();
            float health = foe.getHealth();
            foe.hurtServer(level, level.damageSources().playerAttack(player), 3.0f);
            helper.assertTrue(feud.side(player.getUUID()) == 1, "Der Hieb zählt nicht: " + feud.side(player.getUUID()));
            helper.assertTrue(!RealmState.of(level).atWar(Realm.RABENSTEIN, player.getUUID()), "Ein Hieb auf dem Feld ist schon ein Krieg");
            float whole = friend.getHealth();
            friend.hurtServer(level, level.damageSources().playerAttack(player), 5.0f);
            helper.assertTrue(friend.getHealth() == whole && feud.side(player.getUUID()) == 1, "Er trifft die eigenen Leute");
            helper.assertTrue(foe.getHealth() <= health, "Der Gegner wird gesünder");
            FeudTestAccess.hurry(level, feud);
        });
        long[] fighting = {0L, 0L};
        // (schon die Pfeile fordern Opfer: gewartet wird, bis die Reihen wirklich aufeinandertreffen)
        ModGameTests.await(helper, () -> {
            List<RealmWarriorEntity> men = FeudTestAccess.men(level, feud, 1);
            fighting[0] = men.stream().filter(man -> man.getTarget() instanceof RealmWarriorEntity other && FieldBattle.foes(man.raid(), other.raid())).count();
            fighting[1] = men.size();
            return FeudTestAccess.charged(feud) && FeudTestAccess.fallen(feud) >= 3 && fighting[0] * 2 >= fighting[1];
        }, 1200, () -> "Nach dem Sturm fielen " + FeudTestAccess.fallen(feud) + ", und " + fighting[0] + " von " + fighting[1] + " kämpfen (" + FeudTestAccess.act(feud) + ")", () -> {
            List<RealmWarriorEntity> a = FeudTestAccess.men(level, feud, 1);
            helper.assertTrue(a.stream().noneMatch(man -> man.getTarget() == player), "Die eigene Seite greift ihn an");
            FeudTestAccess.drain(feud);
            for (RealmWarriorEntity man : FeudTestAccess.men(level, feud, -1)) {
                man.damageCooldownTime = 0;
                man.hurtServer(level, level.damageSources().generic(), 100_000.0f);
            }
        });
        ModGameTests.await(helper, () -> feud.stage() == Feud.Stage.LULL, 1600, () -> "Die Schlacht endet nicht: " + FeudTestAccess.men(level, feud, 1).size() + " gegen "
                + FeudTestAccess.men(level, feud, -1).size(), () -> {
            helper.assertTrue(feud.winsA() == 1 && feud.winsB() == 0, "Falscher Sieger: " + feud.winsA() + " zu " + feud.winsB());
            field[0] = FeudTestAccess.field(level, center);
            helper.assertTrue(field[0] != null, "Kein Schlachtfeld");
            helper.assertTrue(field[0].relics().size() >= 8, "Nur " + field[0].relics().size() + " Fundstücke");
            helper.assertTrue(field[0].trampled() >= 10, "Nur " + field[0].trampled() + " Stellen zertrampelt");
            long lying = field[0].relics().stream().filter(pos -> level.getBlockState(pos).is(Warfields.BATTLE_RELIC.get()) || level.getBlockState(pos).is(Warfields.BATTLE_WRECK.get())).count();
            helper.assertTrue(lying == field[0].relics().size(), "Es liegen nur " + lying);
            long wrecks = field[0].relics().stream().filter(pos -> level.getBlockState(pos).is(Warfields.BATTLE_WRECK.get())).count();
            helper.assertTrue(wrecks >= 3, "Nur " + wrecks + " große Trümmer");
            FeudTestAccess.own(level, field[0], player, List.of("Berthold", "Kunigunde"));
            // die Nacht vergeht: Die Toten sind begraben
            player.teleportTo(level, center.getX() + 0.5, center.getY(), center.getZ() - 32.5, java.util.Set.of(), 0.0f, 0.0f, true);
            Battlefields.devAge(level, field[0], 6000L);
            for (int i = 0; i < 3; i++) {
                Battlefields.devSecond(level);
            }
            helper.assertTrue(field[0].graves().size() >= 3, "Nur " + field[0].graves().size() + " Gräber");
            long named = field[0].graves().stream().filter(pos -> level.getBlockEntity(pos) instanceof WarGraveBlockEntity grave && grave.lines().size() == 2
                    && grave.lines().getFirst().getString().contains("Kunigunde")).count();
            helper.assertTrue(named == 1, named + " Gräber mit den Namen der eigenen Leute");
            // Tage später: Gras, Mohn und Moos
            Battlefields.devAge(level, field[0], 7 * 24000L);
            for (int i = 0; i < 60 && Battlefields.all(level).contains(field[0]); i++) {
                Battlefields.devSecond(level);
            }
            helper.assertTrue(!Battlefields.all(level).contains(field[0]), "Es wächst nicht zu: noch " + field[0].trampled() + " Stellen, " + field[0].relics().size() + " Fundstücke");
            helper.assertTrue(field[0].graves().stream().allMatch(pos -> level.getBlockState(pos).getValue(WarGraveBlock.OLD)), "Kein Moos auf den Gräbern");
            int bare = 0;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-20, -1, -18), center.offset(20, -1, 18))) {
                bare += level.getBlockState(pos).is(Blocks.COARSE_DIRT) || level.getBlockState(pos).is(Blocks.ROOTED_DIRT) ? 1 : 0;
            }
            helper.assertTrue(bare == 0, bare + " Stellen bleiben kahl");
            FeudTestAccess.discardCrows(level, field[0]);
            level.getEntitiesOfClass(RealmWarriorEntity.class, new net.minecraft.world.phys.AABB(center).inflate(90.0)).forEach(LivingEntity::discard);
            Feuds.reset(level);
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Wer einem Reich zum Sieg verholfen hat, bekommt Land: höchstens dreimal, danach Gold. Wer nur dabeistand, geht leer aus. */
    private static void land(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Feuds.reset(level);
        ServerPlayer hero = Fix11WesenGameTests.player(helper, "Landsknecht", at(helper, 10.5, 10.5), 0.0f);
        ServerPlayer idler = Fix11WesenGameTests.player(helper, "Gaffer", at(helper, 14.5, 10.5), 0.0f);
        int before = 0;
        for (int i = 0; i < Feuds.GIFTS + 1; i++) {
            Feud feud = FeudTestAccess.quarrel(level, Realm.EISENMARK, Realm.RABENSTEIN, hero.blockPosition());
            FeudTestAccess.side(feud, hero, 1);
            FeudTestAccess.side(feud, idler, 1);
            FeudTestAccess.helped(feud, hero);
            before = Coins.total(hero);
            FeudTestAccess.conclude(level, feud, 1);
            helper.assertTrue(Feuds.gifts(level, hero.getUUID()) == Math.min(i + 1, Feuds.GIFTS), "Nach dem " + (i + 1) + ". Sieg: " + Feuds.gifts(level, hero.getUUID()) + " Landgeschenke");
        }
        helper.assertTrue(Coins.total(hero) - before == 135, "Statt Land gibt es " + (Coins.total(hero) - before));
        helper.assertTrue(Feuds.granted(level, Realm.EISENMARK, hero.getUUID()) && !Feuds.granted(level, Realm.RABENSTEIN, hero.getUUID()), "Das falsche Reich verschenkt Land");
        helper.assertTrue(Feuds.gifts(level, idler.getUUID()) == 0 && !Feuds.favour(level, Realm.EISENMARK, idler.getUUID(), false), "Der Gaffer wird belohnt");
        helper.assertTrue(Feuds.favour(level, Realm.EISENMARK, hero.getUUID(), false), "Eisenmark schuldet ihm nichts");
        // es übersteht das Speichern
        DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Feuds.Book back = Feuds.Book.CODEC.parse(ops, Feuds.Book.CODEC.encodeStart(ops, Feuds.book(level)).getOrThrow()).getOrThrow();
        helper.assertTrue(Feuds.Book.CODEC.encodeStart(ops, back).getOrThrow().toString().contains(hero.getUUID() + "/" + Realm.EISENMARK.id()), "Das Land ist nicht gespeichert");
        Feuds.reset(level);
        Fix11WesenGameTests.leave(hero);
        Fix11WesenGameTests.leave(idler);
        helper.succeed();
    }

    /** Ein Vasall trägt die Banner seines Herrn; wer ihn angreift, hat auch den Herrn gegen sich; fällt der Herr, ist er frei. */
    private static void vassal(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Feuds.reset(level);
        Realm small = Realm.lesser(7, -4, 4711L);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Fehdehandschuh", at(helper, 10.5, 10.5), 0.0f);
        RealmState state = RealmState.of(level);
        helper.assertTrue(!FeudTestAccess.take(level, Realm.DORNFELS, Realm.SILBERAU) && !Vassals.isVassal(level, Realm.DORNFELS), "Eine Stammburg fällt");
        helper.assertTrue(FeudTestAccess.take(level, small, Realm.SILBERAU) && Vassals.lord(level, small).equals(Realm.SILBERAU), "Kein neuer Herr");
        helper.assertTrue(Vassals.of(level, Realm.SILBERAU).contains(small), "Er fehlt unter den Vasallen");
        Diplomacy.war(level, small, player.getUUID());
        helper.assertTrue(state.atWar(small, player.getUUID()) && state.atWar(Realm.SILBERAU, player.getUUID()), "Der Herr lässt seinen Vasallen im Stich");
        // verliert der Herr, wechseln die Vasallen
        FeudTestAccess.take(level, Realm.SILBERAU, Realm.DORNFELS);
        helper.assertTrue(Vassals.lord(level, small).equals(Realm.DORNFELS), "Der Vasall bleibt beim Verlierer: " + Vassals.lord(level, small).id());
        helper.assertTrue(Vassals.free(level, Realm.DORNFELS).contains(small) && !Vassals.isVassal(level, small), "Er kommt nicht frei");
        // die Banner
        BlockPos stand = helper.absolutePos(new BlockPos(6, TownGameTests.ground(helper), 6));
        level.setBlock(stand, Realm.RABENSTEIN.standingBanner().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(stand.offset(3, 1, 0), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(stand.offset(3, 1, 1), Realm.RABENSTEIN.wallBanner().defaultBlockState().setValue(WallBannerBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        int count = FeudTestAccess.paint(level, new BoundingBox(stand.getX() - 2, stand.getY() - 1, stand.getZ() - 2, stand.getX() + 5, stand.getY() + 3, stand.getZ() + 3), Realm.SILBERAU);
        helper.assertTrue(count == 2, count + " Banner statt 2");
        for (BlockPos pos : List.of(stand, stand.offset(3, 1, 1))) {
            BlockState now = level.getBlockState(pos);
            helper.assertTrue(now.getBlock() instanceof AbstractBannerBlock banner && banner.getColor() == Realm.SILBERAU.field(), "Falsches Tuch: " + now);
            helper.assertTrue(level.getBlockEntity(pos) instanceof BannerBlockEntity entity && !entity.getPatterns().layers().isEmpty(), "Das Wappen fehlt");
        }
        helper.assertTrue(level.getBlockState(stand.offset(3, 1, 1)).getValue(WallBannerBlock.FACING) == Direction.SOUTH, "Das Banner hängt verdreht");
        // Fundstücke gibt es in jeder Art, und jedes bringt etwas
        for (BattleRelicBlock.Kind kind : BattleRelicBlock.Kind.values()) {
            BlockState relic = Warfields.BATTLE_RELIC.get().defaultBlockState().setValue(BattleRelicBlock.KIND, kind).setValue(BattleRelicBlock.COLOR, DyeColor.PURPLE);
            helper.assertTrue(BattleRelicBlock.loot(relic, level.getRandom()).stream().noneMatch(net.minecraft.world.item.ItemStack::isEmpty), "Leeres Fundstück: " + kind);
        }
        for (BattleWreckBlock.Kind kind : BattleWreckBlock.Kind.values()) {
            BlockState wreck = Warfields.BATTLE_WRECK.get().defaultBlockState().setValue(BattleWreckBlock.KIND, kind).setValue(BattleWreckBlock.COLOR, DyeColor.PURPLE);
            helper.assertTrue(BattleWreckBlock.loot(wreck, level.getRandom()).stream().noneMatch(net.minecraft.world.item.ItemStack::isEmpty), "Leere Trümmer: " + kind);
        }
        Feuds.reset(level);
        Fix11WesenGameTests.leave(player);
        helper.succeed();
    }
}
