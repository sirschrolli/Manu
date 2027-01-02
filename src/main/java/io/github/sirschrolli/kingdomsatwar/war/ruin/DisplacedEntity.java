package io.github.sirschrolli.kingdomsatwar.war.ruin;

import io.github.sirschrolli.kingdomsatwar.entity.villager.JourneyGoal;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Leute, die der Krieg um ihr Zuhause gebracht hat (seit 2.0, Teil 10): Flüchtlinge mit allem, was sie tragen können, ihre Kinder, der Älteste eines geplünderten Dorfs und die Zimmerleute, die
 * es wieder aufbauen. Wohin sie gehen, sagen {@link Refugees} und {@link Ruins}; niemand kann ihnen etwas tun.
 */
public class DisplacedEntity extends PathfinderMob implements Townsfolk, JourneyGoal.Traveller {
    public enum Role {
        REFUGEE("refugee"), CHILD("child"), ELDER("steward_elder"), CARPENTER("builder");

        private final String trade;

        Role(String trade) {
            this.trade = trade;
        }

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    private static final EntityDataAccessor<Byte> DATA_ROLE = SynchedEntityData.defineId(DisplacedEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(DisplacedEntity.class, EntityDataSerializers.BYTE);
    private static final int FEMALE = 1;
    private static final int SITS = 2;
    private static final int WORKS = 4;
    private static final int ASKS = 8;
    private static final int CHEERS = 16;
    /** So groß ist ein Kind, gemessen an einem Erwachsenen. */
    private static final double SMALL = 0.64;

    private String personName = "";
    /** Seine Gruppe oder sein Dorf (wer ihn nicht mehr kennt, schickt ihn fort). */
    private @Nullable UUID group;
    private @Nullable Vec3 way;
    private double pace = 0.42;
    /** Ein Kind spielt Fangen (läuft ab, wenn niemand mehr mitspielt), und danach ruht es sich aus. */
    private int playing;
    private int rest;

    public DisplacedEntity(EntityType<? extends DisplacedEntity> type, Level level) {
        super(type, level);
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 48.0).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ROLE, (byte) 0);
        builder.define(DATA_STATE, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(2, new JourneyGoal<>(this));
        this.goalSelector.addGoal(2, new TagGoal(this));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0f, 0.5f));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    // =====================================================================================
    // Wer er ist
    // =====================================================================================

    void become(Role role, String name, boolean female, @Nullable UUID group) {
        this.entityData.set(DATA_ROLE, (byte) role.ordinal());
        this.entityData.set(DATA_STATE, (byte) (female ? FEMALE : 0));
        this.personName = name;
        this.group = group;
        this.grow();
        this.named();
    }

    private void grow() {
        if (this.getAttribute(Attributes.SCALE) != null) {
            this.getAttribute(Attributes.SCALE).setBaseValue(this.role() == Role.CHILD ? SMALL : 1.0);
        }
        this.refreshDimensions();
    }

    private void named() {
        Role role = this.role();
        this.setCustomName(role == Role.REFUGEE || role == Role.CHILD
                ? Component.literal(this.personName).withStyle(this.asks() ? ChatFormatting.GOLD : ChatFormatting.WHITE)
                : Component.translatable("refugee.kingdomsatwar.role." + role.id() + (this.isFeminine() ? ".female" : ".male"), this.personName)
                        .withStyle(role == Role.ELDER ? ChatFormatting.GOLD : ChatFormatting.WHITE));
        this.setCustomNameVisible(role == Role.ELDER || this.asks());
    }

    public Role role() {
        return Role.values()[Math.floorMod(this.entityData.get(DATA_ROLE), Role.values().length)];
    }

    public String personName() {
        return this.personName;
    }

    public @Nullable UUID group() {
        return this.group;
    }

    private boolean is(int flag) {
        return (this.entityData.get(DATA_STATE) & flag) != 0;
    }

    private void set(int flag, boolean on) {
        int state = this.entityData.get(DATA_STATE);
        int next = on ? state | flag : state & ~flag;
        if (next != state) {
            this.entityData.set(DATA_STATE, (byte) next);
        }
    }

    /** Er spricht für seine Leute und wartet auf eine Antwort. */
    public boolean asks() {
        return this.is(ASKS);
    }

    void asks(boolean asks) {
        if (asks != this.asks()) {
            this.set(ASKS, asks);
            this.named();
        }
    }

