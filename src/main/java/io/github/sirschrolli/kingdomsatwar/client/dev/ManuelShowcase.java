package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterTable;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.MasterDieEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Manuel der Dungeon Master ({@code manuel}, 3.2.8): Er steht vor dem Schlund einer Gruft (sein Name über ihm), aus der Nähe, sein
 * Spieltisch (das Fenster mit den Stufen), auf der höchsten Stufe verschwindet er in Rauch. Dann am Ende des Dungeons: Er wartet in der
 * Halle des Endgegners, und im Kampf zeigt er seine Künste – W20-Wurf, Fallen, Zufallsbegegnung, Fluch, Regelbuch-Schlag, Spielzug,
 * Spielleiterschirm (mit Bossleiste), Natürliche Zwanzig –, gewürfelte Würfel mit ihren Zahlen und zuletzt sein Tod.
 */
final class ManuelShowcase {
    /** Der Schlund in der Oberwelt (auf einem Streifen Land hoch über dem Gelände). */
    private static final BlockPos AT = new BlockPos(6800, 180, -6800);
    /** Die Nummer des vorgeführten Dungeons. */
    private static final int INDEX = 72;
    private static final long SEED = 0x328AL;

    private ManuelShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile boolean hallReady;
        volatile boolean hallLit;
        volatile int manuel = -1;
        volatile int target = -1;
        volatile ServerLevel realm;
        volatile BlockPos hall;
        volatile Vec3 front = new Vec3(1.0, 0.0, 0.0);
        volatile DungeonWorlds.Dungeon dungeon;
    }

    static void manuel(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty normal", "gamerule advance_time false", "time set 6000",
                "weather clear", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        // (die Kamera schon am Tor: so sind die Chunks geladen und Manuel, wenn das Tor entsteht, gleich auffindbar)
        steps.add(at(new Vec3(8.5, 2.6, 11.0), new Vec3(1.2, 2.4, 1.5)));
        steps.add(Step.waitForChunks(800));
        steps.add(sync(level -> { }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            try {
                gate(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Manuel: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 6000));
        steps.add(Step.until(() -> stage.lit, 6000));

        steps.add(settle());

        // ---- vor dem Schlund: Manuel rechts vor dem Tor, sein Name über ihm
        steps.add(at(new Vec3(8.5, 2.6, 11.0), new Vec3(1.2, 2.4, 1.5)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("manuel_tor"));
        steps.add(at(new Vec3(5.4, 2.9, 6.6), new Vec3(3.4, 2.4, 3.4)));
        steps.add(sync(level -> { }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("manuel_tor_nah"));
        // ---- sein Spieltisch (gewählt ist Stufe 2)
        steps.add(sync(level -> {
            if (level.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel && manuel.gate() != null) {
                DungeonWorlds.of(level.getServer()).choose(level.dimension(), manuel.gate(), 2);
                DungeonMasterTable.open(player(level), manuel);
            }
        }));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen()
                instanceof io.github.sirschrolli.kingdomsatwar.client.dungeon.DungeonMasterScreen, 400));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("manuel_spieltisch"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(5));
        // ---- die höchste Stufe: er verschwindet lachend in einer Rauchwolke
        steps.add(sync(level -> {
            if (level.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel) {
                DungeonMasterTable.choose(player(level), manuel.getId(), DungeonMastery.MAX);
            }
        }));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().level != null
                && net.minecraft.client.Minecraft.getInstance().level.getEntity(stage.manuel) == null, 400));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("manuel_verschwindet"));

        // ---- am Ende des Dungeons
        steps.add(Step.server(level -> {
            try {
                hall(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Manuel: Halle fehlgeschlagen", e);
                stage.hallLit = true;
            } finally {
                stage.hallReady = true;
            }
        }));
        steps.add(Step.until(() -> stage.hallReady, 12000));
        steps.add(Step.until(() -> stage.hallLit, 6000));
        steps.add(settle());
        steps.add(hallCamera(stage, 0.0, 4.6, 0.4));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(40));
        // (der Endgegner der Halle erwacht, sobald jemand nah ist – hier ist er schon besiegt: fort mit ihm), dann tritt Manuel auf
        steps.add(sync(level -> purge(stage)));
        steps.add(sync(level -> arrive(stage)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("manuel_wartet"));

        // der Kampf: ein Ritter (ohne eigenen Willen) als Herausforderer
        steps.add(sync(level -> fight(stage)));
        // {Kunst, Tick des Bildes, Name, Blickwinkel zur Linie Manuel–Ritter (Grad), Abstand, Höhe über seiner Brust}
        // (die Welt hält im Augenblick des Bildes an – so stimmt die Haltung genau, egal wie langsam gezeichnet wird)
        for (String[] shot : new String[][] {{"LAUGH", "12", "manuel_lachen", "-40", "4.2", "0.0"},
                {"DIE", "12", "manuel_wurf_ausholen", "-50", "4.4", "0.2"},
                {"DIE", "22", "manuel_wurf", "-95", "6.0", "0.5"},
                {"TRAPS", "30", "manuel_fallen", "-110", "7.0", "3.0"},
                {"ENCOUNTER", "34", "manuel_begegnung", "-70", "10.0", "3.5"},
                {"CURSE", "20", "manuel_fluch", "-45", "4.2", "0.0"},
                {"SLAM", "12", "manuel_schlag_hoch", "-60", "4.6", "0.2"},
                {"SLAM", "19", "manuel_schlag", "-80", "6.0", "1.5"},
                {"MOVE", "11", "manuel_spielzug", "-120", "5.0", "0.5"},
                {"SCREEN", "40", "manuel_schirm", "-25", "5.5", "0.6"},
                {"NAT20", "24", "manuel_natuerliche_zwanzig", "-40", "5.0", "0.6"}}) {
            if (!Step.wanted(shot[2])) {
                continue;
            }
            double angle = Double.parseDouble(shot[3]);
            double distance = Double.parseDouble(shot[4]);
            double height = Double.parseDouble(shot[5]);
            steps.add(calm(stage));
            steps.add(Step.waitTicks(2));
            // (die Kamera schon vorher an ihren Platz: sonst lädt die Welt erst im Augenblick des Bildes)
            steps.add(follow(stage, angle, distance, height));
            steps.add(Step.waitTicks(10));
            steps.add(place(stage, shot[0], Integer.parseInt(shot[1])));
            steps.add(Step.frozen());
            steps.add(follow(stage, angle, distance, height));
            steps.add(Step.waitTicks(6));
            steps.add(Step.screenshot(shot[2]));
            if (shot[0].equals("LAUGH")) {
                // mit Bossleiste (gut die Hälfte seiner Kraft ist fort: der erste Edelstein ist zersprungen; die Leiste füllt sich erst)
                steps.add(Step.hud(true));
                steps.add(Step.waitTicks(50));
                steps.add(Step.screenshot("manuel_bossleiste"));
                steps.add(Step.hud(false));
            }
            steps.add(Step.thaw());
            steps.add(Step.waitTicks(16));
            steps.add(sync(level -> clear(stage)));
        }
        // ---- gewürfelte Würfel: eine 20, eine 7 und eine 1
        steps.add(calm(stage));
        steps.add(diceCamera(stage));
        steps.add(Step.waitTicks(10));
        steps.add(sync(level -> dice(stage)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("manuel_wuerfel"));
        steps.add(sync(level -> clear(stage)));
        // ---- sein Tod: er sinkt in die Knie (von vorn: erst tritt der Ritter wieder vor ihn, nach ihm richtet sich die Kamera)
        steps.add(sync(level -> {
            if (stage.realm.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel) {
                manuel.forceAttack(DungeonMasterEntity.Attack.NONE);
                place(stage, manuel, stage.realm.getEntity(stage.target));
            }
        }));
        steps.add(follow(stage, -25.0, 4.4, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(sync(level -> {
            if (stage.realm.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel) {
                place(stage, manuel, stage.realm.getEntity(stage.target));
                manuel.forceAttack(DungeonMasterEntity.Attack.NONE);
                manuel.kill(stage.realm);
                ShowcaseRunner.freezeAt(level.getGameTime() + 40);
            }
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("manuel_tod"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(60));
        steps.add(Step.quit());
    }

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /**
     * Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat (nach dem großen Bauen hinkt er hinterher – sonst
     * entstünden die Bilder, bevor Kamera und Manuel an ihrem Platz sind).
     */
    private static Step sync(java.util.function.Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Manuel: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 2400;
        };
    }

    /** Wartet, bis der Server wieder im Takt ist (ein Tick unter 40 ms im Mittel, höchstens eine Minute). */
    private static Step settle() {
        return (minecraft, ticks) -> {
            var server = minecraft.getSingleplayerServer();
            return ticks > 1200 || ticks > 40 && server != null && server.getAverageTickTimeNanos() < 40_000_000L;
        };
    }

    /** Fort mit allen Wesen der Halle außer Manuel und seinem Herausforderer (der Endgegner ist hier schon besiegt). */
    private static void purge(Stage stage) {
        if (stage.realm == null || stage.hall == null) {
            return;
        }
        for (Mob mob : stage.realm.getEntitiesOfClass(Mob.class, new AABB(stage.hall).inflate(48.0, 20.0, 48.0),
                m -> !(m instanceof DungeonMasterEntity) && m.getId() != stage.target)) {
            mob.discard();
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    /** Der Schlund einer Gruft auf einem Streifen Land – Manuel stellt sich beim Bauen selbst davor. */
    private static void gate(ServerLevel level, Stage stage) {
        fill(level, AT.offset(-30, -5, -24), AT.offset(30, -2, 30), Blocks.DIRT.defaultBlockState());
        fill(level, AT.offset(-30, -1, -24), AT.offset(30, -1, 30), Blocks.GRASS_BLOCK.defaultBlockState());
        fill(level, AT.offset(-30, 0, -24), AT.offset(30, 18, 30), Blocks.AIR.defaultBlockState());
        for (DungeonMasterEntity old : level.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(AT).inflate(40.0))) {
            old.discard();
        }
        DungeonWorlds.of(level.getServer()).forget(level.dimension(), AT);
        io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece piece = io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples.dungeon(AT,
                DungeonTheme.CRYPT);
        net.minecraft.world.level.levelgen.structure.BoundingBox all = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(
                AT.offset(-18, -12, -26), AT.offset(18, 16, 16));
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), all,
                net.minecraft.world.level.ChunkPos.containing(AT), AT);
        List<DungeonMasterEntity> found = level.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(AT).inflate(16.0));
        if (found.isEmpty()) {
            // (falls das Bauen ihn nicht hinstellte: wie beim Zufallstick des Tors)
            DungeonMasterTable.ensure(level, AT);
            found = level.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(AT).inflate(16.0));
        }
        if (!found.isEmpty()) {
            stage.manuel = found.getFirst().getId();
            for (int k = 1; k < found.size(); k++) {
                found.get(k).discard();             // (nur einer)
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Manuel am Tor: {} gefunden, Nummer {}", found.size(), stage.manuel);
        List<CompletableFuture<?>> pending = new ArrayList<>();
        lightOf(level, AT, 40, pending);
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** Der Dungeon hinter dem Schlund, bis zur Halle des Endgegners gebaut (ohne Gegner); auf Stufe 3 tritt Manuel dort auf. */
    private static void hall(ServerLevel overworld, Stage stage) {
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), DungeonTheme.CRYPT);
        if (realm == null) {
            throw new IllegalStateException("keine Gruftwelt");
        }
        stage.realm = realm;
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        // ein kleiner Dungeon (wenige Ebenen, kleines Feld): die Halle des Endgegners liegt nicht so tief, das Bauen geht schneller
        long seed = SEED;
        for (int k = 0; k < 400; k++) {
            DungeonPlan p = DungeonPlan.of(SEED + k);
            if (p.floors <= 3 && p.grid <= 9 && p.first(DungeonPlan.Kind.BOSS) != null) {
                seed = SEED + k;
                break;
            }
        }
        DungeonWorlds.Dungeon dungeon = worlds.createAt(INDEX, overworld.dimension(), AT.offset(0, 0, 400), DungeonTheme.CRYPT, seed,
                DungeonBane.CAT_EYES);
        dungeon.setMastery(DungeonMastery.MAX, List.of(DungeonBane.IRON_SKIN, DungeonBane.BEAR_STRENGTH));
        DungeonPlan plan = dungeon.plan();
        DungeonPlan.Room boss = plan.first(DungeonPlan.Kind.BOSS);
        if (boss == null) {
            throw new IllegalStateException("keine Halle des Endgegners");
        }
        DungeonWorlds.buildBare(realm, dungeon, boss.floor);
        worlds.save(overworld.getServer());
        BlockPos hall = DungeonMastery.hall(dungeon);
        stage.hall = hall;
        // wohin die Halle sich streckt (die Kamera steht längs darin)
        stage.front = boss.width() >= boss.length() ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 0.0, 1.0);
        stage.dungeon = dungeon;
        stage.manuel = -1;
        List<CompletableFuture<?>> pending = new ArrayList<>();
        lightOf(realm, hall, 48, pending);
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.hallLit = true);
    }

    /** Der Endgegner ist gefallen: Auf Stufe 3 tritt Manuel in der Mitte der Halle auf (die Kamera ist schon dort, die Chunks geladen). */
    private static void arrive(Stage stage) {
        ServerLevel realm = stage.realm;
        if (realm == null || stage.dungeon == null) {
            return;
        }
        for (DungeonMasterEntity old : realm.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(stage.hall).inflate(40.0))) {
            old.discard();
        }
        DungeonMastery.endgame(realm, stage.dungeon, List.of());
        List<DungeonMasterEntity> found = realm.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(stage.hall).inflate(6.0));
        KingdomsAtWar.LOGGER.info("[Showcase] Manuel in der Halle: {} gefunden", found.size());
        if (!found.isEmpty()) {
            DungeonMasterEntity manuel = found.getFirst();
            stage.manuel = manuel.getId();
            float yaw = (float) (Math.atan2(-stage.front.x, stage.front.z) * 180.0 / Math.PI);
            manuel.setYRot(yaw);
            manuel.setYBodyRot(yaw);
            manuel.setYHeadRot(yaw);
        }
    }

    /** Der Kampf beginnt: ein Ritter ohne eigenen Willen (zäh) steht ihm gegenüber. */
    private static void fight(Stage stage) {
        ServerLevel realm = stage.realm;
        if (realm == null || !(realm.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel)) {
            return;
        }
        Mob knight = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(realm, EntitySpawnReason.COMMAND);
        if (knight == null) {
            return;
        }
        Vec3 k = Vec3.atBottomCenterOf(stage.hall).add(stage.front.scale(6.0));
        knight.snapTo(k.x, k.y, k.z, 0.0f, 0.0f);
        knight.setNoAi(true);
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        knight.setHealth(1000.0f);
        knight.setPersistenceRequired();
        realm.addFreshEntity(knight);
        stage.target = knight.getId();
        manuel.fightForShow(knight);
    }

    // =====================================================================================
    // Die Künste
    // =====================================================================================

    /**
     * Stellt Manuel in die Mitte der Halle, den Ritter ihm gegenüber, und beginnt die Kunst; {@code tick} Ticks danach hält die Welt an.
     * Beim Lachen ist gut die Hälfte seiner Kraft fort (die Bossleiste zeigt dann den zersprungenen ersten Edelstein).
     */
    private static Step place(Stage stage, String attack, int tick) {
        return sync(level -> {
            if (stage.realm != null && stage.realm.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel) {
                purge(stage);
                place(stage, manuel, stage.realm.getEntity(stage.target));
                manuel.setHealth(manuel.getMaxHealth() * (attack.equals("LAUGH") ? 0.55f : 1.0f));
                manuel.forceAttack(DungeonMasterEntity.Attack.valueOf(attack));
                ShowcaseRunner.freezeAt(level.getGameTime() + tick);
            }
        });
    }

    private static void place(Stage stage, DungeonMasterEntity manuel, Entity target) {
        Vec3 m = Vec3.atBottomCenterOf(stage.hall);
        manuel.teleportTo(m.x, m.y, m.z);
        manuel.setDeltaMovement(Vec3.ZERO);
        manuel.getNavigation().stop();
        if (target instanceof LivingEntity knight) {
            Vec3 k = m.add(stage.front.scale(6.0));
            knight.teleportTo(k.x, k.y, k.z);
            knight.setHealth(knight.getMaxHealth());
            manuel.setTarget(knight);
            manuel.lookAt(knight, 360.0f, 360.0f);
            knight.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, manuel.getEyePosition());
        } else {
            float yaw = (float) (Math.atan2(-stage.front.x, stage.front.z) * 180.0 / Math.PI);
            manuel.setYRot(yaw);
        }
        manuel.setYBodyRot(manuel.getYRot());
        manuel.setYHeadRot(manuel.getYRot());
    }

    /** Beendet die laufende Kunst (ein Tick später kann dieselbe neu beginnen). */
    private static Step calm(Stage stage) {
        return sync(level -> {
            if (stage.realm != null && stage.realm.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel) {
                manuel.forceAttack(DungeonMasterEntity.Attack.NONE);
            }
        });
    }

    /** Räumt fort, was eine Kunst hinterließ: Würfel, Herbeigerufene, Beute. */
    private static void clear(Stage stage) {
        if (stage.realm == null || stage.hall == null) {
            return;
        }
        for (Entity e : stage.realm.getEntitiesOfClass(Entity.class, new AABB(stage.hall).inflate(40.0, 16.0, 40.0),
                e -> e instanceof MasterDieEntity || e instanceof ItemEntity || e.entityTags().contains(DungeonMasterEntity.SUMMON_TAG))) {
            e.discard();
        }
    }

    /** Drei Würfel liegen vor ihm und zeigen ihre Zahlen (eine 20, eine 7, eine 1). */
    private static void dice(Stage stage) {
        if (stage.realm == null || !(stage.realm.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel)) {
            return;
        }
        place(stage, manuel, stage.realm.getEntity(stage.target));
        Vec3 m = Vec3.atBottomCenterOf(stage.hall);
        Vec3 side = new Vec3(-stage.front.z, 0.0, stage.front.x);
        // der Ritter tritt beiseite (er stünde sonst vor der Kamera)
        if (stage.realm.getEntity(stage.target) instanceof LivingEntity knight) {
            Vec3 away = m.subtract(stage.front.scale(7.0));
            knight.teleportTo(away.x, away.y, away.z);
        }
        int[] rolls = {20, 7, 1};
        for (int k = 0; k < rolls.length; k++) {
            MasterDieEntity die = ModEntities.MASTER_DIE.get().create(stage.realm, EntitySpawnReason.EVENT);
            if (die == null) {
                continue;
            }
            Vec3 at = m.add(stage.front.scale(2.6 + k * 0.3)).add(side.scale((k - 1) * 1.6));
            die.launch(manuel, at, at, false);
            die.setDeltaMovement(Vec3.ZERO);
            die.snapTo(at.x, at.y, at.z, k * 40.0f, 0.0f);
            die.showRoll(rolls[k]);
            stage.realm.addFreshEntity(die);
        }
    }

    // =====================================================================================
    // Kameras
    // =====================================================================================

    /** Kamera am Tor: Punkt (dx, dy, dz) bei {@link #AT} (Augenhöhe), Blick auf (tx, ty, tz). */
    private static Step at(Vec3 eye, Vec3 target) {
        Vec3 base = Vec3.atLowerCornerOf(AT);
        return Step.command(String.format(Locale.ROOT, "execute in minecraft:overworld run tp @s %s", look(eye.add(base), target.add(base))));
    }

    /** Kamera in der Halle: um {@code angle} Grad aus der Längsrichtung gedreht, {@code distance} vor Manuel, {@code height} über der Brust. */
    private static Step hallCamera(Stage stage, double angle, double distance, double height) {
        return sync(level -> {
            if (stage.realm == null || stage.hall == null) {
                return;
            }
            Vec3 c = Vec3.atBottomCenterOf(stage.hall).add(0.0, 2.0, 0.0);
            Vec3 dir = stage.front.yRot((float) Math.toRadians(angle));
            teleport(stage, c, c.add(dir.scale(distance)).add(0.0, height, 0.0), c);
        });
    }

    /** Kamera bei Manuel (wie bei Ventor): Drehung aus der Linie Manuel → Ritter (Grad), Abstand, Höhe über seiner Brust. */
    private static Step follow(Stage stage, double angle, double distance, double height) {
        return sync(level -> {
            if (stage.realm == null || !(stage.realm.getEntity(stage.manuel) instanceof DungeonMasterEntity manuel)) {
                return;
            }
            Vec3 c = manuel.position().add(0.0, 2.0, 0.0);
            Entity target = stage.realm.getEntity(stage.target);
            Vec3 toward = target != null ? target.position().subtract(manuel.position()).multiply(1.0, 0.0, 1.0) : stage.front;
            if (toward.lengthSqr() < 1.0e-3) {
                toward = stage.front;
            }
            Vec3 dir = toward.normalize().yRot((float) Math.toRadians(angle));
            Vec3 focus = c.add(toward.normalize().scale(Math.min(2.2, toward.length() * 0.35)));
            teleport(stage, c, c.add(dir.scale(distance)).add(0.0, height, 0.0), focus);
        });
    }

    /** Die gewürfelten Würfel von schräg oben, Manuel dahinter. */
    private static Step diceCamera(Stage stage) {
        return sync(level -> {
            if (stage.realm == null || stage.hall == null) {
                return;
            }
            Vec3 m = Vec3.atBottomCenterOf(stage.hall);
            Vec3 focus = m.add(stage.front.scale(2.2)).add(0.0, 0.7, 0.0);
            Vec3 eye = m.add(stage.front.scale(6.2)).add(new Vec3(-stage.front.z, 0.0, stage.front.x).scale(0.8)).add(0.0, 2.6, 0.0);
            teleport(stage, focus, eye, focus);
        });
    }

    /** Die Kamera nach {@code eye} (steigt, bis nichts zwischen ihr und {@code subject} steht), Blick auf {@code focus}. */
    private static void teleport(Stage stage, Vec3 subject, Vec3 eye, Vec3 focus) {
        ServerLevel realm = stage.realm;
        for (int i = 0; i < 12 && blocked(realm, eye, subject); i++) {
            eye = eye.add(0.0, 0.5, 0.0);
        }
        Vec3 look = focus.subtract(eye);
        float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
        player(realm).teleportTo(realm, eye.x, eye.y - 1.62, eye.z, Set.of(), yaw, pitch, true);
    }

    /** Steht ein fester Block zwischen {@code from} und {@code to}? */
    private static boolean blocked(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType()
                != HitResult.Type.MISS;
    }

    private static String look(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "%.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    private static void lightOf(ServerLevel level, BlockPos center, int radius, List<CompletableFuture<?>> pending) {
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++) {
            for (int cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }
}
