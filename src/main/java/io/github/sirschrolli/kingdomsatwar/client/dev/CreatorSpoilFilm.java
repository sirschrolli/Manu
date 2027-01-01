package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.item;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.arms.Gestures;
import io.github.sirschrolli.kingdomsatwar.client.dev.HeroArmsFilm.Play;
import io.github.sirschrolli.kingdomsatwar.client.dev.HeroArmsFilm.Script;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import io.github.sirschrolli.kingdomsatwar.creator.CreatorArts;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorShotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.DivineFx;
import io.github.sirschrolli.kingdomsatwar.entity.creator.WorldOrbEntity;
import io.github.sirschrolli.kingdomsatwar.item.creator.HeavenSpearItem;
import io.github.sirschrolli.kingdomsatwar.item.creator.LightBladeItem;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleConsumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;

/** Der Film zur Beute Schrollis (Vorschau 29): seine Rüstung von allen Seiten, der Himmelsspeer, die Lichtklinge, die Weltkugel – und alle sieben Stücke im Licht. */
final class CreatorSpoilFilm {
    private CreatorSpoilFilm() {}

    private static final String[] SUIT = {"creator_cuirass", "creator_kilt", "creator_greaves", "creator_diadem"};
    private static final double Z = 0.4;

    /** Wie HeroArmsFilm.shot, aber mit zwei Bildern je Tick (wie alle Aufnahmen Schrollis). */
    private static void shot(Deque<Step> steps, Play play, String name, int frames, Script script, DoubleConsumer camera) {
        steps.add(Step.once(minecraft -> {
            camera.accept(0);
            view(play);
        }));
        steps.add(Step.waitTicks(16));
        steps.add(Step.record("film_" + name, frames, f -> {
            Minecraft minecraft = Minecraft.getInstance();
            var server = minecraft.getSingleplayerServer();
            server.execute(() -> script.at(server.overworld(), f));
            HeroFilmShowcase.quiet(minecraft);
        }, f -> 2, t -> {
            camera.accept(t);
            view(play);
        }));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, play.set.stage);
            play.cast.clear();
        }));
        steps.add(Step.waitTicks(4));
    }

    private static void view(Play play) {
        RulerShowcase.look(Minecraft.getInstance(), HeroFilmShowcase.at(play.set, play.set.eye), HeroFilmShowcase.at(play.set, play.set.aim));
    }

    private static boolean wanted(String name) {
        return Step.wanted("film_" + name);
    }

    private static void cast(Deque<Step> steps, Play play, double x, float yaw, String weapon) {
        steps.add(Step.server(level -> HeroArmsFilm.hero(level, play, 15, x, Z, yaw, weapon.isEmpty() ? ItemStack.EMPTY : item(weapon), SUIT).setPermanentlyInvulnerable(true)));
    }

    static void spoils(Deque<Step> steps) {
        Play play = new Play();
        HeroArmsFilm.begin(steps, play);
        if (wanted("ruestung_rund")) {
            cast(steps, play, 0.0, 0.0f, "heaven_spear");
            shot(steps, play, "ruestung_rund", 150, (level, f) -> { }, t -> {
                double a = Math.toRadians(20.0 + t * 2.3);
                double r = 3.3 - 0.5 * Math.sin(Math.min(1.0, t / 150.0) * Math.PI);
                play.set.eye = new Vec3(Math.sin(a) * r, 1.75, Z + Math.cos(a) * r);
                play.set.aim = new Vec3(0.0, 1.12, Z);
            });
        }
        if (wanted("ruestung_lauf")) {
            cast(steps, play, -9.0, -90.0f, "light_blade");
            shot(steps, play, "ruestung_lauf", 92, (level, f) -> {
                LivingEntity hero = play.cast.getFirst();
                hero.setSprinting(f > 44);
                hero.setDeltaMovement(f > 44 ? 0.20 : 0.118, hero.getDeltaMovement().y, 0.0);
            }, t -> {
                double x = play.cast.isEmpty() ? -9.0 : play.cast.getFirst().getX() - OX;
                follow = Double.isNaN(follow) || t <= 0 ? x : follow + (x - follow) * 0.12;
                play.set.eye = new Vec3(follow + 2.9 - t * 0.030, 1.5, Z + 3.0);
                play.set.aim = new Vec3(follow + 0.1, 1.05, Z);
            });
        }
        if (wanted("speer_hiebe")) {
            cast(steps, play, 0.0, -90.0f, "heaven_spear");
            steps.add(Step.server(level -> {
                HeroArmsFilm.zombie(level, play, 1, 2.9, Z, 90.0f, 400.0f);
                HeroArmsFilm.zombie(level, play, 3, 3.5, Z - 1.3, 80.0f, 400.0f);
            }));
            shot(steps, play, "speer_hiebe", 104, (level, f) -> blows(level, play, f, new int[] {4, 23, 42, 61, 80}, 2.9), t -> side(play, 1.3, 4.4, t, 104));
        }
        if (wanted("speer_wirbel")) {
            cast(steps, play, 0.0, -90.0f, "heaven_spear");
            steps.add(Step.server(level -> {
                HeroArmsFilm.zombie(level, play, 1, 3.4, Z, 90.0f, 400.0f);
                HeroArmsFilm.zombie(level, play, 3, 2.6, Z - 2.6, 60.0f, 400.0f);
                HeroArmsFilm.zombie(level, play, 5, -3.0, Z - 1.4, -90.0f, 400.0f);
            }));
            shot(steps, play, "speer_wirbel", 74, (level, f) -> {
                LivingEntity hero = play.cast.getFirst();
                if (f == 3) {
                    hero.startUsingItem(InteractionHand.MAIN_HAND);
                }
                if (f >= 12 && f < 60 && f % 7 == 5) {
                    double y = play.set.stage.y;
                    Arrow arrow = new Arrow(level, OX + 8.5, y + 1.9, OZ + Z + (f % 3 - 1) * 1.4, new ItemStack(Items.ARROW), null);
                    arrow.setDeltaMovement(hero.getEyePosition().add(0.4, -0.2, 0.0).subtract(arrow.position()).normalize().scale(1.3).add(0.0, 0.1, 0.0));
                    arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                    level.addFreshEntity(arrow);
                }
                // (die Gegner drängen immer wieder heran)
                for (int i = 1; i < play.cast.size(); i++) {
                    press(hero, play.cast.get(i), 2.4, 0.10);
                }
            }, t -> {
                play.set.eye = HeroArmsFilm.lerp(new Vec3(-0.6, 2.7, 5.2), new Vec3(2.6, 1.9, 4.8), t / 74.0);
                play.set.aim = new Vec3(0.5, 1.25, Z);
            });
        }
        if (wanted("speer_ansturm")) {
            cast(steps, play, -7.0, -90.0f, "heaven_spear");
            steps.add(Step.server(level -> {
                for (int i = 0; i < 5; i++) {
                    HeroArmsFilm.zombie(level, play, i, -2.4 + i * 2.1, Z + (i % 2 == 0 ? 0.5 : -0.6), 90.0f, 28.0f);
                }
            }));
            shot(steps, play, "speer_ansturm", 56, (level, f) -> {
                LivingEntity hero = play.cast.getFirst();
                if (f == 8) {
                    Gestures.show(hero, Gestures.DASH);
                    Vec3 at = hero.position().add(0.0, 1.0, 0.0);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, at.x, at.y, at.z, 16, 0.3, 0.5, 0.3, 0.12);
                }
                if (f >= 8 && f < 8 + HeavenSpearItem.DASH_TICKS) {
                    Vec3 from = hero.position().add(0.0, 0.9, 0.0);
                    hero.setPos(hero.getX() + 1.45, hero.getY(), hero.getZ());
                    hero.setDeltaMovement(0.5, 0.05, 0.0);
                    Vec3 to = hero.position().add(0.0, 0.9, 0.0);
                    DivineFx.line(level, net.minecraft.core.particles.ParticleTypes.END_ROD, from, to, 0.5);
                    for (int i = 1; i < play.cast.size(); i++) {
                        LivingEntity foe = play.cast.get(i);
                        if (foe.isAlive() && foe.getX() < to.x + 0.9) {
                            HeroArmsFilm.hurt(level, foe, hero, HeavenSpearItem.DASH_DAMAGE, 0.55);
                            DivineFx.sparks(level, foe.position().add(0.0, 1.0, 0.0), 16, 0.4, 0.25);
                        }
                    }
                }
            }, t -> {
                play.set.eye = HeroArmsFilm.lerp(new Vec3(-4.6, 1.5, 4.6), new Vec3(3.8, 1.6, 4.9), (t - 6) / 16.0);
                play.set.aim = HeroArmsFilm.lerp(new Vec3(-5.4, 1.1, Z), new Vec3(3.2, 1.0, Z), (t - 6) / 15.0);
            });
        }
        if (wanted("speer_wurf")) {
            cast(steps, play, -6.0, -90.0f, "heaven_spear");
            steps.add(Step.server(level -> {
                HeroArmsFilm.zombie(level, play, 1, 9.0, Z, 90.0f, 28.0f);
                HeroArmsFilm.zombie(level, play, 2, 10.2, Z - 1.5, 90.0f, 28.0f);
                HeroArmsFilm.zombie(level, play, 4, 9.8, Z + 1.6, 90.0f, 28.0f);
            }));
            shot(steps, play, "speer_wurf", 76, (level, f) -> {
                LivingEntity hero = play.cast.getFirst();
                if (f == 8) {
                    Gestures.show(hero, Gestures.HURL);
                }
                if (f == 10) {
                    ItemStack stack = hero.getMainHandItem();
                    ItemStack gone = stack.copy();
                    gone.set(ModDataComponents.HURLED_UNTIL.get(), level.getGameTime() + HeavenSpearItem.AWAY);
                    hero.setItemSlot(EquipmentSlot.MAINHAND, gone);
                    Vec3 at = hero.getEyePosition().add(0.8, -0.1, 0.0);
                    CreatorShotEntity.spear(level, hero, at, new Vec3(1.0, 0.0, 0.0), gone);
                }
            }, t -> {
                play.set.eye = HeroArmsFilm.lerp(new Vec3(-7.9, 1.9, 3.2), new Vec3(-6.4, 2.3, 3.9), t / 60.0);
                play.set.aim = HeroArmsFilm.lerp(new Vec3(-3.6, 1.3, Z), new Vec3(0.4, 1.2, Z), t / 30.0);
            });
        }
        if (wanted("klinge_hiebe")) {
            cast(steps, play, 0.0, -90.0f, "light_blade");
            steps.add(Step.server(level -> {
                HeroArmsFilm.zombie(level, play, 1, 2.3, Z, 90.0f, 400.0f);
                HeroArmsFilm.zombie(level, play, 3, 6.6, Z + 0.5, 90.0f, 16.0f);
                HeroArmsFilm.zombie(level, play, 5, 8.4, Z - 0.8, 90.0f, 16.0f);
            }));
            shot(steps, play, "klinge_hiebe", 92, (level, f) -> {
                blows(level, play, f, new int[] {4, 17, 30, 43, 56, 69}, 2.3);
                if (f == 33 || f == 72) {
                    LivingEntity hero = play.cast.getFirst();
                    CreatorShotEntity.sickle(level, hero, hero.getEyePosition().add(0.9, -0.45, 0.0), new Vec3(1.0, 0.0, 0.0), hero.getMainHandItem(), f == 33 ? 24.0f : -16.0f);
                }
            }, t -> side(play, 1.9, 4.5, t, 92));
        }
        if (wanted("klinge_welt")) {
            cast(steps, play, -5.0, -90.0f, "light_blade");
            steps.add(Step.server(level -> {
                for (int i = 0; i < 6; i++) {
                    HeroArmsFilm.zombie(level, play, i, -1.6 + i * 1.9, Z + (i % 2 == 0 ? 0.45 : -0.5), 90.0f, 44.0f);
                }
            }));
            shot(steps, play, "klinge_welt", 66, (level, f) -> {
                LivingEntity hero = play.cast.getFirst();
                int t = f - 8;
                if (t == 0) {
                    ItemStack raised = hero.getMainHandItem().copy();
                    raised.set(ModDataComponents.SWELLS_SINCE.get(), level.getGameTime());
                    hero.setItemSlot(EquipmentSlot.MAINHAND, raised);
                    Gestures.show(hero, Gestures.WORLD_BLADE);
                }
                if (t > 0 && t < LightBladeItem.WORLD_FALLS && t % 2 == 0) {
                    DivineFx.gather(level, hero.position().add(0.0, 3.0 + t * 0.35, 0.0), 2.4, 4);
                }
                if (t == LightBladeItem.WORLD_FALLS) {
                    hero.setYRot(-90.0f);
                    CreatorArts.worldCut(level, hero, hero.getMainHandItem());
                }
                if (t == LightBladeItem.WORLD_FALLS + 7) {
                    CreatorArts.erupt(level, hero, hero.getMainHandItem());
                }
                if (t == LightBladeItem.WORLD_ENDS) {
                    ItemStack calm = hero.getMainHandItem().copy();
                    calm.remove(ModDataComponents.SWELLS_SINCE.get());
                    hero.setItemSlot(EquipmentSlot.MAINHAND, calm);
                }
            }, t -> {
                play.set.eye = HeroArmsFilm.lerp(new Vec3(-5.6, 2.2, 8.2), new Vec3(1.2, 2.5, 8.9), t / 46.0);
                play.set.aim = HeroArmsFilm.lerp(new Vec3(-3.0, 3.4, Z), new Vec3(1.6, 1.3, Z), (t - 12) / 14.0);
            });
        }
        if (wanted("kugel")) {
            cast(steps, play, -3.0, -90.0f, "heaven_spear");
            steps.add(Step.server(level -> {
                WorldOrbEntity.of(level, play.cast.getFirst());
                HeroArmsFilm.zombie(level, play, 1, 6.5, Z, 90.0f, 30.0f);
                HeroArmsFilm.zombie(level, play, 2, 7.6, Z - 1.6, 90.0f, 30.0f);
            }));
            shot(steps, play, "kugel", 150, (level, f) -> {
                LivingEntity hero = play.cast.getFirst();
                for (int i = 1; i < play.cast.size(); i++) {
                    LivingEntity foe = play.cast.get(i);
                    if (foe.isAlive()) {
                        hero.setLastHurtMob(foe);
                        press(hero, foe, 4.6, 0.05);
                        break;
                    }
                }
            }, t -> {
                play.set.eye = HeroArmsFilm.lerp(new Vec3(-4.9, 2.3, -2.6), new Vec3(-4.6, 2.1, 3.4), (t - 30) / 110.0);
                play.set.aim = HeroArmsFilm.lerp(new Vec3(-2.4, 1.6, Z), new Vec3(0.2, 1.3, Z), t / 60.0);
            });
        }
        if (wanted("kugel_rollt")) {
            cast(steps, play, -9.0, -90.0f, "light_blade");
            steps.add(Step.server(level -> {
                WorldOrbEntity.of(level, play.cast.getFirst());
                for (int i = 0; i < 7; i++) {
                    HeroArmsFilm.zombie(level, play, i, -1.0 + (i % 4) * 2.3, Z + (i * 5 % 7 - 3) * 0.42, 90.0f, 24.0f);
                }
            }));
            shot(steps, play, "kugel_rollt", 96, (level, f) -> {
                if (f == 12) {
                    WorldOrbEntity orb = WorldOrbEntity.of(level, play.cast.getFirst());
                    if (orb != null) {
                        orb.roll(play.cast.getFirst());
                    }
                }
            }, t -> {
                play.set.eye = HeroArmsFilm.lerp(new Vec3(-8.4, 2.2, 5.6), new Vec3(2.0, 2.4, 7.2), (t - 8) / 44.0);
                play.set.aim = HeroArmsFilm.lerp(new Vec3(-7.6, 1.3, Z), new Vec3(3.4, 0.9, Z), (t - 8) / 40.0);
            });
        }
        if (wanted("sieben")) {
            steps.add(Step.server(level -> {
                List<DeferredItem<? extends Item>> all = CreatorBlocks.spoils();
                for (int i = 0; i < all.size(); i++) {
                    Vec3 at = new Vec3(OX + (i - 3) * 1.9, play.set.stage.y, OZ - 0.6 - 0.35 * Math.abs(i - 3));
                    ItemEntity drop = new ItemEntity(level, at.x, at.y + 0.55, at.z, new ItemStack(all.get(i).get()));
                    drop.setNoGravity(true);
                    drop.setDeltaMovement(Vec3.ZERO);
                    drop.setNeverPickUp();
                    level.addFreshEntity(drop);
                    DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.08, 0.0), DivineFx.GOLD, 300, 0.9f).spawn();
                    DivineFx.fx(level, SpellFxEntity.Kind.BEAM, at.add(0.0, 2.3, 0.0), DivineFx.HOLY, 300, 0.12f).end(at.add(0.0, 40.0, 0.0)).spawn();
                }
            }));
            shot(steps, play, "sieben", 150, (level, f) -> { }, t -> {
                double k = Math.clamp(t / 150.0, 0.0, 1.0);
                play.set.eye = new Vec3(-6.0 + 12.0 * k, 1.35, 1.9 - 0.4 * Math.sin(k * Math.PI));
                play.set.aim = new Vec3(-5.7 + 11.4 * k, 0.95, -0.9);
            });
        }
        if (wanted("klinge_ich") || wanted("speer_ich")) {
            own(steps, play);
        }
    }

    private static double follow = Double.NaN;

    private static void side(Play play, double x, double far, double t, int frames) {
        play.set.eye = HeroArmsFilm.lerp(new Vec3(x - 1.9, 1.75, Z + far - 0.3), new Vec3(x + 0.9, 1.6, Z + far), t / frames);
        play.set.aim = new Vec3(x, 1.15, Z);
    }

    /** Hieb auf Hieb: {@code starts} sind die Klicks; gut zwei Ticks später sitzt er. */
    private static void blows(ServerLevel level, Play play, int f, int[] starts, double gap) {
        LivingEntity hero = play.cast.getFirst();
        for (int start : starts) {
            if (f == start) {
                HeroArmsFilm.swing(hero);
            }
            if (f == start + 3) {
                for (int i = 1; i < play.cast.size(); i++) {
                    LivingEntity foe = play.cast.get(i);
                    if (foe.isAlive() && foe.distanceToSqr(hero) < 16.0) {
                        HeroArmsFilm.hurt(level, foe, hero, 4.0f, 0.18);
                        DivineFx.sparks(level, foe.position().add(0.0, 1.2, 0.0), 8, 0.2, 0.18);
                    }
                }
            }
        }
        if (play.cast.size() > 1) {
            press(hero, play.cast.get(1), gap, 0.08);
        }
    }

    /** Geht auf ihn zu, bis er {@code gap} Blöcke vor ihm steht. */
    private static void press(LivingEntity hero, LivingEntity foe, double gap, double speed) {
        Vec3 way = hero.position().subtract(foe.position()).multiply(1.0, 0.0, 1.0);
        if (foe.isAlive() && foe.hurtTime == 0 && way.length() > gap) {
            foe.setDeltaMovement(way.normalize().scale(speed).add(0.0, foe.getDeltaMovement().y, 0.0));
        }
    }

    /** Aus der eigenen Sicht: Speer und Klinge ruhend, im Hieb, im Wirbel, die Weltenklinge. */
    private static void own(Deque<Step> steps, Play play) {
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.options.fov().set(70);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            HeroMoves.devClock = 100.0f;
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(260));
        for (String weapon : new String[] {"heaven_spear", "light_blade"}) {
            String name = weapon.equals("heaven_spear") ? "speer_ich" : "klinge_ich";
            if (!wanted(name)) {
                continue;
            }
            steps.add(Step.server(level -> {
                level.players().getFirst().setItemSlot(EquipmentSlot.MAINHAND, item(weapon));
                level.players().getFirst().setItemSlot(EquipmentSlot.CHEST, item("creator_cuirass"));
                for (int i = 0; i < 4; i++) {
                    HeroArmsFilm.zombie(level, play, i, 3.4 + i * 2.2, Z + (i % 2 == 0 ? 0.3 : -0.7), 90.0f, 900.0f);
                }
            }));
            steps.add(RulerShowcase.at(play.set.stage, 0.0, 1.62, Z, 4.0, 1.35, Z));
            steps.add(Step.waitTicks(24));
            steps.add(Step.record("film_" + name, 130, f -> {
                Minecraft minecraft = Minecraft.getInstance();
                HeroFilmShowcase.quiet(minecraft);
                boolean blade = name.equals("klinge_ich");
                if (f == 10 || f == 28 || f == 46) {
                    HeroArmsFilm.swing(minecraft.player);
                }
                if (blade) {
                    if (f == 68) {
                        CreatorArts.sickle(minecraft.player, minecraft.player.getMainHandItem(), true);
                    }
                    if (f == 92) {
                        CreatorArts.raiseWorldBlade(minecraft.player, minecraft.player.getMainHandItem());
                    }
                    if (f == 92 + LightBladeItem.WORLD_ENDS) {
                        minecraft.player.getMainHandItem().remove(ModDataComponents.SWELLS_SINCE.get());
                    }
                } else {
                    minecraft.options.keyUse.setDown(f >= 66 && f < 100);
                }
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    ServerLevel level = server.overworld();
                    var player = level.players().getFirst();
                    if (blade && f == 68) {
                        CreatorArts.sickle(player, player.getMainHandItem(), false);
                    }
                    if (blade && f == 92 + LightBladeItem.WORLD_FALLS) {
                        CreatorArts.worldCut(level, player, player.getMainHandItem());
                    }
                    if (blade && f == 92 + LightBladeItem.WORLD_FALLS + 7) {
                        CreatorArts.erupt(level, player, player.getMainHandItem());
                    }
                    if (f == 13 || f == 31 || f == 49) {
                        HeroArmsFilm.hurt(level, play.cast.getFirst(), player, 4.0f, 0.1);
                    }
                });
            }, f -> 2, t -> HeroMoves.devClock = 101.0f + (float) t));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, play.set.stage);
                play.cast.clear();
            }));
            steps.add(Step.waitTicks(10));
        }
        steps.add(Step.once(minecraft -> HeroMoves.devClock = Float.NaN));
    }
}
