package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.festival.CrownClient;
import io.github.sirschrolli.kingdomsatwar.client.festival.CrownScreen;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Rite;
import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyPlan;
import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyShowEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.honour.Triumph;
import java.util.Deque;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Die Große Krönung im Bild (seit 2.0): die Feier im Saal, der Zug durch die Stadt, das Feuerwerk, der Mantel. */
final class CrownShowcase {
    private static final int HALL = 40;
    /** Der Weg des Zugs: vom Thron hinaus, einmal um den Platz, zum Banner. */
    private static final double START = 46.4;
    private static final double RING = 13.5;
    private static final double[] WAY = {0.0};
    private static final SkyShowEntity[] SHOW = {null};

    private CrownShowcase() {}

    private static ServerPlayer lord() {
        return CourtShowcase.LORD[0];
    }

    private static void server(Runnable run) {
        Minecraft.getInstance().getSingleplayerServer().execute(run);
    }

    /** Er sitzt auf dem Thron, drei Häuser haben ihm geschworen, und es geht los. */
    /** Beim Bauen fallen Blumen und Samen herunter; im Film sollen sie nicht auf dem Teppich liegen. */
    private static Step tidy() {
        return Step.command("kill @e[type=item]");
    }

    private static Step begin(int[] y) {
        return Step.server(level -> {
            for (String house : new String[] {"falkenstein", "goldbach", "schwanau"}) {
                Nobles.swear(lord(), house, null);
            }
            BlockPos throne = new BlockPos(HonourShowcase.OX, y[0] + 4, HonourShowcase.OZ + HALL + 8);
            lord().stopRiding();
            SeatEntity.sit(level, throne, ModBlocks.THRONE.get().seatHeight(), Direction.NORTH, lord());
            Component why = Crownings.again(lord(), true);
            KingdomsAtWar.LOGGER.info("[Showcase] Krönung: {}", why == null ? "beginnt" : why.getString());
        });
    }

    // =====================================================================================
    // Im Saal: genau der Film, den der König sieht
    // =====================================================================================

