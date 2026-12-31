package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlGoals;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawls;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SilkWalker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was die Spinnen der Dungeons gemeinsam haben (seit 2.0): Wie die wilden krabbeln sie über Wände und Decken ({@link Crawler}), lauern dort, seilen sich ab oder lassen
 * sich fallen. Trifft man sie dort oben, fallen sie herunter und liegen einen Augenblick auf dem Rücken. Netze halten sie nicht, Gift schadet ihnen nicht.
 */
public abstract class DungeonSpider extends DungeonMonster implements Crawls, SilkWalker {
    // (ohne Anfangswert: Die Ziele entstehen schon, während Minecraft das Wesen baut)
    private @Nullable Crawler crawler;
    private boolean held;

    protected DungeonSpider(EntityType<? extends DungeonSpider> type, Level level) {
        super(type, level);
    }

    @Override
    public @Nullable Crawler crawler() {
        if (this.crawler == null && !this.level().isClientSide()) {
            this.crawler = new Crawler(this);
        }
        return this.crawler;
    }

    /** Ist sie gerade mit Klettern, Hängen oder Fallen beschäftigt? */
    protected boolean aloft() {
        return this.crawler != null && this.crawler.busy();
    }

    @Override
    protected void registerOwnGoals() {
        Crawler machine = this.crawler();
        this.goalSelector.addGoal(0, new CrawlGoals.Helpless(machine));
        this.goalSelector.addGoal(1, new CrawlGoals.Lurk(this, machine));
        this.goalSelector.addGoal(2, new CrawlGoals.Stalk(this, machine));
    }

    @Override
    public void aiStep() {
        Crawler machine = this.crawler();
        if (machine != null) {
            machine.before();
        }
        super.aiStep();
        if (machine != null) {
            machine.after();
        } else if (this.held != Crawls.holds(this)) {
            this.held = !this.held;
            this.refreshDimensions();
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            this.setClimbingWall(this.horizontalCollision && !this.aloft());
        }
    }

    @Override
    public boolean onClimbable() {
        return !Crawls.holds(this) && this.climbingWall();
    }

    @Override
    public boolean isNoGravity() {
        return Crawls.holds(this) || super.isNoGravity();
    }

    @Override
    public boolean isPushable() {
        return !Crawls.holds(this) && super.isPushable();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions usual = super.getDefaultDimensions(pose);
        return Crawls.holds(this) ? Crawler.slim(usual) : usual;
    }

    /** Solange sie lauert, gibt sie keinen Laut von sich. */
    @Override
    public void playAmbientSound() {
        if (!Crawls.lurks(this)) {
            super.playAmbientSound();
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && this.crawler != null) {
            this.crawler.struck(amount);
        }
        return hurt;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof SilkWalker && this.getTarget() != other || super.considersEntityAsAlly(other);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // (Spinnen schadet kein Gift)
        return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
        // (Netze halten keine Spinne)
        if (!state.is(Blocks.COBWEB)) {
            super.makeStuckInBlock(state, speedMultiplier);
        }
    }

    /** Vom Boden aus oder von oben: Wo ihre Seide den Leib verlässt. */
    protected Vec3 spinnerets(LivingEntity target) {
        return this.position().add(0.0, this.getBbHeight() * 0.7, 0.0).add(this.toward(target).scale(-0.25));
    }
}
