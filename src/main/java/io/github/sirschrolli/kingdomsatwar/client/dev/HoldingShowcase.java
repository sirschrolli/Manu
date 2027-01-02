package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.LeaguerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.LeaguerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.army.HoldingScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.network.HoldingViewPayload;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import io.github.sirschrolli.kingdomsatwar.war.holding.Holding;
import io.github.sirschrolli.kingdomsatwar.war.holding.HoldingTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.holding.Holdings;
import io.github.sirschrolli.kingdomsatwar.war.holding.InsurgentEntity;
import io.github.sirschrolli.kingdomsatwar.war.holding.StewardKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.Deque;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Eine eroberte Burg im Bild (seit 2.0, Teil 10): der Statthalter neben dem Thron, die Burgmannen auf den Mauern, der Aufstand im Hof – und das Burgfenster in allen Lagen. */
final class HoldingShowcase {
    private HoldingShowcase() {}

    /** Ein Ort in der Burg, von OX/OZ und dem Boden aus gezählt. */
    private static Vec3 rel(int[] y, BlockPos pos) {
        return new Vec3(pos.getX() + 0.5 - OX, pos.getY() - y[0], pos.getZ() + 0.5 - OZ);
    }

    static void govern(Deque<Step> steps) {
        int[] y = new int[1];
        Realm realm = LeaguerShowcase.foe();
        RealmCastlePiece[] piece = {null};
        Holding[] holding = {null};
        LeaguerShowcase.land(steps, y, realm, piece, 3000);
        steps.add(LeaguerShowcase.stand(y, 0.0, 16.0, LeaguerShowcase.CASTLE + 46.0, 0.0, 8.0, LeaguerShowcase.CASTLE));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> {
            ServerPlayer player = LeaguerShowcase.player(level);
            clear(level, piece[0]);
            Holdings.reset(level);
            RealmState.of(level).reset(realm);
            RealmState.of(level).lordFallen(realm);
            RealmWar.conquer(level, player, piece[0]);
            holding[0] = Holdings.of(level, realm);
            HoldingTestAccess.order(level, holding[0], player, Holdings.APPOINT, StewardKind.MERCHANT.ordinal());
            HoldingTestAccess.settle(level, holding[0], piece[0]);
            HoldingTestAccess.coffers(holding[0], 400);
            HoldingTestAccess.order(level, holding[0], player, Holdings.GUARDS, 8);
            KingdomsAtWar.LOGGER.info("[Showcase] Burg: {} Burgmannen, Statthalter {}", HoldingTestAccess.muster(level, holding[0], piece[0]), HoldingTestAccess.steward(level, holding[0]));
        }));
        steps.add(Step.waitTicks(140));
        // im Thronsaal
        steps.add(Step.once(minecraft -> {
            Vec3 throne = rel(y, piece[0].world(piece[0].plan().throne()));
            LeaguerShowcase.eye(y, throne.add(-1.6, 1.5, 6.2), throne.add(1.3, 0.9, 0.6));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_vogt"));
        LeaguerShowcase.film(steps, y, "film_burg_vogt", 120, t -> {
            Vec3 throne = rel(y, piece[0].world(piece[0].plan().throne()));
            Vec3 steward = rel(y, piece[0].world(piece[0].plan().envoy()));
            return new Vec3[] {LeaguerShowcase.mix(throne.add(-2.4, 1.9, 6.4), steward.add(-1.3, 1.6, 2.7), t), LeaguerShowcase.mix(throne.add(0.6, 1.1, 0.0), steward.add(0.0, 1.45, 0.0), t)};
        });
        // ein Burgmann auf der Mauer, das Land dahinter
        Vec3[] guard = {null, null};
        steps.add(Step.server(level -> {
            BlockPos middle = piece[0].center();
            SoldierEntity best = null;
            double score = -1.0e9;
            for (java.util.UUID id : HoldingTestAccess.men(holding[0])) {
                if (level.getEntity(id) instanceof SoldierEntity man) {
                    boolean open = level.canSeeSky(man.blockPosition().above());
                    double value = (open ? 100.0 : 0.0) + man.getY() - y[0] + Math.sqrt(man.blockPosition().distSqr(middle)) * 0.1;
                    KingdomsAtWar.LOGGER.info("[Showcase] Burgmann {} bei {}/{}/{}, Himmel {}", man.getName().getString(), man.getBlockX() - OX, man.getBlockY() - y[0], man.getBlockZ() - OZ, open);
                    if (value > score) {
                        score = value;
                        best = man;
                    }
                }
            }
            if (best != null) {
                Vec3 at = new Vec3(best.getX() - OX, best.getY() - y[0], best.getZ() - OZ);
                Vec3 in = new Vec3(middle.getX() - OX - at.x, 0.0, middle.getZ() - OZ - at.z).normalize();
                guard[0] = at;
                guard[1] = in;
                float out = (float) Math.toDegrees(Math.atan2(-in.z, -in.x)) - 90.0f;
                best.setMode(SoldierEntity.MODE_HOLD, best.blockPosition());
                best.snapTo(best.getX(), best.getY(), best.getZ(), out + 150.0f, 0.0f);
                best.setYBodyRot(out + 150.0f);
                best.setYHeadRot(out + 150.0f);
            }
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.once(minecraft -> LeaguerShowcase.eye(y, guard[0].add(guard[1].scale(3.4)).add(0.0, 2.3, 0.0), guard[0].add(0.0, 1.3, 0.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("burg_wachen"));
        LeaguerShowcase.film(steps, y, "film_burg_wache", 90, t -> {
            Vec3 side = new Vec3(-guard[1].z, 0.0, guard[1].x);
            return new Vec3[] {guard[0].add(guard[1].scale(3.6)).add(side.scale(1.2 - 2.0 * t)).add(0.0, 2.6 - 0.5 * t, 0.0), guard[0].add(0.0, 1.3, 0.0)};
        });
        // der Aufstand am Abend
        steps.add(Step.command("time set 12700"));
        steps.add(Step.server(level -> {
            HoldingTestAccess.mood(holding[0], 12);
            HoldingTestAccess.rise(level, holding[0], false);
            HoldingTestAccess.place(level, holding[0], piece[0]);
            KingdomsAtWar.LOGGER.info("[Showcase] Aufstand: {} Leute", HoldingTestAccess.rebels(holding[0]).size());
        }));
        steps.add(Step.once(minecraft -> yard(y, piece[0], 0.0)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_aufstand"));
        LeaguerShowcase.film(steps, y, "film_burg_aufstand", 220, t -> yardPath(y, piece[0], t));
        steps.add(Step.screenshot("burg_aufstand_2"));
        // zwei geben auf, einer wird noch geholt
        InsurgentEntity[] last = {null, null};
        steps.add(Step.server(level -> {
            BlockPos at = piece[0].center().offset(1, 1, 6);
            for (int i = 0; i < 2; i++) {
                last[i] = HoldingTestAccess.peasant(level, holding[0], level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(-2 * i, 0, i)));
                if (last[i] != null) {
                    last[i].snapTo(last[i].getX(), last[i].getY(), last[i].getZ(), 0.0f, 0.0f);
                    last[i].setYBodyRot(0.0f);
                    last[i].setYHeadRot(0.0f);
                }
            }
        }));
        LeaguerShowcase.film(steps, y, "film_burg_aufgeben", 150, t -> {
            if (t > 0.16 && last[0] != null) {
                give(last, 0);
            }
            if (t > 0.3 && last[1] != null) {
                give(last, 1);
            }
            Vec3 middle = rel(y, piece[0].center()).multiply(1.0, 0.0, 1.0);
            return new Vec3[] {LeaguerShowcase.mix(middle.add(-2.6, 2.2, 11.2), middle.add(1.6, 1.9, 10.8), t), middle.add(0.0, 1.0, 6.2)};
        });
        steps.add(Step.screenshot("burg_aufgeben"));
        steps.add(Step.once(minecraft -> {
            Vec3 throne = rel(y, piece[0].world(piece[0].plan().throne()));
            LeaguerShowcase.eye(y, throne.add(-2.2, 1.7, 6.6), throne.add(0.9, 0.7, 0.4));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("burg_aufstand_thron"));
        // die Fenster
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.waitTicks(20));
        steps.add(DiplomacyShowcase.quiet());
        HoldingViewPayload[] view = {null};
        window(steps, view, "burgfenster_aufstand", level -> HoldingTestAccess.view(level, holding[0], LeaguerShowcase.player(level)));
        window(steps, view, "burgfenster_verwalten", level -> {
            ServerPlayer player = LeaguerShowcase.player(level);
            HoldingTestAccess.coffers(holding[0], 400);
            HoldingTestAccess.order(level, holding[0], player, Holdings.YIELD, 0);
            HoldingTestAccess.order(level, holding[0], player, Holdings.APPOINT, StewardKind.KNIGHT.ordinal());
            HoldingTestAccess.order(level, holding[0], player, Holdings.TAX, ReignState.Tax.FAIR.ordinal());
            HoldingTestAccess.days(level, holding[0], 2);
            HoldingTestAccess.order(level, holding[0], player, Holdings.FEAST, 0);
            return HoldingTestAccess.view(level, holding[0], player);
        });
        window(steps, view, "burgfenster_bewerber", level -> {
            ServerPlayer player = LeaguerShowcase.player(level);
            HoldingTestAccess.order(level, holding[0], player, Holdings.DISMISS, 0);
            return HoldingTestAccess.view(level, holding[0], player);
        });
        window(steps, view, "burgfenster_bewerber_5", level -> {
            RealmState.of(level).throne(realm).fate = RealmState.Fate.PARDONED;
            return HoldingTestAccess.view(level, holding[0], LeaguerShowcase.player(level));
        });
        window(steps, view, "burgfenster_verrat", level -> {
            ServerPlayer player = LeaguerShowcase.player(level);
            HoldingTestAccess.order(level, holding[0], player, Holdings.APPOINT, StewardKind.LORD.ordinal());
            HoldingTestAccess.rise(level, holding[0], true);
            return HoldingTestAccess.view(level, holding[0], player);
        });
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(Holdings::reset));
    }

    /** Leert die Burg: Die alte Besatzung ist geschlagen. */
    private static void clear(ServerLevel level, RealmCastlePiece piece) {
        for (Entity entity : level.getEntitiesOfClass(Entity.class, AABB.of(piece.getBoundingBox()).inflate(24.0), e -> e instanceof RealmWarriorEntity || e instanceof RealmEnvoyEntity || e instanceof InsurgentEntity
                || e instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity)) {
            entity.discard();
        }
    }

    private static Vec3[] yardPath(int[] y, RealmCastlePiece piece, double t) {
        Vec3 middle = rel(y, piece.center()).multiply(1.0, 0.0, 1.0);
        return new Vec3[] {LeaguerShowcase.mix(middle.add(-4.6, 4.8, 11.0), middle.add(4.4, 3.4, 10.4), t), middle.add(0.0, 1.0, 1.0)};
    }

    private static void give(InsurgentEntity[] all, int i) {
        InsurgentEntity one = all[i];
        all[i] = null;
        net.minecraft.client.Minecraft.getInstance().getSingleplayerServer().execute(() -> HoldingTestAccess.surrender(one));
    }

    private static void yard(int[] y, RealmCastlePiece piece, double t) {
        Vec3[] now = yardPath(y, piece, t);
        LeaguerShowcase.eye(y, now[0], now[1]);
    }

    private static void window(Deque<Step> steps, HoldingViewPayload[] view, String name, Function<ServerLevel, HoldingViewPayload> make) {
        steps.add(Step.server(level -> view[0] = make.apply(level)));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screen(minecraft -> new HoldingScreen(view[0])));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot(name));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }
}
