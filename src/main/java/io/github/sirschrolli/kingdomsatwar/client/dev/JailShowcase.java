package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.bounty.Jail;
import io.github.sirschrolli.kingdomsatwar.bounty.Wanted;
import io.github.sirschrolli.kingdomsatwar.bounty.WantedBoardBlock;
import io.github.sirschrolli.kingdomsatwar.client.bounty.JailLedgerScreen;
import io.github.sirschrolli.kingdomsatwar.client.bounty.WantedPosterScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenWantedPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung ({@code kerker}, seit 3.2.4): der Kerker der Siedlung auf einer Wiese – von außen, die Wachstube mit dem Pult des
 * Kerkermeisters, die drei Zellen mit ihren Gefangenen (ein Schütze seit drei Tagen, der gesuchte Hauptmann Ulf seit einem, ein Bandit
 * seit heute), das Kerkerbuch und der Steckbrief mit dem Stempel. Draußen ergibt sich ein Bandit dem Ritter Kuno: Er kniet mit
 * erhobenen Händen, wird gefesselt und an der Kette zum Kerker geführt. Dazu die Fesseln in der Hand – aus eigener Sicht und von vorn.
 */
final class JailShowcase {
    /** Der Ursprung des Kerkers (Fußboden: y = 0; die Wiese liegt einen Block tiefer), hoch über dem Land. */
    private static final BlockPos JAIL = new BlockPos(3400, 180, -5200);

