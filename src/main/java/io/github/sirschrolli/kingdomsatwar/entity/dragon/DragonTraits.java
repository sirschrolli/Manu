package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Was ein gezähmter Drache seinem Wesen nach von selbst tut ({@link DragonCharacter}): Der sanfte wärmt, der verspielte bringt etwas mit, der wachsame warnt. */
final class DragonTraits {
    /** Unter diesem Anteil am Leben braucht sein Herr Wärme. */
    private static final float HURT = 0.4f;
    private static final double WATCHES = 22.0;

    private final DragonEntity dragon;
    /** So viele Ticks tut er nichts mehr davon. */
    private int rest;

    DragonTraits(DragonEntity dragon) {
        this.dragon = dragon;
        this.rest = 200;
    }

    /** Für Tests: gleich wieder bereit. */
    void ready() {
        this.rest = 0;
    }

    void tick(ServerLevel level) {
        if (this.rest > 0) {
            this.rest--;
            return;
        }
        if (this.dragon.tickCount % 20 != 0 || this.dragon.isDeadOrDying() || this.dragon.getTarget() != null || this.dragon.isBreathing() || this.dragon.onWarOrder()
                || !(this.dragon.getOwner() instanceof ServerPlayer owner) || owner.level() != level || !owner.isAlive() || owner.isSpectator()) {
            return;
        }
        switch (this.dragon.character()) {
            case GENTLE -> this.warm(level, owner);
            case PLAYFUL -> this.fetch(level, owner);
            case WATCHFUL -> this.guard(level, owner);
            default -> {
            }
        }
    }

    /** Er legt sich dicht zu seinem verletzten Herrn. */
    private void warm(ServerLevel level, ServerPlayer owner) {
        if (owner.getHealth() > owner.getMaxHealth() * HURT || this.dragon.distanceToSqr(owner) > 144.0 || this.dragon.isVehicle() && !this.dragon.hasPassenger(owner)
                || this.enemies(level, owner, 12.0).stream().anyMatch(mob -> mob.getTarget() == owner)) {
            return;
        }
        this.rest = 1200;
        if (!this.dragon.isPerched() && !this.dragon.isVehicle() && !this.dragon.isInSittingPose()) {
            this.dragon.getNavigation().moveTo(owner, 1.1);
        }
        owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, this.dragon.getStage().number() >= 4 ? 1 : 0, true, true));
        Vec3 mouth = this.dragon.headPosition();
        level.sendParticles(ParticleTypes.HEART, owner.getX(), owner.getY() + owner.getBbHeight() * 0.8, owner.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
        level.sendParticles(this.dragon.getDragonType().particle(), mouth.x, mouth.y, mouth.z, 8, 0.2, 0.2, 0.2, 0.01);
        this.dragon.playSound(ModSounds.DRAGON_PURR.get(), 1.0f, this.dragon.getVoicePitch());
        owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_warms", this.dragon.getDisplayName()).withStyle(ChatFormatting.GREEN));
    }

    /** Er hat etwas gefunden und legt es seinem Herrn vor die Füße. */
    private void fetch(ServerLevel level, ServerPlayer owner) {
        if (this.dragon.isVehicle() || this.dragon.isInSittingPose() && !this.dragon.isPerched() || this.dragon.isFlying() || this.dragon.distanceToSqr(owner) > 100.0) {
            return;
        }
        ItemStack found = this.find(this.dragon.getRandom());
        this.rest = 14000 + this.dragon.getRandom().nextInt(14000);
        Vec3 mouth = this.dragon.headPosition();
        Vec3 way = owner.position().add(0.0, 0.4, 0.0).subtract(mouth);
        ItemEntity item = new ItemEntity(level, mouth.x, mouth.y, mouth.z, found);
        item.setDeltaMovement(way.x * 0.07, 0.18, way.z * 0.07);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        this.dragon.playSound(ModSounds.DRAGON_PURR.get(), 0.8f, this.dragon.getVoicePitch() * 1.1f);
        owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_fetches", this.dragon.getDisplayName(), found.getHoverName()).withStyle(ChatFormatting.GOLD));
    }

    private ItemStack find(RandomSource random) {
        int roll = random.nextInt(100);
        if (roll < 4) {
            return new ItemStack(ModItems.GEMSTONE.get());
        } else if (roll < 16) {
            return new ItemStack(ModItems.DRAGON_SCALES.get(this.dragon.getDragonType()).get());
        } else if (roll < 30) {
            return new ItemStack(Items.GOLD_NUGGET, 1 + random.nextInt(4));
        } else if (roll < 42) {
            return new ItemStack(Items.AMETHYST_SHARD, 1 + random.nextInt(2));
        } else if (roll < 58) {
            return new ItemStack(Items.BONE, 1 + random.nextInt(2));
        } else if (roll < 74) {
            return new ItemStack(Items.FEATHER, 1 + random.nextInt(3));
        } else if (roll < 88) {
            return new ItemStack(random.nextBoolean() ? Items.POPPY : Items.OXEYE_DAISY);
        }
        return new ItemStack(Items.STICK);
    }

    /** Er knurrt, und was seinem Herrn auflauert, leuchtet kurz auf. */
    private void guard(ServerLevel level, ServerPlayer owner) {
        if (this.dragon.distanceToSqr(owner) > 900.0) {
            return;
        }
        List<Mob> lurking = this.enemies(level, owner, WATCHES);
        lurking.removeIf(mob -> mob.hasEffect(MobEffects.GLOWING) || !(mob.getTarget() == owner || mob instanceof Creeper || mob.isInvisible()
                || mob instanceof CrawlingSpider spider && spider.motor().hidden()));
        if (lurking.isEmpty()) {
            return;
        }
        this.rest = 500;
        lurking.forEach(mob -> mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, true, false)));
        Mob nearest = lurking.getFirst();
        for (Mob mob : lurking) {
            if (mob.distanceToSqr(owner) < nearest.distanceToSqr(owner)) {
                nearest = mob;
            }
        }
        if (!this.dragon.isVehicle()) {
            this.dragon.getLookControl().setLookAt(nearest, 30.0f, 30.0f);
        }
        this.dragon.playSound(ModSounds.DRAGON_HISS.get(), 1.0f, this.dragon.getVoicePitch());
        owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_warns", this.dragon.getDisplayName(), nearest.getDisplayName()).withStyle(ChatFormatting.YELLOW));
    }

    private List<Mob> enemies(ServerLevel level, ServerPlayer owner, double radius) {
        return new java.util.ArrayList<>(level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(radius, radius * 0.5, radius),
                mob -> mob instanceof Enemy && mob.isAlive() && mob != this.dragon));
    }

    /** Was er am liebsten tut, wenn er nichts zu tun hat ({@code BossAnims.MOOD_*}). */
    static int favourite(DragonCharacter character) {
        return switch (character) {
            case LAZY -> BossAnims.MOOD_YAWN;
            case PROUD -> BossAnims.MOOD_SHRUG;
            case PLAYFUL -> BossAnims.MOOD_TAIL_FLICK;
            case GENTLE -> BossAnims.MOOD_SHAKE;
            case WATCHFUL -> BossAnims.MOOD_GLANCE;
            default -> BossAnims.MOOD_SNORT;
        };
    }
}
