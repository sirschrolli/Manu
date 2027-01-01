package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.Honour;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.honour.Deed;
import io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook;
import io.github.sirschrolli.kingdomsatwar.war.honour.GuardianStatueBlock;
import io.github.sirschrolli.kingdomsatwar.war.honour.Honours;
import io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlock;
import io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlockEntity;
import io.github.sirschrolli.kingdomsatwar.war.honour.Triumph;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Orden und Ehrenmal (Teil 10): Wer eine Heldentat vollbringt, bekommt seinen Orden und wird stärker; wer fällt, steht auf den Tafeln, und Blumen machen den anderen Mut. */
final class HonourGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEEDS = test("honour_deeds", HonourGameTests::deeds);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MEMORIAL = test("honour_memorial", HonourGameTests::memorial);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRIUMPH = test("honour_triumph", HonourGameTests::triumph);

    private HonourGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, DEEDS, "honour_deeds", 400);
        TownGameTests.own(event, MEMORIAL, "honour_memorial", 200);
        TownGameTests.own(event, TRIUMPH, "honour_triumph", 1400);
    }

    static SoldierEntity soldier(GameTestHelper helper, ServerPlayer lord, SoldierType type, double x, double z) {
        SoldierEntity man = ModEntities.SOLDIERS.get(type).get().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        man.equip();
        man.giveRandomName();
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        man.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        man.setOwner(lord);
        man.setMode(SoldierEntity.MODE_HOLD, man.blockPosition());
        man.setRations(7);
        helper.getLevel().addFreshEntity(man);
        return man;
    }

    /** {@code man} besiegt {@code foe} mit einem Hieb. */
    private static void fell(SoldierEntity man, LivingEntity foe) {
        ServerLevel level = (ServerLevel) man.level();
        foe.hurtServer(level, level.damageSources().mobAttack(man), 100_000.0f);
    }

    private static Mob zombie(GameTestHelper helper, double x, double z) {
        Mob zombie = EntityTypes.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        zombie.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        zombie.setNoAi(true);
        helper.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    private static void deeds(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Ordensherr", helper.absoluteVec(new Vec3(10.5, TownGameTests.ground(helper), 24.5)), 0.0f);
        ServerLevel level = helper.getLevel();
        SoldierEntity man = soldier(helper, lord, SoldierType.KNIGHT, 14.5, 24.5);
        fell(man, zombie(helper, 18.5, 24.5));
        helper.assertTrue(man.foes() == 1 && man.deeds() == 0 && man.medals() == 0, "Ein Zombie ist noch keine Heldentat (" + man.foes() + ", " + man.deeds() + ")");
        // schwer verwundet weitergekämpft
        man.setHealth(man.getMaxHealth() * 0.1f);
        fell(man, zombie(helper, 18.5, 24.5));
        helper.assertTrue(man.deeds() == Deed.BEAR.bit(), "Schwer verwundet gesiegt, aber kein Bär: " + man.deeds());
        man.setHealth(man.getMaxHealth());
        // dem Herrn das Leben gerettet
        lord.setHealth(4.0f);
        Mob threat = zombie(helper, 12.5, 24.5);
        threat.setTarget(lord);
        fell(man, threat);
        helper.assertTrue((man.deeds() & Deed.SHIELD.bit()) != 0, "Er hat seinen Herrn gerettet, aber kein Schild");
        lord.setHealth(lord.getMaxHealth());
        // einen Hauptmann besiegt
        RealmWarriorEntity captain = ModEntities.REALM_WARRIORS.get(WarriorRole.CAPTAIN).get().create(level, EntitySpawnReason.COMMAND);
        captain.setRealm(Realm.DORNFELS);
        captain.snapTo(man.getX() + 3.0, man.getY(), man.getZ(), 0.0f, 0.0f);
        captain.setNoAi(true);
        level.addFreshEntity(captain);
        fell(man, captain);
        helper.assertTrue((man.deeds() & Deed.CROWN.bit()) != 0 && !man.crownFoe().isEmpty(), "Er hat einen Hauptmann besiegt, aber keine Krone (" + man.crownFoe() + ")");
        // dreißig Gegner
        while (man.foes() < Deed.FOES - 1) {
            man.countFoe();
        }
        helper.assertTrue((man.deeds() & Deed.SWORDS.bit()) == 0, "Die Schwerter kamen zu früh");
        fell(man, zombie(helper, 18.5, 24.5));
        helper.assertTrue((man.deeds() & Deed.SWORDS.bit()) != 0, "Nach " + man.foes() + " Gegnern keine Schwerter");
        // die Ehrung: Er kniet, bekommt den ersten Orden und wird stärker
        int owed = Integer.bitCount(man.deeds());
        lord.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Honour.MEDAL.get(), 5));
        double health = man.getMaxHealth();
        Honours.decorate(level, lord, man, InteractionHand.MAIN_HAND);
        helper.assertTrue(man.honoured() > 0 && lord.getMainHandItem().getCount() == 4 && man.medals() == 0, "Er kniet nicht nieder");
        Honours.decorate(level, lord, man, InteractionHand.MAIN_HAND);
        helper.assertTrue(lord.getMainHandItem().getCount() == 4, "Mitten in der Ehrung nahm er noch einen Orden");
        ModGameTests.await(helper, () -> man.medals() != 0 && man.honoured() <= 0, 200, () -> "Kein Orden: noch " + man.honoured() + " Ticks, Orden " + man.medals(), () -> {
            helper.assertTrue(man.medals() == Deed.CROWN.bit() && Integer.bitCount(man.deeds()) == owed - 1, "Er trägt " + Honours.list(man.medals()).getString());
            helper.assertTrue(man.getMaxHealth() > health * 1.02, "Mit Orden ist er nicht zäher: " + health + " → " + man.getMaxHealth());
            SoldierEntity trained = ModEntities.SOLDIERS.get(SoldierType.MAN_AT_ARMS).get().create(level, EntitySpawnReason.COMMAND);
            trained.copyPersonFrom(man);
            helper.assertTrue(trained.medals() == man.medals() && trained.deeds() == man.deeds() && trained.foes() == man.foes(), "Bei der Ausbildung gingen die Orden verloren");
            SoldierEntity plain = soldier(helper, lord, SoldierType.ARCHER, 20.5, 28.5);
            Honours.decorate(level, lord, plain, InteractionHand.MAIN_HAND);
            helper.assertTrue(plain.honoured() <= 0 && lord.getMainHandItem().getCount() == 4, "Ein Orden ohne Heldentat");
            plain.discard();
            man.discard();
            Fix11WesenGameTests.leave(lord);
            TownGameTests.clearArea(helper);
            helper.succeed();
        });
    }

    private static void memorial(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Trauernder", helper.absoluteVec(new Vec3(4.5, TownGameTests.ground(helper), 4.5)), 0.0f);
        ServerLevel level = helper.getLevel();
        FallenBook.clear(level.getServer(), lord.getUUID());
        BlockPos origin = TownGameTests.originFor(helper, BuildingType.MEMORIAL.blueprint(), 24, 24);
        BuildingType.MEMORIAL.blueprint().placeAll(level, origin, Rotation.CLOCKWISE_90);
        List<MemorialTabletBlockEntity> tablets = new ArrayList<>();
        int[] statue = new int[3];
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, -1, -8), origin.offset(8, 8, 8))) {
            if (level.getBlockEntity(pos) instanceof MemorialTabletBlockEntity tablet) {
                tablet.claim(lord.getUUID());
                tablets.add(tablet);
            }
            if (level.getBlockState(pos).is(Honour.GUARDIAN_STATUE.get())) {
                statue[level.getBlockState(pos).getValue(GuardianStatueBlock.PART).ordinal()]++;
            }
        }
        tablets.sort(java.util.Comparator.comparingInt(MemorialTabletBlockEntity::page));
        helper.assertTrue(tablets.size() == 8 && tablets.getFirst().page() == 0 && tablets.getLast().page() == 7, tablets.size() + " Tafeln");
        helper.assertTrue(statue[0] == 1 && statue[1] == 1 && statue[2] == 1, "Der Wächter ist unvollständig");
        // sechs Gefallene: vier auf der ersten Tafel, zwei auf der nächsten, der letzte zuoberst
        for (int i = 1; i <= 6; i++) {
            FallenBook.enter(level.getServer(), lord.getUUID(), new FallenBook.Fallen(Component.literal("Mann " + i), 0, i == 6 ? Deed.BEAR.bit() : 0, i, Component.literal("gefallen")));
        }
        tablets.forEach(tablet -> tablet.refresh(level));
        helper.assertTrue(tablets.get(0).names().size() == 4 && tablets.get(0).names().getFirst().getString().equals("Mann 6") && tablets.get(0).total() == 6
                && tablets.get(1).names().size() == 2 && tablets.get(1).names().getLast().getString().equals("Mann 1") && tablets.get(2).names().isEmpty(), "Auf den Tafeln steht "
                + tablets.stream().map(t -> t.names().size() + "").toList());
        // Blumen: nur die ersten des Tages machen Mut
        helper.assertTrue(!FallenBook.honoured(level.getServer(), lord.getUUID()), "Schon vor den Blumen sind sie geehrt");
        ItemStack poppies = new ItemStack(Items.POPPY, 10);
        for (int i = 0; i < 8; i++) {
            tablets.get(0).flower(lord, poppies);
        }
        helper.assertTrue(tablets.get(0).flowers().size() == MemorialTabletBlockEntity.FLOWERS && poppies.getCount() == 2 && FallenBook.honoured(level.getServer(), lord.getUUID()), "Blumen: "
                + tablets.get(0).flowers().size());
        // ein Soldat fällt: Sein Name steht im Buch, mit seinen Orden
        SoldierEntity man = soldier(helper, lord, SoldierType.SWORDSMAN, 6.5, 8.5);
        man.earn(Deed.SWORDS, "");
        man.award(Deed.SWORDS);
        man.hurtServer(level, level.damageSources().mobAttack(zombie(helper, 8.5, 8.5)), 100_000.0f);
        FallenBook.Fallen last = FallenBook.of(level.getServer(), lord.getUUID()).getFirst();
        helper.assertTrue(FallenBook.total(level.getServer(), lord.getUUID()) == 7 && last.name().getString().contains(man.getPersonalName()) && last.medals() == Deed.SWORDS.bit()
                && !last.how().getString().isEmpty(), "Im Buch steht zuletzt " + last.name().getString());
        // (die Tafel führt von Hand gesetzt weiter)
        helper.assertTrue(Honour.MEMORIAL_TABLET.get().defaultBlockState().getValue(MemorialTabletBlock.PAGE) == 0, "Die erste Tafel trägt nicht die Überschrift");
        FallenBook.clear(level.getServer(), lord.getUUID());
        Fix11WesenGameTests.leave(lord);
        TownGameTests.clearArea(helper);
        helper.succeed();
    }

    /**
     * Der Triumphzug: ohne Sieg gibt es keinen, ohne Soldaten auch nicht. Mit beidem stellen sie sich auf (Banner, Trommeln, Zweierreihen), folgen der Spur ihres Herrn um den Platz, die Bürger
     * kommen an den Weg; nach 60 Blöcken feiern alle am Banner, danach sind Stadt und Heer guter Dinge. Wird er unterwegs angegriffen, löst sich der Zug auf – der Sieg bleibt.
     */
    private static void triumph(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        int y = TownGameTests.ground(helper);
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Triumphator", helper.absoluteVec(new Vec3(24.5, y, 34.5)), 180.0f);
        Triumph.reset(server);
        Town town = TownGameTests.found(helper, lord, new BlockPos(24, y, 24));
        for (Profession job : new Profession[] {Profession.BUILDER, Profession.FARMER, Profession.SMITH, Profession.MERCHANT, Profession.FARMER, Profession.MERCHANT}) {
            helper.assertTrue(TownManager.spawnCitizen(level, town, job) != null, "Kein Bürger");
        }
        Component why = Triumph.start(lord);
        helper.assertTrue(why != null && !Triumph.running(lord.getUUID()), "Ein Triumphzug ohne Sieg");
        Triumph.victory(server, lord.getUUID(), Realm.DORNFELS.shortName());
        helper.assertTrue(Triumph.waits(server, lord.getUUID()) && !Triumph.glows(server, lord.getUUID()), "Der Sieg steht nicht im Buch");
        helper.assertTrue(Triumph.start(lord) != null, "Ein Triumphzug ohne Soldaten");
        List<SoldierEntity> men = new ArrayList<>();
        SoldierType[] types = {SoldierType.CAPTAIN, SoldierType.KNIGHT, SoldierType.SWORDSMAN, SoldierType.ARCHER, SoldierType.SPEARMAN, SoldierType.SWORDSMAN, SoldierType.CROSSBOWMAN};
        for (int i = 0; i < types.length; i++) {
            SoldierEntity man = soldier(helper, lord, types[i], 21.5 + i, 38.5);
            man.setMode(SoldierEntity.MODE_FOLLOW, null);
            men.add(man);
        }
        why = Triumph.start(lord);
        helper.assertTrue(why == null && Triumph.running(lord.getUUID()), "Er beginnt nicht: " + (why == null ? "?" : why.getString()));
        int[] banners = {0, 0};
        men.forEach(man -> {
            banners[0] += man.parade() == SoldierEntity.PARADE_BANNER ? 1 : 0;
            banners[1] += man.parade() == SoldierEntity.PARADE_DRUM ? 1 : 0;
        });
        helper.assertTrue(banners[0] >= 1 && banners[1] >= 1 && men.getFirst().parade() == SoldierEntity.PARADE_MARCH, banners[0] + " Banner, " + banners[1] + " Trommeln");
        men.forEach(man -> man.courage().devSet(45.0f));
        // er geht im Kreis um den Platz, dann zum Banner
        double[] way = {0.0, 0.0, 0.0, 0.0};          // Weg, größte Zahl der Zuschauer, größter Abstand eines Soldaten vom Platz, Messungen
        boolean[] phase = {false, false};
        helper.onEachTick(() -> {
            if (phase[1]) {
                return;
            }
            double done = Triumph.progress(lord.getUUID());
            if (!phase[0] && done < 0.0) {
                phase[0] = true;
            }
            if (phase[0]) {
                return;
            }
            way[0] += done >= 1000.0 ? 0.0 : 0.2;
            double a = Math.PI / 2.0 - way[0] / 10.0;
            double r = done >= Triumph.NEED ? 6.0 : 10.0;
            Vec3 at = helper.absoluteVec(new Vec3(24.5 + Math.cos(a) * r, y, 24.5 + Math.sin(a) * r));
            lord.snapTo(at.x, at.y, at.z, (float) Math.toDegrees(-a) + 180.0f, 0.0f);
            way[1] = Math.max(way[1], Triumph.watchers(lord.getUUID()));
            if (way[0] > 30.0 && done < Triumph.NEED) {
                for (SoldierEntity man : men) {
                    Triumph.Place place = Triumph.place(man);
                    way[2] += place == null ? 9.0 : Math.hypot(place.at().x - man.getX(), place.at().z - man.getZ());
                    way[3]++;
                }
            }
        });
        ModGameTests.await(helper, () -> phase[0], 1000, () -> "Der Zug kommt nicht an: " + Triumph.progress(lord.getUUID()) + " Blöcke nach " + way[0], () -> {
            helper.assertTrue(way[3] > 100 && way[2] / way[3] < 2.2, "Im Mittel gehen sie " + way[2] / Math.max(1.0, way[3]) + " Blöcke neben ihrem Platz (" + way[3] + " Messungen)");
            helper.assertTrue(way[1] >= 4, "Nur " + way[1] + " Zuschauer");
            helper.assertTrue(Triumph.glows(server, lord.getUUID()) && !Triumph.waits(server, lord.getUUID()), "Nach der Feier strahlt die Siedlung nicht");
            helper.assertTrue(men.stream().allMatch(man -> man.parade() == 0 && man.isAlive()), "Der Zug löst sich nicht auf");
            helper.assertTrue(men.stream().allMatch(man -> man.courage().value() >= man.courage().limit() - 5.0f), "Ohne Mut nach der Feier: " + men.stream().map(man -> man.courage().value() + "").toList());
            helper.assertTrue(Triumph.start(lord) != null, "Zweimal derselbe Triumph");
            // ein Angriff: Der Zug löst sich auf, der Sieg bleibt
            Triumph.victory(server, lord.getUUID(), Realm.DORNFELS.shortName());
            helper.assertTrue(Triumph.start(lord) == null, "Nach dem zweiten Sieg beginnt er nicht");
            Mob zombie = zombie(helper, 40.5, 40.5);
            lord.hurtServer(level, level.damageSources().mobAttack(zombie), 1.0f);
            ModGameTests.await(helper, () -> !Triumph.running(lord.getUUID()), 20, () -> "Trotz Angriff ziehen sie weiter", () -> {
                helper.assertTrue(Triumph.waits(server, lord.getUUID()) && men.stream().allMatch(man -> man.parade() == 0), "Nach dem Angriff ist der Sieg verloren");
                phase[1] = true;
                zombie.discard();
                men.forEach(SoldierEntity::discard);
                Triumph.reset(server);
                TownManager.disband(server, town);
                Fix11WesenGameTests.leave(lord);
                TownGameTests.clearArea(helper);
                helper.succeed();
            });
        });
    }
}