    private JailShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile int gang;
        volatile int kneeling;
        volatile @Nullable ServerPlayer knight;
    }

    static void jail(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 4600", "weather clear",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        // gebaut wird, während der Spieler weit fort ist: Dann bekommt er die fertigen Chunks samt Licht vom Server (sonst blieben, wo
        // das Spiel das Licht selbst nachzieht, ganze Chunks dunkel)
        steps.add(Step.command("tp @s " + (JAIL.getX() + 2000) + " " + (JAIL.getY() + 6) + " " + JAIL.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            long started = System.currentTimeMillis();
            try {
                build(level, stage);
                KingdomsAtWar.LOGGER.info("[Showcase] Kerker gebaut: {} ms", System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Kerker: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.until(() -> stage.lit, 4000));
        steps.add(Step.waitTicks(40));
        steps.add(Step.command("tp @s " + JAIL.getX() + " " + (JAIL.getY() + 6) + " " + (JAIL.getZ() - 16) + " 0 20"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));

        // von außen: schräg von vorn rechts, dann von links
        steps.add(at(9.5, 4.0, -15.0, 0.0, 3.2, -1.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kerker_aussen"));
        steps.add(at(-11.0, 6.0, -11.0, 0.0, 2.6, 0.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kerker_aussen2"));

        // innen: die Wachstube hinab zum Pult (enger Blickwinkel, die Stube ist schmal), die drei Zellen von vorn, eine Zelle durchs Gitter
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));
        steps.add(at(3.6, 2.6, -2.0, -4.2, 1.2, -2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kerker_wache"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        steps.add(at(0.0, 2.55, -2.6, 0.0, 1.4, 3.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kerker_zellen"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(55)));
        steps.add(at(-1.0, 2.1, -1.4, -1.0, 1.3, 3.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kerker_zelle"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));

        // das Kerkerbuch am Pult und der Steckbrief des gefangenen Hauptmanns
        steps.add(Step.command("gamemode creative"));
        steps.add(tp(-3.0, 1.0, -2.0, 90.0f, 25.0f));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> Jail.use(player(level), JAIL.offset(-4, 1, -2))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof JailLedgerScreen, 600));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 400, 200)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("kerker_buch"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.server(level -> {
            Gang gang = Gangs.of(level.getServer()).get(stage.gang);
            if (gang != null) {
                ModNetwork.send(player(level), new OpenWantedPayload(Wanted.of(gang), gang.state()));
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof WantedPosterScreen, 600));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 400, 200)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("kerker_steckbrief"));
        steps.add(Step.screen(minecraft -> null));

        knight(steps, stage);
        hands(steps, stage);
        steps.add(Step.quit());
    }

    /**
     * Draußen: Ritter Kuno (ein zweiter Spieler) mit Fesseln in der Hand, vor ihm kniet ein Bandit, der sich ergeben hat; dann gefesselt,
     * und Kuno führt ihn an der Kette zur Tür.
     */
    private static void knight(Deque<Step> steps, Stage stage) {
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> {
            Vec3 at = local(1.6, 0.0, -12.0);
            ServerPlayer knight = ShowcaseGuest.join(level, "Kuno", at, 90.0f, new ItemStack(Jails.SHACKLES.get(), 3), GameType.SURVIVAL);
            stage.knight = knight;
            BanditEntity bandit = spawn(level, ModEntities.BANDIT.get(), local(0.0, 0.0, -12.0), -90.0f);
            bandit.setVariant(0);
            bandit.surrender(level, knight);
            stage.kneeling = bandit.getId();
        }));
        steps.add(Step.waitTicks(30));
        // schräg von vorn auf den Knienden, Kuno von hinten rechts (seine Hand mit den Fesseln zur Kamera)
        steps.add(at(2.6, 1.8, -14.4, 0.3, 1.0, -12.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("kerker_ergeben"));
        // gefesselt: Er steht auf, die Hände auf dem Rücken, die Kette in Kunos Hand
        steps.add(Step.server(level -> {
            ServerPlayer knight = stage.knight;
            if (knight != null && level.getEntity(stage.kneeling) instanceof BanditEntity bandit) {
                bandit.bind(level, knight);
                knight.getMainHandItem().shrink(1);
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kerker_gefesselt"));
        // an der Kette zum Kerker
        steps.add(Step.server(level -> {
            ServerPlayer knight = stage.knight;
            if (knight == null || !(level.getEntity(stage.kneeling) instanceof BanditEntity bandit)) {
                return;
            }
            Vec3 k = local(0.5, 0.0, -7.0);
            knight.teleportTo(level, k.x, k.y, k.z, Set.of(), 0.0f, 0.0f, true);
            knight.setYHeadRot(0.0f);
            knight.setYBodyRot(0.0f);
            Vec3 b = local(0.3, 0.0, -9.6);
            float yaw = (float) (Mth.atan2(k.z - b.z, k.x - b.x) * Mth.RAD_TO_DEG) - 90.0f;
            bandit.snapTo(b.x, b.y, b.z, yaw, 0.0f);
            bandit.setYHeadRot(yaw);
            bandit.setYBodyRot(yaw);
        }));
        steps.add(Step.waitTicks(15));
        // von der Seite (Kunos Kettenhand zur Kamera), dann schräg von vorn
        steps.add(at(-3.4, 1.9, -8.6, 0.4, 1.15, -8.3));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("kerker_kette"));
        steps.add(at(3.0, 1.9, -5.8, 0.2, 1.1, -9.0));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("kerker_kette2"));
        steps.add(Step.server(level -> {
            ServerPlayer knight = stage.knight;
            if (level.getEntity(stage.kneeling) instanceof BanditEntity bandit) {
                bandit.discard();
            }
            if (knight != null) {
                ShowcaseGuest.leave(level, knight);
            }
        }));
    }

    /** Die Fesseln in der Hand: aus eigener Sicht vor einem, der sich ergibt, und von vorn (in der anderen Hand das Kerkerbuch). */
    private static void hands(Deque<Step> steps, Stage stage) {
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Jails.SHACKLES.get(), 4));
            player.getInventory().setItem(1, new ItemStack(Jails.JAIL_LEDGER.get()));
            player.getInventory().setItem(2, new ItemStack(Jails.PRISON_BUNK.get(), 3));
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(0);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(tp(0.0, 0.0, -14.4, 0.0f, 24.0f));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            BanditEntity bandit = spawn(level, ModEntities.BANDIT.get(), local(0.0, 0.0, -12.6), 180.0f);
            bandit.setVariant(2);
            bandit.surrender(level, player(level));
            stage.kneeling = bandit.getId();
        }));
        // (die Heldenleiste fürs Bauen blendet sich erst aus)
        steps.add(Step.waitTicks(110));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("kerker_hand"));
        steps.add(Step.hud(false));
        // von vorn: Der Spieler blickt nach Norden, die Kamera vor ihm sieht hinter ihm den Kerker
        steps.add(Step.server(level -> {
            if (level.getEntity(stage.kneeling) instanceof BanditEntity bandit) {
                bandit.discard();
            }
            player(level).setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Jails.JAIL_LEDGER.get()));
        }));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            minecraft.options.fov().set(38);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(tp(0.0, 0.0, -10.5, 180.0f, 0.0f));
        steps.add(Step.waitTicks(10));
        // (die rechte Hand mit den Fesseln zur Kamera gedreht – die flachen Fesseln sähe man von vorn nur als Kante)
        steps.add(body(-45.0f));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kerker_hand_vorn"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.options.fov().set(70);
        }));
    }

    // =====================================================================================
    // Der Kerker auf der Wiese
    // =====================================================================================

    private static void build(ServerLevel level, Stage stage) {
        force(level, JAIL, 44);
        fill(level, -36, -5, -36, 36, -2, 36, Blocks.DIRT.defaultBlockState());
        fill(level, -36, -1, -36, 36, -1, 36, Blocks.GRASS_BLOCK.defaultBlockState());
        fill(level, -36, 0, -36, 36, 20, 36, Blocks.AIR.defaultBlockState());
        BuildingType.JAIL.blueprint().placeAll(level, JAIL, Rotation.NONE);
        meadow(level);
        prisoners(level, stage);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(JAIL).inflate(48), mob -> !(mob instanceof BanditEntity))) {
            mob.discard();
        }
        // fertig erst, wenn das Licht nachgezogen ist (sonst blieben Wiese und Stube halb im Dunkeln)
        var light = level.getChunkSource().getLightEngine();
        java.util.List<java.util.concurrent.CompletableFuture<?>> pending = new java.util.ArrayList<>();
        for (int cx = (JAIL.getX() - 40) >> 4; cx <= (JAIL.getX() + 40) >> 4; cx++) {
            for (int cz = (JAIL.getZ() - 40) >> 4; cz <= (JAIL.getZ() + 40) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
        java.util.concurrent.CompletableFuture.allOf(pending.toArray(java.util.concurrent.CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** Der Weg zur Tür, Blumen vor der Mauer, die Steckbrieftafel am Weg, Fässer, ein paar Büsche und Gras auf der Wiese. */
    private static void meadow(ServerLevel level) {
        for (int z = -6; z >= -30; z--) {
            for (int x = -1; x <= 1; x++) {
                set(level, x, -1, z, Blocks.DIRT_PATH.defaultBlockState());
            }
            // der Rand franst aus
            int edge = hash(z, 7) % 5;
            if (edge == 0) {
                set(level, -2, -1, z, Blocks.DIRT_PATH.defaultBlockState());
            } else if (edge == 1) {
                set(level, 2, -1, z, Blocks.DIRT_PATH.defaultBlockState());
            }
        }
        Block[] front = {Blocks.POPPY, Blocks.SHORT_GRASS, Blocks.CORNFLOWER, Blocks.SHORT_GRASS, Blocks.OXEYE_DAISY};
        for (int i = 0; i < front.length; i++) {
            set(level, -3 - i, 0, -5, front[i].defaultBlockState());
            set(level, 3 + i, 0, -5, front[(i + 2) % front.length].defaultBlockState());
        }
        set(level, -3, 0, -9, Bounty.WANTED_BOARD.get().defaultBlockState().setValue(WantedBoardBlock.FACING, Direction.EAST));
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
        set(level, 4, 0, -6, barrel);
        set(level, 5, 0, -6, barrel);
        set(level, 5, 1, -6, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        set(level, 7, 0, -5, Blocks.HAY_BLOCK.defaultBlockState());
        // Büsche an den Ecken
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int[] bush : new int[][] {{-8, -6}, {8, 3}, {-8, 5}, {9, -2}}) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) < 2 || hash(bush[0] + dx, bush[1] + dz) % 3 == 0) {
                        set(level, bush[0] + dx, 0, bush[1] + dz, leaves);
                    }
                }
            }
            set(level, bush[0], 1, bush[1], leaves);
        }
        // Gras und Blumen auf der Wiese (nicht auf dem Weg, nicht am Haus)
        for (int x = -36; x <= 36; x++) {
            for (int z = -36; z <= 36; z++) {
                boolean house = x >= -9 && x <= 10 && z >= -7 && z <= 6;
                boolean path = Math.abs(x) <= 2 && z < -5;
                if (house || path || !level.getBlockState(JAIL.offset(x, 0, z)).isAir()) {
                    continue;
                }
                int h = hash(x, z) % 100;
                if (h < 14) {
                    set(level, x, 0, z, Blocks.SHORT_GRASS.defaultBlockState());
                } else if (h < 16) {
                    set(level, x, 0, z, (h == 14 ? Blocks.DANDELION : Blocks.POPPY).defaultBlockState());
                }
            }
        }
    }

    /**
     * Die Gefangenen: ein Schütze seit drei Tagen (seine Bande bietet schon), der gesuchte Hauptmann Ulf seit einem Tag (gefangen, sein
     * Steckbrief gestempelt), ein Bandit seit heute.
     */
    private static void prisoners(ServerLevel level, Stage stage) {
        BlockPos ledger = JAIL.offset(-4, 1, -2);
        long now = level.getGameTime();
        BanditEntity archer = spawn(level, ModEntities.BANDIT_ARCHER.get(), local(-5.0, 1.0, 2.0), 180.0f);
        archer.setVariant(1);
        imprison(level, archer, ledger, JAIL.offset(-5, 1, 3), now - 3 * 24000L - 200L);

        Gangs gangs = Gangs.of(level.getServer());
        Gang gang = new Gang(gangs.nextId(), "Ulf", 2, 1, JAIL.offset(-240, 0, 60), 30, 12, Bounties.day(level) - 2, Gang.CAPTURED,
                Optional.empty(), Optional.empty(), Optional.empty());
        gangs.put(gang);
        gangs.save(level.getServer());
        stage.gang = gang.id();
        BanditCaptain captain = spawn(level, Bounty.BANDIT_CAPTAIN.get(), local(-1.0, 1.0, 2.0), 180.0f);
        captain.setVariant(gang.face());
        captain.setCustomName(gang.name());
        captain.joinGang(gang.id(), gang.camp(), 12);
        imprison(level, captain, ledger, JAIL.offset(-1, 1, 3), now - 24000L - 100L);

        BanditEntity bandit = spawn(level, ModEntities.BANDIT.get(), local(3.0, 1.0, 2.0), 180.0f);
        bandit.setVariant(2);
        imprison(level, bandit, ledger, JAIL.offset(3, 1, 3), now);
    }

    private static void imprison(ServerLevel level, BanditEntity bandit, BlockPos ledger, BlockPos bunk, long since) {
        bandit.surrender(level, null);
        if (!Jail.imprison(level, bandit, ledger, bunk)) {
            KingdomsAtWar.LOGGER.warn("[Showcase] Kerker: keine Pritsche bei {}", bunk);
        }
        bandit.setJailedAt(since);
    }

    private static <T extends BanditEntity> T spawn(ServerLevel level, EntityType<T> type, Vec3 at, float yaw) {
        T bandit = type.create(level, EntitySpawnReason.EVENT);
        if (bandit == null) {
            throw new IllegalStateException("Kein " + type);
        }
        bandit.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        bandit.setYHeadRot(yaw);
        bandit.setYBodyRot(yaw);
        bandit.setPersistenceRequired();
        level.addFreshEntity(bandit);
        return bandit;
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        return Math.floorMod(h ^ h >>> 13, 1 << 20);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        });
    }

    /** Hält die Chunks ringsum geladen. */
    private static void force(ServerLevel level, BlockPos at, int r) {
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(JAIL.offset(x, y, z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    set(level, x, y, z, state);
                }
            }
        }
    }

    /** Die Mitte des Blocks (x, z) über dem Ursprung, auf Höhe y. */
    private static Vec3 local(double x, double y, double z) {
        return new Vec3(JAIL.getX() + x + 0.5, JAIL.getY() + y, JAIL.getZ() + z + 0.5);
    }

    /** Kamera (Augenhöhe) am Punkt (dx, dy, dz), Blick auf (tx, ty, tz). */
    private static Step at(double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            Vec3 eye = local(dx, dy, dz);
            Vec3 look = local(tx, ty, tz).subtract(eye);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw,
                    pitch));
        });
    }

    /** Der Spieler (Füße) am Punkt (x, y, z) mit Blickrichtung. */
    private static Step tp(double x, double y, double z, float yaw, float pitch) {
        return Step.once(minecraft -> {
            Vec3 p = local(x, y, z);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", p.x, p.y, p.z, yaw, pitch));
        });
    }

    /** Dreht den Körper gegen den Blick (für die Ansicht von vorn). */
    private static Step body(float offset) {
        return Step.once(minecraft -> {
            float yaw = minecraft.player.getYRot() + offset;
            minecraft.player.setYBodyRot(yaw);
            minecraft.player.yBodyRotO = yaw;
        });
    }
}
