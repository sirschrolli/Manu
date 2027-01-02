package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassBristleEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassFlitterEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.LiftSwarmEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.PetalWhirlEntity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Iridia, der Schmetterlings-Boss, und was zu ihr gehört (2.0). */
public final class Iridia {
    private Iridia() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // ---------------------------------------------------------------- Wesen

    public static final DeferredHolder<EntityType<?>, EntityType<IridiaEntity>> IRIDIA = ModEntities.ENTITIES.registerEntityType("iridia", IridiaEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(3.8f, 4.0f).eyeHeight(2.4f).fireImmune().notInPeaceful().clientTrackingRange(16).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<GlassFlitterEntity>> FLITTER = ModEntities.ENTITIES.registerEntityType("glass_flitter", GlassFlitterEntity::new,
            MobCategory.MONSTER, builder -> builder.sized(0.75f, 0.65f).eyeHeight(0.3f).notInPeaceful().clientTrackingRange(6).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<GlassBristleEntity>> BRISTLE = ModEntities.ENTITIES.registerEntityType("glass_bristle", GlassBristleEntity::new,
            MobCategory.MISC, builder -> builder.sized(0.35f, 0.3f).noSave().noSummon().clientTrackingRange(6).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<PetalWhirlEntity>> WHIRL = ModEntities.ENTITIES.registerEntityType("petal_whirl", PetalWhirlEntity::new,
            MobCategory.MISC, builder -> builder.sized(1.0f, 2.0f).noSave().noSummon().clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<LiftSwarmEntity>> SWARM = ModEntities.ENTITIES.registerEntityType("lift_swarm", LiftSwarmEntity::new,
            MobCategory.MISC, builder -> builder.sized(1.0f, 1.0f).noSave().noSummon().clientTrackingRange(8).updateInterval(1));

    // ---------------------------------------------------------------- Laute (tools/audio/iridia_klang.py)

    /** Sie ruft: Flügel, immer mehr, und eine Spieluhr, die aus der Ferne näher kommt. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CALL = sound("call");
    // die Raupe
    public static final DeferredHolder<SoundEvent, SoundEvent> CATERPILLAR_AMBIENT = sound("caterpillar_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> CATERPILLAR_HURT = sound("caterpillar_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> HISS = sound("hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRAWL = sound("crawl");
    public static final DeferredHolder<SoundEvent, SoundEvent> BITE_WARN = sound("bite_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> BITE = sound("bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIT_WARN = sound("spit_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIT = sound("spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRISTLES_WARN = sound("bristles_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRISTLES = sound("bristles");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRISTLE_HIT = sound("bristle_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROLL = sound("roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRASH = sound("crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> DAZED = sound("dazed");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIN = sound("spin");
    // die Puppe
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRYSALIS_HURT = sound("chrysalis_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT = sound("heartbeat");
    public static final DeferredHolder<SoundEvent, SoundEvent> PULSE_WARN = sound("pulse_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> PULSE = sound("pulse");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRACK = sound("crack");
    public static final DeferredHolder<SoundEvent, SoundEvent> BURST = sound("burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLITTER_CUT = sound("flitter_cut");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLITTER_BREAK = sound("flitter_break");
    // der Falter
    public static final DeferredHolder<SoundEvent, SoundEvent> UNFOLD = sound("unfold");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUTTERFLY_AMBIENT = sound("butterfly_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUTTERFLY_HURT = sound("butterfly_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUTTERFLY_RAGE = sound("butterfly_rage");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAP = sound("flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> EYES_WARN = sound("eyes_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> EYES = sound("eyes");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_WARN = sound("storm_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM = sound("storm");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUST = sound("gust");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHIRL_LOOP = sound("whirl");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWARM_CALL = sound("swarm_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWARM_GATHER = sound("swarm_gather");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWARM_LIFT = sound("swarm_lift");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWARM_DROP = sound("swarm_drop");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIVE_WARN = sound("dive_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIVE = sound("dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT = sound("impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAW_WARN = sound("claw_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAW = sound("claw");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEATH = sound("death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTER = sound("shatter");
    /** Ein Tautropfen zerplatzt. */
    public static final DeferredHolder<SoundEvent, SoundEvent> DEW = sound("dew");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return ModSounds.SOUNDS.register("entity.iridia." + name, id -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(IRIDIA.get(), IridiaEntity.createAttributes().build());
        event.put(FLITTER.get(), GlassFlitterEntity.createAttributes().build());
    }
}
