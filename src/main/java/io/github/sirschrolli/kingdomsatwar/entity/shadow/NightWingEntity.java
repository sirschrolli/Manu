package io.github.sirschrolli.kingdomsatwar.entity.shadow;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jspecify.annotations.Nullable;

/**
 * Nachtschwinge: kreist hoch über den Schattengipfeln und den schwebenden Inseln und stößt auf Wanderer herab – wie ein
 * Phantom, aber größer, mit Fledermausflügeln und glühenden Augen. Anders als Phantome kommt sie nicht, weil jemand
 * nicht schläft: Sie lebt hier.
 */
public class NightWingEntity extends Phantom {
    public NightWingEntity(EntityType<? extends NightWingEntity> type, Level level) {
        super(type, level);
        this.xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.setPhantomSize(1 + this.random.nextInt(2));
        return data;
    }

    /**
     * Höchstens so viele Nachtschwingen kreisen von selbst nah beieinander ({@value #CROWD_RADIUS} Blöcke) und in der weiten Umgebung
     * ({@link io.github.sirschrolli.kingdomsatwar.entity.SpawnCrowd#AREA_RADIUS}) – seit 1.0 Beta 3.
     */
    public static final int CROWD = 3;
    public static final double CROWD_RADIUS = 40.0;
    public static final int AREA = 6;

    /**
     * Unter freiem Himmel, nicht im Frieden. Seit 1.0 Beta 3 seltener: In der Luft gelingt fast jeder Versuch – darum zählt nur jeder
     * dritte, und es kreisen höchstens {@value #CROWD} nah beieinander und {@value #AREA} in der weiten Umgebung.
     */
    public static boolean checkNightWingSpawnRules(EntityType<? extends Mob> type, LevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (EntitySpawnReason.isSpawner(reason)) {
            return true;
        }
        return level.canSeeSky(pos) && random.nextInt(3) == 0
                && io.github.sirschrolli.kingdomsatwar.entity.SpawnCrowd.room(level, NightWingEntity.class, pos, CROWD_RADIUS, CROWD, AREA);
    }

    /** Ihre eigene Stimme (seit 4.0.3): ein rauer Schrei und tiefe Flügelschläge; das Rauschen beim Kreisen bleibt das des Phantoms. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.NIGHT_WING.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.NIGHT_WING.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.NIGHT_WING.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 1.0f + (this.random.nextFloat() - 0.5f) * 0.1f;
    }
}
