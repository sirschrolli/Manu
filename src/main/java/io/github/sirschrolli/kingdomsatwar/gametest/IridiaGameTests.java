package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.ModGameTests.TEST_FUNCTIONS;

import io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind;
import io.github.sirschrolli.kingdomsatwar.arena.BossArenas;
import io.github.sirschrolli.kingdomsatwar.arena.BossFights;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadowPlan;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassBristleEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassFlitterEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaAct;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaForm;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.LiftSwarmEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.PetalWhirlEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing;
import io.github.sirschrolli.kingdomsatwar.iridia.IridiaCall;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Iridia, der Schmetterlings-Boss (2.0): ihre drei Gestalten, jeder Angriff, die Riesenwiese, das Hinein und das Zurück. */
final class IridiaGameTests {
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CATERPILLAR = TEST_FUNCTIONS.register("iridia_raupe", () -> IridiaGameTests::caterpillar);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHRYSALIS = TEST_FUNCTIONS.register("iridia_puppe", () -> IridiaGameTests::chrysalis);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUTTERFLY = TEST_FUNCTIONS.register("iridia_falter", () -> IridiaGameTests::butterfly);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIGHT = TEST_FUNCTIONS.register("iridia_kampf", () -> IridiaGameTests::fight);

    private IridiaGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, CATERPILLAR, "iridia_raupe", 1400);
        TownGameTests.own(event, CHRYSALIS, "iridia_puppe", 900);
        TownGameTests.own(event, BUTTERFLY, "iridia_falter", 1800);
        TownGameTests.own(event, FIGHT, "iridia_kampf", 3000);
    }

    // =====================================================================================
    // Der Ring: sie und ein Gegner auf freiem Feld
    // =====================================================================================

    private static final class Ring {
        final GameTestHelper helper;
        final ServerLevel level;
        final IridiaEntity boss;
        final ServerPlayer hero;
        final int ground;

        Ring(GameTestHelper helper, IridiaForm form) {
            TownGameTests.clearArea(helper);
            this.helper = helper;
            this.level = helper.getLevel();
            this.ground = TownGameTests.ground(helper);
            this.boss = Iridia.IRIDIA.get().create(this.level, EntitySpawnReason.EVENT);
            this.hero = MageGameTests.survivalPlayer(helper);
            this.hero.connection.markClientLoaded();                                              // (sonst ist er unverwundbar wie ein Spieler, der gerade erst lädt …
            this.hero.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);                   // … oder wie einer im Kreativmodus, in dem hier jeder beginnt)
            this.hero.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600.0);
            this.set(12.0, 30.0);
            this.level.addFreshEntity(this.boss);
            this.boss.setTarget(this.hero);
            this.boss.leap(form);
        }

        /** Stellt beide auf: sie im Norden mit Blick nach Süden, ihn im Süden mit Blick auf sie. */
        void set(double bossZ, double heroZ) {
            Vec3 b = this.helper.absoluteVec(new Vec3(24.0, this.ground, bossZ));
            Vec3 h = this.helper.absoluteVec(new Vec3(24.0, this.ground, heroZ));
            float yaw = (float) Math.toDegrees(Math.atan2(-(h.x - b.x), h.z - b.z));
            this.boss.snapTo(b.x, b.y, b.z, yaw, 0.0f);
            this.boss.setYBodyRot(yaw);
            this.boss.setYHeadRot(yaw);
            this.hero.snapTo(h.x, h.y, h.z, yaw + 180.0f, 0.0f);
            this.hero.setYHeadRot(yaw + 180.0f);
            this.hero.setDeltaMovement(Vec3.ZERO);
            this.hero.setHealth(this.hero.getMaxHealth());
            this.hero.setInvulnerableTime(0);
            Webbing.free(this.hero);
        }

        boolean hurt() {
            return this.hero.getHealth() < this.hero.getMaxHealth() - 0.5f;
        }

        <T extends Entity> List<T> near(Class<T> type) {
            return this.level.getEntitiesOfClass(type, this.boss.getBoundingBox().inflate(60.0));
        }

        void await(BooleanSupplier done, int ticks, String message, Runnable then) {
            ModGameTests.await(this.helper, done, ticks, () -> message + " (sie: " + this.boss.form() + "/" + this.boss.act() + " seit " + this.boss.actTime(0.0f) + " bei " + this.boss.position()
                    + ", er: " + this.hero.position() + ", " + this.hero.getHealth() + " Leben)", then);
        }

        void end() {
            for (Entity e : this.level.getEntitiesOfClass(Entity.class, this.boss.getBoundingBox().inflate(80.0), e -> e instanceof IridiaEntity || e instanceof GlassFlitterEntity
                    || e instanceof PetalWhirlEntity || e instanceof LiftSwarmEntity || e instanceof GlassBristleEntity)) {
                e.discard();
            }
            TownGameTests.leave(this.helper, this.hero);
            this.helper.succeed();
        }
    }

    /** Die Raupe: Biss, Seide, Dornen, Rad; ihre Kraft reicht bis zu zwei Dritteln, dann ist Schluss für diese Gestalt. */
    private static void caterpillar(GameTestHelper helper) {
        Ring r = new Ring(helper, IridiaForm.CATERPILLAR);
        helper.assertTrue(Hardness.isBoss(r.boss), "Sie gilt nicht als Boss");
        Hardness.strengthen(r.boss);                                                              // (in Spieltests ist die Härte der Mod sonst aus)
        helper.assertTrue(Math.abs(r.boss.getMaxHealth() - 900.0f) < 1.0f, "Sie hat " + r.boss.getMaxHealth() + " statt 900 Leben");
        helper.assertTrue(r.boss.getParts().length == 12, "Ihr Leib hat keine Glieder");
        r.set(12.0, 20.5);
        r.boss.act(IridiaAct.BITE);
        r.await(r::hurt, 40, "Der Biss trifft nicht", () -> {
            r.set(10.0, 26.0);
            r.boss.act(IridiaAct.SPIT);
            r.await(() -> Webbing.bound(r.hero), 90, "Die Seide fesselt nicht", () -> {
                r.set(12.0, 26.0);
                r.boss.act(IridiaAct.BRISTLES);
                r.await(() -> !r.near(GlassBristleEntity.class).isEmpty(), 40, "Keine Dornen fliegen", () -> r.await(r::hurt, 60, "Kein Dorn trifft", () -> {
                    r.set(12.0, 28.0);
                    r.boss.act(IridiaAct.CURL);
                    r.await(r::hurt, 140, "Das Rad überrollt ihn nicht", () -> {
                        // kein Schlag überspringt eine Gestalt
                        r.boss.act(IridiaAct.NONE);
                        r.boss.setInvulnerableTime(0);
                        r.boss.hurtServer(r.level, r.level.damageSources().playerAttack(r.hero), 5000.0f);
                        float share = r.boss.getHealth() / r.boss.getMaxHealth();
                        helper.assertTrue(Math.abs(share - 2.0f / 3.0f) < 0.01f, "Ein Schlag nimmt ihr mehr als diese Gestalt: " + share);
                        helper.assertTrue(r.boss.isAlive(), "Sie stirbt als Raupe");
                        r.await(() -> r.boss.form() == IridiaForm.CHRYSALIS, 400, "Sie verpuppt sich nicht", r::end);
                    });
                }));
            });
        });
    }

    /** Die Puppe: ruft Falter, stößt fort, zerbricht – dann ist der Falter noch nicht bei Kräften. */
    private static void chrysalis(GameTestHelper helper) {
        Ring r = new Ring(helper, IridiaForm.CHRYSALIS);
        r.set(14.0, 24.0);
        r.boss.act(IridiaAct.HANG);
        helper.assertTrue(r.boss.getHealth() <= r.boss.getMaxHealth() * 0.667f + 1.0f, "Als Puppe hat sie zu viel Kraft");
        r.await(() -> !r.near(GlassFlitterEntity.class).isEmpty(), 260, "Keine Falter kommen", () -> {
            GlassFlitterEntity flitter = r.near(GlassFlitterEntity.class).getFirst();
            flitter.hurtServer(r.level, r.level.damageSources().playerAttack(r.hero), 4.0f);
            helper.assertTrue(!flitter.isAlive(), "Ein Glasfalter hält mehr als einen Hieb aus");
            r.set(14.0, 19.0);
            Vec3 before = r.hero.position();
            r.boss.act(IridiaAct.PULSE);
            r.await(() -> r.hurt() || r.hero.getDeltaMovement().horizontalDistance() > 0.3, 60, "Der Lichtschlag stößt ihn nicht fort (stand bei " + before + ")", () -> {
                r.boss.act(IridiaAct.HANG);
                r.boss.setInvulnerableTime(0);
                r.boss.hurtServer(r.level, r.level.damageSources().playerAttack(r.hero), 5000.0f);
                helper.assertTrue(r.boss.act() == IridiaAct.TEAR, "Die Hülle reißt nicht: " + r.boss.act());
                r.await(() -> r.boss.form() == IridiaForm.BUTTERFLY && r.boss.act() == IridiaAct.HATCH, 90, "Kein Falter schlüpft", () ->
                        r.await(() -> r.boss.act() == IridiaAct.WEARY, 120, "Zu früh geschlüpft, und doch nicht müde", r::end));
            });
        });
    }

    /** Der Falter: die Augen (nur wer hinsieht), der Sturm, die Seide, der Schwarm, der Sturzflug, die Sicheln, das Ende. */
    private static void butterfly(GameTestHelper helper) {
        Ring r = new Ring(helper, IridiaForm.BUTTERFLY);
        // wer wegsieht, dem geschieht nichts
        r.set(12.0, 24.0);
        r.boss.act(IridiaAct.EYES);
        away(r, () -> {
            helper.assertTrue(!r.hurt(), "Der Bann trifft auch den, der wegsieht");
            r.set(12.0, 24.0);
            r.boss.act(IridiaAct.EYES);
            r.await(() -> r.boss.actTicksNow() > 32 && pulled(r), 90, "Wer hinsieht, wird nicht gezogen", () -> {
                r.set(12.0, 26.0);
                r.boss.act(IridiaAct.STORM);
                r.await(() -> r.near(PetalWhirlEntity.class).size() >= 2, 60, "Kein Wirbel entsteht", () -> r.await(r::hurt, 200, "Weder Sturm noch Wirbel treffen", () -> {
                    r.near(PetalWhirlEntity.class).forEach(Entity::discard);
                    r.set(12.0, 26.0);
                    r.boss.act(IridiaAct.SILK);
                    r.await(() -> Webbing.bound(r.hero), 90, "Ihre Seide fesselt nicht", () -> {
                        r.set(12.0, 26.0);
                        r.boss.act(IridiaAct.SWARM);
                        r.await(() -> !r.near(LiftSwarmEntity.class).isEmpty(), 60, "Kein Schwarm kommt", () -> {
                            double y = r.hero.getY();
                            r.await(() -> lifted(r, y), 160, "Der Schwarm hebt ihn nicht", () -> {
                                r.near(LiftSwarmEntity.class).forEach(Entity::discard);
                                r.set(12.0, 26.0);
                                r.boss.act(IridiaAct.RISE);
                                r.await(() -> r.boss.act() == IridiaAct.STUCK, 160, "Sie stürzt nicht herab", () -> {
                                    helper.assertTrue(r.hurt(), "Der Sturzflug trifft nicht: " + r.boss.position() + " und " + r.hero.position());
                                    r.set(12.0, 16.0);
                                    r.boss.act(IridiaAct.CLAWS);
                                    r.await(r::hurt, 40, "Die Sicheln treffen nicht", () -> dies(r));
                                });
                            });
                        });
                    });
                }));
            });
        });
    }

    /** Er dreht ihr den Rücken zu, bis die Augen sich schließen. */
    private static void away(Ring r, Runnable then) {
        r.await(() -> {
            float yaw = (float) Math.toDegrees(Math.atan2(-(r.hero.getX() - r.boss.getX()), r.hero.getZ() - r.boss.getZ()));
            r.hero.setYRot(yaw);
            r.hero.setYHeadRot(yaw);
            return r.boss.act() != IridiaAct.EYES;
        }, 120, "Die Augen schließen sich nicht", then);
    }

    private static boolean pulled(Ring r) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(r.boss.getX() - r.hero.getX()), r.boss.getZ() - r.hero.getZ()));
        r.hero.setYRot(yaw);
        r.hero.setXRot(-15.0f);
        r.hero.setYHeadRot(yaw);
        Vec3 to = r.boss.position().subtract(r.hero.position()).multiply(1.0, 0.0, 1.0).normalize();
        return r.hero.getDeltaMovement().dot(to) > 0.15 || r.hurt();
    }

    private static boolean lifted(Ring r, double y) {
        return r.hero.getY() > y + 3.0 || r.hero.getDeltaMovement().y > 0.25 || r.hero.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION);
    }

    private static void dies(Ring r) {
        r.boss.act(IridiaAct.NONE);
        r.boss.setInvulnerableTime(0);
        r.boss.hurtServer(r.level, r.level.damageSources().playerAttack(r.hero), 5000.0f);
        r.helper.assertTrue(r.boss.isDeadOrDying(), "Als Falter stirbt sie nicht: " + r.boss.getHealth());
        r.await(r.boss::isRemoved, IridiaEntity.DEATH_TICKS + 20, "Sie vergeht nicht", r::end);
    }

    // =====================================================================================
    // Der ganze Kampf auf der Wiese
    // =====================================================================================

    /**
     * Auf der Riesenwiese (weit draußen in der Testwelt): Nur wer den Falter getötet hat, kommt hinein; die Raupe kommt aus dem Gras, droht, und der Kampf beginnt. Gegen einen Kiesel gerollt,
     * liegt sie benommen da. Fällt sie, endet der Kampf, und er ist wieder zu Hause, mit allem, was er hat.
     */
    private static void fight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        helper.assertTrue(IridiaCall.CHANCE == 0.01f, "Ein Schmetterling unter hundert soll sie rufen");
        // die Karte der Wiese
        int dew = 0;
        int hard = 0;
        for (GiantMeadowPlan.Thing thing : GiantMeadowPlan.THINGS) {
            dew += thing.kind() == GiantMeadowPlan.Kind.DEW ? 1 : 0;
            hard += thing.kind().hard() ? 1 : 0;
        }
        helper.assertTrue(dew >= 3 && hard >= 5, "Auf der Wiese liegen nur " + dew + " Tautropfen und " + hard + " harte Dinge");
        helper.assertTrue(GiantMeadow.ground(0.0, 0.0) <= GiantMeadow.STEP, "Die Mitte ist zu hoch");
        BlockPos base = helper.absolutePos(BlockPos.ZERO);
        BlockPos center = new BlockPos((base.getX() >> 4 << 4) + 24_000, GiantMeadow.FLOOR_Y + 1, (base.getZ() >> 4 << 4) - 24_000);
        List<long[]> chunks = new ArrayList<>(BossArenas.chunks(center, 80));
        for (long[] c : chunks) {
            level.getChunk((int) c[0], (int) c[1]);
            level.setChunkForced((int) c[0], (int) c[1], true);
        }
        ServerPlayer hero = MageGameTests.survivalPlayer(helper);
        ServerPlayer friend = MageGameTests.survivalPlayer(helper);
        hero.connection.markClientLoaded();
        Vec3 home = helper.absoluteVec(new Vec3(20.5, TownGameTests.ground(helper), 20.5));
        hero.snapTo(home.x, home.y, home.z, 0.0f, 0.0f);
        friend.snapTo(home.x + 1.5, home.y, home.z, 0.0f, 0.0f);
        hero.getInventory().add(new ItemStack(Items.DIAMOND, 7));
        ModGameTests.await(helper, () -> {
            for (long[] c : chunks) {
                if (!level.areEntitiesLoaded(ChunkPos.pack((int) c[0], (int) c[1]))) {
                    return ModGameTests.awaitLoading(false);
                }
            }
            return true;
        }, 400, () -> "Die Chunks der Wiese laden nicht", () -> {
            long began = System.nanoTime();
            BossFights.Fight fight = BossArenas.pullAlone(hero, BossArenaKind.IRIDIA, level, 950, center, (arena, c) -> {
                GiantMeadow.begin(arena, c, 72).finish();
                return GiantMeadow.settle(arena, c);
            });
            long ms = (System.nanoTime() - began) / 1_000_000L;
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("Riesenwiese (Halbmesser 72) in {} ms", ms);
            Runnable clean = () -> {
                for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(center).inflate(120.0), e -> !(e instanceof ServerPlayer))) {
                    e.discard();
                }
                for (long[] c : chunks) {
                    level.setChunkForced((int) c[0], (int) c[1], false);
                }
                TownGameTests.leave(helper, hero, friend);
            };
            helper.assertTrue(fight != null, "Er kommt nicht hinein");
            helper.assertTrue(hero.position().distanceTo(Vec3.atCenterOf(center)) < 60.0, "Er steht nicht auf der Wiese: " + hero.position());
            helper.assertTrue(friend.position().distanceTo(home) < 4.0, "Sein Freund wurde mitgerissen");
            helper.assertTrue(level.noCollision(hero), "Er steckt fest: " + hero.position());
            helper.assertTrue(level.getBlockState(center.below()).isSolidRender() || !level.getBlockState(center.below()).isAir(), "Unter der Mitte ist kein Boden");
            List<IridiaEntity> there = level.getEntitiesOfClass(IridiaEntity.class, new AABB(center).inflate(80.0));
            helper.assertTrue(there.size() == 1, "Auf der Wiese sind " + there.size() + " Iridias");
            IridiaEntity boss = there.getFirst();
            helper.assertTrue(BossArenas.pullAlone(hero, BossArenaKind.IRIDIA, level, 951, center, GiantMeadow::settle) == null, "Er kommt zweimal hinein");
            ModGameTests.await(helper, () -> boss.act() == IridiaAct.NONE, 420, () -> "Der Kampf beginnt nicht: " + boss.act() + " bei " + boss.position(), () -> {
                helper.assertTrue(boss.isAlive() && boss.getHealth() == boss.getMaxHealth(), "Sie ist schon verletzt");
                crash(helper, level, boss, hero, center, () -> {
                    // ein Tautropfen heilt
                    GiantMeadowPlan.Thing drop = GiantMeadowPlan.THINGS.stream().filter(t -> t.kind() == GiantMeadowPlan.Kind.DEW).findFirst().orElseThrow();
                    hero.setHealth(6.0f);
                    hero.snapTo(center.getX() + 0.5 + drop.x(), center.getY() + 0.5, center.getZ() + 0.5 + drop.z(), 0.0f, 0.0f);
                    ModGameTests.await(helper, () -> hero.getHealth() > 9.0f, 20, () -> "Der Tautropfen heilt nicht: " + hero.getHealth(), () -> {
                        int glass = 0;
                        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(hero.position()).offset(-3, 0, -3), BlockPos.containing(hero.position()).offset(3, 4, 3))) {
                            glass += level.getBlockState(pos).is(net.minecraft.tags.BlockTags.IMPERMEABLE) ? 1 : 0;
                        }
                        helper.assertTrue(glass == 0, "Der Tropfen steht noch: " + glass + " Glas");
                        boss.leap(IridiaForm.BUTTERFLY);
                        hero.snapTo(center.getX() + 0.5, center.getY() + GiantMeadow.STEP, center.getZ() + 10.5, 180.0f, 0.0f);
                        boss.setInvulnerableTime(0);
                        boss.hurtServer(level, level.damageSources().playerAttack(hero), 5000.0f);
                        helper.assertTrue(boss.isDeadOrDying(), "Sie fällt nicht");
                        ModGameTests.await(helper, () -> hero.position().distanceTo(home) < 6.0, 900, () -> "Nach dem Sieg kommt er nicht nach Hause: " + hero.position(), () -> {
                            helper.assertTrue(hero.isAlive() && hero.getInventory().countItem(Items.DIAMOND) == 7, "Er hat unterwegs etwas verloren");
                            helper.assertTrue(BossArenas.fightOf(hero) == null, "Der Kampf ist noch eingetragen");
                            clean.run();
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Sie rollt gegen etwas Hartes und liegt benommen auf dem Rücken. */
    private static void crash(GameTestHelper helper, ServerLevel level, IridiaEntity boss, ServerPlayer hero, BlockPos center, Runnable then) {
        GiantMeadowPlan.Thing thing = GiantMeadowPlan.THINGS.stream().filter(t -> t.kind().hard() && t.height() > 2.0 && Math.hypot(t.x(), t.z()) < GiantMeadow.RADIUS - 6.0)
                .min(java.util.Comparator.comparingDouble(t -> Math.hypot(t.x(), t.z()))).orElseThrow();
        // von der Mitte aus gesehen dahinter steht er, davor sie
        double a = Math.atan2(thing.z(), thing.x());
        double near = Math.hypot(thing.x(), thing.z()) - thing.radius() - 14.0;
        double far = Math.hypot(thing.x(), thing.z()) + thing.radius() + 2.0;
        Vec3 from = new Vec3(center.getX() + 0.5 + Math.cos(a) * near, center.getY(), center.getZ() + 0.5 + Math.sin(a) * near);
        Vec3 to = new Vec3(center.getX() + 0.5 + Math.cos(a) * far, center.getY() + GiantMeadow.STEP, center.getZ() + 0.5 + Math.sin(a) * far);
        float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
        boss.snapTo(from.x, from.y, from.z, yaw, 0.0f);
        boss.setYBodyRot(yaw);
        boss.act(IridiaAct.CURL);
        ModGameTests.await(helper, () -> {
            hero.snapTo(to.x, to.y, to.z, 0.0f, 0.0f);
            hero.setHealth(hero.getMaxHealth());
            return boss.act() == IridiaAct.DAZED;
        }, 200, () -> "Sie prallt nicht gegen " + thing + ", sondern ist bei " + boss.position() + " in " + boss.act(), then);
    }
}
