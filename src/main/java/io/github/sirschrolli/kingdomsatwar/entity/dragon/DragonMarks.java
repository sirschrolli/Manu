package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Was ein Drache erlebt hat, sieht man ihm an (seit 2.0): Wer dem Tod entkommt und wieder gesund wird, behält eine Narbe (bis zu drei: am Hals, an der Hüfte, über dem Auge),
 * und für jeden Boss, bei dessen Fall er dabei war, trägt er einen goldenen Ring am Schwanz (bis zu fünf).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DragonMarks {
    public static final int SCARS = 3;
    public static final int RINGS = 5;
    /** Unter diesem Anteil am Leben war es knapp, über dem zweiten ist es verheilt. */
    private static final float CLOSE_CALL = 0.15f;
    private static final float HEALED = 0.7f;
    private static final double THERE = 56.0;

    private final DragonEntity dragon;
    private final Set<Identifier> trophies = new LinkedHashSet<>();
    private int scars;
    private boolean wounded;

    DragonMarks(DragonEntity dragon) {
        this.dragon = dragon;
    }

    /** Beides in einer Zahl für den Bildschirm: unten zwei Bits Narben, darüber die Ringe. */
    int packed() {
        return Math.min(SCARS, this.scars) | Math.min(RINGS, this.trophies.size()) << 2;
    }

    static int scars(int packed) {
        return packed & 3;
    }

    static int rings(int packed) {
        return packed >> 2;
    }

    void tick() {
        float share = this.dragon.getHealth() / this.dragon.getMaxHealth();
        if (!this.wounded && share < CLOSE_CALL && this.dragon.isAlive() && this.dragon.isTame()) {
            this.wounded = true;
        } else if (this.wounded && share > HEALED) {
            this.wounded = false;
            if (this.scars < SCARS) {
                this.scars++;
                this.dragon.showMarks();
                this.tell(Component.translatable("message.kingdomsatwar.dragon_scar", this.dragon.getDisplayName()));
            }
        }
    }

    /** Ein Boss ist gefallen, und er war dabei. */
    public boolean honour(LivingEntity boss) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(boss.getType());
        if (!this.trophies.add(id)) {
            return false;
        }
        this.dragon.showMarks();
        if (this.trophies.size() <= RINGS) {
            this.tell(Component.translatable("message.kingdomsatwar.dragon_ring", this.dragon.getDisplayName(), boss.getType().getDescription()));
            this.dragon.playSound(ModSounds.DRAGON_PURR.get(), 1.2f, this.dragon.getVoicePitch());
        }
        return true;
    }

    /** (für Vorführungen) So viele Narben und Ringe, als hätte er sie sich verdient. */
    public void wear(int scars, int rings) {
        this.scars = Math.clamp(scars, 0, SCARS);
        this.trophies.clear();
        for (int i = 0; i < rings; i++) {
            this.trophies.add(KingdomsAtWar.id("vorfuehrung_" + i));
        }
        this.dragon.showMarks();
    }

    private void tell(Component text) {
        if (this.dragon.getOwner() instanceof ServerPlayer owner) {
            owner.sendSystemMessage(text.copy().withStyle(ChatFormatting.GOLD));
        }
    }

    void save(ValueOutput output) {
        output.putInt("DragonScars", this.scars);
        output.putBoolean("DragonWounded", this.wounded);
        output.store("DragonTrophies", Identifier.CODEC.listOf(), java.util.List.copyOf(this.trophies));
    }

    void load(ValueInput input) {
        this.scars = Math.clamp(input.getIntOr("DragonScars", 0), 0, SCARS);
        this.wounded = input.getBooleanOr("DragonWounded", false);
        this.trophies.clear();
        input.read("DragonTrophies", Identifier.CODEC.listOf()).ifPresent(this.trophies::addAll);
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || !BossParty.isBoss(victim) && !victim.typeHolder().is(Tags.EntityTypes.BOSSES)) {
            return;
        }
        for (DragonEntity dragon : level.getEntitiesOfClass(DragonEntity.class, victim.getBoundingBox().inflate(THERE), d -> d.isTame() && d.isAlive())) {
            if (dragon.getOwner() instanceof ServerPlayer owner && owner.level() == level && owner.distanceToSqr(victim) < THERE * THERE * 4.0) {
                dragon.marks().honour(victim);
            }
        }
    }
}
