package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Dorffeste (2.4.3, {@code dorffest}): ein Fachwerkdorf feiert das Maifest (mit Begrüßung), das Sonnwendfest am
 * Abend und mit Feuerwerk, das Erntedankfest und das Lichterfest im Schnee; der Bäcker verkauft die Leckerei des Fests, und der
 * Liebesapfel in der Hand.
 */
final class FestivalShowcase {
    private FestivalShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Stellt die Uhr auf diese Tageszeit am selben Tag. */
    private static void at(ServerLevel level, long time) {
        long ticks = Seasons.day(level) * 24000L + time;
        level.registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD)
                .ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    /** Der Festplatz des Dorfs (oder {@code null}). */
    private static FestivalEntity square(ServerLevel level, BlockPos center) {
        List<FestivalEntity> found = level.getEntitiesOfClass(FestivalEntity.class, new AABB(center).inflate(10.0));
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Die Bewohner kommen auf den Platz (sonst bräuchten sie eine Weile): jeder an eine freie Stelle zwischen den Masten. */
    private static void gather(ServerLevel level, BlockPos center) {
        List<VillagerEntity> villagers = level.getEntitiesOfClass(VillagerEntity.class, new AABB(center).inflate(48.0, 20.0, 48.0),
                v -> center.equals(v.getVillageCenter()) && !v.isSleeping());
        int n = 0;
        for (VillagerEntity villager : villagers) {
            if (n >= 9) {
                break;
            }
            for (int attempt = 0; attempt < 12; attempt++) {
                double a = level.getRandom().nextDouble() * Math.PI * 2.0;
                double r = 2.5 + level.getRandom().nextDouble() * 3.5;
                BlockPos spot = BlockPos.containing(center.getX() + 0.5 + Math.cos(a) * r, center.getY() + 1, center.getZ() + 0.5 + Math.sin(a) * r);
                if (level.getBlockState(spot).isAir() && level.getBlockState(spot.above()).isAir()
                        && level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), net.minecraft.core.Direction.UP)) {
                    villager.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.getRandom().nextFloat() * 360.0f, 0.0f);
                    villager.getNavigation().stop();
                    n++;
                    break;
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] {} von {} Bewohnern auf dem Platz", n, villagers.size());
    }

