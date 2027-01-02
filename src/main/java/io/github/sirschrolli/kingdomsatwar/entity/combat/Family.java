package io.github.sirschrolli.kingdomsatwar.entity.combat;

import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.AIMED;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.AMBUSH;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.ARM_THROW;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.AVALANCHE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BACKHAND;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BACKSTEP;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BARRAGE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BASH;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BILE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BITE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BLINK;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BOULDER;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.BURST;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.CHARGE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.CIRCLE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.CRYSTALS;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.CURSE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.DISARM;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.EMBERS;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.FANGS;

import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.FIRE_RING;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.FROST_BREATH;

import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.GRAB;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.GRAVE_HANDS;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.GUARD;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.HEADBUTT;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.HORDE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.KELP_ROPE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.LEECH;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.LIGHTNING;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.LUNGE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.NET;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.PILLAR;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.QUAKE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.ROAR;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.ROOTS;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SCREECH;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SEEDS;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SHARDS;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SKITTER;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SLAM;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SMOKE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SPEAR;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SPINES;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SPIT;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SPORES;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SPORE_CLOUD;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SUNDER;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SWAMP_GAS;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.SWEEP;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.THROW;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.TOPPLE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.TRIP;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.VINE;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.VOID_PULL;
import static io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind.VOLLEY;

import io.github.sirschrolli.kingdomsatwar.entity.creature.CaveTrollEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.LindwormEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.end.Leerwandler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.BogBones;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Boneman;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Butcher;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Conjurer;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Devastator;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DrownedCorpse;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DryBones;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.FrostBones;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Hag;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Highwayman;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Mummy;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Nightmare;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Ooze;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Revenant;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Trickster;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.UndeadVillager;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Borstling;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Brandgebein;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.BristleGiant;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutgeist;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutkeiler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutschleim;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Moderkeiler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Rauchqualle;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.RottenBristling;
import io.github.sirschrolli.kingdomsatwar.entity.fae.ThornWightEntity;
import io.github.sirschrolli.kingdomsatwar.entity.monster.AshWraithEntity;
import io.github.sirschrolli.kingdomsatwar.entity.monster.MireShamblerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.monster.NightRamEntity;
import io.github.sirschrolli.kingdomsatwar.entity.monster.RiftHoundEntity;
import io.github.sirschrolli.kingdomsatwar.entity.monster.SoulHeronEntity;
import io.github.sirschrolli.kingdomsatwar.entity.monster.WerewolfEntity;
import io.github.sirschrolli.kingdomsatwar.entity.shadow.CrystalCrawlerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.shadow.ShadeStalkerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.DistortlingEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.ShardWardenEntity;
import java.util.List;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import org.jspecify.annotations.Nullable;

/**
 * Die Monsterfamilien und ihre besonderen Angriffe. Seit 1.0 Beta 8 beherrscht jedes einzelne Monster genau einen davon
 * (zufällig, siehe {@link Style}) – dafür hat jede Familie viele zur Auswahl, so kämpft kaum eines wie das andere.
 */
