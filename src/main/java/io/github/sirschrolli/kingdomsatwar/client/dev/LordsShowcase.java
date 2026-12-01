package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.authlib.GameProfile;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.town.TownScreen;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.network.TownActionPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.LordBonds;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action;
import java.nio.charset.StandardCharsets;
import java.util.Deque;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung „Mehrspieler“ (3.0.3, {@code mehrspieler}): Der Spieler regiert die Siedlung Falkenstein; fünf andere Herren regieren
 * ihre Reiche (für die Vorführung sind sie nicht selbst im Spiel, ihre Reiche aber echt). Einer bietet ein Bündnis an, eine will Vasallin
 * werden, einem sagt der Spieler die Fehde an, mit einem ist er verbündet, mit einem lebt er in Frieden: der Chat mit Herold und
 * Angeboten, der Reiter „Reiche“, ein Tipp, der Lehnseid, der Tribut, die Fehde auf dem Feld, Feindesland, verbündetes Land und
 * {@code /kaw reich}.
 */
final class LordsShowcase {
    private LordsShowcase() {}

    /** Die Herren der anderen Reiche und ihre Siedlungen: Mira, Ida, Ulrich (Fehde), Konrad (Bündnis), Otto (Frieden). */
    private static final String[] NAMES = {"Mira", "Ida", "Ulrich", "Konrad", "Otto"};
    private static final String[] TOWNS = {"Lindenau", "Birkenhain", "Rabeneck", "Eichwald", "Ottenbach"};
    private static final Town[] OTHERS = new Town[5];

    /** Die eigene Wiese: 0..2 der Platz (Füße), 3 fertig, 4..5 Richtung zum Banner (u), 6..7 quer dazu (v). */
    private static final double[] M = new double[8];
    /** Das eigene Banner (0..2) und fertig (3). */
    private static final double[] B = new double[4];
    /** Die Fehde: die offenste Richtung von der Wiese aus (0..1) und fertig (2). */
    private static final double[] F = new double[3];
    /** Ulrichs (0..8) und Konrads Land (9..17): Banner, der Weg hinein (draußen), drinnen. */
    private static final double[] L = new double[18];
    private static @Nullable Town mine;

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static FakePlayer lord(ServerLevel level, int index) {
        UUID id = UUID.nameUUIDFromBytes(("kingdomsatwar-showcase-lord-" + NAMES[index]).getBytes(StandardCharsets.UTF_8));
        return FakePlayerFactory.get(level, new GameProfile(id, NAMES[index]));
    }

