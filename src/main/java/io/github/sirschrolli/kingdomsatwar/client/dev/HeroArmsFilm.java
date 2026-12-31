package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.item;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import com.mojang.authlib.GameProfile;
import io.github.sirschrolli.kingdomsatwar.arms.BattleStaffItem;
import io.github.sirschrolli.kingdomsatwar.arms.BlunderbussItem;
import io.github.sirschrolli.kingdomsatwar.arms.DartEntity;
import io.github.sirschrolli.kingdomsatwar.arms.DartItem;
import io.github.sirschrolli.kingdomsatwar.arms.DragonArrowEntity;
import io.github.sirschrolli.kingdomsatwar.arms.Dragonbone;
import io.github.sirschrolli.kingdomsatwar.arms.Gestures;
import io.github.sirschrolli.kingdomsatwar.client.dev.HeroFilmShowcase.Set;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Revenant;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Der Film zu den neuen Waffen (2.0): Rapier, Kampfstab, Blasrohr, Donnerbüchse und Drachenknochen, gespielt von Figuren, die der Server wirklich führt. */
final class HeroArmsFilm {
    private HeroArmsFilm() {}

    /** Was der Server in jedem Bild tut. */
    private interface Script {
        void at(ServerLevel level, int frame);
    }

    /** Die Spieler dieser Szene (auf dem Server). */
    private static final class Play {
        final Set set = new Set();
        final List<LivingEntity> cast = new ArrayList<>();
    }

    private static void begin(Deque<Step> steps, Play play) {
        HeroFilmShowcase.open(steps, play.set);
        steps.add(Step.once(minecraft -> HeroMoves.devClock = Float.NaN));
        // (freie Sicht: vorn am Weg nur kurzer Rasen)
        steps.add(Step.server(level -> {
            int y = (int) Math.floor(play.set.stage.y);
            for (int x = -16; x <= 16; x++) {
                for (int z = 1; z <= 9; z++) {
                    BlockPos pos = new BlockPos(OX + x, y, OZ + z);
                    if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                        HeroFilmShowcase.set(level, pos, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }));
    }

    /** Die Mitte zwischen zweien (nach Osten), sanft verfolgt: Die Kamera verliert keinen von beiden. */
    private static final class Follow {
        private double x = Double.NaN;

        double between(Play play, int a, int b, double fallback) {
            double to = play.cast.size() > Math.max(a, b) ? (play.cast.get(a).getX() + play.cast.get(b).getX()) * 0.5 - OX : fallback;
            this.x = Double.isNaN(this.x) ? to : this.x + (to - this.x) * 0.042;
            return this.x;
        }
    }

    private static Mannequin hero(ServerLevel level, Play play, int skin, double x, double z, float yaw, ItemStack weapon, String... armor) {
        Mannequin man = Mannequin.create(EntityTypes.MANNEQUIN, level);
        man.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(new UUID(0L, skin), "Held" + skin)));
        man.snapTo(OX + x, play.set.stage.y, OZ + z, yaw, 0.0f);
        man.setYBodyRot(yaw);
        man.setYHeadRot(yaw);
        EquipmentSlot[] slots = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};
        for (int i = 0; i < armor.length; i++) {
            if (!armor[i].isEmpty()) {
                man.setItemSlot(slots[i], item(armor[i]));
            }
        }
        man.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        level.addFreshEntity(man);
        play.cast.add(man);
        return man;
    }

    private static Mob zombie(ServerLevel level, Play play, int look, double x, double z, float yaw, float life) {
        Revenant zombie = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
        zombie.setLook(Revenant.Look.values()[look % Revenant.Look.values().length]);
        zombie.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        RulerShowcase.place(level, zombie, new Vec3(OX + x, play.set.stage.y, OZ + z), yaw, false);
        zombie.removeFreeWill();
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(life);
        zombie.setHealth(life);
        play.cast.add(zombie);
        return zombie;
    }

    private static void swing(LivingEntity who) {
        who.swing(InteractionHand.MAIN_HAND, who.getMainHandItem().getOrDefault(DataComponents.ATTACK_ANIMATION, SwingAnimation.DEFAULT), true);
    }

    /** Ein Hieb, der sitzt. */
    private static void hurt(ServerLevel level, LivingEntity victim, LivingEntity by, float damage, double push) {
        victim.setInvulnerableTime(0);
        victim.damageCooldownTime = 0;
        victim.hurtServer(level, level.damageSources().mobAttack(by), damage);
        Vec3 away = victim.position().subtract(by.position()).multiply(1.0, 0.0, 1.0).normalize();
        victim.setDeltaMovement(away.x * push, push > 0.3 ? 0.16 : victim.getDeltaMovement().y, away.z * push);
        victim.needsSync = true;
    }

