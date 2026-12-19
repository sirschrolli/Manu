package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.army.EnvoyScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.item.ParoleItem;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenEnvoyPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastleDesign;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung „Verhandeln“ (3.0.2, {@code verhandeln}): eine Burg auf einer Wiese mit dem Gesandten im Thronsaal; sein Fenster im
 * Krieg, nach dem Frieden und im Bündnis; die weiße Fahne (von außen und aus eigener Sicht); ein Ritter, der sich ergibt, und sein
 * Ehrenwort; der Austausch gegen einen eigenen Gefangenen; die Waffenhilfe, die dem Spieler folgt.
 */
final class DiplomacyShowcase {
    private DiplomacyShowcase() {}

    /** 0..2 Mitte der Burg, 3 fertig, 4..6 Gesandter (Füße), 7..9 Auge im Saal, 10..12 Blick im Saal. */
    private static final double[] C = new double[13];
    private static @Nullable RealmCastlePiece piece;
    private static @Nullable Realm realm;

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Die Kamera an (Auge) mit Blick auf (Ziel); die Füße stehen 1,62 unter dem Auge. */
    static void look(Minecraft minecraft, double ex, double ey, double ez, double tx, double ty, double tz) {
        double lx = tx - ex;
        double ly = ty - ey;
        double lz = tz - ez;
        float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
        minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in minecraft:overworld run tp @s %.2f %.2f %.2f %.1f %.1f",
                ex, ey - 1.62, ez, yaw, pitch));
    }

    private static @Nullable RealmEnvoyEntity envoy(ServerLevel level) {
        if (piece == null) {
            return null;
        }
        List<RealmEnvoyEntity> envoys = level.getEntitiesOfClass(RealmEnvoyEntity.class, AABB.of(piece.getBoundingBox()));
        return envoys.isEmpty() ? null : envoys.getFirst();
    }

    /** Das Fenster des Gesandten öffnen (wie ein Rechtsklick auf ihn). */
    private static Step openEnvoy() {
        return Step.server(level -> {
            RealmEnvoyEntity envoy = envoy(level);
            if (envoy != null) {
                ModNetwork.send(player(level), OpenEnvoyPayload.of(level, player(level), envoy, null, false));
            }
        });
    }

    /**
     * Titel und Chat leeren: Die Vorführburg steht im Land eines Nachbarreichs – dessen Grenztitel und Kunde sollen nicht hinter dem
     * Fenster durchscheinen (in einer echten Welt steht jede Burg im Land ihres eigenen Reichs).
     */
    static Step quiet() {
        return Step.once(minecraft -> {
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static Step press(String offer) {
        return Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof EnvoyScreen screen && !screen.press(offer)) {
                KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: Angebot {} geht nicht", offer);
            }
        });
    }

    /**
     * Eine ebene Wiese neben der Burg (für die Waffenhilfe und den Ritter, der sich ergibt): ringsum die flachste trockene Stelle
     * ohne Bäume; dort ein Stück von 13 × 13 Blöcken eingeebnet und das hohe Gras niedergetreten (sonst verschwindet darin, wer
     * kniet). In {@code out}: 0..2 die Mitte (Füße), 3 fertig, 4..5 die Richtung von der Burg weg, 6..7 quer dazu.
     */
    static void meadow(ServerLevel level, BlockPos castle, int reach, double[] out) {
        // erst das Land laden (sonst kennt die Höhenkarte es nicht)
        int span = reach + 34 + 10;
        for (int cx = (castle.getX() - span) >> 4; cx <= (castle.getX() + span) >> 4; cx++) {
            for (int cz = (castle.getZ() - span) >> 4; cz <= (castle.getZ() + span) >> 4; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        int bestX = castle.getX() + reach + 18;
        int bestZ = castle.getZ() + 6;
        int bestScore = Integer.MAX_VALUE;
        for (int ring = reach + 14; ring <= reach + 34; ring += 5) {
            for (int a = 0; a < 24; a++) {
                double angle = a * Math.PI * 2.0 / 24.0;
                int x = castle.getX() + (int) Math.round(Math.cos(angle) * ring);
                int z = castle.getZ() + (int) Math.round(Math.sin(angle) * ring);
                int score = roughness(level, x, z);
                if (score < bestScore) {
                    bestScore = score;
                    bestX = x;
                    bestZ = z;
                }
            }
        }
        // auf die häufigste Höhe einebnen
        java.util.Map<Integer, Integer> heights = new java.util.HashMap<>();
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                heights.merge(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bestX + dx, bestZ + dz), 1, Integer::sum);
            }
        }
        int y = heights.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).orElseThrow().getKey();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var grass = net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState();
        var dirt = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                int x = bestX + dx;
                int z = bestZ + dz;
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                for (int yy = y; yy < h; yy++) {
                    level.setBlock(new BlockPos(x, yy, z), air, flags);
                }
                for (int yy = h; yy < y - 1; yy++) {
                    level.setBlock(new BlockPos(x, yy, z), dirt, flags);
                }
                level.setBlock(new BlockPos(x, y - 1, z), grass, flags);
            }
        }
        // das Gras niedergetreten (beide Hälften hoher Pflanzen)
        for (BlockPos pos : BlockPos.betweenClosed(bestX - 9, y - 1, bestZ - 9, bestX + 9, y + 2, bestZ + 9)) {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof net.minecraft.world.level.block.VegetationBlock || state.is(net.minecraft.tags.BlockTags.FLOWERS)) {
                level.setBlock(pos, air, flags);
            }
        }
        double ux = bestX + 0.5 - castle.getX();
        double uz = bestZ + 0.5 - castle.getZ();
        double length = Math.max(1.0, Math.sqrt(ux * ux + uz * uz));
        out[0] = bestX + 0.5;
        out[1] = y;
        out[2] = bestZ + 0.5;
        out[4] = ux / length;
        out[5] = uz / length;
        out[6] = -out[5];
        out[7] = out[4];
        out[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Wiese bei {} {} {} (Unebenheit {})", bestX, y, bestZ, bestScore);
    }

    /**
     * Unter den Kandidaten die trockenste, ebenste Gegend (nach dem Gelände, wie es entsteht – schnell, ohne etwas zu laden): je 7 × 7
     * Punkte im Abstand von 8 Blöcken; Wasser zählt schwer.
     */
    static BlockPos flattest(ServerLevel level, List<BlockPos> candidates) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        BlockPos best = candidates.getFirst();
        int bestScore = Integer.MAX_VALUE;
        for (BlockPos c : candidates) {
            int min = Integer.MAX_VALUE;
            int max = Integer.MIN_VALUE;
            int water = 0;
            for (int dx = -24; dx <= 24; dx += 8) {
                for (int dz = -24; dz <= 24; dz += 8) {
                    int floor = generator.getBaseHeight(c.getX() + dx, c.getZ() + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    int surface = generator.getBaseHeight(c.getX() + dx, c.getZ() + dz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                    if (surface > floor) {
                        water++;
                    }
                    min = Math.min(min, floor);
                    max = Math.max(max, floor);
                }
            }
            int score = (max - min) * 2 + water * 25;
            if (score < bestScore) {
                bestScore = score;
                best = c;
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Flachste Gegend bei {} (Wert {})", best, bestScore);
        return best;
    }

    /** Kann hier jemand stehen (Füße und Kopf frei, darunter fester Boden)? */
    static boolean free(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty();
    }

    /** Wie uneben eine Stelle ist (Höhenunterschied, Bäume, Wasser, kein Gras): 0 ist eine ebene Wiese. */
    static int roughness(ServerLevel level, int x, int z) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        int penalty = 0;
        for (int dx = -8; dx <= 8; dx += 2) {
            for (int dz = -8; dz <= 8; dz += 2) {
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
                min = Math.min(min, h);
                max = Math.max(max, h);
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) > h) {
                    penalty += 3;   // Laub darüber: ein Baum
                }
                BlockPos ground = new BlockPos(x + dx, h - 1, z + dz);
                if (!level.getFluidState(ground).isEmpty()) {
                    penalty += 50;
                } else if (!level.getBlockState(ground).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) {
                    penalty += 1;
                }
            }
        }
        return (max - min) * 10 + penalty;
    }

    static void diplomacy(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(DiplomacyShowcase::build));
        steps.add(Step.until(() -> C[3] != 0, 6000));

        // 1. der Hof: Herrscher, Ritter und daneben der Gesandte
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> look(minecraft, C[7], C[8], C[9], C[10], C[11], C[12])));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(1500));
        // bis die Leute im Saal beim Spiel angekommen sind
        steps.add(Step.until(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) {
                return false;
            }
            for (var entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof RealmEnvoyEntity) {
                    return true;
                }
            }
            return false;
        }, 400));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("hof"));
        // 2. der Gesandte aus der Nähe (von vorn, ein wenig zum Herrscher hin – rechts steht ein Ritter)
        steps.add(Step.once(minecraft -> look(minecraft, C[4] + 0.5 - 0.5, C[5] + 1.7, C[6] + 0.5 + 2.0, C[4] + 0.5, C[5] + 1.45, C[6] + 0.5)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("gesandter"));

        // 3. im Krieg: unter der weißen Fahne zum Gesandten, sein Fenster
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("effect give @s minecraft:resistance 900 4 true"));
        steps.add(Step.command("effect give @s minecraft:regeneration 900 2 true"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            // gleich hier auf dem Server, in dieser Reihenfolge: Befehle kommen erst später an – „item replace“ überschriebe
            // sonst womöglich die Goldmünzen in der Hand, und im Zuschauermodus fiele das Geld zu Boden
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BANNER.pick(DyeColor.WHITE)));
            Coins.give(player, 600);
            Diplomacy.war(level, realm, player.getUUID());
            // das Reich hat ein Drittel seiner Besatzung verloren (dafür ist der Frieden billiger)
            RealmState state = RealmState.of(level);
            int garrison = piece.plan().garrison(realm).size();
            for (int i = 0; i < garrison / 3; i++) {
                state.warriorFallen(realm);
            }
            state.save(level);
        }));
        steps.add(Step.once(minecraft -> look(minecraft, C[4] + 0.5, C[5] + 1.62, C[6] + 0.5 + 2.6, C[4] + 0.5, C[5] + 1.5, C[6] + 0.5)));
        steps.add(Step.waitTicks(30));
        steps.add(quiet());
        steps.add(Step.hud(true));
        steps.add(openEnvoy());
        steps.add(Step.waitTicks(20));
        steps.add(quiet());
        steps.add(Step.screenshot("fenster_krieg"));
        // 4. Frieden geschlossen: das Fenster zeigt Handelsvertrag und Bündnis
        steps.add(press("peace"));
        steps.add(Step.waitTicks(12));
        steps.add(quiet());
        steps.add(Step.screenshot("fenster_frieden"));
        // 5. Handelsvertrag, drei Tage später das Bündnis
        steps.add(press("trade"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> RealmState.of(level).pact(realm, player(level).getUUID()).setSince(level.getGameTime() - Diplomacy.ALLIANCE_AFTER)));
        steps.add(openEnvoy());
        steps.add(Step.waitTicks(10));
        steps.add(press("alliance"));
        steps.add(Step.waitTicks(12));
        steps.add(quiet());
        steps.add(Step.screenshot("fenster_buendnis"));
        // 6. die Waffenhilfe ruft man im Bündnis
        steps.add(press("aid"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.hud(false));

        // 7. die Waffenhilfe folgt dem Spieler hinaus auf die Wiese
        // meadow: 0..2 Mitte (Füße), 3 fertig, 4..5 Richtung von der Burg weg (u), 6..7 quer dazu (v)
        double[] meadow = new double[8];
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:iron_sword"));
        steps.add(Step.server(level -> meadow(level, BlockPos.containing(C[0], C[1], C[2]), piece.plan().reach(), meadow)));
        steps.add(Step.until(() -> meadow[3] != 0, 200));
        // der Spieler blickt von der Burg weg (die Kamera von vorn sieht sie dann hinter ihm)
        steps.add(Step.once(minecraft -> look(minecraft, meadow[0], meadow[1] + 1.62, meadow[2],
                meadow[0] + meadow[4] * 10 - meadow[6] * 2, meadow[1] + 1.4, meadow[2] + meadow[5] * 10 - meadow[7] * 2)));
        steps.add(Step.waitTicks(80));
        // die Waffenhilfe hinter ihm, als zöge sie mit ihm
        steps.add(Step.server(level -> {
            List<RealmWarriorEntity> aid = level.getEntitiesOfClass(RealmWarriorEntity.class, player(level).getBoundingBox().inflate(64.0),
                    w -> w.escortOf() != null);
            double[][] slots = {{-2.2, -1.6}, {-2.2, 1.6}, {-4.0, -0.6}, {-4.0, 1.0}};
            float yaw = (float) Math.toDegrees(Math.atan2(-meadow[4], meadow[5]));
            for (int i = 0; i < aid.size() && i < slots.length; i++) {
                RealmWarriorEntity warrior = aid.get(i);
                double x = meadow[0] + meadow[4] * slots[i][0] + meadow[6] * slots[i][1];
                double z = meadow[2] + meadow[5] * slots[i][0] + meadow[7] * slots[i][1];
                warrior.snapTo(x, meadow[1], z, yaw, 0.0f);
                warrior.setYHeadRot(yaw);
                warrior.setYBodyRot(yaw);
                warrior.getNavigation().stop();
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Waffenhilfe: {} Krieger", aid.size());
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("waffenhilfe"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.server(level -> {
            for (RealmWarriorEntity warrior : level.getEntitiesOfClass(RealmWarriorEntity.class, player(level).getBoundingBox().inflate(48.0),
                    w -> w.escortOf() != null)) {
                warrior.discard();
            }
        }));

        // 8. die weiße Fahne: Krieg, und doch greift niemand an – im Hof der Burg, von vorn und aus eigener Sicht
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:white_banner"));
        steps.add(Step.server(level -> {
            // Krieg (für die Vorführung ohne Wortbruch: die Waffenruhe ist lange vorbei)
            RealmState state = RealmState.of(level);
            RealmState.Pact pact = state.pact(realm, player(level).getUUID());
            pact.setTreaty(RealmState.Treaty.NONE);
            pact.setPeaceAt(-1L);
            state.declareWar(realm, player(level).getUUID());
            state.save(level);
        }));
        steps.add(Step.once(minecraft -> {
            double cx = C[0];
            double cz = C[2];
            look(minecraft, cx + 1.5, C[1] + 1 + 1.62, cz + 9.5, cx + 1.5, C[1] + 2.4, cz - 4);
        }));
        steps.add(Step.waitTicks(60));
        // eine Wache tritt ans Tor, neben ihn, und lässt ihn gewähren – von vorn (die Kamera steht im Hof, hinten das Tor)
        RealmWarriorEntity[] gateGuard = new RealmWarriorEntity[1];
        steps.add(Step.server(level -> {
            double sx = C[0] + 1.5;
            double sy = C[1] + 1;
            double sz = C[2] + 9.5;
            RealmWarriorEntity guard = null;
            double best = Double.MAX_VALUE;
            for (RealmWarriorEntity w : level.getEntitiesOfClass(RealmWarriorEntity.class, AABB.of(piece.getBoundingBox()).inflate(8.0),
                    w -> w.isAlive() && w.escortOf() == null && !w.role().ranged() && w.role() != WarriorRole.LORD)) {
                double d = w.distanceToSqr(sx, sy, sz);
                if (d < best) {
                    best = d;
                    guard = w;
                }
            }
            if (guard == null) {
                KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: keine Wache für die weiße Fahne");
                return;
            }
            // neben ihn, ein wenig zum Tor hin (die erste freie Stelle)
            double[][] spots = {{-2.0, 0.6}, {2.0, 0.6}, {-1.3, 1.8}, {1.3, 1.8}, {-2.4, -0.6}, {2.4, -0.6}};
            for (double[] spot : spots) {
                double x = sx + spot[0];
                double z = sz + spot[1];
                if (free(level, BlockPos.containing(x, sy, z))) {
                    float yaw = (float) Math.toDegrees(Math.atan2(-(sx - x), sz - z));
                    guard.setNoAi(true);
                    guard.snapTo(x, sy, z, yaw, 0.0f);
                    guard.setYHeadRot(yaw);
                    guard.setYBodyRot(yaw);
                    gateGuard[0] = guard;
                    break;
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Weiße Fahne: {} am Tor", gateGuard[0] == null ? "niemand" : guard.role().id());
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("weisse_fahne"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.server(level -> {
            if (gateGuard[0] != null) {
                gateGuard[0].setNoAi(false);
            }
        }));
        // aus eigener Sicht vom Tor über den Hof: die Wachen stehen und lassen ihn gewähren
        steps.add(Step.once(minecraft -> look(minecraft, C[0] + 1.5, C[1] + 1 + 1.62, C[2] + 9.5, C[0] + 1.5, C[1] + 2.4, C[2] - 4)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> ShowcaseRunner.bareHud = true));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("weisse_fahne_hand"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.bareHud = false));
        steps.add(Step.hud(false));

        // 9. ein Ritter ergibt sich (draußen auf der Wiese): er kniet zum Spieler hin, die Kamera tritt dann ein Stück zur Seite
        RealmWarriorEntity[] knight = new RealmWarriorEntity[1];
        double[] kneel = new double[3];
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:steel_sword"));
        steps.add(Step.once(minecraft -> {
            kneel[0] = meadow[0] + meadow[4] * 3.0;
            kneel[1] = meadow[1];
            kneel[2] = meadow[2] + meadow[5] * 3.0;
            look(minecraft, meadow[0], meadow[1] + 1.62, meadow[2], kneel[0], meadow[1] + 0.8, kneel[2]);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> {
            RealmWarriorEntity k = ModEntities.REALM_WARRIORS.get(WarriorRole.KNIGHT).get().create(level, EntitySpawnReason.EVENT);
            if (k == null) {
                return;
            }
            float yaw = (float) Math.toDegrees(Math.atan2(meadow[4], -meadow[5]));
            k.setRealm(realm);
            k.snapTo(kneel[0], kneel[1], kneel[2], yaw, 0.0f);
            k.setYHeadRot(yaw);
            k.setYBodyRot(yaw);
            k.finalizeSpawn(level, level.getCurrentDifficultyAt(k.blockPosition()), EntitySpawnReason.EVENT, null);
            k.setNoAi(false);
            level.addFreshEntity(k);
            knight[0] = k;
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.server(level -> {
            if (knight[0] != null) {
                knight[0].yieldTo(level, player(level));
            }
        }));
        steps.add(Step.waitTicks(2));
        // schräg von der Seite (60°), damit man sieht, wie er kniet
        steps.add(Step.once(minecraft -> {
            double angle = Math.toRadians(60.0);
            double dx = -meadow[4] * Math.cos(angle) + meadow[6] * Math.sin(angle);
            double dz = -meadow[5] * Math.cos(angle) + meadow[7] * Math.sin(angle);
            look(minecraft, kneel[0] + dx * 3.3, kneel[1] + 1.62, kneel[2] + dz * 3.3, kneel[0], kneel[1] + 0.75, kneel[2]);
        }));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("ritter_ergibt_sich"));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(70));

        // 10. das Ehrenwort im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            // oben links im Inventar (der Tipp verdeckt so nicht die Schnellleiste)
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack.is(io.github.sirschrolli.kingdomsatwar.registry.Envoys.PAROLE.get())) {
                    player.getInventory().setItem(i, ItemStack.EMPTY);
                    player.getInventory().setItem(9, stack);
                    break;
                }
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 8, -83 + 84 + 8)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 8, -83 + 84 + 8)));
        steps.add(Step.waitTicks(3));
        steps.add(Step.screenshot("ehrenwort"));
        steps.add(Step.screen(minecraft -> null));

        // 11. Gefangenenaustausch: ein eigener Soldat ist in Haft – das Ehrenwort holt ihn zurück
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (soldier == null) {
                return;
            }
            soldier.snapTo(meadow[0], meadow[1], meadow[2] + 3);
            soldier.setOwner(player);
            soldier.giveRandomName();
            soldier.setRank(1);
            level.addFreshEntity(soldier);
            Diplomacy.imprison(level, soldier, realm);
            // für das Fenster: Frieden (unter der weißen Fahne ginge es auch), und das Reich verhandelt wieder
            RealmState state = RealmState.of(level);
            state.makePeace(realm, player.getUUID());
            RealmState.Pact pact = state.pact(realm, player.getUUID());
            pact.setRefuseUntil(0L);
            pact.setFaithlessUntil(0L);
            state.save(level);
        }));
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:white_banner"));
        steps.add(Step.once(minecraft -> look(minecraft, C[4] + 0.5, C[5] + 1.62, C[6] + 0.5 + 2.6, C[4] + 0.5, C[5] + 1.5, C[6] + 0.5)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(true));
        steps.add(openEnvoy());
        steps.add(Step.waitTicks(15));
        steps.add(quiet());
        steps.add(Step.screenshot("fenster_gefangene"));
        steps.add(press("exchange"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.hud(false));
        // wieder draußen auf der Wiese: der Freigelassene kommt aus der Burg zu seinem Herrn und salutiert
        steps.add(Step.once(minecraft -> look(minecraft, meadow[0], meadow[1] + 1.62, meadow[2],
                meadow[0] - meadow[4] * 2.6 + meadow[6] * 0.3, meadow[1] + 1.0, meadow[2] - meadow[5] * 2.6 + meadow[7] * 0.3)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            List<SoldierEntity> freed = level.getEntitiesOfClass(SoldierEntity.class, player.getBoundingBox().inflate(48.0),
                    s -> player.getUUID().equals(s.getOwnerId()));
            if (freed.isEmpty()) {
                KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: kein Freigelassener");
                return;
            }
            SoldierEntity soldier = freed.getFirst();
            double x = meadow[0] - meadow[4] * 2.6 + meadow[6] * 0.3;
            double z = meadow[2] - meadow[5] * 2.6 + meadow[7] * 0.3;
            float yaw = (float) Math.toDegrees(Math.atan2(-(meadow[0] - x), meadow[2] - z));
            soldier.setMode(SoldierEntity.MODE_HOLD, BlockPos.containing(x, meadow[1], z));
            soldier.snapTo(x, meadow[1], z, yaw, 0.0f);
            soldier.setYHeadRot(yaw);
            soldier.setYBodyRot(yaw);
            soldier.getNavigation().stop();
            soldier.salute();
        }));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("freigelassen"));
        steps.add(Step.command("gamemode creative"));
    }

    /** Eine Wiese suchen und die Burg eines kleineren Reichs darauf bauen (mit Besatzung und Gesandtem). */
    private static void build(ServerLevel level) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var resolver = generator.getBiomeSource().createUncachedResolver(random);
        BlockPos origin = new BlockPos(-14000, 80, 14000);
        var found = level.findClosestBiome3d(h -> h.is(Biomes.PLAINS), origin, 6400, 32, 24);
        BlockPos near = found == null ? origin : found.getFirst();
        int half = 36;
        int[] best = {near.getX(), near.getZ()};
        int bestRelief = Integer.MAX_VALUE;
        for (int r = 0; r <= 720 && bestRelief > 3; r += 24) {
            int count = Math.max(1, r / 12);
            for (int a = 0; a < count; a++) {
                double ang = a * Math.PI * 2 / count;
                int x = near.getX() + (int) Math.round(Math.cos(ang) * r);
                int z = near.getZ() + (int) Math.round(Math.sin(ang) * r);
                int surface0 = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                Holder<Biome> biome = resolver.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(surface0), QuartPos.fromBlock(z));
                if (!biome.is(Biomes.PLAINS)) {
                    continue;
                }
                int min = Integer.MAX_VALUE;
                int max = Integer.MIN_VALUE;
                boolean water = false;
                for (int dx = -half; dx <= half; dx += half / 3) {
                    for (int dz = -half; dz <= half; dz += half / 3) {
                        int floor = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                        int surface = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                        water |= surface > floor;
                        min = Math.min(min, floor);
                        max = Math.max(max, floor);
                    }
                }
                if (!water && max - min < bestRelief) {
                    bestRelief = max - min;
                    best = new int[] {x, z};
                }
            }
        }
        int x = best[0];
        int z = best[1];
        int floor = Math.max(generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random) - 1, generator.getSeaLevel() + 1);
        // ein Reich mit einer Burg (nicht zu klein) in einem kräftigen Blau
        Realm chosen = null;
        for (long s = 1; s < 6000 && chosen == null; s++) {
            Realm r = Realm.lesser(55, -55, s * 0x9E3779B1L);
            if (r.seat() == Realm.Seat.CASTLE && r.field() == DyeColor.BLUE && !r.has(Realm.Trait.UNDERMANNED)) {
                chosen = r;
            }
        }
        if (chosen == null) {
            chosen = Realm.lesser(55, -55, 1L);
        }
        realm = chosen;
        BlockPos center = new BlockPos(x, floor, z);
        RealmCastlePiece castle = new RealmCastlePiece(chosen, center, Rotation.NONE, 302L, CastleStyle.Climate.TEMPERATE);
        piece = castle;
        BoundingBox box = castle.getBoundingBox();
        for (int cx = (box.minX() >> 4) - 2; cx <= (box.maxX() >> 4) + 2; cx++) {
            for (int cz = (box.minZ() >> 4) - 2; cz <= (box.maxZ() >> 4) + 2; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                BoundingBox chunkBox = new BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15, level.getMaxY(), (cz << 4) + 15);
                castle.postProcess(level, level.structureManager(), generator, RandomSource.create(1), chunkBox, new ChunkPos(cx, cz), center);
            }
        }
        BlockPos envoy = castle.world(castle.plan().envoy());
        C[0] = x + 0.5;
        C[1] = floor;
        C[2] = z + 0.5;
        C[4] = envoy.getX();
        C[5] = envoy.getY();
        C[6] = envoy.getZ();
        if (castle.plan() instanceof CastleDesign design) {
            // im Saal vom Eingang her auf den Thron (eigene Koordinaten = Welt, die Burg ist nicht gedreht)
            double hall = floor + design.hallFloor() + 1;
            C[7] = x + design.keepX() + 0.5 - 1.5;
            C[8] = hall + 2.2;
            C[9] = z + design.keepSouth() - 0.7;
            C[10] = x + design.keepX() + 0.5;
            C[11] = hall + 1.4;
            C[12] = z + design.keepNorth() + 2.5;
        }
        C[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Burg von {} ({}) bei {}, Gesandter bei {}, Gesandte: {}", chosen.displayName().getString(), chosen.id(),
                center, envoy, level.getEntitiesOfClass(RealmEnvoyEntity.class, AABB.of(box)).size());
    }
}
