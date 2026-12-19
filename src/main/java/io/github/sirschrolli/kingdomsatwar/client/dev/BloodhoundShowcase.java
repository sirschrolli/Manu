package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Hideout;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.bloodhound.Bloodhound;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.Vec3;

/**
 * Der Bluthund im Bild ({@code bloodhound}, 3.4.8): eine Lichtung in der Taiga mit Fichten, Farn, Beerensträuchern und Podsol, im Osten
 * das Lager einer Bande (Feuer, Zelte, Kiste). Zwei wilde Bluthunde unter den Fichten, ein Gesicht von nah, die drei Gestalten mit
 * einem Welpen, aus eigener Sicht das Zähmen mit Fleisch (Herzen), die Witterung am Steckbrief, die Fährte (rostrote Krümel hinter
 * dem Hund, die Nase am Boden), das Geläut am Lager, der Hund stellt einen Banditen, und in der Dämmerung sitzt er am Feuer des Lagers.
 */
final class BloodhoundShowcase {
    /** Die Mitte der Lichtung (dort ist der Boden flach). */
    private static final BlockPos GLADE = new BlockPos(-31800, 92, -22400);
    private static final int WIDE = 56;
    private static final int DEEP = 48;
    /** Das Lager der Bande (die Mitte, wo das Feuer brennt; relativ zur Lichtung). */
    private static final int CAMP_X = 15;
    private static final int CAMP_Z = -2;
    private static final int SCHWARZLOH = 0;
    private static final int LEBERLOH = 1;
    private static final int ROT = 2;