public enum Family {
    /** Wiedergänger, Mumien, Wasserleichen, untote Dorfbewohner, Moderborstlinge: seit 2.0 mit Attacken, die kein anderes Monster hat. */
    UNTOTE(0x7A9A4A, Kind.MELEE, List.of(TOPPLE, BILE, ARM_THROW, GRAVE_HANDS, HORDE)),
    /** Gerippe, Frost-, Moor- und Dörrgebeine – Bogenschützen. */
    GEBEINE(0xE8E2D0, Kind.RANGED, List.of(VOLLEY, AIMED, BACKSTEP, BASH, SPEAR)),
    /** Brandgebeine – Schwertkämpfer der Festungen. */
    BRANDGEBEIN(0xFF7A1A, Kind.MELEE, List.of(SWEEP, LUNGE, SLAM, THROW, DISARM, SUNDER, SPEAR)),
    // Spinnen: seit 2.0 hat jede Art ihre eigene Attacke
    SPINNE_WALD(0xCBA676, Kind.MELEE, List.of(MoveKind.BROOD)),
    SPINNE_WUESTE(0xD0602A, Kind.MELEE, List.of(MoveKind.TRAPDOOR)),
    SPINNE_DSCHUNGEL(0x35C88A, Kind.MELEE, List.of(MoveKind.TRIPLE_LEAP)),
    SPINNE_SCHNEE(0x9FE8FF, Kind.MELEE, List.of(MoveKind.FROST_WEB)),
    SPINNE_SUMPF(0xC8F07A, Kind.MELEE, List.of(MoveKind.SNATCH)),
    SPINNE_WIESE(0xF4CF2C, Kind.MELEE, List.of(MoveKind.CAST_NET)),
    SPINNE_BLUETE(0xF070B0, Kind.MELEE, List.of(MoveKind.GRAPPLE)),
    SPINNE_DUNKEL(0xFF8A3C, Kind.MELEE, List.of(MoveKind.STILTS)),
    SPINNE_WITWE(0xD01828, Kind.MELEE, List.of(MoveKind.COCOON)),
    SPINNE_TIEFE(0x49E0FF, Kind.MELEE, List.of(MoveKind.WHIP)),
    SPINNE_HOEHLE(0x7CC832, Kind.MELEE, List.of(MoveKind.VENOM_SPRAY)),
    // Kriecher: seit 2.0 hat jede Art ihre eigene Attacke
    KRIECHER_WALD(0xFFB03A, Kind.OTHER, List.of(ROOTS)),
    KRIECHER_WUESTE(0xFF9A2E, Kind.OTHER, List.of(SPINES)),
    KRIECHER_SCHNEE(0x9FE8FF, Kind.OTHER, List.of(AVALANCHE)),
    KRIECHER_HOEHLE(0x6FF5E8, Kind.OTHER, List.of(SPORE_CLOUD)),
    KRIECHER_DSCHUNGEL(0xE8C83A, Kind.OTHER, List.of(SEEDS)),
    KRIECHER_SUMPF(0xC9E04A, Kind.OTHER, List.of(SWAMP_GAS)),
    KRIECHER_KUESTE(0x5CFFF0, Kind.OTHER, List.of(KELP_ROPE)),
    KRIECHER_BERG(0xFFB648, Kind.OTHER, List.of(BOULDER)),
    KRIECHER_TIEFE(0x9A7AF0, Kind.OTHER, List.of(CRYSTALS)),
    KRIECHER_GLUT(0xFF8420, Kind.OTHER, List.of(EMBERS)),
    KRIECHER_LEERE(0xC060FF, Kind.OTHER, List.of(VOID_PULL)),
    HEXE(0x9B4FC8, Kind.RANGED, List.of(BARRAGE, CURSE, BLINK, LIGHTNING)),
    PLUENDERER(0x8B5A2B, Kind.RANGED, List.of(VOLLEY, AIMED, BACKSTEP, NET, SPEAR)),
    DIENER(0x5B6B6B, Kind.MELEE, List.of(SWEEP, CHARGE, SLAM, ROAR, DISARM, SUNDER, BACKHAND, GUARD)),
    BESCHWOERER(0x6A5ACD, Kind.OVERLAY, List.of(FANGS, BLINK, LIGHTNING, SHARDS)),
    GAUKLER(0x3A7BD5, Kind.RANGED, List.of(VOLLEY, BLINK, NET, LIGHTNING)),
    VERWUESTER(0x4A4A4A, Kind.MELEE, List.of(CHARGE, SLAM, ROAR, QUAKE, BACKHAND, HEADBUTT)),
    SCHLEIM(0x7ACC5A, Kind.OTHER, List.of(BURST, SPIT, LEECH, SHARDS)),
    LEERWANDLER(0xA050F0, Kind.MELEE, List.of(AMBUSH, THROW, LEECH, SHARDS)),
    /** Borstlinge: mit Armbrust oder Schwert – je nachdem, was sie tragen. */
    BORSTLING(0xC9A227, Kind.BRAIN, List.of(SWEEP, LUNGE, ROAR, TRIP, DISARM)),
    HUENE(0xB08D57, Kind.BRAIN, List.of(CHARGE, SLAM, SWEEP, ROAR, QUAKE, BACKHAND, SUNDER)),
    KEILER(0xA0522D, Kind.BRAIN, List.of(CHARGE, SLAM, ROAR, HEADBUTT, QUAKE)),
    GLUTGEIST(0xFFB000, Kind.OVERLAY, List.of(FIRE_RING, PILLAR, VOLLEY, SHARDS)),
    QUALLE(0x8A8A8A, Kind.OVERLAY, List.of(VOLLEY, SMOKE, LIGHTNING, SHARDS)),
    NACHTMAHR(0x4B3F8C, Kind.OVERLAY, List.of(SCREECH, LIGHTNING, FROST_BREATH, SHARDS)),
    // ---- eigene Monster (sie haben schon ihre eigenen Angriffe; dazu kommt einer aus dieser Auswahl)
    WERWOLF(0x6B5B4B, Kind.MELEE, List.of(SWEEP, GRAB, LEECH, BACKHAND, CIRCLE)),
    MOORSCHLURFER(0x4B5B2B, Kind.MELEE, List.of(SLAM, QUAKE, BACKHAND, GRAB, SPORES)),
    RISSJAEGER(0x9A40E0, Kind.MELEE, List.of(LUNGE, HEADBUTT, CIRCLE, BITE)),
    HOEHLENTROLL(0x7A7A6A, Kind.MELEE, List.of(SLAM, SWEEP, THROW, QUAKE, BACKHAND)),
    LINDWURM(0x4A8A3A, Kind.MELEE, List.of(LUNGE, BITE, SWEEP, CIRCLE)),
    DORNENWICHT(0x5A7A2A, Kind.MELEE, List.of(SWEEP, GRAB, TRIP, DISARM, VINE)),
    SCHATTENPIRSCHER(0x3A2A5A, Kind.MELEE, List.of(LUNGE, BLINK, LEECH, AMBUSH)),
    KRISTALLKRABBLER(0x9AD0FF, Kind.MELEE, List.of(SKITTER, BITE, SHARDS, FROST_BREATH)),
    SPLITTERWAECHTER(0xB070FF, Kind.MELEE, List.of(SLAM, SWEEP, SHARDS, QUAKE)),
    ZERRLING(0xC040C0, Kind.MELEE, List.of(BLINK, LUNGE, SHARDS, LEECH)),
    BANDIT(0x8B3A2B, Kind.MELEE, List.of(SWEEP, LUNGE, ROAR, TRIP, DISARM, NET, GUARD)),
    /** Nachtwidder, Seelenreiher und Aschengeist haben schon mehrere eigene Angriffe – sie bleiben, wie sie sind. */
    NACHTWIDDER(0x3A3A6A, Kind.MELEE, List.of()),
    SEELENREIHER(0x40C0C0, Kind.OVERLAY, List.of()),
    ASCHENGEIST(0x40B0C0, Kind.OVERLAY, List.of());

