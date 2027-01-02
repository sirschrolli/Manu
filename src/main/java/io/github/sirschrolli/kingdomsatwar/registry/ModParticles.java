package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Eigene Partikel: große, animierte Odem-Wolken der Drachen-Bosse (Feuer, Frost, Funken, Sporen, Staub, Gischt), Schlotrauch, Meeresleuchten. */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, KingdomsAtWar.MODID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOSS_FLAME = simple("boss_flame");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOLT_FLAME = simple("bolt_flame");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOSS_FROST = simple("boss_frost");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOSS_SPARK = simple("boss_spark");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOSS_SPORE = simple("boss_spore");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOSS_DUST = simple("boss_dust");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOSS_WATER = simple("boss_water");
    /** Schattenrauch (Nyxar): violett glimmender, schwerer Dunst. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOSS_SHADOW = simple("boss_shadow");
    /** Die Hand beim Streicheln (folgt dem Kopf des Wesens; als Befehl nur ein stehendes Bild). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PAT_HAND = simple("pat_hand");
    /** Schwarzer Rauch eines heißen Schlots am Meeresgrund. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VENT_SMOKE = simple("vent_smoke");
    /** Meeresleuchten: winzige, türkis leuchtende Punkte im Kielwasser – nachts im Meer. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SEA_GLOW = simple("sea_glow");
    /** Feenfunkeln: winzige, goldrosa glitzernde Sterne, die langsam aufsteigen und verlöschen (Feenreich, Feenstaub). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FAE_SPARK = simple("fae_spark");
    /** Konfetti: bunte Schnipsel, Sterne und Kreise, die taumelnd zu Boden schweben (MissMystiks Auftritte und Tricks). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CONFETTI = simple("confetti");
    /** Fehlerpixel: kleine, leuchtende Quadrate in Rot, Grün, Blau, Magenta, Cyan, Gelb oder Weiß, die flackern (Anni der Troll). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GLITCH_PIXEL = simple("glitch_pixel");
    /** Göttlicher Funke: ein goldener Stern, der aufleuchtet, funkelt und verlischt (Schrolli der Schöpfer). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DIVINE_SPARK = simple("divine_spark");
    /** Eine kleine goldene Feder, die trudelnd zu Boden sinkt (Schrolli der Schöpfer). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DIVINE_FEATHER = simple("divine_feather");
    /** Sandsturm (seit 3.3.8): ein Sandkorn, das mit dem Wind vorbeischießt. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SAND_GRAIN = simple("sand_grain");
    /** Sandsturm (seit 3.3.8): ein blasser Schwaden aus Staub, der langsamer vorbeizieht. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SAND_CLOUD = simple("sand_cloud");
    /** Schneesturm (seit 3.4.3): eine Flocke, die mit dem Wind vorbeischießt. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SNOW_FLURRY = simple("snow_flurry");
    /** Schneesturm (seit 3.4.3): eine Wolke aus Schneestaub, die langsamer vorbeizieht. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SNOW_DRIFT = simple("snow_drift");
    /** Totenfeuer (seit 3.5.0, der Nekromant): eine kleine grüne Flamme, die aufrecht flackert und verlischt. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> NECRO_FLAME = simple("necro_flame");

    private ModParticles() {}

    /** Über den Köpfen der Monster (seit 2.0): „Da war doch etwas“, „Da ist er!“, „Den Kniff kenne ich jetzt“. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SIGN_WONDER = simple("sign_wonder");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SIGN_ALERT = simple("sign_alert");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SIGN_LEARNED = simple("sign_learned");
    /** Ein kleines „Z“ über dem Kopf eines Schlafenden (seit 2.0, der Schlafpfeil des Blasrohrs). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SLEEP_Z = simple("sleep_z");
    /** Die Ballen der Explosionen (seit 2.0, Teil 10): Feuer, heller Pulverrauch, dunkler Ruß, Steinstaub, der grelle Blitz und glühende Funken. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLAST_FIRE = simple("blast_fire");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> POWDER_SMOKE = simple("powder_smoke");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOOT_SMOKE = simple("soot_smoke");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STONE_DUST = simple("stone_dust");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLAST_FLASH = simple("blast_flash");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLAST_EMBER = simple("blast_ember");
    /** Was ein Wal aufwirft (tools/gischt_partikel.py): Gischt, Nebel, Schaum auf den Wellen, Tropfen. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SEA_SPRAY = simple("sea_spray");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SEA_MIST = simple("sea_mist");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SEA_FOAM = simple("sea_foam");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SEA_DROP = simple("sea_drop");
    /** Meeresschnee (tools/tiefsee_flocken.py): Flocken, die in der Tiefe des Urmeers herabrieseln. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MARINE_SNOW = simple("marine_snow");

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> simple(String name) {
        return PARTICLE_TYPES.register(name, () -> new SimpleParticleType(true));
    }
}
