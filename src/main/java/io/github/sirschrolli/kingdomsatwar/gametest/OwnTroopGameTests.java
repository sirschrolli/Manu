package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierMoves;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die eigenen Soldaten in 3D (seit 2.0): Jede Art hat ihre Kleidung und ihre Bewegungen, und getroffen wird erst, wenn die Klinge ankommt. */
final class OwnTroopGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WARDROBE = test("soldier_wardrobe", OwnTroopGameTests::wardrobe);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRIKE = test("soldier_strike", OwnTroopGameTests::strike);

    private OwnTroopGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, WARDROBE, "soldier_wardrobe", 40);
        TownGameTests.own(event, STRIKE, "soldier_strike", 400);
    }

    private static JsonObject file(String name) {
        try (InputStream raw = OwnTroopGameTests.class.getResourceAsStream("/assets/kingdomsatwar/troop/" + name + ".json")) {
            return JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    private static SoldierEntity soldier(GameTestHelper helper, SoldierType type, ServerPlayer owner, Vec3 at) {
        ServerLevel level = helper.getLevel();
        SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        soldier.equip();
        Vec3 pos = helper.absoluteVec(at);
        soldier.snapTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
        soldier.setOwner(owner);
        soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
        level.addFreshEntity(soldier);
        return soldier;
    }

    /** Jede Art findet im Kleiderschrank alles, was sie tragen soll; jede Kampfart kennt Hiebe, Gruß und Jubel. */
    private static void wardrobe(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Zeugmeister", helper.absoluteVec(new Vec3(4.5, TownGameTests.ground(helper), 4.5)), 0.0f);
        JsonObject own = file("own");
        JsonObject troops = file("troops");
        Set<String> pieces = new HashSet<>();
        pieces.addAll(own.getAsJsonObject("own").keySet());
        pieces.addAll(troops.getAsJsonObject("gear").keySet());
        pieces.addAll(troops.getAsJsonObject("folk").keySet());
        for (SoldierType type : SoldierType.values()) {
            JsonObject role = own.getAsJsonObject("roles").getAsJsonObject(type.id());
            helper.assertTrue(role != null, "Nichts anzuziehen für " + type.id());
            role.getAsJsonArray("wear").forEach(piece -> helper.assertTrue(pieces.contains(piece.getAsString()), type.id() + " sucht " + piece));
            role.getAsJsonArray("pick").forEach(row -> row.getAsJsonArray().forEach(piece -> helper.assertTrue(piece.getAsString().isEmpty() || pieces.contains(piece.getAsString()),
                    type.id() + " sucht " + piece)));
            SoldierEntity soldier = soldier(helper, type, player, new Vec3(10.5, TownGameTests.ground(helper), 10.5));
            helper.assertTrue(SoldierMoves.standard(soldier), type.id() + " hält nicht die Waffe seiner Art: " + soldier.getMainHandItem());
            RulerTimes.Table table = SoldierMoves.times(soldier);
            helper.assertTrue(table.has("gruesst") && table.has("jubelt") && table.has("faellt"), type.id() + " kann nicht grüßen, jubeln oder fallen (" + SoldierMoves.kind(soldier) + ")");
            if (type != SoldierType.LANCER) {
                helper.assertTrue(role.get("moves").getAsString().equals(SoldierMoves.kind(soldier)) || type == SoldierType.CAPTAIN, type.id() + " kämpft wie " + SoldierMoves.kind(soldier));
            }
            soldier.discard();
        }
        for (String rank : new String[] {"veteran", "elite", "meister", "legende"}) {
            helper.assertTrue(pieces.contains("r_" + rank) && pieces.contains("r_" + rank + "_w") && pieces.contains("r_" + rank + "_arm"), "Kein Rangzeichen für " + rank);
        }
        helper.assertTrue(TroopTimes.kinds().containsAll(Set.of("sword", "great", "halberd", "pike", "bow", "xbow", "heal", "rider")), "Kampfarten fehlen");
        Fix11WesenGameTests.leave(player);
        helper.succeed();
    }

    /** Erst holt er aus, dann trifft er; und mit einer geschenkten Waffe kämpft er, wie es zu ihr passt. */
    private static void strike(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Feldwebel", helper.absoluteVec(new Vec3(4.5, ground, 4.5)), 0.0f);
        SoldierEntity soldier = soldier(helper, SoldierType.SWORDSMAN, player, new Vec3(20.5, ground, 20.5));
        Mob foe = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(new Vec3(22.0, ground, 20.5));
        foe.snapTo(at.x, at.y, at.z, 90.0f, 0.0f);
        foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        foe.setHealth(400.0f);
        foe.setNoAi(true);
        foe.setPersistenceRequired();
        level.addFreshEntity(foe);
        soldier.setTarget(foe);
        long[] began = {0L};
        int[] act = {0};
        // (aus der Mumie von Minecraft macht die Mod beim Erscheinen ihre eigene: Gemeint ist die, auf die er es wirklich abgesehen hat)
        LivingEntity[] marked = {null};
        float[] whole = {0.0f};
        ModGameTests.await(helper, () -> soldier.actNumber() >= 0 && soldier.getTarget() != null, 160, () -> "Er holt nicht aus", () -> {
            began[0] = level.getGameTime();
            act[0] = soldier.actNumber();
            marked[0] = soldier.getTarget();
            whole[0] = marked[0].getHealth();
            helper.assertTrue(whole[0] >= marked[0].getMaxHealth(), "Er trifft, bevor er ausholt");
        });
        ModGameTests.await(helper, () -> marked[0] != null && marked[0].getHealth() < whole[0], 300, () -> "Er trifft nicht: Ziel " + soldier.getTarget() + ", Bewegung " + soldier.actNumber()
                + " zum " + soldier.actSequence() + ". Mal", () -> {
            float windup = SoldierMoves.times(soldier).moves().get(act[0]).at("hit")[0];
            long took = level.getGameTime() - began[0];
            helper.assertTrue(took >= windup - 2.0f, "Getroffen nach " + took + " Ticks, die Klinge kommt erst nach " + windup + " an");
            soldier.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SPEAR));
            helper.assertTrue(SoldierMoves.kind(soldier).equals("pike") && !SoldierMoves.standard(soldier), "Mit dem Speer kämpft er wie mit dem Schwert");
            marked[0].discard();
            soldier.discard();
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }
}
