package io.github.sirschrolli.kingdomsatwar.entity.pirate;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jspecify.annotations.Nullable;

/**
 * Der Piratenkapitän (seit 3.1.3): im langen roten Rock mit Goldknöpfen und dem schwarzen Dreispitz mit Goldtresse, einen Namen wie
 * Rotbart oder Einauge. Zäher und härter als seine Leute (70 Leben, Rüstung), aber kein Boss. Sieht er einen Feind, ruft er
 * <i>alle</i> in Rufweite zu den Waffen (weiter als ein einfacher Pirat); im Sterben verflucht er seine Mörder. Manchmal trägt er
 * die <b>Schatzkarte</b> bei sich (siehe seine Beutetabelle).
 */
public class PirateCaptainEntity extends PirateEntity {
    /** So viele Namen gibt es (Texte {@code entity.kingdomsatwar.pirate_captain.name.N}). */
    public static final int NAMES = 8;
    /** So weit reicht sein Ruf. */
    private static final double SHOUT_RANGE = 28.0;

    private boolean shouted;

    public PirateCaptainEntity(EntityType<? extends PirateCaptainEntity> type, Level level) {
        super(type, level);
        this.xpReward = 30;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.ARMOR_TOUGHNESS, 1.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        super.populateDefaultEquipmentSlots(random, difficulty);
        this.setDropChance(EquipmentSlot.MAINHAND, 0.25f);
    }

    /** Ein Name aus der Liste (fest für dieses Wesen). */
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        if (this.getCustomName() == null) {
            this.setCustomName(Component.translatable("entity.kingdomsatwar.pirate_captain.name." + this.random.nextInt(NAMES)));
        }
        return data;
    }

    /** Sieht er einen Spieler, ruft er alle in Rufweite (einmal). */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = this.getTarget();
        this.setTargetQuietly(target);
        LivingEntity enemy = this.getTarget();
        if (enemy(enemy) && before == null && this.level() instanceof ServerLevel level) {
            if (this.shouted || !(enemy instanceof Player)) {
                call(level, this, enemy);                     // wie jeder andere (der große Ruf gilt dem ersten Spieler)
                return;
            }
            this.shouted = true;
            this.shout(level, "pirate.kingdomsatwar.shout.spotted." + this.random.nextInt(3));
            for (PirateEntity mate : level.getEntitiesOfClass(PirateEntity.class, this.getBoundingBox().inflate(SHOUT_RANGE),
                    p -> p != this && p.isAlive() && p.getTarget() == null)) {
                mate.setTargetQuietly(enemy);
            }
        }
    }

    /** Ein Ruf für alle in der Nähe (mit seinem Namen davor). */
    private void shout(ServerLevel level, String key) {
        Component name = this.getCustomName() != null ? this.getCustomName() : this.getName();
        Component line = Component.translatable("pirate.kingdomsatwar.shout", name, Component.translatable(key)).withStyle(ChatFormatting.GOLD);
        List<ServerPlayer> near = level.getPlayers(player -> player.distanceToSqr(this) < SHOUT_RANGE * SHOUT_RANGE);
        for (ServerPlayer player : near) {
            player.sendSystemMessage(line);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel level && !this.isRemoved() && !this.dead) {
            this.shout(level, "pirate.kingdomsatwar.shout.death." + this.random.nextInt(3));
        }
        super.die(source);
    }

    /** Er bleibt auf seinem Schiff, auch wenn niemand in der Nähe ist. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
