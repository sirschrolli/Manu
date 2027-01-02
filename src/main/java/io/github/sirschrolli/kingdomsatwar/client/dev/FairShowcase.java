package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Choreography;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Fair;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairProp;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairPropEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Fairs;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Das Dorffest im Bild (seit 2.0): Reigen und Spielleute, die vier Spiele, die Gaukler. */
final class FairShowcase {
    private static final Fair[] FAIR = {null};
    private static final ServerPlayer[] GUEST = {null, null};
    /** Wo der Festplatz und die Spiele stehen (in den Maßen der Vorführung) – erst bekannt, wenn aufgebaut ist. */
    private static final Vec3[] FLOOR = {Vec3.ZERO};
    private static final Vec3[] SPOT = {Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO};
    private static final int[] TURN = new int[4];

    private FairShowcase() {}

    private static Vec3 rel(int[] y, Vec3 at) {
        return at.subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ);
    }

    /** Eine Stelle bei einem Spiel: so weit zur Seite, so hoch und so weit nach vorn. */
    private static Vec3 near(FairProp kind, double side, double up, double front) {
        Vec3 ahead = Revel.ahead(TURN[kind.ordinal()]);
        return SPOT[kind.ordinal()].add(ahead.scale(front)).add(-ahead.z * side, up, ahead.x * side);
    }

    private static void server(java.util.function.Consumer<ServerLevel> run) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> run.accept(server.overworld()));
    }

    /** Die Siedlung an einem Festtag: Der Platz schmückt sich von selbst, und das Fest baut sich auf. */
    private static void square(Deque<Step> steps, int[] y, int time) {
        CourtShowcase.town(steps, y, false);
        steps.add(Step.command("time set " + time));
        steps.add(Step.server(level -> {
            Festivals.force(level, true);
            GUEST[0] = CourtShowcase.LORD[0];
            GUEST[1] = ShowcaseGuest.join(level, "Queeni1i", new Vec3(HonourShowcase.OX - 2.0, y[0], HonourShowcase.OZ + 7.5), 180.0f, ItemStack.EMPTY, GameType.SURVIVAL,
                    guest -> guest.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Fairground.FLOWER_WREATH.get())));
        }));
        boolean[] there = {false};
        steps.add((minecraft, t) -> {
            if (t % 10 == 5) {
                server(level -> {
                    Vec3 middle = new Vec3(HonourShowcase.OX, y[0], HonourShowcase.OZ);
                    Fair fair = Fairs.at(level, middle);
                    if (fair != null && !Fairs.games(fair).isEmpty() && !there[0]) {
                        FAIR[0] = fair;
                        if (Fairs.floor(fair) != null) {
                            FLOOR[0] = rel(y, Fairs.floor(fair));
                        }
                        for (FairProp kind : FairProp.GAMES) {
                            FairPropEntity prop = Fairs.prop(fair, kind);
                            if (prop != null) {
                                SPOT[kind.ordinal()] = rel(y, prop.position());
                                TURN[kind.ordinal()] = prop.turn();
                            }
                        }
                        KingdomsAtWar.LOGGER.info("[Showcase] Festplätze {}, Spiele {}, Tanzboden {}", level.getEntitiesOfClass(FestivalEntity.class, new AABB(middle, middle).inflate(60.0)).size(), Fairs.games(fair), FLOOR[0]);
                        there[0] = true;
                    }
                });
            }
            if (t > 600) {
                KingdomsAtWar.LOGGER.error("[Showcase] Kein Fest");
            }
            return there[0] || t > 600;
        });
        steps.add(Step.waitTicks(60));
    }

    /** Die Gäste (im Spiel bewegt jeder sich selbst) folgen ihrem Platz im Kreis. */
    private static void follow() {
        server(level -> {
            for (ServerPlayer guest : GUEST) {
                Revel revel = Revel.of(guest);
                if (revel.is(Revel.Kind.DANCE)) {
                    double beat = Choreography.beat(level.getGameTime() - revel.since());
                    Vec3 at = Choreography.spot(revel.center(), revel.radius(), revel.slot(), revel.count(), beat);
                    guest.snapTo(at.x, at.y, at.z, Choreography.yaw(revel.center(), revel.radius(), revel.slot(), revel.count(), beat), 0.0f);
                }
            }
        });
    }

    private static void dance(Deque<Step> steps, int[] y, String name, double beat, int ticks, java.util.function.DoubleFunction<Vec3[]> path) {
        steps.add(Step.server(level -> {
            for (ServerPlayer guest : GUEST) {
                Vec3 at = Fairs.floor(FAIR[0]);
                guest.snapTo(at.x + (guest == GUEST[0] ? 0.6 : -0.6), at.y, at.z, 0.0f, 0.0f);
            }
            Fairs.dance(level, FAIR[0], beat, GUEST);
        }));
        steps.add((minecraft, t) -> {
            follow();
            Vec3[] now = path.apply(0.0);
            HonourShowcase.eye(y, now[0], now[1]);
            return t > 14;
        });
        HonourShowcase.film(steps, y, name, ticks, f -> follow(), path);
    }

    private static Vec3 around(double angle, double far, double up) {
        double a = Math.toRadians(angle);
        return FLOOR[0].add(Math.cos(a) * far, up, Math.sin(a) * far);
    }

    static void dance(Deque<Step> steps) {
        int[] y = new int[1];
        square(steps, y, 9000);
        steps.add(HonourShowcase.look(y, 24.0, 15.0, 30.0, 0.0, 1.0, 2.0));
        steps.add(Step.waitTicks(20));
        CourtShowcase.film(steps, y, "film_fest_platz", 150, t -> new Vec3[] {HonourShowcase.mix(new Vec3(23.0, 14.0, 30.0), new Vec3(13.0, 8.0, 21.0), t), new Vec3(0.0, 1.0, 2.0)});
        steps.add(Step.screenshot("fest_platz"));
        dance(steps, y, "film_fest_reigen", 5.0, 250, t -> new Vec3[] {around(60.0 + 50.0 * t, 6.6 - 0.9 * t, 5.0 - 1.3 * t), FLOOR[0].add(0.0, 0.7, 0.0)});
        steps.add(Step.screenshot("fest_reigen"));
        dance(steps, y, "film_fest_mitte", 39.0, 150, t -> new Vec3[] {around(150.0 - 24.0 * t, 5.0, 5.0), FLOOR[0].add(0.0, 0.9, 0.0)});
        steps.add(Step.screenshot("fest_mitte"));
        dance(steps, y, "film_fest_springt", 71.0, 130, t -> new Vec3[] {around(-40.0 + 26.0 * t, 5.2, 3.6), FLOOR[0].add(0.0, 0.9, 0.0)});
        steps.add(Step.screenshot("fest_springt"));
        Vec3[] band = {Vec3.ZERO, Vec3.ZERO};
        steps.add(Step.server(level -> {
            Vec3 sum = Vec3.ZERO;
            List<RevellerEntity> minstrels = Fairs.minstrels(FAIR[0]);
            for (RevellerEntity who : minstrels) {
                sum = sum.add(who.position());
            }
            Vec3 middle = rel(y, sum.scale(1.0 / Math.max(1, minstrels.size())));
            band[1] = FLOOR[0].subtract(middle).multiply(1.0, 0.0, 1.0).normalize();
            band[0] = middle;
        }));
        steps.add(Step.waitTicks(4));
        dance(steps, y, "film_fest_spielleute", 24.0, 120, t -> new Vec3[] {band[0].add(band[1].scale(3.6 - 0.5 * t)).add(-band[1].z * (1.2 - 2.0 * t), 2.9, band[1].x * (1.2 - 2.0 * t)), band[0].add(0.0, 1.05, 0.0)});
        steps.add(Step.screenshot("fest_spielleute"));
        own(steps, y);
        end(steps);
    }

    /** Der eigene Spieler tanzt und hüpft wirklich mit: So prüft sich auch die Steuerung. */
    private static void own(Deque<Step> steps, int[] y) {
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer self = HonourShowcase.player(level);
            Vec3 at = Fairs.floor(FAIR[0]);
            self.teleportTo(level, at.x + 2.6, at.y, at.z + 0.4, java.util.Set.of(), 90.0f, 10.0f, true);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> Fairs.dance(level, FAIR[0], 6.0, HonourShowcase.player(level))));
        steps.add(Step.waitTicks(50));
        steps.add(Step.screenshot("fest_ich_tanze"));
        steps.add(Step.once(minecraft -> {
            Revel revel = Revel.of(minecraft.player);
            double beat = Choreography.beat(minecraft.level.getGameTime() - revel.since());
            Vec3 spot = Choreography.spot(revel.center(), revel.radius(), revel.slot(), revel.count(), beat);
            KingdomsAtWar.LOGGER.info("[Showcase] Ich tanze: {} bei Schlag {}, {} Blöcke neben meinem Platz, Sicht {}", revel.kind(), beat, minecraft.player.position().distanceTo(spot), minecraft.options.getCameraType());
        }));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("fest_ich_tanze2"));
        steps.add(Step.server(level -> {
            // Schluss für ihn: Er schleicht
            Fairs.dance(level, FAIR[0], 170.0);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Danach: {}, Sicht {}, {}", Revel.of(minecraft.player).kind(), minecraft.options.getCameraType(), minecraft.player.input.getClass().getSimpleName())));
        steps.add(Step.command("gamemode spectator"));
    }

    private static void end(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            Festivals.force(level, false);
            ShowcaseGuest.leave(level, GUEST[1]);
            ShowcaseGuest.leave(level, GUEST[0]);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Nach dem Fest noch da: {} Gäste, {} Spiele", level.getEntities(Fairground.REVELLER.get(), who -> true).size(),
                level.getEntities(Fairground.PROP.get(), who -> true).size())));
    }

    private static void put(ServerPlayer guest, int[] y, Vec3 at, Vec3 look) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(look.x - at.x), look.z - at.z));
        guest.snapTo(HonourShowcase.OX + at.x, y[0] + at.y, HonourShowcase.OZ + at.z, yaw, 4.0f);
        guest.setYHeadRot(yaw);
        guest.setYBodyRot(yaw);
    }

    static void games(Deque<Step> steps) {
        int[] y = new int[1];
        square(steps, y, 7000);
        // ---------------------------------------------------------------- der Lukas
        steps.add(Step.server(level -> {
            // (für die Kamera: Sonst steht immer jemand im Bild)
            List<io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity> folk = level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity.class, new AABB(GUEST[0].blockPosition()).inflate(64.0));
            folk.forEach(net.minecraft.world.entity.Entity::discard);
            put(GUEST[0], y, near(FairProp.STRIKER, 0.0, 0.0, 1.7), near(FairProp.STRIKER, 0.0, 0.0, 0.0));
            GUEST[0].setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_AXE));
            put(GUEST[1], y, near(FairProp.STRIKER, -2.6, 0.0, 1.9), near(FairProp.STRIKER, 0.0, 0.0, 0.3));
        }));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, near(FairProp.STRIKER, 2.9, 2.3, 5.4), near(FairProp.STRIKER, 0.0, 2.2, 0.2));
            return t > 30;
        });
        HonourShowcase.film(steps, y, "film_fest_lukas", 170, f -> {
            if (f == 12 || f == 88) {
                server(level -> {
                    GUEST[0].swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                    Fairs.strike(level, FAIR[0], null, f == 12 ? 0.62f : 0.99f);
                });
            }
        }, t -> new Vec3[] {HonourShowcase.mix(near(FairProp.STRIKER, 2.9, 2.3, 5.4), near(FairProp.STRIKER, 2.2, 1.7, 5.9), t), near(FairProp.STRIKER, 0.0, 2.2 + 1.0 * Math.clamp((t - 0.5) * 4.0, 0.0, 1.0), 0.2)});
        steps.add(Step.screenshot("fest_lukas"));
        throwing(steps, y);
        // ---------------------------------------------------------------- Wettessen
        pies(steps, y);
        // ---------------------------------------------------------------- Sackhüpfen
        race(steps, y);
        // ---------------------------------------------------------------- Gaukler
        artists(steps, y);
        ownRace(steps, y);
        end(steps);
    }

    /** Nur das Hufeisenwerfen (zum Nachbessern der Kamera). */
    static void horseshoes(Deque<Step> steps) {
        int[] y = new int[1];
        square(steps, y, 7000);
        steps.add(Step.server(level -> level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity.class, new AABB(GUEST[0].blockPosition()).inflate(64.0))
                .forEach(net.minecraft.world.entity.Entity::discard)));
        throwing(steps, y);
        end(steps);
    }

    /** Drei echte Würfe: einer knapp zu kurz, einer knapp daneben, einer genau. */
    private static void throwing(Deque<Step> steps, int[] y) {
        steps.add(Step.server(level -> {
            GUEST[0].setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            put(GUEST[0], y, near(FairProp.HORSESHOES, -1.0, 0.0, 0.2), near(FairProp.HORSESHOES, -1.0, 0.0, -7.3));
            put(GUEST[1], y, near(FairProp.HORSESHOES, 1.9, 0.0, -0.6), near(FairProp.HORSESHOES, -1.0, 0.0, -4.0));
            Fairs.play(GUEST[0], FAIR[0], FairProp.HORSESHOES);
        }));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, near(FairProp.HORSESHOES, -0.1, 2.5, 3.0), near(FairProp.HORSESHOES, -1.0, 0.7, -4.0));
            return t > 30;
        });
        HonourShowcase.film(steps, y, "film_fest_hufeisen", 190, f -> {
            int into = f % 60;
            if (into == 6) {
                server(level -> {
                    GUEST[0].setXRot(0.0f);
                    GUEST[0].startUsingItem(InteractionHand.MAIN_HAND);
                });
            } else if (into == 21) {
                int held = new int[] {12, 16, 14, 14}[Math.min(3, f / 60)];
                server(level -> {
                    ItemStack shoe = GUEST[0].getMainHandItem();
                    shoe.releaseUsing(level, GUEST[0], shoe.getUseDuration(GUEST[0]) - held);
                    GUEST[0].stopUsingItem();
                    GUEST[0].swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                });
            }
        }, t -> new Vec3[] {HonourShowcase.mix(near(FairProp.HORSESHOES, -0.1, 2.5, 3.0), near(FairProp.HORSESHOES, -0.2, 1.7, -3.4), t), HonourShowcase.mix(near(FairProp.HORSESHOES, -1.0, 0.7, -4.0), near(FairProp.HORSESHOES, -1.0, 0.2, -7.2), t)});
        steps.add(Step.screenshot("fest_hufeisen"));
    }

    private static void pies(Deque<Step> steps, int[] y) {
        steps.add(Step.server(level -> {
            put(GUEST[0], y, near(FairProp.PIES, -1.15, 0.0, 2.2), near(FairProp.PIES, 0.0, 0.0, 0.0));
            Fairs.play(GUEST[0], FAIR[0], FairProp.PIES);
            Fairs.play(GUEST[0], FAIR[0], FairProp.PIES);
        }));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, near(FairProp.PIES, 2.4, 2.5, 3.9), near(FairProp.PIES, 0.0, 1.0, 0.0));
            return t > 300 || Revel.of(GUEST[0]).is(Revel.Kind.PIES);
        });
        steps.add(Step.waitTicks(46));
        HonourShowcase.film(steps, y, "film_fest_essen", 150, f -> {
            if (f % 3 == 0) {
                server(level -> Fairs.play(GUEST[0], FAIR[0], FairProp.PIES));
            }
        }, t -> new Vec3[] {HonourShowcase.mix(near(FairProp.PIES, 3.4, 2.7, 3.4), near(FairProp.PIES, 0.6, 2.5, 3.9), t), near(FairProp.PIES, 0.0, 1.0, 0.0)});
        steps.add(Step.screenshot("fest_essen"));
    }

    private static void artists(Deque<Step> steps, int[] y) {
        for (int i = 0; i < 2; i++) {
            int which = i;
            Vec3[] at = {Vec3.ZERO, Vec3.ZERO};
            steps.add(Step.server(level -> {
                List<RevellerEntity> artists = Fairs.artists(FAIR[0]);
                if (artists.size() > which) {
                    RevellerEntity who = artists.get(which);
                    at[0] = rel(y, who.position());
                    at[1] = Vec3.directionFromRotation(0.0f, who.getYRot());
                }
            }));
            steps.add((minecraft, t) -> {
                HonourShowcase.eye(y, at[0].add(at[1].scale(3.4)).add(-at[1].z * 1.6, 1.7, at[1].x * 1.6), at[0].add(0.0, 1.35, 0.0));
                return t > 20;
            });
            CourtShowcase.film(steps, y, which == 0 ? "film_fest_jongleur" : "film_fest_feuer", which == 0 ? 110 : 200, t -> new Vec3[] {
                    at[0].add(at[1].scale(3.4)).add(-at[1].z * (1.6 - 2.6 * t), 1.7, at[1].x * (1.6 - 2.6 * t)), at[0].add(at[1].scale(which * 0.9)).add(0.0, 1.4, 0.0)});
            steps.add(Step.screenshot(which == 0 ? "fest_jongleur" : "fest_feuer"));
        }
    }

    /** Ein Gast hüpft gegen drei Festgäste. */
    private static void race(Deque<Step> steps, int[] y) {
        double[] way = {0.0};
        steps.add(Step.server(level -> {
            put(GUEST[0], y, near(FairProp.SACKS, 0.0, 0.0, 0.8), near(FairProp.SACKS, 0.0, 0.0, 4.0));
            put(GUEST[1], y, near(FairProp.SACKS, 4.6, 0.0, 12.0), near(FairProp.SACKS, 0.0, 0.0, 6.0));
            Fairs.play(GUEST[0], FAIR[0], FairProp.SACKS);
            Fairs.play(GUEST[0], FAIR[0], FairProp.SACKS);
        }));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, near(FairProp.SACKS, 4.2, 2.6, 6.2), near(FairProp.SACKS, 0.0, 0.8, 1.6));
            return t > 300 || Revel.of(GUEST[0]).is(Revel.Kind.SACK);
        });
        steps.add(Step.waitTicks(40));
        HonourShowcase.film(steps, y, "film_fest_sack", 230, f -> server(level -> {
            Revel revel = Revel.of(GUEST[0]);
            long now = level.getGameTime() - revel.since();
            if (!revel.is(Revel.Kind.SACK) || now < 0) {
                return;
            }
            // ein geübter Hüpfer: zwölf Ticks in der Luft, sechs am Boden
            long into = now % 18;
            double high = into < 12 ? 1.15 * 4.0 * (into / 12.0) * (1.0 - into / 12.0) : 0.0;
            if (into < 12) {
                way[0] += 1.5 / 12.0;
            }
            Vec3 at = revel.center().add(revel.ahead().scale(way[0]));
            GUEST[0].setPos(at.x, at.y + high, at.z);
            GUEST[0].setOnGround(high <= 0.0);
        }), t -> new Vec3[] {HonourShowcase.mix(near(FairProp.SACKS, 4.2, 2.6, 6.2), near(FairProp.SACKS, 3.4, 2.3, 18.4), t), HonourShowcase.mix(near(FairProp.SACKS, 0.0, 0.8, 1.6), near(FairProp.SACKS, 0.0, 0.9, 12.6), t)});
        steps.add(Step.screenshot("fest_sack"));
        steps.add(Step.waitTicks(30));
    }

    /** Der eigene Spieler im Sack: springt, wenn der Zeiger in der Mitte ist, und soll so unter den Ersten sein. */
    private static void ownRace(Deque<Step> steps, int[] y) {
        int[] ground = {0};
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            put(GUEST[0], y, near(FairProp.SACKS, 5.0, 0.0, 9.0), near(FairProp.SACKS, 0.0, 0.0, 6.0));
            ServerPlayer self = HonourShowcase.player(level);
            Vec3 at = near(FairProp.SACKS, 0.0, 0.1, 0.8).add(HonourShowcase.OX, y[0], HonourShowcase.OZ);
            self.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 0.0f, 10.0f, true);
            self.getInventory().clearContent();
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            Fairs.play(HonourShowcase.player(level), FAIR[0], FairProp.SACKS);
            Fairs.play(HonourShowcase.player(level), FAIR[0], FairProp.SACKS);
        }));
        steps.add(Step.hud(true));
        steps.add((minecraft, t) -> t > 200 || Revel.of(minecraft.player).is(Revel.Kind.SACK));
        int[] clock = {0};
        steps.add((minecraft, t) -> {
            Revel revel = Revel.of(minecraft.player);
            if (!revel.is(Revel.Kind.SACK)) {
                minecraft.options.keyJump.setDown(false);
                KingdomsAtWar.LOGGER.info("[Showcase] Im Ziel nach {} Ticks, Sicht {}", clock[0], minecraft.options.getCameraType());
                return true;
            }
            boolean runs = minecraft.level.getGameTime() >= revel.since();
            clock[0] += runs ? 1 : 0;
            ground[0] = minecraft.player.onGround() && runs ? ground[0] + 1 : 0;
            minecraft.options.keyJump.setDown(ground[0] == 7 || ground[0] == 8);
            if (clock[0] % 20 == 1 && clock[0] < 400) {
                KingdomsAtWar.LOGGER.info("[Showcase] Sack: {} Ticks, {} Blöcke, am Boden {}, Server {}", clock[0], io.github.sirschrolli.kingdomsatwar.client.festival.RevelClient.way(), minecraft.player.onGround(),
                        minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID()).position().distanceTo(revel.center()));
            }
            if (clock[0] == 47) {
                net.minecraft.client.Screenshot.grab(minecraft.gameDirectory, "fest_ich_huepfe.png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> { });
            }
            return t > 1200;
        });
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Gewonnen: {}", HonourShowcase.player(level).getInventory().countItem(Fairground.FLOWER_WREATH.get()))));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
    }
}