    void sit(boolean sits) {
        this.set(SITS, sits);
    }

    public boolean sits() {
        return this.is(SITS);
    }

    void cheer(boolean cheers) {
        this.set(CHEERS, cheers);
    }

    void work(boolean works) {
        this.set(WORKS, works);
    }

    @Override
    public String trade() {
        return this.role().trade;
    }

    @Override
    public boolean isFeminine() {
        return this.is(FEMALE);
    }

    @Override
    public boolean isWorking() {
        return this.is(WORKS);
    }

    @Override
    public @Nullable String posture() {
        return this.is(SITS) ? "sitzt_boden" : this.is(CHEERS) ? "jubelt" : null;
    }

    // =====================================================================================
    // Unterwegs
    // =====================================================================================

    /** Geh dorthin ({@code null}: bleib, wo du bist). */
    void send(@Nullable Vec3 to, double pace) {
        this.way = to;
        this.pace = pace;
        if (to != null) {
            this.sit(false);
            this.work(false);
        }
    }

    @Override
    public @Nullable Vec3 way() {
        return this.way;
    }

    @Override
    public double pace() {
        return this.pace;
    }

    /** Ist er angekommen (oder will er nirgendwohin)? */
    boolean there(double near) {
        return JourneyGoal.there(this, near);
    }

    /** Spielt dieses Kind gerade Fangen? */
    boolean plays() {
        return this.playing > 0;
    }

    /**
     * Zwei Kinder spielen Fangen: Eines läuft weg, das andere hinterher; wer gefangen ist, ist dran. Nach ein paar Runden setzen sich beide ins Gras. Den Ablauf führt immer das Kind, das gerade
     * fängt.
     */
    private static final class TagGoal extends Goal {
        private final DisplacedEntity me;
        private @Nullable DisplacedEntity friend;
        private Vec3 yard = Vec3.ZERO;
        private int rounds;
        private int pause;
        private int run;
        private int chase;
        private int time;
        private boolean catching;

