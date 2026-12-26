package io.github.sirschrolli.kingdomsatwar.client.sound;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.mixin.client.ChannelAccess;
import io.github.sirschrolli.kingdomsatwar.world.ambience.RoomAcoustics;
import io.github.sirschrolli.kingdomsatwar.world.ambience.RoomAcoustics.Room;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import org.jspecify.annotations.Nullable;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.EXTEfx;
import org.lwjgl.openal.ALC;

/**
 * Der Raumklang im Spiel (seit 1.0 Beta 17) – so nah an Dolby Atmos, wie es in Minecraft geht, am besten mit Kopfhörern:
 *
 * <ul>
 * <li>Geräusche kommen aus ihrer Richtung, auch von hinten und oben (die Einstellung „Richtungsabhängiger Ton“ von Minecraft, die diese
 *     Mod beim ersten Start einschaltet),</li>
 * <li>sie hallen nach, wie es zum Raum passt: lang in Höhlen und Hallen, kaum in der Hütte, gar nicht auf freiem Feld,</li>
 * <li>hinter Wänden klingen sie dumpf, unter Wasser alles.</li>
 * </ul>
 *
 * <p>Den Raum misst {@link RoomAcoustics} mit ein paar Strahlen je Tick. Den Hall rechnet OpenAL (die Erweiterung EFX); fehlt sie,
 * bleibt es beim gewohnten Klang. Musik, Erzähler und Menüs sind nie verhallt. Die Musik der Mod ist schon räumlich gemischt
 * ({@code tools/audio/raumklang.py}) und geht deshalb unverändert auf die beiden Ohren.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class SpatialSound {
    /** AL_DIRECT_CHANNELS_SOFT: Stereo nicht noch einmal durch das Kopfmodell schicken. */
    private static final int DIRECT_CHANNELS = 0x1033;
    private static final int RAYS_PER_TICK = 4;
    private static final float WET = 0.95f;

    private static final RoomAcoustics ACOUSTICS = new RoomAcoustics();
    /** Wie dumpf ein Geräusch ankommt (im Spiel-Thread berechnet, im Klang-Thread gelesen). */
    private static final Map<SoundInstance, Float> MUFFLED = Collections.synchronizedMap(new WeakHashMap<>());

    private static Room room = Room.OUTDOORS;
    private static Room heard = Room.OUTDOORS;
    private static Room sent = new Room(-1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
    private static @Nullable Level lastLevel;
    private static Vec3 lastEar = Vec3.ZERO;

    private static long context;
    private static volatile boolean ready;
    private static volatile boolean underWater;
    private static int slot;
    private static int effect;
    private static boolean wasUnderWater;

    private SpatialSound() {}

    public static boolean enabled() {
        try {
            return ModClientConfig.SPATIAL_SOUND.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    /** Der Raum, in dem man gerade steht (für die Vorführung und Messungen). */
    public static Room room() {
        return room;
    }

    // =====================================================================================
    // Beim ersten Start einschalten
    // =====================================================================================

    /** Schaltet den Raumklang um – mitsamt der Einstellung von Minecraft, von der die Richtungen kommen. */
    public static void set(boolean on) {
        try {
            ModClientConfig.SPATIAL_SOUND.set(on);
            ModClientConfig.SPATIAL_SOUND_SET.set(true);
            ModClientConfig.SPATIAL_SOUND.save();
        } catch (IllegalStateException e) {
            KingdomsAtWar.LOGGER.debug("Einstellungen noch nicht geladen – Raumklang nicht gespeichert");
        }
        var option = Minecraft.getInstance().options.directionalAudio();
        if (option.get() != on) {
            option.set(on);
            Minecraft.getInstance().options.save();
        }
    }

    private static void introduce(Minecraft minecraft) {
        // einmal, sobald der Titelbildschirm steht (dann ist der Klang geladen); wer es wieder ausschaltet, wird nicht noch einmal gefragt
        if (minecraft.gui.overlay() != null || minecraft.gui.screen() == null && minecraft.level == null) {
            return;
        }
        try {
            if (ModClientConfig.SPATIAL_SOUND_SET.get()) {
                return;
            }
        } catch (IllegalStateException e) {
            return;
        }
        if (enabled()) {
            set(true);
        } else {
            ModClientConfig.SPATIAL_SOUND_SET.set(true);
            ModClientConfig.SPATIAL_SOUND_SET.save();
        }
    }

    // =====================================================================================
    // Der Raum
    // =====================================================================================

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        introduce(minecraft);
        if (!open()) {
            return;
        }
        Player player = minecraft.player;
        Level level = minecraft.level;
        if (!enabled() || player == null || level == null) {
            room = Room.OUTDOORS;
            underWater = false;
        } else {
            Vec3 ear = minecraft.gameRenderer.mainCamera().position();
            if (level != lastLevel || ear.distanceToSqr(lastEar) > 256.0) {
                ACOUSTICS.reset();
                lastLevel = level;
            }
            lastEar = ear;
            ACOUSTICS.sample(level, ear, RAYS_PER_TICK);
            room = ACOUSTICS.room();
            underWater = player.isEyeInFluid(FluidTags.WATER);
        }
        heard = heard.towards(room, 0.12f);
        if (!heard.near(sent) || underWater != wasUnderWater) {
            wasUnderWater = underWater;
            sent = heard;
            send(heard, underWater);
        }
    }

    /** Legt die Hallstrecke an, sobald ein neues Klanggerät offen ist; {@code false}: Es geht nicht (oder noch nicht). */
    private static boolean open() {
        long current;
        try {
            current = ALC10.alcGetCurrentContext();
        } catch (IllegalStateException | UnsatisfiedLinkError e) {
            return false;
        }
        if (current == context) {
            return ready;
        }
        context = current;
        ready = false;
        slot = 0;
        effect = 0;
        if (current == 0L) {
            return false;
        }
        try {
            ALCCapabilities capabilities = ALC.createCapabilities(ALC10.alcGetContextsDevice(current));
            if (!capabilities.ALC_EXT_EFX || AL.getCapabilities() == null) {
                KingdomsAtWar.LOGGER.info("Raumklang: Dieses Klanggerät kann keinen Hall");
                return false;
            }
            AL10.alGetError();
            slot = EXTEfx.alGenAuxiliaryEffectSlots();
            effect = EXTEfx.alGenEffects();
            EXTEfx.alEffecti(effect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_EAXREVERB);
            if (AL10.alGetError() != AL10.AL_NO_ERROR) {
                return false;
            }
            EXTEfx.alAuxiliaryEffectSloti(slot, EXTEfx.AL_EFFECTSLOT_AUXILIARY_SEND_AUTO, AL10.AL_TRUE);
            EXTEfx.alAuxiliaryEffectSlotf(slot, EXTEfx.AL_EFFECTSLOT_GAIN, 0.0f);
            sent = new Room(-1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
            ready = AL10.alGetError() == AL10.AL_NO_ERROR;
            return ready;
        } catch (IllegalStateException e) {
            KingdomsAtWar.LOGGER.warn("Raumklang: Der Hall lässt sich nicht einrichten", e);
            return false;
        }
    }

    /** Stellt den Hall auf diesen Raum ein. */
    private static void send(Room r, boolean water) {
        float metres = Math.max(1.0f, r.size() * 2.0f);
        float decay = water ? 1.6f : clamp(r.decay(), 0.1f, 12.0f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_DENSITY, clamp(r.size() / 9.0f, 0.15f, 1.0f));
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_DIFFUSION, 0.92f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_GAIN, 0.36f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_GAINHF, water ? 0.12f : clamp(r.brightness(), 0.0f, 1.0f));
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_GAINLF, 0.85f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_DECAY_TIME, decay);
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_DECAY_HFRATIO, water ? 0.25f : clamp(0.35f + 0.5f * r.brightness(), 0.1f, 2.0f));
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_DECAY_LFRATIO, 1.08f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_REFLECTIONS_GAIN, clamp(0.75f / (float) Math.sqrt(metres / 4.0f), 0.05f, 0.9f));
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_REFLECTIONS_DELAY, clamp(metres / 343.0f, 0.003f, 0.2f));
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_LATE_REVERB_GAIN, 1.35f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_LATE_REVERB_DELAY, clamp(metres / 343.0f * 1.4f, 0.005f, 0.1f));
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_AIR_ABSORPTION_GAINHF, 0.994f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_ROOM_ROLLOFF_FACTOR, 0.0f);
        EXTEfx.alAuxiliaryEffectSloti(slot, EXTEfx.AL_EFFECTSLOT_EFFECT, effect);
        EXTEfx.alAuxiliaryEffectSlotf(slot, EXTEfx.AL_EFFECTSLOT_GAIN, water ? 0.5f : clamp(r.strength() * WET, 0.0f, 1.0f));
        AL10.alGetError();   // ein Gerät, das einen Wert nicht mag, soll nicht das nächste Geräusch dafür verantwortlich machen
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    // =====================================================================================
    // Die Geräusche
    // =====================================================================================

    private static boolean placed(SoundInstance sound) {
        SoundSource source = sound.getSource();
        return !sound.isRelative() && sound.getAttenuation() == SoundInstance.Attenuation.LINEAR && source != SoundSource.MUSIC
                && source != SoundSource.MASTER;
    }

    /** Im Spiel-Thread, bevor es losgeht: Steht eine Wand dazwischen? */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlay(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft minecraft = Minecraft.getInstance();
        if (sound == null || !ready || !enabled() || minecraft.level == null || !minecraft.isSameThread() || sound.isLooping() || !placed(sound)) {
            return;
        }
        Vec3 ear = minecraft.gameRenderer.mainCamera().position();
        Vec3 source = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        double distance = ear.distanceToSqr(source);
        if (distance < 4.0 || distance > 96.0 * 96.0) {
            return;
        }
        float muffled = RoomAcoustics.muffling(minecraft.level, ear, source);
        if (muffled > 0.02f) {
            MUFFLED.put(sound, muffled);
        }
    }

    /** Im Klang-Thread, sobald es spielt: durch den Raum schicken und dämpfen. */
    @SubscribeEvent
    static void onSource(PlaySoundSourceEvent event) {
        shape(event.getSound(), ((ChannelAccess) event.getChannel()).kingdomsatwar$source());
    }

    @SubscribeEvent
    static void onStream(PlayStreamingSourceEvent event) {
        shape(event.getSound(), ((ChannelAccess) event.getChannel()).kingdomsatwar$source());
    }

    private static void shape(SoundInstance sound, int source) {
        if (!enabled()) {
            return;
        }
        if (sound.isRelative() || sound.getSource() == SoundSource.MUSIC) {
            // Musik, Klangteppiche und der Erzähler: genau so auf die Ohren, wie sie aufgenommen sind
            if (AL10.alIsExtensionPresent("AL_SOFT_direct_channels")) {
                AL10.alSourcei(source, DIRECT_CHANNELS, AL10.AL_TRUE);
                AL10.alGetError();
            }
            return;
        }
        if (!ready || !placed(sound)) {
            return;
        }
        Float muffled = MUFFLED.remove(sound);
        float wall = muffled == null ? 0.0f : muffled;
        float highs = 1.0f - 0.93f * wall;
        float level = 1.0f - 0.45f * wall;
        if (underWater) {
            highs *= 0.16f;
            level *= 0.85f;
        }
        int filter = EXTEfx.alGenFilters();
        EXTEfx.alFilteri(filter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
        if (highs < 0.98f) {
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, level);
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, highs);
            AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, filter);
        }
        // in den Hall geht auch, was hinter der Wand ist – nur etwas dumpfer
        EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, 1.0f - 0.25f * wall);
        EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, 1.0f - 0.7f * wall);
        AL11.alSource3i(source, EXTEfx.AL_AUXILIARY_SEND_FILTER, slot, 0, filter);
        AL10.alSourcef(source, EXTEfx.AL_ROOM_ROLLOFF_FACTOR, 0.8f);
        EXTEfx.alDeleteFilters(filter);   // OpenAL hat sich die Werte gemerkt
        AL10.alGetError();
    }
}
