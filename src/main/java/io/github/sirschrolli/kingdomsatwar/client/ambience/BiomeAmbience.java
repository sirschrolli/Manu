package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.music.BattleMusic;
import io.github.sirschrolli.kingdomsatwar.client.sandstorm.SandstormClient;
import io.github.sirschrolli.kingdomsatwar.client.snowstorm.SnowstormClient;
import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.client.sound.Trace;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfiles;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Happening;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Landmark;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Landmarks;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Moment;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Realm;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Surroundings;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Voice;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Waters;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Spielt die Klangwelten der Biome ({@link AmbienceProfiles}). Seit 2.0 hat alles einen Ort:
 *
 * <ul>
 * <li>{@link Surround} – Wind, Grillen, ferne Vögel ringsum; Böen wandern, drinnen kommen sie durch Tür und Fenster,</li>
 * <li>{@link Singers} – Tiere in echten Bäumen, am echten Ufer, an Blumen; sie antworten einander, fliegen auf und ziehen vorbei,</li>
 * <li>{@link Places} – Wasserfälle, Bäche, Brandung, Lava und Feuer von dort, wo sie sind,</li>
 * <li>{@link RainSounds} – Regen je nach dem, worauf er fällt,</li>
 * <li>{@link CaveAmbience} – die Höhlen: je tiefer, desto unheimlicher; ebenso der Nether und die Gänge der Dungeons,</li>
 * <li>{@link Happenings} – was in fremden Welten alle paar Minuten geschieht: Riesen ziehen vorbei, die Welt reißt auf, Feen singen,</li>
 * <li>{@link Diving} – unter Wasser: Riffe, Boote, Regen von oben, der Gesang versunkener Ruinen,</li>
 * <li>{@link Stalker}, {@link Plants} – Schritte hinter einem; Blumen, die läuten, wenn man vorbeigeht.</li>
 * </ul>
 *
 * <p>Wer singt, richtet sich nach Uhrzeit, Jahreszeit und Wetter ({@link Moment}): Morgens gibt es ein Vogelkonzert, kurz bevor es regnet, wird es
 * still. Wie laut das alles ist, stellt der Regler „Biom-Klänge“ in den Musik- und Toneinstellungen ein ({@link SoundSettings}); im Kampf treten
 * die Klänge zurück.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BiomeAmbience {
    /** In welcher Lautstärke-Gruppe die Biom-Klänge laufen: nur Gesamtlautstärke und der eigene Regler gelten. */
    static final SoundSource SOURCE = SoundSource.MASTER;
    /** So lange (Ticks) muss ein neues Biom unter den Füßen bleiben, bevor die Klangwelt wechselt. */
    private static final int SETTLE_TICKS = 8;
    /** Überblenden zwischen zwei Klangwelten (Anteil je Tick). */
    private static final float BLEND_STEP = 1.0f / 50.0f;
    /** So viele Säulen der Landschaft je Tick (eine Runde dauert damit knapp zwei Sekunden). */
    private static final int COLUMNS = 26;
    /** In den Kampfdimensionen haben Musik und Treffer Vorrang: Die Klänge ringsum bleiben leise (sein Wunsch). */
    private static final float ARENA = 0.5f;
    /** So lange (Ticks) schweigt alles, wenn der Boss gefallen ist. */
    private static final int VICTORY = 170;

    /** Nur zur Prüfung: alle paar Sekunden ins Log schreiben, was gerade klingt. */
    static final boolean DEBUG = Boolean.getBoolean("kingdomsatwar.ambienceDebug") || System.getProperty("kingdomsatwar.showcase", "").contains("klang");
    private static final Map<AmbienceProfile, Float> WEIGHTS = new HashMap<>();
    /** Was zum Biom dazukommt: Gewässer, Tiefe, Orte mit eigenem Klang. */
    private static final Map<AmbienceProfile, Float> EXTRAS = new HashMap<>();
    private static final Surroundings LAND = new Surroundings();
    private static final Landmarks MARKS = new Landmarks();
    private static @Nullable ClientLevel lastLevel;
    private static @Nullable AmbienceProfile current;
    private static @Nullable ResourceKey<Biome> candidate;
    private static int candidateTicks;
    private static int ticks;
    private static @Nullable Scene scene;
    private static Vec3 lastEar = Vec3.ZERO;
    // geglättete Umstände
    private static float exposure = 1.0f;
    private static float buried;
    private static float rain;
    private static float wetWeather;
    private static float altitude;
    private static float underwater;
    private static float fight;
    /** So viele Ticks, bis es zu regnen anfängt (der Server sagt es kurz vorher), sonst -1. */
    private static int rainIn = -1;
    private static float hush;
    /** Totenstille: bis wann, und wie sehr gerade. */
    private static int stillUntil;
    private static float still;
    private static float rage;
    private static float depth;
    private static float room;
    private static Waters water = Waters.LAKE;

    private BiomeAmbience() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long begun = System.nanoTime();
        play();
        Hearing.spent(System.nanoTime() - begun);
        if (Trace.ON && ticks % 2 == 0) {
            Trace.look(Minecraft.getInstance());
        }
    }

    private static void play() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level != lastLevel) {
            reset();
            lastLevel = level;
        }
        if (level == null || player == null || minecraft.isPaused()) {
            return;
        }
        if (!enabled()) {
            if (scene != null) {
                Surround.hush();
                reset();
            }
            return;
        }
        ticks++;
        Vec3 ear = Hearing.ear(minecraft);
        if (ear.distanceToSqr(lastEar) > 2500.0) {
            LAND.reset();
            MARKS.reset();
            Places.reset();
        }
        lastEar = ear;
        Realm realm = Realm.of(level.dimension());
        chooseProfile(level, player);
        sense(level, player, ear, realm);
        LAND.advance(level, ear, COLUMNS);
        MARKS.look(level, ear, underwater > 0.5f, level.getRandom());
        extras(level, ear);
        float loud = realm == Realm.ARENA ? ARENA * (1.0f + 0.5f * rage) : Mth.lerp(fight, 1.0f, 0.62f);
        scene = new Scene(level, player, ear, ticks, current, WEIGHTS, EXTRAS, realm, MARKS, moment(level, player), LAND.view(), master() * loud * (1.0f - still), exposure, buried,
                altitude, underwater, depth, room, Math.max(SandstormClient.strength(1.0f), SnowstormClient.strength(1.0f)), rage);
        Surround.tick(scene);
        Places.tick(scene);
        RainSounds.tick(scene, rain);
        CaveAmbience.tick(scene);
        Stalker.tick(scene);
        Happenings.tick(scene);
        Plants.tick(scene);
        Diving.tick(scene);
        DungeonSounds.tick(scene);
        Singers.tick(scene);
        if (DEBUG && ticks % 100 == 0) {
            KingdomsAtWar.LOGGER.info("[Klang] {}", report());
        }
    }

    private static void reset() {
        Surround.reset();
        Singers.reset();
        Places.reset();
        RainSounds.reset();
        CaveAmbience.reset();
        Stalker.reset();
        Happenings.reset();
        Plants.reset();
        Diving.reset();
        DungeonSounds.reset();
        LAND.reset();
        MARKS.reset();
        WEIGHTS.clear();
        EXTRAS.clear();
        // die Stille nach dem Sieg reist mit nach Hause
        rage = 0.0f;
        current = null;
        candidate = null;
        scene = null;
        rainIn = -1;
        hush = 0.0f;
    }

    /** Wird gerade gekämpft (0 bis 1, klingt langsam ab)? */
    static float fight() {
        return fight;
    }

    /** Wie stark es gerade regnet, wo der Spieler ist (0 bis 1). */
    static float rain() {
        return rain;
    }

    /** Totenstille für so viele Ticks: Die Welt hat gerade Schlimmes erlebt – oder der Boss ist gefallen. */
    static void still(int length) {
        stillUntil = Math.max(stillUntil, ticks + length);
    }

    /** Wie still es gerade gehalten wird (0 bis 1). */
    static float stillness() {
        return still;
    }

    /** Der Boss ist besiegt: In seiner Arena (und im Dungeon) hält alles den Atem an. */
    public static void victory() {
        if (scene != null && (scene.realm() == Realm.ARENA || scene.realm() == Realm.DUNGEON)) {
            still(VICTORY);
            Stalker.vanish();
        }
    }

    /** Laufen die Umgebungsklänge gerade? */
    static boolean running() {
        return scene != null;
    }

    static @Nullable Scene scene() {
        return scene;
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
                    Singers.greet();
                }
                current = next;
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

    // ------------------------------------------------------------------ Umstände

    private static void sense(ClientLevel level, LocalPlayer player, Vec3 ear, Realm realm) {
        BlockPos at = BlockPos.containing(ear);
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
        boolean ceiling = level.dimensionType().hasCeiling();
        float deep = ceiling ? 0.0f : Mth.clamp((surface - (float) ear.y - 4.0f) / 12.0f, 0.0f, 1.0f);
        float falling = ceiling ? 0.0f : level.getRainLevel(1.0f);
        Biome.Precipitation kind = falling <= 0.0f ? Biome.Precipitation.NONE : level.getPrecipitationAt(new BlockPos(at.getX(), Math.max(surface, at.getY()), at.getZ()));
        exposure = approach(exposure, Hearing.exposure(), 0.08f);
        buried = approach(buried, Hearing.outdoors() ? 0.0f : deep, 0.06f);
        rain = approach(rain, kind == Biome.Precipitation.RAIN ? falling : 0.0f, 0.04f);
        // auch Schnee macht Vögel und Grillen still
        wetWeather = approach(wetWeather, kind == Biome.Precipitation.NONE ? 0.0f : falling, 0.03f);
        altitude = approach(altitude, Mth.clamp(((float) ear.y - 100.0f) / 90.0f, 0.0f, 1.0f), 0.03f);
        underwater = approach(underwater, player.isEyeInFluid(FluidTags.WATER) ? 1.0f : 0.0f, 0.15f);
        boolean fighting = player.hurtTime > 0 || BattleMusic.fighting();
        fight = approach(fight, fighting ? 1.0f : 0.0f, fighting ? 0.2f : 0.006f);
        rage = approach(rage, realm == Realm.ARENA && BattleMusic.fighting() ? 1.0f - BattleMusic.progress() : 0.0f, 0.02f);
        // schnell verstummen, langsam wieder erwachen
        still = ticks < stillUntil ? approach(still, 1.0f, 0.1f) : Math.max(0.0f, still - 0.012f);
        if (underwater > 0.02f && ticks % 5 == 0) {
            depth = approach(depth, Waters.depth(level, at), 0.4f);
            int below = 0;
            while (below < 40 && level.getFluidState(at.below(below + 1)).is(FluidTags.WATER)) {
                below++;
            }
            room = below;
            if (player.isEyeInFluid(FluidTags.WATER)) {
                water = Waters.of(level, at);
            }
        }
        if (rainIn >= 0) {
            rainIn--;
        }
        // kurz bevor es regnet, wird es still (und bleibt es, bis die ersten Tropfen fallen)
        hush = approach(hush, rainIn >= 0 && falling < 0.4f ? Mth.clamp(1.2f - rainIn / 700.0f, 0.0f, 1.0f) : 0.0f, 0.02f);
    }

    /** Der Server meldet: In so vielen Ticks fängt es an zu regnen ({@code -1}: doch nicht). */
    public static void rainAhead(int inTicks) {
        rainIn = inTicks;
    }

    private static Moment moment(ClientLevel level, LocalPlayer player) {
        if (level.dimension() == Level.OVERWORLD) {
            Season season = Seasons.current(level);
            boolean seasonal = Seasons.seasonal(level.getBiome(player.blockPosition()).value());
            return Moment.of(level.getOverworldClockTime(), season, seasonal, wetWeather, hush);
        }
        if (Realm.of(level.dimension()) == Realm.FAE) {
            // dort ist immer Abendrot; wer wann singt, richtet sich nach der Nacht in der Oberwelt
            return Moment.of(level.getOverworldClockTime(), Season.SUMMER, false, wetWeather, hush);
        }
        // andere Welten: so hell, wie ihr Himmel ist
        float light = Mth.clamp((level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL) - 5.0f) / 9.0f, 0.0f, 1.0f);
        return new Moment(1.0f - light, 0.0f, light, 0.0f, Season.SUMMER, false, wetWeather, hush);
    }

    private static float approach(float value, float target, float rate) {
        return value + (target - value) * rate;
    }

    // ------------------------------------------------------------------ was dazukommt

    /** Unter Wasser das Gewässer und die Tiefe, sonst Orte mit eigenem Klang (Festung, Bastion, Endstadt). */
    private static void extras(ClientLevel level, Vec3 ear) {
        EXTRAS.clear();
        if (underwater > 0.02f) {
            EXTRAS.put(AmbienceProfiles.under(water), underwater);
            float gloom = underwater * Waters.gloom(depth);
            if (gloom > 0.02f) {
                EXTRAS.put(AmbienceProfiles.gloom(), gloom);
            }
        }
        for (Landmark mark : Landmark.values()) {
            float strength = MARKS.strength(mark) * (mark.sunken() ? underwater : 1.0f - underwater);
            if (strength > 0.03f) {
                EXTRAS.merge(AmbienceProfiles.place(mark), strength, Math::max);
            }
        }
    }

    // ------------------------------------------------------------------ Einstellungen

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

    // ------------------------------------------------------------------ für die Vorführung

    /** Steht der Spieler gerade unter einem Dach? */
    public static boolean roofed() {
        return !Hearing.outdoors();
    }

    /** Wie sehr er gerade draußen ist (0 bis 1, geglättet). */
    public static float outdoor() {
        return exposure;
    }

    /** Lässt eine Stimme sofort erklingen; {@code false}: Hier gibt es keinen Platz für sie. */
    public static boolean call(Voice voice) {
        return scene != null && Singers.now(scene, voice);
    }

    /** Lässt einen Höhlenklang sofort erklingen. */
    public static boolean call(io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor.Sound sound) {
        AirField field = Hearing.field();
        return scene != null && field != null && CaveAmbience.begin(scene, field, sound, scene.level().getRandom());
    }

    /** Lässt ein seltenes Ereignis sofort beginnen. */
    public static boolean call(Happening what) {
        return scene != null && Happenings.begin(scene, what, scene.level().getRandom());
    }

    /** In einer Zeile: was gerade gilt und klingt. */
    public static String report() {
        Scene now = scene;
        if (now == null) {
            return "aus";
        }
        AirField field = Hearing.field();
        List<AirField.Opening> openings = Hearing.openings();
        StringBuilder places = new StringBuilder();
        for (Landmark mark : Landmark.values()) {
            if (now.marks().strength(mark) > 0.02f) {
                places.append(String.format(Locale.ROOT, " %s %.2f", mark.name().toLowerCase(Locale.ROOT), now.marks().strength(mark)));
            }
        }
        if (now.water() > 0.5f) {
            places.append(String.format(Locale.ROOT, " tauchen: %s %.0f tief, %.0f darunter", water.name().toLowerCase(Locale.ROOT), depth, room));
        }
        if (now.land().hollow() > 0.0f || still > 0.01f || rage > 0.01f) {
            places.append(String.format(Locale.ROOT, " Nichts %.2f, Stille %.2f, Wut %.2f", now.land().hollow(), still, rage));
        }
        return String.format(Locale.ROOT, "%s | draußen %.2f, Öffnungen %d%s | Höhle %.2f, Grusel %.2f%s | Morgen %.2f Tag %.2f Abend %.2f Nacht %.2f %s | Regen %.2f, still %.2f, nass %.2f | "
                        + "Bäume %.2f Wasser %.2f%s | singen %d | Orte %s | %s",
                candidate == null ? "?" : candidate.identifier().getPath(), exposure, openings.size(),
                openings.isEmpty() ? "" : String.format(Locale.ROOT, " (%.1f Blöcke, dumpf %.2f)", openings.getFirst().path(), openings.getFirst().dull()), CaveAmbience.cave(),
                CaveAmbience.scare(), field == null ? "" : String.format(Locale.ROOT, " (Fels %.2f, %d Plätze)", field.natural(), field.size()), now.moment().dawn(), now.moment().day(),
                now.moment().dusk(), now.moment().night(), now.moment().season().id(), rain, hush, RainSounds.wet(), now.land().trees(), now.land().water(), places, Singers.singing(),
                Places.sounding(), Hearing.costs());
    }
}
