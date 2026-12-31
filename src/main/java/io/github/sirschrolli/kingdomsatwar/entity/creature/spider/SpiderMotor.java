package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was jede Spinnenart Eigenes kann (seit 2.0), nur auf dem Server: Welche Bewegung gerade läuft und wann sie endet, die Falltür und die Tarnung, die Brut auf dem
 * Rücken, verlorene Beine. Wo sie klettert, weiß der {@link Crawler}.
 */
public final class SpiderMotor {
    /** So nah (Blöcke) muss jemand einer Versteckten kommen, damit sie hervorbricht. */
    public static final double POUNCE = 3.3;
    /** So viele Junge springen ab. */
    public static final int BROOD = 6;
    private static final int LURKS = 3600;
    private static final Identifier LIMPS = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("spider_limps");

    private final CrawlingSpider mob;
    private final String kind;
    private int rest;
    private int idle;
    /** So viele Junge sind schon wieder da; so lange (Ticks) sind sie fort. */
    private int back;
    private int away;

    SpiderMotor(CrawlingSpider mob, SpiderKind kind) {
        this.mob = mob;
        this.kind = kind.name().toLowerCase(Locale.ROOT);
        this.rest = 60 + mob.getRandom().nextInt(200);
    }

    private ServerLevel level() {
        return (ServerLevel) this.mob.level();
    }

    private Crawler crawler() {
        return this.mob.crawler();
    }

    public SpiderAct act() {
        return this.crawler().act();
    }

    /** Ticks seit Beginn der Bewegung. */
    public int time() {
        return this.crawler().actTicks();
    }

    /** Dauer und Marken der Bewegung, die bei ihrer Art zu {@code act} gehört. */
    public SpiderClips.Time clip(SpiderAct act) {
        return SpiderClips.of(this.kind, act.clip() == null ? "" : act.clip());
    }

    public void play(SpiderAct act) {
        this.crawler().play(act);
        this.mob.reshape();
    }

    /** Bricht ab, was gerade läuft. */
    public void halt() {
        if (this.act().own()) {
            this.play(SpiderAct.NONE);
        }
    }

    /** Hat sie freie Hand für einen Angriff? */
    public boolean ready() {
        return !this.crawler().busy() && !this.act().own() && !this.mob.isPassenger() && !this.mob.isVehicle();
    }

    public boolean hidden() {
        return this.act() == SpiderAct.HIDDEN || this.act() == SpiderAct.HIDE;
    }

