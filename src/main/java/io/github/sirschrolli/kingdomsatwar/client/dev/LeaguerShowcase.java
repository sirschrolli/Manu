package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.army.LeaguerScreen;
import io.github.sirschrolli.kingdomsatwar.client.army.TermsScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.network.LeaguerViewPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenTermsPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguer;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.LeaguerTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.Deque;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Die Belagerung im Bild (seit 2.0, Teil 10): das Lager vor der Burg, ein Nachschubzug, der Ausfall in der Nacht, die weiße Fahne – und die beiden Fenster. */
final class LeaguerShowcase {
    static final int OX = 9000;
    static final int OZ = 9000;
    /** Die Mitte des Lagers und der Burg (von OX/OZ aus nach Süden gezählt). */
    private static final int CAMP = 36;
    static final int CASTLE = -44;

    private LeaguerShowcase() {}

    static void land(Deque<Step> steps, int[] y, Realm realm, RealmCastlePiece[] piece, int time) {
        land(steps, y, realm, piece, time, true);
    }

    static void land(Deque<Step> steps, int[] y, Realm realm, RealmCastlePiece[] piece, int time, boolean tents) {
        boolean[] ready = {false};
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(11);
            minecraft.options.gamma().set(0.6);
            minecraft.options.fov().set(55);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "difficulty normal", "gamerule advance_time false", "time set " + time, "weather clear",
                "gamerule show_advancement_messages false", "gamemode spectator", "tp @s " + OX + " 100 " + OZ}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            Leaguers.reset(level);
            int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, OX, OZ);
            RandomSource random = RandomSource.create(11L);
            for (int x = -112; x <= 112; x++) {
                for (int z = -112; z <= 112; z++) {
                    double r = Math.hypot(x, z);
                    int h = (int) Math.round(Math.max(0.0, (r - 82.0) / 6.0) + (Math.abs(x) > 52 || z > 60 ? 0.8 * Math.sin(x / 13.0) * Math.cos(z / 17.0) : 0.0) + 0.9);
                    BlockPos foot = new BlockPos(OX + x, base - 1, OZ + z);
                    for (int i = -2; i < h; i++) {
                        level.setBlock(foot.above(i), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    level.setBlock(foot.above(h), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    int plant = random.nextInt(100);
                    boolean camp = tents && Math.abs(x) < 24 && Math.abs(z - CAMP) < 14;
                    if (plant < 16 && !camp) {
                        level.setBlock(foot.above(h + 1), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (plant < 18 && !camp) {
                        level.setBlock(foot.above(h + 1), (plant == 16 ? Blocks.OXEYE_DAISY : Blocks.AZURE_BLUET).defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            y[0] = base + 1;
            for (int x = -128; x < 128; x += 32) {
                for (int z = -128; z < 128; z += 32) {
                    level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                            "fillbiome " + (OX + x) + " " + (base - 8) + " " + (OZ + z) + " " + (OX + x + 31) + " " + (base + 23) + " " + (OZ + z + 31) + " minecraft:meadow");
                }
            }
            // die Burg im Norden, das Tor nach Süden zum Lager hin
            BlockPos center = new BlockPos(OX, base, OZ + CASTLE);
            RealmCastlePiece castle = new RealmCastlePiece(realm, center, Rotation.NONE, 302L, CastleStyle.Climate.TEMPERATE);
            piece[0] = castle;
            BoundingBox box = castle.getBoundingBox();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    level.getChunk(cx, cz);
                    BoundingBox chunkBox = new BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15, level.getMaxY(), (cz << 4) + 15);
                    castle.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(1), chunkBox, new ChunkPos(cx, cz), center);
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Burg {}: {} bis {}", realm.id(), box.minX() - OX + "/" + (box.minZ() - OZ), box.maxX() - OX + "/" + (box.maxZ() - OZ));
            if (tents) {
                camp(level, y[0]);
            }
            ready[0] = true;
        }));
        steps.add(Step.until(() -> ready[0], 6000));
        steps.add(Step.waitTicks(20));
    }

    private static BlockPos at(int y, int x, int z) {
        return new BlockPos(OX + x, y, OZ + z);
    }

    private static BlockPos table(int y) {
        return at(y, 0, CAMP - 9);
    }

    /** Das Lager: zwei Reihen Zelte, der Feldherrentisch zur Burg hin, Feuer, Laternen, Banner – und hinter Schanzkörben die Geschütze. */
    private static void camp(ServerLevel level, int y) {
        RandomSource random = RandomSource.create(4L);
        for (int x = -20; x <= 20; x++) {
            for (int z = CAMP - 12; z <= CAMP + 10; z++) {
                boolean lane = Math.abs(z - CAMP) <= 1 || Math.abs(x) <= 1;
                if (lane && random.nextInt(5) > 0) {
                    level.setBlock(at(y - 1, x, z), (random.nextInt(3) > 0 ? Blocks.COARSE_DIRT : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            int x = new int[] {-15, -9, 9, 15}[i];
            tent(level, at(y, x, CAMP - 4), Direction.NORTH);
            tent(level, at(y, x, CAMP + 4), Direction.SOUTH);
            tent(level, at(y, x + 3, CAMP + 4), Direction.SOUTH);
        }
        for (int x : new int[] {-12, 12}) {
            level.setBlock(at(y, x, CAMP - 1), Blocks.CAMPFIRE.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int[] post : new int[][] {{-6, -3}, {6, -3}, {-6, 3}, {6, 3}, {-19, 0}, {19, 0}}) {
            level.setBlock(at(y, post[0], CAMP + post[1]), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(at(y + 1, post[0], CAMP + post[1]), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), Block.UPDATE_ALL);
        }
        level.setBlock(table(y), ModBlocks.RECRUITMENT_TABLE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        for (int x : new int[] {-3, 3}) {
            level.setBlock(at(y, x, CAMP - 9), Blocks.BANNER.pick(DyeColor.BLUE).defaultBlockState().setValue(BannerBlock.ROTATION, 8), Block.UPDATE_ALL);
        }
        for (int[] pile : new int[][] {{-4, 8}, {-3, 8}, {4, 8}, {5, 8}, {4, 9}}) {
            level.setBlock(at(y, pile[0], CAMP + pile[1]), (pile[0] < 0 ? Blocks.BARREL : Blocks.HAY_BLOCK).defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static void tent(ServerLevel level, BlockPos head, Direction facing) {
        BlockState state = Camps.TENT.get().defaultBlockState().setValue(AbstractBedBlock.FACING, facing).setValue(AbstractBedBlock.PART, BedPart.HEAD);
        level.setBlock(head, state, Block.UPDATE_ALL);
        level.setBlock(head.relative(facing.getOpposite()), state.setValue(AbstractBedBlock.PART, BedPart.FOOT), Block.UPDATE_ALL);
    }

    private static void men(ServerLevel level, int y, ServerPlayer owner) {
        SoldierType[] types = {SoldierType.SWORDSMAN, SoldierType.SPEARMAN, SoldierType.KNIGHT, SoldierType.ARCHER, SoldierType.CROSSBOWMAN, SoldierType.SPEARMAN, SoldierType.SWORDSMAN,
                SoldierType.KNIGHT, SoldierType.ARCHER, SoldierType.SWORDSMAN};
        int[][] spots = {{-13, -2}, {-11, 0}, {-13, 1}, {13, -2}, {11, 0}, {13, 1}, {-6, -11}, {6, -11}, {-10, -11}, {10, -11}};
        for (int i = 0; i < types.length; i++) {
            SoldierEntity soldier = ModEntities.SOLDIERS.get(types[i]).get().create(level, EntitySpawnReason.COMMAND);
            soldier.equip();
            soldier.setVariant(i % types[i].variants());
            soldier.giveRandomName();
            float yaw = spots[i][1] == -11 ? 180.0f : i < 3 ? (float) (i * 120) : (float) (i * 110);
            soldier.snapTo(OX + spots[i][0] + 0.5, y, OZ + CAMP + spots[i][1] + 0.5, yaw, 0.0f);
            soldier.setYBodyRot(yaw);
            soldier.setYHeadRot(yaw);
            soldier.setOwner(owner);
            soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
            soldier.setRations(7);
            level.addFreshEntity(soldier);
        }
        int i = 0;
        for (var type : java.util.List.of(ModEntities.TREBUCHET, ModEntities.CATAPULT, ModEntities.BALLISTA)) {
            SiegeWeaponEntity engine = type.get().create(level, EntitySpawnReason.COMMAND);
            engine.snapTo(OX + new double[] {-19.0, 18.0, 24.5}[i] + 0.5, y, OZ + CAMP - 13.5, 180.0f, 0.0f);
            engine.setOwner(owner.getUUID());
            level.addFreshEntity(engine);
            i++;
        }
    }

    static void eye(int[] y, Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(OX + eye.x, y[0] + eye.y - player.getEyeHeight(), OZ + eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    static Step stand(int[] y, double ex, double ey, double ez, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            eye(y, new Vec3(ex, ey, ez), new Vec3(tx, ty, tz));
            LocalPlayer player = minecraft.player;
            player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        });
    }

    static void film(Deque<Step> steps, int[] y, String name, int ticks, DoubleFunction<Vec3[]> path) {
        steps.add(Step.record(name, ticks, f -> { }, f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(y, now[0], now[1]);
        }));
    }

    static Vec3 mix(Vec3 a, Vec3 b, double t) {
        double s = t * t * (3.0 - 2.0 * t);
        return a.add(b.subtract(a).scale(s));
    }

    static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void server(Deque<Step> steps, Consumer<ServerLevel> job) {
        steps.add(Step.server(job));
    }

    /** Ein blauer Burgherr mittlerer Größe, dessen Leute vollzählig sind. */
    static Realm foe() {
        for (long s = 1; s < 6000; s++) {
            Realm realm = Realm.lesser(77, 77, s * 0x9E3779B1L);
            if (realm.seat() == Realm.Seat.CASTLE && realm.field() == DyeColor.RED && !realm.has(Realm.Trait.UNDERMANNED)) {
                return realm;
            }
        }
        return Realm.RABENSTEIN;
    }

    static void siege(Deque<Step> steps) {
        int[] y = new int[1];
        Realm realm = foe();
        RealmCastlePiece[] piece = {null};
        Leaguer[] leaguer = {null};
        land(steps, y, realm, piece, 11200);
        steps.add(stand(y, 0.0, 14.0, CAMP + 24.0, 0.0, 6.0, CASTLE));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        server(steps, level -> {
            ServerPlayer player = player(level);
            men(level, y[0], player);
            RealmState.of(level).reset(realm);
            RealmState.of(level).declareWar(realm, player.getUUID());
            BoundingBox box = piece[0].getBoundingBox();
            leaguer[0] = LeaguerTestAccess.fake(level, realm, player, table(y[0]), piece[0].center(), at(y[0], 0, box.maxZ() - OZ + 5), box.getZSpan() / 2);
            KingdomsAtWar.LOGGER.info("[Showcase] Belagerung: Tor bei {}, Vorräte {}", leaguer[0].gate().toShortString(), leaguer[0].stores());
        });
        steps.add(Step.waitTicks(80));
        steps.add(Step.once(minecraft -> eye(y, new Vec3(-17.0, 7.5, CAMP + 17.0), new Vec3(2.0, 5.0, CASTLE + 20.0))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bel_lager"));
        film(steps, y, "film_belagerung", 170, t -> new Vec3[] {mix(new Vec3(-23.0, 3.0, CAMP + 9.0), new Vec3(-7.0, 6.5, CAMP - 14.0), t), mix(new Vec3(-4.0, 1.6, CAMP - 6.0), new Vec3(1.0, 9.0, CASTLE + 10.0), t)});
        // ein Nachschubzug auf dem Weg zum Tor
        steps.add(Step.command("time set 7000"));
        server(steps, level -> {
            var wagon = LeaguerTestAccess.train(level, leaguer[0], player(level), at(y[0], 74, -6), 98.0f);
            KingdomsAtWar.LOGGER.info("[Showcase] Nachschub: {} mit {} Wachen", wagon == null ? "kein Wagen" : "Wagen", LeaguerTestAccess.guards(level, leaguer[0]).size());
        });
        steps.add(stand(y, 60.0, 3.0, 6.0, 72.0, 1.5, -6.0));
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot("bel_nachschub"));
        film(steps, y, "film_nachschub", 170, t -> {
            Vec3 cart = wagon(leaguer[0]);
            return new Vec3[] {cart.add(mix(new Vec3(-12.5, 2.6, 8.0), new Vec3(-7.0, 2.2, 7.5), t)), cart.add(-1.8, 1.0, 0.0)};
        });
        server(steps, level -> {
            for (RealmWarriorEntity man : LeaguerTestAccess.guards(level, leaguer[0])) {
                if (man.getRootVehicle() != man) {
                    man.getRootVehicle().discard();
                }
                man.discard();
            }
        });
        steps.add(Step.waitTicks(40));
        // in der Nacht: Sie schleichen aus dem Tor
        steps.add(Step.command("time set 16500"));
        steps.add(stand(y, 13.0, 3.2, CAMP - 18.0, 2.0, 1.4, CAMP - 40.0));
        server(steps, level -> KingdomsAtWar.LOGGER.info("[Showcase] Ausfall: {}", LeaguerTestAccess.sortie(level, leaguer[0], player(level))));
        steps.add(Step.waitTicks(30));
        film(steps, y, "film_ausfall_1", 110, t -> new Vec3[] {mix(new Vec3(9.0, 2.0, CAMP - 26.0), new Vec3(12.0, 2.4, CAMP - 18.0), t), mix(new Vec3(0.0, 1.6, CAMP - 46.0), new Vec3(0.0, 1.2, CAMP - 26.0), t)});
        steps.add(Step.until(() -> leaguer[0].burnt() > 0, 900));
        Vec3[] middle = {null};
        film(steps, y, "film_ausfall_2", 190, t -> {
            Vec3 men = raiders(realm, middle);
            return new Vec3[] {men.add(mix(new Vec3(7.5, 4.6, 9.5), new Vec3(-5.5, 3.4, 9.0), t)), men.add(0.0, 1.0, 0.0)};
        });
        steps.add(Step.screenshot("bel_ausfall"));
        server(steps, level -> {
            KingdomsAtWar.LOGGER.info("[Showcase] Ausfall: {} Zelte verbrannt, {} Krieger übrig", leaguer[0].burnt(), LeaguerTestAccess.raiders(level, leaguer[0]).size());
            for (RealmWarriorEntity man : LeaguerTestAccess.raiders(level, leaguer[0])) {
                man.discard();
            }
        });
        // am Morgen: die weiße Fahne
        steps.add(Step.command("time set 1200"));
        steps.add(stand(y, 0.0, 8.0, CAMP - 14.0, 0.0, 14.0, CASTLE + 20.0));
        steps.add(Step.waitTicks(20));
        server(steps, level -> {
            LeaguerTestAccess.flag(level, leaguer[0], player(level));
            KingdomsAtWar.LOGGER.info("[Showcase] Weiße Fahne: {} Blöcke", LeaguerTestAccess.cloth(leaguer[0]));
        });
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.waitTicks(30));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bel_fahne"));
        film(steps, y, "film_fahne", 150, t -> new Vec3[] {mix(new Vec3(4.5, 1.9, CASTLE + 53.0), new Vec3(9.0, 9.0, CASTLE + 60.0), t), mix(new Vec3(0.0, 2.2, CASTLE + 37.0), new Vec3(0.0, 13.0, CASTLE + 28.0), t)});
        server(steps, level -> {
            MessengerEntity herald = LeaguerTestAccess.herald(level, leaguer[0]);
            KingdomsAtWar.LOGGER.info("[Showcase] Herold: {}", herald == null ? "keiner" : herald.blockPosition().toShortString());
        });
        // die Fenster
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %d %.2f 180 10", OX + 0.5, y[0], OZ + CAMP - 5.5))));
        steps.add(Step.waitTicks(200));
        steps.add(DiplomacyShowcase.quiet());
        int[] herald = {-1};
        server(steps, level -> {
            MessengerEntity found = LeaguerTestAccess.herald(level, leaguer[0]);
            herald[0] = found == null ? -1 : found.getId();
            if (found != null) {
                found.snapTo(OX + 2.5, y[0], OZ + CAMP - 6.5, 90.0f, 0.0f);
            }
        });
        steps.add(Step.waitTicks(10));
        Component ruler = Component.literal("Graf Gernot der Hagere");
        view(steps, y, "fenster_belagerung_0", new float[] {4, 4}, realm, false, false, 0, ruler);
        view(steps, y, "fenster_belagerung_1", new float[] {2.2f, 4}, realm, true, false, 3, ruler);
        view(steps, y, "fenster_belagerung_2", new float[] {0.8f, 4}, realm, true, false, 5, ruler);
        view(steps, y, "fenster_belagerung_3", new float[] {0, 4}, realm, true, true, 6, ruler);
        for (int kind = 0; kind < 2; kind++) {
            int which = kind;
            steps.add(Step.screen(minecraft -> new TermsScreen(new OpenTermsPayload(herald[0], which, realm.id(), which == 0 ? ruler : Component.literal("Rosenfurt"), which == 0 ? 360 : 240, which == 0 ? 45 : 4,
                    which == 0 ? 19 : 142))));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot("fenster_herold_" + kind));
            steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        }
        steps.add(Step.command("gamemode spectator"));
        server(steps, Leaguers::reset);
    }

    private static void view(Deque<Step> steps, int[] y, String name, float[] stores, Realm realm, boolean running, boolean flag, int day, Component ruler) {
        steps.add(Step.screen(minecraft -> new LeaguerScreen(new LeaguerViewPayload(table(y[0]), realm.id(), running, stores[0], stores[1], running ? 34 - day * 3 : 34, 34, running ? 12 : 1,
                running ? 10 : 6, 78, day, running ? 1 : 0, running ? day - 2 : 0, running ? day / 2 : 0, flag, running && !flag, ruler))));
        steps.add(Step.waitTicks(14));
        steps.add(Step.screenshot(name));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }

    /** Die Mitte der Schar im Lager (von OX/OZ aus); die Kamera zieht ihr weich nach. */
    private static Vec3 raiders(Realm realm, Vec3[] middle) {
        Vec3 sum = Vec3.ZERO;
        int count = 0;
        for (var entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof RealmWarriorEntity man && man.realm().equals(realm) && man.isAlive() && man.getZ() > OZ + CAMP - 26) {
                sum = sum.add(man.getX() - OX, 0.0, man.getZ() - OZ);
                count++;
            }
        }
        Vec3 now = count == 0 ? middle[0] == null ? new Vec3(0.0, 0.0, CAMP) : middle[0] : sum.scale(1.0 / count);
        middle[0] = middle[0] == null ? now : middle[0].add(now.subtract(middle[0]).scale(0.03));
        return middle[0];
    }

    /** Wo der Wagen gerade fährt (von OX/OZ aus). */
    private static Vec3 wagon(Leaguer leaguer) {
        Minecraft minecraft = Minecraft.getInstance();
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity.getType() == ModEntities.WAGON.get()) {
                Vec3 at = entity.getPosition(minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
                last = new Vec3(at.x - OX, 0.0, at.z - OZ);
            }
        }
        return last;
    }

    private static Vec3 last = new Vec3(60.0, 0.0, -6.0);
}
