package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was alle Kriecher gemeinsam haben (seit 2.0), nur auf dem Server: Welche Bewegung gerade läuft, wann eine endet, die Tarnung, und bei den Arten, die anders
 * gebaut sind, was dazugehört – der Blinde verliert, wen er nicht mehr hört, der Leerenkriecher steht plötzlich woanders.
 */
public final class CreeperMotor {
    /** So nah (Blöcke) muss jemand einem Getarnten kommen, damit er hervorbricht. */
    public static final double POUNCE = 3.6;
    /** So lange (Ticks) wartet er höchstens in der Tarnung. */
    public static final int LURKS = 2400;
    /** So lange hört der Blinde jemanden noch, der still geworden ist. */
    private static final int SILENT_FOR = 46;

    private final PlantCreeper mob;
    private CreeperAct act = CreeperAct.NONE;
    /** Ticks seit Beginn der Bewegung. */
    private int time;
    /** So lange (Ticks) legt er sich nicht wieder in die Tarnung. */
    private int rest;
    /** So lange ist es her, dass der Blinde seine Beute gehört hat. */
    private int silent;
    /** Wartezeit bis zum nächsten Sprung durch die Leere. */
    private int blink = 40;
    private @Nullable Vec3 lands;

    public CreeperMotor(PlantCreeper mob) {
        this.mob = mob;
        this.rest = 80 + mob.getRandom().nextInt(200);
    }

    private ServerLevel level() {
        return (ServerLevel) this.mob.level();
    }

    public CreeperAct act() {
        return this.act;
    }

    public int time() {
        return this.time;
    }

    /** Dauer und Marken der Bewegung, die bei seiner Art zu {@code act} gehört. */
    public CreeperClips.Time clip(CreeperAct act) {
        String kind = this.mob.getLook().id();
        String name = act.clip(kind);
        return CreeperClips.of(kind, name == null ? "" : name);
    }

    public void play(CreeperAct act) {
        this.act = act;
        this.time = 0;
        this.mob.announce(act);
    }

    /** Bricht ab, was gerade läuft. */
    public void halt() {
        if (this.act != CreeperAct.NONE && this.act != CreeperAct.BURST) {
            this.play(CreeperAct.NONE);
        }
    }

    /** Tut er gerade etwas Eigenes? */
    public boolean busy() {
        return this.act != CreeperAct.NONE;
    }

    public boolean hidden() {
        return this.act == CreeperAct.HIDDEN || this.act == CreeperAct.HIDE;
    }

