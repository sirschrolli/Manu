package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerArts.daze;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerArts.face;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerArts.hook;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerArts.low;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerArts.orbit;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerArts.pull;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerArts.through;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.aside;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.pounce;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.slam;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.slash;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.thud;

import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Wie die Herrscher der kleineren Reiche kämpfen (seit 2.0): Der Ritter kämpft wie aus dem Fechtbuch und deckt sich mit dem Schild, der
 * Haudegen legt sein ganzes Gewicht in jeden Hieb, der Fechter sticht schneller, als man zählen kann, und der Fuchs wirft Sand,
 * verschwindet im Rauch und schießt aus der Hüfte. Auch hier ist nichts Magie.
 */
final class LordArts {
    private LordArts() {}

    // =====================================================================================
    // Der Ritter
    // =====================================================================================

    static List<RulerAttack> knight() {
        return List.of(
                RulerAttack.of("oberhau").range(0.0, 4.2).weight(12.0f).rest(30, 10).track(7, 14.0f).first()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 84.0f, 13.0f, 0.6, 0.14)))
                        .follow("schildstoss", 0.40f, 15),
                RulerAttack.of("doppelhau").range(0.0, 4.2).weight(11.0f).rest(60, 12).track(14, 11.0f).first()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 84.0f, 10.0f, 0.5, 0.12))),
                RulerAttack.of("schildstoss").range(1.2, 5.4).weight(8.0f).rest(90, 8).track(5, 16.0f).first().heavy()
                        .favor(s -> s.busy() ? 3.0 : s.distance() > 3.4 ? 1.6 : 1.0)
                        .each((lord, level, t) -> bash(lord, level, t, 5, 10, 7.0f, 1.3))
                        .follow("stich", 0.5f, 13),
                RulerAttack.of("stich").range(1.8, 5.6).weight(9.0f).rest(56, 10).track(7, 16.0f).first()
                        .favor(s -> s.blocking() ? 0.6 : s.distance() > 3.0 ? 1.8 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 20.0f, 15.0f, 0.7, 0.10))),
                // er deckt sich; wer zu oft dagegenschlägt, bekommt die Antwort
                RulerAttack.of("wall").range(1.0, 13.0).weight(6.0f).rest(190, 4).track(999, 5.0f).first()
                        .favor(s -> s.arrows() > 1 ? 6.0 : s.struck() > 2 ? 4.0 : s.shooting() && s.distance() > 6.0 ? 3.4 : 0.6)
                        .begin((lord, level, i) -> lord.sound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.4f, 0.9f))
                        .each((lord, level, t) -> {
                            LivingEntity target = lord.getTarget();
                            if (target == null) {
                                lord.interrupt(6);
                                return;
                            }
                            double d = lord.flat(target);
                            if (d > 3.0) {
                                lord.slide(lord.forward(), 0.09);
                            }
                            if (lord.blocked >= 2 && d < 5.0) {
                                lord.start(level, "konter");
                            } else if (t > 26 && d > 4.6 && d < 11.0) {
                                lord.start(level, "ansturm");
                            } else if (t > 48) {
                                lord.start(level, d < 4.6 ? "konter" : "schildstoss");
                            }
                        }),
                RulerAttack.of("konter").weight(0.0f).rest(0, 12).track(3, 20.0f).first().heavy()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 80.0f, 15.0f, 0.7, 0.4))),
                RulerAttack.of("ansturm").range(4.0, 9.5).weight(9.0f).rest(150, 12).track(6, 20.0f).first().heavy()
                        .favor(s -> s.shooting() || s.fleeing() ? 2.4 : 1.0)
                        .begin((lord, level, i) -> lord.cry(1.5f, 0.9f))
                        .on("dash", (lord, level, i) -> face(lord))
                        .each((lord, level, t) -> bash(lord, level, t, 6, 16, 11.0f, 1.7)),
                RulerAttack.of("knauf").range(0.0, 2.6).weight(6.0f).rest(70, 8).track(4, 20.0f).first()
                        .favor(s -> s.distance() < 1.8 ? 2.6 : 0.7)
                        .on("hit", (lord, level, i) -> {
                            List<LivingEntity> victims = lord.sweep(level, 2.5, 42.0f, 8.0f, 0.9, 0.2);
                            victims.forEach(victim -> daze(lord, victim, 30));
                            thud(lord, level, victims);
                        }),
                RulerAttack.of("drehhau").range(0.0, 4.0).weight(6.0f).rest(100, 12).track(6, 14.0f).first()
                        .favor(s -> s.foes() > 1 ? 2.8 : 0.8)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 180.0f, 9.0f, 0.7, 0.2))),

                RulerAttack.of("zornhau").range(0.0, 4.6).weight(13.0f).rest(80, 14).track(34, 9.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, i < 2 ? lord.sweep(level, i, 86.0f, 11.0f, 0.4, 0.12) : lord.sweep(level, lord.reach(i) + 0.3, 24.0f, 15.0f, 0.8, 0.14))),
                // mit der Hand auf der Klinge: ein Stoß, der durch jede Deckung geht
                RulerAttack.of("halbschwert").range(2.0, 7.0).weight(9.0f).rest(100, 14).track(9, 18.0f).second().heavy()
                        .favor(s -> s.blocking() ? 3.0 : s.distance() > 3.5 ? 1.6 : 0.8)
                        .on("dash", (lord, level, i) -> face(lord))
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, Math.max(2.6, lord.reach(i)) + 0.4, 28.0f, 18.0f, 1.0, 0.2))),
                RulerAttack.of("scheitelhau").range(3.4, 11.0).weight(11.0f).rest(120, 16).track(6, 20.0f).second().heavy()
                        .favor(s -> s.shooting() || s.busy() || s.fleeing() ? 2.2 : 1.0)
                        .on("jump", (lord, level, i) -> pounce(lord, level, 14, 2.4, 10.0, 2.6))
                        .on("hit", (lord, level, i) -> slam(lord, level, 2.5, 18.0f, 8.0f, 7.0)),
                RulerAttack.of("windmuehle").range(0.0, 5.0).weight(10.0f).rest(100, 14).track(30, 9.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 80.0f, 10.0f, 0.3, 0.1))),
                RulerAttack.of("unterhau").range(0.0, 4.2).weight(8.0f).rest(90, 12).track(9, 14.0f).second().heavy()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 62.0f, 12.0f, 0.3, 0.72))),
                RulerAttack.of("wirbelhau").range(0.0, 5.0).weight(7.0f).rest(130, 14).track(8, 14.0f).second()
                        .favor(s -> s.foes() > 1 ? 2.6 : 0.8)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 180.0f, 9.0f, 0.6, 0.2))));
    }

    /** Hinter dem Schild voran: Wen er erwischt, der taumelt zurück. */
    private static void bash(RealmLordEntity lord, ServerLevel level, int t, int from, int until, float damage, double knock) {
        if (t < from || t > until) {
            return;
        }
        for (LivingEntity victim : lord.around(level, 1.55)) {
            if (lord.angleTo(victim) < 65.0f && lord.once(victim)) {
                lord.sound(ModSounds.ROBBER_KNIGHT_BASH.get(), 2.0f, 1.0f);
                lord.strike(level, victim, damage, lord.forward(), knock, 0.34);
                daze(lord, victim, 34);
            }
        }
    }

    // =====================================================================================
    // Der Haudegen
    // =====================================================================================

    static List<RulerAttack> brute() {
        return List.of(
                RulerAttack.of("spalter").range(0.0, 4.8).weight(10.0f).rest(90, 18).track(14, 8.0f).first().heavy()
                        .favor(s -> s.blocking() ? 1.8 : 1.0)
                        .begin((lord, level, i) -> lord.cry(1.2f, 0.75f))
                        .on("hit", (lord, level, i) -> slam(lord, level, 2.6, 20.0f, 8.0f, 7.0)),
                RulerAttack.of("rundhieb").range(0.0, 4.4).weight(12.0f).rest(40, 13).track(9, 10.0f)
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 92.0f, 15.0f, 0.9, 0.22)))
                        .follow("stielstoss", 0.32f, 21),
                RulerAttack.of("pendelhieb").range(0.0, 4.4).weight(10.0f).rest(80, 14).track(20, 8.0f)
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 90.0f, 12.0f, 0.6, 0.18))),
                // das Blatt hakt sich ein und reißt ihn heran, dann der Schädel
                RulerAttack.of("bartgriff").range(1.4, 4.6).weight(8.0f).rest(120, 12).track(9, 14.0f).heavy()
                        .favor(s -> s.blocking() ? 3.2 : s.fleeing() ? 2.0 : 0.9)
                        .on("hook", (lord, level, i) -> hook(lord, level, 4.3, 38.0f))
                        .on("pull", (lord, level, i) -> pull(lord, level, 6.0f, 1.6))
                        .on("hit", (lord, level, i) -> {
                            List<LivingEntity> victims = lord.sweep(level, 2.6, 55.0f, 10.0f, 1.0, 0.24);
                            victims.forEach(victim -> daze(lord, victim, 44));
                            thud(lord, level, victims);
                        }),
                RulerAttack.of("rempler").range(3.6, 10.0).weight(9.0f).rest(140, 14).track(6, 18.0f).heavy()
                        .favor(s -> s.shooting() || s.fleeing() ? 2.4 : 1.0)
                        .begin((lord, level, i) -> lord.cry(1.8f, 0.7f))
                        .on("dash", (lord, level, i) -> face(lord))
                        .each((lord, level, t) -> {
                            if (t < 7 || t > 18) {
                                return;
                            }
                            if (t % 3 == 0) {
                                lord.sound(ModSounds.ROBBER_KNIGHT_STEP.get(), 1.7f, 0.7f);
                                lord.dust(level, lord.position(), 8, 0.4);
                            }
                            for (LivingEntity victim : lord.around(level, 1.3)) {
                                if (lord.angleTo(victim) < 75.0f && lord.once(victim)) {
                                    lord.sound(ModSounds.ROBBER_KNIGHT_BASH.get(), 2.4f, 0.75f);
                                    lord.strike(level, victim, 12.0f, lord.forward(), 2.0, 0.5);
                                }
                            }
                            if (lord.horizontalCollision && t > 9) {                       // an der Wand rennt er sich fest
                                lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 2.4f, 0.85f);
                                lord.quake(level, 16.0, 0.7f, 10);
                                lord.stagger();
                            }
                        }),
                RulerAttack.of("stielstoss").range(0.0, 3.4).weight(6.0f).rest(60, 8).track(5, 18.0f)
                        .favor(s -> s.foes() > 1 || s.struck() > 2 ? 2.4 : 0.9)
                        .on("hit", (lord, level, i) -> {
                            List<LivingEntity> victims = lord.sweep(level, 2.8, 78.0f, 6.0f, 1.9, 0.32);
                            victims.forEach(victim -> daze(lord, victim, 16));
                            thud(lord, level, victims);
                        }),
                RulerAttack.of("stampfer").range(0.0, 3.6).weight(6.0f).rest(110, 11).track(6, 10.0f).wide(180.0f)
                        .favor(s -> s.foes() > 1 ? 2.4 : s.struck() > 2 ? 2.0 : 0.8)
                        .on("hit", (lord, level, i) -> slam(lord, level, 0.5, 1.8, 9.0f, 6.0f, 5.0)),
                RulerAttack.of("knieholz").range(0.0, 4.4).weight(7.0f).rest(90, 12).track(9, 12.0f)
                        .favor(s -> s.blocking() ? 2.2 : 1.0)
                        .on("hit", (lord, level, i) -> low(lord, level, i, 95.0f, 11.0f)),

                RulerAttack.of("raserei").range(0.0, 4.6).weight(13.0f).rest(110, 20).track(44, 8.0f).second()
                        .begin((lord, level, i) -> lord.cry(1.6f, 0.85f))
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 84.0f, 9.0f, 0.3, 0.1))),
                RulerAttack.of("wirbelwind").range(0.0, 7.0).weight(9.0f).rest(200, 22).track(8, 12.0f).second()
                        .favor(s -> s.foes() > 1 ? 2.4 : 1.0)
                        .each((lord, level, t) -> {
                            if (t > 11 && t < 46 && t % 7 == 0) {
                                lord.sound(ModSounds.ROBBER_KNIGHT_WHIRL.get(), 1.8f, 0.75f + t * 0.004f);
                                lord.dust(level, lord.position(), 8, 1.4);
                            }
                        })
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 180.0f, 10.0f, 0.9, 0.26))),
                RulerAttack.of("sprunghieb").range(4.0, 12.5).weight(12.0f).rest(120, 18).track(7, 20.0f).second().heavy()
                        .favor(s -> s.shooting() || s.busy() || s.fleeing() ? 2.2 : 1.0)
                        .on("jump", (lord, level, i) -> pounce(lord, level, 15, 2.8, 11.0, 3.0))
                        .on("hit", (lord, level, i) -> slam(lord, level, 3.0, 20.0f, 9.0f, 8.5)),
                // lange ausgeholt: Wer dann noch dasteht, fliegt
                RulerAttack.of("baumfaeller").range(0.0, 6.0).weight(9.0f).rest(130, 18).track(18, 9.0f).second().heavy()
                        .begin((lord, level, i) -> lord.cry(1.4f, 0.65f))
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 98.0f, 24.0f, 1.7, 0.36))),
                RulerAttack.of("gebruell").range(0.0, 6.0).weight(7.0f).rest(230, 8).track(8, 12.0f).second().wide(180.0f)
                        .favor(s -> s.foes() > 1 ? 2.2 : s.struck() > 3 ? 2.4 : 0.7)
                        .on("roar", LordArts::roar),
                RulerAttack.of("wechselhieb").range(0.0, 4.8).weight(10.0f).rest(100, 16).track(9, 9.0f).second().heavy()
                        .on("hit", (lord, level, i) -> {
                            if (i == 0) {
                                slam(lord, level, 2.3, 15.0f, 7.0f, 5.5);
                            } else {
                                thud(lord, level, lord.sweep(level, i, 62.0f, 12.0f, 0.4, 0.70));
                            }
                        }));
    }

    /** Ein Brüllen, dass man rückwärts stolpert; danach ist er für eine Weile schneller. */
    private static void roar(RealmLordEntity lord, ServerLevel level, int index) {
        lord.cry(3.0f, 0.6f);
        lord.sound(SoundEvents.RAVAGER_ROAR, 2.2f, 1.1f);
        lord.quake(level, 18.0, 0.6f, 12);
        lord.fresh();
        for (LivingEntity victim : lord.around(level, 5.5)) {
            if (lord.once(victim)) {
                Vec3 away = lord.toward(victim.position());
                lord.strike(level, victim, 4.0f, away, 1.5, 0.36);
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0), lord);
            }
        }
        lord.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 0, false, false));
        level.sendParticles(ParticleTypes.CLOUD, lord.getX(), lord.getY(0.7), lord.getZ(), 40, 0.4, 0.3, 0.4, 0.35);
    }

    // =====================================================================================
    // Der Fechter
    // =====================================================================================

    static List<RulerAttack> fencer() {
        return List.of(
                RulerAttack.of("stoss").range(1.6, 6.0).weight(12.0f).rest(26, 8).track(5, 22.0f)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 20.0f, 11.0f, 0.4, 0.08)))
                        .follow("dreistoss", 0.30f, 10),
                RulerAttack.of("dreistoss").range(0.6, 5.2).weight(11.0f).rest(60, 10).track(17, 16.0f)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 20.0f, i == 2 ? 10.0f : 6.0f, i == 2 ? 0.5 : 0.1, 0.06))),
                // sie droht oben und kommt unten
                RulerAttack.of("kreisfinte").range(1.4, 5.6).weight(8.0f).rest(80, 10).track(10, 20.0f).heavy()
                        .favor(s -> s.blocking() ? 2.8 : 0.9)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 22.0f, 12.0f, 0.5, 0.1))),
                RulerAttack.of("doppelschnitt").range(0.0, 4.2).weight(9.0f).rest(60, 10).track(10, 16.0f)
                        .on("hit", (lord, level, i) -> slash(lord, i == 0 ? lord.sweep(level, i, 80.0f, 8.0f, 0.2, 0.1) : lord.sweep(level, lord.reach(i) + 0.5, 30.0f, 9.0f, 0.4, 0.1))),
                RulerAttack.of("parade").range(0.0, 6.0).weight(7.0f).rest(110, 2).track(999, 12.0f)
                        .favor(s -> s.struck() > 1 ? 3.6 : s.arrows() > 0 ? 3.0 : 0.8)
                        .each((lord, level, t) -> {
                            if (lord.getTarget() == null || t > 34) {
                                lord.interrupt(2);
                            }
                        }),
                RulerAttack.of("antwort").weight(0.0f).rest(0, 9).track(3, 30.0f)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.4, 26.0f, 14.0f, 0.6, 0.12))),
                RulerAttack.of("flanke_links").range(0.0, 4.4).weight(5.0f).rest(70, 7).track(8, 30.0f)
                        .favor(s -> s.struck() > 1 || s.blocking() ? 2.4 : 1.0)
                        .each((lord, level, t) -> aside(lord, t, 1.0))
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.4, 26.0f, 10.0f, 0.3, 0.1))),
                RulerAttack.of("flanke_rechts").range(0.0, 4.4).weight(5.0f).rest(70, 7).track(8, 30.0f)
                        .favor(s -> s.struck() > 1 || s.blocking() ? 2.4 : 1.0)
                        .each((lord, level, t) -> aside(lord, t, -1.0))
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.4, 26.0f, 10.0f, 0.3, 0.1))),
                // im Lauf, den Arm lang, an ihm vorbei
                RulerAttack.of("fleche").range(4.2, 12.0).weight(10.0f).rest(110, 12).track(6, 24.0f)
                        .favor(s -> s.shooting() || s.fleeing() || s.busy() ? 2.6 : 1.0)
                        .on("dash", (lord, level, i) -> {
                            face(lord);
                            lord.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 1.4f);
                        })
                        .each((lord, level, t) -> {
                            if (t < 6 || t > 15) {
                                return;
                            }
                            for (LivingEntity victim : lord.around(level, 2.4)) {
                                if (lord.angleTo(victim) < 40.0f && lord.once(victim)) {
                                    lord.strike(level, victim, 13.0f, lord.heading, 0.6, 0.16);
                                    slash(lord, List.of(victim));
                                }
                            }
                        }),
                // der Umhang schlägt ihm ins Gesicht, dahinter kommt die Klinge
                RulerAttack.of("mantelwirbel").range(0.0, 4.0).weight(7.0f).rest(120, 12).track(5, 18.0f)
                        .favor(s -> s.foes() > 1 ? 2.4 : 1.0)
                        .on("hit", (lord, level, i) -> {
                            if (i < 2) {
                                List<LivingEntity> victims = lord.sweep(level, i, 180.0f, 6.0f, 0.4, 0.12);
                                victims.forEach(victim -> victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 26, 0), lord));
                                slash(lord, victims);
                                lord.sound(SoundEvents.WOOL_BREAK, 1.6f, 0.7f);
                            } else {
                                slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 24.0f, 11.0f, 0.5, 0.1));
                            }
                        }),

                RulerAttack.of("stichregen").range(0.4, 5.2).weight(13.0f).rest(100, 14).track(30, 13.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 24.0f, i == 5 ? 12.0f : 5.0f, i == 5 ? 0.7 : 0.05, 0.05))),
                RulerAttack.of("kreuzschnitt").range(0.0, 4.4).weight(10.0f).rest(80, 12).track(16, 14.0f).second().heavy()
                        .favor(s -> s.blocking() ? 2.6 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, i == 0 ? lord.sweep(level, i, 72.0f, 11.0f, 0.2, 0.1) : lord.sweep(level, lord.reach(i) + 0.3, 24.0f, 13.0f, 0.6, 0.12))),
                RulerAttack.of("sprungstoss").range(3.4, 10.0).weight(10.0f).rest(110, 14).track(5, 22.0f).second().heavy()
                        .favor(s -> s.shooting() || s.blocking() ? 2.0 : 1.0)
                        .on("jump", (lord, level, i) -> pounce(lord, level, 12, 2.4, 9.0, 1.9))
                        .on("hit", (lord, level, i) -> stab(lord, level, 1.9, 16.0f)),
                RulerAttack.of("rueckzugsstich").range(0.0, 4.6).weight(7.0f).rest(80, 6).track(3, 24.0f).second()
                        .favor(s -> s.struck() > 2 ? 4.0 : 0.9)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.4, 26.0f, 10.0f, 0.3, 0.1))),
                RulerAttack.of("schattenschritt").range(2.0, 9.0).weight(10.0f).rest(130, 14).track(0, 0.0f).second()
                        .favor(s -> s.shooting() || s.busy() ? 2.2 : 1.0)
                        .on("dash", (lord, level, i) -> {
                            face(lord);
                            lord.blocked = lord.moveTick();
                            lord.fresh();
                            lord.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6f, 1.4f);
                        })
                        .each((lord, level, t) -> through(lord, level, t, 5, 0.90, 1.9, 8.0f)),
                RulerAttack.of("wirbelstoss").range(0.4, 7.0).weight(9.0f).rest(100, 12).track(4, 20.0f).second()
                        .on("dash", (lord, level, i) -> face(lord))
                        .on("hit", (lord, level, i) -> slash(lord, i < 2 ? lord.sweep(level, i, 180.0f, 7.0f, 0.2, 0.1) : lord.sweep(level, lord.reach(i) + 0.4, 26.0f, 14.0f, 0.7, 0.14))));
    }

    /** Die Spitze kommt von oben herab: Es trifft, wer im Kreis steht. */
    private static void stab(RealmLordEntity lord, ServerLevel level, double radius, float damage) {
        Vec3 at = lord.mark.distanceToSqr(lord.position()) > 25.0 ? lord.position().add(lord.forward().scale(1.6)) : lord.mark;
        lord.fresh();
        lord.sound(SoundEvents.TRIDENT_HIT_GROUND, 1.6f, 0.9f);
        lord.dust(level, at, 18, 0.5);
        for (LivingEntity victim : lord.near(level, at, radius, 2.0)) {
            if (lord.once(victim)) {
                lord.strike(level, victim, damage, lord.forward(), 0.5, 0.2);
                slash(lord, List.of(victim));
            }
        }
    }

    // =====================================================================================
    // Der Fuchs
    // =====================================================================================

    static List<RulerAttack> fox() {
        return List.of(
                RulerAttack.of("doppelhieb").range(0.0, 4.0).weight(12.0f).rest(40, 10).track(10, 14.0f)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 82.0f, 9.0f, 0.4, 0.12))),
                RulerAttack.of("bolzen").range(3.6, 18.0).weight(11.0f).rest(54, 8).track(12, 30.0f).first()
                        .favor(s -> s.fleeing() || s.shooting() ? 2.0 : 1.0)
                        .begin((lord, level, i) -> lord.sound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.2f, 1.1f))
                        .on("shoot", (lord, level, i) -> bolt(lord, level)),
                RulerAttack.of("rueckschuss").range(0.0, 4.2).weight(7.0f).rest(80, 8).track(9, 30.0f).first()
                        .favor(s -> s.struck() > 1 ? 3.6 : 0.8)
                        .on("shoot", (lord, level, i) -> bolt(lord, level)),
                RulerAttack.of("sand").range(0.0, 4.6).weight(7.0f).rest(150, 6).track(6, 22.0f).first()
                        .favor(s -> s.blocking() ? 2.4 : 1.0)
                        .on("throw", LordArts::sand)
                        .follow("doppelhieb", 0.60f, 14),
                RulerAttack.of("rauch").range(0.0, 14.0).weight(7.0f).rest(220, 2).track(4, 16.0f).first()
                        .favor(s -> s.struck() > 2 || s.arrows() > 1 ? 4.0 : s.distance() > 7.0 ? 1.8 : 0.6)
                        .on("smoke", (lord, level, i) -> smoke(lord, level))
                        .on("vanish", (lord, level, i) -> vanish(lord, level, "hinterhalt")),
                RulerAttack.of("hinterhalt").weight(0.0f).rest(0, 10).track(3, 40.0f).first().heavy()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 74.0f, 14.0f, 0.5, 0.14))),
                RulerAttack.of("feger").range(0.0, 4.0).weight(8.0f).rest(80, 10).track(6, 16.0f)
                        .favor(s -> s.blocking() ? 2.4 : 1.0)
                        .on("hit", (lord, level, i) -> low(lord, level, i, 88.0f, 9.0f)),
                // rechts angesetzt, von links geschlagen
                RulerAttack.of("finte").range(0.0, 4.2).weight(8.0f).rest(70, 10).track(11, 18.0f).heavy()
                        .favor(s -> s.blocking() ? 2.0 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 80.0f, 13.0f, 0.5, 0.12))),

                RulerAttack.of("doppelzahn").range(0.0, 4.2).weight(13.0f).rest(80, 12).track(16, 13.0f).second()
                        .on("hit", (lord, level, i) -> {
                            List<LivingEntity> victims = lord.sweep(level, i, 78.0f, 7.0f, 0.15, 0.08);
                            if (i % 2 == 1) {
                                venom(lord, victims, 50);
                            }
                            slash(lord, victims);
                        }),
                // um ihn herum und von hinten zu
                RulerAttack.of("genickstich").range(0.0, 6.0).weight(10.0f).rest(100, 10).track(0, 0.0f).second()
                        .favor(s -> s.blocking() || s.busy() ? 2.4 : 1.0)
                        .on("dash", (lord, level, i) -> lord.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 1.2f))
                        .each((lord, level, t) -> {
                            if (t >= 4 && t < 10) {
                                orbit(lord, 28.0, 1.5);
                            } else if (t == 10) {
                                face(lord);
                            }
                        })
                        .on("hit", (lord, level, i) -> {
                            List<LivingEntity> victims = i == 0 ? lord.sweep(level, 3.0, 34.0f, 12.0f, 0.1, 0.05) : lord.sweep(level, i, 76.0f, 8.0f, 0.5, 0.14);
                            if (i == 0) {
                                venom(lord, victims, 80);
                            }
                            slash(lord, victims);
                        }),
                RulerAttack.of("messerwurf").range(2.4, 14.0).weight(9.0f).rest(80, 8).track(6, 26.0f).second()
                        .favor(s -> s.fleeing() || s.shooting() ? 2.2 : 1.0)
                        .on("throw", LordArts::knives),
                RulerAttack.of("wirbelklinge").range(0.0, 4.6).weight(8.0f).rest(110, 12).track(4, 16.0f).second()
                        .favor(s -> s.foes() > 1 ? 2.6 : 0.9)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 180.0f, 8.0f, 0.4, 0.14))),
                RulerAttack.of("sprungschnitt").range(3.0, 9.5).weight(10.0f).rest(110, 12).track(5, 22.0f).second().heavy()
                        .on("jump", (lord, level, i) -> pounce(lord, level, 12, 2.6, 9.0, 2.0))
                        .on("hit", (lord, level, i) -> stab(lord, level, 2.0, 15.0f)),
                RulerAttack.of("rauch2").range(0.0, 14.0).weight(7.0f).rest(240, 2).track(4, 16.0f).second()
                        .favor(s -> s.struck() > 2 || s.arrows() > 1 ? 4.0 : s.distance() > 7.0 ? 1.8 : 0.6)
                        .on("smoke", (lord, level, i) -> smoke(lord, level))
                        .on("vanish", (lord, level, i) -> vanish(lord, level, "genickstich")));
    }

    private static void venom(RealmLordEntity lord, List<LivingEntity> victims, int ticks) {
        victims.forEach(victim -> victim.addEffect(new MobEffectInstance(MobEffects.POISON, ticks, 0), lord));
    }

    /** Ein Bolzen aus der kleinen Armbrust: schnell, flach, mit ein wenig Vorhalt. */
    private static void bolt(RealmLordEntity lord, ServerLevel level) {
        face(lord);
        Vec3 from = lord.position().add(lord.forward().scale(0.9)).add(0.0, 1.35 * lord.look().scale(), 0.0);
        Arrow arrow = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        arrow.setOwner(lord);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setBaseDamage(4.0 * RulerLook.might(lord.realm().kind()));
        LivingEntity target = lord.getTarget();
        Vec3 aim = target == null ? lord.forward() : target.position().add(0.0, target.getBbHeight() * 0.55, 0.0)
                .add(target.getDeltaMovement().multiply(1.0, 0.0, 1.0).scale(lord.distanceTo(target) / 2.4 * 0.7)).subtract(from);
        double flat = Math.hypot(aim.x, aim.z);
        arrow.shoot(aim.x, aim.y + flat * 0.022, aim.z, 2.4f, 1.2f);
        level.addFreshEntity(arrow);
        lord.sound(SoundEvents.CROSSBOW_SHOOT, 1.6f, 1.15f);
    }

    /** Drei Messer als Fächer. */
    private static void knives(RealmLordEntity lord, ServerLevel level, int index) {
        LivingEntity target = lord.getTarget();
        Vec3 from = lord.position().add(lord.forward().scale(0.8)).add(0.0, 1.4 * lord.look().scale(), 0.0);
        Vec3 aim = target == null ? lord.forward() : target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(from);
        double flat = Math.hypot(aim.x, aim.z);
        for (int k = -1; k <= 1; k++) {
            ThrownWeaponEntity knife = new ThrownWeaponEntity(level, lord, new ItemStack(Knights.THROWING_KNIFE.get()), ThrowingWeaponItem.Kind.KNIFE, 1.0f);
            knife.setPos(from.x, from.y, from.z);
            knife.pickup = AbstractArrow.Pickup.DISALLOWED;
            Vec3 way = aim.yRot(k * 11.0f * Mth.DEG_TO_RAD);
            knife.shoot(way.x, way.y + flat * 0.06, way.z, 1.9f, 1.0f);
            level.addFreshEntity(knife);
        }
        lord.sound(SoundEvents.WITCH_THROW, 1.4f, 1.0f);
    }

    /** Eine Handvoll Sand: Wer vor ihm steht, sieht einen Augenblick lang nichts. */
    private static void sand(RealmLordEntity lord, ServerLevel level, int index) {
        Vec3 f = lord.forward();
        Vec3 at = lord.position().add(f.scale(1.7)).add(0.0, 1.5, 0.0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), at.x, at.y, at.z, 70, 0.8, 0.45, 0.8, 0.0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), at.x, at.y, at.z, 40, 0.6, 0.35, 0.6, 0.12);
        lord.sound(SoundEvents.SAND_BREAK, 1.8f, 1.2f);
        for (LivingEntity victim : lord.around(level, 4.2)) {
            if (lord.angleTo(victim) > 48.0f) {
                continue;
            }
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 44, 0), lord);
            daze(lord, victim, 36);
            if (victim instanceof Mob mob && lord.getRandom().nextBoolean()) {
                mob.setTarget(null);
            }
        }
    }

    /** Eine Rauchkugel zerplatzt: Dichte Schwaden, in denen man nichts erkennt. */
    private static void smoke(RealmLordEntity lord, ServerLevel level) {
        Vec3 at = lord.position().add(lord.forward().scale(0.8));
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.6, at.z, 46, 0.9, 0.7, 0.9, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.9, at.z, 60, 1.0, 0.8, 1.0, 0.02);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.5, at.z, 40, 0.7, 0.5, 0.7, 0.08);
        lord.sound(SoundEvents.FIRE_EXTINGUISH, 1.8f, 0.7f);
        lord.sound(SoundEvents.GLASS_BREAK, 1.2f, 0.8f);
        for (LivingEntity victim : lord.around(level, 2.6)) {
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 24, 0), lord);
            if (victim instanceof Player player && player.isUsingItem()) {
                player.stopUsingItem();
            }
        }
    }

    /** … und er steht hinter seinem Gegner (oder daneben, wo eben Platz ist). */
    private static void vanish(RealmLordEntity lord, ServerLevel level, String then) {
        LivingEntity target = lord.getTarget();
        if (target == null) {
            return;
        }
        Vec3 back = target.getLookAngle().multiply(-1.0, 0.0, -1.0);
        back = back.lengthSqr() < 1.0e-3 ? lord.toward(target.position()) : back.normalize();
        for (float turn : new float[] {0.0f, 40.0f, -40.0f, 85.0f, -85.0f, 130.0f, -130.0f}) {
            Vec3 to = lord.ground(target.position().add(back.yRot(turn * Mth.DEG_TO_RAD).scale(2.0)));
            AABB there = lord.getBoundingBox().move(to.subtract(lord.position()));
            if (Math.abs(to.y - target.getY()) > 1.6 || !lord.mayStand(to) || !level.noCollision(lord, there) || level.containsAnyLiquid(there)
                    || level.getBlockState(BlockPos.containing(to).below()).getCollisionShape(level, BlockPos.containing(to).below()).isEmpty()) {
                continue;
            }
            level.sendParticles(ParticleTypes.LARGE_SMOKE, lord.getX(), lord.getY(0.5), lord.getZ(), 30, 0.4, 0.8, 0.4, 0.02);
            lord.teleportTo(to.x, to.y, to.z);
            lord.turnTo(target.position(), 360.0f);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, to.x, to.y + 1.0, to.z, 40, 0.4, 0.8, 0.4, 0.03);
            level.playSound(null, to.x, to.y + 1.0, to.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.9f, 1.3f);
            lord.start(level, then);
            return;
        }
    }
}
