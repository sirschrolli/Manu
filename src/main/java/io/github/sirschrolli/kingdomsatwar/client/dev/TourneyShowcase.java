package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.army.TourneyScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.knight.Bardings;
import io.github.sirschrolli.kingdomsatwar.knight.KnightLance;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import io.github.sirschrolli.kingdomsatwar.tourney.Joust;
import io.github.sirschrolli.kingdomsatwar.tourney.Lists;
import io.github.sirschrolli.kingdomsatwar.tourney.Ranking;
import io.github.sirschrolli.kingdomsatwar.tourney.TiltBlock;
import io.github.sirschrolli.kingdomsatwar.tourney.Tourney;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlock;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlockEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyKnightEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.Tournament;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung „Ritterturnier“ (3.0.5, {@code turnier}): ein Turnierplatz auf einer Wiese – die rot-weiße Schranke, die Bahnen aus
 * Erde, ringsum ein Zaun mit den Bannern der Reiche, im Norden eine Tribüne unter gestreiftem Baldachin, Zuschauer; an der Westecke
 * die Turniertafel. Das Fenster der Tafel mit der Rangliste; der Ritter reitet ein und wartet; im Sattel beim Herunterzählen; der
 * Ansturm; der Meisterstoß auf den Helm (Splitter, die Wertung); der Ritter auf einem Knie, sein Ross läuft weiter; Sieg; das Finale
 * gewonnen – Feuerwerk und der Herold; zuletzt die Rangliste mit dem Turniersieg.
 */
final class TourneyShowcase {
    private TourneyShowcase() {}

    /** Die Schranken: 0 x des ersten Blocks, 1 Höhe, 2 z der Reihe, 3 fertig, 4 x des letzten Blocks. */
    private static final double[] L = new double[5];
    private static @Nullable BlockPos board;
    private static @Nullable UUID steed;
    /** Das Ross des Spielers galoppiert (Blöcke je Tick; 0 steht) bis zu diesem x. */
    private static volatile double gallop;
    private static volatile double gallopUntil;
    private static boolean serverHooked;
    /** Der Spieler zielt auf den Helm des Turnierritters (gerechnet mit den Stellen auf dem Server). */
    private static volatile boolean aiming;
    private static boolean clientHooked;
    /** Für Kamerafahrten: Auge (0..2), Ziel (3..5), fertig (6). */
    private static final double[] C = new double[7];

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static @Nullable TourneyBoardBlockEntity boardEntity(ServerLevel level) {
        return board != null && level.getBlockEntity(board) instanceof TourneyBoardBlockEntity entity ? entity : null;
    }

