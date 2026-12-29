package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttack.Situation;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Die Kampfkunst der Herrscher (seit 2.0). Alles ist Waffenkunst, nichts Magie: Harald lässt mit dem Hammer den Boden beben und deckt sich
 * hinter seinem Turmschild, Morwen mäht in weiten Bögen, hakt ein und zieht heran, Kasimir treibt seine Doppelklinge wie ein Rad vor sich
 * her, Ansgar pariert und antwortet. In der zweiten Phase kommen neue Attacken dazu.
 */
public final class RulerAttacks {
    private static final Map<RulerLook, List<RulerAttack>> ALL = new EnumMap<>(RulerLook.class);

    /** So hoch über dem Boden ist man vor einer Bebenwelle sicher. */
    static final double HOP = 0.45;

    static {
        ALL.put(RulerLook.HARALD, both(harald(), RulerArts.harald()));
        ALL.put(RulerLook.MORWEN, both(morwen(), RulerArts.morwen()));
        ALL.put(RulerLook.KASIMIR, both(kasimir(), RulerArts.kasimir()));
        ALL.put(RulerLook.ANSGAR, both(ansgar(), RulerArts.ansgar()));
        ALL.put(RulerLook.KNIGHT, LordArts.knight());
        ALL.put(RulerLook.BRUTE, LordArts.brute());
        ALL.put(RulerLook.FENCER, LordArts.fencer());
        ALL.put(RulerLook.FOX, LordArts.fox());
    }

    private static List<RulerAttack> both(List<RulerAttack> first, List<RulerAttack> more) {
        List<RulerAttack> all = new ArrayList<>(first);
        all.addAll(more);
        return List.copyOf(all);
    }

    private RulerAttacks() {}

    public static List<RulerAttack> of(RulerLook look) {
        return ALL.get(look);
    }

    // =====================================================================================
    // König Harald
    // =====================================================================================