    /** Grundart: Nahkämpfer, Schütze, Gehirn-KI (Borstlinge, Keiler), nur nebenher (Flieger, Zauberer) oder Eigenes. */
    public enum Kind {
        MELEE, RANGED, BRAIN, OVERLAY, OTHER
    }

    private final int color;
    private final Kind kind;
    private final List<MoveKind> pool;

    Family(int color, Kind kind, List<MoveKind> pool) {
        this.color = color;
        this.kind = kind;
        this.pool = pool;
    }

    public int color() {
        return this.color;
    }

    public Kind kind() {
        return this.kind;
    }

    /** Kämpft die Familie aus der Nähe (dann kann sie umkreisen und sich decken)? */
    public boolean melee() {
        return this.kind == Kind.MELEE || this.kind == Kind.BRAIN;
    }

    /** Steuert ein Gehirn (statt Zielen) das Monster? */
    public boolean brain() {
        return this.kind == Kind.BRAIN;
    }

    /** Läuft alles neben dem gewohnten Verhalten her (Flieger, Zauberer)? */
    public boolean overlay() {
        return this.kind == Kind.OVERLAY;
    }

    /**
     * Ein eigenes Monster der Mod (ab dem Werwolf)? Es ruft seit 4.0.9 mit seiner eigenen Stimme; die übrigen Familien treten an
     * die Stelle der Wesen von Minecraft und behalten deren Laute.
     */
    public boolean own() {
        return this.ordinal() >= WERWOLF.ordinal();
    }

