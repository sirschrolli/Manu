package io.github.sirschrolli.kingdomsatwar.entity.pirate;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jspecify.annotations.Nullable;

/**
 * Piraten (seit 3.1.3): die Mannschaften der Piratenschiffe vor Anker und die Leute der Piratenbuchten an der Küste – in
 * gestreiften Hemden, mit Kopftuch, Ohrring oder Augenklappe. Sie fechten mit dem <b>Entermesser</b> und werfen dann und wann ein
 * Messer (wie die Banditen). Wer einen von ihnen angreift oder auch nur gesehen wird, hat bald die halbe Mannschaft am Hals: Wer
 * einen Feind entdeckt, ruft die Kameraden in der Nähe dazu. In der Welt laufen sie nicht frei herum – nur auf ihren Schiffen und
 * in ihren Buchten, wo nachts immer wieder einer auftaucht.
 */
public class PirateEntity extends BanditEntity {
    /** So weit hört die Mannschaft den Ruf eines Kameraden. */
    static final double CALL_RANGE = 16.0;

    public PirateEntity(EntityType<? extends PirateEntity> type, Level level) {
        super(type, level, false);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    /** Piraten ergeben sich nicht (seit 3.2.4 tun es Banditen manchmal). */
    @Override
    protected boolean yields(ServerLevel level) {
        return false;
    }

    /** Das Entermesser – selten bleibt es liegen. */
    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Adventures.CUTLASS.get()));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.04f);
    }

    /** Wer einen Feind entdeckt, ruft die Kameraden in der Nähe dazu (die, die noch keinen haben). */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = this.getTarget();
        super.setTarget(target);
        if (enemy(this.getTarget()) && before == null && this.level() instanceof ServerLevel level) {
            if (this.distanceToSqr(this.getTarget()) > 36.0) {
                this.act("befehl");
            }
            call(level, this, this.getTarget());
        }
    }

    /** Ein Feind, gegen den die Mannschaft zusammenhält: jeder außer einem anderen Piraten. */
    static boolean enemy(@Nullable LivingEntity target) {
        return target != null && !(target instanceof PirateEntity);
    }

    /** Alle Piraten um {@code caller} herum, die noch keinen Gegner haben, nehmen {@code target} aufs Korn. */
    static void call(ServerLevel level, PirateEntity caller, LivingEntity target) {
        for (PirateEntity mate : level.getEntitiesOfClass(PirateEntity.class, caller.getBoundingBox().inflate(CALL_RANGE),
                p -> p != caller && p.isAlive() && p.getTarget() == null)) {
            mate.setTargetQuietly(target);
        }
    }

    /** Ein Ziel nehmen, ohne selbst noch einmal zu rufen (sonst riefe einer den nächsten bis ans Ende der Bucht). */
    void setTargetQuietly(LivingEntity target) {
        super.setTarget(target);
    }

    /** Nur auf ihren Schiffen und in ihren Buchten (im Dunkeln, wie andere Monster). */
    public static boolean checkPirateSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }
}