        TagGoal(DisplacedEntity me) {
            this.me = me;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean ready(DisplacedEntity kid) {
            return kid.isAlive() && kid.role() == Role.CHILD && !kid.plays() && kid.there(1.6) && !kid.is(CHEERS);
        }

        @Override
        public boolean canUse() {
            if (this.me.role() != Role.CHILD || this.me.rest > 0 || !this.ready(this.me) || this.me.random.nextInt(8) != 0
                    || Math.floorMod(this.me.level().getOverworldClockTime(), 24_000L) > 11_800L && !(this.me.level().getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) {
                return false;
            }
            for (DisplacedEntity other : this.me.level().getEntitiesOfClass(DisplacedEntity.class, this.me.getBoundingBox().inflate(14.0, 4.0, 14.0))) {
                if (other != this.me && this.ready(other) && other.rest <= 0) {
                    this.friend = other;
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return this.friend != null && this.friend.isAlive() && this.rounds > 0 && this.me.there(1.6) && this.friend.there(1.6) && this.me.distanceToSqr(this.friend) < 30.0 * 30.0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.rounds = 4 + this.me.random.nextInt(4);
            this.yard = this.me.position();
            this.catching = this.me.random.nextBoolean();
            this.pause = 14;
            this.time = 0;
            this.run = 0;
            this.chase = 0;
            for (DisplacedEntity kid : new DisplacedEntity[] {this.me, this.friend}) {
                kid.way = null;
                kid.sit(false);
            }
        }

        @Override
        public void tick() {
            DisplacedEntity friend = this.friend;
            if (friend == null) {
                return;
            }
            this.me.playing = 3;
            friend.playing = 3;
            DisplacedEntity hunter = this.catching ? this.me : friend;
            DisplacedEntity hare = this.catching ? friend : this.me;
            if (this.pause > 0) {
                this.pause--;
                hunter.getLookControl().setLookAt(hare, 40.0f, 30.0f);
                hare.getLookControl().setLookAt(hunter, 40.0f, 30.0f);
                if (this.pause == 0) {
                    hare.cheer(false);
                    hunter.cheer(false);
                }
                return;
            }
            this.time++;
            if (--this.run <= 0 || hare.getNavigation().isDone()) {
                // der Hase schlägt Haken: weg vom Fänger, aber nicht vom Platz
                this.run = 16 + this.me.random.nextInt(14);
                Vec3 away = hare.position().subtract(hunter.position());
                double a = Math.atan2(away.z, away.x) + (this.me.random.nextDouble() - 0.5) * 2.2;
                Vec3 to = hare.position().add(Math.cos(a) * 7.0, 0.0, Math.sin(a) * 7.0);
                if (to.distanceToSqr(this.yard) > 11.0 * 11.0) {
                    to = this.yard.add((this.me.random.nextDouble() - 0.5) * 12.0, 0.0, (this.me.random.nextDouble() - 0.5) * 12.0);
                }
                hare.getNavigation().moveTo(to.x, hare.getY(), to.z, 0.64);
            }
            if (--this.chase <= 0) {
                this.chase = 5;
                // (nach einer Weile holt der Fänger auf, sonst liefen sie ewig)
                hunter.getNavigation().moveTo(hare, Math.min(0.90, 0.60 + this.time * 0.0016));
            }
            hunter.getLookControl().setLookAt(hare, 30.0f, 30.0f);
            if (hunter.distanceToSqr(hare) < 1.15 * 1.15) {
                hunter.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
                hare.playSound(ModSounds.humanYes(hare.isFeminine()), 0.55f, hare.getVoicePitch() + 0.1f);
                hunter.getNavigation().stop();
                hare.getNavigation().stop();
                hunter.cheer(true);
                this.catching = !this.catching;
                this.rounds--;
                this.pause = 34;
                this.time = 0;
                this.run = 0;
            } else if (this.time > 500) {
                this.rounds = 0;
            }
        }

        @Override
        public void stop() {
            for (DisplacedEntity kid : this.friend == null ? new DisplacedEntity[] {this.me} : new DisplacedEntity[] {this.me, this.friend}) {
                kid.playing = 0;
                kid.rest = 300 + kid.random.nextInt(500);
                kid.cheer(false);
                kid.getNavigation().stop();
                if (this.rounds <= 0) {
                    kid.sit(true);
                }
            }
            this.friend = null;
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.playing > 0) {
            this.playing--;
        } else if (this.rest > 0) {
            this.rest--;
        }
        if (this.isWorking() && this.tickCount % 24 == this.getId() % 24) {
            this.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
            this.playSound(net.minecraft.sounds.SoundEvents.WOOD_HIT, 0.55f, 0.85f + this.random.nextFloat() * 0.25f);
        }
        if (this.tickCount % 100 == 70 && !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) && !Refugees.knows(level, this) && !Ruins.knows(level, this)) {
            Ruins.puff(level, this);
            this.discard();
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isAlive() || player.isSecondaryUseActive() && !player.getItemInHand(hand).isEmpty()) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer server && hand == InteractionHand.MAIN_HAND) {
            this.getLookControl().setLookAt(player, 30.0f, 30.0f);
            boolean opened = switch (this.role()) {
                case REFUGEE, CHILD -> Refugees.talk(server, this);
                case ELDER, CARPENTER -> Ruins.talk(server, this);
            };
            this.playSound(opened ? ModSounds.humanYes(this.isFeminine()) : ModSounds.humanNo(this.isFeminine()), 0.8f, this.getVoicePitch());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.human(this.isFeminine()).hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.human(this.isFeminine()).death().get();
    }

    @Override
    public float getVoicePitch() {
        return (this.role() == Role.CHILD ? 1.45f : 0.94f) + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.12f;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("PersonName", this.personName);
        output.putInt("Role", this.role().ordinal());
        output.putInt("State", this.entityData.get(DATA_STATE));
        output.storeNullable("Group", UUIDUtil.CODEC, this.group);
        output.storeNullable("Way", Vec3.CODEC, this.way);
        output.putDouble("Pace", this.pace);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.personName = input.getStringOr("PersonName", "");
        this.entityData.set(DATA_ROLE, (byte) input.getIntOr("Role", 0));
        this.entityData.set(DATA_STATE, (byte) input.getIntOr("State", 0));
        Optional<UUID> mine = input.read("Group", UUIDUtil.CODEC);
        this.group = mine.orElse(null);
        this.way = input.read("Way", Vec3.CODEC).orElse(null);
        this.pace = input.getDoubleOr("Pace", 0.42);
        this.grow();
        this.named();
    }
}
