package io.github.sirschrolli.kingdomsatwar.client.sound;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.mixin.client.ChannelAccess;
import io.github.sirschrolli.kingdomsatwar.mixin.client.SoundEngineAccess;
import io.github.sirschrolli.kingdomsatwar.world.ambience.RoomAcoustics;
import io.github.sirschrolli.kingdomsatwar.world.ambience.RoomAcoustics.Room;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.ChannelAccess.ChannelHandle;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.core.BlockPos;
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
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.EXTEfx;

/**
 * Der Raumklang im Spiel (seit 1.0 Beta 17) – so nah an Dolby Atmos, wie es in Minecraft geht, am besten mit Kopfhörern:
 *
 * <ul>
 * <li>Geräusche kommen aus ihrer Richtung, auch von hinten und oben (die Einstellung „Richtungsabhängiger Ton“ von Minecraft, die diese
 *     Mod beim ersten Start einschaltet),</li>
 * <li>steht eine Wand dazwischen, kommen sie seit 2.0 dort an, wo der Schall wirklich herkommt: durch die offene Tür, um die Ecke, aus dem
 *     Gang ({@link Hearing}) – und so laut und dumpf, wie der Weg lang ist,</li>
 * <li>sie hallen nach, wie es zum Raum passt: lang in Höhlen und Hallen, kaum in der Hütte, gar nicht auf freiem Feld; Fernes hallt mehr als
 *     Nahes,</li>
 * <li>über weite Strecken schluckt die Luft die Höhen, unter Wasser klingt alles dumpf,</li>
 * <li>was lange spielt (Plattenspieler, Schleifen), wird nachgeführt, wenn man um die Ecke geht.</li>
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
    /** AL_SOURCE_SPATIALIZE_SOFT: Auch Aufnahmen in Stereo bekommen Richtung und Entfernung (sonst spielt OpenAL sie flach). */
    private static final int SPATIALIZE = 0x1214;
    private static final int RAYS_PER_TICK = 4;
    private static final float WET = 0.95f;
    /** So weit (Blöcke), bis die Luft gut zwei Drittel der Höhen geschluckt hat. */
    private static final float AIR = 120.0f;

    private static final RoomAcoustics ACOUSTICS = new RoomAcoustics();
    /** Auf welchem Weg ein Geräusch ankommt (im Spiel-Thread berechnet, im Klang-Thread gelesen). */
    private static final Map<SoundInstance, Arrival> WAYS = Collections.synchronizedMap(new WeakHashMap<>());
    /** Was gerade spielt und nachgeführt werden will. */
    private static final Map<SoundInstance, Follow> FOLLOWED = new IdentityHashMap<>();

    private static Room room = Room.OUTDOORS;
    private static Room heard = Room.OUTDOORS;
    private static Room sent = new Room(-1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
    private static @Nullable Level lastLevel;
    private static Vec3 lastEar = Vec3.ZERO;
    private static @Nullable SoundEngine engine;

    private static long context;
    private static volatile boolean ready;
    private static volatile boolean spatializes;
    private static volatile boolean underWater;
    private static int slot;
    private static int effect;
    private static boolean wasUnderWater;
    private static int ticks;

    /** @param sunk die Quelle ist unter Wasser */
    private record Arrival(Hearing.Way way, boolean sunk) {}

    /** Ein laufender Klang: was zuletzt eingestellt war und wann wieder nachgesehen wird. */
    private static final class Follow {
        private final int since;
        private int next;
        private float dull = -1.0f;
        private boolean water;
        private boolean sunk;
        private Vec3 at;

        private Follow(int since, int wait, Vec3 at, boolean sunk) {
            this.since = since;
            this.next = since + wait;
            this.at = at;
            this.sunk = sunk;
        }
    }

    private SpatialSound() {}

    public static boolean enabled() {
        try {
            return ModClientConfig.SPATIAL_SOUND.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    /** Bekommt gerade wirklich alles eine Richtung, auch Aufnahmen in Stereo? */
    static boolean directional() {
        return ready && spatializes && enabled();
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
        directions(on && headphones());
    }

    /** Hört man mit Kopfhörern? Über Lautsprecher verwischt das Kopfmodell die Richtungen, dort ist links einfach links. */
    public static boolean headphones() {
        try {
            return ModClientConfig.HEADPHONES.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    /** Stellt um zwischen Kopfhörern und Lautsprechern. */
    public static void headphones(boolean on) {
        try {
            ModClientConfig.HEADPHONES.set(on);
            ModClientConfig.HEADPHONES.save();
        } catch (IllegalStateException e) {
            KingdomsAtWar.LOGGER.debug("Einstellungen noch nicht geladen – Kopfhörer nicht gespeichert");
        }
        if (enabled()) {
            directions(on);
        }
    }

    /** Die Einstellung „Richtungsabhängiger Ton“ von Minecraft. */
    private static void directions(boolean on) {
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
        if (engine != null) {
            SoundMemory.tick(engine);
        }
        if (!open()) {
            return;
        }
        ticks++;
        Player player = minecraft.player;
        Level level = minecraft.level;
        if (!enabled() || player == null || level == null) {
            room = Room.OUTDOORS;
            underWater = false;
            FOLLOWED.clear();
        } else {
            Vec3 ear = Hearing.ear(minecraft);
            if (level != lastLevel || ear.distanceToSqr(lastEar) > 256.0) {
                ACOUSTICS.reset();
                lastLevel = level;
            }
            lastEar = ear;
            ACOUSTICS.sample(level, ear, RAYS_PER_TICK);
            room = ACOUSTICS.room();
            underWater = player.isEyeInFluid(FluidTags.WATER);
            if (!minecraft.isPaused()) {
                follow(level, ear);
            }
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
        FOLLOWED.clear();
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
            spatializes = AL10.alIsExtensionPresent("AL_SOFT_source_spatialize");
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

    /** Hat das Geräusch einen Ort in der Welt? */
    static boolean placed(SoundInstance sound) {
        SoundSource source = sound.getSource();
        return !sound.isRelative() && sound.getAttenuation() == SoundInstance.Attenuation.LINEAR && source != SoundSource.MUSIC
                && source != SoundSource.MASTER;
    }

    /** Im Spiel-Thread, bevor es losgeht: Auf welchem Weg kommt es an? */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlay(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft minecraft = Minecraft.getInstance();
        engine = event.getEngine();
        if (sound == null || !ready || !enabled() || minecraft.level == null || !minecraft.isSameThread()) {
            return;
        }
        if (sound instanceof Heard voice) {
            FOLLOWED.put(sound, new Follow(ticks, 3, Vec3.ZERO, voice.sunk()));
            return;     // der weiß schon selbst, wie er ankommt
        }
        if (!placed(sound)) {
            return;
        }
        Vec3 ear = Hearing.ear(minecraft);
        Vec3 source = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        if (ear.distanceToSqr(source) < 4.0) {
            return;
        }
        boolean sunk = sunk(minecraft.level, source);
        WAYS.put(sound, new Arrival(Hearing.way(minecraft.level, ear, source), sunk));
        // was sich wiederholt oder lange dauert, wird weiter verfolgt
        FOLLOWED.put(sound, new Follow(ticks, 14, source, sunk));
    }

    /** Klingt es unter Wasser? (Was auf der Oberfläche schwimmt, ein Boot oder der Schwimmer der Angel, nicht.) */
    private static boolean sunk(Level level, Vec3 source) {
        BlockPos at = BlockPos.containing(source);
        return level.getFluidState(at).is(FluidTags.WATER) && level.getFluidState(at.above()).is(FluidTags.WATER);
    }

    /** Ist das Ohr gerade unter Wasser? */
    public static boolean diving() {
        return underWater;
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
        if (sound instanceof Heard voice && voice.start() > 0.0f) {
            // vier gleiche Schleifen ringsum beginnen an vier Stellen
            int buffer = AL10.alGetSourcei(source, AL10.AL_BUFFER);
            int bytes = AL10.alGetBufferi(buffer, AL10.AL_SIZE);
            int rate = AL10.alGetBufferi(buffer, AL10.AL_FREQUENCY);
            int frame = Math.max(1, AL10.alGetBufferi(buffer, AL10.AL_CHANNELS) * AL10.alGetBufferi(buffer, AL10.AL_BITS) / 8);
            if (rate > 0 && bytes > 0) {
                AL10.alSourcef(source, AL11.AL_SEC_OFFSET, bytes / (float) frame / rate * voice.start());
            }
            AL10.alGetError();
        }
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
        if (!ready) {
            return;
        }
        if (sound instanceof Heard voice) {
            spatialize(source);
            filter(source, voice.dull(), 0.0f, voice.echo(), voice.sunk());
            return;
        }
        if (!placed(sound)) {
            return;
        }
        spatialize(source);
        Arrival arrival = WAYS.remove(sound);
        if (arrival == null) {
            // gleich neben dem Ohr: im selben Wasser oder in derselben Luft
            filter(source, 0.0f, 0.0f, 0.75f, underWater);
            return;
        }
        Hearing.Way way = arrival.way();
        if (!(sound instanceof TickableSoundInstance)) {
            place(source, way.from());
        }
        filter(source, way.dull(), way.path(), nearness(way.path()), arrival.sunk());
    }

    /** Manche Klänge von Minecraft sind in Stereo aufgenommen (Hörner, der Wither, Trockengras): Auch sie sollen von dort kommen, wo sie sind. */
    private static void spatialize(int source) {
        if (spatializes) {
            AL10.alSourcei(source, SPATIALIZE, AL10.AL_TRUE);
            AL10.alGetError();
        }
    }

    /** Nahes klingt trocken, Fernes nach dem Raum dazwischen. */
    private static float nearness(float path) {
        return clamp(0.62f + path / 60.0f, 0.62f, 1.0f);
    }

    private static void place(int source, Vec3 at) {
        AL10.alSource3f(source, AL10.AL_POSITION, (float) at.x, (float) at.y, (float) at.z);
        AL10.alGetError();
    }

    /**
     * Stellt ein, wie dumpf und wie verhallt eine Quelle klingt (im Klang-Thread). {@code sunk}: Sie ist unter Wasser. Wer selbst taucht, hört dort unten
     * recht klar, aber fast nichts mehr von der Welt darüber – und wer am Ufer steht, das Wasser nur dumpf.
     */
    private static void filter(int source, float dull, float path, float echo, boolean sunk) {
        float highs = (1.0f - 0.93f * dull) * (float) Math.exp(-path / AIR);
        float level = 1.0f - 0.45f * dull;
        if (underWater) {
            highs *= sunk ? 0.55f : 0.09f;
            level *= sunk ? 1.0f : 0.62f;
        } else if (sunk) {
            highs *= 0.3f;
            level *= 0.75f;
        }
        int filter = EXTEfx.alGenFilters();
        EXTEfx.alFilteri(filter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
        EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, clamp(level, 0.0f, 1.0f));
        EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, clamp(highs, 0.0f, 1.0f));
        AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, filter);
        // in den Hall geht auch, was hinter der Wand ist – nur etwas dumpfer
        EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, clamp((1.0f - 0.25f * dull) * echo, 0.0f, 1.0f));
        EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, clamp((1.0f - 0.7f * dull) * (float) Math.exp(-path / AIR), 0.0f, 1.0f));
        AL11.alSource3i(source, EXTEfx.AL_AUXILIARY_SEND_FILTER, slot, 0, filter);
        AL10.alSourcef(source, EXTEfx.AL_ROOM_ROLLOFF_FACTOR, 0.8f);
        EXTEfx.alDeleteFilters(filter);   // OpenAL hat sich die Werte gemerkt
        AL10.alGetError();
    }

    // =====================================================================================
    // Laufende Klänge nachführen
    // =====================================================================================

    /** Was noch spielt, klingt weiter richtig, wenn man geht, sich eine Tür schließt oder man untertaucht. */
    private static void follow(Level level, Vec3 ear) {
        if (engine == null || FOLLOWED.isEmpty()) {
            return;
        }
        Map<SoundInstance, ChannelHandle> channels = ((SoundEngineAccess) engine).kingdomsatwar$channels();
        int searches = 0;
        Iterator<Map.Entry<SoundInstance, Follow>> all = FOLLOWED.entrySet().iterator();
        while (all.hasNext()) {
            Map.Entry<SoundInstance, Follow> entry = all.next();
            SoundInstance sound = entry.getKey();
            Follow follow = entry.getValue();
            if (ticks < follow.next) {
                continue;
            }
            ChannelHandle handle = channels.get(sound);
            if (handle == null || handle.isStopped()) {
                if (ticks - follow.since > 20) {
                    all.remove();
                }
                continue;
            }
            if (sound instanceof Heard voice) {
                follow.next = ticks + 3;
                float dull = voice.dull();
                if (Math.abs(dull - follow.dull) > 0.03f || follow.water != underWater) {
                    follow.dull = dull;
                    follow.water = underWater;
                    float echo = voice.echo();
                    boolean sunk = follow.sunk;
                    handle.execute(channel -> filter(((ChannelAccess) channel).kingdomsatwar$source(), dull, 0.0f, echo, sunk));
                }
            } else if (searches < 2) {
                // kurze Laute sind längst vorbei; was jetzt noch spielt, spielt länger
                searches++;
                follow.next = ticks + 8;
                Vec3 source = new Vec3(sound.getX(), sound.getY(), sound.getZ());
                Hearing.Way way = Hearing.way(level, ear, source);
                boolean moves = sound instanceof TickableSoundInstance;
                boolean sunk = sunk(level, source);
                if (Math.abs(way.dull() - follow.dull) > 0.03f || follow.water != underWater || follow.sunk != sunk || way.from().distanceToSqr(follow.at) > 0.5) {
                    follow.dull = way.dull();
                    follow.water = underWater;
                    follow.sunk = sunk;
                    follow.at = way.from();
                    handle.execute(channel -> {
                        int id = ((ChannelAccess) channel).kingdomsatwar$source();
                        if (!moves) {
                            place(id, way.from());
                        }
                        filter(id, way.dull(), way.path(), nearness(way.path()), sunk);
                    });
                }
            }
        }
    }
}
