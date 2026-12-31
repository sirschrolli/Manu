package io.github.sirschrolli.kingdomsatwar.entity.creature.monster;

import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderKind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * Höhlenspinne: klein, dunkel blaugrün mit giftgrün leuchtender Zeichnung – vergiftet mit ihrem Biss wie die Vanilla-Höhlenspinne und kommt seit 2.0 auch über
 * die Decke.
 */
public class WildCaveSpider extends CrawlingSpider {
    public WildCaveSpider(EntityType<? extends WildCaveSpider> type, Level level) {
        super(type, level);
        this.suit();
    }

    @Override
    public SpiderKind kind() {
        return SpiderKind.HOEHLE;
    }

    /** Nur sie selbst: Als Kind von {@link CrawlingSpider} ist sie keine {@code CaveSpider} mehr; wer sie dafür hielte und umwandelte, stolperte darüber. */
    @Override
    public boolean is(EntityType<?> type) {
        return this.getType() == type;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!super.doHurtTarget(level, target)) {
            return false;
        }
        int seconds = level.getDifficulty() == Difficulty.HARD ? 15 : level.getDifficulty() == Difficulty.NORMAL ? 7 : 0;
        if (target instanceof LivingEntity living && seconds > 0) {
            living.addEffect(new MobEffectInstance(MobEffects.POISON, seconds * 20, 0), this);
        }
        return true;
    }
}