    private static void sparks(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 18, 0.15, 0.2, 0.15, 0.4);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.1, 0.15, 0.1, 0.28);
    }

    /** {@code before} Ticks Vorlauf, dann {@code frames} Bilder; die Kamera folgt {@code set.eye} und {@code set.aim}. */
    private static void shot(Deque<Step> steps, Play play, String name, int frames, Script script, java.util.function.DoubleConsumer camera) {
        steps.add(Step.once(minecraft -> {
            camera.accept(0);
            RulerShowcase.look(minecraft, HeroFilmShowcase.at(play.set, play.set.eye), HeroFilmShowcase.at(play.set, play.set.aim));
        }));
        steps.add(Step.waitTicks(16));
        // (seit 31.12.: 60 echte Bilder je Sekunde, drei je Tick)
        steps.add(Step.record("film_" + name, frames, f -> {
            Minecraft minecraft = Minecraft.getInstance();
            var server = minecraft.getSingleplayerServer();
            server.execute(() -> script.at(server.overworld(), f));
            HeroFilmShowcase.quiet(minecraft);
        }, f -> 3, t -> {
            camera.accept(t);
            RulerShowcase.look(Minecraft.getInstance(), HeroFilmShowcase.at(play.set, play.set.eye), HeroFilmShowcase.at(play.set, play.set.aim));
        }));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, play.set.stage);
            play.cast.clear();
        }));
        steps.add(Step.waitTicks(4));
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        double t = Math.clamp(k, 0.0, 1.0);
        return a.lerp(b, t * t * (3.0 - 2.0 * t));
    }

    // =====================================================================================
    // Rapier
    // =====================================================================================

    /** Zwei Paraden, zwei Gegenstöße: Dem Hauptmann fliegen erst die Schultern, dann der Helm davon, am Ende fällt er. */
    static void rapier(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        steps.add(Step.server(level -> {
            hero(level, play, 15, 0.0, 0.4, -90.0f, item("steel_rapier"), "steel_chestplate", "steel_leggings", "steel_boots").setPermanentlyInvulnerable(true);
            RealmWarriorEntity foe = RealmTroopShowcase.troop(level, play.set.stage, WarriorRole.KNIGHT, Realm.DORNFELS, 2.1, 0.4, 90.0f, false);
            foe.removeFreeWill();
            play.cast.add(foe);
        }));
        Follow follow = new Follow();
        shot(steps, play, "rapier", 118, (level, f) -> {
            Mannequin hero = (Mannequin) play.cast.get(0);
            RealmWarriorEntity foe = (RealmWarriorEntity) play.cast.get(1);
            foe.setYRot(90.0f);
            foe.setYBodyRot(90.0f);
            foe.setYHeadRot(90.0f);
            // (sie halten Abstand: Sonst schiebt sich einer in den anderen, und man sieht die Klingen nicht)
            double gap = foe.getX() - hero.getX();
            if (gap < 2.0 && f < 100) {
                foe.setDeltaMovement(Math.max(foe.getDeltaMovement().x, (2.0 - gap) * 0.4), foe.getDeltaMovement().y, 0.0);
                foe.needsSync = true;
            }
            int[] starts = {6, 52};
            for (int i = 0; i < starts.length; i++) {
                int start = starts[i];
                if (f == start && foe.fighter() != null) {
                    foe.setTarget(hero);
                    foe.fighter().start(level, "stich");
                }
                int hit = start + HIT;
                if (f == hit - 2) {
                    Gestures.show(hero, Gestures.PARRY);
                    level.playSound(null, hero.getX(), hero.getY(), hero.getZ(), ModSounds.RAPIER_RAISE.get(), SoundSource.PLAYERS, 0.7f, 1.0f);
                }
                if (f == hit) {
                    sparks(level, hero.getEyePosition().add(0.9, -0.35, 0.0));
                    foe.setDeltaMovement(0.16, 0.0, 0.0);
                }
                if (f == hit + 1) {
                    foe.setTarget(null);                                                // (sonst sucht er sich selbst den nächsten Hieb aus)
                }
                if (f == hit + 10) {
                    swing(hero);
                }
                if (f == hit + 12) {
                    float share = i == 0 ? 0.62f : 0.36f;
                    hurt(level, foe, hero, 1.0f, 0.12);
                    foe.setHealth(foe.getMaxHealth() * share);
                    Vec3 c = foe.getBoundingBox().getCenter();
                    level.sendParticles(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, 20, 0.25, 0.35, 0.25, 0.3);
                }
            }
            if (f == 98) {
                swing(hero);
            }
            if (f == 100) {
                hurt(level, foe, hero, 9999.0f, 0.3);
            }
        }, f -> {
            double x = follow.between(play, 0, 1, 1.05);
            play.set.eye = new Vec3(x, 0.0, 0.0).add(lerp(new Vec3(-1.5, 1.7, 3.9), new Vec3(0.9, 1.55, 3.5), f / 110.0));
            play.set.aim = new Vec3(x, 1.12, 0.4);
        });
    }

    /** Wann der Stich des Ritters trifft (Ticks nach seinem Beginn). */
    private static final int HIT = Math.round(io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes.of(
            io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopStyle.of(WarriorRole.KNIGHT).kind()).get("stich").at("hit")[0]);

    // =====================================================================================
    // Kampfstab
    // =====================================================================================

    /** Der Stab wirbelt: Pfeile prallen ab, dann fegt er durch drei Untote. */
    static void staff(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        steps.add(Step.server(level -> hero(level, play, 9, 0.0, 0.4, -90.0f, item("battle_staff"), "", "minecraft:leather_leggings", "minecraft:leather_boots")));
        shot(steps, play, "stab", 122, (level, f) -> {
            Mannequin hero = (Mannequin) play.cast.get(0);
            if (f == 4) {
                hero.startUsingItem(InteractionHand.MAIN_HAND);
            }
            double y = play.set.stage.y;
            for (int i = 0; i < 6; i++) {
                if (f == 9 + i * 7) {
                    Arrow arrow = new Arrow(level, OX + 9.0, y + 1.9, OZ + 0.4 + (i % 3 - 1) * 1.5, new ItemStack(net.minecraft.world.item.Items.ARROW), null);
                    Vec3 to = hero.getEyePosition().add(0.6, -0.3 + 0.12 * (i % 2), 0.0).subtract(arrow.position()).normalize().scale(1.35);
                    arrow.setDeltaMovement(to.add(0.0, 0.10, 0.0));
                    arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                    level.addFreshEntity(arrow);
                }
            }
            if (f == 58) {
                hero.stopUsingItem();
                zombie(level, play, 1, 5.4, 0.3, 90.0f, 40.0f);
                zombie(level, play, 3, 5.9, -1.4, 80.0f, 40.0f);
                zombie(level, play, 5, 6.1, 2.0, 100.0f, 40.0f);
            }
            boolean struck = f >= 88;
            for (int i = 1; i < play.cast.size() && !struck; i++) {
                LivingEntity foe = play.cast.get(i);
                Vec3 way = hero.position().subtract(foe.position()).multiply(1.0, 0.0, 1.0);
                foe.setDeltaMovement(way.length() > 1.9 ? way.normalize().scale(0.13).add(0.0, foe.getDeltaMovement().y, 0.0) : Vec3.ZERO);
            }
            for (int hit : new int[] {84, 100}) {
                if (f == hit) {
                    swing(hero);
                }
                if (f == hit + 3 && play.cast.size() > 3) {
                    hurt(level, play.cast.get(1), hero, hit == 84 ? 8.0f : 60.0f, 0.45);
                    BattleStaffItem.sweep(level, play.cast.get(1), hero);
                    for (int i = 2; i < 4; i++) {
                        hurt(level, play.cast.get(i), hero, hit == 84 ? 8.0f : 60.0f, 0.55);
                    }
                }
            }
        }, f -> {
            play.set.eye = lerp(new Vec3(2.1, 1.6, 3.4), new Vec3(1.5, 1.75, 4.5), (f - 50) / 40.0);
            play.set.aim = lerp(new Vec3(0.75, 1.2, 0.4), new Vec3(1.35, 1.05, 0.4), (f - 50) / 40.0);
        });
    }

    // =====================================================================================
    // Blasrohr
    // =====================================================================================

    /** Eine Wache schläft ein, und er schleicht an ihr vorbei. */
    static void blowgun(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        steps.add(Step.server(level -> {
            // (vor ihm ein Ballen, über den er zielt, hinter ihm ein Stapel)
            for (int[] p : new int[][] {{-3, 0, 0}, {-3, -1, 0}, {-3, -1, 1}, {-4, -2, 0}, {-5, -2, 0}, {-5, -2, 1}}) {
                HeroFilmShowcase.set(level, BlockPos.containing(OX + p[0], play.set.stage.y + p[2], OZ + p[1]), Blocks.HAY_BLOCK.defaultBlockState());
            }
            hero(level, play, 1, -4.2, 0.4, -90.0f, item("blowgun"), "minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots")
                    .setPose(net.minecraft.world.entity.Pose.CROUCHING);
            RealmWarriorEntity guard = RealmTroopShowcase.troop(level, play.set.stage, WarriorRole.HALBERDIER, Realm.SILBERAU, 4.6, 0.4, 40.0f, false);
            guard.removeFreeWill();
            play.cast.add(guard);
        }));
        shot(steps, play, "blasrohr", 150, (level, f) -> {
            Mannequin hero = (Mannequin) play.cast.get(0);
            if (f == 8) {
                hero.startUsingItem(InteractionHand.MAIN_HAND);
            }
            if (f == 34) {
                hero.stopUsingItem();
                Gestures.show(hero, Gestures.BLOW);
                level.playSound(null, hero.getX(), hero.getY(), hero.getZ(), ModSounds.BLOWGUN_BLOW.get(), SoundSource.PLAYERS, 0.7f, 1.0f);
                DartEntity dart = new DartEntity(level, hero, item("sleep_dart"), hero.getMainHandItem(), DartItem.Kind.SLEEP);
                dart.setPos(hero.getX() + 1.3, hero.getEyeY() + 0.02, hero.getZ());
                Vec3 to = play.cast.get(1).getEyePosition().subtract(0.0, 0.35, 0.0).subtract(dart.position()).normalize().scale(1.1);
                dart.setDeltaMovement(to.add(0.0, 0.11, 0.0));
                level.addFreshEntity(dart);
            }
            if (f == 74) {
                hero.setItemSlot(EquipmentSlot.MAINHAND, item("blowgun"));
            }
            if (f > 74) {
                // geduckt vorbei, dicht hinter der Wache
                double x = Math.min(9.0, -4.2 + (f - 74) * 0.17);
                double z = 0.4 - 1.5 * Math.sin(Math.PI * Math.clamp((x + 1.0) / 9.5, 0.0, 1.0));
                Vec3 to = new Vec3(OX + x, play.set.stage.y, OZ + z);
                Vec3 way = to.subtract(hero.position());
                float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
                hero.setPos(to);
                hero.setYRot(yaw);
                hero.setYBodyRot(yaw);
                hero.setYHeadRot(yaw + 12.0f);
            }
        }, f -> {
            Vec3 eye = lerp(new Vec3(-1.6, 1.35, 3.1), new Vec3(-2.2, 1.45, 3.6), f / 34.0);
            Vec3 aim = new Vec3(-3.4, 1.0, 0.4);
            play.set.eye = f < 36 ? eye : lerp(eye, new Vec3(5.4, 1.6, 4.6), (f - 36) / 22.0);
            play.set.aim = f < 36 ? aim : lerp(aim, new Vec3(4.3, 1.15, 0.2), (f - 36) / 16.0);
        });
    }

    // =====================================================================================
    // Donnerbüchse
    // =====================================================================================

    /** Laden, warten, bis sie nahe genug sind – und der Schuss. */
    static void blunderbuss(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        steps.add(Step.server(level -> {
            hero(level, play, 4, 0.0, 0.4, -90.0f, item("blunderbuss"), "minecraft:chainmail_chestplate", "steel_leggings", "steel_boots");
            zombie(level, play, 0, 9.6, 0.3, 90.0f, 30.0f);
            zombie(level, play, 2, 10.4, 1.6, 95.0f, 30.0f);
            zombie(level, play, 4, 10.8, -1.0, 85.0f, 30.0f);
        }));
        shot(steps, play, "buechse", 118, (level, f) -> {
            Mannequin hero = (Mannequin) play.cast.get(0);
            if (f == 3) {
                hero.startUsingItem(InteractionHand.MAIN_HAND);
            }
            if (f == 3 + BlunderbussItem.LOAD + 1) {
                hero.stopUsingItem();
                hero.setItemSlot(EquipmentSlot.MAINHAND, HeroArmsShowcase.loaded());
            }
            boolean shot = f >= 76;
            for (int i = 1; i < play.cast.size() && !shot; i++) {
                LivingEntity foe = play.cast.get(i);
                Vec3 way = hero.position().subtract(foe.position()).multiply(1.0, 0.0, 1.0);
                foe.setDeltaMovement(way.normalize().scale(0.105).add(0.0, foe.getDeltaMovement().y, 0.0));
            }
            if (f == 76) {
                BlunderbussItem.shoot(level, hero);
                Gestures.show(hero, Gestures.RECOIL);
                hero.setItemSlot(EquipmentSlot.MAINHAND, item("blunderbuss"));
                hero.setDeltaMovement(-0.34, 0.08, 0.0);
                for (int i = 1; i < play.cast.size(); i++) {
                    hurt(level, play.cast.get(i), hero, i == 3 ? 12.0f : 60.0f, 0.85);
                }
            }
        }, f -> {
            play.set.eye = f < 50 ? lerp(new Vec3(2.3, 1.6, 2.6), new Vec3(1.6, 1.7, 3.2), f / 50.0) : lerp(new Vec3(1.6, 1.7, 3.2), new Vec3(2.2, 1.8, 6.4), (f - 50) / 20.0);
            play.set.aim = f < 50 ? new Vec3(0.0, 1.15, 0.4) : lerp(new Vec3(0.0, 1.15, 0.4), new Vec3(2.6, 1.0, 0.4), (f - 50) / 20.0);
        });
    }

    /** Dasselbe aus den eigenen Augen: wirklich geladen und geschossen (die Taste gedrückt, der Server spielt mit). */
    static void ownGun(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.options.fov().set(70);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            HeroMoves.devClock = 100.0f;                                                // (der eigene Spieler lebt schneller als der Film)
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(260));                                                 // (bis der Name des Fürstentums verschwunden ist)
        steps.add(Step.server(level -> {
            level.players().getFirst().setItemSlot(EquipmentSlot.MAINHAND, item("blunderbuss"));
            zombie(level, play, 0, 8.4, 0.3, 90.0f, 30.0f);
            zombie(level, play, 2, 9.4, 1.5, 95.0f, 30.0f);
            zombie(level, play, 4, 9.0, -0.9, 85.0f, 30.0f);
        }));
        steps.add(RulerShowcase.at(play.set.stage, 0.0, 1.62, 0.4, 4.0, 1.25, 0.4));
        steps.add(Step.waitTicks(24));
        steps.add(Step.record("film_buechse_ich", 100, f -> {
            Minecraft minecraft = Minecraft.getInstance();
            HeroFilmShowcase.quiet(minecraft);
            minecraft.options.keyUse.setDown(f >= 2 && f < 50 || f == 68);
            var server = minecraft.getSingleplayerServer();
            server.execute(() -> {
                var player = server.overworld().players().getFirst();
                if (f < 2 + BlunderbussItem.LOAD && player.isUsingItem()) {
                    player.stopUsingItem();
                    player.startUsingItem(InteractionHand.MAIN_HAND);
                }
                for (LivingEntity foe : play.cast) {
                    if (f < 68) {
                        foe.setDeltaMovement(-0.085, foe.getDeltaMovement().y, 0.0);
                    }
                }
            });
        }, f -> 3, t -> HeroMoves.devClock = 101.0f + (float) t));
        steps.add(Step.once(minecraft -> {
            minecraft.options.keyUse.setDown(false);
            HeroMoves.devClock = Float.NaN;
        }));
        steps.add(Step.server(level -> RulerShowcase.clear(level, play.set.stage)));
    }

    // =====================================================================================
    // Drachenknochen
    // =====================================================================================

    /** Sechs Drachen, sechs Kräfte: ein Schnitt für jeden, zwei Hiebe, dazu die Wirkung. */
    static void bones(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        DragonType[] types = {DragonType.FIRE, DragonType.ICE, DragonType.LIGHTNING, DragonType.NATURE, DragonType.EARTH, DragonType.WATER};
        steps.add(Step.server(level -> {
            for (int i = 0; i < 6; i++) {
                String art = types[i].id();
                String kind = i % 3 == 0 ? "sword" : i % 3 == 1 ? "axe" : "spear";
                hero(level, play, new int[] {15, 7, 12, 1, 4, 16}[i], i * 4.0 - 10.0, 1.2, 180.0f, item(art + "_dragonbone_" + kind), art + "_dragon_scale_chestplate",
                        art + "_dragon_scale_leggings", art + "_dragon_scale_boots");
                zombie(level, play, i, i * 4.0 - 10.0, -0.7, 0.0f, 90.0f);
            }
        }));
        shot(steps, play, "knochen", 6 * CUT, (level, f) -> {
            for (int i = 0; i < 6; i++) {
                LivingEntity hero = play.cast.get(i * 2);
                LivingEntity foe = play.cast.get(i * 2 + 1);
                int start = 4 + i * CUT;
                if (f == i * CUT && f > 0) {
                    foe.setPos(OX + i * 4.0 - 10.0, play.set.stage.y, OZ - 0.7);        // (der Blitz nebenan hat ihn fortgestoßen)
                    foe.setDeltaMovement(Vec3.ZERO);
                }
                for (int k = 0; k < 2; k++) {
                    if (f == start + k * 14) {
                        swing(hero);
                    }
                    if (f == start + k * 14 + 3 && foe.isAlive()) {
                        hurt(level, foe, hero, k == 0 ? 12.0f : 24.0f, 0.10);
                        for (int more = 0; more < (types[i] == DragonType.LIGHTNING || types[i] == DragonType.ICE ? k * 2 + 1 : 1); more++) {
                            Dragonbone.strike(level, types[i], foe, hero, hero.position());
                        }
                    }
                }
            }
        }, f -> {
            int i = Math.clamp((int) (f / CUT), 0, 5);
            double x = -10.0 + i * 4.0;
            double t = (f - i * CUT) / CUT;
            play.set.eye = new Vec3(x + 2.7 - 0.35 * t, 1.75 - 0.15 * t, 2.35 - 0.35 * t);
            play.set.aim = new Vec3(x + 0.05, 1.12, 0.1);
        });
    }

    /** So viele Bilder hat jeder der sechs. */
    private static final int CUT = 30;

    /** Drei Bögen: Die Pfeile ziehen ihr Element hinter sich her. */
    static void bows(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        DragonType[] types = {DragonType.FIRE, DragonType.LIGHTNING, DragonType.NATURE};
        steps.add(Step.server(level -> {
            for (int i = 0; i < 3; i++) {
                hero(level, play, new int[] {9, 15, 12}[i], -8.0 - i * 0.7, i * 1.7 - 1.3, -90.0f, item(types[i].id() + "_dragonbone_bow"), types[i].id() + "_dragon_scale_chestplate",
                        types[i].id() + "_dragon_scale_leggings", types[i].id() + "_dragon_scale_boots");
            }
            for (int i = 0; i < 3; i++) {
                zombie(level, play, i + 2, 8.0 + i * 0.6, i * 1.7 - 1.3, 90.0f, 20.0f);
            }
        }));
        shot(steps, play, "bogen", 92, (level, f) -> {
            for (int i = 0; i < 3; i++) {
                LivingEntity hero = play.cast.get(i);
                LivingEntity foe = play.cast.get(i + 3);
                for (int start : new int[] {3 + i * 4, 40 + i * 4}) {
                    if (f == start) {
                        hero.startUsingItem(InteractionHand.MAIN_HAND);
                    }
                    if (f == start + 23) {
                        hero.stopUsingItem();
                        DragonArrowEntity arrow = new DragonArrowEntity(level, hero, new ItemStack(net.minecraft.world.item.Items.ARROW), hero.getMainHandItem(), types[i]);
                        Vec3 to = foe.getEyePosition().subtract(0.0, 0.4, 0.0).subtract(arrow.position()).normalize().scale(1.7);
                        arrow.setPos(hero.getX() + 0.8, hero.getEyeY() - 0.1, hero.getZ());
                        arrow.setDeltaMovement(to.add(0.0, 0.17, 0.0));
                        arrow.setBaseDamage(2.0);
                        level.addFreshEntity(arrow);
                    }
                }
            }
        }, f -> {
            play.set.eye = lerp(new Vec3(-5.6, 1.9, 4.6), new Vec3(3.4, 2.1, 6.2), (f - 22) / 26.0);
            play.set.aim = lerp(new Vec3(-7.6, 1.3, 0.3), new Vec3(7.0, 1.1, 0.4), (f - 22) / 22.0);
        });
    }

    // =====================================================================================
    // Der Todesstoß
    // =====================================================================================

    /** Drei Hiebe nehmen ihm Schulterstücke und Helmbusch, dann schlägt er zurück; der letzte Hieb in Zeitlupe. */
    /** In so viele Bilder wird jeder Tick nach dem Todesstoß geteilt. */
    private static final int[] SLOW = {2, 4, 5, 5, 5, 5, 5, 5, 4, 3, 2};

    /** König Harald gegen den Helden: Die Rüstung bricht, und der Todesstoß fällt in Zeitlupe. */
    static void finale(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        steps.add(Step.server(level -> {
            Mannequin hero = hero(level, play, 15, 0.0, 0.4, -90.0f, item("lightning_dragonbone_sword"), "steel_chestplate", "steel_leggings", "steel_boots", "steel_helmet");
            hero.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
            hero.setHealth(1000.0f);
            hero.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
            RealmLordEntity lord = RulerShowcase.lord(level, play.set.stage, RulerLook.HARALD, 3.1, 0.4, 90.0f, false);
            lord.forcePhase(1);
            lord.setTarget(hero);
            lord.setNoAi(true);
            play.cast.add(lord);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.bareHud = true));               // (nur die Balken der Zeitlupe)
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.command("tick freeze"));
        int hit = Math.round(RulerLook.HARALD.moves().get("hieb").at("hit")[0]);
        int back = Math.round(RulerLook.HARALD.moves().get("rueckhand").at("hit")[0]);
        int[] starts = {3, 3 + hit + 9, 3 + hit + 9 + back + 9};
        int[] hits = {starts[0] + hit, starts[1] + back, starts[2] + hit};
        int answer = hits[2] + 24;
        int last = answer + 33;
        org.apache.logging.log4j.LogManager.getLogger().info("[Showcase] Finale: Treffer {} {} {}, Antwort {}, Todesstoß {}", hits[0], hits[1], hits[2], answer, last);
        Follow follow = new Follow();
        double[] stand = {0.0};
        steps.add(Step.once(minecraft -> {
            io.github.sirschrolli.kingdomsatwar.client.arms.SlowMotion.dev = 0.0f;
            RulerShowcase.look(minecraft, HeroFilmShowcase.at(play.set, new Vec3(0.2, 1.7, 4.6)), HeroFilmShowcase.at(play.set, new Vec3(1.4, 1.2, 0.4)));
        }));
        steps.add(Step.waitTicks(16));
        steps.add(Step.record("film_finale", last + 62, f -> {
            Minecraft minecraft = Minecraft.getInstance();
            HeroFilmShowcase.quiet(minecraft);
            var server = minecraft.getSingleplayerServer();
            server.execute(() -> {
                ServerLevel level = server.overworld();
                Mannequin hero = (Mannequin) play.cast.get(0);
                RealmLordEntity lord = (RealmLordEntity) play.cast.get(1);
                if (f == 0) {
                    lord.setNoAi(false);
                }
                // beide auf einer Linie: Er weicht bei jedem Treffer zurück und geht am Ende auf ihn los
                double gap = lord.getX() - OX;
                double want = f >= answer - 9 ? gap - 2.45 : -0.42 * ((f > hits[0] ? 1 : 0) + (f > hits[1] ? 1 : 0) + (f > hits[2] ? 1 : 0));
                stand[0] += Math.clamp(want - stand[0], -0.14, 0.24);
                hero.setPos(OX + stand[0], play.set.stage.y, OZ + 0.4);
                hero.setDeltaMovement(0.0, 0.0, 0.0);
                hero.setYRot(-90.0f);
                hero.setYBodyRot(-90.0f);
                hero.setYHeadRot(-90.0f);
                if (f < last) {
                    lord.setPos(Math.max(lord.getX(), OX + stand[0] + 2.3), play.set.stage.y, OZ + 0.4);
                }
                for (int i = 0; i < 3; i++) {
                    if (f == starts[i]) {
                        lord.start(level, i == 1 ? "rueckhand" : "hieb");
                    }
                    if (f == hits[i]) {
                        // Schulter um Schulter: 55 %, 80 %, 93 % verbraucht
                        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                            ItemStack piece = hero.getItemBySlot(slot).copy();
                            piece.setDamageValue((int) (piece.getMaxDamage() * new float[] {0.55f, 0.80f, 0.93f}[i]));
                            hero.setItemSlot(slot, piece);
                        }
                        sparks(level, hero.getEyePosition().add(0.3, -0.3, 0.0));
                        hurt(level, hero, lord, 0.5f, 0.0);
                    }
                }
                if (f == hits[2] + 7) {
                    lord.interrupt(400);
                    lord.setNoAi(true);
                }
                int[] blows = {answer, answer + 14, answer + 30};
                for (int i = 0; i < 3; i++) {
                    if (f == blows[i]) {
                        swing(hero);
                    }
                    if (f == blows[i] + 3 && i < 2) {
                        hurt(level, lord, hero, 1.0f, 0.0);
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, lord.getX() - 0.4, lord.getY() + 1.5, lord.getZ(), 26, 0.25, 0.5, 0.25, 0.5);
                    }
                }
                if (f == last) {
                    lord.setNoAi(false);
                    Vec3 c = lord.getBoundingBox().getCenter();
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x - 0.4, c.y, c.z, 60, 0.3, 0.5, 0.3, 0.9);
                    level.sendParticles(ParticleTypes.CRIT, c.x - 0.4, c.y, c.z, 30, 0.3, 0.4, 0.3, 0.6);
                    lord.setHealth(0.0f);
                    lord.die(level.damageSources().mobAttack(hero));
                }
            });
        }, f -> f > last && f <= last + SLOW.length ? 3 * SLOW[f - last - 1] : 3, t -> {
            double since = t - last;
            float k = (float) (Math.clamp(since / 0.8, 0.0, 1.0) * Math.clamp((SLOW.length + 1.0 - since) / 3.0, 0.0, 1.0));
            io.github.sirschrolli.kingdomsatwar.client.arms.SlowMotion.dev = k * k * (3.0f - 2.0f * k);
            double x = follow.between(play, 0, 1, 1.45);
            Vec3 wide = lerp(new Vec3(-1.6, 1.75, 5.0), new Vec3(1.2, 1.55, 4.6), t / 80.0);
            Vec3 near = lerp(new Vec3(0.3, 1.3, 3.9), new Vec3(-1.1, 1.0, 3.2), since / 12.0);
            Vec3 eye = since < -6.0 ? wide : lerp(wide, near, (since + 6.0) / 6.0);
            if (since > 14.0) {
                eye = lerp(eye, new Vec3(-1.5, 1.9, 5.2), (since - 14.0) / 34.0);
            }
            play.set.eye = new Vec3(x, 0.0, 0.4).add(eye.x, eye.y, eye.z - 0.4);
            play.set.aim = new Vec3(x + (since > 0.0 ? 0.35 : 0.0), since > 16.0 ? Math.max(0.75, 1.3 - (since - 16.0) * 0.02) : 1.3, 0.4);
            RulerShowcase.look(Minecraft.getInstance(), HeroFilmShowcase.at(play.set, play.set.eye), HeroFilmShowcase.at(play.set, play.set.aim));
        }));
        steps.add(Step.once(minecraft -> {
            io.github.sirschrolli.kingdomsatwar.client.arms.SlowMotion.dev = Float.NaN;
            ShowcaseRunner.bareHud = false;
        }));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> RulerShowcase.clear(level, play.set.stage)));
        steps.add(Step.waitTicks(4));
    }

    /** Ein ganzer Trupp verliert seine Rüstung, Stück um Stück. */
    static void breaking(Deque<Step> steps) {
        Play play = new Play();
        begin(steps, play);
        steps.add(Step.server(level -> {
            WarriorRole[] roles = {WarriorRole.FOOTMAN, WarriorRole.KNIGHT, WarriorRole.CAPTAIN, WarriorRole.GUARD, WarriorRole.HALBERDIER};
            Realm[] realms = {Realm.EISENMARK, Realm.DORNFELS, Realm.SILBERAU, Realm.RABENSTEIN, Realm.EISENMARK};
            for (int i = 0; i < roles.length; i++) {
                RealmWarriorEntity man = RealmTroopShowcase.troop(level, play.set.stage, roles[i], realms[i], i * 1.7 - 3.4, 0.0, 0.0f, true);
                play.cast.add(man);
            }
        }));
        shot(steps, play, "bruch", 112, (level, f) -> {
            for (int i = 0; i < play.cast.size(); i++) {
                LivingEntity man = play.cast.get(i);
                for (int k = 0; k < 3; k++) {
                    if (f == 8 + k * 30 + i * 4) {
                        man.setHealth(man.getMaxHealth() * new float[] {0.6f, 0.35f, 0.1f}[k]);
                        man.hurtTime = 10;
                        level.broadcastDamageEvent(man, level.damageSources().generic());
                    }
                }
            }
        }, f -> {
            play.set.eye = lerp(new Vec3(-2.4, 1.6, 4.4), new Vec3(2.2, 1.6, 4.4), f / 104.0);
            play.set.aim = lerp(new Vec3(-1.6, 1.15, 0.0), new Vec3(1.4, 1.1, 0.0), f / 104.0);
        });
    }
}
