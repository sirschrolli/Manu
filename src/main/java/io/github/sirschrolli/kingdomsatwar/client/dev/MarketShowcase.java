package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairProp;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairPropEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.KeeperEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Market;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Markets;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Der Jahrmarkt im Bild (seit 2.0): die Buden und ihre Händler, die Wahrsagerin, das Puppentheater, Gaukler und Spielleute. */
final class MarketShowcase {
    private static final Market[] MARKET = {null};
    private static final ServerPlayer[] GUEST = {null, null};
    private static final Vec3[] SPOT = new Vec3[FairProp.values().length];
    private static final int[] TURN = new int[FairProp.values().length];

    private MarketShowcase() {}

    private static Vec3 rel(int[] y, Vec3 at) {
        return at.subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ);
    }

    /** Eine Stelle bei einer Bude: so weit zur Seite, so hoch und so weit davor. */
    private static Vec3 near(FairProp kind, double side, double up, double front) {
        Vec3 ahead = Revel.ahead(TURN[kind.ordinal()]);
        Vec3 spot = SPOT[kind.ordinal()] == null ? Vec3.ZERO : SPOT[kind.ordinal()];
        return spot.add(ahead.scale(front)).add(-ahead.z * side, up, ahead.x * side);
    }

    private static void server(java.util.function.Consumer<ServerLevel> run) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> run.accept(server.overworld()));
    }

    private static void put(ServerPlayer guest, int[] y, Vec3 at, Vec3 look) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(look.x - at.x), look.z - at.z));
        guest.snapTo(HonourShowcase.OX + at.x, y[0] + at.y, HonourShowcase.OZ + at.z, yaw, 4.0f);
        guest.setYHeadRot(yaw);
        guest.setYBodyRot(yaw);
    }

    /** Die Siedlung am Markttag: Die Buden bauen sich von selbst auf. */
    private static void square(Deque<Step> steps, int[] y, int time) {
        CourtShowcase.town(steps, y, false);
        steps.add(Step.command("time set " + time));
        steps.add(Step.server(level -> {
            Markets.force(level, true);
            GUEST[0] = CourtShowcase.LORD[0];
            GUEST[1] = ShowcaseGuest.join(level, "Queeni1i", new Vec3(HonourShowcase.OX - 2.0, y[0], HonourShowcase.OZ + 7.5), 180.0f, ItemStack.EMPTY, GameType.SURVIVAL,
                    guest -> guest.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Fairground.FLOWER_WREATH.get())));
        }));
        boolean[] there = {false};
        steps.add((minecraft, t) -> {
            if (t % 10 == 5) {
                server(level -> {
                    Market market = Markets.at(level, new Vec3(HonourShowcase.OX, y[0], HonourShowcase.OZ));
                    if (market != null && !Markets.stalls(market).isEmpty() && !there[0]) {
                        MARKET[0] = market;
                        for (FairProp kind : FairProp.STALLS) {
                            FairPropEntity prop = Markets.prop(market, kind);
                            if (prop != null) {
                                SPOT[kind.ordinal()] = rel(y, prop.position());
                                TURN[kind.ordinal()] = prop.turn();
                            }
                        }
                        KingdomsAtWar.LOGGER.info("[Showcase] Buden {}, {} Gaukler, {} Besucher", Markets.stalls(market), Markets.artists(market).size(), Markets.visitors(market).size());
                        there[0] = true;
                    }
                });
            }
            return there[0] || t > 600;
        });
        steps.add(Step.waitTicks(60));
    }

    /** Für die Kamera: Niemand steht ihr im Weg. */
    private static void clear(ServerLevel level, int[] y) {
        double far = 34.0;
        for (RevellerEntity who : Markets.visitors(MARKET[0])) {
            who.teleportTo(HonourShowcase.OX + far, y[0], HonourShowcase.OZ + far);
            far += 1.4;
        }
        level.getEntitiesOfClass(CitizenEntity.class, new AABB(GUEST[0].blockPosition()).inflate(40.0)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    private static void end(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            Markets.force(level, false);
            ShowcaseGuest.leave(level, GUEST[1]);
            ShowcaseGuest.leave(level, GUEST[0]);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Nach dem Markt noch da: {} Leute, {} Händler, {} Buden", level.getEntities(Fairground.REVELLER.get(), who -> true).size(),
                level.getEntities(Fairground.KEEPER.get(), who -> true).size(), level.getEntities(Fairground.PROP.get(), who -> true).size())));
    }

    static void stalls(Deque<Step> steps) {
        int[] y = new int[1];
        square(steps, y, 5000);
        CourtShowcase.film(steps, y, "film_markt_platz", 150, t -> new Vec3[] {HonourShowcase.mix(new Vec3(25.0, 15.0, 31.0), new Vec3(13.0, 8.0, 20.0), t), new Vec3(0.0, 1.0, 0.0)});
        steps.add(Step.screenshot("markt_platz"));
        // an den Buden entlang: erst die ganze Bude, dann näher an die Theke
        for (FairProp kind : FairProp.STALLS) {
            steps.add(Step.server(level -> {
                clear(level, y);
                put(GUEST[0], y, near(kind, kind == FairProp.STAGE ? 2.6 : 1.9, 0.0, kind == FairProp.STAGE ? 3.0 : 2.0), near(kind, 0.0, 0.0, 0.0));
            }));
            steps.add((minecraft, t) -> {
                HonourShowcase.eye(y, near(kind, -2.1, 2.3, 5.4), near(kind, 0.0, 1.5, 0.0));
                return t > 12;
            });
            CourtShowcase.film(steps, y, "film_markt_" + kind.id(), 56, t -> new Vec3[] {HonourShowcase.mix(near(kind, -2.1, 2.3, 5.4), near(kind, -0.6, 1.95, 3.7), t), near(kind, 0.0, 1.5, 0.0)});
            steps.add(Step.screenshot("markt_" + kind.id()));
        }
        // ein Hund wird gekauft
        steps.add(Step.server(level -> {
            clear(level, y);
            put(GUEST[0], y, new Vec3(18.0, 0.0, 18.0), Vec3.ZERO);
            put(GUEST[1], y, near(FairProp.ANIMALS, 0.9, 0.0, 2.3), near(FairProp.ANIMALS, 0.0, 0.0, 0.0));
        }));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, near(FairProp.ANIMALS, -2.8, 2.0, 4.6), near(FairProp.ANIMALS, 0.3, 0.9, 1.6));
            return t > 12;
        });
        HonourShowcase.film(steps, y, "film_markt_hund", 110, f -> {
            if (f == 14) {
                server(level -> {
                    KeeperEntity dealer = Markets.keeper(MARKET[0], FairProp.ANIMALS);
                    Coins.give(GUEST[1], 400);
                    List<Trading.Offer> offers = Trading.offers(GUEST[1], dealer);
                    for (int i = 0; i < offers.size(); i++) {
                        if (offers.get(i).special().equals("pet:dog")) {
                            KingdomsAtWar.LOGGER.info("[Showcase] Hund: {}", Trading.trade(GUEST[1], dealer.getId(), i));
                        }
                    }
                });
            }
        }, t -> new Vec3[] {HonourShowcase.mix(near(FairProp.ANIMALS, -2.8, 2.0, 4.6), near(FairProp.ANIMALS, -2.0, 1.5, 4.0), t), near(FairProp.ANIMALS, 0.3, 0.9, 1.6)});
        steps.add(Step.screenshot("markt_hund"));
        for (FairProp kind : new FairProp[] {FairProp.SWEETS, FairProp.ARMS, FairProp.ANIMALS, FairProp.MAPS}) {
            window(steps, y, kind, "fenster_markt_" + kind.id(), -1);
        }
        window(steps, y, FairProp.FORTUNE, "fenster_markt_orakel", -1);
        window(steps, y, FairProp.FORTUNE, "fenster_markt_zukunft", 2);
        end(steps);
    }

    /** Der eigene Spieler klickt die Bude wirklich an; {@code answer}: und fragt dann etwas. */
    private static void window(Deque<Step> steps, int[] y, FairProp kind, String name, int answer) {
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer self = HonourShowcase.player(level);
            Vec3 at = near(kind, 0.0, 0.05, 2.3).add(HonourShowcase.OX, y[0], HonourShowcase.OZ);
            Vec3 look = near(kind, 0.0, 0.0, 0.0).add(HonourShowcase.OX, y[0], HonourShowcase.OZ).subtract(at);
            self.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), (float) Math.toDegrees(Math.atan2(-look.x, look.z)), 4.0f, true);
            if (Coins.total(self) < 300) {
                Coins.give(self, 900);
            }
        }));
        steps.add(Step.waitTicks(14));
        steps.add(Step.server(level -> Markets.click(HonourShowcase.player(level), Markets.prop(MARKET[0], kind))));
        steps.add(Step.waitTicks(answer < 0 ? 90 : 20));
        if (answer >= 0) {
            steps.add(Step.server(level -> Markets.keeper(MARKET[0], kind).answered(HonourShowcase.player(level), answer)));
            steps.add(Step.waitTicks(100));
        }
        steps.add(Step.screenshot(name));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(4));
    }

    private static RevellerEntity artist(String trade) {
        return Markets.artists(MARKET[0]).stream().filter(who -> who.trade().equals(trade)).findFirst().orElse(null);
    }

    /**
     * Von wo man einen Gaukler am besten sieht: am liebsten von vorn, aber so, dass keine Bude dazwischensteht.
     *
     * @param at   wo er steht, {@code front}: wohin er schaut
     * @param away so weit weg, {@code up}: so hoch
     */
    private static Vec3 view(Vec3 at, Vec3 front, double away, double up) {
        Vec3 best = at.add(front.scale(away)).add(0.0, up, 0.0);
        double most = -1.0;
        for (int i = 0; i < 16; i++) {
            double turn = (i % 2 == 0 ? 1 : -1) * Math.toRadians(11.0) * ((i + 1) / 2);
            Vec3 dir = new Vec3(front.x * Math.cos(turn) - front.z * Math.sin(turn), 0.0, front.x * Math.sin(turn) + front.z * Math.cos(turn));
            double free = 9.0;
            for (double d = 1.2; d <= away + 0.8; d += 0.4) {
                Vec3 p = at.add(dir.scale(d));
                for (Vec3 stall : SPOT) {
                    if (stall != null) {
                        free = Math.min(free, stall.subtract(p).horizontalDistance());
                    }
                }
            }
            double score = Math.min(free, 2.2) - Math.abs(turn) * 0.35;
            if (score > most) {
                most = score;
                best = at.add(dir.scale(away)).add(0.0, up, 0.0);
            }
        }
        return best;
    }

    /** Das Zelt der Wahrsagerin, von vorn hinein, und dann setzt sich jemand davor. */
    static void tent(Deque<Step> steps) {
        int[] y = new int[1];
        square(steps, y, 5000);
        steps.add(Step.server(level -> {
            clear(level, y);
            put(GUEST[0], y, new Vec3(18.0, 0.0, 18.0), Vec3.ZERO);
            put(GUEST[1], y, near(FairProp.FORTUNE, 0.95, 0.0, 1.9), near(FairProp.FORTUNE, 0.0, 0.0, 0.0));
        }));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, near(FairProp.FORTUNE, -0.9, 2.0, 4.6), near(FairProp.FORTUNE, 0.0, 1.35, 0.0));
            return t > 14;
        });
        CourtShowcase.film(steps, y, "film_markt_zelt", 90, t -> new Vec3[] {HonourShowcase.mix(near(FairProp.FORTUNE, -0.9, 2.0, 4.6), near(FairProp.FORTUNE, -0.1, 1.55, 2.3), t),
                HonourShowcase.mix(near(FairProp.FORTUNE, 0.0, 1.35, 0.0), near(FairProp.FORTUNE, 0.0, 1.3, -0.4), t)});
        steps.add(Step.screenshot("markt_zelt"));
        end(steps);
    }

    /** Ein Stück aus dem Puppenspiel. */
    private static void puppets(Deque<Step> steps, int[] y, String name, int from, int ticks, double side, double close) {
        steps.add(Step.server(level -> Markets.play(level, MARKET[0], from - 14)));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, near(FairProp.STAGE, side, 2.25, 4.6), near(FairProp.STAGE, 0.0, 1.85, 0.0));
            return t > 12;
        });
        CourtShowcase.film(steps, y, name, ticks, t -> new Vec3[] {HonourShowcase.mix(near(FairProp.STAGE, side, 2.25, 4.6), near(FairProp.STAGE, side * 0.2, 2.05, close), t), near(FairProp.STAGE, 0.0, 1.85, 0.0)});
        steps.add(Step.screenshot(name.replace("film_", "")));
    }

    static void artists(Deque<Step> steps) {
        int[] y = new int[1];
        square(steps, y, 5000);
        steps.add(Step.server(level -> {
            clear(level, y);
            put(GUEST[0], y, new Vec3(18.0, 0.0, 18.0), Vec3.ZERO);
        }));
        puppets(steps, y, "film_markt_puppen", 140, 200, 1.8, 3.1);
        puppets(steps, y, "film_markt_puppen2", 340, 140, -1.2, 2.5);
        puppets(steps, y, "film_markt_puppen3", 560, 200, 1.5, 3.4);
        // der Stelzenläufer: Die Kamera geht vor ihm her
        Vec3[] now = {Vec3.ZERO, new Vec3(0.0, 0.0, 1.0)};
        java.util.function.DoubleFunction<Vec3[]> follow = t -> {
            RevellerEntity who = artist("stilt_walker");
            if (who != null) {
                Vec3 at = rel(y, who.position());
                Vec3 ahead = Vec3.directionFromRotation(0.0f, who.yBodyRot);
                now[0] = now[0].equals(Vec3.ZERO) ? at : now[0].lerp(at, 0.25);
                now[1] = now[1].lerp(ahead, 0.05).normalize();
            }
            // (hoch genug, um über die Dächer der Buden zu sehen)
            return new Vec3[] {now[0].add(now[1].scale(4.6)).add(-now[1].z * 1.9, 4.3, now[1].x * 1.9), now[0].add(0.0, 1.9, 0.0)};
        };
        steps.add((minecraft, t) -> {
            Vec3[] eye = follow.apply(0.0);
            HonourShowcase.eye(y, eye[0], eye[1]);
            return t > 30;
        });
        CourtShowcase.film(steps, y, "film_markt_stelzen", 150, follow);
        steps.add(Step.screenshot("markt_stelzen"));
        // wer eine Münze bekommt, zeigt etwas Besonderes: der Akrobat und der Feuerspeier
        for (String trade : new String[] {"acrobat", "fire_eater", "minstrel"}) {
            Vec3[] at = {Vec3.ZERO, new Vec3(0.0, 0.0, 1.0)};
            steps.add(Step.server(level -> {
                RevellerEntity who = artist(trade);
                if (who != null) {
                    at[0] = rel(y, who.position());
                    at[1] = Vec3.directionFromRotation(0.0f, who.getYRot());
                    if (trade.equals("acrobat")) {
                        at[0] = at[0].add(-at[1].z * 2.5, 0.0, at[1].x * 2.5);
                    } else if (trade.equals("minstrel")) {
                        at[0] = at[0].add(-at[1].z * 0.65, 0.0, at[1].x * 0.65);
                    }
                    Coins.give(GUEST[1], 20);
                    put(GUEST[1], y, view(at[0], at[1], 5.6, 0.0), at[0]);                       // (hinter der Kamera)
                }
                clear(level, y);
            }));
            steps.add((minecraft, t) -> {
                HonourShowcase.eye(y, view(at[0], at[1], 3.9, 1.75), at[0].add(0.0, 1.15, 0.0));
                return t > 16;
            });
            HonourShowcase.film(steps, y, "film_markt_" + trade, trade.equals("acrobat") ? 120 : 90, f -> {
                if (f == 8) {
                    server(level -> Markets.talk(GUEST[1], artist(trade)));
                }
            }, t -> new Vec3[] {HonourShowcase.mix(view(at[0], at[1], 3.9, 1.75), view(at[0], at[1], 3.3, 1.55), t), at[0].add(0.0, 1.15, 0.0)});
            steps.add(Step.screenshot("markt_" + trade));
        }
        // am Abend brennen die Laternen
        steps.add(Step.command("time set 12900"));
        steps.add(Step.server(level -> put(GUEST[0], y, new Vec3(3.0, 0.0, 9.0), Vec3.ZERO)));
        steps.add(HonourShowcase.look(y, 16.0, 6.0, 15.0, 0.0, 1.0, 0.0));
        steps.add(Step.waitTicks(40));
        CourtShowcase.film(steps, y, "film_markt_abend", 130, t -> new Vec3[] {HonourShowcase.mix(new Vec3(15.0, 6.5, 15.0), new Vec3(6.0, 3.6, 13.0), t), new Vec3(0.0, 1.4, 0.0)});
        steps.add(Step.screenshot("markt_abend"));
        end(steps);
    }
}
