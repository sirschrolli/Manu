package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.army.CourtScreen;
import io.github.sirschrolli.kingdomsatwar.client.army.NobleScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.court.CourtierEntity;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.court.Plots;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.network.CourtViewPayload;
import io.github.sirschrolli.kingdomsatwar.network.NobleViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Adelshäuser und Verschwörung im Bild (seit 2.0). */
final class NobleShowcase {
    private NobleShowcase() {}

    private static ServerPlayer lord() {
        return CourtShowcase.LORD[0];
    }

    private static Vec3 hall(double x, double y, double z) {
        return CourtShowcase.hall(x, y, z);
    }

    /** Was ein Adliger im Fenster sagt. */
    private static CourtScreen says(int[] who, String id, String house, List<Component> names, int price, int answer, int coins, int mood, int loyalty) {
        CourtierEntity one = Minecraft.getInstance().level.getEntity(who[0]) instanceof CourtierEntity found ? found : null;
        return new CourtScreen(new CourtViewPayload(id, false, who[0], who[0], one == null ? "?" : CourtShowcase.name(one), "", Nobles.house(house).look(), one != null && one.isFeminine(), names, 168, 2,
                "just", false, 0, answer, true, coins, mood, 0, house, price, loyalty));
    }

    private static Component house(String id) {
        return Nobles.house(id).title();
    }

