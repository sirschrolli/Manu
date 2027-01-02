package io.github.sirschrolli.kingdomsatwar.client.sound;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Habitat;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.jspecify.annotations.Nullable;

/**
 * Auch die Klänge von Minecraft, die sonst flach auf beiden Ohren liegen, bekommen einen Ort (seit 2.0):
 *
 * <ul>
 * <li>die Schleifen des Nethers und unter Wasser stehen in vier Richtungen ringsum in der Welt; dreht man den Kopf, bleiben sie, wo sie sind,</li>
 * <li>ihre Zurufe (Stöhnen, Blasen, Trümmer) erklingen an einer wirklichen Stelle in der Nähe,</li>
 * <li>die Höhlenstimmung kommt aus dem Dunkel, das Minecraft dafür gefunden hat, statt dicht neben dem Kopf zu liegen.</li>
 * </ul>
 *
 * <p>Aufnahmen in Stereo, die schon einen Ort haben (der Schrei des Withers, das Horn), macht {@link SpatialSound} hörbar gerichtet. Musik, Menüs und das
 * Rauschen des eigenen Elytraflugs bleiben, wie sie sind. Es gilt weiter der Regler „Umgebung“, und ohne Raumklang klingt alles wie immer.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class OpenAir {
    private static final double AWAY = 13.0;
    private static final Map<SoundEvent, FlatLoop[]> RINGS = new HashMap<>();
    /** Hat Minecraft eine Schleife spielen wollen, die jetzt hier läuft? (Erst dann übernehmen wir sie.) */
    private static boolean taken;
    private static @Nullable Level lastLevel;

    private OpenAir() {}

    /** Gehört dieser Klang zu denen, die ringsum stehen sollen? */
    private static boolean loops(Identifier id) {
        return id.getNamespace().equals("minecraft") && id.getPath().startsWith("ambient.") && id.getPath().endsWith(".loop");
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onPlay(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft minecraft = Minecraft.getInstance();
        if (sound == null || sound instanceof Heard || minecraft.level == null || minecraft.player == null || !minecraft.isSameThread() || !SpatialSound.directional()) {
            return;
        }
        Identifier id = sound.getIdentifier();
        if (!id.getNamespace().equals("minecraft") || !id.getPath().startsWith("ambient.")) {
            return;
        }
        String name = id.getPath();
        if (loops(id)) {
            event.setSound(null);       // läuft in tick() weiter, viermal ringsum
            taken = true;
        } else if (name.contains("additions") && sound.isRelative()) {
            boolean below = name.startsWith("ambient.underwater");
            Vec3 at = somewhere(minecraft.level, Hearing.ear(minecraft), below, minecraft.level.getRandom());
            Hearing.Way way = Hearing.way(minecraft.level, Hearing.ear(minecraft), at);
            replace(event, new Repeat(sound, way.from(), 1.0f, way.dull() * 0.7f, true).sunk(below), way.dull());
        } else if (!sound.isRelative() && (name.equals("ambient.cave") || name.endsWith(".mood"))) {
            // Minecraft hat eine dunkle Stelle gefunden, spielt aber dicht am Kopf: hinausrücken bis dorthin
            Vec3 ear = Hearing.ear(minecraft);
            Vec3 way = new Vec3(sound.getX(), sound.getY(), sound.getZ()).subtract(ear);
            if (way.lengthSqr() > 0.001 && way.lengthSqr() < 64.0) {
                Vec3 at = toward(minecraft.level, ear, way.normalize(), minecraft.level.getRandom());
                Hearing.Way heard = Hearing.way(minecraft.level, ear, at);
                replace(event, new Repeat(sound, heard.from(), 0.95f, Math.min(0.5f, heard.dull()), true), heard.dull());
            }
        }
    }

    private static void replace(PlaySoundEvent event, Repeat repeat, float dull) {
        event.setSound(repeat);
        Trace.sound(repeat.getIdentifier().getPath().replace("ambient.", "mc."), new Vec3(repeat.getX(), repeat.getY(), repeat.getZ()), 0.8f, dull);
    }

    /** Eine wirkliche Stelle in der Nähe: in der Luft der Höhle, auf dem Boden, unter Wasser irgendwo ringsum. */
    private static Vec3 somewhere(Level level, Vec3 ear, boolean water, RandomSource random) {
        AirField field = Hearing.field();
        Vec3 at = water ? null : field != null ? field.somewhere(level, 6, 24, false, random) : Habitat.floor(level, ear, 7, 26, random);
        if (at != null) {
            return at;
        }
        double angle = random.nextDouble() * Math.PI * 2.0;
        double away = 7.0 + random.nextDouble() * 14.0;
        return ear.add(Math.cos(angle) * away, random.nextDouble() * 10.0 - 6.0, Math.sin(angle) * away);
    }

    /** Von den erreichbaren Stellen die, die am ehesten in dieser Richtung liegt. */
    private static Vec3 toward(Level level, Vec3 ear, Vec3 way, RandomSource random) {
        AirField field = Hearing.field();
        Vec3 best = ear.add(way.scale(14.0 + random.nextInt(8)));
        double fit = 0.4;
        for (int i = 0; field != null && i < 10; i++) {
            Vec3 at = field.somewhere(level, 9, 26, false, random);
            if (at != null && at.subtract(ear).normalize().dot(way) > fit) {
                fit = at.subtract(ear).normalize().dot(way);
                best = at;
            }
        }
        return best;
    }

    // =====================================================================================
    // Die Schleifen
    // =====================================================================================

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.level != lastLevel) {
            lastLevel = minecraft.level;
            RINGS.clear();
            taken = false;
        }
        if (!taken || minecraft.level == null || player == null || minecraft.isPaused()) {
            return;
        }
        SoundEvent air = minecraft.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, player.position()).loop().map(Holder::value).orElse(null);
        if (air != null && loops(air.location())) {
            RINGS.computeIfAbsent(air, k -> new FlatLoop[4]);
        }
        if (player.isUnderWater()) {
            RINGS.computeIfAbsent(SoundEvents.AMBIENT_UNDERWATER_LOOP, k -> new FlatLoop[4]);
        }
        Vec3 ear = Hearing.ear(minecraft);
        Iterator<Map.Entry<SoundEvent, FlatLoop[]>> it = RINGS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<SoundEvent, FlatLoop[]> entry = it.next();
            SoundEvent loop = entry.getKey();
            boolean wanted = loop == SoundEvents.AMBIENT_UNDERWATER_LOOP ? player.isUnderWater() : loop == air;
            FlatLoop[] ring = entry.getValue();
            boolean silent = true;
            for (int i = 0; i < 4; i++) {
                FlatLoop voice = ring[i];
                if (voice != null && voice.over()) {
                    voice = null;
                    ring[i] = null;
                }
                if (voice == null && wanted) {
                    voice = new FlatLoop(loop, (i * 0.25f + 0.03f) % 1.0f);
                    ring[i] = voice;
                    voice.place(ear, i, true);
                    minecraft.getSoundManager().play(voice);
                }
                if (voice != null) {
                    silent = false;
                    voice.wanted = wanted;
                    voice.place(ear, i, false);
                }
            }
            if (silent && !wanted) {
                it.remove();
            }
        }
    }

    /** Eine von vier Schleifen ringsum: dieselbe Aufnahme, an anderer Stelle begonnen. Vier zusammen sind so laut wie vorher die eine. */
    private static final class FlatLoop extends AbstractTickableSoundInstance implements Heard {
        private final float start;
        private final boolean sunk;
        private final long born = Util.getMillis();
        private boolean wanted = true;

        private FlatLoop(SoundEvent event, float start) {
            super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.start = start;
            this.sunk = event == SoundEvents.AMBIENT_UNDERWATER_LOOP;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0f;
            this.relative = false;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        private void place(Vec3 ear, int side, boolean now) {
            double angle = side * Math.PI / 2.0 + 0.35;
            Vec3 to = ear.add(Math.cos(angle) * AWAY, 2.0, Math.sin(angle) * AWAY);
            boolean far = now || to.distanceToSqr(this.x, this.y, this.z) > 900.0;
            this.x = far ? to.x : Mth.lerp(0.2, this.x, to.x);
            this.y = far ? to.y : Mth.lerp(0.2, this.y, to.y);
            this.z = far ? to.z : Mth.lerp(0.2, this.z, to.z);
        }

        @Override
        public @Nullable WeighedSoundEvents getOrResolve(SoundManager manager) {
            WeighedSoundEvents events = super.getOrResolve(manager);
            Sound flat = this.sound;
            if (flat != null && flat.shouldStream()) {
                // Gestreamtes kann nicht mittendrin beginnen, und es gibt nur eine Handvoll Plätze dafür: diese hier ganz laden
                this.sound = new Sound(flat.getLocation(), flat.getVolume(), flat.getPitch(), flat.getWeight(), flat.getType(), false, flat.shouldPreload(), flat.getAttenuationDistance());
            }
            return events;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            this.volume = Mth.clamp(this.volume + (this.wanted ? 0.0125f : -0.0125f), 0.0f, 0.5f);
            if (!this.wanted && this.volume <= 0.0f) {
                this.stop();
            }
        }

        @Override
        public float dull() {
            return 0.0f;
        }

        @Override
        public float start() {
            return this.start;
        }

        @Override
        public boolean sunk() {
            return this.sunk;
        }

        private boolean over() {
            return this.isStopped() || Util.getMillis() - this.born > 4000L && !Minecraft.getInstance().getSoundManager().isActive(this);
        }
    }
}
