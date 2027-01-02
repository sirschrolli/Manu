package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.RogueMoves;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Räuber und Piraten in 3D (seit 2.0): Jeder findet seine Kleider, jeder Hauptmann hat sein Bild auf dem Steckbrief, und was man kommen sieht, trifft erst, wenn es da ist. */
final class RogueGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WARDROBE = test("rogue_wardrobe", RogueGameTests::wardrobe);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRIKE = test("rogue_strike", RogueGameTests::strike);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> THROW = test("rogue_throw", RogueGameTests::throwing);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> YIELD = test("rogue_yield", RogueGameTests::yielding);

    private RogueGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, WARDROBE, "rogue_wardrobe", 40);
        TownGameTests.own(event, STRIKE, "rogue_strike", 500);
        TownGameTests.own(event, THROW, "rogue_throw", 900);
        TownGameTests.own(event, YIELD, "rogue_yield", 200);
    }

    private static JsonObject file(String name) {
        try (InputStream raw = RogueGameTests.class.getResourceAsStream("/assets/kingdomsatwar/troop/" + name + ".json")) {
            return JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    private static BanditEntity rogue(GameTestHelper helper, EntityType<? extends BanditEntity> type, Vec3 at) {
        ServerLevel level = helper.getLevel();
        BanditEntity rogue = type.create(level, EntitySpawnReason.COMMAND);
        Vec3 pos = helper.absoluteVec(at);
        rogue.snapTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
        rogue.finalizeSpawn(level, level.getCurrentDifficultyAt(rogue.blockPosition()), EntitySpawnReason.COMMAND, null);
        rogue.setPersistenceRequired();
        level.addFreshEntity(rogue);
        return rogue;
    }

    private static void wears(GameTestHelper helper, Set<String> pieces, String who, JsonArray row) {
        row.forEach(group -> {
            for (String piece : group.getAsString().split("\\+")) {
                helper.assertTrue(piece.isEmpty() || pieces.contains(piece), who + " sucht " + piece);
            }
        });
    }

    /** Alles, was einer tragen soll, gibt es; jeder hat Farben, jeder Hauptmann ein eigenes Aussehen und ein Bild; ihre Bewegungen sind vollständig. */
    private static void wardrobe(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        JsonObject rogue = file("rogue");
        JsonObject troops = file("troops");
        Set<String> pieces = new HashSet<>(rogue.getAsJsonObject("rogue").keySet());
        pieces.addAll(troops.getAsJsonObject("gear").keySet());
        pieces.addAll(troops.getAsJsonObject("folk").keySet());
        JsonObject palettes = rogue.getAsJsonObject("palettes");
        for (String role : List.of("bandit", "bandit_archer", "pirate", "pirate_captain")) {
            JsonObject outfit = rogue.getAsJsonObject("roles").getAsJsonObject(role);
            helper.assertTrue(outfit != null, "Nichts anzuziehen für " + role);
            wears(helper, pieces, role, outfit.getAsJsonArray("wear"));
            outfit.getAsJsonArray("pick").forEach(row -> wears(helper, pieces, role, row.getAsJsonArray()));
        }
        for (String palette : List.of("bandit0", "bandit1", "bandit2", "pirate0", "pirate1", "pirate2", "corsair")) {
            helper.assertTrue(palettes.has(palette), "Keine Farben für " + palette);
        }
        helper.assertTrue(pieces.containsAll(Set.of("i_irons", "k_loot", "wp_seax")), "Eisen, Beutesack oder Hauer fehlen");
        JsonArray captains = rogue.getAsJsonArray("captains");
        helper.assertTrue(captains.size() == BanditCaptain.FACES, captains.size() + " Hauptleute statt " + BanditCaptain.FACES);
        for (int i = 0; i < captains.size(); i++) {
            JsonObject captain = captains.get(i).getAsJsonObject();
            wears(helper, pieces, "Hauptmann " + i, captain.getAsJsonArray("wear"));
            wears(helper, pieces, "Hauptmann " + i, captain.getAsJsonArray("scars"));
            helper.assertTrue(pieces.contains("face_" + captain.get("face").getAsString()) && pieces.contains("hair_" + captain.get("hair").getAsString())
                    && pieces.contains("beard_" + captain.get("beard").getAsString()) && palettes.has(captain.get("palette").getAsString()), "Hauptmann " + i + " hat kein Gesicht");
            helper.assertTrue(RogueGameTests.class.getResource("/assets/kingdomsatwar/textures/gui/wanted/captain_" + i + ".png") != null, "Kein Bild für den Steckbrief von Hauptmann " + i);
        }
        for (String kind : List.of("raub", "bow")) {
            RulerTimes.Table table = TroopTimes.of(kind);
            for (String clip : List.of("ergibt", "ergeben", "gebunden", "gefesselt", "gefesselt_geht", "sitzt", "faellt", "jubelt")) {
                helper.assertTrue(table.has(clip), "Bewegung fehlt: " + kind + "/" + clip);
            }
        }
        for (String strike : List.of("hieb", "hackt", "stich", "kopfstoss")) {
            helper.assertTrue(TroopTimes.of("raub").get(strike).at("hit").length == 1, strike + " trifft nicht genau einmal");
        }
        helper.assertTrue(TroopTimes.of("raub").get("wurf").at("throw").length == 1, "Beim Wurf fliegt kein Messer");
        for (EntityType<? extends BanditEntity> type : List.of(ModEntities.BANDIT.get(), ModEntities.BANDIT_ARCHER.get(), ModEntities.PIRATE.get(), ModEntities.PIRATE_CAPTAIN.get(), Bounty.BANDIT_CAPTAIN.get())) {
            BanditEntity one = rogue(helper, type, new Vec3(10.5, TownGameTests.ground(helper), 10.5));
            String weapon = RogueMoves.weapon(one);
            helper.assertTrue(weapon == null || weapon.equals("wp_seax"), type + " hält etwas Fremdes: " + one.getMainHandItem());
            one.discard();
        }
        helper.succeed();
    }

    /** Ein Soldat in Reichweite (er wehrt sich nicht): erst holt der Bandit aus, dann trifft er. */
    private static void strike(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);
        int ground = TownGameTests.ground(helper);
        SoldierEntity victim = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(new Vec3(22.0, ground, 20.5));
        victim.snapTo(at.x, at.y, at.z, 90.0f, 0.0f);
        victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        victim.setHealth(400.0f);
        victim.setNoAi(true);
        victim.setPersistenceRequired();
        level.addFreshEntity(victim);
        BanditEntity bandit = rogue(helper, ModEntities.BANDIT.get(), new Vec3(20.5, ground, 20.5));
        bandit.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        bandit.setTarget(victim);
        long[] began = {0L};
        int[] act = {-1};
        ModGameTests.await(helper, () -> bandit.actNumber() >= 0, 200, () -> "Er holt nicht aus (Ziel " + bandit.getTarget() + ")", () -> {
            began[0] = level.getGameTime();
            act[0] = bandit.actNumber();
            helper.assertTrue(victim.getHealth() >= 400.0f, "Er trifft, bevor er ausholt");
        });
        ModGameTests.await(helper, () -> victim.getHealth() < 400.0f, 380, () -> "Er trifft nicht (Ziel " + bandit.getTarget() + ", " + bandit.actSequence() + " Hiebe, " + victim.getHealth() + " Leben)", () -> {
            float windup = TroopTimes.of("raub").moves().get(act[0]).at("hit")[0];
            long took = level.getGameTime() - began[0];
            helper.assertTrue(took >= windup - 2.0f, "Getroffen nach " + took + " Ticks, die Axt kommt erst nach " + windup + " an");
            bandit.discard();
            victim.discard();
            helper.succeed();
        });
    }

    /** Das Messer fliegt erst, wenn seine Hand nach vorn schnellt. */
    private static void throwing(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);
        int ground = TownGameTests.ground(helper);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Kaufmann", helper.absoluteVec(new Vec3(30.5, ground, 20.5)), 90.0f);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        player.setHealth(400.0f);
        BanditEntity bandit = rogue(helper, ModEntities.BANDIT.get(), new Vec3(20.5, ground, 20.5));
        Vec3 home = bandit.position();
        int number = TroopTimes.of("raub").number("wurf");
        long[] began = {0L};
        helper.onEachTick(() -> {
            if (bandit.isAlive()) {
                // (er bleibt auf Abstand: Sonst läuft er hin und schlägt zu)
                bandit.setPos(home.x, bandit.getY(), home.z);
                if (bandit.getTarget() != player) {
                    bandit.setTarget(player);
                }
            }
        });
        ModGameTests.await(helper, () -> bandit.actNumber() == number, 800, () -> "Er wirft nicht", () -> began[0] = level.getGameTime());
        ModGameTests.await(helper, () -> !level.getEntitiesOfClass(ThrownWeaponEntity.class, bandit.getBoundingBox().inflate(14.0), knife -> knife.getOwner() == bandit).isEmpty(), 840,
                () -> "Es fliegt kein Messer", () -> {
                    long took = level.getGameTime() - began[0];
                    float windup = TroopTimes.of("raub").get("wurf").at("throw")[0];
                    helper.assertTrue(began[0] > 0L && took >= windup - 2.0f, "Das Messer fliegt nach " + took + " Ticks, seine Hand erst nach " + windup);
                    bandit.discard();
                    Fix11WesenGameTests.leave(player);
                    helper.succeed();
                });
    }

    /** Wer sich ergibt, kniet nieder; wer gefesselt wird, steht auf; und im Gefecht gefallen bleibt er erst liegen. */
    private static void yielding(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Büttel", helper.absoluteVec(new Vec3(22.5, ground, 20.5)), 90.0f);
        BanditEntity bandit = rogue(helper, ModEntities.BANDIT_ARCHER.get(), new Vec3(20.5, ground, 20.5));
        RulerTimes.Table table = TroopTimes.of("bow");
        bandit.surrender(level, player);
        helper.assertTrue(bandit.actNumber() == table.number("ergibt") && bandit.getMainHandItem().isEmpty(), "Er kniet nicht nieder");
        bandit.bind(level, player);
        helper.assertTrue(bandit.actNumber() == table.number("gebunden") && bandit.captive() == BanditEntity.BOUND, "Gefesselt steht er nicht auf");
        helper.assertTrue("".equals(RogueMoves.weapon(bandit)), "Der Gefangene hat noch eine Waffe");
        bandit.discard();
        BanditEntity other = rogue(helper, ModEntities.PIRATE.get(), new Vec3(24.5, ground, 24.5));
        other.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
        helper.assertTrue(other.isDeadOrDying(), "Er lebt noch");
        helper.runAfterDelay(26, () -> helper.assertTrue(!other.isRemoved(), "Er verschwindet, bevor er gefallen ist"));
        ModGameTests.await(helper, other::isRemoved, 120, () -> "Er bleibt für immer liegen", () -> {
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }
}
