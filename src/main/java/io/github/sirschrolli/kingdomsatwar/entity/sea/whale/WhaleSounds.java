package io.github.sirschrolli.kingdomsatwar.entity.sea.whale;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Laute der Wale (tools/audio/wal_klang.py; die Gesänge sind echte Aufnahmen). */
public final class WhaleSounds {
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOW = register("entity.whale.blow");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAP = register("entity.whale.leap");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRASH = register("entity.whale.crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLAP = register("entity.whale.slap");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLICKS = register("entity.whale.clicks");
    public static final DeferredHolder<SoundEvent, SoundEvent> TUSK = register("entity.whale.tusk");
    public static final DeferredHolder<SoundEvent, SoundEvent> SONG = register("entity.whale.song");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEEP_SONG = register("entity.whale.deep_song");
    public static final DeferredHolder<SoundEvent, SoundEvent> HURT = register("entity.whale.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEATH = register("entity.whale.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORCA_CALL = register("entity.orca.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> BITE = register("entity.orca.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> NARWHAL_CALL = register("entity.narwhal.call");

    private WhaleSounds() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return ModSounds.SOUNDS.register(name, id -> SoundEvent.createVariableRangeEvent(id));
    }
}