    /** Ist sie gerade unter der Erde (dann trifft sie nichts)? */
    public boolean buried() {
        return this.act() == SpiderAct.UNDER || this.act() == SpiderAct.HIDDEN && this.mob.kind() == SpiderKind.WUESTE;
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    void tick() {
        if (this.rest > 0) {
            this.rest--;
        }
        int t = this.time();
        SpiderAct act = this.act();
        switch (act) {
            case HIDE -> {
                if (t % 5 == 0) {
                    this.dig(10);
                }
                if (t >= this.clip(act).ticks()) {
                    this.play(SpiderAct.HIDDEN);
                }
            }
            case EMERGE -> {
                if (t == this.clip(act).at("treffer")) {
                    this.snap();
                }
                if (t >= this.clip(act).ticks()) {
                    this.play(SpiderAct.NONE);
                }
            }
            case ATTACK, RUSH, HOLD, UNDER, LEAP -> {
                // (ihr Ende bestimmt der Angriff; reißt er ab, hört sie von selbst auf)
                this.idle = Combat.current(this.mob) == null ? this.idle + 1 : 0;
                if (this.idle > 4) {
                    this.play(SpiderAct.NONE);
                }
            }
            default -> this.idle = 0;
        }
        this.brood();
    }

    // =====================================================================================
    // Falltür und Tarnung
    // =====================================================================================

    public boolean mayRest() {
        return this.rest <= 0;
    }

    /** Könnte sie sich hier verbergen? */
    public boolean canHide() {
        if (!this.ready() || this.mob.getTarget() != null || !this.mob.onGround() || this.mob.isInWater() || this.mob.isLeashed()) {
            return false;
        }
        BlockPos at = this.mob.blockPosition();
        return switch (this.mob.kind()) {
            case WUESTE -> this.soft(at);
            case BLUETE -> this.flowers(at);
            default -> false;
        };
    }

    /** Lockerer, ebener Boden, in den sie ihre Röhre graben kann? */
    public boolean soft(BlockPos at) {
        ServerLevel level = this.level();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos under = at.offset(x, -1, z);
                BlockState state = level.getBlockState(under);
                if (!loose(state) || !state.isFaceSturdy(level, under, Direction.UP) || !level.getBlockState(under.above()).getCollisionShape(level, under.above()).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean loose(BlockState state) {
        return state.is(BlockTags.SAND) || state.is(BlockTags.DIRT) || state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.MOSS_BLOCKS) || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.SNOW) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.MUD) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SANDSTONE);
    }

    private boolean flowers(BlockPos at) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2))) {
            if (this.level().getBlockState(pos).is(BlockTags.FLOWERS)) {
                return true;
            }
        }
        return false;
    }

    /** Sie verbirgt sich ({@code atOnce}: sitzt schon da, wenn man sie zum ersten Mal sieht). */
    public void hide(boolean atOnce) {
        this.mob.getNavigation().stop();
        boolean digs = this.mob.kind() == SpiderKind.WUESTE;
        if (digs) {
            this.mob.setPos(Math.floor(this.mob.getX()) + 0.5, this.mob.getY(), Math.floor(this.mob.getZ()) + 0.5);
            // (der Deckel ihrer Röhre sieht aus wie der Boden)
            this.mob.mossy(!this.level().getBlockState(this.mob.blockPosition().below()).is(BlockTags.SAND));
        }
        this.crawler().lurk(true);
        this.play(digs && !atOnce ? SpiderAct.HIDE : SpiderAct.HIDDEN);
    }

    /** Sie bricht hervor – auf {@code prey}, falls jemand da ist. */
    public void rise(@Nullable LivingEntity prey) {
        if (!this.hidden()) {
            return;
        }
        this.crawler().lurk(false);
        this.rest = 900 + this.mob.getRandom().nextInt(900);
        if (prey != null) {
            this.mob.setTarget(prey);
            this.mob.lookAt(prey, 180.0f, 40.0f);
            this.mob.setYBodyRot(this.mob.getYRot());
        }
        if (this.mob.kind() == SpiderKind.WUESTE) {
            this.play(SpiderAct.EMERGE);
            this.dig(46);
            this.mob.playSound(SoundEvents.WOODEN_TRAPDOOR_OPEN, 1.2f, 0.6f);
        } else {
            this.play(SpiderAct.NONE);
        }
    }

    /** Der Deckel ist offen: Wer davor steht, wird gepackt. */
    private void snap() {
        ServerLevel level = this.level();
        this.mob.playSound(SoundEvents.SPIDER_HURT, 1.4f, 0.55f);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(2.7, 1.2, 2.7),
                e -> e != this.mob && e.isAlive() && !(e instanceof SilkWalker) && Fight.valid(e) != null && this.mob.canAttack(e) && (e instanceof Player || e == this.mob.getTarget()))) {
            if (victim.isBlocking() && WebShot.shields(victim, this.mob.position())) {
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 1.0f, 0.9f);
                continue;
            }
            victim.hurtServer(level, this.mob.damageSources().mobAttack(this.mob), (float) this.mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.35f);
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 45, 3), this.mob);
            Vec3 in = this.mob.position().subtract(victim.position()).multiply(1.0, 0.0, 1.0);
            in = in.lengthSqr() < 0.04 ? Vec3.ZERO : in.normalize().scale(0.34);
            victim.setDeltaMovement(in.x, 0.12, in.z);
            victim.needsSync = true;
        }
    }

    /** Erde spritzt. */
    public void dig(int count) {
        BlockState ground = this.level().getBlockState(this.mob.getOnPos());
        if (ground.isAir()) {
            return;
        }
        this.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.mob.getX(), this.mob.getY() + 0.1, this.mob.getZ(), count, 0.6, 0.1, 0.6, 0.08);
        this.level().playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), ground.getSoundType().getHitSound(), SoundSource.HOSTILE, 0.8f, 0.7f);
    }

    /** Wer der Versteckten zu nahe kommt ({@code null}: niemand). */
    public @Nullable Player prey() {
        Player player = this.level().getNearestPlayer(this.mob.getX(), this.mob.getY(), this.mob.getZ(), POUNCE, e -> e instanceof LivingEntity living && Fight.valid(living) != null);
        return player != null && this.mob.canAttack(player) && Math.abs(player.getY() - this.mob.getY()) < 2.2 ? player : null;
    }

    /** Hat sie lange genug gewartet? */
    public boolean bored() {
        return this.act() == SpiderAct.HIDDEN && this.time() > LURKS;
    }

    // =====================================================================================
    // Brut
    // =====================================================================================

    /** Trägt sie ihre Jungen auf dem Rücken? */
    public boolean carries() {
        return this.mob.kind() == SpiderKind.WALD && !this.mob.bare();
    }

    /** Die Brut springt ab. */
    public void scatter(@Nullable LivingEntity prey, int count) {
        if (!this.carries()) {
            return;
        }
        this.mob.bare(true);
        this.back = 0;
        this.away = 0;
        ServerLevel level = this.level();
        Vec3 from = this.mob.position().add(this.mob.getForward().multiply(1.0, 0.0, 1.0).scale(-0.5)).add(0.0, this.mob.getBbHeight() + 0.1, 0.0);
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * (i + level.getRandom().nextDouble() * 0.6) / count;
            Vec3 speed = new Vec3(Math.cos(angle) * 0.24, 0.26 + level.getRandom().nextDouble() * 0.12, Math.sin(angle) * 0.24);
            if (prey != null) {
                speed = speed.add(prey.position().subtract(from).multiply(1.0, 0.0, 1.0).normalize().scale(0.14));
            }
            Broodling.leap(level, this.mob, from, speed, prey);
        }
        level.playSound(null, from.x, from.y, from.z, SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 1.0f, 1.9f);
    }

    /** Eines klettert wieder auf ihren Rücken. */
    void mounts() {
        this.back++;
    }

    private void brood() {
        if (this.mob.kind() != SpiderKind.WALD || !this.mob.bare()) {
            return;
        }
        this.away++;
        // sind genug zurück (oder es ist lange her), trägt sie wieder eine Brut
        if (this.back >= 2 && this.away > 60 || this.away > 2400) {
            this.mob.bare(false);
        }
    }

    // =====================================================================================
    // Verlorene Beine (Weberknecht)
    // =====================================================================================

    /** Nach einem Treffer: Wird es eng, lässt der Weberknecht ein Bein zurück. */
    void hurt(LivingEntity by) {
        if (this.mob.kind() != SpiderKind.DUNKEL || !this.mob.isAlive()) {
            return;
        }
        int lost = Integer.bitCount(this.mob.lostLegs());
        float share = this.mob.getHealth() / this.mob.getMaxHealth();
        int should = share < 0.25f ? 3 : share < 0.5f ? 2 : share < 0.75f ? 1 : 0;
        while (lost < should) {
            // (die vorderen braucht er zum Stechen: Bein 3 bis 8, nie das Gegenüber eines schon verlorenen)
            int leg = 4 + this.mob.getRandom().nextInt(4);
            int mask = this.mob.lostLegs();
            if ((mask >> leg & 1) != 0 || (mask >> (leg ^ 1) & 1) != 0) {
                leg = 4 + (leg - 4 + 2) % 4;
                if ((mask >> leg & 1) != 0) {
                    leg ^= 1;
                }
                if ((mask >> leg & 1) != 0) {
                    return;
                }
            }
            this.mob.lose(leg);
            lost++;
            SeveredLeg.drop(this.level(), this.mob, by);
            this.mob.playSound(SoundEvents.TURTLE_EGG_CRACK, 1.2f, 0.7f);
        }
        AttributeInstance speed = this.mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && lost > 0) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(LIMPS, -0.08 * lost, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
