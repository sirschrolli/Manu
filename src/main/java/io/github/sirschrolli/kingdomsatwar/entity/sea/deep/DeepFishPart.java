package io.github.sirschrolli.kingdomsatwar.entity.sea.deep;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;

/** Eine Trefferzone eines Fischs der Tiefe: Kopf oder Schwanz. So trifft man ihn überall, wo man ihn sieht. */
public class DeepFishPart extends PartEntity<DeepFishEntity> {
    /** Wie weit vorn sie liegt (Blöcke von der Mitte; hinten negativ). */
    public final float ahead;
    private final EntityDimensions size;

    public DeepFishPart(DeepFishEntity parent, float ahead, float size) {
        super(parent);
        this.ahead = ahead;
        this.size = EntityDimensions.scalable(size, size);
        this.refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean isPickable() {
        return this.getParent().isAlive();
    }

    /** Die Zonen gehören fest zum Fisch und werden nie einzeln entfernt. */
    @Override
    public void remove(Entity.RemovalReason reason) {
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return this.getParent().getPickResult();
    }

    @Override
    public final boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !this.isInvulnerableToBase(source) && this.getParent().hurtServer(level, source, damage);
    }

    @Override
    public boolean is(Entity other) {
        return this == other || this.getParent() == other;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
        throw new UnsupportedOperationException();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.size.scale(this.getParent().getScale());
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
