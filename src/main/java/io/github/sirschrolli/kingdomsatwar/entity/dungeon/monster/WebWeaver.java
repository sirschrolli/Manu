package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebShot;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.world.TemporaryBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Netzweberin (Spinnennest, seit 3.3.4): eine bleiche, langbeinige Spinne mit einem großen, seidenweißen Hinterleib, aus dessen
 * Spinnwarzen stets ein Faden hängt. Sie kämpft nicht gern aus der Nähe: Sie hält Abstand, klettert an Wände und Decke und wirft Netze, in denen man hängen bleibt, bis man
 * sich losstrampelt – und wer zu lange stehen bleibt, um den spannt sie eine Netzfalle: Netze ringsum, für ein paar Augenblicke.
 */
public class WebWeaver extends DungeonSpider {
    /** So lange (Ticks) halten die Netze der Netzfalle. */
    public static final int TRAP_TICKS = 80;
    /** So lange (Ticks) hält ein geworfenes Netz, wenn man nicht strampelt. */
    private static final int HOLDS = 60;
    private static final List<Skill> SKILLS = List.of(
            new Skill("web_spit", 70, 3.0, 14.0, 12, 6, true, true, (self, level, target) -> ((WebWeaver) self).spit(level, target)),
            new Skill("web_trap", 260, 0.0, 10.0, 18, 8, true, true, (self, level, target) -> ((WebWeaver) self).trap(level, target)));

    public WebWeaver(EntityType<? extends WebWeaver> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 28.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected void registerOwnGoals() {
        super.registerOwnGoals();
        this.goalSelector.addGoal(3, new KeepDistanceGoal(this, 4.0, 10.0, 1.0));
    }

    @Override
    public float climbs() {
        return 0.75f;
    }

    @Override
    public float threads() {
        return 0.7f;
    }

    /** Ein Netz aus den Spinnwarzen, im Bogen auf das Ziel. */
    void spit(ServerLevel level, LivingEntity target) {
        Vec3 from = this.spinnerets(target);
        WebShot.lob(level, this, WebShot.Kind.NET, from, target.position().add(0.0, target.getBbHeight() * 0.45, 0.0), 0.75, 2.0f, HOLDS);
        level.sendParticles(ParticleTypes.ITEM_COBWEB, from.x, from.y, from.z, 8, 0.2, 0.2, 0.2, 0.05);
        this.playSound(ModSounds.WEB_WEAVER.ambient().get(), 1.0f, 0.95f);
        this.playSound(SoundEvents.WOOL_PLACE, 0.9f, 1.4f);
    }

    /** Die Netzfalle: um das Ziel herum spannen sich Netze (wo Platz ist), für ein paar Augenblicke. */
    void trap(ServerLevel level, LivingEntity target) {
        BlockPos center = target.blockPosition();
        int placed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 1, 1))) {
            boolean ring = pos.getX() != center.getX() || pos.getZ() != center.getZ();
            if ((ring && this.random.nextInt(3) == 0) || !level.getBlockState(pos).isAir() || !TemporaryBlocks.canReplace(level, pos)) {
                continue;
            }
            if (TemporaryBlocks.place(level, pos.immutable(), Blocks.COBWEB.defaultBlockState(), TRAP_TICKS)) {
                placed++;
            }
        }
        level.sendParticles(ParticleTypes.ITEM_COBWEB, target.getX(), target.getY(0.5), target.getZ(), 24, 0.8, 0.6, 0.8, 0.05);
        this.playSound(ModSounds.WEB_WEAVER.ambient().get(), 1.2f, 0.85f);
        if (placed > 0) {
            target.playSound(SoundEvents.WOOL_PLACE, 1.0f, 0.8f);
        }
    }

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), this);
    }


    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.WEB_WEAVER.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.WEB_WEAVER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.WEB_WEAVER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.WEB_WEAVER.step().get(), 0.4f, 1.0f);
    }
}