    /** Ein Stadtbanner (beide Hälften), das Tuch zur Seite {@code facing}. */
    private static void bannerBlocks(ServerLevel level, BlockPos pos, Direction facing) {
        BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, facing);
        level.setBlock(pos, lower, Block.UPDATE_ALL);
        level.setBlock(pos.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** Ein Soldat, der an seiner Stelle Wache hält (Blick {@code yaw}). */
    private static SoldierEntity soldier(ServerLevel level, SoldierType type, net.minecraft.world.entity.player.Player owner, double x, double y,
            double z, float yaw) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        soldier.snapTo(x, y, z, yaw, 0.0f);
        soldier.setYHeadRot(yaw);
        soldier.setYBodyRot(yaw);
        soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(soldier.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        soldier.setOwner(owner);
        soldier.giveRandomName();
        level.addFreshEntity(soldier);
        soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
        return soldier;
    }

    /** Nur die Kandidaten in den Ebenen (dort stehen kaum Bäume) – gibt es keine, alle. */
    private static java.util.List<BlockPos> plains(ServerLevel level, java.util.List<BlockPos> candidates) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var resolver = generator.getBiomeSource().createUncachedResolver(random);
        java.util.List<BlockPos> open = new java.util.ArrayList<>();
        for (BlockPos c : candidates) {
            int surface = generator.getBaseHeight(c.getX(), c.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, random);
            var biome = resolver.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(c.getX()), net.minecraft.core.QuartPos.fromBlock(surface),
                    net.minecraft.core.QuartPos.fromBlock(c.getZ()));
            if (biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS)) {
                open.add(c);
            }
        }
        return open.isEmpty() ? candidates : open;
    }

    /** Hohes Gras und Blumen ringsum fort (sonst steht die Kamera mitten im Gras). */
    private static void trample(ServerLevel level, BlockPos at, int radius) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-radius, -1, -radius), at.offset(radius, 2, radius))) {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof net.minecraft.world.level.block.VegetationBlock || state.is(net.minecraft.tags.BlockTags.FLOWERS)) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Die Höhe des Bodens (das Land wird erst geladen). */
    private static int ground(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Große Titel (etwa das Land eines fremden Reichs auf dem Weg) und den Chat fort – die Zeile über der Leiste bleibt. */
    private static Step clearTitles() {
        return Step.once(minecraft -> {
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static Step press(int other, Action action) {
        return Step.once(minecraft -> ClientPacketDistributor.sendToServer(new TownActionPayload(BlockPos.containing(B[0], B[1], B[2]),
                TownActions.REALM, action.ordinal(), OTHERS[other].id().toString())));
    }

    static void lords(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("time set 1000"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(LordsShowcase::build));
        steps.add(Step.until(() -> B[3] != 0, 6000));

        // vor dem eigenen Banner (im Überlebensmodus: das Stadtfenster des Herrn)
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 900, 4, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 900, 2, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 20 * 900, 0, true, false));
        }));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, M[0], M[1] + 1.62, M[2], B[0] + 0.5, B[1] + 1.3, B[2] + 0.5)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));

        // 1. der Chat: der Herold ruft die Fehde gegen Ulrich aus, Ida will Vasallin werden, Mira bietet ein Bündnis an
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.hud(true));
        // bis der Server weiß, dass der Chat wieder an ist (sonst schickt er die Nachricht nicht)
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> PlayerRealms.act(player(level), mine, OTHERS[2].id(), Action.WAR)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> PlayerRealms.act(lord(level, 1), OTHERS[1], mine.id(), Action.FEALTY)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> PlayerRealms.act(lord(level, 0), OTHERS[0], mine.id(), Action.ALLIANCE)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> minecraft.gui.openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod.MESSAGE)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("reiche_angebot"));
        steps.add(Step.screen(minecraft -> null));

        // 2. das Stadtfenster, Reiter „Reiche“
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.server(level -> TownActions.open(player(level), mine, BlockPos.containing(B[0], B[1], B[2]))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TownScreen, 200));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                screen.selectTab(4);   // Reiche
            }
        }));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 0, 400)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("reiche_fenster"));

        // 3. der Tipp beim Annehmen von Idas Lehnseid (erste Zeile, linker Knopf)
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 73, -26)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 73, -26)));
        steps.add(Step.waitTicks(3));
        steps.add(Step.screenshot("reiche_knopf"));

        // 4. angenommen: Ida ist Vasallin (der Herold, „Lehnsherr“); dann Miras Bündnis
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 0, 400)));
        steps.add(press(1, Action.ACCEPT));
        steps.add(Step.waitTicks(30));
        steps.add(press(0, Action.ACCEPT));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("reiche_lehnseid"));
        steps.add(Step.screen(minecraft -> null));

        // 5. der Tribut der Vasallin (zwei Tage)
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.server(level -> {
            MinecraftServer server = level.getServer();
            LordBonds bonds = LordBonds.of(server);
            LordBonds.Fealty fealty = bonds.fealty(OTHERS[1].id());
            if (fealty != null) {
                fealty.setDue(2 * PlayerRealms.tribute(OTHERS[1]));
                bonds.save(server);
            }
            PlayerRealms.tick(server.overworld());
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("reiche_tribut"));

        // 6. die Fehde: Ulrichs Leute fallen ins Land, die eigenen Wachen stellen sich ihnen (von der Seite, im Kreativmodus: sie
        // greifen den Zuschauer nicht an)
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.item.ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.STEEL_SWORD.get()));
            FakePlayer ulrich = lord(level, 2);
            // die offenste Richtung (dort kommen Ulrichs Leute her)
            int bestScore = Integer.MAX_VALUE;
            for (int a = 0; a < 8; a++) {
                double dx = Math.cos(a * Math.PI / 4);
                double dz = Math.sin(a * Math.PI / 4);
                int x = (int) Math.floor(M[0] + dx * 14);
                int z = (int) Math.floor(M[2] + dz * 14);
                ground(level, x - 10, z - 10);
                ground(level, x + 10, z + 10);
                ground(level, x - 10, z + 10);
                ground(level, x + 10, z - 10);
                int score = DiplomacyShowcase.roughness(level, x, z);
                if (score < bestScore) {
                    bestScore = score;
                    F[0] = dx;
                    F[1] = dz;
                }
            }
            double ux = F[0];
            double uz = F[1];
            double vx = -uz;
            double vz = ux;
            float toward = (float) Math.toDegrees(Math.atan2(-ux, uz));
            float back = toward + 180.0f;
            SoldierType[] own = {SoldierType.SWORDSMAN, SoldierType.SPEARMAN, SoldierType.KNIGHT, SoldierType.SHIELDBEARER};
            SoldierType[] foes = {SoldierType.SWORDSMAN, SoldierType.MAN_AT_ARMS, SoldierType.SPEARMAN, SoldierType.SWORDSMAN};
            for (int i = 0; i < 4; i++) {
                double side = (i - 1.5) * 2.2;
                double ox = M[0] + ux * 6 + vx * side;
                double oz = M[2] + uz * 6 + vz * side;
                soldier(level, own[i], player, ox, ground(level, (int) Math.floor(ox), (int) Math.floor(oz)), oz, toward);
                double fx = M[0] + ux * 18 + vx * side;
                double fz = M[2] + uz * 18 + vz * side;
                SoldierEntity foe = soldier(level, foes[i], ulrich, fx, ground(level, (int) Math.floor(fx),
                        (int) Math.floor(fz)), fz, back);
                // Ulrichs Leute halten Stellung mitten im Land: so rücken sie vor
                foe.setMode(SoldierEntity.MODE_HOLD, BlockPos.containing(M[0] + ux * 11 + vx * side, M[1], M[2] + uz * 11 + vz * side));
            }
            F[2] = 1;
        }));
        steps.add(Step.until(() -> F[2] != 0, 200));
        // hinter den eigenen Leuten, etwas erhöht (über der eingeebneten Wiese ist immer Platz): vorn die Reihe, dahinter Ulrichs Leute
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, M[0] + F[0] * 0.5 - F[1] * 1.5, M[1] + 3.4, M[2] + F[1] * 0.5 + F[0] * 1.5,
                M[0] + F[0] * 13, M[1] + 2.0, M[2] + F[1] * 13)));
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot("reiche_fehde"));
        steps.add(Step.server(level -> {
            for (SoldierEntity soldier : level.getEntitiesOfClass(SoldierEntity.class,
                    new net.minecraft.world.phys.AABB(M[0] - 40, M[1] - 10, M[2] - 40, M[0] + 40, M[1] + 10, M[2] + 40))) {
                soldier.discard();
            }
        }));

        // 7. Feindesland: hinüber in Ulrichs Land (seine Wachen stehen am Banner)
        steps.add(Step.server(level -> player(level).setGameMode(GameType.SURVIVAL)));
        steps.add(Step.until(() -> Minecraft.getInstance().player != null && Minecraft.getInstance().player.tickCount > 700, 2400));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[3], L[4] + 1.62, L[5], L[0] + 0.5, L[1] + 1.4, L[2] + 0.5)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[6], L[7] + 1.62, L[8], L[0] + 0.5, L[1] + 1.2, L[2] + 0.5)));
        steps.add(Step.waitTicks(44));
        steps.add(clearTitles());
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("reiche_feindesland"));

        // 8. verbündetes Land: bei Konrad
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[12], L[13] + 1.62, L[14], L[9] + 0.5, L[10] + 1.4, L[11] + 0.5)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[15], L[16] + 1.62, L[17], L[9] + 0.5, L[10] + 1.2, L[11] + 0.5)));
        steps.add(Step.waitTicks(44));
        steps.add(clearTitles());
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("reiche_verbuendet"));

        // 9. /kaw reich: wie die Reiche zum eigenen stehen
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, M[0], M[1] + 1.62, M[2], B[0] + 0.5, B[1] + 1.3, B[2] + 0.5)));
        steps.add(Step.waitTicks(30));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.command("kaw reich"));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> minecraft.gui.openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod.MESSAGE)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("reiche_befehl"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
    }

    /** Die eigene Wiese mit Banner, die Siedlungen der anderen fünf (Ulrichs und Konrads mit Banner und Wachen), das Bündnis mit Konrad. */
    private static void build(ServerLevel level) {
        MinecraftServer server = level.getServer();
        BlockPos origin = new BlockPos(-22000, 80, -6000);
        var found = level.findClosestBiome3d(h -> h.is(Biomes.PLAINS), origin, 6400, 32, 24);
        BlockPos near = found == null ? origin : found.getFirst();
        // die ebenste trockene Gegend in der Nähe (dort die eigene Wiese)
        java.util.List<BlockPos> candidates = new java.util.ArrayList<>();
        for (int dx = -160; dx <= 160; dx += 80) {
            for (int dz = -160; dz <= 160; dz += 80) {
                candidates.add(near.offset(dx, 0, dz));
            }
        }
        BlockPos center = DiplomacyShowcase.flattest(level, plains(level, candidates));
        DiplomacyShowcase.meadow(level, center, 0, M);
        ServerPlayer player = player(level);
        // das eigene Banner vor dem Platz, das Tuch zum Betrachter
        BlockPos banner = BlockPos.containing(M[0] + M[4] * 4, M[1], M[2] + M[5] * 4);
        bannerBlocks(level, banner, Direction.getApproximateNearest(-M[4], 0, -M[5]));
        TownManager.FoundResult result = TownManager.placeBanner(player, level, banner);
        mine = Towns.of(server).byOwner(player.getUUID());
        if (mine != null) {
            TownManager.rename(player, mine, "Falkenstein");
        }
        // die Länder von Ulrich und Konrad (je mit Banner und Wachen): die ebensten trockenen Ebenen ringsum, 200 bis 340 Blöcke fort
        // und weit genug voneinander; die übrigen Reiche weit fort
        java.util.List<BlockPos> ring = new java.util.ArrayList<>();
        for (int a = 0; a < 16; a++) {
            for (int far = 200; far <= 340; far += 70) {
                ring.add(new BlockPos((int) Math.floor(M[0] + Math.cos(a * Math.PI / 8) * far), 64, (int) Math.floor(M[2] + Math.sin(a * Math.PI / 8) * far)));
            }
        }
        java.util.List<BlockPos> open = plains(level, ring);
        BlockPos ulrichSite = DiplomacyShowcase.flattest(level, open);
        java.util.List<BlockPos> apart = open.stream().filter(p -> p.distSqr(ulrichSite) > 280.0 * 280.0).toList();
        BlockPos konradSite = DiplomacyShowcase.flattest(level, apart.isEmpty() ? open : apart);
        long time = level.getGameTime();
        int[][] at = {{0, 1100}, {0, -1100}, {260, 0}, {-260, 0}, {1100, 0}};
        for (int i = 0; i < NAMES.length; i++) {
            BlockPos pos = new BlockPos((int) Math.floor(M[0]) + at[i][0], 64, (int) Math.floor(M[2]) + at[i][1]);
            FakePlayer lord = lord(level, i);
            if (i == 2 || i == 3) {
                double[] spot = new double[8];
                DiplomacyShowcase.meadow(level, i == 2 ? ulrichSite : konradSite, 0, spot);
                pos = BlockPos.containing(spot[0], spot[1], spot[2]);
                int off = i == 2 ? 0 : 9;
                // der Weg hinein: von der eigenen Wiese her (draußen 44, drinnen 20 Blöcke vom Banner)
                double dx = M[0] - pos.getX();
                double dz = M[2] - pos.getZ();
                double length = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
                dx /= length;
                dz /= length;
                L[off] = pos.getX();
                L[off + 1] = pos.getY();
                L[off + 2] = pos.getZ();
                for (int k = 0; k < 2; k++) {
                    double far = k == 0 ? 44.0 : 20.0;
                    double px = pos.getX() + 0.5 + dx * far;
                    double pz = pos.getZ() + 0.5 + dz * far;
                    L[off + 3 + 3 * k] = px;
                    L[off + 4 + 3 * k] = ground(level, (int) Math.floor(px), (int) Math.floor(pz));
                    L[off + 5 + 3 * k] = pz;
                    trample(level, BlockPos.containing(px, L[off + 4 + 3 * k], pz), 4);
                }
                bannerBlocks(level, pos, Direction.getApproximateNearest(dx, 0, dz));
                // seine Wachen beim Banner, zum Weg gewandt
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                SoldierType[] guards = i == 2 ? new SoldierType[] {SoldierType.SWORDSMAN, SoldierType.SPEARMAN, SoldierType.SHIELDBEARER}
                        : new SoldierType[] {SoldierType.ARCHER, SoldierType.KNIGHT};
                for (int g = 0; g < guards.length; g++) {
                    double side = (g - (guards.length - 1) / 2.0) * 2.4;
                    double gx = pos.getX() + 0.5 + dx * 4 - dz * side;
                    double gz = pos.getZ() + 0.5 + dz * 4 + dx * side;
                    soldier(level, guards[g], lord, gx, ground(level, (int) Math.floor(gx),
                            (int) Math.floor(gz)), gz, yaw);
                }
            }
            Town town = Town.found(lord.getUUID(), NAMES[i], TOWNS[i], Level.OVERWORLD, pos, time);
            Towns.of(server).add(town);
            OTHERS[i] = town;
        }
        Towns.of(server).save(server);
        // mit Konrad ist der Spieler schon verbündet
        if (mine != null) {
            LordBonds bonds = LordBonds.of(server);
            bonds.set(mine.id(), OTHERS[3].id(), LordBonds.Kind.ALLIANCE, time);
            bonds.save(server);
        }
        B[0] = banner.getX();
        B[1] = banner.getY();
        B[2] = banner.getZ();
        B[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Falkenstein ({}) bei {}, Rabeneck bei {} {} {}, Eichwald bei {} {} {}", result, banner, L[0], L[1], L[2],
                L[9], L[10], L[11]);
    }
}
