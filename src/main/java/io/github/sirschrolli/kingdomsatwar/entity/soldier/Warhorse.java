package io.github.sirschrolli.kingdomsatwar.entity.soldier;

import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Das Schlachtross eines Lanzenreiters: ein schweres, gesatteltes und gepanzertes Pferd aus den Ställen des Heeres. Reitet
 * ein Soldat darauf, lenkt er es (es scheut nicht und galoppiert beim Lanzenangriff an); Verbündete verletzen es nicht.
 * Fällt der Reiter, bleibt das Ross dem Herrn des Heeres – man kann es selbst reiten.
 */
public class Warhorse extends FarmHorse {
    /** So lange (Ticks) wartet ein herrenloses Ross der fremden Reiche auf einen neuen Herrn, dann läuft es davon. */
    private static final int STRAY = 3600;
    /** Seit 2.0: Es trug einen Reiter der fremden Reiche. Wer sich in den leeren Sattel schwingt, dem gehört es. */
    private boolean foreign;
    private int alone;

    public Warhorse(EntityType<? extends Warhorse> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.foreign || !(this.level() instanceof ServerLevel level)) {
            return;
        }
        Entity rider = this.getFirstPassenger();
        if (rider instanceof Player player) {
            this.foreign = false;
            this.setOwner(player);
        } else if (rider != null || this.isLeashed()) {
            this.alone = 0;
        } else if (++this.alone > STRAY) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 20, 0.7, 0.7, 0.7, 0.02);
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.foreign) {
            output.putBoolean("Foreign", true);
            output.putInt("Alone", this.alone);
        }
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        this.foreign = input.getBooleanOr("Foreign", false);
        this.alone = input.getIntOr("Alone", 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractHorse.createBaseHorseAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.JUMP_STRENGTH, 0.75)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    /**
     * Ein neues Schlachtross für den Reiter {@code rider} an seiner Stelle: gezähmt (dem Herrn des Reiters), gesattelt und
     * im Stahlharnisch mit blauer Schabracke; ein Rappe (Friese) oder ein Schimmel, je nach Gesicht des Reiters.
     */
    public static @Nullable Warhorse saddleUp(ServerLevel level, SoldierEntity rider) {
        Warhorse horse = ModEntities.WARHORSE.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (horse == null) {
            return null;
        }
        horse.snapTo(rider.getX(), rider.getY(), rider.getZ(), rider.getYRot(), 0.0f);
        horse.setYHeadRot(rider.getYRot());
        horse.setYBodyRot(rider.getYRot());
        horse.setBreed(rider.getVariant() % 2 == 0 ? Breed.FRIESE : Breed.SCHIMMEL);
        horse.setTamed(true);
        UUID owner = rider.getOwnerId();
        if (owner != null && level.getPlayerByUUID(owner) instanceof Player player) {
            horse.setOwner(player);
        }
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        // im Stahlharnisch, darüber die Schabracke in der Farbe des Heeres (seit 2.5.1)
        horse.setItemSlot(EquipmentSlot.BODY, io.github.sirschrolli.kingdomsatwar.knight.Bardings.caparisoned(
                io.github.sirschrolli.kingdomsatwar.registry.Knights.STEEL_BARDING.get(), io.github.sirschrolli.kingdomsatwar.knight.Bardings.ARMY_BLUE));
        horse.setDropChance(EquipmentSlot.SADDLE, 0.0f);
        horse.setDropChance(EquipmentSlot.BODY, 0.0f);
        horse.setHealth(horse.getMaxHealth());
        horse.setPersistenceRequired();
        level.addFreshEntity(horse);
        return horse;
    }

    /**
     * Ein Schlachtross für einen Reiter der fremden Reiche (seit 2.0): gesattelt, im Stahlharnisch unter der Schabracke in den Farben seines
     * Reichs. Fällt der Reiter, wartet es ein paar Minuten auf einen neuen Herrn.
     */
    public static @Nullable Warhorse saddleUp(ServerLevel level, io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity rider) {
        Warhorse horse = ModEntities.WARHORSE.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (horse == null) {
            return null;
        }
        horse.snapTo(rider.getX(), rider.getY(), rider.getZ(), rider.getYRot(), 0.0f);
        horse.setYHeadRot(rider.getYRot());
        horse.setYBodyRot(rider.getYRot());
        horse.setBreed(level.getRandom().nextInt(3) == 0 ? Breed.SCHIMMEL : Breed.FRIESE);
        horse.setTamed(true);
        horse.foreign = true;
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        boolean heavy = rider.role() == io.github.sirschrolli.kingdomsatwar.war.WarriorRole.LANCER;
        horse.setItemSlot(EquipmentSlot.BODY, io.github.sirschrolli.kingdomsatwar.knight.Bardings.caparisoned(
                heavy ? io.github.sirschrolli.kingdomsatwar.registry.Knights.STEEL_BARDING.get() : io.github.sirschrolli.kingdomsatwar.registry.Knights.CHAIN_BARDING.get(),
                rider.realm().color()));
        horse.setDropChance(EquipmentSlot.SADDLE, 0.0f);
        horse.setDropChance(EquipmentSlot.BODY, 0.0f);
        horse.setHealth(horse.getMaxHealth());
        horse.setPersistenceRequired();
        level.addFreshEntity(horse);
        return horse;
    }

    /** Lenkt es ein Soldat? Dann scheut es nicht und gehorcht dem Reiter. */
    @Override
    public boolean isMobControlled() {
        return this.getFirstPassenger() instanceof Mob;
    }

    /** Beim Lanzenangriff galoppiert es kräftig an. */
    @Override
    public float chargeSpeedModifier() {
        return 1.45f;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    /** Der Reiter (wenn ein Soldat darauf sitzt). */
    public @Nullable SoldierEntity rider() {
        return this.getFirstPassenger() instanceof SoldierEntity soldier ? soldier : null;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity attacker = source.getEntity();
        if (attacker instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity warrior
                && this.getFirstPassenger() instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity comrade && warrior.sidesWith(comrade)) {
            return false; // auch die Reiter der fremden Reiche haben nichts von den eigenen Leuten zu befürchten
        }
        SoldierEntity rider = this.rider();
        if (attacker != null && (rider != null && (attacker == rider || rider.isAlliedTo(attacker))
                || this.getOwnerReference() != null && attacker.getUUID().equals(this.getOwnerReference().getUUID())
                || attacker instanceof SoldierEntity soldier && this.getOwnerReference() != null
                && this.getOwnerReference().getUUID().equals(soldier.getOwnerId()))) {
            return false; // kein Beschuss und kein versehentlicher Schlag aus den eigenen Reihen
        }
        return super.hurtServer(level, source, damage);
    }

    /** Solange ein Soldat im Sattel sitzt, lässt sich das Ross weder besteigen noch absatteln. */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.getFirstPassenger() instanceof Mob) {
            return InteractionResult.PASS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean canMate(net.minecraft.world.entity.animal.Animal partner) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable(this.getType().getDescriptionId());
    }
}
