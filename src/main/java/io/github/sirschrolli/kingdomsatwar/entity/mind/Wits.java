package io.github.sirschrolli.kingdomsatwar.entity.mind;

import io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawls;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieMotor;
import io.github.sirschrolli.kingdomsatwar.mixin.TargetGoalAccess;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;

/**
 * Was ein Monster kann (seit 2.0). Es wird aus seinen eigenen Zielen abgelesen und stimmt darum für jedes Monster, auch für die von Minecraft und aus anderen
 * Mods: Läuft es am Boden, schlägt es zu oder schießt es, hat es Hände, klettert es, jagt es von sich aus Spieler?
 */
public record Wits(boolean walks, boolean melee, boolean ranged, boolean hands, boolean climbs, boolean hunts) {
    static final Wits NONE = new Wits(false, false, false, false, false, false);
    /** Wer so viel Leben hat, ist ein Boss oder kommt ihm gleich: Der hat seinen eigenen Kopf. */
    private static final float MIGHTY = 400.0f;

    static Wits read(Mob mob) {
        if (mighty(mob)) {
            return NONE;
        }
        boolean melee = false;
        boolean ranged = false;
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            Goal goal = wrapped.getGoal();
            melee |= goal instanceof MeleeAttackGoal;
            ranged |= goal instanceof RangedBowAttackGoal<?> || goal instanceof RangedCrossbowAttackGoal<?> || goal instanceof RangedAttackGoal;
        }
        if (mob instanceof PlantCreeper creeper && creeper.getLook() == PlantCreeper.Look.DSCHUNGEL) {
            melee = false;                                      // er bleibt auf Abstand und wirft
            ranged = true;
        }
        boolean hunts = false;
        for (WrappedGoal wrapped : mob.targetSelector.getAvailableGoals()) {
            hunts |= wrapped.getGoal() instanceof NearestAttackableTargetGoal<?> goal && players(goal);
        }
        hunts |= brain(mob);
        boolean walks = mob instanceof PathfinderMob && !(mob instanceof Shulker) && mob.getNavigation().canNavigateGround()
                && mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) > 0.01;
        boolean climbs = mob instanceof Spider || mob.getNavigation() instanceof WallClimberNavigation;
        return new Wits(walks, melee, ranged, hands(mob), climbs, hunts && !(mob instanceof Mimic));
    }

    /** Steuert ein Gehirn statt Zielen das Monster (Borstlinge, Keiler)? Dann geht alles Laufen über sein Gedächtnis. */
    static boolean brain(Mob mob) {
        return mob instanceof AbstractPiglin || mob instanceof Hoglin || mob instanceof Zoglin;
    }

    /** Bosse aller Art (und wer ihnen gleichkommt) kämpfen nach ihren eigenen Regeln; auch sie lernen dazu ({@link Lessons}). */
    static boolean mighty(Mob mob) {
        return Hardness.isBoss(mob) || BossParty.isBoss(mob) || mob.getMaxHealth() >= MIGHTY;
    }

    /** Hat es Hände, mit denen es einen Stein aufheben und werfen kann? (Ein Zombie braucht noch einen Arm und beide Beine.) */
    private static boolean hands(Mob mob) {
        if (mob.isBaby()) {
            return false;
        }
        if (mob instanceof Shambler) {
            ZombieBody body = ZombieMotor.body(mob);
            return !ZombieMotor.crawls(mob) && !(body.lacks(ZombieBody.LEFT_ARM) && body.lacks(ZombieBody.RIGHT_ARM));
        }
        Family family = Family.of(mob);
        if (family != null) {
            return switch (family) {
                case UNTOTE, GEBEINE, BRANDGEBEIN, HEXE, PLUENDERER, DIENER, GAUKLER, BORSTLING, HUENE, WERWOLF, MOORSCHLURFER, HOEHLENTROLL, DORNENWICHT, BANDIT -> true;
                default -> false;
            };
        }
        return mob instanceof Zombie || mob instanceof AbstractSkeleton || mob instanceof AbstractIllager;
    }

    private static boolean players(NearestAttackableTargetGoal<?> goal) {
        Class<?> type = ((TargetGoalAccess) goal).kingdomsatwar$type();
        return type == Player.class || type == ServerPlayer.class || type == LivingEntity.class;
    }

    /**
     * Würde es diesen Spieler angreifen, wenn es ihn sähe? Das sagen seine eigenen Ziele: Die Krieger eines Reichs kümmert nur, mit wem sie verfeindet sind,
     * Zombieborstlinge nur, wer sie gereizt hat. Entfernung und Sicht zählen hier nicht.
     */
    static boolean wants(ServerLevel level, Mob mob, ServerPlayer player) {
        if (!mob.canAttack(player) || Crawls.lurks(mob) || mob instanceof Spider && level.getMaxLocalRawBrightness(mob.blockPosition()) > 11) {
            return false;
        }
        if (brain(mob)) {
            return !mob.isBaby() && !mob.isAlliedTo(player) && !(mob instanceof Piglin && PiglinAi.isWearingSafeArmor(player));
        }
        for (WrappedGoal wrapped : mob.targetSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof NearestAttackableTargetGoal<?> goal && players(goal)
                    && ((TargetGoalAccess) goal).kingdomsatwar$conditions().copy().range(-1.0).ignoreLineOfSight().ignoreInvisibilityTesting().test(level, mob, player)) {
                return true;
            }
        }
        return false;
    }
}