    static void houses(Deque<Step> steps) {
        int[] y = new int[1];
        int[] who = {0};
        Vec3[] last = {hall(0.0, 1.0, -8.0)};
        CourtShowcase.town(steps, y, true);
        steps.add(HonourShowcase.look(y, 0.5, 5.0, 32.0, 0.5, 5.0, 48.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            Nobles.reset(level.getServer(), lord().getUUID());
            CourtShowcase.sit(level, y[0], "noble:noble_oath@falkenstein");
        }));
        steps.add((minecraft, t) -> t > 400 || Court.first(lord().getUUID()) != null);
        steps.add(Step.once(minecraft -> {
            CourtierEntity first = Court.first(lord().getUUID());
            who[0] = first == null ? 0 : first.getId();
        }));
        steps.add((minecraft, t) -> {
            Vec3 at = CourtShowcase.where(y, who[0], last[0]);
            HonourShowcase.eye(y, hall(-1.7, 2.5, -1.5), hall(0.0, 2.0, -9.0));
            return t > 900 || at.z > 30.0 && at.distanceTo(hall(0.0, 1.0, 0.0)) < 11.0;
        });
        CourtShowcase.film(steps, y, "film_adel_einzug", 140, t -> {
            last[0] = last[0].add(CourtShowcase.where(y, who[0], last[0]).subtract(last[0]).scale(0.09));
            return new Vec3[] {HonourShowcase.mix(hall(-1.7, 2.5, -1.5), hall(-1.9, 2.7, 1.2), t), last[0].add(0.0, 1.2 + 0.9 * t, 0.0)};
        });
        steps.add(CourtShowcase.stage("ASKS", 900));
        steps.add(Step.waitTicks(16));
        CourtShowcase.window(steps, "fenster_adel_eid", () -> says(who, "noble_oath", "falkenstein",
                List.of(house("falkenstein"), Component.literal("4"), Component.translatable("noble.kingdomsatwar.gift.war")), 72, -1, 0, 0, 0));
        steps.add(CourtShowcase.answer(Court.CHOOSE, 0));
        steps.add(Step.waitTicks(10));
        // seine Leute stellen sich neben den Teppich
        steps.add(Step.server(level -> {
            List<SoldierEntity> men = SoldierEntity.soldiersOf(lord(), 96.0);
            KingdomsAtWar.LOGGER.info("[Showcase] Falkenstein bringt {} Leute", men.size());
            for (int i = 0; i < men.size(); i++) {
                SoldierEntity man = men.get(i);
                Vec3 at = hall(i % 2 == 0 ? -1.9 : 1.9, 1.0, 2.2 - (i / 2) * 2.4).add(HonourShowcase.OX, y[0], HonourShowcase.OZ);
                man.getNavigation().stop();
                man.snapTo(at.x, at.y, at.z, i % 2 == 0 ? -90.0f : 90.0f, 0.0f);
                man.setYBodyRot(man.getYRot());
                man.setYHeadRot(man.getYRot());
                man.setNoAi(true);
            }
        }));
        steps.add(Step.waitTicks(24));
        CourtShowcase.film(steps, y, "film_adel_eid", 120, t -> new Vec3[] {HonourShowcase.mix(hall(1.7, 3.3, 6.6), hall(0.9, 2.7, 6.2), t), hall(0.0, 1.5, 4.5)});
        steps.add(Step.screenshot("adel_eid"));
        CourtShowcase.film(steps, y, "film_adel_thron", 90, t -> new Vec3[] {HonourShowcase.mix(hall(1.5, 2.1, -0.4), hall(1.0, 2.3, 1.2), t), hall(0.0, 3.0, 7.0)});
        CourtShowcase.film(steps, y, "film_adel_leute", 100, t -> new Vec3[] {HonourShowcase.mix(hall(0.0, 3.0, -5.6), hall(0.0, 2.7, -3.0), t), hall(0.0, 2.6, 5.0)});
        steps.add(Step.screenshot("adel_leute"));
        // drei Häuser
        CourtShowcase.window(steps, "fenster_adel", () -> new NobleScreen(new NobleViewPayload(List.of(
                new NobleViewPayload.Row("falkenstein", "Adelheid", true, 84, 4, 2, -1),
                new NobleViewPayload.Row("goldbach", "Ottokar", false, 52, 3, 0, 4),
                new NobleViewPayload.Row("nebelhain", "Irmgard", true, 21, 2, 1, -1)), 3, null), false));
        // zwei, die sich nicht leiden können
        steps.add(Step.server(level -> {
            Court.reset(level.getServer(), lord().getUUID());
            Nobles.swear(lord(), "goldbach", null);
            CourtShowcase.sit(level, y[0], "noble:noble_crest@goldbach@falkenstein");
        }));
        steps.add(CourtShowcase.stage("ASKS", 1400));
        steps.add(Step.once(minecraft -> {
            CourtierEntity first = Court.first(lord().getUUID());
            who[0] = first == null ? 0 : first.getId();
        }));
        steps.add(Step.waitTicks(10));
        List<Component> names = List.of(house("goldbach"), house("falkenstein"));
        CourtShowcase.window(steps, "fenster_adel_wappen", () -> says(who, "noble_crest", "goldbach", names, 0, -1, 0, 0, 0));
        CourtShowcase.window(steps, "fenster_adel_wappen_antwort", () -> says(who, "noble_crest", "goldbach", names, 0, 1, 0, 2, 4));
        steps.add(Step.server(level -> {
            lord().level().getEntitiesOfClass(SoldierEntity.class, new AABB(lord().blockPosition()).inflate(96.0)).forEach(Entity::discard);
            Court.reset(level.getServer(), lord().getUUID());
            Nobles.reset(level.getServer(), lord().getUUID());
            ShowcaseGuest.leave(level, lord());
        }));
    }

    private static Vec3 rel(int[] y, Vec3 at) {
        return at.subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ);
    }

    static void treason(Deque<Step> steps) {
        int[] y = new int[1];
        Vec3[] spot = {Vec3.ZERO, Vec3.ZERO};
        List<Entity> found = new java.util.concurrent.CopyOnWriteArrayList<>();
        CourtShowcase.town(steps, y, false);
        steps.add(Step.command("time set 15600"));
        steps.add(Step.server(level -> {
            Nobles.reset(level.getServer(), lord().getUUID());
            level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity.class, new AABB(lord().blockPosition()).inflate(64.0)).forEach(Entity::discard);   // (sie schlafen)
            Nobles.swear(lord(), "nebelhain", null);
            Nobles.swear(lord(), "goldbach", null);
            Nobles.loyalty(level.getServer(), lord().getUUID(), "nebelhain", 20);
            Plots.force(lord());
            for (int tries = 0; tries < 12 && Plots.whisperers(lord().getUUID()).isEmpty(); tries++) {
                Plots.forceWhisper(lord());
            }
            List<CourtierEntity> two = Plots.whisperers(lord().getUUID());
            KingdomsAtWar.LOGGER.info("[Showcase] Es flüstern {}", two.size());
            if (!two.isEmpty()) {
                Vec3 at = two.getFirst().position().add(two.getLast().position()).scale(0.5);
                // eine Laterne, damit man sie sieht, und der Graf schleicht sich an
                level.setBlockAndUpdate(BlockPos.containing(at.add(2.6, 0.0, 0.0)), Blocks.OAK_FENCE.defaultBlockState());
                level.setBlockAndUpdate(BlockPos.containing(at.add(2.6, 1.0, 0.0)), Blocks.LANTERN.defaultBlockState());
                // (quer zu den beiden, damit man sie nebeneinander sieht)
                Vec3 behind = at.add(0.0, 0.0, 6.6);
                if (!level.noCollision(new AABB(behind, behind).inflate(1.2, 0.0, 1.2).expandTowards(0.0, 2.0, 0.0)) || !level.getBlockState(BlockPos.containing(at.add(0.0, 1.0, 3.5))).isAir()) {
                    behind = at.add(0.0, 0.0, -6.6);
                }
                float yaw = (float) Math.toDegrees(Math.atan2(-(at.x - behind.x), at.z - behind.z));
                lord().snapTo(behind.x, at.y, behind.z, yaw, 4.0f);
                lord().setShiftKeyDown(true);
                lord().setPose(Pose.CROUCHING);
                spot[1] = rel(y, behind.add(0.0, at.y - behind.y, 0.0));
                spot[0] = rel(y, at);
            }
        }));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, spot[0].add(4.0, 2.2, 4.0), spot[0].add(0.0, 1.0, 0.0));
            return t > 3;
        });
        CourtShowcase.film(steps, y, "film_verrat_treffen", 120, t -> {
            Vec3 way = spot[0].subtract(spot[1]).normalize();
            Vec3 beside = new Vec3(-way.z, 0.0, way.x);
            Vec3 from = spot[1].add(way.scale(-2.6)).add(beside.scale(1.5)).add(0.0, 2.1, 0.0);
            Vec3 to = spot[1].add(way.scale(0.6)).add(beside.scale(1.9)).add(0.0, 1.8, 0.0);
            return new Vec3[] {HonourShowcase.mix(from, to, t), spot[0].add(0.0, 1.1, 0.0)};
        });
        steps.add(Step.screenshot("verrat_treffen"));
        steps.add(Step.waitTicks(10));
        CourtShowcase.window(steps, "fenster_verrat", () -> new NobleScreen(new NobleViewPayload(List.of(), 2, new NobleViewPayload.Case(List.of(
                new Plots.Suspect("Irmgard", true, "", "nebelhain", 0, 2, 1), new Plots.Suspect("Konrad", false, "cook", "", 0, 0, 1), new Plots.Suspect("Ottokar", false, "", "goldbach", 0, 2, 0)),
                List.of(Component.translatable("plot.kingdomsatwar.hint.hand.0"), Component.translatable("plot.kingdomsatwar.hint.scent.2"), Component.empty()), 2)), true));
        // der Anschlag
        steps.add(Step.server(level -> {
            Plots.reset(lord().getUUID());
            Vec3 at = new Vec3(HonourShowcase.OX + 1.5, y[0], HonourShowcase.OZ + 12.5);
            lord().setShiftKeyDown(false);
            lord().setPose(Pose.STANDING);
            lord().snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
            lord().setHealth(lord().getMaxHealth());
            lord().addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 4000, 4, false, false));
            for (int i = 0; i < 4; i++) {
                SoldierType type = i % 2 == 0 ? SoldierType.KNIGHT : SoldierType.SPEARMAN;
                SoldierEntity man = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.EVENT);
                man.snapTo(at.x + (i % 2 == 0 ? -3.0 : 3.0), at.y, at.z + (i < 2 ? -2.5 : 2.5), 180.0f, 0.0f);
                man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.EVENT, null);
                man.setHealth(man.getMaxHealth());
                level.addFreshEntity(man);
                man.hireBy(lord());
            }
            for (int[] post : new int[][] {{-4, 8}, {6, 10}, {-5, 16}, {6, 17}}) {
                level.setBlockAndUpdate(new BlockPos(HonourShowcase.OX + post[0], y[0], HonourShowcase.OZ + post[1]), Blocks.OAK_FENCE.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(HonourShowcase.OX + post[0], y[0] + 1, HonourShowcase.OZ + post[1]), Blocks.LANTERN.defaultBlockState());
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Anschlag: {}", Plots.forceStrike(lord()));
        }));
        steps.add(Step.server(level -> {
            List<RealmWarriorEntity> men = level.getEntitiesOfClass(RealmWarriorEntity.class, new AABB(lord().blockPosition()).inflate(64.0));
            found.addAll(men);
            KingdomsAtWar.LOGGER.info("[Showcase] {} Attentäter unterwegs", men.size());
        }));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, new Vec3(1.5, 6.5, 24.0), new Vec3(1.5, 1.0, 12.0));
            return t > 500 || found.stream().anyMatch(man -> man.distanceTo(lord()) < 15.0);
        });
        CourtShowcase.film(steps, y, "film_verrat_anschlag", 200, t -> {
            Entity near = found.stream().filter(Entity::isAlive).min(java.util.Comparator.comparingDouble(man -> man.distanceToSqr(lord()))).orElse(lord());
            Vec3 at = rel(y, near.position()).add(rel(y, lord().position())).scale(0.5);
            spot[0] = t < 0.01 ? at : spot[0].add(at.subtract(spot[0]).scale(0.06));
            double a = Math.toRadians(70.0 + 50.0 * t);
            return new Vec3[] {spot[0].add(Math.cos(a) * 9.0, 4.4 - t, Math.sin(a) * 9.0), spot[0].add(0.0, 0.9, 0.0)};
        });
        steps.add(Step.screenshot("verrat_anschlag"));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Alarm: {}, Leben {}", Plots.alarmed(lord().getUUID()), lord().getHealth())));
        steps.add(Step.server(level -> {
            level.getEntitiesOfClass(RealmWarriorEntity.class, new AABB(lord().blockPosition()).inflate(96.0)).forEach(Entity::discard);
            level.getEntitiesOfClass(SoldierEntity.class, new AABB(lord().blockPosition()).inflate(96.0)).forEach(Entity::discard);
            Plots.reset(lord().getUUID());
            Nobles.reset(level.getServer(), lord().getUUID());
            ShowcaseGuest.leave(level, lord());
        }));
    }
}