    static void rite(Deque<Step> steps) {
        int[] y = new int[1];
        CourtShowcase.town(steps, y, true);
        steps.add(HonourShowcase.look(y, 0.5, 4.0, HALL - 2.0, 0.5, 4.0, HALL + 8.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(900));
        steps.add(tidy());
        steps.add(begin(y));
        steps.add((minecraft, t) -> t > 200 || CrownClient.scene() != null);
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new CrownScreen(CrownClient.scene()))));
        steps.add(Step.record("film_krone_saal", Rite.OVER - 14, f -> {
            if (f % 100 == 0) {
                server(() -> KingdomsAtWar.LOGGER.info("[Showcase] Takt {}: {} Leute, gekrönt {}", Crownings.progress(lord().getUUID()), Crownings.cast(lord().getUUID()).size(), CourtShowcase.HOME[0].crowned()));
            }
        }, f -> 2, t -> { }));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.server(level -> ShowcaseGuest.leave(level, lord())));
    }

    /** Dieselbe Feier von einem Platz im Saal aus: zum Nachsehen, wie alle stehen. */
    static void guests(Deque<Step> steps) {
        int[] y = new int[1];
        CourtShowcase.town(steps, y, true);
        steps.add(HonourShowcase.look(y, 0.5, 5.6, HALL - 8.0, 0.5, 2.6, HALL + 8.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(900));
        steps.add(tidy());
        steps.add(begin(y));
        int[] times = {Rite.SPEAKS + 90, Rite.BRINGS + 60, Rite.RISES + 34, Rite.CROWNED + 30, Rite.STANDS + 30, Rite.ARCH + 30};
        for (int i = 0; i < times.length; i++) {
            int at = times[i];
            steps.add((minecraft, t) -> t > 1200 || Crownings.progress(lord().getUUID()) >= at);
            steps.add(Step.command("tick freeze"));
            steps.add(HonourShowcase.look(y, 0.5, 5.6, HALL - 8.0, 0.5, 2.6, HALL + 8.0));
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot("krone_saal_" + i));
            steps.add(HonourShowcase.look(y, 2.6, 5.4, HALL + 5.0, 0.0, 1.6, HALL - 4.0));
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot("krone_gaeste_" + i));
            steps.add(Step.command("tick unfreeze"));
        }
        steps.add(Step.server(level -> ShowcaseGuest.leave(level, lord())));
    }

    // =====================================================================================
    // Der Zug
    // =====================================================================================

    private static Vec3 way(double s) {
        double in = START - RING;
        if (s < in) {
            return new Vec3(0.5, 0.0, START - s);
        }
        double round = RING * Math.PI * 2.0;
        if (s < in + round) {
            double a = Math.PI / 2.0 - (s - in) / RING;
            return new Vec3(Math.cos(a) * RING + 0.5, 0.0, Math.sin(a) * RING);
        }
        return new Vec3(0.5, 0.0, Math.max(5.6, RING - (s - in - round)));
    }

    private static void walk(double step) {
        ServerPlayer lord = lord();
        ServerLevel level = lord.level();
        WAY[0] += step;
        Vec3 at = way(WAY[0]);
        Vec3 next = way(WAY[0] + 0.4);
        float yaw = next.distanceToSqr(at) < 1.0e-4 ? lord.getYRot() : (float) (Mth.atan2(next.z - at.z, next.x - at.x) * Mth.RAD_TO_DEG) - 90.0f;
        Vec3 ground = Court.ground(level, new Vec3(HonourShowcase.OX + at.x, lord.getY() + 0.6, HonourShowcase.OZ + at.z), 4);
        double high = ground == null ? lord.getY() : ground.y;
        lord.snapTo(HonourShowcase.OX + at.x, lord.getY() + Mth.clamp(high - lord.getY(), -0.34, 0.5), HonourShowcase.OZ + at.z, Mth.approachDegrees(lord.getYRot(), yaw, 10.0f), 0.0f);
        lord.setYHeadRot(lord.getYRot());
        lord.setYBodyRot(lord.getYRot());
        lord.setOnGround(true);
    }

    static void parade(Deque<Step> steps) {
        int[] y = new int[1];
        CourtShowcase.town(steps, y, true);
        steps.add(Step.server(level -> {
            for (int i = 0; i < 8; i++) {
                double a = i * 0.7854 + 0.3;
                io.github.sirschrolli.kingdomsatwar.economy.town.TownManager.spawnCitizen(level, CourtShowcase.HOME[0], io.github.sirschrolli.kingdomsatwar.economy.town.Profession.BUILDER,
                        new Vec3(HonourShowcase.OX + 0.5 + Math.cos(a) * 10.0, y[0], HonourShowcase.OZ + 0.5 + Math.sin(a) * 10.0), null, null);
            }
        }));
        steps.add(HonourShowcase.look(y, -2.0, 4.4, 17.0, 0.5, 2.0, 30.0));
        steps.add(Step.waitTicks(30));
        steps.add(tidy());
        steps.add(begin(y));
        steps.add((minecraft, t) -> t > 1500 || Crownings.progress(lord().getUUID()) >= 10_000);
        steps.add(Step.once(minecraft -> WAY[0] = 0.0));
        IntConsumer walk = f -> server(() -> walk(0.15));
        // aus dem Tor
        steps.add((minecraft, t) -> {
            server(() -> walk(0.16));
            return WAY[0] > START - 34.0 || t > 400;
        });
        HonourShowcase.film(steps, y, "film_krone_tor", 130, walk, t -> new Vec3[] {HonourShowcase.mix(new Vec3(-4.4, 4.7, 20.0), new Vec3(-5.0, 4.3, 17.0), t), HonourShowcase.mix(new Vec3(0.5, 2.0, 31.0), new Vec3(0.5, 1.9, 25.0), t)});
        steps.add(Step.screenshot("krone_tor"));
        steps.add(info());
        steps.add((minecraft, t) -> {
            server(() -> walk(0.16));
            return WAY[0] > START - RING + 14.0 || t > 500;
        });
        // rings um den Platz
        HonourShowcase.film(steps, y, "film_krone_zug", 190, walk, t -> {
            Vec3 lord = way(WAY[0]);
            double a = Math.atan2(lord.z, lord.x) - 0.30 + 0.16 * t;
            return new Vec3[] {new Vec3(Math.cos(a) * 6.2, 4.3, Math.sin(a) * 6.2), lord.add(0.0, 1.5, 0.0)};
        });
        steps.add(Step.screenshot("krone_zug"));
        steps.add(info());
        HonourShowcase.film(steps, y, "film_krone_oben", 130, walk, t -> {
            Vec3 lord = way(WAY[0] - 5.0);
            return new Vec3[] {lord.scale(1.55).add(0.0, 8.0 - 1.5 * t, 0.0), lord.add(0.0, 1.0, 0.0)};
        });
        steps.add(Step.screenshot("krone_oben"));
        // der König selbst, dicht davor
        HonourShowcase.film(steps, y, "film_krone_nah", 110, walk, t -> {
            Vec3 lord = way(WAY[0]);
            Vec3 ahead = way(WAY[0] + 4.2 - 0.8 * t);
            return new Vec3[] {ahead.add(0.0, 1.9, 0.0), lord.add(0.0, 1.6, 0.0)};
        });
        steps.add(Step.screenshot("krone_nah"));
        steps.add((minecraft, t) -> {
            server(() -> walk(0.2));
            return WAY[0] > START - RING + RING * Math.PI * 2.0 + 4.0 || t > 1500;
        });
        HonourShowcase.film(steps, y, "film_krone_banner", 130, walk, t -> new Vec3[] {HonourShowcase.mix(new Vec3(6.4, 2.3, -1.0), new Vec3(4.6, 2.1, -1.6), t), HonourShowcase.mix(new Vec3(0.2, 1.9, 8.0), new Vec3(0.4, 2.0, 7.0), t)});
        steps.add(Step.screenshot("krone_banner"));
        steps.add(info());
        // das Fest danach
        steps.add((minecraft, t) -> t > 900 || Crownings.progress(lord().getUUID()) != 10_000);
        steps.add(Step.waitTicks(200));
        steps.add(HonourShowcase.look(y, 15.0, 9.5, 17.0, 0.0, 1.5, 0.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("krone_fest"));
        steps.add(Step.server(level -> ShowcaseGuest.leave(level, lord())));
    }

    private static Step info() {
        return Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Zug: {} Blöcke, {} im Gefolge, davon {} auf der Spur, {} Zuschauer", Math.round(Triumph.progress(lord().getUUID())),
                Crownings.cast(lord().getUUID()).size(), Crownings.cast(lord().getUUID()).stream().filter(who -> who.isNoAi()).count(), Triumph.watchers(lord().getUUID())));
    }

    // =====================================================================================
    // Die Nacht
    // =====================================================================================

    static void night(Deque<Step> steps) {
        int[] y = new int[1];
        CourtShowcase.town(steps, y, true);
        steps.add(Step.command("time set 13900"));
        steps.add(HonourShowcase.look(y, 2.5, 2.1, 13.0, 0.0, 20.0, -46.0));
        steps.add(Step.waitTicks(60));
        steps.add(tidy());
        steps.add(Step.server(level -> {
            lord().snapTo(HonourShowcase.OX + 0.5, y[0], HonourShowcase.OZ + 7.5, 180.0f, -20.0f);
            lord().setYHeadRot(180.0f);
            lord().setYBodyRot(180.0f);
            WornAccessories.set(lord(), WornAccessories.of(lord()).with(AccessorySlot.CLOAK.first(), new ItemStack(Crowning.ROYAL_MANTLE.get())));
            Crownings.night(level, lord(), CourtShowcase.HOME[0]);
            SHOW[0] = level.getEntitiesOfClass(SkyShowEntity.class, new AABB(lord().blockPosition()).inflate(24.0)).stream().filter(show -> show.plan() == SkyPlan.CORONATION).findFirst().orElse(null);
            KingdomsAtWar.LOGGER.info("[Showcase] Feuerwerk: {}", SHOW[0] == null ? "keines" : "nach " + Math.round(SHOW[0].turn()) + " Grad");
        }));
        Vec3 eye = new Vec3(3.2, 2.0, 15.0);
        sky(steps, y, "film_nacht_thema", 150, 180, eye, eye.add(-1.0, 0.1, 1.0), new Vec3(0.0, 23.0, -46.0), new Vec3(0.0, 24.0, -46.0));
        sky(steps, y, "film_nacht_dicht", 540, 170, eye.add(-1.0, 0.1, 1.0), eye.add(-2.0, 0.2, 1.5), new Vec3(0.0, 24.0, -46.0), new Vec3(0.0, 25.0, -46.0));
        sky(steps, y, "film_nacht_drache", 800, 250, eye.add(-2.0, 0.2, 1.5), eye.add(-2.5, 0.3, 2.0), new Vec3(-2.0, 23.0, -46.0), new Vec3(0.0, 27.0, -46.0));
        sky(steps, y, "film_nacht_krone", 1050, 140, eye.add(-2.5, 0.3, 2.0), eye.add(-3.0, 0.3, 2.0), new Vec3(0.0, 27.0, -46.0), new Vec3(0.0, 28.0, -46.0));
        sky(steps, y, "film_nacht_finale", 1226, 160, eye.add(-3.0, 0.3, 2.0), eye.add(-3.0, 0.3, 2.5), new Vec3(0.0, 27.0, -46.0), new Vec3(0.0, 24.0, -46.0));
        steps.add(Step.server(level -> ShowcaseGuest.leave(level, lord())));
    }

    /** Filmt von diesem Ton der Musik an. */
    private static void sky(Deque<Step> steps, int[] y, String name, int from, int ticks, Vec3 a, Vec3 b, Vec3 to, Vec3 end) {
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, a, to);
            return t > 2000 || SHOW[0] == null || SHOW[0].age(0.0f) >= from - 2;
        });
        HonourShowcase.film(steps, y, name, ticks, f -> { }, t -> new Vec3[] {HonourShowcase.mix(a, b, t), HonourShowcase.mix(to, end, t)});
        steps.add(Step.screenshot(name.substring(5)));
    }

    // =====================================================================================
    // Der Mantel und wer sonst dabei ist
    // =====================================================================================

    static void mantle(Deque<Step> steps) {
        int[] y = new int[1];
        ServerPlayer[] kings = {null, null};
        HonourShowcase.land(steps, y, 5_000, false);
        steps.add(HonourShowcase.look(y, 0.0, 2.0, 7.0, 0.0, 1.2, 0.0));
        steps.add(Step.server(level -> {
            for (int i = 0; i < 2; i++) {
                kings[i] = ShowcaseGuest.join(level, i == 0 ? "SirSchrolli" : "Queeni1i", new Vec3(HonourShowcase.OX - 1.1 + i * 2.2, y[0], HonourShowcase.OZ), 0.0f, ItemStack.EMPTY, GameType.SURVIVAL,
                        i == 0 ? HonourShowcase::crown : who -> who.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.GEMSTONE_CROWN.get())));
                WornAccessories.set(kings[i], WornAccessories.of(kings[i]).with(AccessorySlot.CLOAK.first(), new ItemStack(Crowning.ROYAL_MANTLE.get())));
            }
            String[][] people = {{"page", Crownings.CUSHION}, {"royal_guard", "wp_longsword"}, {"royal_guard", "wp_banner"}, {"noble", ""}, {"noble", ""}, {"bearer", ""}, {"crier", ""}};
            for (int i = 0; i < people.length; i++) {
                RevellerEntity who = Fairground.REVELLER.get().create(level, EntitySpawnReason.EVENT);
                who.become(people[i][0], "Gast", i == 4, null);
                who.tool(people[i][1]);
                who.snapTo(HonourShowcase.OX - 4.5 + i * 1.5, y[0], HonourShowcase.OZ - 24.0, 180.0f, 0.0f);
                level.addFreshEntity(who);
                who.led(true);
                who.lead(who.position(), 180.0f);
            }
        }));
        steps.add(Step.waitTicks(60));
        double[][] views = {{0.0, 1.9, 4.6, 0.0, 1.15, 0.0}, {3.4, 2.1, -3.6, 0.0, 0.9, -0.4}, {-4.4, 1.8, 0.6, 0.0, 1.0, 0.0}, {-1.9, 2.35, 1.5, -1.1, 1.85, 0.0}};
        for (int i = 0; i < views.length; i++) {
            double[] v = views[i];
            steps.add(HonourShowcase.look(y, v[0], v[1], v[2], v[3], v[4], v[5]));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot("mantel_" + i));
        }
        steps.add(HonourShowcase.look(y, 0.0, 1.9, -30.0, 0.0, 1.1, -24.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("krone_leute"));
        steps.add(HonourShowcase.look(y, -4.1, 1.5, -26.3, -4.5, 1.05, -24.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("krone_page"));
        // im Gehen, im Kreis
        double[] s = {0.0};
        HonourShowcase.film(steps, y, "film_mantel", 170, f -> server(() -> {
            s[0] += 0.18 / 4.5;
            for (int i = 0; i < 2; i++) {
                double a = s[0] + i * 0.62;
                kings[i].snapTo(HonourShowcase.OX + Math.cos(a) * 4.5, y[0], HonourShowcase.OZ + Math.sin(a) * 4.5, (float) Math.toDegrees(a), 0.0f);
                kings[i].setYHeadRot(kings[i].getYRot());
                kings[i].setYBodyRot(kings[i].getYRot());
                kings[i].setOnGround(true);
            }
        }), t -> {
            double a = s[0] + 0.3;
            return new Vec3[] {new Vec3(Math.cos(a - 0.75) * 8.6, 2.3, Math.sin(a - 0.75) * 8.6), new Vec3(Math.cos(a) * 4.5, 1.0, Math.sin(a) * 4.5)};
        });
        steps.add(Step.screenshot("mantel_gehen"));
        steps.add(Step.server(level -> List.of(kings).forEach(king -> ShowcaseGuest.leave(level, king))));
    }
}
