package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;

/**
 * Eigene Schadensarten (Datenpaket-Einträge, erzeugt von der Datengenerierung) – mit eigenen Todesmeldungen:
 * „… wurde von einer Steinkugel zerschmettert“, „… wurde von einem Ballistenbolzen durchbohrt“, „… wurde vom Rammbock
 * niedergestoßen“.
 */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> SIEGE_STONE = key("siege_stone");
    public static final ResourceKey<DamageType> BALLISTA_BOLT = key("ballista_bolt");
    public static final ResourceKey<DamageType> BATTERING_RAM = key("battering_ram");
    /** Die Kanonenkugel (seit 2.0): „… wurde von einer Kanonenkugel getroffen“. */
    public static final ResourceKey<DamageType> CANNONBALL = key("cannonball");
    /** Göttliches Licht (Schrolli der Schöpfer): geht durch jede Rüstung, nicht aber durch Verzauberungen. */
    public static final ResourceKey<DamageType> DIVINE = key("divine");
    /** Der Bannpfeil der Himmelswacht (seit 0.82): „… wurde von Pyrrhon vom Himmel geholt“. */
    public static final ResourceKey<DamageType> SKY_BOLT = key("sky_bolt");
    /** Die Sonne auf der Haut eines Vampirs (2.0): durch jede Rüstung, ohne Rückstoß – „… zerfiel im Sonnenlicht zu Asche“. */
    public static final ResourceKey<DamageType> SUNLIGHT = key("sunlight");
    /** Die Fallen der Dungeons (seit 3.2.5): Stacheln, Düsen, einstürzender Boden – „… fiel einer Falle zum Opfer“. */
    public static final ResourceKey<DamageType> DUNGEON_TRAP = key("dungeon_trap");
    /** Der Einsturz eines Dungeons (seit 3.2.13): durch alles hindurch, auch durch ein Totem – „… wurde vom einstürzenden Dungeon begraben“. */
    public static final ResourceKey<DamageType> DUNGEON_COLLAPSE = key("dungeon_collapse");
    /** Der rollende Felsen des Fallentempels (seit 3.3.0): „… wurde von einem rollenden Felsen zermalmt“. */
    public static final ResourceKey<DamageType> ROLLING_BOULDER = key("rolling_boulder");
    /** Treibsand über dem Kopf (seit 3.3.3): durch jede Rüstung, wie in einer Wand – „… wurde vom Treibsand verschluckt“. */
    public static final ResourceKey<DamageType> QUICKSAND = key("quicksand");
    /** Morast über dem Kopf (seit 3.3.7): wie der Treibsand – „… versank im Morast“. */
    public static final ResourceKey<DamageType> QUAGMIRE = key("quagmire");
    /** Die Blutung nach einem Widerhakenpfeil (seit 3.7.5): durch jede Rüstung, ohne Rückstoß – „… ist verblutet“. */
    public static final ResourceKey<DamageType> BLEEDING = key("bleeding");
    /**
     * Der Kobold zwickt, wenn er einem in die Tasche greift (seit 1.0 Beta 9): immer genau ein halbes Herz – durch jede Rüstung, an
     * jedem Schild vorbei, ohne Rückstoß, auf jeder Schwierigkeit gleich – „… wurde von einem Kobold zu Tode gezwickt“.
     */
    public static final ResourceKey<DamageType> KOBOLD_PINCH = key("kobold_pinch");
    /** Der Stromschlag des Blitzaals (seit 2.0). */
    public static final ResourceKey<DamageType> EEL_SHOCK = key("eel_shock");

    private ModDamageTypes() {}

    public static void bootstrap(BootstrapContext<DamageType> context) {
        context.register(SIEGE_STONE, new DamageType(KingdomsAtWar.MODID + ".siege_stone", DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, 0.1f));
        context.register(BALLISTA_BOLT, new DamageType(KingdomsAtWar.MODID + ".ballista_bolt", DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, 0.1f));
        context.register(BATTERING_RAM, new DamageType(KingdomsAtWar.MODID + ".battering_ram", DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, 0.1f));
        context.register(CANNONBALL, new DamageType(KingdomsAtWar.MODID + ".cannonball", DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, 0.1f));
        context.register(DIVINE, new DamageType(KingdomsAtWar.MODID + ".divine", DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, 0.0f));
        context.register(SKY_BOLT, new DamageType(KingdomsAtWar.MODID + ".sky_bolt", DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, 0.1f));
        context.register(SUNLIGHT, new DamageType(KingdomsAtWar.MODID + ".sunlight", DamageScaling.NEVER, 0.0f,
                net.minecraft.world.damagesource.DamageEffects.BURNING));
        context.register(DUNGEON_TRAP, new DamageType(KingdomsAtWar.MODID + ".dungeon_trap", DamageScaling.NEVER, 0.1f));
        context.register(DUNGEON_COLLAPSE, new DamageType(KingdomsAtWar.MODID + ".dungeon_collapse", DamageScaling.NEVER, 0.0f));
        context.register(ROLLING_BOULDER, new DamageType(KingdomsAtWar.MODID + ".rolling_boulder", DamageScaling.NEVER, 0.1f));
        context.register(QUICKSAND, new DamageType(KingdomsAtWar.MODID + ".quicksand", DamageScaling.NEVER, 0.0f));
        context.register(QUAGMIRE, new DamageType(KingdomsAtWar.MODID + ".quagmire", DamageScaling.NEVER, 0.0f));
        context.register(BLEEDING, new DamageType(KingdomsAtWar.MODID + ".bleeding", DamageScaling.NEVER, 0.0f));
        context.register(KOBOLD_PINCH, new DamageType(KingdomsAtWar.MODID + ".kobold_pinch", DamageScaling.NEVER, 0.0f));
        context.register(EEL_SHOCK, new DamageType(KingdomsAtWar.MODID + ".eel_shock", DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, 0.1f));
    }

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, KingdomsAtWar.id(name));
    }
}
