package io.github.sirschrolli.kingdomsatwar.war.feud;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Ein Bote (seit 2.0, Teil 10): Er sucht einen Spieler auf, trägt ihm vor, was sein Reich will, und zieht mit der Antwort wieder davon ({@link Feuds}). */
public class MessengerEntity extends RealmEnvoyEntity {
    /** So lange (Ticks) wartet er auf eine Antwort. */
    private static final int WAITS = 4800;

    private @Nullable UUID feud;
    private int side;
    private @Nullable UUID seeks;
    /** Was er will: PLEA, TERMS oder RANSOM. */
    private int errand;
    private int age;
    /** Er hat seine Antwort (oder wartet nicht länger) und geht. */
    private boolean done;
    private int leaving;

    public MessengerEntity(EntityType<? extends MessengerEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(2, new ErrandGoal());
    }

    public void send(Feud feud, int side, ServerPlayer to) {
        this.feud = feud.id;
        this.side = side;
        this.seeks = to.getUUID();
        this.setRealm(feud.realm(side));
        this.setCustomName(Component.translatable("feud.kingdomsatwar.messenger", feud.realm(side).shortName()));
        this.setCustomNameVisible(true);
    }

    /** Womit er kommt: Er wirbt um Hilfe – oder er kommt unter der weißen Fahne (eine Burg ergibt sich, ein Heer verlangt Lösegeld). */
    public static final int PLEA = 0;
    public static final int TERMS = 1;
    public static final int RANSOM = 2;

    /** Er kommt als Herold, mit der weißen Fahne in der Hand. */
    public void sue(Realm realm, ServerPlayer to, int errand) {
        this.errand = errand;
        this.seeks = to.getUUID();
        this.setRealm(realm);
        this.setCustomName(Component.translatable("leaguer.kingdomsatwar.herald.name", realm.shortName()));
        this.setCustomNameVisible(true);
        this.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE)));
        this.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0.0f);
    }

    public int errand() {
        return this.errand;
    }

    public @Nullable UUID feud() {
        return this.feud;
    }

    public int side() {
        return this.side;
    }

    public @Nullable UUID seeks() {
        return this.seeks;
    }

    /** Wartet er noch auf eine Antwort? */
    public boolean waits() {
        return !this.done;
    }

    /** Er hat seine Antwort: Er verneigt sich und geht. */
    public void answered() {
        this.done = true;
        this.bow();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.age++;
        if (!this.done && this.age > WAITS) {
            this.done = true;
        }
        if (this.done && ++this.leaving > 60) {
            Player near = level.getNearestPlayer(this, 22.0);
            if (near == null || this.leaving > 900) {
                level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
                this.discard();
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer server) || !(this.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        this.getLookControl().setLookAt(player);
        if (this.done || this.seeks != null && !this.seeks.equals(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable(this.done ? "feud.kingdomsatwar.messenger.done" : "feud.kingdomsatwar.messenger.other"));
            return InteractionResult.CONSUME;
        }
        this.gesture(TALKS + this.random.nextInt(3));
        switch (this.errand) {
            case TERMS -> io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.terms(server, this);
            case RANSOM -> io.github.sirschrolli.kingdomsatwar.war.WarPlans.ransom(server, this);
            default -> Feuds.open(level, server, this);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.feud != null) {
            output.store("Feud", UUIDUtil.CODEC, this.feud);
        }
        if (this.seeks != null) {
            output.store("Seeks", UUIDUtil.CODEC, this.seeks);
        }
        output.putInt("Side", this.side);
        output.putInt("Errand", this.errand);
        output.putInt("ErrandAge", this.age);
        output.putBoolean("Done", this.done);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.feud = input.read("Feud", UUIDUtil.CODEC).orElse(null);
        this.seeks = input.read("Seeks", UUIDUtil.CODEC).orElse(null);
        this.side = input.getIntOr("Side", 1);
        this.errand = input.getIntOr("Errand", PLEA);
        this.age = input.getIntOr("ErrandAge", 0);
        this.done = input.getBooleanOr("Done", false);
    }

    /** Zu dem, den er sucht – und danach wieder fort. */
    private final class ErrandGoal extends Goal {
        private int again;

        ErrandGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        private @Nullable Player who() {
            UUID id = MessengerEntity.this.seeks;
            return id == null ? null : MessengerEntity.this.level().getPlayerByUUID(id);
        }

        @Override
        public boolean canUse() {
            if (MessengerEntity.this.done) {
                return MessengerEntity.this.leaving > 50;
            }
            Player player = this.who();
            return player != null && !player.isSpectator() && MessengerEntity.this.distanceToSqr(player) > 3.6 * 3.6;
        }

        @Override
        public void stop() {
            MessengerEntity.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (--this.again > 0) {
                return;
            }
            this.again = 12;
            Player player = this.who();
            if (player == null) {
                return;
            }
            if (MessengerEntity.this.done) {
                var away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(MessengerEntity.this, 14, 6, player.position());
                if (away != null && MessengerEntity.this.getNavigation().isDone()) {
                    MessengerEntity.this.getNavigation().moveTo(away.x, away.y, away.z, 1.15);
                }
                return;
            }
            MessengerEntity.this.getNavigation().moveTo(player, MessengerEntity.this.distanceToSqr(player) > 12.0 * 12.0 ? 1.45 : 1.15);
        }
    }
}
