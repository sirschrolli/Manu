package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfiles;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Spielt die Klangwelten der Biome ({@link AmbienceProfiles}) – der eigenen, der Standard-Biome und (seit 0.79) aller
 * übrigen: Für jedes Biom ohne eigene Klangwelt gibt es eine nach seinen Merkmalen, nur der Nether bleibt bei Minecraft.
 *
 * <p>Seit 0.79 ist jedes Biom <b>sofort zu hören</b>: Wer es betritt, hört nach einer halben Sekunde seinen ersten
 * Einzelklang, und seine Teppiche setzen gleich ein. Der Grundteppich eines Bioms (Wind, Brandung, das Dröhnen einer fremden
 * Welt) verstummt nie ganz – er atmet nur, wird leiser und wieder lauter –, die übrigen kommen und gehen mit kurzen Pausen.
 * Solange ein Teppich klingt, wird er nachgeregelt: nach Tageszeit, nach Dach über dem Kopf (in Häusern und Höhlen wird der
 * Wind zum Hauch), nach Regen, nach Höhe und unter Wasser. Beim Wechsel des Bioms blenden die Klangwelten in zwei Sekunden
 * ineinander. Einzelklänge erklingen alle paar Sekunden an einem zufälligen Ort ringsum – rauschendes Laub, ein Vogel im
 * Baum, ein Bussard hoch oben, ein Drache in der Ferne.
 *
 * <p>Wie laut das alles ist, stellt ein eigener Regler ein: „Biom-Klänge“ in den Musik- und Toneinstellungen von Minecraft
 * ({@code client.ambience.SoundSettings}; derselbe Wert steht in den Einstellungen der Mod,
 * {@link ModClientConfig#BIOME_AMBIENCE_VOLUME}). Die Klänge hängen darum nicht mehr am Regler „Umgebung“.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BiomeAmbience {
    /** So lange (Ticks) muss ein neues Biom unter den Füßen bleiben, bevor die Klangwelt wechselt. */
    private static final int SETTLE_TICKS = 8;
    /** Überblenden zwischen zwei Klangwelten (Anteil je Tick). */
    private static final float BLEND_STEP = 1.0f / 40.0f;
    /** Mindestabstand zwischen zwei Einzelklängen (dazu bis zu anderthalbmal so viel zufällig) und zwischen zwei gleichen. */
    private static final int SPOT_GAP = 60;
    private static final int SAME_SPOT_GAP = 240;
    /** Einzelklänge erklingen öfter, als ihre Rate je Minute sagt (seit 0.79: dichter). */
    private static final float SPOT_DENSITY = 1.7f;
    /** Grundlautstärke der Teppiche (sie sollen tragen, nicht vordrängen). */
    private static final float BED_GAIN = 0.7f;
    /** So leise wird der Grundteppich eines Bioms höchstens, wenn er gerade „aus“ ist (er verstummt nie ganz). */
    private static final float PRIMARY_FLOOR = 0.4f;
    /** In welcher Lautstärke-Gruppe die Biom-Klänge laufen: nur Gesamtlautstärke und der eigene Regler gelten. */
    private static final SoundSource SOURCE = SoundSource.MASTER;
    /** Wann jeder Teppich gerade klingt (an/aus und bis wann). */
    private static final Map<String, Gate> GATES = new HashMap<>();

    /** Nur zur Prüfung: startende Teppiche und Einzelklänge ins Log schreiben. */
    private static final boolean DEBUG = Boolean.getBoolean("kingdomsatwar.ambienceDebug");
    private static final Map<String, BedSound> BEDS = new HashMap<>();
    private static final Map<AmbienceProfile, Float> WEIGHTS = new HashMap<>();
    private static final Map<String, Integer> LAST_SPOT = new HashMap<>();
    private static @Nullable ClientLevel lastLevel;
    private static @Nullable AmbienceProfile current;
    private static @Nullable ResourceKey<Biome> candidate;
    private static int candidateTicks;
    private static int ticks;
    private static int nextSpot;
    /** Ein neues Biom wurde betreten: Der nächste Einzelklang ist sein Gruß (sofort, ohne Würfeln). */
    private static boolean welcome;
    // geglättete Umstände
    private static float outdoor = 1.0f;
    /** Ein Dach über dem Kopf (Fels, Decke, Dach – Laub nicht), ungeglättet; alle paar Ticks neu bestimmt. */
    private static boolean roofed;
    /**
     * Die Spalten rings um den Kopf, in denen nachgesehen wird, ob dort freier Himmel ist: ein enger Ring (zwei Blöcke) und ein
     * weiter (fünf) – so hört man in einem kleinen Haus noch ein wenig von draußen, in einer großen Halle oder einer Höhle nicht.
     */
    private static final int[][] AROUND = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {2, -2}, {-2, 2}, {-2, -2},
            {5, 0}, {-5, 0}, {0, 5}, {0, -5}, {4, 4}, {4, -4}, {-4, 4}, {-4, -4}};
    private static float openness = 1.0f;
    private static float buried;
    private static float day = 1.0f;
    private static float rain;
    private static float altitude;
    private static float underwater;

    private BiomeAmbience() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level != lastLevel) {
            stopAll();
            lastLevel = level;
            current = null;
            candidate = null;
            WEIGHTS.clear();
        }
        if (level == null || player == null || minecraft.isPaused()) {
            return;
        }
        if (!enabled()) {
            if (!BEDS.isEmpty()) {
                stopAll();
            }
            current = null;
            WEIGHTS.clear();
            return;
        }
        ticks++;
        chooseProfile(level, player);
        sense(level, player);
        mixBeds(minecraft);
        if (current != null && underwater < 0.5f) {
            maybeSpot(minecraft, level, player, current);
        }
    }

    // ------------------------------------------------------------------ Biom

    private static void chooseProfile(ClientLevel level, LocalPlayer player) {
        Holder<Biome> biome = level.getBiome(player.blockPosition());
        ResourceKey<Biome> key = biome.unwrapKey().orElse(null);
        if (key != candidate) {
            candidate = key;
            candidateTicks = 0;
        } else if (candidateTicks < SETTLE_TICKS) {
            candidateTicks++;
            if (candidateTicks == SETTLE_TICKS) {
                AmbienceProfile next = key == null ? null : AmbienceProfiles.of(biome);
                if (next != null && next != current) {
                    // ein neues Biom ist sofort zu hören: seine Teppiche setzen ein, und gleich erklingt ein Einzelklang
                    openGates(next, level.getRandom());
                    welcome = true;
                    nextSpot = Math.min(nextSpot, ticks + 6);
                }
                current = next;
                if (DEBUG) {
                    KingdomsAtWar.LOGGER.info("[Ambience] Biom {} – Klangwelt {}", key, current != null);
                }
            }
        }
        if (current != null) {
            WEIGHTS.putIfAbsent(current, 0.0f);
        }
        Iterator<Map.Entry<AmbienceProfile, Float>> it = WEIGHTS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<AmbienceProfile, Float> entry = it.next();
            float w = entry.getValue() + (entry.getKey() == current ? BLEND_STEP : -BLEND_STEP);
            if (w <= 0.0f && entry.getKey() != current) {
                it.remove();
            } else {
                entry.setValue(Mth.clamp(w, 0.0f, 1.0f));
            }
        }
    }

    /**
     * Liest die Umstände am Spieler und glättet sie (etwa eine Sekunde). Ob man draußen ist, entscheidet seit 1.0 Beta 11 das Dach
     * über dem Kopf (Laub zählt nicht) – bis dahin war es das Himmelslicht, und das fällt durch Fenster und Türen so weit herein,
     * dass ein Haus fast als „draußen“ galt (beim Testen gemerkt: in Häusern und Höhlen kamen die Klänge von oben).
     */
    private static void sense(ClientLevel level, LocalPlayer player) {
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        if (ticks % 4 == 0) {
            roofed = roofedAt(level, eye.getX(), eye.getZ(), eye.getY());
            int open = 0;
            for (int[] o : AROUND) {
                if (!roofedAt(level, eye.getX() + o[0], eye.getZ() + o[1], eye.getY())) {
                    open++;
                }
            }
            float near = open / (float) AROUND.length;
            // unter dem Dach höchstens ein Viertel (und nur, wenn draußen gleich daneben Himmel ist), draußen mindestens die Hälfte
            openness = roofed ? 0.25f * near : 0.5f + 0.5f * near;
            // wohin kein Himmelslicht kommt, ist nicht draußen (eine tiefe, dunkle Schlucht)
            int skyHere = level.getBrightness(LightLayer.SKY, eye);
            if (skyHere < 4) {
                openness = Math.min(openness, skyHere / 16.0f);
            }
        }
        float open = openness;
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, eye.getX(), eye.getZ());
        float deep = Mth.clamp((surface - (float) player.getEyeY() - 4.0f) / 12.0f, 0.0f, 1.0f);
        float skyLight = level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL);
        float daylight = Mth.clamp((skyLight - 5.0f) / 9.0f, 0.0f, 1.0f);
        Holder<Biome> biome = level.getBiome(eye);
        float wet = biome.value().hasPrecipitation() ? level.getRainLevel(1.0f) : 0.0f;
        float high = Mth.clamp(((float) player.getEyeY() - 100.0f) / 80.0f, 0.0f, 1.0f);
        float under = player.isEyeInFluid(FluidTags.WATER) ? 1.0f : 0.0f;
        outdoor = approach(outdoor, open, 0.05f);
        buried = approach(buried, deep, 0.05f);
        day = approach(day, daylight, 0.02f);
        rain = approach(rain, wet, 0.02f);
        altitude = approach(altitude, high, 0.03f);
        underwater = approach(underwater, under, 0.15f);
    }

    /**
     * Steht über dieser Spalte etwas, das ein Dach ist – ein fester Block über dem Kopf (Fels, Decke, Dach, Glas), aber kein Laub?
     * Erst die Höhenkarte (darüber ist sicher frei), dann Block für Block aufwärts bis dorthin.
     */
    static boolean roofedAt(ClientLevel level, int x, int z, int eyeY) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, eyeY + 1, z);
        for (int y = eyeY + 1; y < top; y++) {
            pos.setY(y);
            var state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(net.minecraft.tags.BlockTags.LEAVES) && !state.getCollisionShape(level, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Biom-Klänge eingeschaltet? (Solange die Einstellungen noch nicht geladen sind: ja.) */
    private static boolean enabled() {
        try {
            return ModClientConfig.BIOME_AMBIENCE.get() && ModClientConfig.BIOME_AMBIENCE_VOLUME.get() > 0;
        } catch (IllegalStateException e) {
            return true;
        }
    }

    /** Lautstärke aus den Einstellungen (0..1). */
    static float master() {
        try {
            return Mth.clamp(ModClientConfig.BIOME_AMBIENCE_VOLUME.get() / 100.0f, 0.0f, 1.0f);
        } catch (IllegalStateException e) {
            return 0.7f;
        }
    }

    /** Ein Teppich kommt und geht: an für eine Weile, dann lange aus. */
    private static final class Gate {
        boolean on;
        int until;
    }

    /**
     * 1, solange der Teppich gerade klingt, sonst 0 – der Grundteppich eines Bioms ({@code primary}) wird nur leiser
     * (das Ein- und Ausblenden übernimmt {@link BedSound}). Ein Teppich, der zum ersten Mal gebraucht wird, klingt sofort.
     */
    private static float gate(String sound, boolean primary, RandomSource random) {
        Gate gate = GATES.get(sound);
        if (gate == null) {
            gate = new Gate();
            gate.on = true;
            gate.until = ticks + duration(sound, true, random);
            GATES.put(sound, gate);
        }
        if (ticks >= gate.until) {
            gate.on = !gate.on;
            gate.until = ticks + duration(sound, gate.on, random);
        }
        return gate.on ? 1.0f : primary ? PRIMARY_FLOOR : 0.0f;
    }

    /** Beim Betreten eines Bioms: Alle seine Teppiche dürfen sofort klingen. */
    private static void openGates(AmbienceProfile profile, RandomSource random) {
        for (AmbienceProfile.Bed bed : profile.beds()) {
            Gate gate = GATES.computeIfAbsent(bed.sound(), k -> new Gate());
            if (!gate.on) {
                gate.on = true;
                gate.until = ticks + duration(bed.sound(), true, random);
            }
        }
    }

    /** Wie lange ein Teppich klingt bzw. schweigt (Ticks): lange klingen, kurz schweigen. */
    private static int duration(String sound, boolean on, RandomSource random) {
        float lo;
        float hi;
        if (sound.startsWith("wind") || sound.equals("void_wind")) {
            lo = on ? 35 : 8;
            hi = on ? 80 : 20;
        } else if (sound.startsWith("surf") || sound.equals("lagoon") || sound.equals("deep_water")) {
            lo = on ? 45 : 8;
            hi = on ? 90 : 18;
        } else {
            lo = on ? 40 : 10;
            hi = on ? 90 : 25;
        }
        return Math.round((lo + random.nextFloat() * (hi - lo)) * 20.0f);
    }

    private static float approach(float value, float target, float rate) {
        return value + (target - value) * rate;
    }

    private static float timeWeight(AmbienceProfile.Time time) {
        return switch (time) {
            case ALWAYS -> 1.0f;
            case DAY -> day;
            case NIGHT -> 1.0f - day;
            case DUSK -> Math.max(1.0f - day, 4.0f * day * (1.0f - day));
        };
    }

    // ------------------------------------------------------------------ Teppiche

    private static void mixBeds(Minecraft minecraft) {
        Map<String, Float> targets = new HashMap<>();
        RandomSource random = minecraft.level != null ? minecraft.level.getRandom() : RandomSource.create();
        float master = master() * BED_GAIN;
        for (Map.Entry<AmbienceProfile, Float> entry : WEIGHTS.entrySet()) {
            float weight = entry.getValue();
            boolean primary = true;
            for (AmbienceProfile.Bed bed : entry.getKey().beds()) {
                float shelter = bed.indoor() >= 0.99f ? 1.0f : Mth.lerp(outdoor, bed.indoor(), 1.0f) * (1.0f - buried);
                float volume = bed.volume() * weight * timeWeight(bed.time()) * shelter
                        * Mth.lerp(rain, 1.0f, bed.rain()) * (1.0f + bed.high() * altitude)
                        * Mth.lerp(underwater, 1.0f, 0.12f) * master * gate(bed.sound(), primary, random);
                targets.merge(bed.sound(), volume, Float::sum);
                primary = false;
            }
        }
        // seit 3.3.8: im Sandsturm heult der Wind (so stark, wie der Sturm um die Kamera tobt; unter Dach leiser – das weiß er selbst)
        // (seit 3.4.3 auch im Schneesturm auf den Gletschern und Gipfeln)
        float storm = Math.max(io.github.sirschrolli.kingdomsatwar.client.sandstorm.SandstormClient.strength(1.0f),
                io.github.sirschrolli.kingdomsatwar.client.snowstorm.SnowstormClient.strength(1.0f));
        if (storm > 0.01f) {
            targets.merge("wind_gale", storm * 0.85f * Mth.lerp(underwater, 1.0f, 0.12f) * master, Float::sum);
        }
        // laufende Teppiche nachregeln, verstummte entfernen
        Iterator<Map.Entry<String, BedSound>> it = BEDS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, BedSound> entry = it.next();
            BedSound sound = entry.getValue();
            if (sound.isStopped() || !minecraft.getSoundManager().isActive(sound) && ticks - sound.createdAt > 40) {
                it.remove();
                continue;
            }
            sound.target = Math.min(1.0f, targets.getOrDefault(entry.getKey(), 0.0f));
        }
        // neue starten
        for (Map.Entry<String, Float> entry : targets.entrySet()) {
            if (entry.getValue() > 0.004f && !BEDS.containsKey(entry.getKey()) && AmbientSounds.has("ambient.bed." + entry.getKey())) {
                BedSound sound = new BedSound(AmbientSounds.bed(entry.getKey()));
                sound.target = Math.min(1.0f, entry.getValue());
                sound.createdAt = ticks;
                BEDS.put(entry.getKey(), sound);
                minecraft.getSoundManager().play(sound);
                if (DEBUG) {
                    KingdomsAtWar.LOGGER.info("[Ambience] Teppich {} ({})", entry.getKey(), entry.getValue());
                }
            }
        }
    }

    private static void stopAll() {
        Minecraft minecraft = Minecraft.getInstance();
        for (BedSound sound : BEDS.values()) {
            minecraft.getSoundManager().stop(sound);
        }
        BEDS.clear();
    }

    /** Ein Teppich: läuft endlos und folgt sanft seiner Ziel-Lautstärke; verstummt er ganz, endet er. */
    static final class BedSound extends AbstractTickableSoundInstance {
        float target;
        int createdAt;
        private int silent;

        BedSound(SoundEvent event) {
            super(event, SOURCE, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0f;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            // weich ein- und ausblenden (gut eine Sekunde), damit nichts plötzlich da ist oder abreißt
            float diff = this.target - this.volume;
            float step = Math.max(Math.abs(diff) * 0.05f, 0.004f);
            this.volume = Math.abs(diff) <= step ? this.target : this.volume + Math.signum(diff) * step;
            if (this.target <= 0.0f && this.volume <= 0.001f) {
                if (++this.silent > 20) {
                    this.stop();
                }
            } else {
                this.silent = 0;
            }
        }
    }

    // ------------------------------------------------------------------ Einzelklänge

    private static void maybeSpot(Minecraft minecraft, ClientLevel level, LocalPlayer player, AmbienceProfile profile) {
        if (ticks < nextSpot) {
            return;
        }
        RandomSource random = level.getRandom();
        float weight = WEIGHTS.getOrDefault(profile, 0.0f);
        // der Gruß eines neuen Bioms: sein häufigster Einzelklang, der gerade passt – sofort, nicht erst nach dem Würfeln
        AmbienceProfile.Spot greeting = null;
        if (welcome) {
            welcome = false;
            float best = 0.0f;
            for (AmbienceProfile.Spot spot : profile.spots()) {
                // drinnen grüßt kein Vogel: dafür muss man schon (fast) draußen sein
                if (aloft(spot) || spot.outdoors() && outdoor * (1.0f - buried) < 0.3f) {
                    continue;
                }
                float fit = spot.perMinute() * timeWeight(spot.time()) * (spot.outdoors() ? outdoor * (1.0f - buried) : 1.0f);
                if (fit > best && AmbientSounds.has("ambient.spot." + spot.sound())) {
                    best = fit;
                    greeting = spot;
                }
            }
        }
        for (AmbienceProfile.Spot spot : profile.spots()) {
            if (greeting != null) {
                if (spot != greeting) {
                    continue;
                }
            } else {
                if (aloft(spot)) {
                    continue;
                }
                float chance = spot.perMinute() / 1200.0f * SPOT_DENSITY * timeWeight(spot.time()) * Math.max(weight, 0.5f);
                if (spot.outdoors()) {
                    chance *= outdoor * (1.0f - buried);
                }
                if (spot.time() == AmbienceProfile.Time.DAY) {
                    chance *= Mth.lerp(rain, 1.0f, 0.2f);
                }
                if (chance <= 0.0f || random.nextFloat() >= chance) {
                    continue;
                }
                if (ticks - LAST_SPOT.getOrDefault(spot.sound(), -SAME_SPOT_GAP) < SAME_SPOT_GAP
                        || !AmbientSounds.has("ambient.spot." + spot.sound())) {
                    continue;
                }
            }
            Vec3 pos = place(level, player, spot, random);
            // unter dem Dach klingt, was draußen geschieht, gedämpft (wie durch Wand und Fenster)
            float muffle = spot.outdoors() && roofed ? 0.55f : 1.0f;
            float volume = spot.volume() * (0.8f + random.nextFloat() * 0.2f) * master() * muffle;
            float pitch = spot.pitch() * (0.94f + random.nextFloat() * 0.12f);
            minecraft.getSoundManager().play(new SimpleSoundInstance(AmbientSounds.spot(spot.sound()), SOURCE, volume, pitch,
                    SoundInstance.createUnseededRandom(), pos.x, pos.y, pos.z));
            LAST_SPOT.put(spot.sound(), ticks);
            if (DEBUG) {
                KingdomsAtWar.LOGGER.info("[Ambience] Einzelklang {} in {} Blöcken, {} über den Augen, unter Dach {}, Lautstärke {}", spot.sound(),
                        (int) pos.distanceTo(player.position()), String.format(java.util.Locale.ROOT, "%.1f", pos.y - player.getEyeY()), roofed,
                        String.format(java.util.Locale.ROOT, "%.2f", volume));
            }
            nextSpot = ticks + SPOT_GAP + random.nextInt(SPOT_GAP * 3 / 2);
            return;
        }
    }

    /** Steht der Spieler gerade unter einem Dach? (Für die Vorführung.) */
    public static boolean roofed() {
        return roofed;
    }

    /** Wie sehr er gerade draußen ist (0 bis 1, geglättet). (Für die Vorführung.) */
    public static float outdoor() {
        return outdoor;
    }

    /** Ein Klang, der hoch oben spielt (der Bussard): unter einem Dach hört man ihn nicht. */
    private static boolean aloft(AmbienceProfile.Spot spot) {
        return roofed && spot.outdoors() && spot.low() > 4.0;
    }

    /**
     * Ein Ort für den Klang: ringsum in passender Entfernung; im Freien nie im Boden, sondern darüber (im Baum, in der Luft). Unter
     * einem Dach (seit 1.0 Beta 11) nicht mehr über die Oberfläche gehoben – die wäre dort das Dach oder der Fels über einem –,
     * sondern auf Ohrhöhe von der Seite, wie durch ein Fenster.
     */
    private static Vec3 place(ClientLevel level, LocalPlayer player, AmbienceProfile.Spot spot, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = spot.near() + random.nextDouble() * (spot.far() - spot.near());
        double x = player.getX() + Math.cos(angle) * distance;
        double z = player.getZ() + Math.sin(angle) * distance;
        double y = player.getEyeY() + spot.low() + random.nextDouble() * (spot.high() - spot.low());
        if (roofed) {
            // unter Dach oder Fels kommt nichts von oben: was draußen klingt, auf Ohrhöhe; das Ferne (Donner, Grollen) nicht höher
            y = spot.outdoors() ? player.getEyeY() - 0.5 + random.nextDouble() * 2.0 : Math.min(y, player.getEyeY() + 1.5);
        } else if (spot.outdoors()) {
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            y = Math.max(y, surface + 0.5 + random.nextDouble() * 3.0);
        }
        return new Vec3(x, y, z);
    }
}