    private BloodhoundShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile BlockPos camp;
        final List<UUID> cast = new ArrayList<>();
        volatile UUID star;
    }

    static void bloodhound(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "gamerule advance_time false",
                "gamerule advance_weather false", "gamerule max_block_modifications 2000000", "gamerule random_tick_speed 0", "time set 5000",
                "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + GLADE.getX() + " " + (GLADE.getY() + 10) + " " + (GLADE.getZ() + 20) + " 180 15"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Bluthund: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (GLADE.getX() - WIDE) >> 4; cx <= (GLADE.getX() + WIDE) >> 4; cx++) {
                for (int cz = (GLADE.getZ() - DEEP) >> 4; cz <= (GLADE.getZ() + DEEP) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.until(() -> stage.lit, 9000));
        steps.add(Step.waitTicks(40));

        // (einmal kurz im Überlebensmodus: das Biom ist entdeckt, die Anzeige der Heldenerfahrung verschwindet bis zu den Bildern)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 c = at(0, 10);
            look(player, c.x, c.y, c.z, c.x, c.y, c.z - 20.0);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        steps.add(Step.waitTicks(100));

        // ---- in der Taiga: zwei wilde Bluthunde unter den Fichten, einer mit der Nase am Boden
        steps.add(fov(60));
        steps.add(sync(level -> {
            clearPlants(level, -2, -2, 5);
            clearPlants(level, -4, 2, 2);
            Bloodhound nose = hound(level, at(-3.0, -2.8), 150.0f, SCHWARZLOH, false);
            nose.setTrailing(true);
            Bloodhound other = hound(level, at(-0.4, -0.2), 205.0f, ROT, false);
            other.setYHeadRot(235.0f);
            stage.cast.add(nose.getUUID());
            stage.cast.add(other.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, at(-4.0, 1.4).add(0.0, 1.05, 0.0), at(-1.7, -1.7).add(0.0, 0.5, 0.0))));
        settle(steps, "hound_taiga", 30);
        steps.add(sync(level -> clear(level, stage)));

        // ---- ein Gesicht von nah: die Falten, die tiefen Augen mit dem roten Lid, die Lefzen und die langen Ohren
        steps.add(sync(level -> {
            clearPlants(level, -4, 1, 4);
            stage.cast.add(hound(level, at(-4.0, 0.0), 30.0f, LEBERLOH, true).getUUID());
        }));
        steps.add(Step.server(level -> {
            Vec3 face = at(-4.0, 0.0).add(ahead(30.0f).scale(1.05)).add(0.0, 0.82, 0.0);
            Vec3 side = new Vec3(ahead(30.0f).z, 0.0, -ahead(30.0f).x);
            tp(level, stage, face.add(ahead(30.0f).scale(1.25)).add(side.scale(0.55)).add(0.0, 0.12, 0.0), face.add(0.0, -0.08, 0.0));
        }));
        settle(steps, "hound_gesicht", 25);
        steps.add(sync(level -> clear(level, stage)));

        // ---- die drei Gestalten (schwarzloh, leberloh, rot) und ein Welpe
        steps.add(fov(55));
        steps.add(sync(level -> {
            clearPlants(level, 0, 5, 5);
            float[] yaws = {14.0f, -6.0f, -18.0f};
            double[][] spots = {{-2.6, 3.4}, {0.0, 4.0}, {2.6, 3.4}};
            for (int i = 0; i < 3; i++) {
                Bloodhound hound = hound(level, at(spots[i][0], spots[i][1]), yaws[i], i, false);
                hound.setYHeadRot(yaws[i] + (i == 1 ? 12.0f : -10.0f));
                stage.cast.add(hound.getUUID());
            }
            Bloodhound puppy = hound(level, at(1.2, 5.8), -30.0f, ROT, false);
            puppy.setBaby(true);
            stage.cast.add(puppy.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, at(0.0, 8.6).add(0.0, 1.1, 0.0), at(0.0, 4.4).add(0.0, 0.55, 0.0))));
        settle(steps, "hound_gestalten", 30);
        steps.add(sync(level -> clear(level, stage)));
        steps.add(fov(70));

        // ---- aus eigener Sicht: mit Fleisch zähmen – Herzen über dem Hund
        steps.add(sync(level -> {
            clearPlants(level, -2, 7, 3);
            Bloodhound hound = hound(level, at(-2.0, 6.2), 0.0f, ROT, false);
            hound.setXRot(-24.0f);
            hound.xRotO = -24.0f;
            stage.cast.add(hound.getUUID());
            stage.star = hound.getUUID();
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.BEEF, 7));
            player.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
            player.getInventory().setItem(2, new ItemStack(Items.BREAD, 9));
            player.getInventory().setItem(3, new ItemStack(Items.LEAD, 2));
            player.getInventory().setSelectedSlot(0);
            Vec3 me = at(-1.9, 8.3);
            Vec3 head = at(-2.0, 6.2).add(0.0, 1.05, 1.0);
            look(player, me.x, me.y, me.z, head.x, head.y, head.z);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(120));
        steps.add(clearHud());
        steps.add(sync(level -> event(level, stage.star, (byte) 7)));
        steps.add(Step.waitTicks(4));
        steps.add(sync(level -> event(level, stage.star, (byte) 7)));
        steps.add(Step.waitTicks(3));
        steps.add(clearHud());
        steps.add(Step.screenshot("hound_zaehmen"));
        steps.add(sync(level -> clear(level, stage)));

        // ---- aus eigener Sicht: die Witterung – der Hund schnüffelt am Steckbrief
        steps.add(sync(level -> {
            clearPlants(level, -6, 5, 3);
            Bloodhound hound = hound(level, at(-6.0, 4.0), 0.0f, SCHWARZLOH, true);
            hound.setXRot(-32.0f);
            hound.xRotO = -32.0f;
            stage.cast.add(hound.getUUID());
            stage.star = hound.getUUID();
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            Gang gang = new Gang(9001, "Ulf", 3, 1, BlockPos.containing(at(CAMP_X, CAMP_Z)), 42, 0, 0L, Gang.CAMPED, Optional.empty(),
                    Optional.empty(), Optional.empty());
            player.getInventory().setItem(0, Bounties.poster(gang));
            player.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
            player.getInventory().setItem(2, new ItemStack(Items.BEEF, 5));
            player.getInventory().setItem(3, new ItemStack(Items.LEAD, 2));
            player.getInventory().setSelectedSlot(0);
            Vec3 me = at(-5.9, 5.9);
            Vec3 head = at(-6.0, 4.0).add(0.0, 0.85, 1.0);
            look(player, me.x, me.y, me.z, head.x, head.y, head.z);
        }));
        steps.add(Step.waitTicks(80));
        steps.add(clearHud());
        steps.add(sync(level -> event(level, stage.star, Bloodhound.EVENT_SNIFF)));
        steps.add(Step.waitTicks(8));
        steps.add(clearHud());
        steps.add(Step.screenshot("hound_witterung"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            clear(level, stage);
        }));
        steps.add(Step.waitTicks(20));

        // ---- die Fährte: mit der Nase am Boden auf dem Weg zum Lager, hinter ihm die rostroten Krümel
        steps.add(fov(60));
        steps.add(sync(level -> {
            clearPlants(level, 2, 0, 5);
            clearPlants(level, -4, 1, 4);
            clearPlants(level, 1, 3, 2);
            Bloodhound hound = hound(level, at(2.2, 0.2), -90.0f, LEBERLOH, true);
            hound.setTrailing(true);
            stage.cast.add(hound.getUUID());
            stage.star = hound.getUUID();
        }));
        steps.add(Step.server(level -> tp(level, stage, at(0.8, 3.7).add(0.0, 0.85, 0.0), at(0.9, 0.2).add(0.0, 0.3, 0.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(sync(level -> scentTrail(level)));
        steps.add(Step.waitTicks(3));
        steps.add(Step.screenshot("hound_faehrte"));
        steps.add(sync(level -> clear(level, stage)));

        // ---- am Lager: er schlägt an – die Banditen am Feuer schrecken auf
        steps.add(sync(level -> {
            clearPlants(level, CAMP_X - 6, CAMP_Z + 3, 5);
            clearPlants(level, CAMP_X - 6, CAMP_Z + 6, 2);
            Bloodhound hound = hound(level, camp(-5.8, 0.6), -90.0f, SCHWARZLOH, true);
            stage.cast.add(hound.getUUID());
            stage.star = hound.getUUID();
            stage.cast.add(bandit(level, ModEntities.BANDIT.get(), camp(0.7, 1.1), 100.0f).getUUID());
            stage.cast.add(bandit(level, ModEntities.BANDIT_ARCHER.get(), camp(-0.5, -1.6), 120.0f).getUUID());
            BanditEntity captain = bandit(level, Bounty.BANDIT_CAPTAIN.get(), camp(1.7, -0.3), 85.0f);
            captain.setVariant(1);
            captain.setCustomName(Gang.name("Ulf", 3));
            captain.setCustomNameVisible(true);
            stage.cast.add(captain.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, camp(-6.4, 3.7).add(0.0, 0.95, 0.0), camp(-3.0, 0.2).add(0.0, 0.85, 0.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(sync(level -> {
            purgeItems(level);
            event(level, stage.star, Bloodhound.EVENT_BAY);
            ShowcaseRunner.freezeAt(level.getGameTime() + 18);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("hound_lager"));
        steps.add(Step.thaw());
        steps.add(sync(level -> clear(level, stage)));

        // ---- gestellt: der Hund geht einen Banditen an, der zurückweicht
        steps.add(sync(level -> {
            clearPlants(level, CAMP_X - 1, CAMP_Z + 6, 4);
            clearPlants(level, CAMP_X + 3, CAMP_Z + 8, 2);
            BanditEntity bandit = bandit(level, ModEntities.BANDIT.get(), camp(-0.6, 4.4), 10.0f);
            bandit.setAggressive(true);
            stage.cast.add(bandit.getUUID());
            Bloodhound hound = hound(level, camp(-0.8, 6.6), 176.0f, ROT, true);
            hound.setAggressive(true);
            stage.cast.add(hound.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, camp(2.6, 7.4).add(0.0, 1.0, 0.0), camp(-0.7, 5.4).add(0.0, 0.85, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(sync(BloodhoundShowcase::purgeItems));
        settle(steps, "hound_gestellt", 10);
        steps.add(sync(level -> clear(level, stage)));

        // ---- in der Dämmerung: der Hund sitzt am Feuer des Lagers
        steps.add(fov(55));
        steps.add(Step.command("time set 12300"));
        steps.add(sync(level -> {
            clearPlants(level, CAMP_X + 2, CAMP_Z + 4, 2);
            Bloodhound hound = hound(level, camp(1.4, 1.1), -20.0f, LEBERLOH, true);
            hound.setOrderedToSit(true);
            hound.setInSittingPose(true);
            hound.setYHeadRot(-32.0f);
            stage.cast.add(hound.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, camp(2.4, 4.7).add(0.0, 1.0, 0.0), camp(0.9, 0.7).add(0.0, 0.55, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(sync(BloodhoundShowcase::purgeItems));
        settle(steps, "hound_abend", 10);
        steps.add(Step.quit());
    }

    private static Step fov(int degrees) {
        return Step.once(minecraft -> minecraft.options.fov().set(degrees));
    }

    // =====================================================================================
    // Die Hunde und die Bande
    // =====================================================================================

    /** Wohin er schaut (nach seinem Blickwinkel). */
    private static Vec3 ahead(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    private static Bloodhound hound(ServerLevel level, Vec3 at, float yaw, int look, boolean tame) {
        Bloodhound hound = Legends.BLOODHOUND.get().create(level, EntitySpawnReason.COMMAND);
        hound.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        turn(hound, yaw, 0.0f);
        hound.setVariant(look);
        if (tame) {
            hound.setTame(true, true);
        }
        hound.setNoAi(true);
        hound.setPersistenceRequired();
        level.addFreshEntity(hound);
        return hound;
    }

    private static <T extends BanditEntity> T bandit(ServerLevel level, EntityType<T> type, Vec3 at, float yaw) {
        T bandit = type.create(level, EntitySpawnReason.COMMAND);
        bandit.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        bandit.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.COMMAND, null);
        turn(bandit, yaw, 0.0f);
        bandit.setNoAi(true);
        bandit.setPersistenceRequired();
        level.addFreshEntity(bandit);
        return bandit;
    }

    private static void turn(Mob mob, float yaw, float pitch) {
        mob.setYRot(yaw);
        mob.yRotO = yaw;
        mob.setXRot(pitch);
        mob.xRotO = pitch;
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.yHeadRotO = yaw;
        mob.yBodyRotO = yaw;
    }

    private static void event(ServerLevel level, UUID id, byte event) {
        if (id != null && level.getEntity(id) instanceof Bloodhound hound) {
            level.broadcastEntityEvent(hound, event);
        }
    }

    /** Die Fährte hinter dem Hund: rostrote Krümel in einer sanften Schlangenlinie nach Westen. */
    private static void scentTrail(ServerLevel level) {
        DustParticleOptions scent = new DustParticleOptions(0xB0482E, 1.7f);
        RandomSource random = RandomSource.create(3480L);
        for (int i = 0; i < 90; i++) {
            double dx = 1.4 - i * 0.12;
            double dz = 0.15 + Math.sin(i * 0.09) * 0.55;
            Vec3 p = at(dx, dz);
            level.sendParticles(scent, p.x + (random.nextDouble() - 0.5) * 0.35, p.y + 0.08, p.z + (random.nextDouble() - 0.5) * 0.35, 1, 0.0,
                    0.0, 0.0, 0.0);
        }
    }

    /** Kein hohes Gras, kein Farn und keine Sträucher um diese Stelle (die Hunde stehen sonst bis zum Bauch darin). */
    private static void clearPlants(ServerLevel level, int cx, int cz, int radius) {
        for (int dx = cx - radius; dx <= cx + radius; dx++) {
            for (int dz = cz - radius; dz <= cz + radius; dz++) {
                if ((dx - cx) * (dx - cx) + (dz - cz) * (dz - cz) > radius * radius) {
                    continue;
                }
                BlockPos above = top(dx, dz).above();
                for (int y = 0; y < 2; y++) {
                    BlockState state = level.getBlockState(above.above(y));
                    if (!state.isAir() && !state.is(net.minecraft.tags.BlockTags.LOGS) && !state.is(net.minecraft.tags.BlockTags.LEAVES)) {
                        level.setBlock(above.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Alle Darsteller des letzten Bildes verschwinden (und was sie fallen ließen). */
    private static void clear(ServerLevel level, Stage stage) {
        for (UUID id : stage.cast) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                entity.discard();
            }
        }
        stage.cast.clear();
        purgeItems(level);
    }

    /** Was auf dem Boden liegt, kommt weg (es soll nichts im Bild herumliegen). */
    private static void purgeItems(ServerLevel level) {
        Vec3 c = at(0, 0);
        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(40))) {
            item.discard();
        }
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    // =====================================================================================
    // Bauen: eine Lichtung in der Taiga, im Osten das Lager
    // =====================================================================================

    /** Die Höhe des Bodens (oberster fester Block): sanfte Wellen, auf der Lichtung und am Lager flach. */
    private static int ground(int dx, int dz) {
        double h = 1.4 * Math.sin(dx * 0.07 + 0.9) * Math.cos(dz * 0.06 - 0.4) + 0.7 * Math.sin((dx - dz) * 0.1);
        double flat = Math.max(Math.exp(-(dx * dx + dz * dz) / (2.0 * 13.0 * 13.0)),
                Math.exp(-((dx - CAMP_X) * (dx - CAMP_X) + (dz - CAMP_Z) * (dz - CAMP_Z)) / (2.0 * 14.0 * 14.0)));
        double rim = Math.max(0.0, Math.abs(dx) - 42.0) * 0.3 + Math.max(0.0, Math.abs(dz) - 36.0) * 0.3;
        return GLADE.getY() + (int) Math.round(h * (1.0 - 0.95 * flat) + rim);
    }

    /** Die Lichtung, das Lager und der Weg dazwischen: dort kein hoher Farn. */
    private static boolean open(int dx, int dz) {
        if (dx * dx + dz * dz < 12 * 12) {
            return true;
        }
        return dx > -2 && dx < CAMP_X + 9 && Math.abs(dz - CAMP_Z) < 8;
    }

    /** Der Stand auf dem Boden an dieser Stelle (relativ zur Mitte). */
    private static Vec3 at(double dx, double dz) {
        return new Vec3(GLADE.getX() + dx, ground((int) Math.floor(dx), (int) Math.floor(dz)) + 1.0, GLADE.getZ() + dz);
    }

    /** Der Stand auf dem Boden relativ zum Feuer des Lagers. */
    private static Vec3 camp(double dx, double dz) {
        return at(CAMP_X + 0.5 + dx, CAMP_Z + 0.5 + dz);
    }

    private static BlockPos top(int dx, int dz) {
        return new BlockPos(GLADE.getX() + dx, ground(dx, dz), GLADE.getZ() + dz);
    }

    private static void build(ServerLevel level, Stage stage) {
        RandomSource random = RandomSource.create(3480L);
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -DEEP; dz <= DEEP; dz++) {
                int top = ground(dx, dz);
                BlockPos column = new BlockPos(GLADE.getX() + dx, 0, GLADE.getZ() + dz);
                double patch = Math.sin(dx * 0.19 + 0.3) * Math.cos(dz * 0.23 - 1.1) + 0.5 * Math.sin((dx + 2 * dz) * 0.12);
                boolean glade = dx * dx + dz * dz < 10 * 10 || (dx - CAMP_X) * (dx - CAMP_X) + (dz - CAMP_Z) * (dz - CAMP_Z) < 11 * 11;
                boolean podzol = patch > 0.7 && !glade;
                boolean coarse = !podzol && patch < -1.1;
                for (int y = GLADE.getY() - 8; y <= top; y++) {
                    BlockState state = y == top ? (podzol ? Blocks.PODZOL.defaultBlockState() : coarse ? Blocks.COARSE_DIRT.defaultBlockState() : grass)
                            : y >= top - 3 ? dirt : random.nextInt(6) == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    level.setBlock(column.atY(y), state, Block.UPDATE_CLIENTS);
                }
                for (int y = top + 1; y <= GLADE.getY() + 44; y++) {
                    if (!level.getBlockState(column.atY(y)).isAir()) {
                        level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                BlockPos above = column.atY(top + 1);
                int roll = random.nextInt(100);
                if (open(dx, dz)) {
                    if (roll < 10) {
                        level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (roll < 13) {
                        level.setBlock(above, Blocks.FERN.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                } else if (roll < 5) {
                    DoublePlantBlock.placeAt(level, Blocks.LARGE_FERN.defaultBlockState(), above, Block.UPDATE_CLIENTS);
                } else if (roll < 18) {
                    level.setBlock(above, Blocks.FERN.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (roll < 21 && !podzol) {
                    level.setBlock(above, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3), Block.UPDATE_CLIENTS);
                } else if (roll < 34) {
                    level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // ein paar bemooste Felsbrocken
        for (int[] rock : new int[][] {{-12, 8}, {9, 12}, {-16, -9}, {26, 9}, {-30, 14}}) {
            int top = ground(rock[0], rock[1]);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    for (int y = 1; y <= 2; y++) {
                        if (Math.abs(x) + Math.abs(z) + y <= 3 && random.nextInt(5) != 0) {
                            level.setBlock(new BlockPos(GLADE.getX() + rock[0] + x, top + y, GLADE.getZ() + rock[1] + z),
                                    random.nextBoolean() ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState(),
                                    Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
        // die Fichten und Kiefern rings um die Lichtung und das Lager
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        ResourceKey<Feature> spruce = TreeFeatures.SPRUCE;
        ResourceKey<Feature> pine = TreeFeatures.PINE;
        int[][] ring = {{-12, -10}, {-7, -14}, {1, -15}, {8, -13}, {-14, -1}, {-13, 6}, {-8, 13}, {0, 14}, {7, 12}, {-20, -18}, {-10, -24},
                {3, -24}, {12, -22}, {24, -14}, {30, -4}, {28, 8}, {20, 14}, {12, 22}, {2, 24}, {-10, 22}, {-20, 12}, {-24, 2}, {-26, -10},
                {-34, -24}, {-18, -32}, {8, -34}, {36, -26}, {38, 4}, {34, 20}, {22, 30}, {-4, 34}, {-22, 30}, {-36, 18}, {-40, -4},
                {44, -12}, {-44, -30}, {16, -30}, {-30, 34}, {42, 30}, {-8, -40}};
        int placed = 0;
        for (int i = 0; i < ring.length; i++) {
            int dx = ring[i][0];
            int dz = ring[i][1];
            BlockPos base = top(dx, dz);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos p = base.offset(x, 1, z);
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(p.below(), grass, Block.UPDATE_CLIENTS);
                }
            }
            if (features.getOrThrow(i % 3 == 0 ? pine : spruce).value().place(level, level.getChunkSource().getGenerator(), random, base.above())) {
                placed++;
            }
        }
        // das Biom: Taiga; erst alle Chunks laden, dann in Streifen füllen
        for (int cx = (GLADE.getX() - WIDE - 8) >> 4; cx <= (GLADE.getX() + WIDE + 8) >> 4; cx++) {
            for (int cz = (GLADE.getZ() - DEEP - 8) >> 4; cz <= (GLADE.getZ() + DEEP + 8) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level);
        for (int x = GLADE.getX() - WIDE - 8; x <= GLADE.getX() + WIDE + 8; x += 32) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:taiga", x, GLADE.getY() - 12, GLADE.getZ() - DEEP - 8,
                    Math.min(x + 31, GLADE.getX() + WIDE + 8), GLADE.getY() + 48, GLADE.getZ() + DEEP + 8));
        }
        // das Lager der Bande
        stage.camp = Hideout.build(level, BlockPos.containing(at(CAMP_X, CAMP_Z)), 3480L);
        KingdomsAtWar.LOGGER.info("[Showcase] Bluthund: Biom {}, {} von {} Bäumen, Lager bei {}", level.getBiome(GLADE).getRegisteredName(), placed,
                ring.length, stage.camp);
    }

    // =====================================================================================
    // Kamera
    // =====================================================================================

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = self(level, stage);
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f",
                player.getScoreboardName(), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
    private static Step sync(Consumer<ServerLevel> action) {
        AtomicBoolean queued = new AtomicBoolean();
        AtomicBoolean done = new AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Bluthund: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }
}