    public boolean flying() {
        return this == GLUTGEIST || this == QUALLE || this == NACHTMAHR || this == SEELENREIHER || this == ASCHENGEIST;
    }

    /** Die Angriffe, aus denen gewählt wird (Borstlinge und Banditen mit Fernwaffe schießen statt zu schlagen). */
    public List<MoveKind> pool(boolean ranged) {
        if (ranged && this == BORSTLING) {
            return RANGED_BORSTLING;
        }
        if (ranged && this == BANDIT) {
            return RANGED_BANDIT;
        }
        return this.pool;
    }

    private static final List<MoveKind> RANGED_BORSTLING = List.of(VOLLEY, AIMED, ROAR, SPEAR);
    private static final List<MoveKind> RANGED_BANDIT = List.of(VOLLEY, AIMED, BACKSTEP, NET);

    /** Die Familie eines Monsters oder null (Bosse, Begleiter der Bosse, Reittiere und was zu eigen ist, bleiben, wie sie sind). */
    public static @Nullable Family of(Mob mob) {
        // die Mini-Bosse (seit 1.15) haben ihre eigenen Künste
        if (mob instanceof io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss) {
            return null;
        }
        if (mob instanceof Revenant || mob instanceof Mummy || mob instanceof DrownedCorpse || mob instanceof UndeadVillager
                || mob instanceof RottenBristling) {
            return UNTOTE;
        }
        if (mob instanceof Boneman || mob instanceof FrostBones || mob instanceof BogBones || mob instanceof DryBones) {
            return GEBEINE;
        }
        if (mob instanceof Brandgebein) {
            return BRANDGEBEIN;
        }
        if (mob instanceof CrawlingSpider spider) {
            return switch (spider.kind()) {
                case WALD -> SPINNE_WALD;
                case WUESTE -> SPINNE_WUESTE;
                case DSCHUNGEL -> SPINNE_DSCHUNGEL;
                case SCHNEE -> SPINNE_SCHNEE;
                case SUMPF -> SPINNE_SUMPF;
                case WIESE -> SPINNE_WIESE;
                case BLUETE -> SPINNE_BLUETE;
                case DUNKEL -> SPINNE_DUNKEL;
                case WITWE -> SPINNE_WITWE;
                case TIEFE -> SPINNE_TIEFE;
                case HOEHLE -> SPINNE_HOEHLE;
            };
        }
        if (mob instanceof PlantCreeper creeper) {
            return switch (creeper.getLook()) {
                case WALD -> KRIECHER_WALD;
                case WUESTE -> KRIECHER_WUESTE;
                case SCHNEE -> KRIECHER_SCHNEE;
                case HOEHLE -> KRIECHER_HOEHLE;
                case DSCHUNGEL -> KRIECHER_DSCHUNGEL;
                case SUMPF -> KRIECHER_SUMPF;
                case KUESTE -> KRIECHER_KUESTE;
                case BERG -> KRIECHER_BERG;
                case TIEFE -> KRIECHER_TIEFE;
                case GLUT -> KRIECHER_GLUT;
                case LEERE -> KRIECHER_LEERE;
            };
        }
        if (mob instanceof Hag) {
            return HEXE;
        }
        if (mob instanceof Highwayman) {
            return PLUENDERER;
        }
        if (mob instanceof Butcher) {
            return DIENER;
        }
        if (mob instanceof Conjurer) {
            return BESCHWOERER;
        }
        if (mob instanceof Trickster) {
            return GAUKLER;
        }
        if (mob instanceof Devastator) {
            return VERWUESTER;
        }
        if (mob instanceof Ooze || mob instanceof Glutschleim) {
            return SCHLEIM;
        }
        if (mob instanceof Leerwandler) {
            return LEERWANDLER;
        }
        if (mob instanceof Borstling) {
            return BORSTLING;
        }
        if (mob instanceof BristleGiant) {
            return HUENE;
        }
        if (mob instanceof Glutkeiler || mob instanceof Moderkeiler) {
            return KEILER;
        }
        if (mob instanceof Glutgeist) {
            return GLUTGEIST;
        }
        if (mob instanceof Rauchqualle) {
            return QUALLE;
        }
        if (mob instanceof Nightmare) {
            return NACHTMAHR;
        }
        if (mob instanceof WerewolfEntity) {
            return WERWOLF;
        }
        if (mob instanceof MireShamblerEntity) {
            return MOORSCHLURFER;
        }
        if (mob instanceof RiftHoundEntity) {
            return RISSJAEGER;
        }
        if (mob instanceof CaveTrollEntity) {
            return HOEHLENTROLL;
        }
        if (mob instanceof LindwormEntity) {
            return LINDWURM;
        }
        if (mob instanceof ThornWightEntity) {
            return DORNENWICHT;
        }
        if (mob instanceof ShadeStalkerEntity) {
            return SCHATTENPIRSCHER;
        }
        if (mob instanceof CrystalCrawlerEntity) {
            return KRISTALLKRABBLER;
        }
        if (mob instanceof ShardWardenEntity) {
            return SPLITTERWAECHTER;
        }
        if (mob instanceof DistortlingEntity) {
            return ZERRLING;
        }
        if (mob instanceof BanditEntity) {
            return BANDIT;
        }
        if (mob instanceof NightRamEntity) {
            return NACHTWIDDER;
        }
        if (mob instanceof SoulHeronEntity) {
            return SEELENREIHER;
        }
        if (mob instanceof AshWraithEntity) {
            return ASCHENGEIST;
        }
        return null;
    }

