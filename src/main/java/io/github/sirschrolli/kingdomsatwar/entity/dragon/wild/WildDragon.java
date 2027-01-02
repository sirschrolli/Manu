package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Collector;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Stealth;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DragonWilds;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was einen wilden Drachen ausmacht (seit 2.0). Er schläft auf seinem Gold: Wer geduckt schleicht, kommt an ihm vorbei, wer rennt, gräbt oder über die Münzen
 * stapft, weckt ihn. Wach verteidigt er seinen Hort am Boden und aus der Luft – dann packt er ab und zu jemanden mit den Klauen, trägt ihn hoch und lässt ihn
 * fallen. Morgens und abends kreist er über seinem Felsen und holt sich Vieh.
 *
 * <p>Seine Kämpfe führt {@code DragonEntity.FightGoal}, sein Leben dazwischen {@link WildLifeGoal}.
 */
public final class WildDragon {
    /** Was ein Drache ist, der keinem Spieler gehört (Schalter, auf jeden Bildschirm übertragen). */
    public static final int WILD = 1;
    public static final int MOUNT = 2;
    public static final int ASLEEP = 4;
    public static final int GRIPS = 8;

    /** Weiter als so weit von seinem Hort verfolgt er niemanden. */
    static final double LEASH = 76.0;
    /** So weit sieht er vom Nest aus, so weit im Flug. */
    private static final double SEES = 26.0;
    private static final double SEES_FLYING = 44.0;
    /** Drachen anderer duldet er in diesem Umkreis nicht. */
    private static final double REALM = 60.0;
    /** Ist so weit niemand mehr da, vergeht er (sein Hort ruft ihn wieder). */
    private static final double FAR = 176.0;
    private static final Identifier VIGOR = KingdomsAtWar.id("wild_vigor");
    /** Ab diesem Rest seines Lebens kämpft er wütender. */
    public static final float FURY = 0.3f;
    public static final float ANGRY = 0.6f;

    /** Was er gerade vorhat, wenn er nicht kämpft. */
    public enum Mood {
        /** daheim: steht im Nest oder schläft */
        NEST,
        /** kreist über seinem Felsen */
        PATROL,
        /** hat ein Tier im Auge */
        HUNT,
        /** auf dem Weg zurück ins Nest */
        HOME,
        /** fliegt davon und kommt nicht wieder */
        LEAVE
    }

    private final DragonEntity dragon;
    private @Nullable ServerBossEvent bar;
    private @Nullable BlockPos core;
    private @Nullable BlockPos nest;
    private float faces;
    private Mood mood = Mood.NEST;
    int moodTicks;
    /** Wie unruhig er schläft (0 bis 100; dann ist er wach). */
    private float stir;
    private boolean growled;
    /** In wie vielen Ticks er brüllt, und auf wen er dann losgeht. */
    private int roarIn;
    private @Nullable LivingEntity wakes;
    /** So viele Ticks ist nichts mehr geschehen. */
    private int quiet = 1000;
    private int alone;
    /** Wie lange er im Kampf schon am Boden ist, und ab wann er wieder jemanden packt. */
    private int grounded;
    private int gripReady = 300;
    private int rises = 260;
    private @Nullable LivingEntity prey;
    /** Wohin er davonfliegt. */
    private @Nullable Vec3 away;
    /** Auf Raubzug: der Ort, der Heimweg, und wie viel seines Lebens er mitbrachte. */
    private @Nullable BlockPos raid;
    private @Nullable Vec3 way;
    private float brought;
    /** So lange sitzt schon niemand mehr im Sattel. */
    private int masterless;
    /** Wer ihm wehgetan hat (für den Ruhm danach). */
    private final Set<UUID> foes = new HashSet<>();

    public WildDragon(DragonEntity dragon) {
        this.dragon = dragon;
    }

    // =====================================================================================
    // Werden
    // =====================================================================================

    /** Ruft den Herrn dieses Horts: Er liegt im Nest und schläft. */
    static @Nullable DragonEntity wake(ServerLevel level, WildLairs.Lair lair, BlockPos nest, float faces) {
        DragonEntity dragon = create(level, lair.breed, lair.elder ? DragonStage.ELDER : DragonStage.ADULT, lair.dragon, lair.health);
        if (dragon == null) {
            return null;
        }
        WildDragon wild = dragon.wild();
        wild.core = lair.core;
        wild.nest = nest.immutable();
        wild.faces = faces;
        BlockState under = level.getBlockState(nest.below());
        double y = nest.getY() + (under.getBlock() instanceof CoinPileBlock ? under.getValue(CoinPileBlock.LAYERS) / 8.0 - 1.125 : 0.0);
        dragon.snapTo(nest.getX() + 0.5, y, nest.getZ() + 0.5, faces, 0.0f);
        dragon.yBodyRot = faces;
        dragon.yHeadRot = faces;
        wild.lieDown();
        level.addFreshEntity(dragon);
        return dragon;
    }