    private static List<RulerAttack> harald() {
        return List.of(
                RulerAttack.of("hieb").range(0.0, 4.2).weight(12.0f).rest(36, 12).track(10, 9.0f).first()
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 88.0f, 15.0f, 0.9, 0.22)))
                        .follow("rueckhand", 0.62f, 21),
                RulerAttack.of("rueckhand").range(0.0, 4.0).weight(7.0f).rest(50, 14).track(9, 9.0f).first()
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 88.0f, 14.0f, 0.9, 0.22)))
                        .follow("beben", 0.34f, 19),
                RulerAttack.of("beben").range(0.0, 5.0).weight(9.0f).rest(120, 20).track(15, 7.0f).first().heavy()
                        .favor(s -> s.foes() > 1 ? 1.8 : s.blocking() ? 1.6 : 1.0)
                        .begin((lord, level, i) -> lord.sound(ModSounds.ROBBER_KNIGHT_STEP.get(), 1.6f, 0.7f))
                        .on("hit", (lord, level, i) -> slam(lord, level, 2.7, 18.0f, 8.0f, 8.5)),
                RulerAttack.of("schildstoss").range(1.4, 6.0).weight(8.0f).rest(90, 10).track(7, 14.0f).first().heavy()
                        .favor(s -> s.busy() ? 3.0 : s.distance() > 3.6 ? 1.6 : 1.0)
                        .each((lord, level, t) -> {
                            if (t < 8 || t > 13) {
                                return;
                            }
                            for (LivingEntity victim : lord.around(level, 1.5)) {
                                if (lord.angleTo(victim) < 65.0f && lord.once(victim)) {
                                    lord.sound(ModSounds.ROBBER_KNIGHT_BASH.get(), 2.2f, 0.85f);
                                    lord.strike(level, victim, 8.0f, lord.forward(), 1.5, 0.35);
                                    victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 45, 2), lord);
                                }
                            }
                        })
                        .follow("hieb", 0.5f, 16),
                // der Schildwall: Er deckt sich; wer zu oft dagegenschlägt, bekommt die Antwort
                RulerAttack.of("wall").range(1.0, 16.0).weight(6.0f).rest(190, 4).track(999, 4.0f).first()
                        .favor(s -> s.arrows() > 1 ? 7.0 : s.struck() > 2 ? 4.0 : s.shooting() && s.distance() > 6.0 ? 4.0 : 0.6)
                        .begin((lord, level, i) -> lord.sound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.4f, 0.7f))
                        .each((lord, level, t) -> {
                            LivingEntity target = lord.getTarget();
                            if (target == null) {
                                lord.interrupt(6);
                                return;
                            }
                            double d = lord.flat(target);
                            if (d > 3.2) {
                                lord.slide(lord.forward(), 0.075);
                            }
                            if (lord.blocked >= 3 && d < 5.0) {
                                lord.start(level, "konter");
                            } else if (t > 34 && d > 5.0 && d < 15.0) {
                                lord.start(level, "sturm");
                            } else if (t > 58) {
                                lord.start(level, d < 4.6 ? "konter" : "schildstoss");
                            }
                        }),
                RulerAttack.of("konter").weight(0.0f).rest(0, 14).track(4, 16.0f).first().heavy()
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 80.0f, 17.0f, 0.7, 0.62))),
                // der Ansturm hinter dem Schild: geradeaus, kaum zu lenken – an der Wand rennt er sich fest
                RulerAttack.of("sturm").range(6.0, 17.0).weight(9.0f).rest(170, 16).track(4, 16.0f).first().heavy()
                        .favor(s -> s.shooting() || s.fleeing() ? 2.6 : 1.0)
                        .begin((lord, level, i) -> lord.sound(ModSounds.SOLDIER_WARCRY.get(), 1.6f, 0.7f))
                        .each(RulerAttacks::storm),

                RulerAttack.of("dreischlag").range(0.0, 4.6).weight(13.0f).rest(90, 18).track(41, 6.5f).second()
                        .on("hit", (lord, level, i) -> {
                            if (i < 2) {
                                thud(lord, level, lord.sweep(level, i, 92.0f, 12.0f, 0.7, 0.2));
                            } else {
                                slam(lord, level, 2.6, 18.0f, 8.0f, 7.0);
                            }
                        }),
                RulerAttack.of("wirbel").range(0.0, 6.5).weight(9.0f).rest(230, 24).track(12, 12.0f).second()
                        .favor(s -> s.foes() > 1 ? 2.4 : 1.0)
                        .each((lord, level, t) -> {
                            LivingEntity target = lord.getTarget();
                            if (t > 16 && t < 56 && target != null) {
                                lord.slide(lord.toward(target.position()), 0.115);
                            }
                            if (t > 16 && t < 56 && t % 7 == 0) {
                                lord.sound(ModSounds.ROBBER_KNIGHT_WHIRL.get(), 1.8f, 0.7f + t * 0.004f);
                                lord.dust(level, lord.position(), 8, 1.4);
                            }
                        })
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 180.0f, 9.0f, 0.95, 0.28))),
                RulerAttack.of("sprung").range(4.5, 13.0).weight(12.0f).rest(130, 20).track(7, 20.0f).second().heavy()
                        .favor(s -> s.shooting() || s.busy() || s.fleeing() ? 2.2 : 1.0)
                        .on("jump", (lord, level, i) -> pounce(lord, level, 15, 2.6, 11.0, 3.0))
                        .on("hit", (lord, level, i) -> slam(lord, level, 3.2, 20.0f, 9.0f, 9.0)),
                RulerAttack.of("erdspalter").range(2.0, 12.0).weight(10.0f).rest(110, 16).track(14, 9.0f).second().heavy()
                        .favor(s -> s.distance() > 4.5 ? 1.8 : 0.8)
                        .on("hit", RulerAttacks::cleave));
    }

    /** Wuchtiger Klang und Staub, wenn der Hammer etwas trifft. */
    static void thud(RealmLordEntity lord, ServerLevel level, List<LivingEntity> victims) {
        if (!victims.isEmpty()) {
            lord.sound(ModSounds.ROBBER_KNIGHT_BASH.get(), 1.8f, 0.72f);
            lord.quake(level, 10.0, 0.35f, 6);
        }
    }

    /** Der Hammer schlägt in den Boden: Wer darunter steht, wird schwer getroffen; eine Welle läuft durch den Boden – man kann darüberspringen. */
    static void slam(RealmLordEntity lord, ServerLevel level, double radius, float damage, float wave, double range) {
        slam(lord, level, 1.9 * lord.look().scale(), radius, damage, wave, range);
    }

    /** {@code ahead}: so weit vor ihm schlägt es ein. */
    static void slam(RealmLordEntity lord, ServerLevel level, double ahead, double radius, float damage, float wave, double range) {
        Vec3 at = lord.ground(lord.position().add(lord.forward().scale(ahead)));
        lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 3.0f, 0.75f);
        lord.sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.0f, 0.8f);
        lord.quake(level, 24.0, 1.1f, 14);
        lord.dust(level, at, 60, 1.3);
        lord.fresh();
        for (LivingEntity victim : lord.near(level, at, radius * 0.72, 2.0)) {
            if (lord.once(victim)) {
                lord.strike(level, victim, damage, flat(at, victim, lord), 0.8, 0.5);
            }
        }
        float grow = 0.42f;
        SpellFxEntity.create(level, SpellFxEntity.Kind.QUAKE, at, null, 0, (int) Math.ceil((range - 1.2) / grow) + 7, 1.2f).param(grow)
                .onTick(fx -> {
                    double r = fx.ringRadius(0.0f);
                    if (r > range) {
                        return;                                                     // nur noch die letzten Brocken fallen
                    }
                    for (LivingEntity victim : lord.near(level, at, r + 0.3, 1.5)) {
                        double d = Math.hypot(victim.getX() - at.x, victim.getZ() - at.z);
                        if (d > r - 0.9 && victim.getY() < at.y + HOP && lord.once(victim)) {
                            lord.strike(level, victim, wave, flat(at, victim, lord), 0.55, 0.42);
                        }
                    }
                }).spawn();
    }

    /** Der Ansturm: hinter dem Schild geradeaus; wen er trifft, den wirft er um – rennt er gegen eine Wand, taumelt er. */
    private static void storm(RealmLordEntity lord, ServerLevel level, int t) {
        LivingEntity target = lord.getTarget();
        if (t < 6) {
            lord.slide(lord.forward(), 0.05 * t);
            return;
        }
        if (target != null && t < 26) {
            lord.turnTo(target.position(), 2.4f);
        }
        lord.slide(lord.forward(), 0.46);
        if (t % 4 == 0) {
            lord.sound(ModSounds.ROBBER_KNIGHT_STEP.get(), 1.7f, 0.65f);
            lord.dust(level, lord.position(), 8, 0.4);
            lord.quake(level, 12.0, 0.25f, 4);
        }
        for (LivingEntity victim : lord.around(level, 1.25)) {
            if (lord.angleTo(victim) < 75.0f && lord.once(victim)) {
                lord.sound(ModSounds.ROBBER_KNIGHT_BASH.get(), 2.4f, 0.8f);
                lord.strike(level, victim, 14.0f, lord.forward(), 1.9, 0.5);
                lord.blocked++;
            }
        }
        if (lord.horizontalCollision && t > 9) {
            lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 2.6f, 0.8f);
            lord.quake(level, 18.0, 0.9f, 12);
            lord.dust(level, lord.position().add(lord.forward()), 30, 0.6);
            lord.stagger();
        } else if (t > 46 || lord.blocked > 0 && t % 13 == 6) {
            lord.interrupt(16);
        }
    }

    /** Ein Sprung mitten auf den Gegner (Kreis am Boden, ehe er landet). */
    static void pounce(RealmLordEntity lord, ServerLevel level, int ticks, double height, double far, double radius) {
        LivingEntity target = lord.getTarget();
        Vec3 aim = target == null ? lord.position().add(lord.forward().scale(5.0))
                : target.position().add(target.getDeltaMovement().multiply(6.0, 0.0, 6.0));
        Vec3 way = aim.subtract(lord.position()).multiply(1.0, 0.0, 1.0);
        double d = way.length();
        // er landet so, dass die Waffe das Ziel trifft, nicht er selbst
        double stop = Mth.clamp(d - 1.7 * lord.look().scale(), 0.0, far);
        Vec3 dir = d < 1.0e-3 ? lord.forward() : way.normalize();
        Vec3 to = lord.ground(lord.position().add(dir.scale(stop)));
        if (Math.abs(to.y - lord.getY()) > 6.0) {
            to = lord.position();
        }
        lord.heading = dir;
        lord.mark = lord.ground(to.add(dir.scale(1.9 * lord.look().scale())));
        lord.leap(to, ticks, height);
        lord.sound(SoundEvents.GOAT_LONG_JUMP, 1.4f, 0.6f);
        lord.dust(level, lord.position(), 20, 0.6);
        SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, lord.mark.add(0.0, 0.05, 0.0), null, lord.look().great() ? lord.look().color() : lord.realm().color(), ticks + 1,
                (float) radius).spawn();
    }

    /** Der Boden reißt vor ihm auf: eine Linie aus Brocken; wer darauf steht, fliegt hoch. */
    private static void cleave(RealmLordEntity lord, ServerLevel level, int index) {
        Vec3 dir = lord.forward();
        Vec3 from = lord.position().add(dir.scale(1.2));
        double length = 11.0;
        lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 3.0f, 0.9f);
        lord.quake(level, 20.0, 0.9f, 12);
        thud(lord, level, lord.sweep(level, index, 70.0f, 15.0f, 0.5, 0.8));
        int[] done = {0};
        SpellFxEntity.create(level, SpellFxEntity.Kind.FISSURE, lord.ground(from).add(0.0, 0.04, 0.0), null, 0, 60, 1.3f)
                .end(lord.ground(from.add(dir.scale(length))).add(0.0, 0.04, 0.0))
                .onTick(fx -> {
                    // der Riss läuft vor ihm her: Stück für Stück bricht der Boden auf
                    while (done[0] < length && done[0] <= fx.tickCount * 1.25) {
                        Vec3 at = lord.ground(from.add(dir.scale(done[0]++)));
                        lord.dust(level, at, 26, 0.45);
                        level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.2f, 0.6f);
                        for (LivingEntity victim : lord.near(level, at, 1.1, 1.6)) {
                            if (victim.getY() < at.y + 1.0 && lord.once(victim)) {
                                lord.strike(level, victim, 12.0f, dir, 0.25, 0.85);
                            }
                        }
                    }
                }).spawn();
    }

    // =====================================================================================
    // Herzogin Morwen
    // =====================================================================================

    private static List<RulerAttack> morwen() {
        return List.of(
                RulerAttack.of("maehen").range(0.0, 4.4).weight(12.0f).rest(30, 10).track(9, 12.0f).first()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 105.0f, 12.0f, 0.55, 0.15)))
                        .follow("gegenschwung", 0.6f, 19),
                RulerAttack.of("gegenschwung").range(0.0, 4.3).weight(6.0f).rest(40, 12).track(8, 12.0f).first()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 105.0f, 12.0f, 0.55, 0.15)))
                        .follow("mondbogen", 0.25f, 18),
                // einhaken und heranziehen: Abstand hilft gegen sie nicht
                RulerAttack.of("haken").range(2.4, 5.8).weight(11.0f).rest(90, 2).track(12, 10.0f)
                        .favor(s -> s.blocking() ? 2.6 : s.busy() || s.fleeing() ? 2.2 : 1.0)
                        .on("hook", (lord, level, i) -> {
                            lord.fresh();
                            for (LivingEntity victim : lord.around(level, 4.7)) {
                                if (lord.angleTo(victim) < 48.0f) {
                                    lord.once(victim);
                                    lord.sound(SoundEvents.CHAIN_PLACE, 1.6f, 0.7f);
                                    if (victim instanceof Player player && player.isBlocking()) {
                                        player.stopUsingItem();
                                    }
                                }
                            }
                        })
                        .on("pull", (lord, level, i) -> {
                            for (LivingEntity victim : lord.around(level, 6.5)) {
                                if (lord.once(victim)) {
                                    continue;                                       // nicht eingehakt
                                }
                                Vec3 to = lord.position().add(lord.forward().scale(1.9)).subtract(victim.position());
                                lord.strike(level, victim, 8.0f, Vec3.ZERO, 0.0, 0.0);
                                victim.setDeltaMovement(to.x * 0.36, 0.24, to.z * 0.36);
                                victim.needsSync = true;
                                slash(lord, List.of(victim));
                            }
                        })
                        .follow("gegenschwung", 0.55f, 24),
                RulerAttack.of("rabenflug").range(2.5, 9.5).weight(9.0f).rest(90, 12).track(7, 18.0f)
                        .favor(s -> s.shooting() || s.busy() ? 2.6 : 1.0)
                        .on("dash", (lord, level, i) -> {
                            lord.heading = lord.getTarget() == null ? lord.forward() : lord.toward(lord.getTarget().position());
                            lord.mark = lord.position();
                            lord.sound(ModSounds.RAVEN_FLAP.get(), 2.0f, 0.7f);
                        })
                        .each((lord, level, t) -> {
                            if (t < 7 || t > 16) {
                                return;
                            }
                            lord.slide(lord.heading, 0.74);
                            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState()),
                                    lord.getX(), lord.getY(0.5), lord.getZ(), 5, 0.3, 0.6, 0.3, 0.02);
                            for (LivingEntity victim : lord.around(level, 2.3)) {
                                if (lord.once(victim)) {
                                    lord.strike(level, victim, 11.0f, lord.heading, 0.3, 0.2);
                                    slash(lord, List.of(victim));
                                }
                            }
                        }),
                RulerAttack.of("mondbogen").range(0.0, 5.0).weight(8.0f).rest(100, 18).track(13, 9.0f).heavy()
                        .favor(s -> s.blocking() ? 2.0 : 1.0)
                        .on("hit", (lord, level, i) -> pierce(lord, level, 18.0f)),

                RulerAttack.of("reigen").range(0.0, 5.0).weight(13.0f).rest(110, 18).track(41, 7.5f).second()
                        .on("hit", (lord, level, i) -> {
                            if (i < 2) {
                                slash(lord, lord.sweep(level, i, 105.0f, 9.0f, 0.35, 0.12));
                            } else if (i < 4) {
                                slash(lord, lord.sweep(level, i, 180.0f, 8.0f, 0.5, 0.18));
                            } else {
                                pierce(lord, level, 15.0f);
                            }
                        }),
                RulerAttack.of("federsturm").range(0.0, 7.0).weight(9.0f).rest(240, 22).track(10, 14.0f).second()
                        .favor(s -> s.foes() > 1 ? 2.4 : 1.0)
                        .each((lord, level, t) -> {
                            LivingEntity target = lord.getTarget();
                            if (t > 12 && t < 58 && target != null) {
                                lord.slide(lord.toward(target.position()), 0.15);
                                if (t % 6 == 0) {
                                    lord.sound(lord.look().swing(), 1.6f, 0.8f + t * 0.005f);
                                }
                            }
                        })
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 180.0f, 7.0f, 0.55, 0.16))),
                // die Sense fliegt eine Schleife und kehrt in ihre Hand zurück
                RulerAttack.of("sensenwurf").range(5.0, 16.0).weight(11.0f).rest(130, 8).track(10, 16.0f).second()
                        .favor(s -> s.shooting() || s.fleeing() ? 2.2 : 1.0)
                        .on("throw", (lord, level, i) -> ThrownScytheEntity.hurl(lord, level, 22)),
                RulerAttack.of("rueckschnitt").range(0.0, 3.2).weight(5.0f).rest(120, 4).track(4, 20.0f).second()
                        .favor(s -> s.struck() > 2 ? 5.0 : 0.6)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 100.0f, 10.0f, 0.5, 0.2))));
    }

    /** Die Spitze fährt vor ihr in den Boden. */
    static void pierce(RealmLordEntity lord, ServerLevel level, float damage) {
        Vec3 at = lord.ground(lord.position().add(lord.forward().scale(2.1 * lord.look().scale())));
        lord.sound(SoundEvents.TRIDENT_HIT_GROUND, 2.0f, 0.6f);
        lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 1.6f, 1.3f);
        lord.quake(level, 12.0, 0.45f, 7);
        lord.dust(level, at, 26, 0.5);
        lord.fresh();
        for (LivingEntity victim : lord.sweep(level, lord.reach(9), 26.0f, damage, 0.4, 0.3)) {
            slash(lord, List.of(victim));
        }
    }

    /** Der Klang einer Klinge, die trifft. */
    static void slash(RealmLordEntity lord, List<LivingEntity> victims) {
        if (!victims.isEmpty()) {
            lord.sound(SoundEvents.PLAYER_ATTACK_CRIT, 1.4f, 0.75f * lord.look().pitch());
        }
    }

    // =====================================================================================
    // Fürst Kasimir
    // =====================================================================================

    private static List<RulerAttack> kasimir() {
        return List.of(
                RulerAttack.of("doppelschlag").range(0.0, 4.0).weight(12.0f).rest(26, 9).track(12, 12.0f).first()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 85.0f, 9.0f, 0.35, 0.12)))
                        .follow("feger", 0.28f, 19).follow("doppelschlag", 0.4f, 20),
                RulerAttack.of("rad").range(1.5, 11.0).weight(9.0f).rest(150, 14).track(46, 5.0f).first()
                        .favor(s -> s.arrows() > 0 || s.shooting() ? 3.4 : 1.0)
                        .each((lord, level, t) -> {
                            if (t > 7 && t < 45 && t % 4 == 0) {
                                lord.sound(lord.look().swing(), 1.2f, 1.1f + (t % 8) * 0.03f);
                            }
                        })
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, 2.5, 58.0f, 6.0f, 0.4, 0.12))),
                RulerAttack.of("stich").range(1.5, 5.4).weight(9.0f).rest(60, 12).track(8, 16.0f).first()
                        .favor(s -> s.busy() ? 2.6 : s.distance() > 3.4 ? 1.7 : 0.8)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 22.0f, 14.0f, 0.8, 0.15))),
                RulerAttack.of("sprungwirbel").range(0.0, 5.0).weight(8.0f).rest(90, 14).track(7, 16.0f).first()
                        .favor(s -> s.foes() > 1 ? 2.2 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 180.0f, 8.0f, 0.6, 0.2))),
                // der Feger: wer nicht springt, dem reißt er die Beine weg
                RulerAttack.of("feger").range(0.0, 4.0).weight(7.0f).rest(80, 12).track(9, 14.0f)
                        .on("hit", (lord, level, i) -> {
                            for (LivingEntity victim : lord.around(level, lord.reach(i))) {
                                if (lord.angleTo(victim) < 105.0f && victim.getY() < lord.getY() + HOP) {
                                    lord.strike(level, victim, 9.0f, lord.toward(victim.position()), 0.3, 0.34);
                                    victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 2), lord);
                                    slash(lord, List.of(victim));
                                }
                            }
                            lord.dust(level, lord.position().add(lord.forward().scale(1.6)), 14, 1.0);
                        }),

                RulerAttack.of("zwilling").range(0.0, 4.6).weight(13.0f).rest(70, 14).track(30, 9.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, i < 4 ? lord.sweep(level, i, 80.0f, 7.0f, 0.2, 0.08) : lord.sweep(level, i, 60.0f, 12.0f, 0.6, 0.25))),
                RulerAttack.of("kreuzsprung").range(3.0, 9.0).weight(11.0f).rest(90, 14).track(7, 20.0f).second().heavy()
                        .favor(s -> s.busy() || s.fleeing() || s.shooting() ? 2.4 : 1.0)
                        .on("jump", (lord, level, i) -> pounce(lord, level, 10, 1.5, 8.0, 2.4))
                        .on("hit", (lord, level, i) -> {
                            slash(lord, lord.sweep(level, i, 70.0f, 15.0f, 0.7, 0.3));
                            lord.dust(level, lord.position().add(lord.forward().scale(1.5)), 20, 0.7);
                        }),
                RulerAttack.of("sonnenrad").range(2.0, 9.0).weight(9.0f).rest(150, 18).track(7, 18.0f).second()
                        .favor(s -> s.foes() > 1 ? 2.2 : 1.0)
                        .on("dash", (lord, level, i) -> lord.heading = lord.getTarget() == null ? lord.forward() : lord.toward(lord.getTarget().position()))
                        .each((lord, level, t) -> {
                            if (t < 7 || t > 34) {
                                return;
                            }
                            LivingEntity target = lord.getTarget();
                            if (target != null) {
                                lord.heading = lord.heading.scale(0.88).add(lord.toward(target.position()).scale(0.12)).normalize();
                            }
                            lord.slide(lord.heading, 0.24);
                            if (t % 5 == 0) {
                                lord.sound(lord.look().swing(), 1.6f, 0.9f + t * 0.01f);
                            }
                        })
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 180.0f, 7.0f, 0.5, 0.18))));
    }

    // =====================================================================================
    // Graf Ansgar
    // =====================================================================================

    private static List<RulerAttack> ansgar() {
        return List.of(
                RulerAttack.of("doppelhieb").range(0.0, 3.8).weight(12.0f).rest(22, 8).track(9, 16.0f).first()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 78.0f, 8.0f, 0.25, 0.1)))
                        .follow("schere", 0.3f, 16).follow("ausfall", 0.3f, 17),
                RulerAttack.of("ausfall").range(1.8, 5.6).weight(10.0f).rest(50, 9).track(7, 20.0f)
                        .favor(s -> s.busy() ? 3.0 : s.distance() > 3.4 ? 1.8 : 0.7)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 20.0f, 13.0f, 0.5, 0.12))),
                // die Parade: Er wartet – wer zuschlägt, bekommt die Antwort
                RulerAttack.of("parade").range(0.0, 6.0).weight(8.0f).rest(90, 2).track(999, 9.0f)
                        .favor(s -> s.struck() > 1 ? 3.6 : s.arrows() > 0 ? 4.0 : 0.9)
                        .each((lord, level, t) -> {
                            if (lord.getTarget() == null || t > 38) {
                                lord.interrupt(2);
                            }
                        }),
                RulerAttack.of("antwort").weight(0.0f).rest(0, 10).track(4, 26.0f)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 80.0f, 10.0f, 0.4, 0.14))),
                RulerAttack.of("seit_links").range(0.0, 4.5).weight(5.0f).rest(70, 6).track(8, 26.0f)
                        .favor(s -> s.struck() > 1 || s.blocking() ? 2.4 : 1.0)
                        .each((lord, level, t) -> aside(lord, t, 1.0))
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 85.0f, 9.0f, 0.3, 0.1))),
                RulerAttack.of("seit_rechts").range(0.0, 4.5).weight(5.0f).rest(70, 6).track(8, 26.0f)
                        .favor(s -> s.struck() > 1 || s.blocking() ? 2.4 : 1.0)
                        .each((lord, level, t) -> aside(lord, t, -1.0))
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 85.0f, 9.0f, 0.3, 0.1))),
                RulerAttack.of("schwanentanz").range(0.0, 4.4).weight(7.0f).rest(90, 12).track(6, 18.0f).first()
                        .favor(s -> s.foes() > 1 ? 2.6 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 180.0f, 7.0f, 0.5, 0.16))),
                RulerAttack.of("schere").range(0.0, 4.4).weight(7.0f).rest(90, 14).track(10, 14.0f).heavy()
                        .favor(s -> s.blocking() ? 3.4 : 1.0)
                        .on("hit", (lord, level, i) -> {
                            slash(lord, lord.sweep(level, i, 40.0f, 14.0f, 0.4, 0.12));
                            lord.sound(SoundEvents.SHEEP_SHEAR, 1.4f, 0.6f);
                        }),

                RulerAttack.of("klingentanz").range(0.0, 4.4).weight(13.0f).rest(100, 18).track(46, 9.0f).second()
                        .on("hit", (lord, level, i) -> {
                            boolean turn = i == 4 || i == 5;
                            slash(lord, lord.sweep(level, i, turn ? 180.0f : 78.0f, i == 8 ? 12.0f : 6.0f, i == 8 ? 0.6 : 0.12, 0.08));
                        }),
                // drei Sätze quer durch den Gegner
                RulerAttack.of("pfeilschritt").range(2.0, 9.0).weight(11.0f).rest(130, 16).track(0, 0.0f).second()
                        .favor(s -> s.shooting() || s.busy() ? 2.2 : 1.0)
                        .on("dash", (lord, level, i) -> {
                            LivingEntity target = lord.getTarget();
                            if (target != null) {
                                lord.turnTo(target.position(), 360.0f);
                            }
                            lord.heading = lord.forward();
                            lord.blocked = lord.moveTick();
                            lord.fresh();
                            lord.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6f, 1.3f);
                        })
                        .each((lord, level, t) -> {
                            LivingEntity target = lord.getTarget();
                            if (lord.blocked > 0 && t >= lord.blocked && t < lord.blocked + 5) {
                                lord.slide(lord.heading, 0.92);
                                for (LivingEntity victim : lord.around(level, 1.9)) {
                                    if (lord.once(victim)) {
                                        lord.strike(level, victim, 9.0f, lord.heading, 0.15, 0.12);
                                        slash(lord, List.of(victim));
                                    }
                                }
                            } else if (target != null) {
                                lord.turnTo(target.position(), 30.0f);
                            }
                        }));
    }

    /** Ein Satz zur Seite (+1: nach seiner Linken). */
    static void aside(RealmLordEntity lord, int t, double side) {
        if (t < 5) {
            Vec3 f = lord.forward();
            lord.slide(new Vec3(f.z * side, 0.0, -f.x * side), 0.52);
        }
    }

    // =====================================================================================
    // Deckung
    // =====================================================================================

    /** Fängt er den Treffer mit der laufenden Attacke ab (Schildwall, Parade, das Rad gegen Pfeile)? */
    static boolean deflects(RealmLordEntity lord, ServerLevel level, DamageSource source, boolean arrow, boolean front) {
        String clip = lord.moveName();
        if (clip == null || !front) {
            return false;
        }
        switch (clip) {
            case "wall", "sturm", "ansturm" -> {
                lord.blocked += clip.equals("wall") && !arrow ? 1 : 0;
                lord.sound(SoundEvents.SHIELD_BLOCK.value(), 1.5f, 0.65f * lord.look().pitch() + level.getRandom().nextFloat() * 0.15f);
                sparks(lord, level, 1.0);
                bounce(source, arrow);
                return true;
            }
            case "parade" -> {
                lord.sound(ModSounds.PHASMOR_SWING.get(), 1.0f, 1.7f);
                lord.sound(SoundEvents.ANVIL_LAND, 0.35f, 1.9f);
                sparks(lord, level, 0.9);
                bounce(source, arrow);
                Entity attacker = source.getEntity();
                if (!arrow && attacker instanceof LivingEntity living && lord.canStrike(living) && lord.flat(living) < 5.0) {
                    lord.turnTo(living.position(), 180.0f);
                    lord.start(level, "antwort");
                }
                return true;
            }
            case "rad", "stabrad", "wirbeldach" -> {
                if (!arrow || lord.moveTick() < 7 || lord.moveTick() > (clip.equals("rad") ? 46 : 24)) {
                    return false;
                }
                lord.sound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 1.6f);
                sparks(lord, level, 1.0);
                bounce(source, true);
                return true;
            }
            // hinter gekreuzten Klingen: Was er abfängt, macht den Gegenschlag stärker
            case "klingenkreuz" -> {
                if (lord.moveTick() < 4 || lord.moveTick() > 18) {
                    return false;
                }
                lord.blocked += arrow ? 0 : 1;
                lord.sound(ModSounds.PHASMOR_SWING.get(), 1.0f, 1.5f);
                lord.sound(SoundEvents.ANVIL_LAND, 0.35f, 1.7f);
                sparks(lord, level, 1.0);
                bounce(source, arrow);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    static void sparks(RealmLordEntity lord, ServerLevel level, double ahead) {
        Vec3 f = lord.forward().scale(ahead);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, lord.getX() + f.x, lord.getY(0.62), lord.getZ() + f.z, 9, 0.25, 0.35, 0.25, 0.3);
    }

    /** Ein Geschoss prallt ab. */
    static void bounce(DamageSource source, boolean arrow) {
        if (arrow && source.getDirectEntity() instanceof Projectile projectile) {
            projectile.setDeltaMovement(projectile.getDeltaMovement().multiply(-0.15, 0.2, -0.15));
            projectile.needsSync = true;
        }
    }

    // =====================================================================================
    // Die Rüstung bricht
    // =====================================================================================

    /** Der Augenblick, in dem die Rüstung bricht: Platten fliegen, wer zu nah steht, wird zurückgeworfen. */
    static void shattered(RealmLordEntity lord, ServerLevel level) {
        Block[] bits = switch (lord.look()) {
            case HARALD -> new Block[] {Blocks.IRON_BLOCK, Blocks.POLISHED_DEEPSLATE};
            case MORWEN -> new Block[] {Blocks.CONCRETE.pick(DyeColor.BLACK), Blocks.WOOL.pick(DyeColor.RED)};
            case KASIMIR -> new Block[] {Blocks.GOLD_BLOCK, Blocks.WOOL.pick(DyeColor.ORANGE)};
            case ANSGAR -> new Block[] {Blocks.IRON_BLOCK, Blocks.WOOL.pick(DyeColor.WHITE)};
            case KNIGHT, BRUTE -> new Block[] {Blocks.IRON_BLOCK, Blocks.WOOL.pick(lord.realm().field())};
            case FENCER, FOX -> new Block[] {Blocks.WOOL.pick(lord.realm().charge()), Blocks.WOOL.pick(lord.realm().field())};
        };
        for (Block block : bits) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block.defaultBlockState()), lord.getX(), lord.getY(0.62), lord.getZ(), 70, 0.5, 0.6, 0.5, 0.35);
        }
        lord.sound(SoundEvents.ITEM_BREAK.value(), 2.4f, 0.55f);
        lord.sound(ModSounds.ROBBER_KNIGHT_LANCE_BREAK.get(), 2.4f, 0.8f);
        lord.cry(2.0f, 0.75f * lord.look().pitch());
        lord.quake(level, 22.0, 0.8f, 14);
        for (LivingEntity victim : lord.around(level, 5.0)) {
            Vec3 away = lord.toward(victim.position());
            victim.push(away.x * 1.3, 0.42, away.z * 1.3);
            victim.needsSync = true;
        }
        if (lord.look() == RulerLook.MORWEN) {
            RulerOrders.ravens(lord, level, 4);
        }
    }

    // ------------------------------------------------------------------

    private static Vec3 flat(Vec3 from, LivingEntity victim, RealmLordEntity lord) {
        Vec3 d = victim.position().subtract(from).multiply(1.0, 0.0, 1.0);
        return d.lengthSqr() < 0.04 ? lord.toward(victim.position()) : d.normalize();
    }

    /** Eine Lage zum Prüfen (Tests): ein ruhiger Gegner in diesem Abstand. */
    public static Situation calm(double distance) {
        return new Situation(distance, 0.0f, 0.0, 1, false, false, false, false, 0, 0, true, true);
    }
}