    /** Kämpft dieses Monster aus der Ferne (Bogen, Armbrust)? */
    public static boolean ranged(Mob mob, Family family) {
        return switch (family) {
            case GEBEINE, PLUENDERER, GAUKLER, HEXE -> true;
            case BORSTLING, BANDIT -> mob.getMainHandItem().getItem() instanceof CrossbowItem
                    || mob.getMainHandItem().getItem() instanceof BowItem;
            default -> false;
        };
    }

    /** Schleime nur ab mittlerer Größe (die winzigen haben nichts Besonderes). */
    /**
     * Hat das Monster ein eigenes Tempo (der Schattenpirscher schleicht nur, wenn man ihn ansieht, und hetzt sonst)? Dann
     * ändern weder Temperament noch Raserei sein Tempo – sonst ginge sein Kniff verloren.
     */
    public static boolean ownPace(Mob mob) {
        return mob instanceof ShadeStalkerEntity;
    }

    /** Wie stark Temperament und Raserei am Tempo rütteln: bei Zombies nur halb so sehr, sie sollen langsam bleiben. */
    public static double pace(Mob mob) {
        return ownPace(mob) ? 0.0 : mob instanceof Shambler ? 0.5 : 1.0;
    }

    public static boolean big(Mob mob) {
        return !(mob instanceof AbstractCubeMob cube) || cube.getSize() >= 2;
    }
}
