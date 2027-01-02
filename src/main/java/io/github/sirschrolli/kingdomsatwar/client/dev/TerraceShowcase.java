package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.HonourShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.HonourShowcase.OZ;


import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.town.TownScreen;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.gardens.Bloom;
import io.github.sirschrolli.kingdomsatwar.gardens.Garden;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenPlan;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenSites;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenTalk;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenTestAccess;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.DoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Die Hängenden Gärten, das zweite Wunder der Siedlung (seit 2.0). */
final class TerraceShowcase {
    private TerraceShowcase() {}

    private static Vec3 mix(double x0, double y0, double z0, double x1, double y1, double z1, double t) {
        return HonourShowcase.mix(new Vec3(x0, y0, z0), new Vec3(x1, y1, z1), t);
    }

    private static void film(Deque<Step> steps, int[] y, String name, int ticks, DoubleFunction<Vec3[]> path) {
        HonourShowcase.film(steps, y, name, ticks, f -> { }, path);
    }

    /** Die Wiese und darauf die Gärten, mit der Treppe nach −z. */
    static void gardens(Deque<Step> steps, int[] y, int time) {
        HonourShowcase.land(steps, y, time, false);
        steps.add(Step.server(level -> {
            long start = System.nanoTime();
            // (die Mitte der Grundfläche liegt nicht in der Mitte der Zeichnung: So steht die Mitte der Zeichnung auf OX/OZ)
            BlockPos middle = WonderPlans.local(WonderPlans.GARDENS, 0, 0, 0);
            WonderPlans.blueprint(WonderPlans.GARDENS).placeAll(level, new BlockPos(OX - middle.getX(), y[0], OZ - middle.getZ()), Rotation.NONE);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(OX, y[0], OZ)).inflate(60.0)).forEach(ItemEntity::discard);
            KingdomsAtWar.LOGGER.info("[Showcase] Gärten gebaut in {} ms, Mitte {} {} {}", (System.nanoTime() - start) / 1_000_000L, OX, y[0], OZ);
        }));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(1600));
        steps.add(Step.server(level -> level.getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(OX, y[0], OZ)).inflate(60.0)).forEach(ItemEntity::discard)));
    }

    /** Der Bau von allen Seiten. */
    static void building(Deque<Step> steps) {
        int[] y = new int[1];
        gardens(steps, y, 8_400);
        film(steps, y, "film_aussen", 180, t -> {
            double a = -1.1 + 1.2 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 54.0, 17.0 + 10.0 * t, -Math.cos(a) * 54.0), new Vec3(0.0, 11.0, 0.0)};
        });
        double[][] shots = {{-4, 7, -52, 0, 13, 0}, {-36, 24, -42, -1, 10, -2}, {-14, 2.2, -33, -2, 10, -6}, {-19, 6.9, -18.4, 2, 9, -12}, {13, 11.9, -11, -8, 13, 4}, {34, 20, 40, 0, 10, 0},
                {-9, 27, -13, 0, 22, 8}, {11.6, 1.7, -11.5, -3, 1.3, -4}, {5, 22, -2.5, 1, 22.5, 9}, {-28, 4, -6, -20, 5, 6}};
        for (int i = 0; i < shots.length; i++) {
            double[] s = shots[i];
            steps.add(HonourShowcase.look(y, s[0], s[1], s[2], s[3], s[4], s[5]));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot("g" + (i + 1)));
        }
        film(steps, y, "film_treppe", 150, t -> new Vec3[] {mix(0.0, 1.8, -36.0, 0.0, 22.5, -2.5, t), mix(0.0, 8.0, -12.0, 0.0, 23.5, 9.0, t)});
        film(steps, y, "film_wasser", 100, t -> new Vec3[] {mix(-15.0, 2.2, -30.0, -11.0, 3.0, -31.0, t), new Vec3(-6.5, 5.5, -19.0)});
        // am Wasserfall vorbei in die Grotte
        film(steps, y, "film_grotte", 170, t -> t < 0.5
                ? new Vec3[] {mix(10.5, 1.7, -27.0, 11.5, 1.7, -12.5, t * 2.0), mix(11.5, 1.6, -18.0, 9.0, 1.4, -4.0, t * 2.0)}
                : new Vec3[] {mix(11.5, 1.7, -12.5, 8.6, 1.7, -10.0, t * 2.0 - 1.0), mix(9.0, 1.4, -4.0, -3.0, 1.0, -3.0, t * 2.0 - 1.0)});
    }

    /** Ein Strauß für den Gesandten, und die Blütenkrone im Gehen. */
    static void presents(Deque<Step> steps) {
        int[] y = new int[1];
        gardens(steps, y, 3_000);
        ServerPlayer[] guest = new ServerPlayer[2];
        RealmEnvoyEntity[] envoy = new RealmEnvoyEntity[1];
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenTestAccess.fill(garden, Bloom.ALL, "Queeni1i");
            // (er steht auf der untersten Terrasse, sie mit dem Strauß davor)
            guest[0] = ShowcaseGuest.join(level, "Queeni1i", new Vec3(OX + 9.0, y[0] + 5.0, OZ - 13.4), -90.0f, new ItemStack(HangingGardens.BOUQUET.get(), 2), GameType.CREATIVE);
            envoy[0] = Envoys.REALM_ENVOY.get().create(level, EntitySpawnReason.EVENT);
            envoy[0].snapTo(OX + 11.4, y[0] + 5.0, OZ - 13.4, 90.0f, 0.0f);
            envoy[0].setYBodyRot(90.0f);
            envoy[0].setYHeadRot(90.0f);
            envoy[0].setNoAi(true);
            level.addFreshEntity(envoy[0]);
        }));
        steps.add(HonourShowcase.look(y, 10.4, 6.9, -19.0, 10.3, 6.0, -13.4));
        steps.add(Step.waitTicks(50));
        steps.add(Step.server(level -> {
            envoy[0].setNoAi(false);
            GardenTestAccess.present(guest[0], guest[0].getMainHandItem(), envoy[0]);
        }));
        film(steps, y, "film_strauss", 110, t -> new Vec3[] {mix(10.6, 6.8, -18.4, 10.2, 6.7, -17.4, t), new Vec3(10.3, 6.1, -13.4)});
        steps.add(Step.server(level -> {
            ShowcaseGuest.leave(level, guest[0]);
            envoy[0].discard();
            for (int i = 0; i < 2; i++) {
                guest[i] = ShowcaseGuest.join(level, i == 0 ? "Queeni1i" : "Killerbanny", new Vec3(OX - 0.8 + i * 1.6, y[0] + 20.0, OZ + 2.2), 180.0f - 24.0f + 48.0f * i, ItemStack.EMPTY, GameType.CREATIVE,
                        who -> who.setItemSlot(EquipmentSlot.HEAD, new ItemStack(HangingGardens.CROWN.get())));
            }
        }));
        steps.add(HonourShowcase.look(y, 0.0, 21.9, -3.4, 0.0, 21.4, 2.2));
        steps.add(Step.waitTicks(50));
        film(steps, y, "film_krone", 120, t -> {
            double a = -0.7 + 1.4 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 3.3, 22.1, 2.2 - Math.cos(a) * 3.3), new Vec3(0.0, 21.6, 2.2)};
        });
        steps.add(Step.screenshot("krone_paar"));
        steps.add(Step.server(level -> {
            for (ServerPlayer who : guest) {
                ShowcaseGuest.leave(level, who);
            }
        }));
    }

    private static final UUID GARDEN = new UUID(36L, 20L);

    /** Die Gärten dieser Wiese, offen (auch ohne Siedlung). */
    private static Garden open(ServerLevel level, int[] y) {
        BlockPos middle = WonderPlans.local(WonderPlans.GARDENS, 0, 0, 0);
        return GardenSites.open(level, GARDEN, new Town.Building(BuildingType.HANGING_GARDENS, new BlockPos(OX - middle.getX(), y[0], OZ - middle.getZ()), Rotation.NONE, 0,
                Optional.of(WonderPlans.GARDENS), 0));
    }

    private static ServerPlayer me() {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        return minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
    }

    /** Wo Beet Nummer {@code n} ist (in der Zeichnung). */
    private static GardenPlan.Bed bed(Bloom bloom) {
        return GardenPlan.beds().get(bloom.ordinal());
    }

    /** Alles blüht: Falter, die Gärtnerin beim Gießen und Riechen, am Abend die Glühwürmchen. */
    static void life(Deque<Step> steps) {
        int[] y = new int[1];
        gardens(steps, y, 3_200);
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenTestAccess.fill(garden, Bloom.ALL, "Queeni1i", "Killerbanny", "ArchitektP", "SkeletonKnight13");
        }));
        steps.add(HonourShowcase.look(y, -12.0, 7.4, -24.0, -11.0, 5.6, -17.5));
        steps.add(Step.waitTicks(60));
        film(steps, y, "film_falter", 160, t -> new Vec3[] {mix(-15.8, 6.5, -20.6, -9.0, 6.9, -20.4, t), mix(-13.2, 5.7, -17.4, -12.0, 5.8, -16.6, t)});
        steps.add(Step.screenshot("falter"));
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenPlan.Bed bed = bed(Bloom.LAVENDER);
            GardenTestAccess.stand(garden, GardenTestAccess.at(garden, bed.stand().x, bed.stand().y, bed.stand().z), 180.0f);
            GardenTestAccess.order(garden, Bloom.LAVENDER, true);
        }));
        steps.add(HonourShowcase.look(y, -13.4, 6.7, -20.2, -11.0, 5.9, -16.4));
        steps.add(Step.waitTicks(20));
        film(steps, y, "film_giesst", 250, t -> new Vec3[] {mix(-13.8, 6.8, -19.9, -12.3, 6.5, -19.6, t), new Vec3(-11.0, 6.0, -16.4)});
        double[][] shots = {{-4, 7, -50, 0, 12, 0}, {-17.5, 7.4, -20.0, -11, 5.4, -16}, {17.2, 7.3, -20.3, 12, 5.3, -15}, {24.5, 8.6, 5.0, 19.5, 5.0, 4.0}, {15.6, 12.6, -11.6, 11, 10.3, -7}, {17.8, 13.0, 6.0, 14, 10.4, 4.0},
                {-12.8, 18.2, 3.6, -8.5, 15.4, 3.4}, {12.8, 18.0, 3.2, 9.0, 15.4, 4.4}};
        for (int i = 0; i < shots.length; i++) {
            double[] s = shots[i];
            steps.add(HonourShowcase.look(y, s[0], s[1], s[2], s[3], s[4], s[5]));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot("b" + (i + 1)));
        }
        film(steps, y, "film_rund", 200, t -> {
            double a = 0.9 - 1.7 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 46.0, 12.0 + 9.0 * t, -Math.cos(a) * 46.0), new Vec3(0.0, 9.5, -2.0)};
        });
        // die Nacht
        steps.add(Step.command("time set 15500"));
        steps.add(HonourShowcase.look(y, -12.0, 7.4, -24.0, -11.0, 5.6, -17.5));
        steps.add(Step.waitTicks(60));
        film(steps, y, "film_nacht", 180, t -> new Vec3[] {mix(-19.0, 7.2, -24.5, -6.0, 8.2, -24.0, t), mix(-12.0, 5.8, -16.0, -9.0, 6.4, -12.0, t)});
        steps.add(HonourShowcase.look(y, -9.6, 1.9, -33.6, -4.0, 1.0, -26.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("nacht_platz"));
    }

    /** Eine neue Blume: Sie kommt mit dem Korb, kniet nieder, pflanzt, gießt an und riecht daran. */
    static void planting(Deque<Step> steps) {
        int[] y = new int[1];
        gardens(steps, y, 3_000);
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenTestAccess.fill(garden, List.of(Bloom.LAVENDER, Bloom.BLUE_ORCHID, Bloom.FIREWEED));
        }));
        steps.add(HonourShowcase.look(y, 13.6, 6.9, -20.4, 11.0, 5.6, -16.6));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenPlan.Bed bed = bed(Bloom.GARDEN_ROSE);
            GardenTestAccess.stand(garden, GardenTestAccess.at(garden, bed.stand().x - 5.5, bed.stand().y, bed.stand().z + 1.0), -90.0f);
            GardenTestAccess.give(garden, me(), Bloom.GARDEN_ROSE);
        }));
        film(steps, y, "film_pflanzt", 470, t -> new Vec3[] {mix(14.2, 6.9, -20.6, 12.6, 6.5, -20.0, t), new Vec3(11.0, 5.8, -16.6)});
        steps.add(Step.screenshot("gepflanzt"));
        // dasselbe von oben auf der obersten Terrasse, mit einer seltenen
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenPlan.Bed bed = bed(Bloom.VOID_BLOOM);
            GardenTestAccess.stand(garden, GardenTestAccess.at(garden, bed.stand().x, bed.stand().y, bed.stand().z), 90.0f);
            GardenTestAccess.give(garden, me(), Bloom.VOID_BLOOM);
        }));
        steps.add(HonourShowcase.look(y, 13.2, 17.2, 2.2, 10.6, 15.6, 5.6));
        film(steps, y, "film_pflanzt2", 380, t -> new Vec3[] {mix(13.6, 17.3, 2.0, 12.6, 16.9, 1.6, t), mix(10.8, 15.8, 6.0, 10.6, 15.9, 6.0, t)});
    }

    /** Nur das Riechen, aus der Nähe. */
    static void smelling(Deque<Step> steps) {
        int[] y = new int[1];
        gardens(steps, y, 3_200);
        steps.add(Step.server(level -> GardenTestAccess.fill(open(level, y), Bloom.ALL)));
        steps.add(HonourShowcase.look(y, -13.4, 6.9, -20.4, -11.0, 5.9, -16.4));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenPlan.Bed bed = bed(Bloom.LAVENDER);
            GardenTestAccess.stand(garden, GardenTestAccess.at(garden, bed.stand().x, bed.stand().y, bed.stand().z), 180.0f);
            GardenTestAccess.order(garden, Bloom.LAVENDER, true);
        }));
        steps.add(Step.waitTicks(150));
        film(steps, y, "film_riecht", 110, t -> new Vec3[] {new Vec3(-13.4, 6.9, -20.4), new Vec3(-11.0, 6.0, -16.4)});
    }

    private static void say(Deque<Step> steps, String shot) {
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot(shot));
        steps.add(Step.hud(false));
    }

    /** Was man mit ihr redet, und das Herbarium: erst halb voll, dann ganz. */
    static void windows(Deque<Step> steps) {
        int[] y = new int[1];
        gardens(steps, y, 3_000);
        steps.add(Step.command("gamemode creative"));
        steps.add(HonourShowcase.look(y, 0.2, 1.62, -31.2, 1.6, 1.3, -28.4));
        steps.add(Step.server(level -> open(level, y)));
        steps.add(Step.waitTicks(50));
        steps.add(Step.server(level -> GardenTalk.open(me(), open(level, y).gardener())));
        say(steps, "fenster_leer");
        steps.add(Step.server(level -> {
            GardenTalk.open(me(), open(level, y).gardener());
            open(level, y).gardener().answered(me(), 2);
        }));
        say(steps, "fenster_wo");
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenTestAccess.fill(garden, Bloom.ALL.subList(0, 12), "Queeni1i", "Killerbanny", "ArchitektP", "SkeletonKnight13", "SirSchrolli");
            me().getInventory().add(Bloom.FAE_ROSE.stack());
            me().getInventory().add(Bloom.WITHER_ROSE.stack());
            GardenTalk.open(me(), garden.gardener());
        }));
        say(steps, "fenster_neu");
        steps.add(Step.server(level -> ModNetwork.send(me(), GardenTestAccess.book(open(level, y)))));
        say(steps, "herbarium_halb");
        steps.add(Step.server(level -> {
            Garden garden = open(level, y);
            GardenTestAccess.fill(garden, Bloom.ALL, "Queeni1i", "Killerbanny", "ArchitektP", "SkeletonKnight13", "SirSchrolli");
            ModNetwork.send(me(), GardenTestAccess.book(garden));
        }));
        say(steps, "herbarium_voll");
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.server(level -> {
            me().getInventory().clearContent();
            GardenTestAccess.credit(open(level, y), Bloom.LAVENDER, me());
            GardenTalk.open(me(), open(level, y).gardener());
        }));
        say(steps, "fenster_voll");
        steps.add(Step.server(level -> {
            GardenTalk.open(me(), open(level, y).gardener());
            open(level, y).gardener().answered(me(), 0);
        }));
        say(steps, "fenster_krone");
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }

    /** In der Stadt: die Seite der Wunder, und am Nachmittag gehen die Leute zwischen den Beeten spazieren. */
    static void city(Deque<Step> steps) {
        int[] y = new int[1];
        CourtShowcase.town(steps, y, true);
        steps.add(Step.command("gamemode creative"));
        steps.add(HonourShowcase.look(y, 0.6, 1.9, 4.4, 0.0, 1.4, 0.0));                       // (das Fenster geht nur auf, wenn man am Banner steht)
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            Town town = Towns.of(level.getServer()).byOwner(CourtShowcase.LORD[0].getUUID());
            for (int i = 0; i < 16; i++) {
                TownManager.spawnCitizen(level, town, i % 2 == 0 ? Profession.FARMER : Profession.MERCHANT);
            }
            TownManager.appoint(CourtShowcase.LORD[0], town, me());
            TownActions.open(me(), town, town.banner());
        }));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof TownScreen, 200));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                TownScreen.selectBuildPage(2);
                screen.selectTab(3);
            }
            // (der Zeiger liegt auf der zweiten Karte, damit ihre Zeichnung zu sehen ist)
            Showcase.parkMouse(minecraft);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("wunder_seite"));
        steps.add(Step.once(minecraft -> TownScreen.showWonder(BuildingType.HANGING_GARDENS)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("wunder_gaerten"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> {
            Town town = Towns.of(level.getServer()).byOwner(CourtShowcase.LORD[0].getUUID());
            TownManager.buildInstantly(level, town, BuildingType.HANGING_GARDENS, new BlockPos(OX, y[0], OZ - 50), Rotation.CLOCKWISE_180);
        }));
        steps.add(Step.command("time set 9300"));
        steps.add(HonourShowcase.look(y, 20.0, 9.0, -14.0, 0.0, 6.0, -44.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            Town town = Towns.of(level.getServer()).byOwner(CourtShowcase.LORD[0].getUUID());
            Garden garden = GardenSites.of(town.id());
            if (garden != null) {
                GardenTestAccess.fill(garden, Bloom.ALL.subList(0, 17), "Queeni1i", "Killerbanny");
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Gärten der Stadt: {}", garden == null ? "keine" : garden.count() + " Arten");
        }));
        steps.add(Step.waitTicks(1100));                                                       // (bis die Leute dort sind)
        steps.add(Step.server(level -> {
            Town town = Towns.of(level.getServer()).byOwner(CourtShowcase.LORD[0].getUUID());
            long there = level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity.class, new AABB(new BlockPos(OX, y[0], OZ - 44)).inflate(60.0),
                    c -> GardenSites.inside(town, c.position())).size();
            KingdomsAtWar.LOGGER.info("[Showcase] {} Leute gehen in den Gärten spazieren", there);
        }));
        film(steps, y, "film_stadt", 200, t -> new Vec3[] {mix(28.0, 14.0, 20.0, 15.0, 12.0, -14.0, t), mix(0.0, 5.0, -20.0, -1.0, 7.0, -44.0, t)});
        steps.add(Step.screenshot("stadt"));
        film(steps, y, "film_spaziergang", 200, t -> new Vec3[] {mix(14.5, 7.4, -28.4, 5.0, 7.8, -27.4, t), mix(10.0, 5.8, -33.4, 12.0, 5.6, -33.0, t)});
        steps.add(Step.screenshot("spaziergang"));
    }

    /** Der Strauß in der Hand und die Krone auf dem Kopf, von vorn, von der Seite, von hinten und aus den eigenen Augen. */
    static void things(Deque<Step> steps) {
        int[] y = new int[1];
        HonourShowcase.land(steps, y, 4_000, false);
        ServerPlayer[] guests = new ServerPlayer[3];
        steps.add(Step.server(level -> {
            for (int i = 0; i < 3; i++) {
                guests[i] = ShowcaseGuest.join(level, List.of("Queeni1i", "Killerbanny", "ArchitektP").get(i), new Vec3(OX + 0.5 + (i - 1) * 1.7, y[0], OZ + 0.5), new float[] {180.0f, 130.0f, 0.0f}[i],
                        new ItemStack(HangingGardens.BOUQUET.get()), GameType.CREATIVE, guest -> guest.setItemSlot(EquipmentSlot.HEAD, new ItemStack(HangingGardens.CROWN.get())));
            }
        }));
        steps.add(HonourShowcase.look(y, 0.0, 1.7, -4.2, 0.0, 1.15, 0.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("krone_vorn"));
        steps.add(HonourShowcase.look(y, -0.9, 1.95, -1.9, -1.7, 1.55, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("krone_nah"));
        steps.add(HonourShowcase.look(y, 1.9, 2.1, -2.0, 1.7, 1.3, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("krone_hinten"));
        steps.add(Step.command("gamemode creative"));
        steps.add(HonourShowcase.look(y, 0.0, 1.62, 6.0, 0.0, 1.5, 14.0));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.server(level -> me().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(HangingGardens.BOUQUET.get()))));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("strauss_ich"));
        steps.add(Step.server(level -> me().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(HangingGardens.CROWN.get()))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("krone_ich"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> {
            for (ServerPlayer guest : guests) {
                ShowcaseGuest.leave(level, guest);
            }
        }));
    }
}
