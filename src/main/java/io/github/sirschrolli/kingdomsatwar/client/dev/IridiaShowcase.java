package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaAct;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaForm;
import java.util.Deque;
import java.util.Locale;
import java.util.UUID;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Iridia im Bild (2.0): die Riesenwiese, ihre drei Gestalten, jeder Angriff. */
final class IridiaShowcase {
    private static final int SLOT = 40;

    /** Was gerade auf der Wiese steht. */
    static final class Stage {
        final BlockPos center = BossArenaKind.center(SLOT, BossArenaKind.IRIDIA.arenaY(0));
        final Vec3 c = Vec3.atBottomCenterOf(this.center);
        volatile boolean ready;
        UUID boss = new UUID(0L, 0L);
        ServerPlayer hero;
        Vec3 heroAt = Vec3.ZERO;
        float heroYaw;
    }

    private IridiaShowcase() {}

    static ServerLevel meadow(ServerLevel any) {
        return any.getServer().getLevel(BossArenaKind.IRIDIA.level());
    }

    static IridiaEntity boss(ServerLevel any, Stage s) {
        return meadow(any).getEntity(s.boss) instanceof IridiaEntity iridia ? iridia : null;
    }

    private static IridiaEntity seen(Stage s) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && minecraft.level.getEntity(s.boss) instanceof IridiaEntity iridia ? iridia : null;
    }

    /** Die Wiese, der Ritter, die Raupe; die Kamera ist ein Zuschauer. */
    static void open(Deque<Step> steps, Stage s) {
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "difficulty normal", "gamerule show_advancement_messages false", "gamerule show_death_messages false",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(0.5);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.server(any -> {
            ServerLevel level = meadow(any);
            long began = System.nanoTime();
            Vec3 start = GiantMeadow.prepare(level, s.center);
            KingdomsAtWar.LOGGER.info("[Showcase] Riesenwiese gebaut in {} ms, Start {}", (System.nanoTime() - began) / 1_000_000L, start);
            IridiaEntity iridia = level.getEntitiesOfClass(IridiaEntity.class, new AABB(s.center).inflate(90.0)).getFirst();
            s.boss = iridia.getUUID();
            s.heroAt = start;
            s.heroYaw = 180.0f;
            s.hero = ShowcaseGuest.join(level, "Ritter", start, 180.0f, new ItemStack(Items.NETHERITE_SWORD), GameType.SURVIVAL, hero -> {
                hero.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                hero.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                hero.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                hero.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            });
            s.hero.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
            s.hero.setHealth(1000.0f);
            s.ready = true;
        }));
        steps.add(Step.until(() -> s.ready, 9000));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run tp @s %.1f %.1f %.1f 180 0", BossArenaKind.IRIDIA.level().identifier(),
                s.c.x, s.c.y + 8.0, s.c.z + 30.0))));
        steps.add(Step.until(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.level != null && minecraft.player != null && minecraft.level.dimension() == BossArenaKind.IRIDIA.level();
        }, 2400));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(4000));
        steps.add(Step.waitTicks(60));
    }

    static void eye(Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    /** Blick von und nach (von der Mitte der Wiese aus). */
    static Step look(Stage s, double ex, double ey, double ez, double tx, double ty, double tz) {
        return Step.once(minecraft -> eye(s.c.add(ex, ey, ez), s.c.add(tx, ty, tz)));
    }

    /** Stellt beide auf und lässt sie {@code act} tun (von der Mitte aus: sie bei (bx, bz) mit Blick auf ihn, er bei (hx, hz)). */
    static Step play(Stage s, IridiaForm form, IridiaAct act, double bx, double by, double bz, double hx, double hz) {
        return Step.server(any -> {
            IridiaEntity iridia = boss(any, s);
            if (iridia == null) {
                KingdomsAtWar.LOGGER.warn("[Showcase] Iridia ist fort");
                return;
            }
            if (iridia.form() != form) {
                iridia.leap(form);
            }
            Vec3 b = s.c.add(bx, by + GiantMeadow.ground(bx, bz), bz);
            Vec3 h = s.c.add(hx, GiantMeadow.ground(hx, hz), hz);
            float yaw = (float) Math.toDegrees(Math.atan2(-(h.x - b.x), h.z - b.z));
            iridia.snapTo(b.x, b.y, b.z, yaw, 0.0f);
            iridia.setYBodyRot(yaw);
            iridia.setYHeadRot(yaw);
            iridia.setTarget(s.hero);
            // was vom letzten Bild noch umherwirbelt, ist fort
            for (net.minecraft.world.entity.Entity e : meadow(any).getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(s.center).inflate(90.0),
                    e -> e instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.PetalWhirlEntity || e instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.LiftSwarmEntity
                            || form != IridiaForm.CHRYSALIS && e instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassFlitterEntity)) {
                e.discard();
            }
            put(s, h, yaw + 180.0f);
            iridia.act(act);
        });
    }

    static void put(Stage s, Vec3 at, float yaw) {
        s.heroAt = at;
        s.heroYaw = yaw;
        s.hero.snapTo(at.x, at.y, at.z, yaw, -12.0f);
        s.hero.setYBodyRot(yaw);
        s.hero.setYHeadRot(yaw);
        s.hero.setDeltaMovement(Vec3.ZERO);
        s.hero.setHealth(s.hero.getMaxHealth());
        io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing.free(s.hero);
    }

    /** Wartet, bis man sie {@code act} seit so vielen Ticks tun sieht. */
    private static Step at(Stage s, IridiaAct act, int tick) {
        return Step.until(() -> {
            IridiaEntity iridia = seen(s);
            return iridia != null && iridia.act() == act && iridia.actTime(0.0f) >= tick;
        }, 400);
    }

    private static void still(Deque<Step> steps, String name, Step... before) {
        if (!Step.wanted(name)) {
            return;
        }
        for (Step step : before) {
            steps.add(step);
        }
        steps.add(Step.server(any -> any.getServer().tickRateManager().setFrozen(true)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot(name));
        steps.add(Step.thaw());
    }

    /** Ein Bild von allem. */
    static void stills(Deque<Step> steps) {
        Stage s = new Stage();
        open(steps, s);
        still(steps, "01_start", look(s, 0.6, 3.6, 43.0, 0.0, 12.0, -20.0));
        still(steps, "02_wiese", look(s, 2.0, 30.0, 30.0, 0.0, 2.0, -10.0));
        still(steps, "03_raupe_kriecht", play(s, IridiaForm.CATERPILLAR, IridiaAct.NONE, -14.0, 0.0, -14.0, 12.0, 12.0), Step.waitTicks(70), look(s, 15.0, 5.0, 2.0, -2.0, 2.5, -2.0));
        still(steps, "04_drohen", play(s, IridiaForm.CATERPILLAR, IridiaAct.THREATEN, 0.0, 0.0, -6.0, 0.0, 8.0), at(s, IridiaAct.THREATEN, 30), look(s, 7.0, 3.0, 9.5, -0.5, 5.0, -2.0));
        still(steps, "05_biss", play(s, IridiaForm.CATERPILLAR, IridiaAct.BITE, 0.0, 0.0, -6.0, 0.0, 2.6), at(s, IridiaAct.BITE, 17), look(s, 10.5, 3.4, 3.0, 0.0, 3.0, -1.5));
        still(steps, "06_seide", play(s, IridiaForm.CATERPILLAR, IridiaAct.SPIT, 0.0, 0.0, -10.0, 0.0, 9.0), at(s, IridiaAct.SPIT, 22), look(s, 11.0, 4.4, 9.0, 0.0, 3.6, -3.0));
        still(steps, "07_dornen", play(s, IridiaForm.CATERPILLAR, IridiaAct.BRISTLES, 0.0, 0.0, -8.0, 0.0, 8.0), at(s, IridiaAct.BRISTLES, 25), look(s, 13.0, 5.0, 8.0, 0.0, 3.0, -8.0));
        still(steps, "08_rad", play(s, IridiaForm.CATERPILLAR, IridiaAct.CURL, -12.0, 0.0, -12.0, 10.0, 14.0), at(s, IridiaAct.ROLL, 14), look(s, 11.0, 4.0, 4.0, -4.0, 3.5, -4.0));
        still(steps, "09_benommen", play(s, IridiaForm.CATERPILLAR, IridiaAct.DAZED, 0.0, 0.0, -6.0, 0.0, 6.0), at(s, IridiaAct.DAZED, 30), look(s, 11.0, 4.6, 4.0, 0.0, 2.0, -6.0));
        still(steps, "10_spinnen", play(s, IridiaForm.CATERPILLAR, IridiaAct.LEAVE, 0.0, 0.0, -10.0, 4.0, -2.0), at(s, IridiaAct.SPIN, 62), look(s, 11.0, 4.0, 2.0, 0.0, 10.0, -16.0));
        still(steps, "11_puppe", play(s, IridiaForm.CHRYSALIS, IridiaAct.HANG, 0.0, 0.0, -16.0, 3.0, -2.0), Step.waitTicks(140), look(s, 9.0, 3.0, 3.0, 0.0, 11.0, -16.0));
        still(steps, "12_lichtschlag", Step.server(any -> boss(any, s).act(IridiaAct.PULSE)), at(s, IridiaAct.PULSE, 36), look(s, 11.0, 6.0, 5.0, 0.0, 8.0, -16.0));
        still(steps, "13_schlupf", play(s, IridiaForm.BUTTERFLY, IridiaAct.HATCH, 0.0, 6.0, -14.0, 2.0, 4.0), at(s, IridiaAct.HATCH, 84), look(s, 5.0, 3.5, 11.0, 0.0, 10.0, -14.0));
        still(steps, "14_falter", play(s, IridiaForm.BUTTERFLY, IridiaAct.NONE, 0.0, 3.0, -8.0, 2.0, 8.0), Step.waitTicks(4), look(s, 8.0, 3.2, 15.0, 0.0, 8.0, -8.0));
        still(steps, "15_augen", play(s, IridiaForm.BUTTERFLY, IridiaAct.EYES, 0.0, 2.0, -8.0, 1.0, 8.0), at(s, IridiaAct.EYES, 46), look(s, 3.0, 3.0, 13.5, 0.0, 6.6, -8.0));
        still(steps, "16_sturm", play(s, IridiaForm.BUTTERFLY, IridiaAct.STORM, 0.0, 2.0, -12.0, 1.0, 8.0), at(s, IridiaAct.STORM, 62), look(s, 9.0, 5.0, 17.0, 0.0, 6.0, -8.0));
        still(steps, "17_schwarm", play(s, IridiaForm.BUTTERFLY, IridiaAct.SWARM, 0.0, 3.0, -12.0, 1.0, 6.0), at(s, IridiaAct.SWARM, 36), look(s, 7.0, 4.0, 14.0, 0.5, 4.0, 0.0));
        still(steps, "18_schwarm_hoch", at(s, IridiaAct.SWARM, 58), look(s, 8.0, 5.0, 16.0, 0.5, 7.0, 4.0));
        still(steps, "19_sturz", play(s, IridiaForm.BUTTERFLY, IridiaAct.RISE, 0.0, 3.0, -8.0, 1.0, 6.0), at(s, IridiaAct.DIVE, 6), look(s, 13.0, 4.0, 13.0, 0.0, 9.0, -2.0));
        still(steps, "20_steckt", at(s, IridiaAct.STUCK, 16), look(s, 11.0, 4.0, 15.0, 0.5, 4.0, 4.0));
        still(steps, "21_sicheln", play(s, IridiaForm.BUTTERFLY, IridiaAct.CLAWS, 0.0, 1.0, 0.0, 0.0, 4.6), at(s, IridiaAct.CLAWS, 9), look(s, 7.5, 3.0, 8.5, 0.0, 4.4, 1.5));
        still(steps, "22_ende", play(s, IridiaForm.BUTTERFLY, IridiaAct.NONE, 0.0, 3.0, -8.0, 2.0, 8.0), Step.server(any -> {
            IridiaEntity iridia = boss(any, s);
            iridia.setInvulnerableTime(0);
            iridia.hurtServer(meadow(any), meadow(any).damageSources().playerAttack(s.hero), 5000.0f);
        }), Step.until(() -> seen(s) == null || seen(s).deathTime >= 92, 300), look(s, 8.0, 3.6, 12.0, 0.0, 6.0, -8.0));
        still(steps, "23_scherben", Step.until(() -> seen(s) == null || seen(s).deathTime >= 104, 300), look(s, 8.0, 3.6, 12.0, 0.0, 6.0, -8.0));
        still(steps, "24_frei", Step.until(() -> seen(s) == null || seen(s).deathTime >= 124, 300), look(s, 8.0, 3.6, 14.0, 0.0, 8.0, -8.0));
        steps.add(Step.server(any -> ShowcaseGuest.leave(meadow(any), s.hero)));
    }

    /** Wie sie ruft – und was man mit eigenen Augen sieht: der Strudel, das Schrumpfen, die gläsernen Flügel, die Wiese, der Bann. */
    static void call(Deque<Step> steps) {
        Stage s = new Stage();
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "difficulty normal", "gamerule show_advancement_messages false", "gamerule advance_time false",
                "time set 2500", "gamemode survival", "attribute @s minecraft:max_health base set 1000", "effect give @s minecraft:instant_health 1 20 true"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(0.5);
            minecraft.options.fov().set(70);
            minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.hud(false));
        // (steht er noch auf der Wiese einer anderen Szene, geht es erst nach Hause)
        steps.add(Step.command("execute in minecraft:overworld run spreadplayers 0 0 0 4 false @s"));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(2000));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            BlockPos at = player.blockPosition();
            var random = net.minecraft.util.RandomSource.create(4L);
            net.minecraft.world.level.block.Block[] flowers = {net.minecraft.world.level.block.Blocks.POPPY, net.minecraft.world.level.block.Blocks.DANDELION, net.minecraft.world.level.block.Blocks.OXEYE_DAISY,
                    net.minecraft.world.level.block.Blocks.CORNFLOWER, net.minecraft.world.level.block.Blocks.ALLIUM, net.minecraft.world.level.block.Blocks.SHORT_GRASS};
            for (int i = 0; i < 260; i++) {
                BlockPos pos = at.offset(random.nextInt(33) - 16, 0, random.nextInt(33) - 16);
                if (level.getBlockState(pos).isAir() && !pos.equals(at) && level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) {
                    level.setBlock(pos, flowers[random.nextInt(flowers.length)].defaultBlockState(), 2);
                }
            }
        }));
        steps.add(Step.waitTicks(40));
        if (Step.wanted("film_ruf")) {
            steps.add(Step.record("film_ruf", 98, f -> {
                if (f == 2) {
                    Minecraft.getInstance().player.connection.sendCommand("kaw falter");
                }
            }, f -> 2, t -> { }));
        } else {
            steps.add(Step.command("kaw falter"));
        }
        steps.add(Step.until(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.level != null && minecraft.player != null && minecraft.level.dimension() == BossArenaKind.IRIDIA.level();
        }, 2400));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
        steps.add(Step.hud(true));
        steps.add(Step.screenshot("30_zu"));
        steps.add(Step.waitTicks(24));
        steps.add(Step.screenshot("31_auf"));
        steps.add(Step.waitForChunks(2000));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("32_da"));
        steps.add(Step.server(any -> {
            ServerLevel level = meadow(any);
            ServerPlayer player = any.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos center = BossArenaKind.center(player.getBlockX() / 4096, BossArenaKind.IRIDIA.arenaY(0));
            var fight = io.github.sirschrolli.kingdomsatwar.arena.BossArenas.fightOf(player);
            Vec3 c = Vec3.atBottomCenterOf(fight == null ? center : fight.center());
            IridiaEntity iridia = level.getEntitiesOfClass(IridiaEntity.class, new AABB(BlockPos.containing(c)).inflate(90.0)).getFirst();
            s.boss = iridia.getUUID();
            iridia.leap(IridiaForm.BUTTERFLY);
            iridia.snapTo(c.x, c.y + 2.2, c.z - 2.0, 0.0f, 0.0f);
            player.teleportTo(level, c.x + 0.5, c.y + GiantMeadow.ground(0.5, 11.0), c.z + 11.0, java.util.Set.of(), 180.0f, -18.0f, true);
            iridia.act(IridiaAct.EYES);
        }));
        steps.add(at(s, IridiaAct.EYES, 20));
        steps.add(Step.screenshot("33_augen_auf"));
        steps.add(at(s, IridiaAct.EYES, 42));
        steps.add(Step.screenshot("34_bann"));
        steps.add(at(s, IridiaAct.EYES, 52));
        steps.add(Step.screenshot("35_bann_stark"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("36_danach"));
    }

    /** Ein Film: Tick für Tick, die Kamera fährt von selbst (Orte von der Mitte aus). */
    static void film(Deque<Step> steps, Stage s, String name, int ticks, IntConsumer before, DoubleFunction<Vec3[]> path) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(Step.record(name, ticks, before, f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(s.c.add(now[0]), s.c.add(now[1]));
        }));
    }
}