    /** Ein wilder Drache ohne Hort in der Nähe: auf Raubzug, ein Rivale (noch nicht in der Welt). */
    public static @Nullable DragonEntity create(ServerLevel level, DragonBreed breed, DragonStage stage, UUID id, float share) {
        DragonEntity dragon = ModEntities.dragonType(breed).create(level, EntitySpawnReason.STRUCTURE);
        if (dragon == null) {
            return null;
        }
        dragon.setUUID(id);
        dragon.applyStage(stage, false);
        dragon.wild().become(WILD);
        dragon.setCustomName(WildNames.of(breed, id));
        dragon.setHealth(Math.max(1.0f, dragon.getMaxHealth() * Mth.clamp(share, 0.05f, 1.0f)));
        return dragon;
    }

    /** Ab jetzt ist er wild ({@link #WILD}) oder trägt einen Reiter der Reiche ({@link #MOUNT}): stärker als ein zahmer. */
    public void become(int kind) {
        this.dragon.feral(kind);
        boolean wild = (kind & WILD) != 0;
        vigor(Attributes.MAX_HEALTH, wild ? 1.4 : 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        vigor(Attributes.ATTACK_DAMAGE, wild ? 0.12 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        vigor(Attributes.ARMOR, wild ? 2.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
        vigor(Attributes.KNOCKBACK_RESISTANCE, 0.5, AttributeModifier.Operation.ADD_VALUE);
        this.dragon.setHealth(this.dragon.getMaxHealth());
    }

    private void vigor(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = this.dragon.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(VIGOR);
            if (amount != 0.0) {
                instance.addTransientModifier(new AttributeModifier(VIGOR, amount, operation));
            }
        }
    }

    public @Nullable BlockPos nest() {
        return this.nest;
    }

    public float faces() {
        return this.faces;
    }

    public Mood mood() {
        return this.mood;
    }

    public void mood(Mood mood) {
        this.mood = mood;
        this.moodTicks = 0;
    }

    @Nullable LivingEntity prey() {
        return this.prey;
    }

    void prey(@Nullable LivingEntity prey) {
        this.prey = prey;
    }

    public @Nullable Vec3 away() {
        return this.away;
    }

    /** Er gibt auf und fliegt davon, in diese Richtung. */
    public void leave(Vec3 to) {
        this.away = to;
        this.dragon.recall();
        this.mood(Mood.LEAVE);
        this.dragon.roar();
    }

    // =====================================================================================
    // Der Kampf ums Revier
    // =====================================================================================

    /** Ein Rivale kommt vom Rand des Himmels und fordert den Herrn dieses Felsens heraus. */
    public static @Nullable DragonEntity challenge(ServerLevel level, DragonEntity lord) {
        BlockPos nest = lord.wild().nest;
        if (nest == null) {
            return null;
        }
        double angle = lord.getRandom().nextDouble() * Math.PI * 2.0;
        double far = 84.0;
        while (far > 40.0 && !level.isPositionEntityTicking(BlockPos.containing(nest.getX() + Math.cos(angle) * far, nest.getY(), nest.getZ() + Math.sin(angle) * far))) {
            far -= 11.0;
        }
        DragonEntity rival = create(level, lord.getBreed(), lord.getRandom().nextInt(3) == 0 ? DragonStage.ELDER : DragonStage.ADULT,
                new UUID(lord.getRandom().nextLong(), lord.getRandom().nextLong()), 1.0f);
        if (rival == null) {
            return null;
        }
        double x = nest.getX() + 0.5 + Math.cos(angle) * far;
        double z = nest.getZ() + 0.5 + Math.sin(angle) * far;
        double y = Math.max(nest.getY() + 24.0, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) + 16.0);
        float yaw = (float) (Mth.atan2(-Math.sin(angle), -Math.cos(angle)) * Mth.RAD_TO_DEG) - 90.0f;
        rival.snapTo(x, y, z, yaw, 0.0f);
        rival.yBodyRot = yaw;
        rival.yHeadRot = yaw;
        level.addFreshEntity(rival);
        rival.setFlying(true);
        if (!lord.isFlying()) {
            lord.takeOff();
        }
        rival.setTarget(lord);
        lord.setTarget(rival);
        rival.roar();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(lord) < 128.0 * 128.0) {
                io.github.sirschrolli.kingdomsatwar.world.Tidings.overlay(player, Component.translatable("message.kingdomsatwar.wild_rival", rival.getDisplayName(), lord.getDisplayName()).withStyle(ChatFormatting.GOLD));
            }
        }
        return rival;
    }

    /** Der andere war stärker: Er räumt das Feld – und, wenn es seins war, auch sein Nest. */
    private void yield(ServerLevel level, DragonEntity winner) {
        if (this.nest != null && this.core != null) {
            WildDragon next = winner.wild();
            WildLairs.Lair lair = WildLairs.of(level).at(this.core);
            next.core = this.core;
            next.nest = this.nest;
            next.faces = this.faces;
            next.mood(Mood.HOME);
            if (lair != null) {
                lair.dragon = winner.getUUID();
                lair.elder = winner.getStage() == DragonStage.ELDER;
                lair.health = winner.getHealth() / winner.getMaxHealth();
                lair.since = level.getGameTime();
                WildLairs.changed(level);
            }
            this.core = null;
            this.nest = null;
        }
        winner.setTarget(null);
        winner.roar();
        this.flee();
    }

    // =====================================================================================
    // Raubzug (siehe WildRaids)
    // =====================================================================================

    /** Er fällt über diesen Ort her; danach geht es dorthin zurück, woher er kam. */
    void raid(BlockPos center, Vec3 way) {
        this.raid = center.immutable();
        this.way = way;
        this.brought = this.dragon.getHealth();
        this.quiet = 0;
    }

    /** Hat er jetzt für niemanden mehr einen Blick (er holt sich seine Beute oder fliegt davon)? */
    public boolean stubborn() {
        return this.mood == Mood.LEAVE || this.raid != null && !this.dragon.onWarOrder();
    }

    /** Genug gekreist: Er holt sich noch ein Tier und fliegt heim. */
    private void plunder(ServerLevel level) {
        this.dragon.setTarget(null);
        LivingEntity loot = this.raid == null ? null : WildLifeGoal.livestock(level, this.dragon, Vec3.atCenterOf(this.raid), 44.0);
        if (loot != null && !this.dragon.grips()) {
            this.prey = loot;
            this.mood(Mood.HUNT);
        } else {
            this.flee();
        }
    }

    void flee() {
        this.leave(this.way != null ? this.way : this.dragon.position().add(Vec3.directionFromRotation(0.0f, this.dragon.getYRot()).scale(220.0)));
    }

    /** Es reicht ihm: Er lässt Schuppen und Beute fallen und fliegt davon. */
    private void repelled(ServerLevel level) {
        BlockPos center = this.raid;
        this.raid = null;
        this.release();
        this.dragon.spawnAtLocation(level, new ItemStack(ModItems.DRAGON_SCALES.get(this.dragon.getDragonType()).get(), 3 + this.dragon.getRandom().nextInt(4)));
        this.flee();
        if (center != null) {
            WildRaids.repelled(level, this.dragon, center, this.foes);
        }
    }

    // =====================================================================================
    // Schlaf
    // =====================================================================================

    public void lieDown() {
        this.dragon.feral(this.dragon.feral() | ASLEEP);
        this.dragon.setInSittingPose(true);
        this.dragon.setTarget(null);
        this.dragon.getNavigation().stop();
        this.dragon.setFlying(false);
        this.mood(Mood.NEST);
        this.stir = 0.0f;
        this.growled = false;
    }

    /** Wie fest er schläft: Der Träge hört wenig, der Wachsame viel. */
    private float ears() {
        return switch (this.dragon.character()) {
            case LAZY -> 0.7f;
            case WATCHFUL -> 1.4f;
            default -> 1.0f;
        } * (this.dragon.level().isRaining() ? 0.8f : 1.0f);
    }

    public float stir() {
        return this.stir;
    }

    /** Zweimal je Sekunde: Wer ist ihm so nah, dass er es spürt? */
    private void tickSleep(ServerLevel level) {
        if (this.dragon.tickCount % 90 == 0) {
            this.dragon.playSound(ModSounds.dragon(this.dragon.getDragonType()).ambient(), 0.8f, 0.55f);        // (er schnarcht)
        }
        if (this.dragon.tickCount % 10 != 0) {
            return;
        }
        float more = 0.0f;
        ServerPlayer who = null;
        for (ServerPlayer player : level.players()) {
            if (!fair(player) || player.distanceToSqr(this.dragon) > 24.0 * 24.0) {
                continue;
            }
            boolean low = player.isCrouching() || player.isVisuallyCrawling();
            boolean moves = player.getKnownMovement().horizontalDistanceSqr() > 1.0e-3;
            double gap = Math.sqrt(this.dragon.getBoundingBox().inflate(1.2 * this.dragon.size(), 0.5, 1.2 * this.dragon.size()).distanceToSqr(player.position()));
            float add = 0.0f;
            if (moves && onGold(level, player)) {
                add += low ? 5.0f : 20.0f;
            }
            if (gap < 0.4) {
                add += low ? 7.0f : 26.0f;
            } else if (gap < 3.0 && !low) {
                add += 8.0f;
            }
            if (gap < 7.0 && Stealth.carriesLight(player)) {
                add += 2.0f;
            }
            if (add > 0.0f) {
                more += add;
                who = player;
            }
        }
        if (who != null) {
            this.disturb(level, who, more);
        } else {
            this.stir = Math.max(0.0f, this.stir - 3.0f);
            if (this.stir < 12.0f) {
                this.growled = false;
            }
        }
    }

    static boolean onGold(ServerLevel level, Player player) {
        BlockPos at = player.blockPosition();
        return level.getBlockState(at).is(DragonWilds.COIN_PILE.get()) || player.onGround() && level.getBlockState(at.below()).is(DragonWilds.COIN_PILE.get());
    }

    /** Ein Geräusch dieses Spielers ({@code loud}: so viele Blöcke weit hört man es): Schläft in der Nähe ein Drache, wird er unruhig. */
    public static void noise(ServerLevel level, ServerPlayer player, Vec3 at, float loud) {
        if (loud <= 0.0f || !fair(player)) {
            return;
        }
        WildLairs.Lair lair = WildLairs.of(level).nearest(BlockPos.containing(at), 40.0);
        if (lair == null || !(level.getEntity(lair.dragon) instanceof DragonEntity dragon) || !dragon.isAsleep()) {
            return;
        }
        WildDragon wild = dragon.wild();
        double reach = loud * 1.5 * wild.ears();
        double far = dragon.getBoundingBox().inflate(1.5).getCenter().distanceTo(at) - 2.0 * dragon.size();
        if (far < reach) {
            wild.disturb(level, player, 5.0f + 30.0f * (float) (1.0 - Math.max(0.0, far) / reach) * Math.min(1.6f, loud / 10.0f));
        }
    }

    /** Er wird um {@code more} unruhiger; ab 40 knurrt er im Schlaf, bei 100 schlägt er die Augen auf. */
    public void disturb(ServerLevel level, ServerPlayer who, float more) {
        if (!this.dragon.isAsleep()) {
            return;
        }
        this.stir += more * this.ears();
        if (this.stir >= 100.0f) {
            this.awake(level, who);
        } else if (this.stir >= 40.0f && !this.growled) {
            this.growled = true;
            this.dragon.playSound(ModSounds.dragon(this.dragon.getDragonType()).hurt(), 0.7f, 0.5f);
            this.tell(level, Component.translatable("message.kingdomsatwar.wild_stirs", this.dragon.getDisplayName()).withStyle(ChatFormatting.YELLOW), 32.0);
        }
    }

    /** Er ist wach – und wütend auf {@code by}. */
    public void awake(ServerLevel level, @Nullable LivingEntity by) {
        if (this.dragon.isAsleep()) {
            this.dragon.feral(this.dragon.feral() & ~ASLEEP);
            this.dragon.setInSittingPose(false);
            this.tell(level, Component.translatable("message.kingdomsatwar.wild_wakes", this.dragon.getDisplayName()).withStyle(ChatFormatting.RED), 64.0);
            this.roarIn = 14;
            this.wakes = by;
        } else if (by != null && this.dragon.getTarget() == null) {
            this.dragon.setTarget(by);
        }
        this.quiet = 0;
        this.stir = 0.0f;
        this.mood(Mood.NEST);
    }

    /** Sein Ei ist fort. */
    void robbed(@Nullable Player thief) {
        if (this.dragon.level() instanceof ServerLevel level) {
            this.awake(level, thief != null && fair(thief) ? thief : null);
            if (thief instanceof ServerPlayer player) {
                Collector.give(player, "dragons/egg_thief");
            }
        }
    }

    // =====================================================================================
    // Takt
    // =====================================================================================

    /** Ist das ein Spieler, um den er sich schert? (Auf „Friedlich“ lässt er sie alle in Ruhe.) */
    public static boolean fair(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && player.level().getDifficulty() != Difficulty.PEACEFUL;
    }

    public void tick(ServerLevel level) {
        if (!this.dragon.isFeral() || !this.dragon.isAlive()) {
            return;
        }
        this.moodTicks++;
        this.quiet++;
        if (this.gripReady > 0) {
            this.gripReady--;
        }
        if (this.dragon.grips() && !this.dragon.isVehicle()) {
            this.dragon.feral(this.dragon.feral() & ~GRIPS);                                  // (losgerissen)
        }
        if (this.dragon.tickCount % 20 == 0) {
            this.second(level);
            if (this.dragon.isRemoved()) {
                return;
            }
        }
        if (this.dragon.isAsleep()) {
            this.tickSleep(level);
            return;
        }
        if (this.dragon.isMount()) {
            this.serve(level);
            return;
        }
        if (this.roarIn > 0 && --this.roarIn == 0) {
            this.dragon.roar();
            if (this.wakes != null && this.wakes.isAlive()) {
                this.dragon.setTarget(this.wakes);
            }
            this.wakes = null;
        }
        if (this.raid != null && !this.dragon.onWarOrder() && this.mood != Mood.HUNT && this.mood != Mood.LEAVE) {
            this.plunder(level);
        }
        LivingEntity target = this.dragon.getTarget();
        if (target != null) {
            this.quiet = 0;
            this.alone = 0;
            this.grounded = this.dragon.isFlying() ? 0 : this.grounded + 1;
            if (this.nest != null && !this.dragon.onWarOrder() && horizontal(target.position(), this.nest) > LEASH) {
                this.dragon.setTarget(null);
                this.mood(Mood.HOME);
            }
        } else if (this.dragon.isWild() && this.roarIn == 0 && this.dragon.tickCount % 10 == 0 && !this.stubborn() && !this.dragon.onWarOrder()) {
            this.watch(level);
        }
        this.showBar(level);
    }

    /** Der Drache eines Reiters: Er stößt dort herab, wo dessen Gegner stehen; ist niemand mehr im Sattel, fliegt er davon. */
    private void serve(ServerLevel level) {
        if (!(this.dragon.getFirstPassenger() instanceof RealmWarriorEntity rider) || !rider.isAlive()) {
            if (++this.masterless > 30 && this.mood != Mood.LEAVE) {
                this.flee();
            }
            return;
        }
        this.masterless = 0;
        if (this.mood == Mood.LEAVE || this.dragon.tickCount % 40 != 5) {
            return;
        }
        LivingEntity target = rider.getTarget();
        BlockPos at = target != null ? target.blockPosition() : rider.raidGoal() != null ? rider.raidGoal() : rider.blockPosition();
        BlockPos now = this.dragon.strikePos();
        if (now == null || !now.closerThan(at, 14.0)) {
            this.dragon.orderStrike(at, 38.0, 20 * 90);
        }
    }

    static double horizontal(Vec3 at, BlockPos nest) {
        double dx = at.x - nest.getX() - 0.5;
        double dz = at.z - nest.getZ() - 0.5;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void second(ServerLevel level) {
        if (this.quiet > 200) {
            this.dragon.heal(this.dragon.getMaxHealth() * (this.dragon.isAsleep() ? 0.02f : 0.01f));
        }
        WildLairs.Lair lair = this.lair(level);
        if (lair != null) {
            lair.health = this.dragon.getHealth() / this.dragon.getMaxHealth();
        }
        boolean near = false;
        for (ServerPlayer player : level.players()) {
            near |= !player.isSpectator() && player.distanceToSqr(this.dragon) < FAR * FAR;
        }
        this.alone = near ? 0 : this.alone + 1;
        if (this.alone > 20 && !(this.dragon.isMount() && this.dragon.isVehicle())) {
            this.vanish(level);
        }
    }

    private WildLairs.@Nullable Lair lair(ServerLevel level) {
        return this.core == null ? null : WildLairs.of(level).at(this.core);
    }

    /** Niemand sieht ihn mehr: fort, bis sein Hort ihn wieder ruft. */
    public void vanish(ServerLevel level) {
        Entity held = this.release();
        if (held != null && !(held instanceof Player)) {
            held.discard();                                                                    // (die Beute kommt mit)
        }
        WildRaids.over(this.dragon);
        WildLairs.Lair lair = WildLairs.of(level).of(this.dragon.getUUID());
        if (lair != null) {
            lair.away = false;
            lair.health = Mth.clamp(this.dragon.getHealth() / this.dragon.getMaxHealth(), 0.05f, 1.0f);
            WildLairs.changed(level);
        }
        this.hideBar();
        this.dragon.discard();
    }

    /** Hält Ausschau: nach Eindringlingen und nach fremden Drachen über seinem Land. */
    private void watch(ServerLevel level) {
        boolean flies = this.dragon.isFlying();
        LivingEntity best = null;
        double least = Double.MAX_VALUE;
        for (ServerPlayer player : level.players()) {
            if (!fair(player) || this.nest != null && horizontal(player.position(), this.nest) > LEASH - 8.0) {
                continue;
            }
            boolean low = player.isCrouching() || player.isVisuallyCrawling();
            boolean glows = Stealth.carriesLight(player) || player.isOnFire();
            double sees = (flies ? SEES_FLYING : SEES) * Stealth.visibility(level.getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition())), low,
                    false, glows, false) * (low ? 0.6 : 1.0);
            double far = player.distanceTo(this.dragon);
            if (far < sees && far < least && this.dragon.hasLineOfSight(player)) {
                least = far;
                best = player;
            }
        }
        for (DragonEntity other : level.getEntitiesOfClass(DragonEntity.class, this.dragon.getBoundingBox().inflate(REALM, 40.0, REALM),
                d -> d != this.dragon && d.isAlive() && !d.isAsleep() && d.getStage().number() >= 3 && d.getBreed() != DragonBreed.PYGMY && (d.isTame() || d.isWild()))) {
            double far = other.distanceTo(this.dragon) * (other.isFlying() ? 0.6 : 1.4);                    // (einer am Himmel fällt auf)
            if (far < REALM && far < least && this.dragon.hasLineOfSight(other)) {
                least = far;
                best = other;
            }
        }
        if (best != null) {
            this.quiet = 0;
            this.dragon.roar();
            this.dragon.setTarget(best);
        }
    }

    // =====================================================================================
    // Kampf
    // =====================================================================================

    /** Er wurde getroffen: Im Schlaf tut es mehr weh – danach ist er wach. */
    public float hurt(ServerLevel level, DamageSource source, float damage) {
        if (!this.dragon.isFeral()) {
            return damage;
        }
        this.quiet = 0;
        if (source.getEntity() instanceof ServerPlayer player) {
            this.foes.add(player.getUUID());
        }
        if (this.dragon.isAsleep()) {
            this.awake(level, source.getEntity() instanceof LivingEntity by ? by : null);
            return damage * 1.5f;
        }
        if (this.raid != null && this.dragon.getHealth() - damage < this.brought - this.dragon.getMaxHealth() * WildRaids.ENOUGH) {
            this.repelled(level);
        }
        if (source.getEntity() instanceof DragonEntity foe && foe.isWild() && this.dragon.isWild() && this.dragon.getHealth() - damage < this.dragon.getMaxHealth() * FURY) {
            // unter wilden Drachen geht es ums Revier, nicht um Leben und Tod
            if (this.mood != Mood.LEAVE) {
                this.yield(level, foe);
            }
            return Math.max(0.0f, Math.min(damage, this.dragon.getHealth() - 2.0f));
        }
        return damage;
    }

    /** Ist es an der Zeit, dass er sich vom Boden erhebt? (Im Kampf wechselt er zwischen beidem.) */
    public boolean rises(ServerLevel level) {
        if (!this.dragon.isWild() || this.grounded < this.rises || !this.dragon.canFly()) {
            return false;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, this.dragon.getBlockX(), this.dragon.getBlockZ());
        if (top > this.dragon.getY() + 3.0) {
            this.grounded = 0;                                                               // (unter einem Dach bleibt er unten)
            return false;
        }
        this.grounded = 0;
        this.rises = (this.angry() ? 160 : 260) + this.dragon.getRandom().nextInt(160);
        return true;
    }

    public boolean angry() {
        return this.dragon.getHealth() < this.dragon.getMaxHealth() * ANGRY;
    }

    public boolean furious() {
        return this.dragon.getHealth() < this.dragon.getMaxHealth() * FURY;
    }

    /** Greift er bei diesem Sturzflug nach {@code target}, statt zu beißen? */
    public boolean wantsGrip(LivingEntity target) {
        return this.dragon.isWild() && this.gripReady <= 0 && !target.isPassenger() && !(target instanceof DragonEntity)
                && target.getBbWidth() < 1.1f * this.dragon.size() && target.getBbHeight() < 2.6f;
    }

    /** Er packt {@code target} mit den Klauen. */
    public boolean grip(ServerLevel level, LivingEntity target, boolean fight) {
        if (fight) {
            this.gripReady = (this.furious() ? 420 : 700) + this.dragon.getRandom().nextInt(200);
            this.dragon.doHurtTarget(level, target);
            if (!target.isAlive()) {
                return true;
            }
        }
        target.stopRiding();
        this.dragon.feral(this.dragon.feral() | GRIPS);
        if (!target.startRiding(this.dragon, true, true)) {
            this.dragon.feral(this.dragon.feral() & ~GRIPS);
            return false;
        }
        this.dragon.playSound(ModSounds.DRAGON_FLAP.get(), 1.6f, 0.8f);
        if (target instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.wild_grips", this.dragon.getDisplayName(), Component.keybind("key.sneak"))
                    .withStyle(ChatFormatting.RED));
        }
        return true;
    }

    /** Er öffnet die Klauen. */
    public @Nullable Entity release() {
        Entity held = this.dragon.grips() ? this.dragon.getFirstPassenger() : null;
        this.dragon.feral(this.dragon.feral() & ~GRIPS);
        if (held != null) {
            held.stopRiding();
            held.setDeltaMovement(this.dragon.getDeltaMovement().multiply(0.5, 0.0, 0.5).add(0.0, -0.1, 0.0));
        }
        return held;
    }

    /** Er setzt aus der Luft auf: Wer dicht dabeisteht, den wirft es um ({@code hurts}: und es tut weh). */
    public void slam(ServerLevel level, boolean hurts) {
        float size = this.dragon.size();
        Vec3 at = this.dragon.position();
        double reach = 4.6 * size + 1.0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach, 2.0, reach),
                e -> e != this.dragon && e.isAlive() && !(e instanceof DragonEntity) && e.onGround() && e.distanceToSqr(at) < reach * reach)) {
            if (e instanceof Player p && !fair(p)) {
                continue;
            }
            float near = 1.0f - (float) (Math.sqrt(e.distanceToSqr(at)) / reach) * 0.6f;
            if (!hurts || !WildFoes.hates(this.dragon, e)) {
                continue;
            }
            e.hurtServer(level, this.dragon.damageSources().mobAttack(this.dragon), (float) this.dragon.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.55f * near);
            e.knockback(1.1 * near, at.x - e.getX(), at.z - e.getZ(), this.dragon.damageSources().mobAttack(this.dragon), 1.0f);
        }
        BlockState ground = level.getBlockState(this.dragon.blockPosition().below());
        if (!ground.isAir()) {
            for (int i = 0; i < 28; i++) {
                double a = i * Math.PI * 2.0 / 28.0;
                double r = reach * 0.55;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x + Math.cos(a) * r, at.y + 0.2, at.z + Math.sin(a) * r, 5, 0.4, 0.2, 0.4, 0.1);
            }
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.2, at.z, 10, reach * 0.35, 0.1, reach * 0.35, 0.01);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 1.4f, 0.6f);
    }

    // =====================================================================================
    // Die Leiste
    // =====================================================================================

    private void showBar(ServerLevel level) {
        if (!this.dragon.isWild()) {
            return;
        }
        boolean show = this.quiet < 160 && (this.dragon.getTarget() instanceof Player || !this.foes.isEmpty() || this.dragon.onWarOrder());
        if (this.bar == null) {
            if (!show) {
                return;
            }
            this.bar = new ServerBossEvent(UUID.randomUUID(), this.barName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
            this.bar.setVisible(false);
        }
        this.bar.setProgress(this.dragon.getHealth() / this.dragon.getMaxHealth());
        if (show != this.bar.isVisible()) {
            this.bar.setVisible(show);
        }
        if (show && this.dragon.tickCount % 10 == 0) {
            for (ServerPlayer player : level.players()) {
                BossBars.seen(this.bar, this.dragon, player);
            }
        }
    }

    private Component barName() {
        Component name = this.dragon.getCustomName() != null ? this.dragon.getCustomName() : this.dragon.getDisplayName();
        return Component.translatable("boss.kingdomsatwar.wild_" + this.dragon.getDragonType().id() + ".named", name);
    }

    private void hideBar() {
        if (this.bar != null) {
            this.bar.removeAllPlayers();
        }
    }

    private void tell(ServerLevel level, Component text, double radius) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this.dragon) < radius * radius) {
                player.sendOverlayMessage(text);
            }
        }
    }

    // =====================================================================================
    // Das Ende
    // =====================================================================================

    /** Er ist gefallen: Sein Hort steht leer, und wer gegen ihn gekämpft hat, darf sich rühmen. */
    public void fallen(ServerLevel level) {
        this.release();
        this.hideBar();
        if (!this.dragon.isWild()) {
            for (UUID id : this.foes) {
                if (level.getPlayerByUUID(id) instanceof ServerPlayer player && player.distanceToSqr(this.dragon) < 96.0 * 96.0) {
                    Collector.give(player, "kingdoms/dragon_rider");
                }
            }
            return;
        }
        if (this.raid != null) {
            WildRaids.repelled(level, this.dragon, this.raid, this.foes);
        }
        WildLairs.Lair lair = WildLairs.of(level).of(this.dragon.getUUID());
        if (lair != null) {
            lair.alive = false;
            lair.away = false;
            lair.since = level.getGameTime();
            WildLairs.changed(level);
        }
        for (UUID id : this.foes) {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer player && player.distanceToSqr(this.dragon) < 96.0 * 96.0) {
                Collector.give(player, "dragons/wild_slain");
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.wild_slain", this.dragon.getDisplayName()).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** Was er zurücklässt, wenn er fällt (dazu die Schuppen, die jeder Drache gibt). */
    public void spoils(ServerLevel level) {
        if (!this.dragon.isWild()) {
            return;
        }
        boolean elder = this.dragon.getStage() == DragonStage.ELDER;
        this.dragon.spawnAtLocation(level, new ItemStack(ModItems.DRAGON_SCALES.get(this.dragon.getDragonType()).get(), 5 + this.dragon.getRandom().nextInt(elder ? 7 : 4)));
        this.dragon.spawnAtLocation(level, new ItemStack(ModItems.GEMSTONE.get(), 1 + this.dragon.getRandom().nextInt(elder ? 3 : 2)));
        // und Knochen, aus denen man Waffen macht (Teil 9)
        this.dragon.spawnAtLocation(level, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DRAGON_BONES.get(this.dragon.getDragonType()).get(),
                1 + this.dragon.getRandom().nextInt(elder ? 3 : 2)));
    }

    public int experience() {
        return this.dragon.getStage() == DragonStage.ELDER ? 220 : 130;
    }

    String describe() {
        return this.mood + ", Griff bereit in " + this.gripReady + ", am Boden seit " + this.grounded + ", Ziel " + (this.dragon.getTarget() == null ? "keins"
                : this.dragon.getTarget().getName().getString() + " in " + Math.round(this.dragon.distanceTo(this.dragon.getTarget()) * 10.0f) / 10.0f + " Blöcken")
                + (this.dragon.isFlying() ? ", fliegt" : ", am Boden") + " bei " + this.dragon.blockPosition().toShortString() + (this.stubborn() ? ", lässt sich nicht ablenken" : "")
                + (this.raid != null ? ", auf Raubzug" : "") + (this.dragon.isFeral() ? "" : ", nicht wild") + (this.dragon.isAsleep() ? ", schläft" : "");
    }

    /** (für Tests und Vorführungen) Er hebt gleich ab und greift zu. */
    void restless() {
        this.grounded = 10000;
        this.gripReady = 0;
    }

    /** Mag er dieses Wesen gerade nicht (für den Odem und den Schwanz)? */
    public boolean hates(LivingEntity entity) {
        return entity == this.dragon.getTarget() || entity instanceof Player player && fair(player);
    }

    static boolean lazy(DragonEntity dragon) {
        return dragon.character() == DragonCharacter.LAZY;
    }
}
