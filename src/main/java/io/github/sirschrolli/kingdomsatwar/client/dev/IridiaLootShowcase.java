package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import com.mojang.authlib.GameProfile;
import io.github.sirschrolli.kingdomsatwar.client.dev.HeroArmsFilm.Play;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.iridia.IridiaWings;
import io.github.sirschrolli.kingdomsatwar.iridia.LittleIridia;
import io.github.sirschrolli.kingdomsatwar.iridia.LittleIridiaEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import java.util.Deque;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Iridias Beute für Bilder und Filme: die Flügel und die Klinge am Helden, die kleine Raupe in allen Gestalten und Farben. */
final class IridiaLootShowcase {
    private IridiaLootShowcase() {}

    /** Ein Held, der gleitet: Er folgt derselben Rechnung wie ein Spieler im Gleitflug. */
    static final class Glider extends Mannequin {
        Vec3 speed = Vec3.ZERO;

        Glider(Level level) {
            super(EntityTypes.MANNEQUIN, level);
        }

        void glide(Vec3 first) {
            this.speed = first;
            this.setSharedFlag(7, true);
        }

        void step(float pitch) {
            this.setXRot(pitch);
            Vec3 look = this.getLookAngle();
            double flat = Math.sqrt(look.x * look.x + look.z * look.z);
            double fast = this.speed.horizontalDistance();
            double lift = Mth.square(Mth.cos(pitch * Mth.DEG_TO_RAD));
            Vec3 v = this.speed.add(0.0, 0.08 * (-1.0 + lift * 0.75), 0.0);
            if (v.y < 0.0) {
                double turn = v.y * -0.1 * lift;
                v = v.add(look.x * turn / flat, turn, look.z * turn / flat);
            }
            v = v.add((look.x / flat * fast - v.x) * 0.1, 0.0, (look.z / flat * fast - v.z) * 0.1);
            this.speed = v.multiply(0.99, 0.98, 0.99);
            this.setPos(this.position().add(this.speed));
            this.needsSync = true;
        }

        @Override
        public void tick() {
            // (nur step() bewegt ihn)
        }
    }

    private static void eye(Play play, double ex, double ey, double ez, double tx, double ty, double tz) {
        play.set.eye = new Vec3(ex, ey, ez);
        play.set.aim = new Vec3(tx, ty, tz);
    }

