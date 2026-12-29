package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.HOP;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.pierce;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.pounce;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.slam;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.slash;
import static io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks.thud;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Noch mehr Kampfkunst der vier großen Herrscher (seit 2.0): Jeder kennt gut zwanzig Attacken ({@link RulerAttacks} hat die ersten). Manche
 * bestrafen eine Gewohnheit – wer sich hinter dem Schild versteckt, zu früh ausweicht, immer von hinten kommt oder am Boden klebt –, und
 * gegen jede hilft etwas anderes: springen, zur Seite treten, ablenken, Abstand halten.
 */
final class RulerArts {
    private RulerArts() {}

    // =====================================================================================
    // König Harald
    // =====================================================================================

    static List<RulerAttack> harald() {
        return List.of(
                // der Stampfer: Wer zu nah klebt, dem springt der Boden unter den Füßen weg
                RulerAttack.of("stampfer").range(0.0, 3.2).weight(6.0f).rest(110, 10).track(9, 8.0f).first().wide(180.0f)
                        .favor(s -> s.foes() > 1 ? 2.6 : s.struck() > 2 ? 2.2 : 0.8)
                        .on("hit", (lord, level, i) -> slam(lord, level, 0.5, 1.8, 8.0f, 6.0f, 4.6)),
                // der Rabenschnabel greift über den Schild und zieht ihn heran – mitten in den Schildstoß
                RulerAttack.of("hakenzug").range(2.0, 4.8).weight(8.0f).rest(130, 12).track(11, 12.0f).first().heavy()
                        .favor(s -> s.blocking() ? 3.2 : s.busy() ? 2.2 : 0.9)
                        .on("hook", (lord, level, i) -> hook(lord, level, 4.4, 40.0f))
                        .on("pull", (lord, level, i) -> pull(lord, level, 6.0f, 1.7))
                        .on("hit", (lord, level, i) -> {
                            List<LivingEntity> victims = lord.sweep(level, 3.0, 55.0f, 9.0f, 1.3, 0.35);
                            for (LivingEntity victim : victims) {
                                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2), lord);
                            }
                            thud(lord, level, victims);
                        }),
                // die Schildkante von unten ans Kinn, der Hammer hinterher
                RulerAttack.of("schildkante").range(0.0, 3.4).weight(9.0f).rest(80, 14).track(8, 12.0f).first()
                        .on("hit", (lord, level, i) -> {
                            if (i == 0) {
                                thud(lord, level, lord.sweep(level, 2.9, 42.0f, 8.0f, 0.12, 0.52));
                            } else {
                                slam(lord, level, 1.9 * lord.look().scale(), 2.2, 13.0f, 0.0f, 2.2);
                            }
                        }),
                RulerAttack.of("rundschlag").range(0.0, 4.6).weight(7.0f).rest(120, 14).track(9, 9.0f).first().wide(180.0f)
                        .favor(s -> s.foes() > 1 ? 3.0 : s.angle() > 70.0f ? 3.0 : 0.7)
                        .on("hit", (lord, level, i) -> {
                            if (i == 0) {
                                lord.fresh();
                            }
                            thud(lord, level, around(lord, level, i, 90.0f * i, 75.0f, 14.0f, 1.1, 0.26));
                        }),
                // der Kopfstoß: wer an ihm klebt und trinkt oder den Schild hebt
                RulerAttack.of("kopfstoss").range(0.0, 1.9).weight(9.0f).rest(100, 8).track(4, 20.0f).first()
                        .favor(s -> s.busy() || s.blocking() ? 3.4 : 1.0)
                        .on("hit", (lord, level, i) -> {
                            for (LivingEntity victim : lord.sweep(level, 2.3, 40.0f, 8.0f, 0.55, 0.12)) {
                                daze(lord, victim, 30);
                                lord.sound(ModSounds.ROBBER_KNIGHT_BASH.get(), 1.6f, 1.2f);
                            }
                        })
                        .follow("hieb", 0.5f, 12),
                RulerAttack.of("schildbeben").range(0.0, 6.0).weight(7.0f).rest(150, 16).track(12, 7.0f).first().heavy()
                        .favor(s -> s.foes() > 1 ? 2.0 : 0.9)
                        .on("hit", (lord, level, i) -> slam(lord, level, 1.2, 1.9, 13.0f, 8.0f, 7.5)),

