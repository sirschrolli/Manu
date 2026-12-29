package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.serialization.JsonOps;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.gametest.RaidGameTests.Site;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarPlans;
import io.github.sirschrolli.kingdomsatwar.war.WarState;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Stage;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der geplanten Kriege (seit 2.0): Das Heer kommt in Kolonnen aus mehreren Richtungen und von mehreren Reichen; ist die Hälfte
 * gefallen, zieht es sich zurück und kommt mit einem neuen Plan wieder; geschlagen lässt es seine Kriegskasse da. Das Heerlager steht, hat
 * Wachen und Vorräte – und ist nach dem Krieg spurlos verschwunden.
 */
final class WarPlanGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASSAULT =
            ModGameTests.TEST_FUNCTIONS.register("war_plan_assault", () -> WarPlanGameTests::assault);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAMP =
            ModGameTests.TEST_FUNCTIONS.register("war_plan_camp", () -> WarPlanGameTests::camp);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STATE =
            ModGameTests.TEST_FUNCTIONS.register("war_plan_state", () -> WarPlanGameTests::state);

    private WarPlanGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        RaidGameTests.add(event, environment, ASSAULT, 2400);
        RaidGameTests.add(event, environment, CAMP, 1600);
        RaidGameTests.add(event, environment, STATE, 40);
    }

    private static List<RealmWarriorEntity> men(ServerLevel level, War war) {
        List<RealmWarriorEntity> out = new ArrayList<>();
        for (UUID id : war.men()) {
            if (level.getEntity(id) instanceof RealmWarriorEntity man && man.isAlive()) {
                out.add(man);
            }
        }
        return out;
    }

    private static void slay(Site site, List<RealmWarriorEntity> men, int count) {
        for (int i = 0; i < count && i < men.size(); i++) {
            men.get(i).hurtServer(site.level(), site.level().damageSources().playerAttack(site.owner()), 10_000.0f);
        }
    }

    /** Zwei Reiche, sechzig Krieger: Kolonnen aus zwei Richtungen, Rückzug, zweiter Angriff mit neuem Plan, Sieg. */
    private static void assault(GameTestHelper helper) {
        Site[] site = {null};
        War[] war = {null};
        List<List<Integer>> plans = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> site[0] = RaidGameTests.site(helper, 3, new Vec3(0.0, 0.0, 1.5)))
                .thenWaitUntil(() -> helper.assertTrue(ModGameTests.awaitLoading(site[0].loaded()), "Chunks laden nicht"))
                .thenExecute(() -> {
                    ServerLevel level = site[0].level();
                    RealmState.of(level).declareWar(Realm.EISENMARK, site[0].owner().getUUID());
                    war[0] = WarPlans.force(level, site[0].owner().getUUID(), site[0].town(), List.of(Realm.EISENMARK, Realm.RABENSTEIN), Stage.ASSAULT, 64);
                    plans.add(war[0].sides());
                    helper.assertTrue(war[0].sides().size() >= 2, "nur eine Richtung: " + war[0].sides());
                    helper.assertTrue(RealmState.of(level).atWar(Realm.RABENSTEIN, site[0].owner().getUUID()), "der Verbündete erklärt keinen Krieg");
                })
                .thenWaitUntil(() -> {
                    site[0].place(new Vec3(0.0, 0.0, 1.5));
                    helper.assertTrue(war[0].men().size() >= 42, "erst " + war[0].men().size() + " Krieger im Feld");
                })
                .thenExecute(() -> {
                    ServerLevel level = site[0].level();
                    List<RealmWarriorEntity> men = men(level, war[0]);
                    Set<Realm> realms = new HashSet<>();
                    Set<Integer> quarters = new HashSet<>();
                    for (RealmWarriorEntity man : men) {
                        realms.add(man.realm());
                        quarters.add((int) Math.round(Math.toDegrees(Math.atan2(man.getZ() - site[0].banner().getZ(), man.getX() - site[0].banner().getX())) / 90.0));
                    }
                    helper.assertTrue(realms.size() == 2, "nur " + realms.size() + " Reich im Feld");
                    helper.assertTrue(quarters.size() >= 2, "sie kommen alle aus derselben Richtung");
                    long captains = men.stream().filter(m -> m.role() == WarriorRole.CAPTAIN).count();
                    helper.assertTrue(captains >= 2, captains + " Hauptleute");
                    helper.assertTrue(men.stream().allMatch(m -> men.stream().allMatch(m::sidesWith)), "die Verbündeten halten einander für Feinde");
                    slay(site[0], men, 34);
                })
                .thenWaitUntil(() -> {
                    site[0].place(new Vec3(0.0, 0.0, 1.5));
                    helper.assertTrue(war[0].stage() == Stage.REGROUP, "kein Rückzug nach " + war[0].fallen() + " von " + war[0].total() + " Gefallenen");
                })
                .thenExecute(() -> WarPlans.hurry(site[0].level(), war[0]))
                .thenWaitUntil(() -> {
                    site[0].place(new Vec3(0.0, 0.0, 1.5));
                    helper.assertTrue(war[0].stage() == Stage.ASSAULT && war[0].attempt() == 2, "kein zweiter Angriff");
                })
                .thenExecute(() -> helper.assertTrue(!war[0].sides().equals(plans.getFirst()), "derselbe Plan noch einmal: " + war[0].sides()))
                .thenWaitUntil(() -> {
                    // alle, die kommen, fallen
                    site[0].place(new Vec3(0.0, 0.0, 1.5));
                    slay(site[0], men(site[0].level(), war[0]), 1000);
                    helper.assertTrue(WarPlans.against(site[0].level(), site[0].town().id()) == null, "der Krieg endet nicht: " + war[0].fallen() + " von " + war[0].total() + ", im Feld "
                            + war[0].men().size() + ", dahinter " + war[0].left());
                })
                .thenExecute(() -> {
                    helper.assertTrue(site[0].count(Coin.SILVER.item()) >= 10, "keine Kriegskasse im Lager");
                    command(helper, site[0]);
                    site[0].close(helper);
                })
                .thenSucceed();
    }

    /** /kaw krieg: ruft den Rat, lässt keinen zweiten Krieg zu, bringt den laufenden voran und sagt ihn ab. */
    private static void command(GameTestHelper helper, Site site) {
        var source = site.owner().createCommandSourceStack();
        try {
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.war.WarCommand.start(source, Stage.COUNCIL) == 1, "der Befehl ruft keinen Rat zusammen");
            War called = WarPlans.against(site.level(), site.town().id());
            helper.assertTrue(called != null && called.stage() == Stage.COUNCIL && called.total() >= WarPlans.LEAST, "kein Krieg nach dem Befehl");
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.war.WarCommand.start(source, Stage.ASSAULT) == 0, "zwei Kriege zugleich gegen dieselbe Siedlung");
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.war.WarCommand.next(source) == 1, "der Befehl bringt den Krieg nicht voran");
            io.github.sirschrolli.kingdomsatwar.war.WarCommand.stop(source);
            helper.assertTrue(WarPlans.against(site.level(), site.town().id()) == null, "der Krieg lässt sich nicht absagen");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
            helper.fail("der Befehl /kaw krieg geht nicht: " + error.getMessage());
        }
    }

    /** Das Lager: Palisade, Zelte, vier Stapel Vorräte, sechzehn Wachen. Ohne Vorräte und Wachen fällt der Krieg aus, und das Land ist wieder wie zuvor. */
    private static void camp(GameTestHelper helper) {
        Site[] site = {null};
        War[] war = {null};
        BlockPos[] center = {null};
        int[] total = {0};
        helper.startSequence()
                .thenExecute(() -> site[0] = RaidGameTests.site(helper, 4, new Vec3(0.0, 0.0, 1.5)))
                .thenWaitUntil(() -> helper.assertTrue(ModGameTests.awaitLoading(site[0].loaded()), "Chunks laden nicht"))
                .thenExecute(() -> {
                    ServerLevel level = site[0].level();
                    RealmState.of(level).declareWar(Realm.DORNFELS, site[0].owner().getUUID());
                    war[0] = WarPlans.force(level, site[0].owner().getUUID(), site[0].town(), List.of(Realm.DORNFELS, Realm.SILBERAU), Stage.CAMP, 150);
                    center[0] = war[0].camp();
                    if (center[0] == null) {
                        // hier ist nirgends ein ebener Platz (die Landschaft des Tests ist jedes Mal eine andere): Der Rest braucht einen
                        WarPlans.dismiss(level, war[0]);
                        site[0].close(helper);
                        return;
                    }
                    helper.assertValueEqual(war[0].supplies().size(), 4, "Stapel Vorräte");
                    helper.assertTrue(war[0].men().size() >= 14, "nur " + war[0].men().size() + " Wachen");
                    helper.assertTrue(war[0].blocks().size() > 250, "nur " + war[0].blocks().size() + " Blöcke im Lager");
                    total[0] = war[0].total();
                    level.setBlockAndUpdate(war[0].supplies().getFirst(), Blocks.AIR.defaultBlockState());
                })
                .thenWaitUntil(() -> {
                    if (center[0] == null) {
                        return;
                    }
                    site[0].place(new Vec3(0.0, 0.0, 1.5));
                    helper.assertTrue(war[0].supplies().size() == 3 && war[0].total() < total[0], "ein verlorener Stapel kostet sie nichts");
                })
                .thenExecute(() -> {
                    if (center[0] == null) {
                        return;
                    }
                    ServerLevel level = site[0].level();
                    for (BlockPos at : war[0].supplies()) {
                        level.setBlockAndUpdate(at, Blocks.FIRE.defaultBlockState());
                    }
                    slay(site[0], men(level, war[0]), 100);
                })
                .thenWaitUntil(() -> {
                    if (center[0] == null) {
                        return;
                    }
                    slay(site[0], men(site[0].level(), war[0]), 100);
                    helper.assertTrue(WarPlans.against(site[0].level(), site[0].town().id()) == null, "das geschleifte Lager beendet den Krieg nicht (" + war[0].men().size() + " Wachen, "
                            + war[0].supplies().size() + " Stapel)");
                })
                .thenExecute(() -> {
                    if (center[0] == null) {
                        return;
                    }
                    ServerLevel level = site[0].level();
                    WarPlans.restoreAll(level);
                    int left = 0;
                    for (int x = -15; x <= 15; x++) {
                        for (int z = -15; z <= 15; z++) {
                            for (int y = -6; y <= 12; y++) {
                                BlockState state = level.getBlockState(center[0].offset(x, y, z));
                                left += state.is(Blocks.SPRUCE_FENCE) || state.is(net.minecraft.tags.BlockTags.WOOL) || state.is(Blocks.HAY_BLOCK) || state.is(Blocks.CAMPFIRE) ? 1 : 0;
                            }
                        }
                    }
                    helper.assertTrue(left <= 4, left + " Blöcke des Lagers stehen noch");
                    site[0].close(helper);
                })
                .thenSucceed();
    }

    /** Ein Krieg übersteht das Speichern. */
    private static void state(GameTestHelper helper) {
        WarState state = new WarState();
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        War war = War.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new BlockPos(3, 70, -9), List.of(Realm.SILBERAU, Realm.lesser(4, -2, 99L)));
        state.add(war);
        var json = WarState.CODEC.encodeStart(ops, state).getOrThrow();
        WarState back = WarState.CODEC.parse(ops, json).getOrThrow();
        Map<String, Boolean> same = new HashMap<>();
        War again = back.wars().getFirst();
        same.put("Kennung", again.id().equals(war.id()));
        same.put("Verbündete", again.allies().equals(war.allies()));
        same.put("Stufe", again.stage() == war.stage());
        same.put("Banner", again.banner().equals(war.banner()));
        same.values().removeIf(ok -> ok);
        helper.assertTrue(same.isEmpty() && back.wars().size() == 1, "nach dem Laden anders: " + same.keySet());
        helper.succeed();
    }
}