    private static void still(Deque<Step> steps, Play play, String name, int wait, java.util.function.Consumer<ServerLevel> scene, double ex, double ey, double ez, double tx, double ty, double tz) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(Step.server(scene));
        steps.add(Step.once(minecraft -> {
            eye(play, ex, ey, ez, tx, ty, tz);
            RulerShowcase.look(minecraft, HeroFilmShowcase.at(play.set, play.set.eye), HeroFilmShowcase.at(play.set, play.set.aim));
        }));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.server(any -> any.getServer().tickRateManager().setFrozen(true)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.once(HeroFilmShowcase::quiet));
        steps.add(Step.screenshot(name));
        steps.add(Step.thaw());
        steps.add(Step.server(level -> {
            clear(level, play);
            play.cast.clear();
        }));
        steps.add(Step.waitTicks(3));
    }

    private static void clear(ServerLevel level, Play play) {
        RulerShowcase.clear(level, play.set.stage);
        play.cast.forEach(net.minecraft.world.entity.Entity::discard);
    }

    private static LivingEntity hero(ServerLevel level, Play play, double x, double z, float yaw) {
        Mannequin man = HeroArmsFilm.hero(level, play, 15, x, z, yaw, new ItemStack(Iridia.BLADE.get()), "", "steel_leggings", "steel_boots");
        man.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Iridia.WINGS.get()));
        man.setPermanentlyInvulnerable(true);
        return man;
    }

    /** Wie viel sie gefressen hat und wovon. */
    private static LittleIridia data(int stage, int kind, int bites, long since) {
        LittleIridia data = LittleIridia.NEW.at(LittleIridia.CATERPILLAR, 0L);
        for (int i = 0; i < bites; i++) {
            data = data.fed(kind == 0 ? new int[] {1, 2, 3, 5, 6}[i % 5] : kind);
        }
        return data.at(stage, since);
    }

    private static LittleIridiaEntity little(ServerLevel level, Play play, LittleIridia data, double x, double y, double z, float yaw, boolean sits, LivingEntity owner) {
        LittleIridiaEntity little = Iridia.LITTLE_IRIDIA.get().create(level, EntitySpawnReason.COMMAND);
        little.become(data);
        if (owner != null) {
            little.setOwner(owner);
            little.setTame(true, false);
        }
        little.snapTo(OX + x, play.set.stage.y + y, OZ + z, yaw, 0.0f);
        little.setYBodyRot(yaw);
        little.setYHeadRot(yaw);
        little.setOrderedToSit(sits);
        little.setInSittingPose(sits);
        level.addFreshEntity(little);
        play.cast.add(little);
        return little;
    }

    /** {@code iridia_beute}: alle Bilder der Beute. */
    static void stills(Deque<Step> steps) {
        Play play = new Play();
        HeroArmsFilm.begin(steps, play);
        still(steps, play, "50_vorn", 20, level -> hero(level, play, 0.0, 2.0, 8.0f), 0.5, 1.7, 5.9, 0.0, 1.15, 2.0);
        still(steps, play, "51_ruecken", 20, level -> hero(level, play, 0.0, 2.0, 180.0f), 0.9, 1.9, 5.9, 0.0, 1.1, 2.0);
        still(steps, play, "52_seite", 20, level -> hero(level, play, 0.0, 2.0, -90.0f), -0.3, 1.5, 5.8, -0.1, 1.05, 2.0);
        still(steps, play, "53_klinge", 20, level -> hero(level, play, 0.0, 2.0, -70.0f), 0.4, 1.35, 4.3, 0.35, 1.15, 2.2);
        still(steps, play, "54_raupen", 24, level -> {
            for (int i = 0; i < 4; i++) {
                little(level, play, data(LittleIridia.CATERPILLAR, 3, i * 7 + 1, 0L), -2.3 + i * 1.15 + i * i * 0.06, 0.0, 2.4, 40.0f, true, null);
            }
            little(level, play, data(LittleIridia.CHRYSALIS, 3, 24, level.getGameTime()), 2.4, 0.0, 2.2, 10.0f, true, null);
        }, 0.2, 1.7, 5.9, 0.1, 0.35, 2.4);
        still(steps, play, "55_falter_farben", 130, level -> {
            for (int i = 0; i < 7; i++) {
                double a = (i - 3) * 0.95;
                little(level, play, data(LittleIridia.BUTTERFLY, i, 24, 0L), a, 0.02, 2.6 - 0.05 * a * a, (float) (-a * 9.0), true, null);
            }
        }, 0.0, 2.5, 6.2, 0.0, 0.35, 2.4);
        still(steps, play, "56_kopf", 150, level -> {
            LivingEntity hero = hero(level, play, 0.0, 2.0, 12.0f);
            little(level, play, data(LittleIridia.BUTTERFLY, 0, 24, 0L), 0.3, 2.4, 2.0, 0.0f, false, hero);
        }, 0.7, 2.1, 4.9, 0.0, 1.55, 2.0);
        // ---- mit eigenen Augen: die Klinge in der Hand, alles im Gürtel
        if (Step.wanted("57_hand")) {
            steps.add(Step.command("gamemode survival"));
            steps.add(Step.server(level -> {
                ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
                player.getInventory().clearContent();
                ItemStack[] belt = {new ItemStack(Iridia.BLADE.get()), new ItemStack(Iridia.WINGS.get()), new ItemStack(Iridia.SCALE.get(), 5), new ItemStack(Iridia.LITTLE.get()),
                        data(LittleIridia.CATERPILLAR, 3, 9, 0L).dress(new ItemStack(Iridia.LITTLE.get())), data(LittleIridia.CHRYSALIS, 3, 24, 0L).dress(new ItemStack(Iridia.LITTLE.get())),
                        data(LittleIridia.BUTTERFLY, 0, 24, 0L).dress(new ItemStack(Iridia.LITTLE.get())), data(LittleIridia.BUTTERFLY, 1, 24, 0L).dress(new ItemStack(Iridia.LITTLE.get())),
                        data(LittleIridia.BUTTERFLY, 6, 24, 0L).dress(new ItemStack(Iridia.LITTLE.get()))};
                for (int i = 0; i < belt.length; i++) {
                    player.getInventory().setItem(i, belt[i]);
                }
                player.teleportTo(level, OX, play.set.stage.y, OZ + 6.0, java.util.Set.of(), 180.0f, 6.0f, true);
            }));
            steps.add(Step.once(minecraft -> {
                ShowcaseRunner.hideHand = false;
                minecraft.player.getInventory().setSelectedSlot(0);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.waitTicks(40));
            steps.add(Step.screenshot("57_hand"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot("58_hand_hinten"));
            steps.add(Step.once(minecraft -> {
                minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                ShowcaseRunner.hideHand = true;
            }));
            steps.add(Step.hud(false));
            steps.add(Step.command("clear @s"));
            steps.add(Step.command("gamemode spectator"));
            steps.add(Step.waitTicks(10));
        }
    }

    /** {@code iridia_beute_film}: die Klinge im Kampf, ein Flug, ein ganzes Raupenleben. */
    static void films(Deque<Step> steps) {
        Play play = new Play();
        HeroArmsFilm.begin(steps, play);
        if (Step.wanted("film_klinge")) {
            steps.add(Step.server(level -> {
                hero(level, play, -3.0, 2.0, -90.0f);
                double[][] spots = {{3.2, 1.0}, {4.6, 3.4}, {5.4, 0.2}, {6.4, 2.2}, {2.6, 3.0}};
                for (int i = 0; i < spots.length; i++) {
                    HeroArmsFilm.zombie(level, play, i * 2 + 1, spots[i][0], spots[i][1], 90.0f, 21.0f);
                }
            }));
            HeroArmsFilm.shot(steps, play, "klinge", 150, (level, f) -> {
                LivingEntity hero = play.cast.getFirst();
                if (f == 18) {
                    HeroArmsFilm.swing(hero);
                    Iridia.BLADE.get().swarm(level, hero, hero.getMainHandItem());
                }
                if (f > 4 && f < 130) {
                    for (LivingEntity foe : play.cast.subList(1, play.cast.size())) {                // sie kommen näher
                        if (foe.isAlive() && foe.hurtTime == 0 && foe.distanceToSqr(hero) > 5.0) {
                            Vec3 to = hero.position().subtract(foe.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.045);
                            foe.setDeltaMovement(to.x, foe.getDeltaMovement().y, to.z);
                            foe.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(to.x, 0.0, to.z));
                        }
                    }
                }
            }, t -> {
                double k = Math.clamp((t - 10.0) / 120.0, 0.0, 1.0);
                k = k * k * (3.0 - 2.0 * k);
                eye(play, -5.4 + 5.2 * k, 2.3 - 0.3 * k, 4.4 + 2.6 * k, 0.6 + 1.8 * k, 1.15, 1.9);
            });
        }
        if (Step.wanted("film_fluegel")) {
            steps.add(Step.server(level -> {
                Glider man = new Glider(level);
                man.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(new UUID(0L, 15), "Held15")));
                man.snapTo(OX - 30.0, play.set.stage.y + 11.0, OZ + 2.0, -90.0f, 0.0f);
                man.setYBodyRot(-90.0f);
                man.setYHeadRot(-90.0f);
                man.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Iridia.WINGS.get()));
                man.setItemSlot(EquipmentSlot.LEGS, HeroMovesShowcase.item("steel_leggings"));
                man.setItemSlot(EquipmentSlot.FEET, HeroMovesShowcase.item("steel_boots"));
                level.addFreshEntity(man);
                man.glide(new Vec3(0.62, -0.1, 0.0));
                play.cast.add(man);
            }));
            double[] at = {-30.0, 11.0};
            HeroArmsFilm.shot(steps, play, "fluegel", 130, (level, f) -> {
                Glider man = (Glider) play.cast.getFirst();
                if (f == 26 || f == 66) {
                    man.speed = IridiaWings.beat(man.speed, man.getLookAngle());
                    level.sendParticles(io.github.sirschrolli.kingdomsatwar.registry.ModParticles.FAE_SPARK.get(), man.getX(), man.getY(0.5), man.getZ(), 30, 1.1, 0.3, 1.1, 0.06);
                }
                man.step(3.0f);
            }, t -> {
                if (play.cast.isEmpty()) {
                    return;
                }
                LivingEntity man = play.cast.getFirst();
                at[0] += (man.getX() - OX - at[0]) * 0.35;
                at[1] += (man.getY() - play.set.stage.y - at[1]) * 0.22;
                double k = Math.clamp(t / 130.0, 0.0, 1.0);
                eye(play, at[0] - 4.6 + 6.0 * k, at[1] + 1.9 - 1.6 * k, 2.0 + 3.6 + 1.4 * Math.sin(k * 3.0), at[0] + 0.3, at[1] + 0.7, 2.0);
            });
        }
        if (Step.wanted("film_raupe")) {
            steps.add(Step.server(level -> {
                LivingEntity hero = hero(level, play, 0.0, 2.0, 0.0f);
                hero.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CORNFLOWER));
                little(level, play, data(LittleIridia.CATERPILLAR, 3, 12, 0L), 7.0, 0.0, 3.6, 90.0f, false, hero);
            }));
            HeroArmsFilm.shot(steps, play, "raupe", 330, (level, f) -> {
                LivingEntity hero = play.cast.getFirst();
                LittleIridiaEntity little = (LittleIridiaEntity) play.cast.get(1);
                if (f == 70) {
                    little.getNavigation().stop();
                    little.setOrderedToSit(true);
                }
                if (f == 84 || f == 104 || f == 124) {
                    HeroArmsFilm.swing(hero);
                    little.digestAll();
                    little.rest();
                    little.feed(level, null, new ItemStack(Items.CORNFLOWER, 4), 3);
                }
                if (f == 146) {
                    little.become(data(LittleIridia.CATERPILLAR, 3, 23, 0L));
                    little.digestAll();
                    little.rest();
                    little.feed(level, null, new ItemStack(Items.CORNFLOWER, 4), 3);
                }
                if (f == 190) {
                    little.become(little.data().at(LittleIridia.CHRYSALIS, level.getGameTime() - LittleIridiaEntity.SLEEPS - 1L));
                }
            }, t -> {
                double k = Math.clamp((t - 190.0) / 60.0, 0.0, 1.0);
                k = k * k * (3.0 - 2.0 * k);
                double in = Math.clamp(t / 70.0, 0.0, 1.0);
                in = in * in * (3.0 - 2.0 * in);
                eye(play, 2.6 - 0.9 * in - 0.4 * k, 1.7 - 0.3 * in + 0.6 * k, 7.2 - 1.6 * in + 0.2 * k, 3.0 - 2.2 * in - 0.6 * k, 0.55 + 0.9 * k, 2.6 - 0.3 * k);
            });
        }
    }
}