                RulerAttack.of("pendel").range(0.0, 4.8).weight(11.0f).rest(120, 18).track(37, 7.5f).second()
                        .on("hit", (lord, level, i) -> {
                            if (i < 2) {
                                thud(lord, level, lord.sweep(level, i, 78.0f, 13.0f, 0.75, 0.2));
                            } else {
                                slam(lord, level, 2.5, 17.0f, 8.0f, 6.5);
                            }
                        }),
                RulerAttack.of("hammerstoss").range(1.6, 5.4).weight(8.0f).rest(70, 10).track(7, 16.0f).second()
                        .favor(s -> s.busy() ? 3.0 : s.fleeing() || s.distance() > 3.4 ? 1.8 : 0.8)
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, lord.reach(i) + 0.2, 24.0f, 13.0f, 1.3, 0.16)))
                        .follow("dreischlag", 0.35f, 14),
                // das Fallbeil: Er wartet mit erhobenem Hammer – wer zu früh ausweicht, steht wieder darunter
                RulerAttack.of("fallbeil").range(0.0, 5.6).weight(9.0f).rest(140, 26).track(21, 12.0f).second().heavy()
                        .begin((lord, level, i) -> lord.sound(ModSounds.SOLDIER_WARCRY.get(), 1.2f, 0.6f))
                        .on("hit", (lord, level, i) -> slam(lord, level, 3.0, 23.0f, 10.0f, 9.5)),
                RulerAttack.of("drehschritt").range(0.0, 3.4).weight(7.0f).rest(80, 12).track(12, 18.0f).second()
                        .favor(s -> s.struck() > 2 ? 3.2 : 0.8)
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 88.0f, 15.0f, 1.0, 0.24))),
                RulerAttack.of("bebenkette").range(1.5, 8.0).weight(10.0f).rest(150, 22).track(30, 6.0f).second().heavy()
                        .favor(s -> s.fleeing() || s.distance() > 4.0 ? 1.8 : 0.9)
                        .on("hit", (lord, level, i) -> slam(lord, level, 2.2, 14.0f + i * 2.0f, 7.0f, 5.0 + i)),
                // das Geröll: Brocken aus dem Boden – gegen Schützen
                RulerAttack.of("geroell").range(3.0, 13.0).weight(8.0f).rest(120, 14).track(11, 12.0f).second()
                        .favor(s -> s.shooting() || s.fleeing() ? 2.8 : 0.9)
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, i, 80.0f, 12.0f, 0.8, 0.3)))
                        .on("throw", (lord, level, i) -> rubble(lord, level)));
    }

    /** Brocken fliegen in einem Fächer nach vorn; ein erhobener Schild hält sie auf. */
    private static void rubble(RealmLordEntity lord, ServerLevel level) {
        Vec3 dir = lord.forward();
        Vec3 from = lord.ground(lord.position().add(dir.scale(1.4)));
        double length = 11.0;
        double fast = 0.95;
        lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 2.6f, 1.0f);
        lord.sound(SoundEvents.DEEPSLATE_BREAK, 2.0f, 0.6f);
        lord.quake(level, 16.0, 0.6f, 9);
        lord.dust(level, from, 40, 0.8);
        lord.fresh();
        SpellFxEntity.create(level, SpellFxEntity.Kind.QUAKE, from, null, 0, (int) Math.ceil(length / fast * 1.4) + 3, 0.6f).param((float) fast)
                .end(from.add(dir.scale(length)))
                .onTick(fx -> {
                    double r = 0.6 + fast * fx.tickCount;
                    if (r > length) {
                        return;
                    }
                    for (LivingEntity victim : lord.near(level, from, r + 0.6, 2.6)) {
                        Vec3 to = victim.position().subtract(from).multiply(1.0, 0.0, 1.0);
                        double d = to.length();
                        if (d > r - 1.3 && (d < 1.2 || to.normalize().dot(dir) > 0.86) && lord.once(victim)) {
                            lord.strike(level, victim, 11.0f, dir, 0.7, 0.24);
                        }
                    }
                }).spawn();
    }

    // =====================================================================================
    // Herzogin Morwen
    // =====================================================================================

    static List<RulerAttack> morwen() {
        return List.of(
                // der Stielstoß: aus dem Stand, unterbricht jeden Schluck
                RulerAttack.of("stielstoss").range(0.0, 3.0).weight(7.0f).rest(50, 6).track(6, 18.0f)
                        .favor(s -> s.busy() ? 3.6 : 1.0)
                        .on("hit", (lord, level, i) -> {
                            for (LivingEntity victim : lord.sweep(level, 3.1, 30.0f, 7.0f, 0.75, 0.1)) {
                                daze(lord, victim, 16);
                                lord.sound(ModSounds.ROBBER_KNIGHT_BASH.get(), 1.0f, 1.5f);
                            }
                        })
                        .follow("maehen", 0.55f, 13).follow("krallen", 0.55f, 13),
                RulerAttack.of("stabrad").range(1.0, 6.5).weight(8.0f).rest(120, 12).track(31, 8.0f).first()
                        .favor(s -> s.arrows() > 0 || s.shooting() ? 3.0 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, i < 3 ? lord.sweep(level, 2.8, 55.0f, 5.0f, 0.3, 0.1) : lord.sweep(level, i, 105.0f, 12.0f, 0.55, 0.15))),
                // die tiefe Mahd: knöchelhoch – wer springt, kommt davon
                RulerAttack.of("tiefmaht").range(0.0, 4.4).weight(8.0f).rest(80, 12).track(9, 12.0f)
                        .on("hit", (lord, level, i) -> low(lord, level, i, 105.0f, 10.0f)),
                RulerAttack.of("aufzug").range(0.0, 3.8).weight(8.0f).rest(90, 10).track(8, 13.0f)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 62.0f, 11.0f, 0.1, 0.62)))
                        .follow("mondbogen", 0.3f, 17),
                // der Kreisschritt: in einer Drehung an ihm vorbei – die Mahd kommt von hinten
                RulerAttack.of("kreisschritt").range(1.0, 5.0).weight(8.0f).rest(90, 10).track(15, 45.0f)
                        .favor(s -> s.blocking() ? 3.4 : 1.0)
                        .on("dash", (lord, level, i) -> {
                            lord.heading = new Vec3(lord.getRandom().nextBoolean() ? 1.0 : -1.0, 0.0, 0.0);
                            lord.sound(ModSounds.RAVEN_FLAP.get(), 1.8f, 0.9f);
                        })
                        .each((lord, level, t) -> {
                            if (t >= 3 && t < 11) {
                                orbit(lord, lord.heading.x * 21.0, 2.4);
                            }
                        })
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 95.0f, 12.0f, 0.45, 0.15))),
                // der Nackenhieb greift über jeden Schild
                RulerAttack.of("nackenhieb").range(1.8, 5.0).weight(8.0f).rest(100, 8).track(9, 13.0f)
                        .favor(s -> s.blocking() ? 3.6 : 0.9)
                        .on("hook", (lord, level, i) -> hook(lord, level, 4.6, 36.0f))
                        .on("pull", (lord, level, i) -> pull(lord, level, 12.0f, 1.8)),

                RulerAttack.of("todesrad").range(0.0, 5.4).weight(11.0f).rest(120, 18).track(30, 9.0f).second()
                        .on("hit", (lord, level, i) -> {
                            if (i < 2) {
                                slash(lord, lord.sweep(level, i, 70.0f, 11.0f, 0.3, 0.12));
                            } else {
                                pierce(lord, level, 16.0f);
                            }
                        }),
                RulerAttack.of("sichelsprung").range(3.5, 10.0).weight(10.0f).rest(110, 14).track(7, 20.0f).second().heavy()
                        .favor(s -> s.shooting() || s.busy() || s.fleeing() ? 2.4 : 1.0)
                        .on("jump", (lord, level, i) -> {
                            pounce(lord, level, 13, 2.2, 9.0, 2.6);
                            lord.sound(ModSounds.RAVEN_FLAP.get(), 2.0f, 0.7f);
                        })
                        .on("hit", (lord, level, i) -> pierce(lord, level, 19.0f)),
                RulerAttack.of("krallen").range(0.0, 4.4).weight(12.0f).rest(50, 9).track(17, 12.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 68.0f, 9.0f, 0.25, 0.1)))
                        .follow("aufzug", 0.35f, 21),
                // der Rabenzug: zweimal quer durch ihn hindurch
                RulerAttack.of("rabenzug").range(2.5, 9.0).weight(9.0f).rest(130, 12).track(0, 0.0f).second()
                        .favor(s -> s.shooting() || s.busy() ? 2.4 : 1.0)
                        .on("dash", (lord, level, i) -> {
                            face(lord);
                            lord.fresh();
                            lord.blocked = lord.moveTick();
                            lord.sound(ModSounds.RAVEN_FLAP.get(), 2.0f, 0.75f);
                        })
                        .each((lord, level, t) -> through(lord, level, t, 6, 0.95, 2.6, 11.0f)),
                // das Aufspießen: hochgerissen und über die Schulter geworfen
                RulerAttack.of("aufspiessen").range(1.8, 5.8).weight(8.0f).rest(170, 18).track(9, 14.0f).second()
                        .favor(s -> s.busy() || s.fleeing() ? 2.4 : 0.9)
                        .on("hit", (lord, level, i) -> {
                            lord.caught = null;
                            for (LivingEntity victim : lord.sweep(level, lord.reach(i) + 0.2, 22.0f, 9.0f, 0.0, 0.0)) {
                                lord.caught = victim.getUUID();
                                lord.sound(SoundEvents.TRIDENT_HIT, 1.8f, 0.6f);
                                break;
                            }
                        })
                        .each((lord, level, t) -> impale(lord, level, t, 13, 28))
                        .on("throw", (lord, level, i) -> {
                            LivingEntity victim = lord.caughtVictim(level);
                            lord.caught = null;
                            if (victim != null) {
                                Vec3 back = lord.forward().scale(-1.0);
                                lord.strike(level, victim, 9.0f, back, 0.0, 0.0);
                                victim.setDeltaMovement(back.x * 0.95, 0.62, back.z * 0.95);
                                victim.needsSync = true;
                                slash(lord, List.of(victim));
                            }
                        }),
                RulerAttack.of("rueckwirbel").range(0.0, 3.6).weight(7.0f).rest(130, 6).track(5, 16.0f).second().wide(180.0f)
                        .favor(s -> s.foes() > 2 || s.struck() > 3 ? 3.4 : 0.6)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 180.0f, 7.0f, 0.7, 0.18)))
                        .follow("sensenwurf", 0.45f, 32));
    }

    // =====================================================================================
    // Fürst Kasimir
    // =====================================================================================

    static List<RulerAttack> kasimir() {
        return List.of(
                RulerAttack.of("wirbeldach").range(0.5, 6.0).weight(8.0f).rest(120, 14).track(26, 9.0f).first()
                        .favor(s -> s.arrows() > 0 ? 2.4 : 1.0)
                        .on("hit", (lord, level, i) -> {
                            if (i < 2) {
                                slash(lord, lord.sweep(level, 3.0, 62.0f, 6.0f, 0.3, 0.1));
                            } else {
                                slash(lord, lord.sweep(level, i, 34.0f, 14.0f, 0.5, 0.2));
                                lord.dust(level, lord.position().add(lord.forward().scale(2.2)), 18, 0.5);
                                lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 1.4f, 1.25f);
                            }
                        }),
                // ein Stoß nach vorn, einer nach hinten – niemand steht sicher in seinem Rücken
                RulerAttack.of("gegenende").range(0.0, 4.6).weight(7.0f).rest(70, 10).track(5, 16.0f).first()
                        .favor(s -> s.foes() > 1 ? 2.8 : 0.8)
                        .on("hit", (lord, level, i) -> slash(lord, i == 0 ? lord.sweep(level, lord.reach(0) + 0.2, 24.0f, 10.0f, 0.6, 0.12)
                                : around(lord, level, 1, 180.0f, 40.0f, 11.0f, 0.7, 0.14))),
                // der Klingensturm: vier Schnitte, immer mit dem anderen Ende
                RulerAttack.of("wippe").range(0.0, 4.4).weight(10.0f).rest(90, 14).track(28, 10.0f).first()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 66.0f, 6.0f, 0.15, 0.08))),
                RulerAttack.of("drehstich").range(1.8, 5.8).weight(8.0f).rest(80, 12).track(14, 18.0f).first()
                        .favor(s -> s.busy() || s.fleeing() ? 2.4 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 22.0f, 15.0f, 0.9, 0.16))),
                RulerAttack.of("rueckensprung").range(0.0, 3.0).weight(5.0f).rest(110, 4).track(4, 18.0f).first()
                        .favor(s -> s.struck() > 2 ? 4.4 : 0.5)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 85.0f, 9.0f, 0.5, 0.18))),
                // der Stabsprung: die Klinge in den Boden, beide Füße voran
                RulerAttack.of("stabsprung").range(2.4, 7.0).weight(8.0f).rest(110, 14).track(7, 18.0f).first().heavy()
                        .favor(s -> s.blocking() || s.shooting() ? 2.6 : 1.0)
                        .on("jump", (lord, level, i) -> {
                            LivingEntity target = lord.getTarget();
                            Vec3 dir = target == null ? lord.forward() : lord.toward(target.position());
                            double far = target == null ? 3.0 : Mth.clamp(lord.flat(target) - 1.4, 0.0, 5.0);
                            lord.heading = dir;
                            lord.leap(lord.ground(lord.position().add(dir.scale(far))), 6, 0.7);
                            lord.sound(SoundEvents.GOAT_LONG_JUMP, 1.2f, 0.9f);
                        })
                        .on("hit", (lord, level, i) -> thud(lord, level, lord.sweep(level, 2.6, 50.0f, 12.0f, 1.6, 0.4))),

                RulerAttack.of("scherenlauf").range(2.0, 7.0).weight(10.0f).rest(90, 12).track(6, 18.0f).second().heavy()
                        .favor(s -> s.blocking() || s.fleeing() ? 2.6 : 1.0)
                        .on("hit", (lord, level, i) -> {
                            slash(lord, lord.sweep(level, i, 48.0f, 15.0f, 0.4, 0.14));
                            lord.sound(SoundEvents.SHEEP_SHEAR, 1.4f, 0.6f);
                        }),
                RulerAttack.of("fontaene").range(0.0, 3.8).weight(9.0f).rest(90, 12).track(8, 14.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 52.0f, 12.0f, 0.12, 0.66)))
                        .follow("trommelfeuer", 0.35f, 17),
                RulerAttack.of("trommelfeuer").range(0.0, 3.8).weight(9.0f).rest(130, 18).track(36, 10.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 46.0f, 4.5f + (i == 7 ? 4.0f : 0.0f), i == 7 ? 0.7 : 0.05, 0.05))),
                // der Doppelstoß: beide Spitzen zugleich – kein Schild hält das
                RulerAttack.of("doppelstoss").range(1.6, 5.6).weight(9.0f).rest(90, 16).track(10, 15.0f).second().heavy()
                        .favor(s -> s.blocking() ? 3.2 : s.busy() ? 2.4 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 24.0f, 17.0f, 1.0, 0.2))),
                RulerAttack.of("kreisel").range(0.0, 4.2).weight(8.0f).rest(120, 14).track(6, 12.0f).second().wide(180.0f)
                        .favor(s -> s.foes() > 1 ? 2.8 : 0.9)
                        .on("hit", (lord, level, i) -> {
                            if (i < 2) {
                                low(lord, level, i, 180.0f, 8.0f);
                            } else {
                                slash(lord, lord.sweep(level, i, 180.0f, 8.0f, 0.5, 0.24));
                            }
                        }),
                // das Klingenkreuz: gekreuzt gedeckt – jeder Schlag dagegen macht den Gegenschlag stärker
                RulerAttack.of("klingenkreuz").range(0.0, 4.2).weight(6.0f).rest(120, 12).track(17, 12.0f).second()
                        .favor(s -> s.struck() > 1 ? 4.0 : 0.6)
                        .on("hit", (lord, level, i) -> {
                            int held = Math.min(4, lord.blocked);
                            slash(lord, lord.sweep(level, i, 100.0f, 10.0f + 2.0f * held, 0.7 + 0.25 * held, 0.22));
                        }));
    }

    // =====================================================================================
    // Graf Ansgar
    // =====================================================================================

    static List<RulerAttack> ansgar() {
        return List.of(
                RulerAttack.of("schnappschnitt").range(0.0, 3.6).weight(8.0f).rest(26, 3).track(5, 22.0f)
                        .favor(s -> s.busy() ? 3.0 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 48.0f, 6.0f, 0.15, 0.06)))
                        .follow("doppelhieb", 0.4f, 9).follow("finte", 0.3f, 10).follow("acht", 0.4f, 10),
                RulerAttack.of("kreuzhieb").range(0.0, 3.8).weight(8.0f).rest(80, 12).track(8, 15.0f).first().heavy()
                        .favor(s -> s.blocking() ? 2.4 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 46.0f, 14.0f, 0.5, 0.16))),
                RulerAttack.of("fluegelschlag").range(0.0, 3.8).weight(7.0f).rest(80, 10).track(7, 15.0f).first()
                        .favor(s -> s.foes() > 1 ? 2.4 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 100.0f, 10.0f, 1.0, 0.24))),
                RulerAttack.of("stichfolge").range(1.0, 5.2).weight(9.0f).rest(70, 10).track(14, 12.0f)
                        .favor(s -> s.fleeing() || s.distance() > 3.2 ? 1.8 : 0.9)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.2, 24.0f, i == 2 ? 9.0f : 6.0f, i == 2 ? 0.6 : 0.1, 0.08))),
                // die Rolle: unter dem Hieb hindurch, hinter ihm wieder auf den Beinen
                RulerAttack.of("rolle").range(1.0, 5.5).weight(6.0f).rest(100, 8).track(3, 40.0f)
                        .favor(s -> s.struck() > 1 || s.shooting() ? 3.0 : 0.8)
                        .on("dash", (lord, level, i) -> lord.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.7f))
                        .each((lord, level, t) -> {
                            if (t >= 11 && t < 15 && lord.getTarget() != null) {
                                lord.turnTo(lord.getTarget().position(), 70.0f);
                            }
                        })
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 70.0f, 12.0f, 0.2, 0.42))),
                // die Finte: der Hieb, der nicht kommt – und der Stich, der kommt
                RulerAttack.of("finte").range(1.2, 5.0).weight(8.0f).rest(70, 9).track(12, 18.0f)
                        .favor(s -> s.blocking() ? 2.6 : 1.0)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.3, 22.0f, 14.0f, 0.5, 0.12))),

                RulerAttack.of("sturzflug").range(3.0, 10.0).weight(10.0f).rest(110, 14).track(6, 22.0f).second().heavy()
                        .favor(s -> s.shooting() || s.busy() || s.fleeing() ? 2.6 : 1.0)
                        .on("jump", (lord, level, i) -> pounce(lord, level, 12, 2.4, 9.0, 2.3))
                        .on("hit", (lord, level, i) -> {
                            Vec3 at = lord.ground(lord.position().add(lord.forward().scale(1.5)));
                            lord.sound(SoundEvents.TRIDENT_HIT_GROUND, 2.0f, 0.8f);
                            lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 1.4f, 1.4f);
                            lord.dust(level, at, 24, 0.7);
                            lord.fresh();
                            for (LivingEntity victim : lord.near(level, at, 1.9, 2.0)) {
                                if (lord.once(victim) && lord.strike(level, victim, 17.0f, lord.toward(victim.position()), 0.5, 0.3)) {
                                    slash(lord, List.of(victim));
                                }
                            }
                        }),
                RulerAttack.of("acht").range(0.0, 4.6).weight(11.0f).rest(70, 12).track(24, 12.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 66.0f, 7.0f, 0.12, 0.07))),
                RulerAttack.of("windmuehle").range(0.0, 3.8).weight(9.0f).rest(110, 14).track(28, 11.0f).second()
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 44.0f, 5.0f + (i == 5 ? 4.0f : 0.0f), i == 5 ? 0.6 : 0.05, 0.06))),
                // die Rückkehr: ein Satz fort – und schon ist er wieder da
                RulerAttack.of("rueckkehr").range(0.0, 4.0).weight(7.0f).rest(100, 10).track(8, 26.0f).second()
                        .favor(s -> s.struck() > 1 ? 2.8 : 0.9)
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, lord.reach(i) + 0.4, 22.0f, 15.0f, 0.7, 0.14))),
                // der Federschritt: rechts und links an ihm vorbei, jedes Mal ein Schnitt
                RulerAttack.of("federschritt").range(0.8, 4.6).weight(8.0f).rest(90, 8).track(15, 45.0f).second()
                        .favor(s -> s.blocking() ? 3.2 : 1.0)
                        .on("dash", (lord, level, i) -> {
                            lord.heading = new Vec3(i == 0 ? lord.getRandom().nextBoolean() ? 1.0 : -1.0 : -lord.heading.x, 0.0, 0.0);
                            lord.blocked = lord.moveTick();
                            lord.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 1.3f);
                        })
                        .each((lord, level, t) -> {
                            if (lord.blocked > 0 && t >= lord.blocked && t < lord.blocked + 5) {
                                orbit(lord, lord.heading.x * 17.0, 2.3);
                            }
                        })
                        .on("hit", (lord, level, i) -> slash(lord, lord.sweep(level, i, 75.0f, 9.0f, 0.2, 0.08))),
                // der Schwanengesang: alles, was er kann, in einem Atemzug
                RulerAttack.of("schwanengesang").range(0.0, 5.0).weight(8.0f).rest(260, 26).track(29, 9.0f).second()
                        .on("hit", (lord, level, i) -> {
                            if (i < 2) {
                                slash(lord, lord.sweep(level, i, 72.0f, 8.0f, 0.15, 0.08));
                            } else if (i < 4) {
                                slash(lord, lord.sweep(level, i, 180.0f, 7.0f, 0.25, 0.14));
                            } else {
                                slash(lord, lord.sweep(level, i, 60.0f, 18.0f, 0.9, 0.36));
                                lord.dust(level, lord.position().add(lord.forward().scale(1.8)), 26, 0.7);
                                lord.sound(ModSounds.ROBBER_KNIGHT_SMASH.get(), 1.8f, 1.2f);
                            }
                        }));
    }

    // =====================================================================================
    // Werkzeug
    // =====================================================================================

    /** Hakt alle ein, die vor ihm stehen (merkt sie sich): Ein erhobener Schild wird heruntergezogen. */
    private static void hook(RealmLordEntity lord, ServerLevel level, double reach, float half) {
        lord.fresh();
        for (LivingEntity victim : lord.around(level, reach)) {
            if (lord.angleTo(victim) < half) {
                lord.once(victim);
                lord.sound(SoundEvents.CHAIN_PLACE, 1.6f, 0.75f);
                if (victim instanceof Player player && player.isUsingItem()) {
                    player.stopUsingItem();
                }
            }
        }
    }

    /** Zieht die Eingehakten bis auf {@code stop} Blöcke heran. */
    private static void pull(RealmLordEntity lord, ServerLevel level, float damage, double stop) {
        for (LivingEntity victim : lord.around(level, 6.5)) {
            if (lord.once(victim)) {
                continue;                                                           // nicht eingehakt
            }
            Vec3 to = lord.position().add(lord.forward().scale(stop)).subtract(victim.position());
            lord.strike(level, victim, damage, Vec3.ZERO, 0.0, 0.0);
            victim.setDeltaMovement(to.x * 0.36, 0.2, to.z * 0.36);
            victim.needsSync = true;
            slash(lord, List.of(victim));
        }
    }

    /** Wie {@link RealmLordEntity#sweep}, aber in der Richtung {@code center} (Grad, + = zu seiner Linken); jeder nur einmal je Attacke. */
    private static List<LivingEntity> around(RealmLordEntity lord, ServerLevel level, int index, float center, float half, float damage, double knock, double lift) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity victim : lord.around(level, lord.reach(index))) {
            if (Math.abs(Mth.wrapDegrees(lord.sideOf(victim) - center)) <= half && lord.once(victim)
                    && lord.strike(level, victim, damage, lord.toward(victim.position()), knock, lift)) {
                out.add(victim);
            }
        }
        return out;
    }

    /** Knöchelhoch: trifft nur, wer am Boden steht. */
    private static void low(RealmLordEntity lord, ServerLevel level, int index, float half, float damage) {
        for (LivingEntity victim : lord.around(level, lord.reach(index))) {
            if (lord.angleTo(victim) < half && victim.getY() < lord.getY() + HOP) {
                lord.strike(level, victim, damage, lord.toward(victim.position()), 0.3, 0.32);
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 45, 1), lord);
                slash(lord, List.of(victim));
            }
        }
        lord.dust(level, lord.position().add(lord.forward().scale(1.6)), 12, 1.0);
    }

    /** Benommen: langsam, und was er gerade benutzt, fällt ihm aus der Hand. */
    private static void daze(RealmLordEntity lord, LivingEntity victim, int ticks) {
        victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 2), lord);
        if (victim instanceof Player player && player.isUsingItem() && !player.isBlocking()) {
            player.stopUsingItem();
        }
    }

    /** Ein Schritt auf dem Kreis um sein Ziel (Grad je Tick), dabei auf den Abstand {@code want}. */
    private static void orbit(RealmLordEntity lord, double degrees, double want) {
        LivingEntity target = lord.getTarget();
        if (target == null) {
            return;
        }
        double dx = lord.getX() - target.getX();
        double dz = lord.getZ() - target.getZ();
        double r = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
        double a = Math.atan2(dz, dx) + Math.toRadians(degrees);
        double next = Mth.lerp(0.35, r, want + target.getBbWidth() * 0.5);
        Vec3 step = new Vec3(target.getX() + Math.cos(a) * next - lord.getX(), 0.0, target.getZ() + Math.sin(a) * next - lord.getZ());
        double length = step.length();
        lord.steer(length > 1.05 ? step.scale(1.05 / length) : step);
    }

    private static void face(RealmLordEntity lord) {
        LivingEntity target = lord.getTarget();
        if (target != null) {
            lord.turnTo(target.position(), 360.0f);
        }
        lord.heading = lord.forward();
    }

    /** Ein Satz durch den Gegner hindurch: {@code ticks} lang ab {@code lord.blocked}; dazwischen dreht er sich wieder zu ihm. */
    private static void through(RealmLordEntity lord, ServerLevel level, int t, int ticks, double speed, double reach, float damage) {
        if (lord.blocked > 0 && t >= lord.blocked && t < lord.blocked + ticks) {
            lord.steer(lord.heading.scale(speed));
            for (LivingEntity victim : lord.around(level, reach)) {
                if (lord.once(victim)) {
                    lord.strike(level, victim, damage, lord.heading, 0.2, 0.14);
                    slash(lord, List.of(victim));
                }
            }
        } else if (lord.getTarget() != null) {
            lord.turnTo(lord.getTarget().position(), 30.0f);
        }
    }

    /** Wer aufgespießt ist, hängt an der Klinge: erst vor ihr, dann hoch über ihr. */
    private static void impale(RealmLordEntity lord, ServerLevel level, int t, int from, int until) {
        LivingEntity victim = lord.caughtVictim(level);
        if (victim == null || t < from || t >= until) {
            return;
        }
        double u = Mth.clamp((t - from - 3) / (double) (until - from - 3), 0.0, 1.0);
        double s = lord.look().scale();
        Vec3 at = lord.position().add(lord.forward().scale((2.5 - 1.7 * u) * s)).add(0.0, (0.5 + 2.7 * u * u) * s, 0.0);
        Vec3 way = at.subtract(victim.position());
        double d = way.length();
        if (d > 7.0) {
            lord.caught = null;
            return;
        }
        victim.setDeltaMovement(way.scale(d > 1.6 ? 0.9 / d * 1.6 : 0.55));
        victim.resetFallDistance();
        victim.needsSync = true;
    }
}