    /** Ein Fest beginnt: Sprung zum Festtag, Tageszeit, und warten, bis der Platz geschmückt ist. */
    private static void festival(Deque<Step> steps, Festival festival, long time, double[] c) {
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            for (FestivalEntity old : level.getEntitiesOfClass(FestivalEntity.class, new AABB(center(c)).inflate(16.0))) {
                old.discard();
            }
            Festivals.jump(level, festival);
            at(level, time);
        }));
        steps.add(Step.until(() -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            FestivalEntity square = square(server.overworld(), center(c));
            return square != null && square.festival() == festival;
        }, 600));
        steps.add(Step.server(any -> gather(any.getServer().overworld(), center(c))));
    }

    private static BlockPos center(double[] c) {
        return BlockPos.containing(c[0], c[2], c[1]);
    }

    /** Die Kamera: {@code distance} Blöcke vom Platz in Richtung {@code angle}, {@code height} hoch, mit Blick auf die Mitte. */
    /** Sieht man von {@code eye} aus frei bis {@code target} (dazwischen nur Luft und Durchlässiges, kein Laub)? */
    private static boolean clear(ServerLevel level, Vec3 eye, Vec3 target) {
        int steps = Math.max(8, (int) (eye.distanceTo(target) * 3.0));
        for (int i = 1; i < steps; i++) {
            BlockPos pos = BlockPos.containing(eye.lerp(target, i / (double) steps));
            var state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty() || state.is(net.minecraft.tags.BlockTags.LEAVES)) {
                return false;
            }
        }
        return true;
    }

    /** Hat die Kamera bei {@code eye} Platz (nichts Festes oder Laub rundherum, das ins Bild ragt)? */
    private static boolean roomy(ServerLevel level, Vec3 eye) {
        BlockPos at = BlockPos.containing(eye);
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
            var state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty() || state.is(net.minecraft.tags.BlockTags.LEAVES)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Ein Standort für den weiten Blick auf den Platz: etwa {@code distance} Blöcke von der Mitte, möglichst {@code height} Blöcke über
     * dem Pflaster, mit freier Sicht auf die Mitte – am liebsten in Richtung {@code prefer}. Gibt {x, y, z, Richtung} zurück.
     */
    private static double[] overview(ServerLevel level, double[] c, double distance, double height, double prefer) {
        Vec3 target = new Vec3(c[0] + 0.5, c[2] + 3.0, c[1] + 0.5);
        for (int k = 0; k < 32; k++) {
            // abwechselnd links und rechts der bevorzugten Richtung, immer weiter herum
            double a = prefer + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * Math.PI / 16.0;
            for (double d = distance; d >= distance - 5.0; d -= 1.5) {
                double x = c[0] + 0.5 + Math.cos(a) * d;
                double z = c[1] + 0.5 + Math.sin(a) * d;
                level.getChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
                int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
                double y = Math.max(c[2] + height, ground + 0.5);
                if (y > c[2] + height + 3.0 || !roomy(level, new Vec3(x, y + 1.62, z))) {
                    continue;
                }
                if (clear(level, new Vec3(x, y + 1.62, z), target)) {
                    KingdomsAtWar.LOGGER.info("[Showcase] Kamera bei {}, {}, {} ({}°)", Math.round(x), Math.round(y), Math.round(z),
                            Math.round(Math.toDegrees(a)));
                    return new double[] {x, y, z, a};
                }
            }
        }
        return new double[] {c[0] + 0.5 + Math.cos(prefer) * distance, c[2] + height + 8.0, c[1] + 0.5 + Math.sin(prefer) * distance, prefer};
    }

    /** Die Kamera an den Standort {@code at} (aus {@link #overview}), mit Blick auf die Mitte, {@code lookUp} Blöcke über dem Pflaster. */
    private static void view(ServerPlayer player, double[] c, double[] at, double lookUp) {
        CaravanShowcase.look(player, at[0], at[1], at[2], c[0] + 0.5, c[2] + 1.0 + lookUp, c[1] + 0.5);
    }

    /**
     * Ein Standort auf dem Platz, unter den Ketten: gleich innerhalb eines Masts, mit freiem Blick auf die übernächste Kette (am
     * Brunnen in der Mitte vorbei). Gibt {Fuß x, y, z, Blick x, y, z} zurück – oder {@code null}.
     */
    private static double @org.jspecify.annotations.Nullable [] under(ServerLevel level, FestivalEntity square) {
        Vec3 origin = square.position();
        int count = square.count();
        int mask = 0;
        for (int i = 0; i < count; i++) {
            mask |= square.pole(i) ? 1 << i : 0;
        }
        for (int i = 0; i < count; i++) {
            int j = FestivalEntity.next(mask, count, i);
            int k = j < 0 ? -1 : FestivalEntity.next(mask, count, j);
            if (!square.pole(i) || k < 0 || !square.garland(j)) {
                continue;
            }
            Vec3 stand = origin.add(square.poleBase(i).scale(0.72));
            BlockPos foot = BlockPos.containing(stand.x, origin.y + square.poleBase(i).y, stand.z);
            if (!level.getBlockState(foot).isAir() || !level.getBlockState(foot.above()).isAir()) {
                continue;
            }
            Vec3 look = origin.add(square.poleBase(j)).lerp(origin.add(square.poleBase(k)), 0.5).add(0.0, FestivalEntity.HANG - 0.9, 0.0);
            if (clear(level, new Vec3(stand.x, foot.getY() + 1.62, stand.z), look)) {
                return new double[] {stand.x, foot.getY(), stand.z, look.x, look.y, look.z};
            }
        }
        return null;
    }

    static void festivals(Deque<Step> steps) {
        double[] c = new double[6];
        double[] angle = {0.0};
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule advance_time false", "gamerule advance_weather false", "weather clear", "gamerule spawn_mobs false",
                "difficulty peaceful", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Sky.CANDY_APPLE.get()));
            player.getInventory().setItem(1, new ItemStack(Sky.MAY_PUNCH.get(), 2));
            player.getInventory().setItem(2, new ItemStack(Sky.STICK_BREAD.get(), 3));
            player.getInventory().setItem(3, new ItemStack(Sky.CANDIED_ALMONDS.get(), 2));
            player.getInventory().setSelectedSlot(0);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
        steps.add(Step.server(level -> VillageShowcase.locate(level, VillageStyle.TIMBER, c)));
        steps.add(Step.until(() -> c[3] != 0, 4000));
        // der Blick auf den Platz: von der Seite, auf der am wenigsten im Weg steht
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            double best = -1.0;
            for (int k = 0; k < 16; k++) {
                double a = k * Math.PI / 8.0;
                double free = 0.0;
                for (int d = 4; d <= 15; d++) {
                    int x = Mth.floor(c[0] + 0.5 + Math.cos(a) * d);
                    int z = Mth.floor(c[1] + 0.5 + Math.sin(a) * d);
                    free += level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) <= c[2] + 3 ? 1.0 : 0.0;
                }
                if (free > best) {
                    best = free;
                    angle[0] = a;
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Blick auf den Platz aus {}°", Math.round(Math.toDegrees(angle[0])));
            view(player(any), c, overview(level, c, 15.0, 8.0, angle[0]), 1.5);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        // Maifest: am Vormittag, mit der Begrüßung
        festival(steps, Festival.MAY, 3000L, c);
        steps.add(Step.server(any -> view(player(any), c, overview(any.getServer().overworld(), c, 14.0, 7.0, angle[0]), 1.5)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(25));
        // die Begrüßung (sie kam, als das Fest begann – noch einmal, jetzt mit Bild)
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            FestivalEntity square = square(level, center(c));
            if (square != null) {
                Festivals.greet(player(any), square);
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("dorffest_1_maifest"));
        steps.add(Step.hud(false));
        // auf dem Platz, unter den Wimpeln
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            FestivalEntity square = square(level, center(c));
            double[] under = square == null ? null : under(level, square);
            if (under != null) {
                CaravanShowcase.look(player(any), under[0], under[1] + 0.4, under[2], under[3], under[4], under[5]);
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("dorffest_2_wimpel"));
        // Sonnwendfest: am Abend, die Laternen auf den Masten
        festival(steps, Festival.MIDSUMMER, 12300L, c);
        steps.add(Step.server(any -> view(player(any), c, overview(any.getServer().overworld(), c, 12.0, 4.5, angle[0] + 0.6), 2.5)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("dorffest_3_sonnwend"));
        // in der Nacht: Feuerwerk über dem Platz
        long[] launched = new long[1];
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            at(level, 14500L);
            FestivalEntity square = square(level, center(c));
            if (square != null) {
                for (int i = 0; i < 6; i++) {
                    square.firework(level, 1);
                }
            }
            launched[0] = level.getGameTime();
            ShowcaseRunner.freezeAt(level.getGameTime() + 34);
            view(player(any), c, overview(level, c, 16.0, 5.0, angle[0]), 16.0);
        }));
        steps.add(Step.frozen());
        steps.add(Step.screenshot("dorffest_4_feuerwerk"));
        steps.add(Step.thaw());
        // Erntedankfest: Herbstlaub, Kürbislaternen
        festival(steps, Festival.HARVEST, 4000L, c);
        steps.add(Step.server(any -> view(player(any), c, overview(any.getServer().overworld(), c, 11.0, 6.0, angle[0] - 0.5), 2.5)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("dorffest_5_erntedank"));
        // Lichterfest: in der Nacht, im Schnee
        festival(steps, Festival.LIGHTS, 15000L, c);
        steps.add(Step.command("weather rain"));
        steps.add(Step.server(any -> view(player(any), c, overview(any.getServer().overworld(), c, 11.0, 5.0, angle[0] + 0.3), 2.5)));
        steps.add(Step.waitTicks(140));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("dorffest_6_lichterfest"));
        steps.add(Step.command("weather clear"));
        // der Bäcker verkauft die Leckerei des Fests (zum Lichterfest: gebrannte Mandeln)
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            at(level, 6000L);
            ServerPlayer player = player(any);
            List<VillagerEntity> bakers = new java.util.ArrayList<>(level.getEntitiesOfClass(VillagerEntity.class,
                    new AABB(center(c)).inflate(64.0, 24.0, 64.0),
                    v -> v.getProfession() == VillageProfession.BAKER || v.getProfession() == VillageProfession.INNKEEPER));
            bakers.sort(java.util.Comparator.comparing(v -> v.getProfession() == VillageProfession.BAKER ? 0 : 1));
            KingdomsAtWar.LOGGER.info("[Showcase] {} Bäcker und Wirte im Dorf", bakers.size());
            if (!bakers.isEmpty()) {
                // vor den Bäcker treten (wer handelt, steht nah – sonst schließt sich das Fenster)
                VillagerEntity baker = bakers.getFirst();
                Vec3 front = baker.position().add(Vec3.directionFromRotation(0.0f, baker.getYRot()).scale(2.5));
                CaravanShowcase.look(player, front.x, baker.getY(), front.z, baker.getX(), baker.getY() + 1.5, baker.getZ());
                Trading.open(player, baker);
            }
        }));
        steps.add(Step.waitTicks(20));
        // die Leckerei steht ganz unten in der Liste: hinunterblättern und auf sie zeigen
        steps.add(Step.once(minecraft -> {
            var screen = minecraft.gui.screen();
            if (screen != null) {
                for (int i = 0; i < 40; i++) {
                    screen.mouseScrolled(0.0, 0.0, 0.0, -1.0);
                }
            }
            // auf das Bild der Ware in der letzten Zeile: dann zeigt das Fenster, was es ist
            CaravanShowcase.hover(minecraft, -150 + 9 + 113, -93 + 33 + 6 * 20 + 9);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("dorffest_7_handel"));
        steps.add(Step.screen(minecraft -> null));
        // die Leckereien im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        int[] slots = {1, 2, 0, 3};
        String[] names = {"dorffest_8_maibowle", "dorffest_9_stockbrot", "dorffest_10_liebesapfel", "dorffest_11_mandeln"};
        for (int i = 0; i < slots.length; i++) {
            int slot = slots[i];
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 * slot + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(names[i]));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
        // in der Hand: auf dem Platz, mit Blick zu den Wimpeln
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            FestivalEntity square = square(level, center(c));
            double[] under = square == null ? null : under(level, square);
            if (under != null) {
                // nur ein wenig hinauf schauen: so sitzt die Kamera von vorn und von hinten gut
                CaravanShowcase.look(player, under[0], under[1], under[2], under[3], under[1] + 1.62 + (under[4] - under[1] - 1.62) * 0.35, under[5]);
                clearView(level, new Vec3(under[0], under[1], under[2]), new Vec3(under[3] - under[0], 0.0, under[5] - under[2]));
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.player.getInventory().setSelectedSlot(0);
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("dorffest_12_hand"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("dorffest_13_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("dorffest_14_hinten"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.server(any -> {
            for (VillagerEntity villager : any.getServer().overworld().getEntitiesOfClass(VillagerEntity.class, new AABB(center(c)).inflate(24.0))) {
                villager.setNoAi(false);
            }
        }));
        steps.add(Step.waitTicks(10));
    }

    /**
     * Für die Bilder in der Hand: Wer vor oder hinter dem Spieler steht (wo die Kamera von vorn und von hinten hinschaut), tritt zur
     * Seite; alle Bewohner ringsum halten still, bis die Bilder gemacht sind.
     */
    private static void clearView(ServerLevel level, Vec3 at, Vec3 facing) {
        Vec3 ahead = facing.normalize();
        Vec3 side = new Vec3(-ahead.z, 0.0, ahead.x);
        for (VillagerEntity villager : level.getEntitiesOfClass(VillagerEntity.class, new AABB(at, at).inflate(12.0, 4.0, 12.0))) {
            villager.setNoAi(true);
            villager.getNavigation().stop();
            Vec3 offset = villager.position().subtract(at);
            double along = offset.dot(ahead);
            double across = offset.dot(side);
            if (Math.abs(along) < 6.0 && Math.abs(across) < 1.8) {
                for (double shift : new double[] {3.0, -3.0, 4.5, -4.5}) {
                    Vec3 to = at.add(ahead.scale(along)).add(side.scale(shift));
                    BlockPos foot = BlockPos.containing(to.x, villager.getY(), to.z);
                    if (level.getBlockState(foot).isAir() && level.getBlockState(foot.above()).isAir()
                            && level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), net.minecraft.core.Direction.UP)) {
                        villager.snapTo(to.x, foot.getY(), to.z, villager.getYRot(), 0.0f);
                        break;
                    }
                }
            }
        }
    }
}
