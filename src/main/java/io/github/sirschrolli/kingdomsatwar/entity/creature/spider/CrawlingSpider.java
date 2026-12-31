package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.ReplacesVanilla;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlGoals;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawls;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Was alle wilden Spinnen gemeinsam haben (seit 2.0): Sie krabbeln über Wände und Decken ({@link Crawler}), lauern dort, seilen sich ab oder lassen sich fallen,
 * und jede Art hat ihre eigenen Werte, ihre Größe und ihren Angriff ({@link SpiderKind}).
 */
public abstract class CrawlingSpider extends Spider implements ReplacesVanilla, Crawls {
    private static final Identifier KIND_ARMOR = KingdomsAtWar.id("spider_kind");

    // (ohne Anfangswert: Die Ziele entstehen schon, während Minecraft das Wesen baut)
    private @Nullable Crawler crawler;
    private boolean held;

    protected CrawlingSpider(EntityType<? extends CrawlingSpider> type, Level level) {
        super(type, level);
    }

    public abstract SpiderKind kind();

    /** Die Grundwerte, bevor die Art feststeht. */
    public static AttributeSupplier.Builder attributes(SpiderKind kind) {
        return Spider.createAttributes().add(Attributes.MAX_HEALTH, kind.health).add(Attributes.MOVEMENT_SPEED, kind.speed).add(Attributes.ATTACK_DAMAGE, kind.damage)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    /** Leben, Schaden, Tempo, Rüstung und Größe ihrer Art – mit demselben Anteil an Leben wie vorher (auch für alle aus älteren Spielständen). */
    protected void suit() {
        SpiderKind kind = this.kind();
        float share = this.getHealth() / Math.max(1.0f, this.getMaxHealth());
        this.base(Attributes.MAX_HEALTH, kind.health);
        this.base(Attributes.MOVEMENT_SPEED, kind.speed);
        this.base(Attributes.ATTACK_DAMAGE, kind.damage);
        this.base(Attributes.STEP_HEIGHT, 1.0);
        AttributeInstance armor = this.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.addOrReplacePermanentModifier(new AttributeModifier(KIND_ARMOR, kind.armor, AttributeModifier.Operation.ADD_VALUE));
        }
        if (this.isAlive()) {
            this.setHealth(Math.max(1.0f, share * this.getMaxHealth()));
        }
        this.refreshDimensions();
    }

    private void base(Holder<Attribute> attribute, double value) {
        AttributeInstance instance = this.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    // =====================================================================================
    // Wände und Decken
    // =====================================================================================

    @Override
    public @Nullable Crawler crawler() {
        if (this.crawler == null && !this.level().isClientSide()) {
            this.crawler = new Crawler(this);
        }
        return this.crawler;
    }

    @Override
    public float climbs() {
        return this.kind().climbs;
    }

    @Override
    public float threads() {
        return this.kind().threads;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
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
    public boolean onClimbable() {
        return !Crawls.holds(this) && (this.crawler == null || !this.crawler.busy()) && super.onClimbable();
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
        EntityDimensions usual = this.kind().size;
        return Crawls.holds(this) ? Crawler.slim(usual) : usual;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;                                                                  // (sie fällt immer auf die Füße – oder wenigstens weich)
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && this.crawler != null) {
            this.crawler.struck(amount);
        }
        return hurt;
    }
}
