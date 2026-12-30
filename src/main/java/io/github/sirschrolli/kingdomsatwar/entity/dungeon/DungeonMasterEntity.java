package io.github.sirschrolli.kingdomsatwar.entity.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossFx;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Lessons;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Manuel der Dungeon Master (seit 3.2.8): ein hochgewachsener Spielleiter in einem langen mitternachtsvioletten Mantel mit Goldborten,
 * unter einem breitkrempigen Spitzhut, mit grauem Spitzbart, einem dicken Regelwerk an der Kette und einem leuchtenden Zwanzigseiter,
 * der über seiner Hand schwebt. Drei Gestalten hat er:
 * <ul>
 *   <li><b>am Tor</b> ({@link Mode#GATE}) – er steht vor einem Schlund, durch den noch niemand ging, und lässt einen wählen, wie schwer
 *   der Dungeon dahinter wird ({@link DungeonMastery}); unverwundbar. Entsteht der Dungeon, ist er fort; wählt jemand die höchste Stufe,
 *   verschwindet er mit einem dreckigen Lachen;</li>
 *   <li><b>am Ende</b> ({@link Mode#WAITING}) – auf der höchsten Stufe wartet er nach dem Endgegner in dessen Halle; wer ihn anspricht,
 *   fordert ihn heraus;</li>
 *   <li><b>im Kampf</b> ({@link Mode#BOSS}) – 2.600 Leben, stark, aber etwas schwächer als Schrolli der Schöpfer. Seine Künste: der
 *   <b>W20-Wurf</b> (ein springender Würfel; die Zahl entscheidet – eine 20 ist kritisch, eine 1 ein Patzer, der ihn verwundbar macht),
 *   <b>Fallen würfeln</b> (rote Linien am Boden, dann Stacheln), die <b>Zufallsbegegnung</b> (Gegner der Dungeonart), der
 *   <b>Regelbuch-Schlag</b> (ein Bebenring – darüberspringen), der <b>Spielzug</b> (er steht plötzlich hinter einem); ab drei Fünfteln
 *   seiner Kraft der <b>Fluch des Spielleiters</b> (ein kurzer Fluch für alle) und der <b>Spielleiterschirm</b> (von vorn prallt alles ab),
 *   ab einem Viertel die <b>Natürliche Zwanzig</b> (er wird schneller, seine Würfel fallen hoch).</li>
 * </ul>
 */
public class DungeonMasterEntity extends Monster implements io.github.sirschrolli.kingdomsatwar.entity.boss.PartyBoss {
    public enum Mode { GATE, WAITING, BOSS }

    public enum Attack { NONE, DIE, TRAPS, ENCOUNTER, CURSE, SLAM, MOVE, SCREEN, NAT20, MELEE, LAUGH }

    public static final float MAX_HEALTH = 2600.0f;
    public static final float MELEE_DAMAGE = 14.0f;
    public static final float SLAM_DAMAGE = 12.0f;
    public static final double SLAM_RADIUS = 7.5;
    public static final float TRAP_DAMAGE = 11.0f;
    /** So lange glühen die Linien, bevor die Stacheln kommen. */
    public static final int TRAP_WARN = 30;
    public static final float PHASE_TWO = 0.6f;
    public static final float PHASE_THREE = 0.25f;
    public static final int MAX_SUMMONS = 6;
    public static final String SUMMON_TAG = "kaw_manuel_summon";
    /** Nach einem Patzer (eine 1) ist er so lange verwundbar (Treffer zählen anderthalbfach). */
    public static final int FUMBLE_TICKS = 60;
    /** Die Natürliche Zwanzig hält so lange an. */
    public static final int RAGE_TICKS = 240;
    /** So lange ohne Herausforderer, dann gibt er auf und wartet wieder. */
    public static final int GIVE_UP = 600;
    public static final int DEATH_TICKS = 70;
    /** Wie weit er nach Herausforderern sieht. */
    public static final double RANGE = 40.0;

    static final ParticleOptions VIOLET = new DustParticleOptions(0xB07CFF, 1.4f);
    static final ParticleOptions GOLD = new DustParticleOptions(0xFFD35A, 1.2f);
    static final ParticleOptions RED = new DustParticleOptions(0xFF3A2A, 1.3f);
    static final ParticleOptions SMOKE = new DustParticleOptions(0x4A2E6A, 2.6f);

    private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(DungeonMasterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ATTACK = SynchedEntityData.defineId(DungeonMasterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RAGE = SynchedEntityData.defineId(DungeonMasterEntity.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("boss.kingdomsatwar.dungeon_master"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    // am Tor: welcher Schlund
    private @Nullable ResourceKey<Level> gateLevel;
    private @Nullable BlockPos gate;
    // am Ende und im Kampf: welcher Dungeon
    private int dungeon = -1;
    private Attack attack = Attack.NONE;
    private Attack lastAttack = Attack.NONE;
    private int attackTick;
    private int cooldown = 40;
    private int phase = 1;
    private int fumble;
    private int rage;
    private int lonely;
    private int clientAttackStart;
    private @Nullable LivingEntity victim;
    /** Fallen würfeln: die glühenden Stellen. */
    private final List<BlockPos> traps = new ArrayList<>();
    /** Zufallsbegegnung: wo die Gegner erscheinen. */
    private final List<Vec3> circles = new ArrayList<>();
    /** Regelbuch-Schlag: wen der Bebenring schon traf. */
    private final Set<UUID> struck = new HashSet<>();

    public DungeonMasterEntity(EntityType<? extends DungeonMasterEntity> type, Level level) {
        super(type, level);
        this.xpReward = 450;
        this.setPersistenceRequired();
        this.bossBar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 20.0)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0)
                .add(Attributes.ATTACK_DAMAGE, MELEE_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.95)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MODE, Mode.GATE.ordinal());
        builder.define(DATA_ATTACK, Attack.NONE.ordinal());
        builder.define(DATA_RAGE, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0f));
    }

    // =====================================================================================
    // Zustand
    // =====================================================================================

    public Mode mode() {
        int i = this.entityData.get(DATA_MODE);
        return i >= 0 && i < Mode.values().length ? Mode.values()[i] : Mode.GATE;
    }

    private void setMode(Mode mode) {
        this.entityData.set(DATA_MODE, mode.ordinal());
        this.setPermanentlyInvulnerable(mode != Mode.BOSS);
        this.bossBar.setVisible(mode == Mode.BOSS);
    }

    public Attack currentAttack() {
        int i = this.entityData.get(DATA_ATTACK);
        return i >= 0 && i < Attack.values().length ? Attack.values()[i] : Attack.NONE;
    }

    /** Die Natürliche Zwanzig (im Client: der goldene Schein). */
    public boolean raging() {
        return this.entityData.get(DATA_RAGE);
    }

    /** Wie lange der laufende Angriff schon dauert (im Client, für die Animationen). */
    public float attackTime(float partialTicks) {
        return this.tickCount - this.clientAttackStart + partialTicks;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ATTACK.equals(key)) {
            this.clientAttackStart = this.tickCount;
        }
    }

    /** Vor diesen Schlund gestellt (am Tor). */
    public void guard(ResourceKey<Level> level, BlockPos gate) {
        this.gateLevel = level;
        this.gate = gate.immutable();
        this.setMode(Mode.GATE);
    }

    public @Nullable BlockPos gate() {
        return this.gate;
    }

    /** Am Ende des Dungeons mit dieser Nummer (Stufe 3): er wartet, bis ihn jemand anspricht. */
    public void waitAtEnd(int dungeon) {
        this.dungeon = dungeon;
        this.setMode(Mode.WAITING);
    }

    public int dungeonIndex() {
        return this.dungeon;
    }

    /** Sein Auftritt in der Halle: Rauch, ein Lachen. */
    public void arrive(ServerLevel level) {
        level.sendParticles(SMOKE, this.getX(), this.getY(1.0), this.getZ(), 60, 0.6, 1.0, 0.6, 0.02);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY(0.6), this.getZ(), 40, 0.5, 0.8, 0.5, 0.05);
        laugh(level, this.position());
    }

    /** Das dreckige Lachen – seit 4.0.2 seine eigene Stimme (bis 4.0.1 das Kichern einer Hexe, tief). */
    public static void laugh(ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, ModSounds.DUNGEON_MASTER_LAUGH.get(), SoundSource.HOSTILE, 2.0f, 0.95f + level.getRandom().nextFloat() * 0.1f);
    }

    /** Fort in einer Rauchwolke (mit Lachen, wenn {@code laughing}). */
    public void vanish(ServerLevel level, boolean laughing) {
        level.sendParticles(SMOKE, this.getX(), this.getY(1.0), this.getZ(), 70, 0.6, 1.0, 0.6, 0.03);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY(0.6), this.getZ(), 50, 0.5, 0.9, 0.5, 0.08);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.0f, 0.8f);
        if (laughing) {
            laugh(level, this.position());
        }
        this.discard();
    }

    // =====================================================================================
    // Ansprechen
    // =====================================================================================

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive()) {
            return InteractionResult.PASS;
        }
        if (this.level() instanceof ServerLevel level && player instanceof ServerPlayer server) {
            switch (this.mode()) {
                case GATE -> DungeonMasterTable.open(server, this);
                case WAITING -> this.challenge(level, server);
                default -> { }
            }
        }
        return this.mode() == Mode.BOSS ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    /** Am Ende angesprochen: Das Spiel beginnt. */
    void challenge(ServerLevel level, ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon_master.no_creative").withColor(DungeonMastery.COLOR));
            return;
        }
        this.setMode(Mode.BOSS);
        this.setTarget(player);
        this.lonely = 0;
        this.phase = 1;
        this.cooldown = 30;
        this.setHealth(this.getMaxHealth());
        this.begin(Attack.LAUGH);
        laugh(level, this.position());     // (seit 4.0.9 nur sein Lachen, ohne den Illager-Magier darunter)
        level.sendParticles(VIOLET, this.getX(), this.getY(1.0), this.getZ(), 80, 1.2, 1.2, 1.2, 0.04);
        this.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.challenge"));
        DungeonWorlds.Dungeon dungeon = this.dungeon(level);
        if (dungeon != null) {
            DungeonWorlds.manuel(level, dungeon, DungeonWorlds.Mastery.FIGHTING);
        }
    }

    // =====================================================================================
    // Für Vorführungen
    // =====================================================================================

    /** Der Kampf beginnt gegen {@code target} (ohne Lachen, ohne dass er von selbst eine Kunst wählt – die gibt {@link #forceAttack} vor). */
    public void fightForShow(LivingEntity target) {
        this.setMode(Mode.BOSS);
        this.setTarget(target);
        this.lonely = 0;
        this.phase = 2;
        this.cooldown = 100000;
    }

    /** Beginnt sofort diese Kunst ({@link Attack#NONE} beendet die laufende); danach wählt er nichts von selbst. */
    public void forceAttack(Attack attack) {
        if (attack == Attack.NONE) {
            if (this.attack != Attack.NONE) {
                this.end();
            }
        } else {
            this.begin(attack);
        }
        this.cooldown = 100000;
        if (attack != Attack.NAT20) {
            this.rage = 0;
            this.entityData.set(DATA_RAGE, false);
        }
    }

    /** Ein Satz Manuels an alle in der Nähe. */
    void say(ServerLevel level, Component text) {
        Component line = Component.translatable("message.kingdomsatwar.dungeon_master.says", this.getDisplayName(), text).withColor(DungeonMastery.COLOR);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(RANGE))) {
            player.sendSystemMessage(line);
        }
    }

    private DungeonWorlds.@Nullable Dungeon dungeon(ServerLevel level) {
        return this.dungeon < 0 ? null : DungeonWorlds.of(level.getServer()).byIndex(this.dungeon);
    }

    // =====================================================================================
    // Treffer
    // =====================================================================================

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (this.mode() != Mode.BOSS || this.attack == Attack.LAUGH || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.FLY_INTO_WALL) || source.getEntity() instanceof DungeonMasterEntity
                || source.getEntity() instanceof Mob mob && mob.entityTags().contains(SUMMON_TAG)) {
            return false;
        }
        // der Spielleiterschirm: von vorn prallt alles ab, Hiebe dringen kaum durch
        if (this.attack == Attack.SCREEN && this.attackTick >= 8 && this.fromFront(source)) {
            if (source.getDirectEntity() instanceof Projectile) {
                level.sendParticles(GOLD, source.getDirectEntity().getX(), source.getDirectEntity().getY(), source.getDirectEntity().getZ(), 8, 0.2, 0.2,
                        0.2, 0.05);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 1.0f, 0.8f);
                return false;
            }
            amount *= 0.3f;
        }
        if (this.fumble > 0) {
            amount *= 1.5f;
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof Player attacker && attacker != this.getTarget() && this.random.nextInt(4) == 0) {
            this.setTarget(attacker);
        }
        return hurt;
    }

    /** Kommt der Treffer von vorn (für den Schirm)? */
    private boolean fromFront(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null) {
            return false;
        }
        Vec3 look = Vec3.directionFromRotation(0.0f, this.yBodyRot);
        Vec3 to = from.subtract(this.position()).multiply(1.0, 0.0, 1.0);
        return to.lengthSqr() > 1.0e-4 && look.dot(to.normalize()) > 0.3;
    }

    // =====================================================================================
    // Der Takt
    // =====================================================================================

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(this.raging() ? 2 : 5) == 0) {
            // der schwebende Würfel funkelt
            float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
            double x = this.getX() - Mth.cos(yaw) * 0.55 - Mth.sin(yaw) * 0.35;
            double z = this.getZ() - Mth.sin(yaw) * 0.55 + Mth.cos(yaw) * 0.35;
            this.level().addParticle(this.raging() ? GOLD : VIOLET, x, this.getY() + 1.55, z, 0.0, 0.01, 0.0);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        switch (this.mode()) {
            case GATE -> this.gateTick(level);
            case WAITING -> {
                this.getNavigation().stop();
                if (this.tickCount % 100 == 0) {
                    level.sendParticles(VIOLET, this.getX(), this.getY(1.0), this.getZ(), 10, 0.4, 0.6, 0.4, 0.01);
                }
            }
            case BOSS -> this.bossTick(level);
        }
    }

    /** Am Tor: bleibt, solange hinter seinem Schlund noch kein Dungeon steht. */
    private void gateTick(ServerLevel level) {
        this.getNavigation().stop();
        if (this.tickCount % 20 != 0) {
            return;
        }
        if (this.gate == null) {
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        ResourceKey<Level> at = this.gateLevel != null ? this.gateLevel : level.dimension();
        if (worlds.byGate(at, this.gate) != null || worlds.choice(at, this.gate) >= DungeonMastery.MAX
                || level.isLoaded(this.gate) && !level.getBlockState(this.gate).is(io.github.sirschrolli.kingdomsatwar.registry.Dungeons.DUNGEON_GATE.get())) {
            this.vanish(level, false);
            return;
        }
        // nur einer je Schlund: Steht doch ein zweiter davor (aus einer Welt, in der zwei entstanden), geht der mit der größeren
        // Kennung – leise, ohne Rauch und Lachen (beide sehen einander, und beide wählen denselben)
        BlockPos mine = this.gate;
        for (DungeonMasterEntity other : level.getEntitiesOfClass(DungeonMasterEntity.class, this.getBoundingBox().inflate(16.0),
                o -> o != this && o.isAlive() && o.mode() == Mode.GATE && mine.equals(o.gate))) {
            if (other.getUUID().compareTo(this.getUUID()) < 0) {
                this.discard();
                return;
            }
        }
        // er bleibt bei seinem Schlund
        if (this.distanceToSqr(Vec3.atBottomCenterOf(this.gate)) > 8.0 * 8.0) {
            Vec3 home = DungeonMasterTable.spotBefore(level, this.gate);
            this.teleportTo(home.x, home.y, home.z);
        }
    }

    private void bossTick(ServerLevel level) {
        if (this.fumble > 0) {
            this.fumble--;
            if (this.fumble % 5 == 0) {
                level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(1.9), this.getZ(), 4, 0.3, 0.1, 0.3, 0.0);
            }
        }
        if (this.rage > 0 && --this.rage == 0) {
            this.entityData.set(DATA_RAGE, false);
        }
        LivingEntity target = this.pickTarget(level);
        if (target == null) {
            if (++this.lonely >= GIVE_UP) {
                this.giveUp(level);
            }
            this.getNavigation().stop();
            if (this.attack != Attack.NONE) {
                this.end();
            }
            return;
        }
        this.lonely = 0;
        // die Phasen: drei Fünftel (der Schirm, Flüche), ein Viertel (Natürliche Zwanzig)
        float health = this.getHealth() / this.getMaxHealth();
        if (this.phase == 1 && health <= PHASE_TWO) {
            this.phase = 2;
            this.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.phase2"));
            this.begin(Attack.LAUGH);
            laugh(level, this.position());
        } else if (this.phase == 2 && health <= PHASE_THREE) {
            this.phase = 3;
            this.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.phase3"));
            this.begin(Attack.NAT20);
        }
        this.getLookControl().setLookAt(target, 30.0f, 30.0f);
        if (this.attack == Attack.NONE) {
            this.move(target);
            if (--this.cooldown <= 0 || Lessons.pounces(this, target)) {
                this.begin(this.choose(target));
            }
        }
        if (this.attack != Attack.NONE) {
            this.attackTick++;
            this.runAttack(level, target);
        }
    }

    /** Der Herausforderer: der zuletzt gewählte, solange er lebt und nah ist, sonst der nächste Spieler. */
    private @Nullable LivingEntity pickTarget(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target != null && valid(target) && target.distanceToSqr(this) < RANGE * RANGE) {
            return target;
        }
        Player nearest = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), RANGE, e -> e instanceof Player p && valid(p));
        this.setTarget(nearest);
        return nearest;
    }

    private static boolean valid(LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    /** Niemand mehr da: Er heilt sich, die Herbeigerufenen vergehen, und er wartet wieder. */
    private void giveUp(ServerLevel level) {
        this.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.reset"));
        this.clearSummons(level);
        this.setHealth(this.getMaxHealth());
        this.entityData.set(DATA_RAGE, false);
        this.rage = 0;
        this.fumble = 0;
        this.end();
        this.setMode(Mode.WAITING);
        DungeonWorlds.Dungeon dungeon = this.dungeon(level);
        if (dungeon != null) {
            DungeonWorlds.manuel(level, dungeon, DungeonWorlds.Mastery.WAITING);
        }
        BlockPos hall = dungeon != null ? DungeonMastery.hall(dungeon) : null;
        if (hall != null) {
            this.teleportTo(hall.getX() + 0.5, hall.getY(), hall.getZ() + 0.5);
        }
    }

    /** Laufen: nah genug für seine Künste, aber nicht zu nah (außer für den Schlag). */
    private void move(LivingEntity target) {
        double d = this.distanceTo(target);
        if (d > 9.0) {
            this.getNavigation().moveTo(target, this.rage > 0 ? 1.25 : 1.0);
        } else if (d < 2.5) {
            Vec3 away = this.position().subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize().scale(3.0).add(this.position());
            this.getNavigation().moveTo(away.x, away.y, away.z, 0.9);
        } else {
            this.getNavigation().stop();
        }
    }

    private void begin(Attack attack) {
        this.attack = attack;
        this.attackTick = 0;
        this.traps.clear();
        this.circles.clear();
        this.struck.clear();
        this.entityData.set(DATA_ATTACK, attack.ordinal());
        this.getNavigation().stop();
    }

    private void end() {
        this.lastAttack = this.attack;
        this.attack = Attack.NONE;
        this.attackTick = 0;
        this.entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
        int base = this.phase == 1 ? 34 : this.phase == 2 ? 26 : 18;
        this.cooldown = this.rage > 0 ? base / 2 : base;
    }

    /** Die nächste Kunst: nach Abstand und Phase gewichtet, nie zweimal dieselbe hintereinander. */
    private Attack choose(LivingEntity target) {
        double d = this.distanceTo(target);
        List<Attack> pool = new ArrayList<>();
        if (d <= 4.0) {
            add(pool, Attack.MELEE, 3);
            add(pool, Attack.SLAM, 3);
            add(pool, Attack.TRAPS, 1);
        } else if (d <= 13.0) {
            add(pool, Attack.DIE, 3);
            add(pool, Attack.TRAPS, 2);
            add(pool, Attack.SLAM, d <= 7.0 ? 2 : 0);
        } else {
            add(pool, Attack.MOVE, 3);
            add(pool, Attack.DIE, 2);
        }
        if (this.summons() < MAX_SUMMONS) {
            add(pool, Attack.ENCOUNTER, this.phase == 1 ? 1 : 2);
        }
        if (this.phase >= 2) {
            add(pool, Attack.CURSE, 1);
            add(pool, Attack.SCREEN, d > 4.0 ? 2 : 0);
            add(pool, Attack.MOVE, d > 8.0 ? 1 : 0);
        }
        pool.removeIf(a -> a == this.lastAttack);
        return pool.isEmpty() ? Attack.DIE : Lessons.pick(this, pool);
    }

    private static void add(List<Attack> pool, Attack attack, int weight) {
        for (int k = 0; k < weight; k++) {
            pool.add(attack);
        }
    }

    private int summons() {
        return this.level().getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(RANGE), m -> m.isAlive() && m.entityTags().contains(SUMMON_TAG))
                .size();
    }

    private void clearSummons(ServerLevel level) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(RANGE * 1.5), m -> m.entityTags().contains(SUMMON_TAG))) {
            level.sendParticles(SMOKE, mob.getX(), mob.getY(0.6), mob.getZ(), 16, 0.3, 0.5, 0.3, 0.01);
            mob.discard();
        }
    }

    private float damage(float base) {
        float phase = this.phase == 1 ? 1.0f : this.phase == 2 ? 1.1f : 1.2f;
        return base * phase * (this.rage > 0 ? 1.25f : 1.0f);
    }

    // =====================================================================================
    // Die Künste
    // =====================================================================================

    private void runAttack(ServerLevel level, LivingEntity target) {
        int t = this.attackTick;
        switch (this.attack) {
            case LAUGH -> {
                if (t % 6 == 0) {
                    level.sendParticles(VIOLET, this.getX(), this.getY(1.2), this.getZ(), 12, 0.7, 0.8, 0.7, 0.02);
                }
                if (t >= 30) {
                    this.end();
                }
            }
            case MELEE -> {
                if (t == 8 && this.distanceTo(target) < 3.6) {
                    if (target.hurtServer(level, this.damageSources().mobAttack(this), this.damage(MELEE_DAMAGE))) {
                        push(target, target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.9).add(0.0, 0.3, 0.0));
                    }
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.2f, 0.7f);
                }
                if (t >= 16) {
                    this.end();
                }
            }
            case DIE -> {
                if (t == 4) {
                    clatter(level, this.position(), 1.0f);
                }
                if (t == 16) {
                    this.throwDie(level, target, 0.0);
                    if (this.phase >= 3) {
                        this.throwDie(level, target, 3.0);
                    }
                }
                if (t >= 28) {
                    this.end();
                }
            }
            case TRAPS -> this.traps(level, target, t);
            case ENCOUNTER -> this.encounter(level, target, t);
            case CURSE -> {
                if (t == 4) {
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.HOSTILE, 2.0f, 0.8f);
                }
                if (t % 4 == 0 && t < 26) {
                    level.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY(1.6), this.getZ(), 20, 0.6, 0.4, 0.6, 0.6);
                }
                if (t == 26) {
                    this.curse(level);
                }
                if (t >= 38) {
                    this.end();
                }
            }
            case SLAM -> this.slam(level, t);
            case MOVE -> {
                if (t == 6) {
                    this.step(level, target);
                }
                if (t == 12 && this.distanceTo(target) < 3.8) {
                    target.hurtServer(level, this.damageSources().mobAttack(this), this.damage(MELEE_DAMAGE * 0.6f));
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.2f, 0.8f);
                }
                if (t >= 20) {
                    this.end();
                }
            }
            case SCREEN -> {
                if (t == 8) {
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.HOSTILE, 2.0f, 0.6f);
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, 1.5f, 0.7f);
                }
                if (t > 12 && t % 32 == 0) {
                    this.throwDie(level, target, 0.0);
                }
                if (t >= 120) {
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.HOSTILE, 2.0f, 0.6f);
                    this.end();
                }
            }
            case NAT20 -> {
                if (t == 4) {
                    clatter(level, this.position().add(0.0, 2.6, 0.0), 1.4f);
                }
                if (t == 20) {
                    this.rage = RAGE_TICKS;
                    this.entityData.set(DATA_RAGE, true);
                    level.sendParticles(GOLD, this.getX(), this.getY(1.2), this.getZ(), 90, 1.0, 1.2, 1.0, 0.08);
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.HOSTILE, 2.0f, 0.6f);
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TOTEM_USE, SoundSource.HOSTILE, 0.8f, 1.4f);
                    this.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.nat20"));
                }
                if (t >= 30) {
                    this.end();
                }
            }
            default -> this.end();
        }
    }

    /** Das Klackern von Würfeln. */
    static void clatter(ServerLevel level, Vec3 at, float volume) {
        for (int k = 0; k < 3; k++) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BONE_BLOCK_HIT, SoundSource.HOSTILE, volume, 1.4f + k * 0.15f);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.DECORATED_POT_INSERT, SoundSource.HOSTILE, volume, 1.6f);
    }

    /** Der W20-Wurf: ein Würfel im Bogen zum Ziel (oder etwas daneben). */
    private void throwDie(ServerLevel level, LivingEntity target, double spread) {
        MasterDieEntity die = ModEntities.MASTER_DIE.get().create(level, EntitySpawnReason.TRIGGERED);
        if (die == null) {
            return;
        }
        Vec3 from = this.position().add(0.0, 2.0, 0.0);
        Vec3 to = target.position().add(target.getDeltaMovement().scale(10.0))
                .add((this.random.nextDouble() - 0.5) * 2.0 * spread, 0.0, (this.random.nextDouble() - 0.5) * 2.0 * spread);
        die.launch(this, from, to, this.rage > 0);
        level.addFreshEntity(die);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.HOSTILE, 1.4f, 0.5f);
    }

    /** Was ein Würfel zeigt, bekommt sein Werfer zu spüren: eine 1 macht ihn verwundbar. */
    void fumbled(ServerLevel level) {
        this.fumble = FUMBLE_TICKS;
        this.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.fumble"));
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.DUNGEON_MASTER.hurt().get(), SoundSource.HOSTILE, 1.5f, 0.9f);
    }

    /** Fallen würfeln: drei Linien vom Ziel aus quer durch die Halle glühen rot, dann schnellen Stacheln aus ihnen. */
    private void traps(ServerLevel level, LivingEntity target, int t) {
        if (t == 8) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.HOSTILE, 1.6f, 0.8f);
            double base = this.random.nextDouble() * Math.PI;
            int lines = this.phase >= 2 ? 4 : 3;
            for (int k = 0; k < lines; k++) {
                double a = base + k * Math.PI / lines;
                Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
                for (int s = -9; s <= 9; s++) {
                    BlockPos pos = BlockPos.containing(target.position().add(dir.scale(s)));
                    BlockPos ground = this.floorAt(level, pos);
                    if (ground != null && !this.traps.contains(ground)) {
                        this.traps.add(ground);
                    }
                }
            }
        }
        if (t > 8 && t < 8 + TRAP_WARN && t % 4 == 0) {
            // (eng um die Mitte jedes Blocks: so lesen sich die Linien als Linien – und man sieht genau, wohin man nicht treten darf)
            for (BlockPos pos : this.traps) {
                level.sendParticles(RED, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 2, 0.1, 0.0, 0.1, 0.0);
            }
        }
        if (t == 8 + TRAP_WARN) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 1.6f, 0.6f);
            Set<LivingEntity> hit = new HashSet<>();
            for (BlockPos pos : this.traps) {
                level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 3, 0.15, 0.4, 0.15, 0.25);
                level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                        net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                        2, 0.1, 0.3, 0.1, 0.0);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.15, 0.0, 0.15).expandTowards(0.0, 1.6,
                        0.0), this::hittable)) {
                    hit.add(victim);
                }
            }
            for (LivingEntity victim : hit) {
                if (victim.hurtServer(level, this.damageSources().indirectMagic(this, this), this.damage(TRAP_DAMAGE))) {
                    push(victim, new Vec3(0.0, 0.55, 0.0));
                }
            }
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.6f, 1.6f);
        }
        if (t >= 8 + TRAP_WARN + 10) {
            this.end();
        }
    }

    /** Der Boden unter dieser Stelle (der erste feste Block nach unten, höchstens drei tief) – oder {@code null}. */
    private @Nullable BlockPos floorAt(ServerLevel level, BlockPos pos) {
        for (int dy = 1; dy >= -3; dy--) {
            BlockPos at = pos.above(dy);
            if (level.getBlockState(at).isAir() && !level.getBlockState(at.below()).isAir() && !level.getBlockState(at.below()).liquid()) {
                return at;
            }
        }
        return null;
    }

    /** Wen seine Künste treffen: Spieler (nicht im Kreativ- oder Zuschauermodus), nicht ihn, nicht seine Herbeigerufenen. */
    boolean hittable(LivingEntity entity) {
        if (entity == this || !entity.isAlive() || entity instanceof DungeonMasterEntity || entity.entityTags().contains(SUMMON_TAG)) {
            return false;
        }
        return entity instanceof Player player ? !player.isCreative() && !player.isSpectator() : !(entity instanceof Mob);
    }

    /** Die Zufallsbegegnung: Kreise aus Rauch, dann stehen Gegner der Dungeonart darin. */
    private void encounter(ServerLevel level, LivingEntity target, int t) {
        if (t == 4) {
            int count = Math.min(MAX_SUMMONS - this.summons(), this.phase == 1 ? 2 : 3);
            for (int k = 0; k < count; k++) {
                double a = this.random.nextDouble() * Math.PI * 2.0;
                Vec3 at = target.position().add(Math.cos(a) * 5.0, 0.0, Math.sin(a) * 5.0);
                BlockPos ground = this.floorAt(level, BlockPos.containing(at));
                if (ground != null) {
                    this.circles.add(Vec3.atBottomCenterOf(ground));
                }
            }
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.DUNGEON_MASTER_CHANT.get(), SoundSource.HOSTILE, 1.6f, 1.0f);
        }
        if (t > 4 && t < 30 && t % 3 == 0) {
            for (Vec3 c : this.circles) {
                BossFx.ring(level, VIOLET, c, 1.0, 10, 0.1);
            }
        }
        if (t == 30) {
            DungeonTheme theme = this.theme(level);
            for (Vec3 c : this.circles) {
                EntityType<? extends Mob> type = DungeonFurnisher.monster(theme, this.random);
                Mob mob = type.create(level, EntitySpawnReason.MOB_SUMMONED);
                if (mob == null) {
                    continue;
                }
                mob.snapTo(c.x, c.y, c.z, this.random.nextFloat() * 360.0f, 0.0f);
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(c)), EntitySpawnReason.MOB_SUMMONED, null);
                mob.addTag(SUMMON_TAG);
                mob.setTarget(target);
                level.addFreshEntity(mob);
                level.sendParticles(SMOKE, c.x, c.y + 0.6, c.z, 24, 0.3, 0.6, 0.3, 0.02);
            }
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.DUNGEON_MASTER_CAST.get(), SoundSource.HOSTILE, 1.6f, 1.0f);
        }
        if (t >= 38) {
            this.end();
        }
    }

    private DungeonTheme theme(ServerLevel level) {
        DungeonTheme theme = DungeonTheme.of(level.dimension());
        if (theme != null) {
            return theme;
        }
        DungeonWorlds.Dungeon dungeon = this.dungeon(level);
        return dungeon != null ? dungeon.theme() : DungeonTheme.CRYPT;
    }

    /** Die Flüche, die Manuel würfeln kann (kurz, für alle in der Halle). */
    private static final DungeonBane[] CURSES = {DungeonBane.LEADEN_LIMBS, DungeonBane.FEEBLE, DungeonBane.ETERNAL_NIGHT, DungeonBane.WOLF_HUNGER,
            DungeonBane.LAME_ARMS, DungeonBane.SPOILED_POTIONS};

    /** Der Fluch des Spielleiters: Er würfelt einen Fluch, der alle in der Halle für zehn Sekunden trifft. */
    private void curse(ServerLevel level) {
        DungeonBane bane = CURSES[this.random.nextInt(CURSES.length)];
        clatter(level, this.position(), 1.2f);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.DUNGEON_MASTER_CAST.get(), SoundSource.HOSTILE, 1.8f, 0.95f);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(RANGE * 0.8), this::hittable)) {
            int ticks = 200;
            switch (bane) {
                case LEADEN_LIMBS -> player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 1));
                case FEEBLE -> player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1));
                case ETERNAL_NIGHT -> player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, ticks, 0));
                case WOLF_HUNGER -> player.addEffect(new MobEffectInstance(MobEffects.HUNGER, ticks, 2));
                case LAME_ARMS -> player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, ticks, 1));
                default -> player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, ticks / 2, 0));
            }
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon_master.curse", bane.title()));
            level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY(1.0), player.getZ(), 16, 0.3, 0.5, 0.3, 0.05);
        }
    }

    /** Der Regelbuch-Schlag: das Buch hoch über dem Kopf, dann auf den Boden – ein Bebenring läuft hinaus (wer springt, entgeht ihm). */
    private void slam(ServerLevel level, int t) {
        if (t < 16 && t % 4 == 0) {
            BossFx.warnDisc(level, RED, this.position().add(0.0, 0.1, 0.0), SLAM_RADIUS, 30);
        }
        if (t == 16) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.6f, 0.5f);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8f, 1.2f);
            BossFx.groundDust(level, this.position(), 2.0, 30);
        }
        if (t >= 16 && t <= 30) {
            double r = 1.0 + (t - 16) / 14.0 * (SLAM_RADIUS - 1.0);
            BossFx.ring(level, ParticleTypes.CLOUD, this.position(), r, (int) (r * 8), 0.15);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(r + 0.5, 1.5, r + 0.5), this::hittable)) {
                double d = Math.sqrt(victim.distanceToSqr(this.getX(), victim.getY(), this.getZ()));
                if (Math.abs(d - r) > 0.9 || !victim.onGround() || this.struck.contains(victim.getUUID())) {
                    continue;
                }
                this.struck.add(victim.getUUID());
                if (victim.hurtServer(level, this.damageSources().mobAttack(this), this.damage(SLAM_DAMAGE))) {
                    push(victim, victim.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.8).add(0.0, 0.45, 0.0));
                }
            }
        }
        if (t >= 36) {
            this.end();
        }
    }

    /** Der Spielzug: hinter das Ziel, in einer Rauchwolke. */
    private void step(ServerLevel level, LivingEntity target) {
        Vec3 behind = target.position().subtract(target.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().scale(2.2));
        BlockPos ground = this.floorAt(level, BlockPos.containing(behind));
        if (ground == null) {
            return;
        }
        level.sendParticles(SMOKE, this.getX(), this.getY(1.0), this.getZ(), 40, 0.5, 0.9, 0.5, 0.02);
        this.teleportTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5);
        level.sendParticles(SMOKE, this.getX(), this.getY(1.0), this.getZ(), 40, 0.5, 0.9, 0.5, 0.02);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.4f, 0.9f);
        this.lookAt(target, 360.0f, 360.0f);
    }

    static void push(LivingEntity victim, Vec3 motion) {
        victim.push(motion.x, motion.y, motion.z);
        victim.needsSync = true;
    }

    // =====================================================================================
    // Bossleiste, Tod, Laden
    // =====================================================================================

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars.seen(this.bossBar, this, player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.clearSummons(level);
            this.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.defeated"));
            DungeonWorlds.Dungeon dungeon = this.dungeon(level);
            if (dungeon != null) {
                DungeonWorlds.manuel(level, dungeon, DungeonWorlds.Mastery.BEATEN);
            }
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(RANGE))) {
                io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/dungeon_master");
            }
        }
    }

    /** Er sinkt auf ein Knie, verneigt sich – und vergeht in violettem Rauch. */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel level) {
            if (this.deathTime % 5 == 0) {
                level.sendParticles(VIOLET, this.getX(), this.getY(1.0), this.getZ(), 8, 0.5, 0.8, 0.5, 0.02);
            }
            if (this.deathTime == 30) {
                clatter(level, this.position(), 1.0f);
            }
            if (this.deathTime >= DEATH_TICKS && !this.isRemoved()) {
                level.sendParticles(SMOKE, this.getX(), this.getY(1.0), this.getZ(), 80, 0.7, 1.0, 0.7, 0.03);
                level.sendParticles(GOLD, this.getX(), this.getY(1.0), this.getZ(), 40, 0.7, 1.0, 0.7, 0.05);
                this.bossBar.removeAllPlayers();
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        this.bossBar.removeAllPlayers();
    }

    @Override
    public boolean isPushable() {
        return this.mode() == Mode.BOSS;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return false;
    }

    @Override
    public void checkDespawn() {
        // er geht nie von selbst (auch nicht auf „Friedlich“)
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean scalesWithParty() {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Mode", this.mode().ordinal());
        if (this.gate != null) {
            output.putLong("Gate", this.gate.asLong());
        }
        if (this.gateLevel != null) {
            output.putString("GateLevel", this.gateLevel.identifier().toString());
        }
        output.putInt("Dungeon", this.dungeon);
        output.putInt("Phase", this.phase);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        int mode = input.getIntOr("Mode", 0);
        input.getLong("Gate").ifPresent(g -> this.gate = BlockPos.of(g));
        input.getString("GateLevel").ifPresent(id -> this.gateLevel = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.Identifier.parse(id)));
        this.dungeon = input.getIntOr("Dungeon", -1);
        this.phase = input.getIntOr("Phase", 1);
        // (mitten im Kampf geladen: er wartet wieder – wer ihn anspricht, beginnt von vorn)
        Mode loaded = mode >= 0 && mode < Mode.values().length ? Mode.values()[mode] : Mode.GATE;
        this.setMode(loaded == Mode.BOSS ? Mode.WAITING : loaded);
        if (loaded == Mode.BOSS) {
            this.setHealth(this.getMaxHealth());
            this.phase = 1;
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.mode() == Mode.BOSS ? ModSounds.DUNGEON_MASTER.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.DUNGEON_MASTER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.DUNGEON_MASTER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.97f + this.random.nextFloat() * 0.06f;
    }
}