    private static @Nullable Tourney tourney() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            return null;
        }
        TourneyBoardBlockEntity entity = boardEntity(server.overworld());
        return entity == null ? null : entity.tourney();
    }

    private static @Nullable TourneyKnightEntity knight() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        Tourney t = tourney();
        if (server == null || t == null || t.knight() == null) {
            return null;
        }
        return server.overworld().getEntity(t.knight()) instanceof TourneyKnightEntity knight ? knight : null;
    }

    /** Wie weit (längs) der Ritter noch vom Spieler ist – oder 999. */
    private static double gap() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        TourneyKnightEntity knight = knight();
        if (server == null || knight == null) {
            return 999.0;
        }
        return Math.abs(knight.getX() - player(server.overworld()).getX());
    }

    static void tourney(Deque<Step> steps) {
        hook();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 3500", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative", "gamerule show_advancement_messages false"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(TourneyShowcase::build));
        steps.add(Step.until(() -> L[3] != 0, 6000));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[0] - 4.5, L[1] + 1.62, L[2] + 1.5, L[0] - 2.5, L[1] + 0.8, L[2] - 2.5)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(60));

        // 1. das Fenster der Tafel: die Rangliste, melden
        steps.add(Step.hud(true));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.server(level -> {
            TourneyBoardBlockEntity entity = boardEntity(level);
            if (entity != null) {
                Tournament.open(level, player(level), entity, null, false);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TourneyScreen, 200));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 0, 400)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("turnier_fenster"));
        steps.add(Step.once(minecraft -> {
            if (!(minecraft.gui.screen() instanceof TourneyScreen screen) || !screen.press("join")) {
                KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: melden geht nicht");
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.hud(false));

        // 2. der Ritter reitet ein und wartet an seinem Ende: der Platz von Südwesten
        steps.add(Step.until(() -> tourney() != null && tourney().phase() == Tourney.Phase.READY, 600));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[0] - 7.5, L[1] + 7.5, L[2] + 15.5, L[0] + 13.0, L[1] + 0.5, L[2] - 2.0)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.screenshot("turnier_schranken"));

        // 3. im Sattel am westlichen Ende, Lanze und Schild – der Herold zählt herunter
        steps.add(Step.server(TourneyShowcase::mount));
        steps.add(Step.waitTicks(5));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = false;
            aiming = true;
        }));
        steps.add(Step.hud(true));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.until(() -> tourney() != null && tourney().phase() == Tourney.Phase.COUNTDOWN, 400));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 22)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("turnier_gang"));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        steps.add(Step.thaw());

        // 4. der Ansturm: beide sprengen an, die Lanzen eingelegt
        steps.add(Step.until(() -> tourney() != null && tourney().phase() == Tourney.Phase.CHARGE, 200));
        steps.add(Step.server(level -> {
            gallopUntil = L[4] + 6.0;
            gallop = 0.62;
        }));
        steps.add(Step.until(() -> gap() < 10.5, 200));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime())));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("turnier_ansturm"));
        steps.add(Step.thaw());

        // 5. der Meisterstoß auf den Helm: Splitter, die Wertung
        steps.add(Step.until(() -> tourney() != null && tourney().passPlayer() >= 0, 100));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 1)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("turnier_treffer"));
        steps.add(Step.thaw());

        // 6. aus dem Sattel: der Ritter auf einem Knie, sein Ross läuft weiter (von der Seite)
        steps.add(Step.waitTicks(16));
        steps.add(Step.server(level -> {
            ShowcaseRunner.freezeAt(level.getGameTime());
            TourneyBoardBlockEntity entity = boardEntity(level);
            TourneyKnightEntity knight = entity != null && entity.tourney() != null && entity.tourney().knight() != null
                    && level.getEntity(entity.tourney().knight()) instanceof TourneyKnightEntity k ? k : null;
            Vec3 at = knight == null ? new Vec3(L[0] + 12.0, L[1], L[2]) : knight.position();
            C[0] = at.x + 2.6;
            C[1] = L[1] + 1.9;
            C[2] = at.z - 4.2;
            C[3] = at.x - 0.6;
            C[4] = L[1] + 0.8;
            C[5] = at.z + 0.2;
            C[6] = 1;
        }));
        steps.add(Step.frozen());
        steps.add(Step.until(() -> C[6] != 0, 100));
        steps.add(Step.once(minecraft -> {
            aiming = false;
            minecraft.options.keyUse.setDown(false);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.server(level -> {
            gallop = 0.0;
            ServerPlayer player = player(level);
            player.stopRiding();
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, C[0], C[1], C[2], C[3], C[4], C[5])));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("turnier_sturz"));
        steps.add(Step.thaw());

        // 7. gewonnen: der Herold, die Menge jubelt
        steps.add(Step.until(() -> tourney() != null && tourney().phase() == Tourney.Phase.RESULT, 200));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[0] + 9.5, L[1] + 2.6, L[2] + 8.5, L[0] + 13.5, L[1] + 1.2, L[2] - 3.0)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 2)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("turnier_sieg"));
        steps.add(Step.thaw());

        // 8. das Finale gewonnen: Feuerwerk über den Schranken, der Herold verkündet den Turniersieger
        steps.add(Step.until(() -> tourney() != null && tourney().round() == 1, 400));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.server(level -> {
            TourneyBoardBlockEntity entity = boardEntity(level);
            if (entity != null && entity.tourney() != null) {
                Tournament.decideForTests(level, entity, true);   // die zweite Runde (die erste ist schon gewonnen)
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            TourneyBoardBlockEntity entity = boardEntity(level);
            if (entity != null && entity.tourney() != null) {
                Tournament.decideForTests(level, entity, true);   // das Finale
            }
            ShowcaseRunner.freezeAt(level.getGameTime() + 26);
        }));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[0] + 4.5, L[1] + 2.0, L[2] + 13.5, L[0] + 13.0, L[1] + 9.0, L[2] - 3.0)));
        steps.add(Step.frozen());
        steps.add(Step.once(minecraft -> minecraft.gui.openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod.MESSAGE)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("turnier_feuerwerk"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.thaw());

        // 9. die Rangliste mit dem Turniersieg
        steps.add(Step.waitTicks(40));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[0] - 4.5, L[1] + 1.62, L[2] + 1.5, L[0] - 2.5, L[1] + 0.8, L[2] - 2.5)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            TourneyBoardBlockEntity entity = boardEntity(level);
            if (entity != null) {
                Tournament.open(level, player(level), entity, null, false);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TourneyScreen, 200));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 0, 400)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("turnier_rangliste"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> Joust.alwaysUnhorse = false));
        steps.add(Step.waitTicks(100));
    }

    // =====================================================================================
    // Ross und Blick
    // =====================================================================================

    /** Einmal: das Ross des Spielers den Tick über führen (Server) und den Blick auf den Helm des Ritters richten (Spiel). */
    private static void hook() {
        Joust.alwaysUnhorse = true;
        if (!serverHooked) {
            serverHooked = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre.class, event -> {
                if (gallop <= 0.0 || steed == null) {
                    return;
                }
                ServerLevel level = event.getServer().overworld();
                if (level.tickRateManager().isFrozen() || !(level.getEntity(steed) instanceof FarmHorse horse)) {
                    return;
                }
                Vec3 next = horse.position().add(gallop, 0.0, 0.0);
                if (next.x >= gallopUntil) {
                    gallop = 0.0;
                    horse.setDeltaMovement(Vec3.ZERO);
                    return;
                }
                horse.setDeltaMovement(gallop, 0.0, 0.0);
                horse.setPos(next);
                horse.setYRot(-90.0f);
                horse.setYBodyRot(-90.0f);
                horse.setYHeadRot(-90.0f);
                horse.needsSync = true;
            });
        }
        if (!clientHooked) {
            clientHooked = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Pre.class, event -> {
                Minecraft minecraft = Minecraft.getInstance();
                MinecraftServer server = minecraft.getSingleplayerServer();
                if (!aiming || minecraft.player == null || server == null) {
                    return;
                }
                TourneyKnightEntity knight = knight();
                if (knight == null) {
                    return;
                }
                ServerPlayer player = player(server.overworld());
                Vec3 eye = player.getEyePosition();
                Vec3 to = knight.getEyePosition().add(0.0, 0.05, 0.0).subtract(eye);
                float yaw = (float) (-Math.atan2(to.x, to.z) * 180.0 / Math.PI);
                float pitch = (float) (-Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * 180.0 / Math.PI);
                minecraft.player.setYRot(yaw);
                minecraft.player.setXRot(pitch);
                minecraft.player.yRotO = yaw;
                minecraft.player.xRotO = pitch;
                minecraft.player.setYHeadRot(yaw);
            });
        }
    }

    /** Der Spieler sitzt am westlichen Ende auf seinem Schimmel (blaue Schabracke), Lanze mit blauem Wimpel und Schild in der Hand. */
    private static void mount(ServerLevel level) {
        ServerPlayer player = player(level);
        TourneyBoardBlockEntity entity = boardEntity(level);
        if (entity == null || entity.tourney() == null) {
            KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: kein Turnier");
            return;
        }
        Lists lists = entity.tourney().lists();
        // der Ritter wartet auf der Nordseite – der Spieler reitet auf der Südseite
        Vec3 at = lists.at(lists.stand(0), Lists.LANE);
        FarmHorse horse = ModEntities.FARM_HORSE.get().create(level, EntitySpawnReason.COMMAND);
        horse.snapTo(at.x, at.y, at.z, -90.0f, 0.0f);
        horse.setYHeadRot(-90.0f);
        horse.setYBodyRot(-90.0f);
        horse.setBreed(FarmHorse.Breed.SCHIMMEL);
        horse.setTamed(true);
        horse.setNoAi(true);
        horse.setPersistenceRequired();
        // ohne Sattel lenkt nicht der Spieler, sondern die Vorführung
        horse.setItemSlot(EquipmentSlot.BODY, Bardings.caparisoned(Knights.STEEL_BARDING.get(), Bardings.ARMY_BLUE));
        level.addFreshEntity(horse);
        steed = horse.getUUID();
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), -90.0f, 0.0f, true);
        player.startRiding(horse, true, true);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, KnightLance.withPennant(Bardings.ARMY_BLUE));
        player.getInventory().setSelectedSlot(0);
        ItemStack shield = new ItemStack(Items.SHIELD);
        shield.set(DataComponents.BASE_COLOR, DyeColor.BLUE);
        shield.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
                .addIfRegistered(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN), BannerPatterns.STRAIGHT_CROSS, DyeColor.YELLOW)
                .build());
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
    }

    // =====================================================================================
    // Der Turnierplatz
    // =====================================================================================

    private static VillagerEntity spectator(ServerLevel level, VillageProfession profession, int variant, double x, double y, double z, float yaw) {
        VillagerEntity villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
        villager.setProfession(profession);
        villager.setVariant(variant);
        villager.snapTo(x, y, z, yaw, 0.0f);
        villager.setYHeadRot(yaw);
        villager.setYBodyRot(yaw);
        villager.setNoAi(true);
        villager.setPersistenceRequired();
        level.addFreshEntity(villager);
        return villager;
    }

    /** Ein Banner des Reichs auf einem Zaunpfahl (zwei Pfosten hoch), mit Blick {@code yaw}. */
    private static void banner(ServerLevel level, BlockPos foot, Realm realm, float yaw) {
        level.setBlock(foot, Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(foot.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos top = foot.above(2);
        level.setBlock(top, realm.standingBanner().defaultBlockState().setValue(BannerBlock.ROTATION, RotationSegment.convertToSegment(yaw)),
                Block.UPDATE_ALL);
        if (level.getBlockEntity(top) instanceof BannerBlockEntity entity) {
            entity.applyComponentsFromItemStack(realm.banner(level.registryAccess()));
            entity.setChanged();
        }
    }

    /**
     * Der Turnierplatz in einer ebenen Gegend der Ebenen: 24 Schranken von West nach Ost, die Bahnen aus grober Erde, ringsum ein
     * niedriger Zaun mit den Bannern der Reiche, im Norden die Tribüne unter rot-weißem Baldachin, Zuschauer auf beiden Seiten, an
     * der Westecke die Turniertafel. Dazu die Rangliste: die Reiche ringsum kennt der Spieler, die Ritter sind schon ein paar Tage
     * gegeneinander geritten.
     */
    private static void build(ServerLevel level) {
        MinecraftServer server = level.getServer();
        BlockPos origin = new BlockPos(9000, 80, -12000);
        var found = level.findClosestBiome3d(h -> h.is(Biomes.PLAINS), origin, 6400, 32, 24);
        BlockPos near = found == null ? origin : found.getFirst();
        List<BlockPos> candidates = new ArrayList<>();
        for (int dx = -160; dx <= 160; dx += 80) {
            for (int dz = -160; dz <= 160; dz += 80) {
                candidates.add(near.offset(dx, 0, dz));
            }
        }
        BlockPos center = DiplomacyShowcase.flattest(level, candidates);
        int cx = center.getX();
        int cz = center.getZ();
        for (int x = (cx - 52) >> 4; x <= (cx + 52) >> 4; x++) {
            for (int z = (cz - 36) >> 4; z <= (cz + 36) >> 4; z++) {
                level.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
            }
        }
        java.util.Map<Integer, Integer> heights = new java.util.HashMap<>();
        for (int dx = -36; dx <= 36; dx += 2) {
            for (int dz = -18; dz <= 18; dz += 2) {
                heights.merge(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz), 1, Integer::sum);
            }
        }
        int y = heights.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).orElseThrow().getKey();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int flags = Block.UPDATE_CLIENTS;
        for (int dx = -46; dx <= 46; dx++) {
            for (int dz = -30; dz <= 30; dz++) {
                // zum Rand hin weich in das Gelände übergehen
                double edge = Math.max(Math.max(0, Math.abs(dx) - 38) / 8.0, Math.max(0, Math.abs(dz) - 22) / 8.0);
                int natural = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz);
                int target = edge <= 0.0 ? y : (int) Math.round(y + (natural - y) * Math.min(1.0, edge));
                for (int yy = target; yy <= Math.max(natural, target) + 16; yy++) {
                    level.setBlock(new BlockPos(cx + dx, yy, cz + dz), air, flags);
                }
                for (int yy = Math.min(natural, target) - 3; yy < target - 1; yy++) {
                    level.setBlock(new BlockPos(cx + dx, yy, cz + dz), dirt, flags);
                }
                level.setBlock(new BlockPos(cx + dx, target - 1, cz + dz), grass, flags);
            }
        }
        int x0 = cx - 12;
        int x1 = cx + 11;
        // die Bahnen aus grober Erde (an den Rändern etwas Gras), darunter die Schranke
        RandomSource random = RandomSource.create(305L);
        for (int x = x0 - 9; x <= x1 + 9; x++) {
            for (int z = cz - 3; z <= cz + 3; z++) {
                boolean rim = Math.abs(z - cz) == 3 || x == x0 - 9 || x == x1 + 9;
                if (!rim || random.nextFloat() < 0.6f) {
                    level.setBlock(new BlockPos(x, y - 1, z), (rim || random.nextFloat() < 0.15f ? Blocks.DIRT : Blocks.COARSE_DIRT).defaultBlockState(),
                            flags);
                }
            }
        }
        for (int x = x0; x <= x1; x++) {
            level.setBlock(new BlockPos(x, y, cz), Tourneys.TILT.get().defaultBlockState().setValue(TiltBlock.AXIS, Direction.Axis.X),
                    Block.UPDATE_ALL);
        }
        // der Zaun ringsum (an den Enden offen), alle sechs Blöcke ein Banner der Reiche
        Realm[] realms = Realm.values();
        int bannerIndex = 0;
        for (int x = x0 - 8; x <= x1 + 8; x++) {
            for (int z : new int[] {cz - 5, cz + 5}) {
                level.setBlock(new BlockPos(x, y, z), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            }
            if ((x - x0 + 8) % 6 == 0) {
                banner(level, new BlockPos(x, y, cz - 5), realms[bannerIndex % realms.length], 0.0f);
                banner(level, new BlockPos(x, y, cz + 5), realms[(bannerIndex + 2) % realms.length], 180.0f);
                bannerIndex++;
            }
        }
        // die Tribüne im Norden: drei Stufen, darüber ein rot-weiß gestreifter Baldachin auf Pfosten
        int tx0 = cx - 7;
        int tx1 = cx + 7;
        for (int x = tx0; x <= tx1; x++) {
            for (int step = 0; step < 3; step++) {
                int z = cz - 7 - step;
                for (int h = 0; h <= step; h++) {
                    level.setBlock(new BlockPos(x, y + h, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                }
                level.setBlock(new BlockPos(x, y + step + 1, z), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH),
                        Block.UPDATE_ALL);
            }
            for (int z = cz - 10; z <= cz - 6; z++) {
                BlockState wool = ((x - tx0) / 2) % 2 == 0 ? Blocks.WOOL.red().defaultBlockState() : Blocks.WOOL.white().defaultBlockState();
                level.setBlock(new BlockPos(x, y + 6, z), wool, Block.UPDATE_ALL);
            }
        }
        for (int x : new int[] {tx0, tx1}) {
            for (int z : new int[] {cz - 6, cz - 10}) {
                for (int h = 0; h < 6; h++) {
                    BlockPos post = new BlockPos(x, y + h, z);
                    if (level.getBlockState(post).isAir() || level.getBlockState(post).is(Blocks.SPRUCE_STAIRS)) {
                        level.setBlock(post, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        // die Zuschauer: auf der Tribüne und hinter dem Zaun im Süden
        VillageProfession[] professions = VillageProfession.values();
        int n = 0;
        for (int x = tx0 + 1; x <= tx1 - 1; x += 2) {
            int step = n % 3;
            spectator(level, professions[(n * 5) % professions.length], n % 3, x + 0.5, y + step + 1.5, cz - 7 - step + 0.5, 0.0f);
            n++;
        }
        for (int x = x0 - 2; x <= x1 + 2; x += 3) {
            double z = cz + 6.5 + (n % 2) * 0.6;
            spectator(level, professions[(n * 3) % professions.length], (n + 1) % 3, x + 0.5 + (n % 2) * 0.4, y, z, 180.0f + (n % 3 - 1) * 12.0f);
            n++;
        }
        // die Tafel an der Westecke (die bemalte Seite nach Süden)
        BlockPos at = new BlockPos(x0 - 3, y, cz - 3);
        level.setBlock(at, Tourneys.TOURNEY_BOARD.get().defaultBlockState().setValue(TourneyBoardBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        board = at;
        // die Rangliste: die Reiche ringsum kennt der Spieler, die Ritter sind ein paar Tage geritten
        ServerPlayer player = player(level);
        List<String> seen = new ArrayList<>();
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                Realm realm = RealmMap.owner(level, new BlockPos(cx + i * 1400, y, cz + j * 1400));
                if (realm != null && !realm.great() && !seen.contains(realm.id())) {
                    seen.add(realm.id());
                }
            }
        }
        player.setData(ModAttachments.REALMS_SEEN, List.copyOf(seen));
        Ranking ranking = Ranking.of(server);
        ranking.ensureRoster(seen.stream().map(Realm::byId).toList());
        long day = PlayerRealms.day(server);
        for (int d = 12; d >= 1; d--) {
            ranking.newDay(day - d, RandomSource.create(77L + d));
        }
        ranking.forgetDay(player.getUUID());
        ranking.save(server);
        player.teleportTo(level, x0 - 4.5, y, cz + 1.5, java.util.Set.of(), 180.0f, 0.0f, true);
        L[0] = x0;
        L[1] = y;
        L[2] = cz;
        L[4] = x1;
        L[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Turnierplatz bei {} {} {} ({} kleinere Reiche bekannt)", cx, y, cz, seen.size());
    }
}