    /** Hat er freie Hand für einen Angriff? */
    public boolean ready() {
        return !this.busy() && this.mob.getSwelling(1.0f) < 0.05f && !this.mob.isIgnited() && !this.mob.isPassenger();
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    public void tick() {
        if (this.rest > 0) {
            this.rest--;
        }
        if (this.blink > 0) {
            this.blink--;
        }
        if (this.act != CreeperAct.NONE) {
            this.time++;
            switch (this.act) {
                case HIDE -> {
                    if (this.time >= this.clip(CreeperAct.HIDE).ticks()) {
                        this.play(CreeperAct.HIDDEN);
                    }
                }
                case HIDDEN, RUSH, BURST -> {
                }
                case VANISH -> {
                    if (this.time >= this.clip(CreeperAct.VANISH).ticks()) {
                        this.land();
                    }
                }
                case ATTACK -> {
                    // (sein Ende bestimmt der Angriff; hängt er, hört er von selbst auf)
                    if (this.time > this.clip(CreeperAct.ATTACK).ticks() + 4) {
                        this.play(CreeperAct.NONE);
                    }
                }
                default -> {
                    if (this.time >= this.clip(this.act).ticks()) {
                        this.play(CreeperAct.NONE);
                    }
                }
            }
        }
        switch (this.mob.getLook()) {
            case HOEHLE -> this.listen();
            case LEERE -> this.wander();
            default -> {
            }
        }
    }

    // =====================================================================================
    // Tarnung
    // =====================================================================================

    /** Könnte er sich hier verbergen (fester, gewachsener Boden, nichts drängt ihn)? */
    public boolean canHide() {
        PlantCreeper.Look look = this.mob.getLook();
        if (this.busy() || this.mob.getTarget() != null || this.mob.isIgnited() || this.mob.getSwelling(1.0f) > 0.0f || this.mob.isPassenger() || this.mob.isLeashed()) {
            return false;
        }
        if (this.mob.isInWater()) {
            return look == PlantCreeper.Look.SUMPF;
        }
        return this.mob.onGround() && natural(this.level(), this.mob.blockPosition().below());
    }

    static boolean natural(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.SNOW) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.BASE_STONE_NETHER) || state.is(BlockTags.TERRACOTTA) || state.is(BlockTags.ICE) || state.is(BlockTags.NYLIUM) || state.is(BlockTags.MOSS_BLOCKS)
                || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MUD) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.END_STONE) || state.is(Blocks.SOUL_SAND)
                || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.CALCITE) || state.is(Blocks.DRIPSTONE_BLOCK) || state.is(Blocks.SCULK) || state.is(Blocks.SANDSTONE);
    }

    public boolean mayRest() {
        return this.rest <= 0;
    }

    /** Er legt sich in die Tarnung ({@code at once}: liegt schon darin, wenn man ihn zum ersten Mal sieht). */
    public void hide(boolean atOnce) {
        this.mob.getNavigation().stop();
        this.play(atOnce ? CreeperAct.HIDDEN : CreeperAct.HIDE);
        if (!atOnce) {
            this.rustle(0.7f, 0.7f);
        }
    }

    /** Er bricht hervor – auf {@code prey}, falls jemand da ist. */
    public void rise(@Nullable LivingEntity prey) {
        if (!this.hidden()) {
            return;
        }
        this.play(CreeperAct.RISE);
        this.rest = 700 + this.mob.getRandom().nextInt(700);
        this.rustle(1.3f, 0.85f);
        this.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, this.ground()), this.mob.getX(), this.mob.getY() + 0.2, this.mob.getZ(), 40, 0.5, 0.25, 0.5, 0.12);
        if (prey != null) {
            this.mob.setTarget(prey);
            this.mob.lookAt(prey, 180.0f, 40.0f);
            this.mob.playSound(this.mob.getLook().call(), 1.5f, 0.8f + this.mob.getRandom().nextFloat() * 0.2f);
        }
    }

    private void rustle(float volume, float pitch) {
        BlockState ground = this.ground();
        this.level().playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), ground.getSoundType().getBreakSound(), SoundSource.HOSTILE, volume, pitch);
    }

    /** Woraus der Boden unter ihm besteht. */
    public BlockState ground() {
        BlockState state = this.level().getBlockState(this.mob.getOnPos());
        return state.isAir() ? Blocks.DIRT.defaultBlockState() : state;
    }

    /** Wer ihm in der Tarnung zu nahe kommt – oder ihm nah den Rücken zukehrt ({@code null}: niemand). */
    public @Nullable Player prey() {
        Player player = this.level().getNearestPlayer(this.mob.getX(), this.mob.getY(), this.mob.getZ(), 7.5, e -> Fight.valid(e instanceof LivingEntity living ? living : null) != null);
        if (player == null || !this.mob.canAttack(player)) {
            return null;
        }
        double far = player.distanceTo(this.mob);
        if (far <= POUNCE && Math.abs(player.getY() - this.mob.getY()) < 2.6) {
            return this.mob.getSensing().hasLineOfSight(player) ? player : null;
        }
        Vec3 to = this.mob.position().subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 look = player.getViewVector(1.0f).multiply(1.0, 0.0, 1.0).normalize();
        boolean away = look.dot(to) < -0.35;
        return away && this.time > 60 && this.mob.getRandom().nextInt(9) == 0 && this.mob.getSensing().hasLineOfSight(player) ? player : null;
    }

    // =====================================================================================
    // Der Blinde
    // =====================================================================================

    /** Macht dieses Wesen Lärm (es läuft, ohne zu schleichen, schlägt zu, ist verletzt worden) – oder steht es ihm schon auf den Füßen? */
    public static boolean loud(PlantCreeper mob, LivingEntity target) {
        double far = target.distanceToSqr(mob);
        if (far < 2.2 * 2.2) {
            return true;
        }
        double dx = target.getX() - target.xo;
        double dz = target.getZ() - target.zo;
        boolean moves = dx * dx + dz * dz > 0.0025;
        double reach = target.isSprinting() ? 24.0 : target.isSteppingCarefully() ? 3.2 : moves ? 14.0 : target.isSwinging() ? 12.0 : 0.0;
        return far < reach * reach;
    }

    private void listen() {
        LivingEntity target = this.mob.getTarget();
        if (target == null) {
            this.silent = 0;
            return;
        }
        if (loud(this.mob, target)) {
            this.silent = 0;
        } else if (++this.silent > SILENT_FOR) {
            this.silent = 0;
            this.mob.setTarget(null);
            this.mob.setSwellDir(-1);
        }
    }

    // =====================================================================================
    // Durch die Leere
    // =====================================================================================

    /** Ist sein Ziel weit weg oder unerreichbar, verschwindet er und taucht in dessen Rücken wieder auf. */
    private void wander() {
        LivingEntity target = this.mob.getTarget();
        if (target == null || this.blink > 0 || !this.ready() || Combat.current(this.mob) != null || (this.mob.tickCount & 7) != 0) {
            return;
        }
        double far = this.mob.distanceTo(target);
        if (far < 6.0 || far > 30.0) {
            return;
        }
        Vec3 spot = this.behind(target);
        if (spot == null) {
            this.blink = 30;
            return;
        }
        this.lands = spot;
        this.blink = 110 + this.mob.getRandom().nextInt(80);
        this.play(CreeperAct.VANISH);
        this.mob.getNavigation().stop();
        this.level().playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.9f, 0.6f);
        this.level().sendParticles(ParticleTypes.REVERSE_PORTAL, this.mob.getX(), this.mob.getY() + 1.0, this.mob.getZ(), 40, 0.4, 0.7, 0.4, 0.05);
        // wo er gleich steht, flimmert es schon
        this.level().sendParticles(ParticleTypes.PORTAL, spot.x, spot.y + 0.8, spot.z, 50, 0.35, 0.6, 0.35, 0.6);
    }

    private @Nullable Vec3 behind(LivingEntity target) {
        ServerLevel level = this.level();
        float back = target.getYRot() + 180.0f;
        for (int i = 0; i < 10; i++) {
            float yaw = back + (this.mob.getRandom().nextFloat() - 0.5f) * (50.0f + i * 26.0f);
            double r = 3.4 + this.mob.getRandom().nextDouble() * 1.8;
            Vec3 at = target.position().add(Vec3.directionFromRotation(0.0f, yaw).scale(r));
            BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 2.0, at.z).mutable();
            for (int d = 0; d < 5; d++) {
                if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) {
                    Vec3 spot = new Vec3(at.x, pos.getY(), at.z);
                    if (level.noCollision(this.mob, this.mob.getDimensions(this.mob.getPose()).makeBoundingBox(spot)) && level.getFluidState(pos).isEmpty()) {
                        return spot;
                    }
                    break;
                }
                pos.move(0, -1, 0);
            }
        }
        return null;
    }

    private void land() {
        ServerLevel level = this.level();
        if (this.lands != null) {
            Vec3 at = this.lands;
            this.lands = null;
            float yaw = this.mob.getTarget() == null ? this.mob.getYRot() : Fight.yawTo(at, this.mob.getTarget().position());
            this.mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            this.mob.setYBodyRot(yaw);
            this.mob.setYHeadRot(yaw);
            this.mob.setDeltaMovement(Vec3.ZERO);
            this.mob.needsSync = true;
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 0.75f);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.0, at.z, 50, 0.4, 0.7, 0.4, 0.06);
        }
        this.play(CreeperAct.APPEAR);
    }

    /** Bis zum nächsten Sprung durch die Leere vergeht mindestens so viel Zeit. */
    public void settle(int ticks) {
        this.blink = Math.max(this.blink, ticks);
    }


}
