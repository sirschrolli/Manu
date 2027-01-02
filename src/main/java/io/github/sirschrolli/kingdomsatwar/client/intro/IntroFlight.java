package io.github.sirschrolli.kingdomsatwar.client.intro;

import io.github.sirschrolli.kingdomsatwar.client.intro.IntroScript.Scene.Kind;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.IntroVisionEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.sky.StageSky;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Erzähl-Intro „Das Siegel“ als Bilderfolge in der eigenen Welt – alles nur auf dem eigenen Bildschirm (seit 1.0 Beta 17 mit neuer
 * Geschichte und in zehn Zeilen):
 * <ol>
 *     <li><b>Licht und Schatten:</b> Ein ruhiger Morgen über dem Land. Dann bricht eine Säule aus Schatten aus der Erde, in ihr erhebt sich
 *     Nyxar; Schwaden kriechen über das Land, das Bild wird dunkel.</li>
 *     <li><b>Die sechs Drachen:</b> Pyrrhon, Voltarion, Verdantis, Glaciara und Thalassa fliegen aus allen Richtungen
 *     heran, Terragon bricht aus dem Boden. Sie bilden ein Sechseck um die Dunkelheit, aus ihren Herzen laufen Strahlen in
 *     ihren Farben zu Nyxar; eine Lichtkugel umschließt ihn und drückt ihn mitsamt der Säule unter die Erde.
 *     Blitz, Druckwelle – und am Boden leuchtet das Siegel. Sechs Splitter fliegen in die Herzen der Drachen.</li>
 *     <li><b>Hüter werden Bestien:</b> Das Leuchten in ihren Herzen wird violett, Schatten quellen aus ihrer Brust. Sie brüllen auf und ziehen
 *     davon, in schnellen Schnitten jeder in seinem Element. Das Siegel am Boden bekommt Risse, es pocht darunter – und für einen
 *     Augenblick sieht man, was geschieht, wenn es bricht: Nyxar schießt aus der Erde auf den Betrachter zu, alles wird schwarz.</li>
 *     <li><b>Der Weg:</b> Am Horizont stehen sechs Lichtsäulen über den Nestern. Sechs Lichter fliegen von dort in den Kreis zurück, das
 *     Siegel leuchtet golden auf, und in seiner Mitte öffnet sich das Tor. Dann das Heer: Soldaten, die salutieren.</li>
 *     <li><b>Die Schlussbilder:</b> Ein Drache rauscht über das Heer hinweg, das volle Orchester setzt ein, und auf seinen Schlag wechseln
 *     die Bilder: der Flug durch die Mondnacht, Nyxar, der das Siegel zerbricht, das Licht, das ihn bannt – und aus dem Weiß heraus der
 *     Morgen über dem Heer (welche Bilder wann kommen, steht in {@code intro.json}).</li>
 *     <li><b>Der Titel:</b> Die Kamera steigt über das Land, drei Drachen ziehen über sie hinweg.</li>
 * </ol>
 * Die Zeitpunkte richten sich nach den Zeilen des Erzählers in der gewählten Sprache. Die Flughöhen passen sich dem
 * Gelände an.
 */
final class IntroFlight {
    /** Die Drachen im Sechseck (wie im Siegelkreis: Gegensätze liegen sich gegenüber). */
    static final DragonType[] RING = {DragonType.FIRE, DragonType.LIGHTNING, DragonType.NATURE, DragonType.ICE, DragonType.WATER,
            DragonType.EARTH};
    /** So viele Zeilen spricht der Erzähler. */
    private static final int LINES = 10;
    /** Reihenfolge der schnellen Schnitte und der Lichtsäulen am Horizont: Asche, Eis, Sturmgipfel, Hain, Fels, Meer. */
    static final DragonType[] MONTAGE = {DragonType.FIRE, DragonType.ICE, DragonType.LIGHTNING, DragonType.NATURE, DragonType.EARTH,
            DragonType.WATER};
    static final int HEARTBEATS = 4;
    private static final int FIRST_ID = -2_100_000_000;
    private static final int FIRST_SOLDIER_ID = -2_050_000_000;
    /** Halbmesser des Sechsecks der Drachen. */
    private static final double RADIUS = 30.0;
    /** Abstand der Mitte vor dem Spieler – alles bleibt nahe genug, dass es auch bei kleiner Sichtweite geladen ist. */
    private static final double AHEAD = 42.0;
    private static final int EARTH = indexOf(DragonType.EARTH);
    private static final int WATER = indexOf(DragonType.WATER);
    private static final int FIRE = indexOf(DragonType.FIRE);
    private static final int LIGHTNING = indexOf(DragonType.LIGHTNING);
    private static final int ICE = indexOf(DragonType.ICE);

    private static @Nullable IntroFlight active;

    /** Ton abspielen (die Bilderfolge kennt den Bildschirm nicht). */
    interface Sounds {
        void play(SoundEvent sound, float volume, float pitch);
    }

    private final ClientLevel level;
    private final DoubleSupplier clock;
    private final Sounds sounds;
    private final RandomSource random = RandomSource.create(4711L);
    private final Vec3 home;
    private final Vec3 forward;
    private final Vec3 right;
    private final Vec3 center;
    private final double hover;
    private final double baseAngle;
    private final double length;
    private final double[] lineStart = new double[LINES];
    private final double[] lineEnd = new double[LINES];

    // Zeitmarken (Sekunden)
    private final double riseStart;
    private final double riseEnd;
    private final double spreadStart;
    private final double arriveStart;
    private final double arriveEnd;
    private final double beamStart;
    private final double sinkStart;
    private final double seal;
    private final double shardStart;
    private final double shardEnd;
    /** Die Dunkelheit sickert in die Herzen … */
    private final double corruptStart;
    /** … und die Drachen werden wild. */
    private final double scatter;
    private final double montageStart;
    private final double montageEnd;
    /** Das Siegel zerfällt (Risse, Pochen) … */
    private final double warnStart;
    /** … und so sähe es aus, wenn es bräche: Nyxar stößt hervor, dann Schwärze bis {@link #hopeStart}. */
    private final double swallowStart;
    private final double swallowEnd;
    /** Der Weg: Lichtsäulen, die Lichter kehren in den Kreis zurück, das Tor öffnet sich. */
    private final double hopeStart;
    private final double returnStart;
    private final double gateStart;
    private final double homeStart;
    private final double salute;
    private final double finalStart;
    /** Der Drache rauscht über die Kamera hinweg. */
    private final double flyover;
    private final double[] cuts;
    /** Die Schlussbilder nach dem letzten Wort: wann sie beginnen (−1: keine), wie lang ein Takt der Musik ist und nach wie vielen der Titel kommt. */
    private final double finaleStart;
    private final double finaleBar;
    private final double finaleBars;
    private final List<IntroScript.Scene> scenes;
    /** Wann darin das Licht einschlägt (weißer Blitz auf den Schlag). */
    private final double[] flashes;
    private IntroScript.@Nullable Scene lastScene;

    private final DragonBossEntity[] dragons = new DragonBossEntity[6];
    private final Vec3[] groundSpot = new Vec3[6];
    private @Nullable DragonBossEntity nyxar;
    private @Nullable IntroVisionEntity vision;
    private final List<SoldierEntity> soldiers = new ArrayList<>();
    private final List<LightningBolt> bolts = new ArrayList<>();
    private Vec3 soldierCenter;
    private final boolean[] done = new boolean[64];
    private double cameraLift;
    private int lastSegment = -1;
    /** Wo die Kamera zuletzt stand. */
    private Vec3 eye = Vec3.ZERO;

    IntroFlight(ClientLevel level, Vec3 home, float playerYaw, IntroScript script, List<IntroScript.Line> lines, DoubleSupplier clock,
            Sounds sounds) {
        this.level = level;
        this.clock = clock;
        this.sounds = sounds;
        this.home = home;
        this.length = script.length();
        double yaw = Math.toRadians(playerYaw);
        this.forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        this.right = new Vec3(-this.forward.z, 0.0, this.forward.x);
        this.baseAngle = Math.atan2(this.forward.z, this.forward.x);
        // Mitte der Vision: vor dem Spieler, auf dem Boden
        Vec3 c = home.add(this.forward.scale(AHEAD));
        int ground = this.canopy(c.x, c.z, 15, this.ground(c.x, c.z, (int) home.y));
        this.center = new Vec3(Math.floor(c.x) + 0.5, ground, Math.floor(c.z) + 0.5);
        int highest = ground;
        for (int dx = -40; dx <= 40; dx += 8) {
            for (int dz = -40; dz <= 40; dz += 8) {
                highest = Math.max(highest, this.ground(this.center.x + dx, this.center.z + dz, ground));
            }
        }
        this.hover = Math.max(highest + 16.0, ground + 27.0);
        this.soldierCenter = this.clearing(home.add(this.forward.scale(9.0)));
        for (int i = 0; i < 6; i++) {
            Vec3 spot = this.center.add(this.dir(i).scale(RADIUS));
            this.groundSpot[i] = new Vec3(spot.x, this.ground(spot.x, spot.z, ground), spot.z);
        }

        // Zeilen des Erzählers (fehlen welche, werden sie aus den Abschnitten geschätzt)
        double world = script.section("world", 6.7);
        double dragonsAt = script.section("dragons", 17.0);
        double wonder = script.section("wonder", 33.0);
        double knights = script.section("knights", 47.0);
        double finale = script.section("finale", 60.0);
        double[] guess = {world, world + (dragonsAt - world) * 0.4, dragonsAt, dragonsAt + (wonder - dragonsAt) * 0.55,
                wonder, wonder + (knights - wonder) * 0.6, knights, knights + (finale - knights) * 0.6, finale, finale + 3.5};
        for (int i = 0; i < LINES; i++) {
            if (i < lines.size()) {
                this.lineStart[i] = lines.get(i).start();
                this.lineEnd[i] = lines.get(i).end();
            } else {
                this.lineStart[i] = guess[i];
                this.lineEnd[i] = guess[i] + 3.5;
            }
        }
        double[] l = this.lineStart;
        double[] e = this.lineEnd;
        // 1 „… gab es das Licht … und den Schatten“ – beim letzten Wort bebt die Erde; 2 Nyxar bricht hervor, Wälder verdorren
        this.riseStart = Math.max(0.8, e[0] - 1.1);
        this.riseEnd = l[1] + Math.max(2.5, (e[1] - l[1]) * 0.42);
        this.spreadStart = l[1] + (e[1] - l[1]) * 0.42;
        // 3 Sechs Drachen – sie kommen, während ihre Elemente genannt werden; „Also sperrten sie ihn ein“
        this.arriveStart = l[2] - 1.4;
        this.arriveEnd = Math.max(l[2] + (e[2] - l[2]) * 0.72, this.arriveStart + 5.0);
        this.beamStart = Math.max(e[2] - 1.9, this.arriveEnd);
        this.sinkStart = this.beamStart + 1.5;
        // 4 Sie schmieden das Siegel und teilen es in sechs Splitter
        this.seal = Math.max(l[3] + 1.2, this.sinkStart + 2.4);
        this.shardStart = this.seal + 1.2;
        this.shardEnd = Math.max(e[3] + 0.2, this.shardStart + 3.2);
        // 5 Schatten sickern in ihre Herzen; „… machte aus Hütern Bestien“ – dann (ohne Worte) die schnellen Schnitte
        this.corruptStart = Math.max(l[4] + 0.8, this.shardEnd);
        this.scatter = Math.max(e[4] - 1.8, this.corruptStart + 2.0);
        this.montageStart = Math.max(e[4] + 0.2, this.scatter + 1.6);
        this.montageEnd = Math.max(l[5] - 0.2, this.montageStart + 2.7);
        // 6 Das Siegel zerfällt; „… verschlingt die Schattenwelt alles“
        this.warnStart = this.montageEnd;
        this.swallowStart = Math.max(l[5] + (e[5] - l[5]) * 0.58, this.warnStart + 2.5);
        this.swallowEnd = this.swallowStart + 2.3;
        // 7 Der Weg: Befreie die Drachen – bring die Splitter in den Kreis – öffne das Tor (der Morgen graut schon vor den Worten)
        this.hopeStart = Math.max(Math.min(l[6] - 0.3, this.swallowEnd + 1.1), this.swallowEnd + 0.4);
        double way = Math.max(6.0, e[6] - l[6]);
        this.returnStart = l[6] + way * 0.32;
        this.gateStart = Math.max(l[6] + way * 0.62, this.returnStart + 2.6);
        // 8 Das Königreich und sein Heer
        this.homeStart = Math.max(l[7] - 0.4, this.gateStart + 2.0);
        this.salute = this.homeStart + Math.max(2.0, (e[7] - this.homeStart) * 0.62);
        // 9 „Dies ist dein Königreich“ und 10 „Und dies ist dein Krieg“
        this.finalStart = l[8] - 0.4;
        this.flyover = l[9] + 0.2;
        double shot = (this.montageEnd - this.montageStart) / 6.0;
        // erst sieht man von oben alle sechs Splitter aus dem Siegel aufsteigen, dann Pyrrhon aus der Nähe
        double closeUp = Math.min(Math.max(this.shardStart + 2.8, e[3] - 1.4), this.corruptStart - 0.2);
        this.cuts = new double[] {closeUp, this.montageStart, this.montageStart + shot, this.montageStart + 2 * shot,
                this.montageStart + 3 * shot, this.montageStart + 4 * shot, this.montageStart + 5 * shot, this.warnStart, this.homeStart};
        IntroScript.Finale last = script.finale();
        this.finaleStart = last == null ? -1.0 : last.start();
        this.finaleBar = last == null ? 1.0 : last.bar();
        this.finaleBars = last == null ? 0.0 : (script.titleCardStart() - last.start()) / last.bar();
        this.scenes = last == null ? List.of() : last.scenes();
        this.flashes = this.scenes.stream().filter(scene -> scene.hit() >= 0.0 && scene.kind() != Kind.BREAK)
                .mapToDouble(scene -> this.finaleStart + scene.hit() * this.finaleBar).toArray();
        active = this;
    }

    static @Nullable IntroFlight active() {
        return active;
    }

    /** Die Zeit der Geschichte für die Lichteffekte (fließend): zum Schluss kehren frühere Augenblicke wieder, siehe {@link #story}. */
    double now() {
        return this.story(this.clock.getAsDouble());
    }

    // =====================================================================================
    // Die Schlussbilder
    // =====================================================================================

    /** Der Takt der Schlussmusik, in dem man gerade ist (0 am Anfang, davor negativ). */
    private double bar(double t) {
        return this.finaleStart < 0.0 ? -999.0 : (t - this.finaleStart) / this.finaleBar;
    }

    /** Welches Schlussbild zu sehen ist (null: noch keines). */
    private IntroScript.@Nullable Scene scene(double t) {
        double bar = this.bar(t);
        IntroScript.Scene current = null;
        for (IntroScript.Scene scene : this.scenes) {
            if (bar >= scene.from()) {
                current = scene;
            }
        }
        return current;
    }

    private @Nullable Kind kind(double t) {
        IntroScript.Scene scene = this.scene(t);
        return scene == null ? null : scene.kind();
    }

    /** Wie weit das Bild ist (0 am Anfang, 1 am Ende; das letzte läuft bis zum Titel). */
    private double progress(double t) {
        IntroScript.Scene scene = this.scene(t);
        return scene == null ? 0.0 : Mth.clamp((this.bar(t) - scene.from()) / (Math.min(scene.to(), this.finaleBars) - scene.from()), 0.0, 1.0);
    }

    /**
     * Welche Stelle der Geschichte man gerade sieht. Meist die, die eben erzählt wird; zum Schluss können drei Augenblicke wiederkehren:
     * die Drachen um das frisch geschmiedete Siegel, das Siegel, das zerbricht, und das Licht, das Nyxar bannt. Alle Bilder (Drachen, Säule,
     * Strahlen, Siegel) hängen nur von dieser Zeit ab.
     */
    double story(double t) {
        IntroScript.Scene scene = this.scene(t);
        if (scene == null) {
            return t;
        }
        double bar = this.bar(t);
        double before = Mth.clamp((bar - scene.from()) / Math.max(0.1, scene.hit() - scene.from()), 0.0, 1.0);
        return switch (scene.kind()) {
            case WATCH -> this.shardEnd - 0.5 + 0.5 * this.progress(t);
            case BREAK -> bar < scene.hit() ? Mth.lerp(before, this.warnStart, this.swallowStart)
                    : this.swallowStart + 2.5 * (bar - scene.hit()) / Math.max(0.1, scene.to() - scene.hit());
            case LIGHT -> bar < scene.hit() ? Mth.lerp(before, this.beamStart + 0.7, this.seal) : this.seal + (bar - scene.hit()) * this.finaleBar;
            default -> t;
        };
    }

    /** Beginn des Schlussakkords mit dem Titel. */
    private double finaleEnd() {
        return this.finaleStart + this.finaleBars * this.finaleBar;
    }

    /** Der Flug durch die Mondnacht: Pyrrhon in weitem Bogen um die Mitte, hinter ihm links und rechts Voltarion und Glaciara. */
    private @Nullable Vec3 ridePosition(int i, double t) {
        if (i != FIRE && i != LIGHTNING && i != ICE) {
            return null;
        }
        double behind = i == FIRE ? 0.0 : 0.42;
        double radius = i == FIRE ? 45.0 : i == LIGHTNING ? 57.0 : 34.0;
        double angle = this.baseAngle - 1.9 + 0.34 * (t - this.finaleStart) - behind;
        double height = this.hover + (i == FIRE ? 3.0 : 8.0) + 1.6 * Math.sin(t * 0.9 + i);
        return new Vec3(this.center.x + Math.cos(angle) * radius, height, this.center.z + Math.sin(angle) * radius);
    }

    /** Der Anflug: die drei kommen aus dem ersten Licht am Horizont auf die Kamera zu und jagen dicht über sie hinweg. */
    private @Nullable Vec3 chargePosition(int i, double t) {
        IntroScript.Scene scene = this.lastScene;
        if (scene == null || i != FIRE && i != LIGHTNING && i != ICE) {
            return null;
        }
        double u = t - this.finaleStart - scene.from() * this.finaleBar;
        double length = (Math.min(scene.to(), this.finaleBars) - scene.from()) * this.finaleBar;
        double away = Mth.lerp(u / length, 130.0, 9.0) + (i == FIRE ? 0.0 : i == LIGHTNING ? 15.0 : 21.0);
        double side = i == FIRE ? 1.5 : i == LIGHTNING ? 21.0 : -23.0;
        double height = (i == FIRE ? 1.0 : 7.0) + 1.8 * Math.sin(u * 1.7 + i) - 9.0 * Math.sin(Mth.clamp(u / length, 0.0, 1.0) * Math.PI);
        return this.chargeEye().add(this.forward.scale(away)).add(this.right.scale(side * (0.55 + away / 220.0))).add(0.0, height, 0.0);
    }

    private Vec3 chargeEye() {
        return this.center.with(net.minecraft.core.Direction.Axis.Y, this.hover + 7.0).subtract(this.forward.scale(20.0));
    }

    /**
     * Unter dem Titel ziehen drei Drachen über die Kamera und das Heer hinweg zum Horizont: Pyrrhon in der Mitte, Voltarion und Glaciara
     * weit links und rechts – neben der Titelkarte bleiben sie zu sehen, bis das Bild verlischt.
     */
    private @Nullable Vec3 paradePosition(int i, double t) {
        double u = t - this.finaleEnd() - (i == FIRE ? 0.5 : i == LIGHTNING ? 0.9 : 1.5);
        if (i != FIRE && i != LIGHTNING && i != ICE || u < -2.4) {
            return null;
        }
        double way = -22.0 + 23.0 * u - 0.55 * u * u;
        double side = i == FIRE ? 3.0 : (i == LIGHTNING ? 1.0 : -1.0) * (24.0 + 9.5 * Math.max(0.0, u));
        double height = i == FIRE ? 34.0 : i == LIGHTNING ? 26.0 : 31.0;
        return this.soldierCenter.add(this.forward.scale(way)).add(this.right.scale(side))
                .with(net.minecraft.core.Direction.Axis.Y, this.soldierCenter.y + height + 0.9 * u + 1.4 * Math.sin(u * 0.8 + i));
    }

    /** Beim Bildwechsel treten alle neu auf – sonst glitten sie sichtbar von ihrem alten an den neuen Platz. */
    private void changeCast(double t) {
        IntroScript.Scene scene = this.scene(t);
        if (scene == this.lastScene) {
            return;
        }
        this.lastScene = scene;
        // Rauch und Funken des vorigen Bildes hingen sonst noch in der Luft
        net.minecraft.client.Minecraft.getInstance().particleEngine.clearParticles();
        for (int i = 0; i < 6; i++) {
            if (this.dragons[i] != null) {
                this.level.removeEntity(this.dragons[i].getId(), Entity.RemovalReason.DISCARDED);
                this.dragons[i] = null;
            }
        }
        if (this.nyxar != null) {
            this.level.removeEntity(this.nyxar.getId(), Entity.RemovalReason.DISCARDED);
            this.nyxar = null;
        }
    }

    /** Rufe und Jubel zu den Schlussbildern; die Musik hat hier das Sagen, darum leise. */
    private void finaleEvents(double t) {
        if (this.finaleStart < 0.0) {
            return;
        }
        if (this.once(56, t, this.finaleStart + 0.3)) {
            this.sounds.play(ModSounds.dragon(DragonType.FIRE).roar(), 0.45f, 1.0f);
        }
        for (IntroScript.Scene scene : this.scenes) {
            double hit = this.finaleStart + scene.hit() * this.finaleBar;
            if (scene.kind() == Kind.BREAK) {
                if (this.once(57, t, hit)) {
                    this.sounds.play(ModSounds.SHADOW_DRAGON.roar(), 0.6f, 0.95f);
                    this.sounds.play(SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 0.5f);
                }
                if (this.once(58, t, hit + 0.1) && this.nyxar != null) {
                    this.nyxar.cinematicAnim(BossAnims.ROAR);
                }
            } else if (scene.kind() == Kind.LIGHT && this.once(59, t, hit)) {
                this.sounds.play(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.45f, 0.8f);
                this.burst();
            } else if (scene.kind() == Kind.CHARGE && this.once(63, t, this.finaleStart + (scene.from() + 0.55) * this.finaleBar)) {
                this.sounds.play(ModSounds.dragon(DragonType.LIGHTNING).roar(), 0.45f, 1.0f);
            } else if ((scene.kind() == Kind.DAWN || scene.kind() == Kind.MORNING)
                    && this.once(scene.kind() == Kind.DAWN ? 60 : 55, t, this.finaleStart + (scene.from() + 0.5) * this.finaleBar)) {
                this.cheer();
            }
        }
        if (this.once(61, t, this.finaleEnd() + 0.3)) {
            this.cheer();
        }
        if (this.once(62, t, this.finaleEnd() + 0.2)) {
            this.sounds.play(ModSounds.dragon(DragonType.FIRE).roar(), 0.4f, 1.05f);
        }
    }

    private void cheer() {
        for (SoldierEntity soldier : this.soldiers) {
            soldier.handleEntityEvent(SoldierEntity.EVENT_CHEER);
        }
    }

    Vec3 center() {
        return this.center;
    }

    private static int indexOf(DragonType type) {
        for (int i = 0; i < RING.length; i++) {
            if (RING[i] == type) {
                return i;
            }
        }
        return 0;
    }

    /** Winkel (Bogenmaß, in der x-z-Ebene) des Platzes im Sechseck: Pyrrhon steht auf der anderen Seite der Mitte. */
    double ringAngle(int i) {
        return this.baseAngle + i * Math.PI / 3.0;
    }

    private Vec3 dir(int i) {
        double a = this.ringAngle(i);
        return new Vec3(Math.cos(a), 0.0, Math.sin(a));
    }

    /** Höchster Punkt (mit Baumkronen) rund um eine Stelle. */
    private double clearance(Vec3 pos) {
        int max = this.ground(pos.x, pos.z, (int) pos.y - 3);
        for (int dx = -6; dx <= 6; dx += 3) {
            for (int dz = -6; dz <= 6; dz += 3) {
                max = Math.max(max, this.ground(pos.x + dx, pos.z + dz, max));
            }
        }
        return max;
    }

    /**
     * Die Höhe, in der das Siegel liegt: knapp über den Baumkronen im Umkreis (einzelne Spitzen ragen hindurch), damit man es auch im Wald
     * und am Hang ganz sieht.
     */
    private int canopy(double x, double z, int radius, int fallback) {
        List<Integer> heights = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx += 3) {
            for (int dz = -radius; dz <= radius; dz += 3) {
                if (dx * dx + dz * dz <= radius * radius) {
                    heights.add(this.ground(x + dx, z + dz, fallback));
                }
            }
        }
        heights.sort(null);
        return Math.max(fallback, heights.get(heights.size() * 9 / 10));
    }

    /**
     * Ein freier Platz für die Soldaten nahe der gewünschten Stelle: möglichst ohne Laub darüber, nicht im Wasser und
     * eben (im Wald stünden sie sonst unsichtbar unter den Bäumen).
     */
    private Vec3 clearing(Vec3 wanted) {
        Vec3 best = wanted;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int dx = -54; dx <= 54; dx += 3) {
            for (int dz = -54; dz <= 54; dz += 3) {
                double x = wanted.x + dx;
                double z = wanted.z + dz;
                int free = 0;
                int min = Integer.MAX_VALUE;
                int max = Integer.MIN_VALUE;
                // Platz für die Reihen und davor (zum Spieler hin) für die Kamera, die ihnen ins Gesicht sieht
                for (int side = -4; side <= 4; side += 2) {
                    for (int ahead = -4; ahead <= 14; ahead += 2) {
                        int bx = Mth.floor(x + this.right.x * side - this.forward.x * ahead);
                        int bz = Mth.floor(z + this.right.z * side - this.forward.z * ahead);
                        int open = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                        int top = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
                        boolean water = !this.level.getFluidState(new BlockPos(bx, open - 1, bz)).isEmpty();
                        if (top == open && !water) {
                            free++;
                        }
                        min = Math.min(min, open);
                        max = Math.max(max, open);
                    }
                }
                // auch wo die Kamera zum Schluss aufsteigt, soll frei sein
                Vec3 behind = new Vec3(x, 0.0, z).subtract(this.forward.scale(14.0));
                int lookout = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(behind.x), Mth.floor(behind.z));
                if (min <= this.level.getMinY() + 1) {
                    continue;     // hier ist noch nichts geladen
                }
                double score = free * 1.5 - (max - min) * 3.0 -Math.max(0, lookout - max - 4) * 0.6 - Math.sqrt(dx * dx + dz * dz) * 0.12;
                if (score > bestScore) {
                    bestScore = score;
                    best = new Vec3(Math.floor(x) + 0.5, wanted.y, Math.floor(z) + 0.5);
                }
            }
        }
        return best;
    }

    private int ground(double x, double z, int fallback) {
        int h = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return h <= this.level.getMinY() + 1 ? fallback : h;
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    void tick(double t) {
        if (this.vision == null) {
            this.vision = ModEntities.INTRO_VISION.get().create(this.level, EntitySpawnReason.LOAD);
            if (this.vision != null) {
                this.vision.setId(FIRST_ID - 2000);
                this.vision.snapTo(this.center.x, this.center.y, this.center.z, 0.0f, 0.0f);
                this.level.addEntity(this.vision);
            }
        }
        this.changeCast(t);
        double scene = this.story(t);
        this.updateNyxar(scene);
        for (int i = 0; i < 6; i++) {
            this.updateDragon(i, scene);
        }
        this.updateSoldiers(t);
        this.particles(scene);
        this.events(t);
        this.finaleEvents(t);
    }

    private boolean once(int id, double t, double at) {
        if (!this.done[id] && t >= at) {
            this.done[id] = true;
            return true;
        }
        return false;
    }

    /** Töne und einmalige Ereignisse. */
    private void events(double t) {
        if (this.once(0, t, this.riseStart)) {
            this.sounds.play(SoundEvents.WARDEN_EMERGE, 0.9f, 0.6f);
        }
        if (this.once(1, t, this.riseEnd - 0.6) && this.nyxar != null) {
            this.nyxar.cinematicAnim(BossAnims.ROAR);
            // seit 4.0.5 brüllt jeder Drache mit der Stimme seines Elements
            this.sounds.play(ModSounds.SHADOW_DRAGON.roar(), 0.9f, 0.9f);
        }
        if (this.once(2, t, this.spreadStart)) {
            this.sounds.play(SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD.value(), 0.8f, 0.7f);
        }
        for (int i = 0; i < 6; i++) {
            if (this.once(3 + i, t, this.arrivalEnd(i) - 0.6)) {
                DragonBossEntity dragon = this.dragons[i];
                if (dragon != null) {
                    dragon.cinematicAnim(BossAnims.ROAR);
                }
                if (i % 2 == 0) {
                    this.sounds.play((dragon != null ? dragon.voice() : ModSounds.dragon(DragonType.FIRE)).roar(), 0.6f, 1.0f + i * 0.03f);
                }
            }
        }
        if (this.once(9, t, this.beamStart)) {
            this.sounds.play(SoundEvents.BEACON_ACTIVATE, 1.0f, 0.7f);
        }
        if (this.once(10, t, this.sinkStart) && this.nyxar != null) {
            this.nyxar.cinematicAnim(BossAnims.ROAR);
            this.sounds.play(ModSounds.SHADOW_DRAGON.roar(), 0.8f, 0.85f);
        }
        if (this.once(11, t, this.seal)) {
            this.sounds.play(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8f, 0.75f);
            this.sounds.play(SoundEvents.BEACON_POWER_SELECT, 1.0f, 0.6f);
            this.sounds.play(SoundEvents.GENERIC_EXPLODE.value(), 0.45f, 0.6f);
            this.burst();
        }
        for (int i = 0; i < 6; i++) {
            if (this.once(12 + i, t, this.shardArrival(i))) {
                this.sounds.play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 0.7f + i * 0.08f);
            }
        }
        if (this.once(18, t, this.scatter + 0.2)) {
            DragonBossEntity fire = this.dragons[FIRE];
            if (fire != null) {
                fire.cinematicAnim(BossAnims.ROAR);
            }
            this.sounds.play((fire != null ? fire.voice() : ModSounds.dragon(DragonType.FIRE)).roar(), 0.9f, 0.95f);
        }
        for (int j = 0; j < 6; j++) {
            if (this.once(19 + j, t, this.cuts[1 + j])) {
                this.montageSound(MONTAGE[j]);
            }
        }
        if (this.once(25, t, this.salute)) {
            for (SoldierEntity soldier : this.soldiers) {
                soldier.handleEntityEvent(soldier.getSoldierType() == SoldierType.CAPTAIN ? SoldierEntity.EVENT_CHEER : SoldierEntity.EVENT_SALUTE);
            }
        }
        if (this.once(26, t, this.hopeStart + 0.4)) {
            this.sounds.play(SoundEvents.BEACON_AMBIENT, 1.0f, 0.8f);
        }
        for (int k = 0; k < HEARTBEATS; k++) {
            if (this.once(27 + k, t, this.heartbeat(k))) {
                this.sounds.play(SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.75f);
                if (k == 0) {
                    this.sounds.play(SoundEvents.WARDEN_EMERGE, 0.35f, 0.5f);
                }
                this.sounds.play(SoundEvents.DEEPSLATE_BREAK, 0.8f, 0.5f + k * 0.05f);   // wieder ein Riss
            }
        }
        // so sähe es aus, wenn das Siegel von selbst bräche
        if (this.once(31, t, this.swallowStart)) {
            this.sounds.play(SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 0.5f);
            this.sounds.play(SoundEvents.WARDEN_EMERGE, 1.0f, 0.55f);
        }
        if (this.once(38, t, this.swallowStart + 0.25) && this.nyxar != null) {
            this.nyxar.cinematicAnim(BossAnims.ROAR);
            this.sounds.play(ModSounds.SHADOW_DRAGON.roar(), 1.0f, 0.95f);
        }
        // Blitze zerreißen die Finsternis: wo er hervorbricht, und dann ringsum
        double[] strikes = {this.riseEnd - 0.7, this.spreadStart + 1.3, this.spreadStart + 3.1, this.arriveStart - 0.7, this.swallowStart + 0.05};
        for (int n = 0; n < strikes.length; n++) {
            if (this.once(50 + n, t, strikes[n])) {
                this.bolt(n, this.baseAngle + new double[] {0.35, -0.75, 0.95, -0.3, 0.55}[n], 44.0 + 9.0 * (n % 3));
            }
        }
        // die Lichter kehren in den Kreis zurück, das Tor öffnet sich
        for (int i = 0; i < 6; i++) {
            if (this.once(41 + i, t, this.returnArrival(i))) {
                this.sounds.play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 0.75f + i * 0.09f);
            }
        }
        if (this.once(47, t, this.gateStart)) {
            this.sounds.play(SoundEvents.END_PORTAL_SPAWN, 0.55f, 0.8f);
            this.sounds.play(SoundEvents.BEACON_POWER_SELECT, 0.9f, 0.7f);
        }
        if (this.once(48, t, this.flyover - 0.5)) {
            DragonBossEntity fire = this.dragons[FIRE];
            if (fire != null) {
                fire.cinematicAnim(BossAnims.ROAR);
            }
            this.sounds.play(ModSounds.dragon(DragonType.FIRE).roar(), 0.8f, 1.0f);
        }
        if (this.once(49, t, this.lineStart[9] + 0.3)) {
            for (SoldierEntity soldier : this.soldiers) {
                soldier.handleEntityEvent(SoldierEntity.EVENT_CHEER);
            }
        }
    }

    private void montageSound(DragonType type) {
        switch (type) {
            case FIRE -> this.sounds.play(SoundEvents.FIRECHARGE_USE, 0.7f, 0.6f);
            case ICE -> this.sounds.play(SoundEvents.GLASS_BREAK, 0.6f, 0.55f);
            case LIGHTNING -> this.sounds.play(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.5f, 0.8f);
            case NATURE -> this.sounds.play(SoundEvents.AZALEA_LEAVES_BREAK, 1.0f, 0.6f);
            case EARTH -> this.sounds.play(SoundEvents.ROOTED_DIRT_BREAK, 1.0f, 0.5f);
            default -> this.sounds.play(SoundEvents.GENERIC_SPLASH, 0.8f, 0.6f);
        }
    }

    // =====================================================================================
    // Der Schattendrache in der Säule
    // =====================================================================================

    private Vec3 nyxarPosition(double t) {
        double top = this.hover + 8.0;
        double y;
        if (t >= this.warnStart) {
            // die Vision: Er schießt aus dem zerbrochenen Siegel empor, dem Betrachter entgegen
            double k = easeOut((t - this.swallowStart) / 1.2);
            return this.center.subtract(this.forward.scale(6.0 * k)).with(net.minecraft.core.Direction.Axis.Y,
                    Mth.lerp(k, this.center.y - 24.0, this.center.y + 9.0));
        }
        if (t < this.sinkStart) {
            double k = ease((t - this.riseStart - 0.6) / Math.max(1.0, this.riseEnd - 0.5 - this.riseStart - 0.6));
            y = Mth.lerp(k, this.center.y - 24.0, top) + Math.sin(t * 0.9) * 0.8 * k;
        } else {
            double k = Mth.clamp((t - this.sinkStart) / Math.max(0.5, this.seal - this.sinkStart), 0.0, 1.0);
            y = Mth.lerp(k * k, top, this.center.y - 28.0);
        }
        double wobble = t >= this.sinkStart ? Math.sin(t * 7.0) * 0.6 : 0.0;
        return this.center.add(this.right.scale(wobble)).with(net.minecraft.core.Direction.Axis.Y, y);
    }

    private void updateNyxar(double t) {
        boolean visible = t >= this.riseStart && t < this.seal + 0.05 || t >= this.swallowStart && t < this.hopeStart;
        if (!visible) {
            if (this.nyxar != null) {
                this.level.removeEntity(this.nyxar.getId(), Entity.RemovalReason.DISCARDED);
                this.nyxar = null;
            }
            return;
        }
        Vec3 pos = this.nyxarPosition(t);
        if (this.nyxar == null) {
            this.nyxar = this.spawnBoss(ModEntities.NYXAR.get(), 10, pos, DragonBossEntity.MoveMode.AIR, 1);
        }
        if (this.nyxar != null) {
            // In der Vision stürzt er dem Betrachter entgegen. Aus der Säule steigt er dagegen halb abgewandt und wendet sich langsam um:
            // Kopf, Hals und Schwingen zeichnen sich dann einzeln ab (von vorn gesehen war er nur ein steifes Kreuz vor der Säule).
            double turn = t >= this.warnStart ? 0.0
                    : Mth.lerp(smooth((t - this.riseStart) / Math.max(3.0, this.arriveStart - this.riseStart)), 62.0, 34.0) + Math.sin(t * 0.7) * 6.0;
            this.move(this.nyxar, pos, (float) (Math.toDegrees(Math.atan2(this.forward.x, -this.forward.z)) + turn), 0.0f);
        }
    }

    // =====================================================================================
    // Die sechs Drachen
    // =====================================================================================

    private double arrivalStart(int i) {
        return this.arriveStart + 0.45 * i;
    }

    private double arrivalEnd(int i) {
        return this.arriveEnd - 0.25 * (5 - i);
    }

    private double scatterStart(int i) {
        return this.scatter + 0.3 * i;
    }

    /** Wann Terragon im Schnitt „tief im Fels“ versinkt. */
    private double earthDive() {
        return this.cuts[1 + 4] + 0.15;
    }

    private Vec3 hoverPosition(int i, double t) {
        double low = i == WATER ? -4.0 : 0.0;
        return this.center.add(this.dir(i).scale(RADIUS)).with(net.minecraft.core.Direction.Axis.Y,
                this.hover + low + Math.sin(t * 0.8 + i * 1.1) * 0.7);
    }

    /** Zum Schluss rauscht Pyrrhon von hinten über die Kamera und das Heer hinweg zum Horizont. */
    private Vec3 flyoverPosition(double t) {
        double u = t - this.flyover;
        return this.soldierCenter.add(this.forward.scale(-12.0 + 27.0 * u)).add(this.right.scale(5.0 - 3.0 * u))
                .with(net.minecraft.core.Direction.Axis.Y, Math.max(this.soldierCenter.y + 24.0, this.hover - 4.0) + u * u * 0.9);
    }

    private @Nullable Vec3 dragonPosition(int i, double t) {
        if (t >= this.finalStart) {
            if (this.lastScene != null) {
                return switch (this.lastScene.kind()) {
                    case RIDE -> this.ridePosition(i, t);
                    case CHARGE -> this.chargePosition(i, t);
                    case MORNING -> this.paradePosition(i, t);
                    default -> null;
                };
            }
            return i == FIRE && t >= this.flyover - 2.2 && t < this.flyover + 4.2 ? this.flyoverPosition(t) : null;
        }
        if (i == EARTH) {
            return this.earthPosition(t);
        }
        double a0 = this.arrivalStart(i);
        if (t < a0) {
            return null;
        }
        Vec3 hoverAt = this.hoverPosition(i, t);
        double a1 = this.arrivalEnd(i);
        if (t < a1) {
            double u = easeOut((t - a0) / (a1 - a0));
            Vec3 d = this.dir(i);
            Vec3 swing = rotate(d, Math.toRadians(38.0));
            // aus großer Höhe herab (nicht von weit her: dort wäre die Welt nicht geladen)
            Vec3 start = this.center.add(d.scale(48.0)).with(net.minecraft.core.Direction.Axis.Y, this.hover + 58.0);
            Vec3 mid = this.center.add(swing.scale(44.0)).with(net.minecraft.core.Direction.Axis.Y, this.hover + 16.0);
            return bezier(start, mid, hoverAt, u);
        }
        double s0 = this.scatterStart(i);
        if (t < s0) {
            return hoverAt;
        }
        double u = t - s0;
        double radius = Math.min(50.0, RADIUS + 8.0 * u + 0.8 * u * u);
        double angle = this.ringAngle(i) + 0.17 * u;
        double rise = Math.min(30.0, 3.4 * u) + (i == WATER ? -10.0 * Math.min(1.0, u / 4.0) : 0.0);
        return new Vec3(this.center.x + Math.cos(angle) * radius, this.hover + rise + Math.sin(t * 0.8 + i) * 0.7,
                this.center.z + Math.sin(angle) * radius);
    }

    /** Terragon fliegt nicht: Er bricht aus dem Boden, steht im Sechseck und versinkt später wieder im Fels. */
    private @Nullable Vec3 earthPosition(double t) {
        double emerge = this.arrivalStart(EARTH) + 1.0;
        if (t < emerge - 0.2) {
            return null;
        }
        Vec3 spot = this.groundSpot[EARTH];
        double up = easeOut((t - emerge) / 2.4);
        double down = smooth((t - this.earthDive()) / 1.7);
        if (down >= 1.0) {
            return null;
        }
        return spot.add(0.0, -15.0 * (1.0 - up) - 16.0 * down, 0.0);
    }

    private void updateDragon(int i, double t) {
        Vec3 pos = this.dragonPosition(i, t);
        boolean gone = pos == null || t >= this.warnStart && t < this.finalStart;
        if (gone) {
            if (this.dragons[i] != null) {
                this.level.removeEntity(this.dragons[i].getId(), Entity.RemovalReason.DISCARDED);
                this.dragons[i] = null;
            }
            return;
        }
        DragonType type = RING[i];
        DragonBossEntity dragon = this.dragons[i];
        if (dragon == null) {
            EntityType<? extends DragonBossEntity> entityType = ModEntities.bossType(type);
            DragonBossEntity.MoveMode mode = i == EARTH ? DragonBossEntity.MoveMode.GROUND
                    : i == WATER ? DragonBossEntity.MoveMode.WATER : DragonBossEntity.MoveMode.AIR;
            dragon = entityType == null ? null : this.spawnBoss(entityType, i, pos, mode, 1);
            this.dragons[i] = dragon;
            if (dragon == null) {
                return;
            }
        }
        if (t < this.warnStart && this.once(32 + i, t, this.scatterStart(i))) {
            // aus Hütern werden Bestien: wild und wütend
            dragon.cinematic(i == EARTH ? DragonBossEntity.MoveMode.GROUND : i == WATER ? DragonBossEntity.MoveMode.WATER
                    : DragonBossEntity.MoveMode.AIR, 3);
            dragon.setHealth(dragon.getMaxHealth() * 0.2f);
        }
        float yaw;
        float pitch = 0.0f;
        boolean hovering = t >= this.arrivalEnd(i) && t < this.scatterStart(i);
        if (i == EARTH) {
            Vec3 look = t < this.scatterStart(i) ? this.center.subtract(pos) : this.dir(i);
            yaw = yawOf(look);
        } else if (hovering) {
            yaw = yawOf(this.center.subtract(pos));
        } else {
            Vec3 ahead = this.dragonPosition(i, t + 0.25);
            Vec3 velocity = ahead == null ? this.dir(i) : ahead.subtract(pos);
            yaw = yawOf(velocity);
            double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
            pitch = (float) Mth.clamp(-Math.toDegrees(Math.atan2(velocity.y, Math.max(horizontal, 1.0e-3))), -25.0, 25.0);
            // weich in die Blickrichtung zur Mitte übergehen, kurz bevor der Drache seinen Platz erreicht
            double settle = smooth((t - (this.arrivalEnd(i) - 1.2)) / 1.2);
            if (t < this.arrivalEnd(i) && settle > 0.0) {
                yaw = (float) (yaw + Mth.wrapDegrees(yawOf(this.center.subtract(pos)) - yaw) * settle);
            }
        }
        this.move(dragon, pos, yaw, pitch);
    }

    private <T extends DragonBossEntity> @Nullable T spawnBoss(EntityType<T> type, int index, Vec3 pos, DragonBossEntity.MoveMode mode,
            int phase) {
        T boss = type.create(this.level, EntitySpawnReason.LOAD);
        if (boss == null) {
            return null;
        }
        // Nummern für den Boss und seine Trefferzonen (wie beim Enderdrachen: die Teile folgen dem Körper)
        int id = FIRST_ID - index * 64;
        boss.setId(id);
        net.neoforged.neoforge.entity.PartEntity<?>[] parts = boss.getParts();
        for (int k = 0; parts != null && k < parts.length; k++) {
            parts[k].setId(id - 1 - k);
        }
        boss.setSilent(true);
        boss.setNoAi(true);
        boss.snapTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
        boss.cinematic(mode, phase);
        this.level.addEntity(boss);
        return boss;
    }

    private void move(DragonBossEntity boss, Vec3 pos, float yaw, float pitch) {
        Vec3 velocity = pos.subtract(boss.position());
        boss.moveOrInterpolateTo(pos, yaw, pitch);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        boss.setDeltaMovement(velocity.length() > 8.0 ? Vec3.ZERO : velocity); // nur für die Animation
    }

    /** Herz eines Drachen (Ausgang der Strahlen, Ziel der Splitter). */
    @Nullable Vec3 chest(int i, float partial) {
        DragonBossEntity dragon = this.dragons[i];
        if (dragon == null) {
            return null;
        }
        Vec3 pos = dragon.getPosition(partial);
        float yaw = dragon.getYRot();
        Vec3 ahead = new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0.0, Mth.cos(yaw * Mth.DEG_TO_RAD));
        return pos.add(ahead.scale(2.5)).add(0.0, dragon.getBbHeight() * 0.55, 0.0);
    }

    /** Herz des Schattendrachen (Ziel der Strahlen). */
    @Nullable Vec3 focus(float partial) {
        if (this.nyxar == null) {
            return null;
        }
        return this.nyxar.getPosition(partial).add(0.0, this.nyxar.getBbHeight() * 0.5, 0.0);
    }

    // =====================================================================================
    // Soldaten
    // =====================================================================================

    private void updateSoldiers(double t) {
        if (t < this.homeStart - 0.1) {
            return;
        }
        if (this.soldiers.isEmpty() && !this.done[40]) {
            this.done[40] = true;
            this.spawnSoldiers();
        }
    }

    private void spawnSoldiers() {
        Vec3 facing = this.forward.scale(-1.0);     // sie sehen die Kamera an, hinter ihnen stehen die Lichtsäulen am Horizont
        float yaw = yawOf(facing);
        SoldierType[][] rows = {
                {SoldierType.CAPTAIN},
                {SoldierType.KNIGHT, SoldierType.SWORDSMAN, SoldierType.SWORDSMAN, SoldierType.KNIGHT},
                {SoldierType.ARCHER, SoldierType.ARCHER, SoldierType.ARCHER, SoldierType.ARCHER}};
        int id = 0;
        for (int row = 0; row < rows.length; row++) {
            for (int col = 0; col < rows[row].length; col++) {
                double side = (col - (rows[row].length - 1) / 2.0) * 1.8;
                Vec3 spot = this.soldierCenter.add(facing.scale(2.5 - row * 2.0)).add(this.right.scale(side));
                BlockPos column = BlockPos.containing(spot);
                int ground = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
                if (!this.level.getFluidState(new BlockPos(column.getX(), ground - 1, column.getZ())).isEmpty()) {
                    continue; // nicht auf dem Wasser
                }
                SoldierType type = rows[row][col];
                SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(this.level, EntitySpawnReason.LOAD);
                if (soldier == null) {
                    continue;
                }
                soldier.setId(FIRST_SOLDIER_ID - id++);
                soldier.equip();
                soldier.setVariant((row * 3 + col) % type.variants());
                soldier.setNoAi(true);
                soldier.snapTo(spot.x, ground, spot.z, yaw, 0.0f);
                soldier.setYBodyRot(yaw);
                soldier.setYHeadRot(yaw);
                this.level.addEntity(soldier);
                this.soldiers.add(soldier);
            }
        }
        if (!this.soldiers.isEmpty()) {
            double y = 0.0;
            for (SoldierEntity soldier : this.soldiers) {
                y += soldier.getY();
            }
            this.soldierCenter = this.soldierCenter.with(net.minecraft.core.Direction.Axis.Y, y / this.soldiers.size());
        } else {
            this.soldierCenter = this.soldierCenter.with(net.minecraft.core.Direction.Axis.Y,
                    this.ground(this.soldierCenter.x, this.soldierCenter.z, (int) this.home.y));
        }
    }

    /** Ein Blitz am Horizont (nur im Bild: ohne Feuer und Schaden) mit fernem Donner. */
    private void bolt(int n, double angle, double distance) {
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(this.level, EntitySpawnReason.LOAD);
        if (bolt == null) {
            return;
        }
        double x = this.center.x + Math.cos(angle) * distance;
        double z = this.center.z + Math.sin(angle) * distance;
        bolt.setId(FIRST_ID - 3000 - n);
        bolt.setVisualOnly(true);
        bolt.setSilent(true);
        bolt.snapTo(x, this.ground(x, z, (int) this.center.y), z);
        this.level.addEntity(bolt);
        this.bolts.add(bolt);
        this.sounds.play(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.55f, 0.7f + 0.08f * n);
    }

    // =====================================================================================
    // Teilchen
    // =====================================================================================

    private void add(ParticleOptions particle, double x, double y, double z, double dx, double dy, double dz) {
        this.level.addAlwaysVisibleParticle(particle, true, x, y, z, dx, dy, dz);
    }

    private void particles(double t) {
        // Säule und Schwaden der Dunkelheit
        float height = this.columnHeight(t);
        float radius = this.columnRadius(t);
        if (height > 1.0f && t < this.seal) {
            for (int k = 0; k < 16; k++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double r = this.random.nextDouble() * radius * 1.4;
                double y = this.center.y - this.columnSink(t) + this.random.nextDouble() * height;
                this.add(ModParticles.BOSS_SHADOW.get(), this.center.x + Math.cos(a) * r, y, this.center.z + Math.sin(a) * r,
                        -Math.sin(a) * 0.12, 0.08 + this.random.nextDouble() * 0.18, Math.cos(a) * 0.12);
            }
            // dichter, dunkler Rauch steigt in der Säule auf (die großen Rauchschwaden der Signalfeuer)
            for (int k = 0; k < 3; k++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double r = this.random.nextDouble() * radius * 1.1;
                this.add(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, this.center.x + Math.cos(a) * r, this.center.y - 1.0,
                        this.center.z + Math.sin(a) * r, 0.0, 0.16 + this.random.nextDouble() * 0.08, 0.0);
            }
            for (int k = 0; k < 2; k++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double r = radius * (1.0 + this.random.nextDouble() * 2.0);
                this.add(ParticleTypes.SQUID_INK, this.center.x + Math.cos(a) * r, this.center.y + 0.3, this.center.z + Math.sin(a) * r,
                        0.0, 0.08, 0.0);
            }
        }
        if (t >= this.spreadStart && t < this.seal && ((int) (t * 20.0)) % 2 == 0) {
            double reach = Math.min(70.0, 8.0 + 9.0 * (t - this.spreadStart));
            for (int k = 0; k < 44; k++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double r = reach * (0.82 + this.random.nextDouble() * 0.18);
                double x = this.center.x + Math.cos(a) * r;
                double z = this.center.z + Math.sin(a) * r;
                this.add(ModParticles.BOSS_SHADOW.get(), x, this.ground(x, z, (int) this.center.y) + 0.4, z, Math.cos(a) * 0.05,
                        0.03 + this.random.nextDouble() * 0.05, Math.sin(a) * 0.05);
            }
        }
        // Funken entlang der Strahlen
        double beams = this.beams(t);
        Vec3 focus = this.focus(1.0f);
        if (beams > 0.2 && focus != null) {
            for (int i = 0; i < 6; i++) {
                Vec3 chest = this.chest(i, 1.0f);
                if (chest == null) {
                    continue;
                }
                double k = this.random.nextDouble();
                Vec3 p = chest.lerp(focus, k);
                this.add(ParticleTypes.END_ROD, p.x, p.y, p.z, (this.random.nextDouble() - 0.5) * 0.05, 0.02,
                        (this.random.nextDouble() - 0.5) * 0.05);
            }
        }
        // Spuren der Drachen in ihrem Element (beim Anflug und in den schnellen Schnitten)
        for (int i = 0; i < 6; i++) {
            DragonBossEntity dragon = this.dragons[i];
            if (dragon == null) {
                continue;
            }
            boolean arriving = t < this.arrivalEnd(i) + 0.5;
            boolean starring = this.montageIndex(t) >= 0 && MONTAGE[this.montageIndex(t)] == RING[i];
            if (!arriving && !starring && t < this.finalStart) {
                continue;
            }
            // die Spur zieht hinter dem Drachen her (nicht vor seinem Kopf – sonst verdeckte sie ihn in der Nahaufnahme)
            Vec3 ahead = this.dragonPosition(i, t + 0.25);
            Vec3 back = ahead == null ? Vec3.ZERO : dragon.position().subtract(ahead);
            Vec3 behind = back.lengthSqr() < 1.0e-4 ? Vec3.ZERO : back.normalize();
            int count = starring ? 3 : 2;
            for (int k = 0; k < count; k++) {
                double off = 6.0 + this.random.nextDouble() * 10.0;
                double x = dragon.getX() + behind.x * off + (this.random.nextDouble() - 0.5) * 4.0;
                double y = dragon.getY() + this.random.nextDouble() * dragon.getBbHeight() * 0.7 + behind.y * off;
                double z = dragon.getZ() + behind.z * off + (this.random.nextDouble() - 0.5) * 4.0;
                if (this.eye.distanceToSqr(x, y, z) < 20.0 * 20.0) {
                    continue;       // dicht vor der Kamera würden Funken zu Klötzen
                }
                this.add(trail(RING[i]), x, y, z, (this.random.nextDouble() - 0.5) * 0.06, this.random.nextDouble() * 0.04,
                        (this.random.nextDouble() - 0.5) * 0.06);
            }
        }
        // Terragon: Staub und Brocken beim Auftauchen und Versinken
        Vec3 spot = this.groundSpot[EARTH];
        double emerge = this.arrivalStart(EARTH) + 1.0;
        boolean digging = (t > emerge - 0.2 && t < emerge + 2.6) || (t > this.earthDive() - 0.1 && t < this.earthDive() + 1.9);
        if (digging) {
            for (int k = 0; k < 10; k++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double r = 2.0 + this.random.nextDouble() * 7.0;
                double x = spot.x + Math.cos(a) * r;
                double z = spot.z + Math.sin(a) * r;
                this.add(ModParticles.BOSS_DUST.get(), x, spot.y + 0.3, z, Math.cos(a) * 0.12, 0.12 + this.random.nextDouble() * 0.15,
                        Math.sin(a) * 0.12);
                this.add(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), x, spot.y + 0.5, z,
                        Math.cos(a) * 0.2, 0.35 + this.random.nextDouble() * 0.3, Math.sin(a) * 0.2);
            }
        }
        // die Splitter ziehen eine Lichtspur
        for (int i = 0; i < 6; i++) {
            double k = this.shard(i, t);
            Vec3 p = k >= 0.0 ? this.shardPosition(i, k, 1.0f) : null;
            if (p != null) {
                this.add(ParticleTypes.END_ROD, p.x, p.y, p.z, 0.0, 0.0, 0.0);
            }
        }
        // die Dunkelheit sickert in ihre Herzen: Schatten quellen aus der Brust jedes Drachen, immer dichter
        double corrupt = this.corruption(t);
        if (corrupt > 0.05 && t < this.warnStart) {
            for (int i = 0; i < 6; i++) {
                Vec3 chest = this.chest(i, 1.0f);
                if (chest == null) {
                    continue;
                }
                int count = 1 + (int) (corrupt * 3.0);
                for (int k = 0; k < count; k++) {
                    double a = this.random.nextDouble() * Mth.TWO_PI;
                    double r = 0.5 + this.random.nextDouble() * (1.5 + 2.5 * corrupt);
                    this.add(ModParticles.BOSS_SHADOW.get(), chest.x + Math.cos(a) * r, chest.y + (this.random.nextDouble() - 0.5) * 3.0,
                            chest.z + Math.sin(a) * r, Math.cos(a) * 0.04, 0.05 + this.random.nextDouble() * 0.08, Math.sin(a) * 0.04);
                }
            }
        }
        // die Vision: eine Fontäne aus Schatten und Brocken, wo Nyxar das Siegel sprengt
        if (t >= this.swallowStart && t < this.hopeStart) {
            for (int k = 0; k < 40; k++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double out = 0.25 + this.random.nextDouble() * 0.9;
                this.add(k % 5 == 0 ? new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()) : ModParticles.BOSS_SHADOW.get(),
                        this.center.x + Math.cos(a) * 3.0, this.center.y + 1.0 + this.random.nextDouble() * 4.0, this.center.z + Math.sin(a) * 3.0,
                        Math.cos(a) * out, 0.3 + this.random.nextDouble() * 0.5, Math.sin(a) * out);
            }
        }
        // der Weg: Die sechs Lichter ziehen auf ihrem Heimweg eine Spur; aus dem offenen Tor steigen Funken
        for (int i = 0; i < 6; i++) {
            double k = this.homecoming(i, t);
            if (k >= 0.0) {
                Vec3 p = this.homecomingPosition(i, k);
                this.add(ParticleTypes.END_ROD, p.x, p.y, p.z, 0.0, 0.0, 0.0);
            }
        }
        if (this.gate(t) > 0.1) {
            for (int k = 0; k < 6; k++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double r = this.random.nextDouble() * 4.0;
                this.add(k % 2 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.END_ROD, this.center.x + Math.cos(a) * r, this.center.y + 0.5,
                        this.center.z + Math.sin(a) * r, 0.0, 0.15 + this.random.nextDouble() * 0.25, 0.0);
            }
        }
        // Warnung: Schatten sickern aus dem Boden, wo die Druckwellen vorbeiziehen
        for (int k = 0; k < HEARTBEATS; k++) {
            double age = this.heartbeatAge(k, t);
            if (age < 0.0 || age > 2.2) {
                continue;
            }
            double reach = age * 30.0;
            for (int n = 0; n < 14; n++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double x = this.center.x + Math.cos(a) * reach;
                double z = this.center.z + Math.sin(a) * reach;
                this.add(ModParticles.BOSS_SHADOW.get(), x, this.ground(x, z, (int) this.center.y) + 0.3, z, 0.0, 0.06, 0.0);
            }
        }
    }

    /** Lichtblitz beim Schmieden des Siegels: Funken nach allen Seiten, die Schwaden reißen auseinander. */
    private void burst() {
        this.add(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4FF), this.center.x, this.center.y + 3.0,
                this.center.z, 0.0, 0.0, 0.0);
        for (int k = 0; k < 90; k++) {
            double a = this.random.nextDouble() * Mth.TWO_PI;
            double up = this.random.nextDouble() * 0.6;
            this.add(ParticleTypes.END_ROD, this.center.x, this.center.y + 2.0, this.center.z, Math.cos(a) * 0.9, up, Math.sin(a) * 0.9);
        }
    }

    private static ParticleOptions trail(DragonType type) {
        return switch (type) {
            case FIRE -> ModParticles.BOSS_FLAME.get();
            case ICE -> ModParticles.BOSS_FROST.get();
            case LIGHTNING -> ModParticles.BOSS_SPARK.get();
            case NATURE -> ModParticles.BOSS_SPORE.get();
            case EARTH -> ModParticles.BOSS_DUST.get();
            default -> ModParticles.BOSS_WATER.get();
        };
    }

    // =====================================================================================
    // Werte für die Lichteffekte (IntroVisionRenderer) und den Bildschirm
    // =====================================================================================

    float columnHeight(double t) {
        if (t >= this.swallowStart && t < this.hopeStart) {
            return (float) (8.0 + 60.0 * easeOut((t - this.swallowStart) / 1.2));
        }
        if (t < this.riseStart || t >= this.seal + 0.4) {
            return 0.0f;
        }
        return (float) (6.0 + 64.0 * easeOut((t - this.riseStart) / Math.max(1.0, this.riseEnd - this.riseStart)));
    }

    float columnRadius(double t) {
        if (t >= this.warnStart) {
            return (float) (2.0 + 7.0 * easeOut((t - this.swallowStart) / 1.4));
        }
        double grow = smooth((t - this.riseStart) / 3.0);
        double shrink = 1.0 - smooth((t - this.sinkStart) / Math.max(0.5, this.seal - this.sinkStart)) * 0.85;
        return (float) (4.2 * grow * shrink);
    }

    /** Wie tief die Säule schon unter die Erde gedrückt ist. */
    float columnSink(double t) {
        if (t >= this.warnStart) {
            return 0.0f;
        }
        double k =Mth.clamp((t - this.sinkStart) / Math.max(0.5, this.seal - this.sinkStart), 0.0, 1.0);
        return (float) (k * k * 72.0);
    }

    double beams(double t) {
        if (t < this.beamStart || t > this.seal + 0.2) {
            return 0.0;
        }
        return smooth((t - this.beamStart) / 1.4);
    }

    double sphere(double t) {
        if (t < this.beamStart + 0.6 || t > this.seal) {
            return 0.0;
        }
        return Mth.clamp((t - this.beamStart - 0.6) / Math.max(0.5, this.seal - this.beamStart - 0.6), 0.0, 1.0);
    }

    double flash(double t) {
        if (t < this.seal) {
            return 0.0;
        }
        return Math.max(0.0, 1.0 - (t - this.seal) / 1.3);
    }

    /** Halbmesser der Druckwelle beim Schmieden (−1: keine). */
    double shockwave(double t) {
        double age = t - this.seal;
        return age < 0.0 || age > 3.5 ? -1.0 : age * 36.0;
    }

    /** Helligkeit des Siegels am Boden: beim Schmieden; später flackernd, während es zerfällt; und noch einmal, wenn die Splitter zurückkehren. */
    double glyph(double t) {
        if (t < this.seal - 0.1) {
            return 0.0;
        }
        if (t < this.warnStart) {
            return smooth((t - this.seal + 0.1) / 0.6) * (1.0 - smooth((t - this.shardEnd - 0.8) / 1.6));
        }
        if (t < this.hopeStart) {
            double flicker = 0.62 + 0.26 * Math.sin(t * 11.0) * Math.sin(t * 6.3 + 1.0) - 0.3 * this.pulse(t);
            return Mth.clamp(flicker, 0.12, 1.0) * (1.0 - smooth((t - this.swallowStart) / 0.6));
        }
        if (t < this.homeStart) {
            double lit = 0.0;
            for (int i = 0; i < 6; i++) {
                lit += smooth((t - this.returnArrival(i)) / 0.4) / 6.0;
            }
            return smooth((t - this.returnStart) / 0.8) * (0.25 + 0.75 * lit);
        }
        return 0.0;
    }

    /** Wie zerbrochen das Siegel ist (0: heil und golden, 1: voller Risse und violett). */
    double cracks(double t) {
        return t < this.warnStart || t >= this.hopeStart ? 0.0 : 0.25 + 0.75 * smooth((t - this.warnStart) / Math.max(1.0, this.swallowStart - this.warnStart));
    }

    /** Wie weit die Dunkelheit schon in die Herzen der Drachen gesickert ist (0..1). */
    double corruption(double t) {
        return smooth((t - this.corruptStart) / Math.max(1.0, this.scatter - this.corruptStart));
    }

    // Die Lichter kehren von den Nestern in den Kreis zurück (das, was der Spieler tun soll)

    private double returnLaunch(int i) {
        return this.returnStart + 0.16 * i;
    }

    private double returnArrival(int i) {
        return this.returnLaunch(i) + 2.0;
    }

    /** Fortschritt des Lichts zu Platz i im Kreis (0..1; −1: nicht unterwegs). */
    double homecoming(int i, double t) {
        double k = (t - this.returnLaunch(i)) / (this.returnArrival(i) - this.returnLaunch(i));
        return k < 0.0 || k >= 1.0 ? -1.0 : k;
    }

    Vec3 homecomingPosition(int i, double k) {
        int pillar = 0;
        for (int j = 0; j < 6; j++) {
            if (MONTAGE[j] == RING[i]) {
                pillar = j;
            }
        }
        Vec3 from = this.pillar(pillar).with(net.minecraft.core.Direction.Axis.Y, this.hover + 10.0);
        Vec3 to = this.center.add(this.dir(i).scale(15.3)).add(0.0, 0.6, 0.0);
        double e = ease(k);
        return from.lerp(to, e).add(0.0, Math.sin(e * Math.PI) * 14.0, 0.0);
    }

    /** Wie weit das Tor in der Mitte des Kreises offen steht (0..1). */
    double gate(double t) {
        return t < this.gateStart || t >= this.homeStart ? 0.0 : easeOut((t - this.gateStart) / 1.6);
    }

    private double shardLaunch(int i) {
        return this.shardStart + 0.25 * i;
    }

    private double shardArrival(int i) {
        return this.shardLaunch(i) + 1.9;
    }

    /** Leuchten des Splitters im Herzen von Drache i (0..1), nachdem er angekommen ist – bis die Drachen wild werden. */
    double heart(int i, double t) {
        double arrived = t - this.shardArrival(i);
        if (arrived < 0.0 || this.dragons[i] == null) {
            return 0.0;
        }
        double flare = Math.exp(-arrived * 2.5) * 0.8;
        double fade = 1.0 - smooth((t - this.scatterStart(i) - 0.5) / 1.5);
        return Mth.clamp((0.55 + 0.25 * Math.sin(t * 5.0 + i) + flare) * fade, 0.0, 1.2);
    }

    /** Fortschritt des Splitters zu Drache i (0..1; −1: nicht unterwegs). */
    double shard(int i, double t) {
        double k = (t - this.shardLaunch(i)) / (this.shardArrival(i) - this.shardLaunch(i));
        return k < 0.0 || k >= 1.0 ? -1.0 : k;
    }

    @Nullable Vec3 shardPosition(int i, double k, float partial) {
        Vec3 chest = this.chest(i, partial);
        if (chest == null) {
            return null;
        }
        Vec3 from = this.center.add(0.0, 0.8, 0.0);
        double e = ease(k);
        Vec3 p = from.lerp(chest, e);
        return p.add(0.0, Math.sin(e * Math.PI) * 9.0, 0.0);
    }

    double pillars(double t) {
        if (t < this.hopeStart || this.kind(t) == Kind.RIDE || this.kind(t) == Kind.CHARGE) {
            return 0.0;     // der Flug durch die Nacht gehört dem Mond
        }
        return smooth((t - this.hopeStart) / 2.4) * (1.0 - smooth((t - (this.length - 1.6)) / 1.5));
    }

    /** Fuß der Lichtsäule über dem fernen Nest j (fächerförmig am Horizont vor den Soldaten). */
    Vec3 pillar(int j) {
        double angle = Math.toRadians(-52.0 + j * 20.8);
        Vec3 d = rotate(this.forward, angle);
        double distance = 74.0 + (j % 2) * 9.0;
        Vec3 at = this.soldierCenter.add(d.scale(distance));
        return new Vec3(at.x, this.home.y - 12.0, at.z);
    }

    /** Es pocht unter dem Siegel, immer schneller, bis es bricht. */
    private double heartbeat(int k) {
        double span = Math.max(2.0, this.swallowStart - this.warnStart - 0.5);
        double[] at = {0.0, 0.36, 0.64, 0.86};
        return this.warnStart + 0.35 + at[k % at.length] * span;
    }

    /** Sekunden seit dem k-ten Herzschlag unter der Erde (−1: noch nicht). */
    double heartbeatAge(int k, double t) {
        double age = t - this.heartbeat(k);
        return age < 0.0 ? -1.0 : age;
    }

    /** Wie dunkel das Bild ist (0..1). */
    double darkness(double t) {
        if (t >= this.warnStart) {
            // das zerfallende Siegel liegt im Zwielicht; einen Augenblick lang steht Nyxar im violetten Licht, dann verschlingt es alles
            return t >= this.hopeStart ? 0.0 : 0.25 + 0.75 * smooth((t - this.swallowStart - 1.35) / 0.8);
        }
        double up =smooth((t - this.riseStart) / Math.max(1.0, this.riseEnd - this.riseStart)) * 0.36
                + smooth((t - this.spreadStart) / Math.max(1.0, this.arriveStart - this.spreadStart)) * 0.22;
        double gone = smooth((t - this.seal) / 0.7);
        return up * (1.0 - gone);
    }

    /** Wie stark hinter Nyxar das violette Licht glüht, vor dem er sich dunkel abhebt (0..1). */
    double menace(double t) {
        if (t >= this.warnStart) {
            return t >= this.hopeStart ? 0.0 : easeOut((t - this.swallowStart) / 0.3);
        }
        return smooth((t - this.riseEnd + 1.6) / 1.8) * (1.0 - smooth((t - this.sinkStart) / 1.2));
    }

    /** Wo Nyxar gerade ist (fließend zwischen den Ticks; {@code null}: nicht zu sehen). */
    @Nullable Vec3 nyxarAt(float partial) {
        return this.nyxar == null ? null : this.nyxar.getPosition(partial);
    }

    /** Weißer Blitz über das ganze Bild (0..1). */
    double screenFlash(double t) {
        // in den Schlussbildern schlägt das Licht noch einmal ein, genau auf den Schlag
        double flash = flashAt(t - this.seal);
        for (double at : this.flashes) {
            flash = Math.max(flash, flashAt(t - at));
        }
        return flash;
    }

    private static double flashAt(double age) {
        return age < 0.0 ? 0.0 : age < 0.08 ? age / 0.08 : Math.max(0.0, 1.0 - (age - 0.08) / 1.1);
    }

    // Der Himmel erzählt mit (Farben von Himmel, Dunst, Wolken und Glut am Horizont, Sonnenstand, Sterne, Farbe und Stärke des Lichts)
    private static final StageSky.Look DAWN = new StageSky.Look(0x7FA3DA, 0xF0BE94, 0xD8FFD4B4, 0xC8FF9A4A, 273.0f, 0.03f, 0xFFDDB6, 0.82f);
    private static final StageSky.Look GLOOM = new StageSky.Look(0x1C1036, 0x4A2B72, 0xC03A2658, 0x00000000, 182.0f, 0.10f, 0xA48FE0, 0.60f);
    private static final StageSky.Look CLEAR = new StageSky.Look(0x78A7FF, 0xC0D8FF, 0xDCFFFFFF, 0x00FFC070, 325.0f, 0.0f, 0xFFFFFF, 1.0f);
    private static final StageSky.Look DUSK = new StageSky.Look(0x5B4B8C, 0xB97860, 0xD0B2808A, 0xD8FF6630, 84.0f, 0.06f, 0xEAB59C, 0.74f);
    private static final StageSky.Look NIGHT = new StageSky.Look(0x100822, 0x2C174C, 0xB0281A40, 0x00000000, 180.0f, 0.35f, 0x9480D8, 0.52f);
    private static final StageSky.Look BURST = new StageSky.Look(0x32135E, 0x8440D6, 0xA04A2580, 0x00000000, 180.0f, 0.0f, 0xCDAEFF, 0.90f);
    private static final StageSky.Look SUNRISE = new StageSky.Look(0x6E98E4, 0xFBC58C, 0xE0FFDCB8, 0xE0FF9A40, 276.0f, 0.0f, 0xFFDFB2, 0.92f);
    private static final StageSky.Look MORNING = new StageSky.Look(0x7FAEFF, 0xDCDCD6, 0xE6FFF4E2, 0x50FFC080, 296.0f, 0.0f, 0xFFF2DA, 1.0f);
    // in den Schlussbildern: eine klare Mondnacht (der Mond steht tief über dem Horizont) und die Nacht der Wacht, warm vom Gold des Siegels
    private static final StageSky.Look MOONLIT = new StageSky.Look(0x101C44, 0x2E4A80, 0xB8506A9C, 0x00000000, 118.0f, 0.95f, 0xA9C2FF, 0.70f);
    // … und das erste Licht: oben noch Nacht mit Sternen, am Horizont schon Glut
    private static final StageSky.Look FIRST_LIGHT = new StageSky.Look(0x22356C, 0xC98E6A, 0xC48A6E88, 0xC0FF9050, 271.0f, 0.45f, 0xE8C8B8, 0.78f);
    private static final StageSky.Look VIGIL = new StageSky.Look(0x141A3E, 0x5C4668, 0xB06A5270, 0x50FFB060, 128.0f, 0.75f, 0xEBD2A6, 0.76f);

    /** Himmel und Licht zu dieser Zeit: Morgenrot, Finsternis, klarer Tag nach dem Siegel, ein böser Abend, Nacht und wieder ein Morgen. */
    StageSky.Look mood(double t) {
        IntroScript.Scene scene = this.scene(t);
        if (scene != null) {
            switch (scene.kind()) {
                case RIDE -> {
                    return MOONLIT;
                }
                case WATCH -> {
                    return VIGIL;
                }
                case CHARGE -> {
                    return FIRST_LIGHT;
                }
                case DAWN -> {
                    return SUNRISE;
                }
                case MORNING -> {
                    return SUNRISE.toward(MORNING, smooth((this.bar(t) - scene.from() - 0.6) / 2.6));
                }
                default -> t = this.story(t);
            }
        }
        if (t >= this.hopeStart - 0.1) {
            return SUNRISE.toward(MORNING, smooth((t - this.homeStart + 1.0) / 6.0));
        }
        if (t >= this.warnStart) {
            return NIGHT.toward(BURST, smooth((t - this.swallowStart) / 0.25));
        }
        StageSky.Look look = DAWN.toward(GLOOM, smooth((t - this.riseStart) / 3.4)).toward(CLEAR, smooth((t - this.seal + 0.05) / 0.5));
        return look.toward(DUSK, smooth((t - this.corruptStart) / Math.max(2.0, this.scatter - this.corruptStart)));
    }

    /** Warmes Morgenlicht über dem Land, solange noch Frieden ist (0..1) – und noch einmal zum Schluss über dem eigenen Reich. */
    double dawn(double t) {
        Kind kind = this.kind(t);
        if (kind != null && kind != Kind.DAWN && kind != Kind.MORNING) {
            return 0.0;
        }
        double first = smooth(t / 2.0) * (1.0 - smooth((t - this.riseStart + 0.2) / 1.2));
        double last = smooth((t - this.homeStart) / 1.5) * 0.7;
        return Math.max(first, last);
    }

    /** Kurzes Abblenden bei harten Schnitten, Schwärze nach der Vision (0..1). */
    double dip(double t) {
        Kind kind = this.kind(t);
        if (kind != null) {
            // die Schlussbilder wechseln hart auf den Schlag; nur nach Nyxars Ausbruch wird es kurz schwarz
            return kind == Kind.BREAK ? smooth((this.story(t) - this.swallowEnd + 0.35) / 0.35) : 0.0;
        }
        double dip = t >= this.swallowEnd - 0.35 && t < this.hopeStart + 0.7
                ? Math.min(smooth((t - this.swallowEnd + 0.35) / 0.35), 1.0 - smooth((t - this.hopeStart) / 0.7)) : 0.0;
        for (double cut : this.cuts) {
            double d = Math.abs(t - cut);
            if (d < 0.16) {
                dip = Math.max(dip, 1.0 - d / 0.16);
            }
        }
        return dip;
    }

    /** Violettes Pochen am Bildrand (0..1). */
    double pulse(double t) {
        double p = 0.0;
        for (int k = 0; k < HEARTBEATS; k++) {
            double age = this.heartbeatAge(k, t);
            if (age >= 0.0) {
                p = Math.max(p, Math.exp(-age * 3.5));
            }
        }
        return p;
    }

    private int montageIndex(double t) {
        if (t < this.montageStart || t >= this.montageEnd) {
            return -1;
        }
        int j = (int) ((t - this.montageStart) / ((this.montageEnd - this.montageStart) / 6.0));
        return Mth.clamp(j, 0, 5);
    }

    // =====================================================================================
    // Kamera
    // =====================================================================================

    /** Ein Bild der Kamera: Standort, Blickziel und ob hier hart geschnitten wird. */
    record Shot(Vec3 position, Vec3 target, boolean cut) {}

    private record View(Vec3 position, Vec3 target) {}

    Shot camera(double t) {
        int segment;
        View view;
        IntroScript.Scene scene = this.scene(t);
        if (scene != null) {
            segment = 20 + this.scenes.indexOf(scene);
            view = switch (scene.kind()) {
                case RIDE -> this.rideShot(t);
                case WATCH -> this.watchShot(t);
                case BREAK -> this.crackShot(this.story(t));
                case LIGHT -> this.orbitShot(this.story(t));
                case CHARGE -> new View(this.chargeEye().subtract(this.forward.scale(5.0 * this.progress(t))),
                        this.chargeEye().add(this.forward.scale(60.0)).add(0.0, Mth.lerp(this.progress(t), -3.0, 9.0), 0.0));
                case DAWN -> this.facesShot(t);
                case MORNING -> this.morningShot(t, scene);
            };
        } else if (t < this.arriveStart + 0.6) {
            segment = 0;
            view = blend(this.dawnShot(t), this.darkShot(t), smooth((t - this.riseStart + 0.6) / 3.0));
        } else if (t < this.beamStart) {
            segment = 1;
            view = blend(this.darkShot(t), this.wideShot(t), smooth((t - this.arriveStart - 0.6) / 3.2));
        } else if (t < this.seal + 0.5) {
            segment = 2;
            view = blend(this.wideShot(t), this.orbitShot(t), smooth((t - this.beamStart) / 2.2));
        } else if (t < this.cuts[0]) {
            segment = 2;
            view = blend(this.orbitShot(t), this.glyphShot(t), smooth((t - this.seal - 0.5) / 1.6));
        } else if (t < this.scatter) {
            segment = 3;
            view = this.shardShot(t);
        } else if (t < this.montageStart) {
            segment = 4;
            view = blend(this.shardShot(t), this.chaseShot(FIRE, t, 1.0, 22.0, 6.0), smooth((t - this.scatter) / 1.4));
        } else if (t < this.montageEnd) {
            int j = this.montageIndex(t);
            segment = 5 + j;
            view = this.montageShot(j, t);
        } else if (t < this.hopeStart) {
            segment = 11;
            view = this.crackShot(t);
        } else if (t < this.homeStart) {
            segment = 12;
            view = blend(this.horizonShot(t), this.gateShot(t), smooth((t - this.returnStart + 0.2) / 2.4));
        } else if (t < this.finalStart) {
            segment = 13;
            view = this.homeShot(t);
        } else {
            segment = 14;
            view = this.finalShot(t);
        }
        boolean cut = segment != this.lastSegment && (segment == 3 || segment >= 5 && segment != 14);
        this.lastSegment = segment;
        // nicht im Gelände oder in Baumkronen stecken (vor dem Heer ist ein freier Platz: dort genügt, dass nichts im Weg ist)
        Vec3 pos = view.position();
        double ground = segment == 13 || segment == 14 || scene != null && (scene.kind() == Kind.DAWN || scene.kind() == Kind.MORNING) ? this.above(pos) : this.clearance(pos) + 2.5;
        double needed = Math.max(0.0, ground - pos.y);
        this.cameraLift = cut ? needed : this.cameraLift + (needed - this.cameraLift) * 0.3;
        this.eye = pos.add(0.0, this.cameraLift, 0.0);
        return new Shot(this.eye, view.target(), cut);
    }

    private static View blend(View a, View b, double k) {
        if (k <= 0.0) {
            return a;
        }
        if (k >= 1.0) {
            return b;
        }
        return new View(a.position().lerp(b.position(), k), a.target().lerp(b.target(), k));
    }

    /** Ein ruhiger Morgen: hoch über dem Land, der Blick wandert vom Horizont langsam herab. */
    private View dawnShot(double t) {
        double k = smooth(t / Math.max(3.0, this.riseStart + 1.0));
        double rise = this.hover - this.center.y;
        Vec3 pos = this.center.subtract(this.forward.scale(Mth.lerp(k, 96.0, 78.0))).add(this.right.scale(Mth.lerp(k, -26.0, -10.0)))
                .add(0.0, Mth.lerp(k, rise + 14.0, rise * 0.7 + 4.0), 0.0);
        Vec3 target = this.center.add(this.forward.scale(Mth.lerp(k, 120.0, 0.0))).add(0.0, Mth.lerp(k, rise * 1.1, 5.0), 0.0);
        return new View(pos, target);
    }

    /** Das zerfallende Siegel: tief um den Kreis herum, immer näher – bis Nyxar daraus hervorbricht. */
    private View crackShot(double t) {
        double k = smooth((t - this.warnStart) / Math.max(1.0, this.swallowStart - this.warnStart));
        double angle = Math.atan2(-this.forward.z, -this.forward.x) + Math.toRadians(Mth.lerp(k, 28.0, 0.0));
        // bricht er hervor, weicht der Blick jäh zurück – sonst füllte sein Leib das Bild, und der Kopf wäre nicht zu sehen
        double recoil = smooth((t - this.swallowStart) / 0.7);
        double radius = Mth.lerp(k, 31.0, 25.0) + 21.0 * recoil;
        double shake = t >= this.swallowStart ? 0.45 : 0.25 * this.pulse(t);
        Vec3 pos = new Vec3(this.center.x + Math.cos(angle) * radius, this.center.y + Mth.lerp(k, 20.0, 13.0) + 3.0 * recoil,
                this.center.z + Math.sin(angle) * radius);
        double up = Mth.lerp(recoil, 0.5, 19.0);
        return new View(pos.add(Math.sin(t * 47.0) * shake, Math.sin(t * 61.0) * shake, 0.0), this.center.add(0.0, up, 0.0));
    }

    /** Hoffnung: aus der Höhe zum Horizont, wo über jedem Nest eine Lichtsäule steht. */
    private View horizonShot(double t) {
        double rise = this.hover - this.center.y;
        double drift = (t - this.hopeStart) * 1.2;
        Vec3 pos = this.soldierCenter.subtract(this.forward.scale(26.0 - drift)).with(net.minecraft.core.Direction.Axis.Y, this.hover + 6.0);
        return new View(pos, this.soldierCenter.add(this.forward.scale(90.0)).with(net.minecraft.core.Direction.Axis.Y, this.center.y + rise * 0.9));
    }

    /** Die Lichter sammeln sich im Kreis, das Tor öffnet sich: schräg von oben hinab und darauf zu. */
    private View gateShot(double t) {
        double rise = this.hover - this.center.y;
        double k = smooth((t - this.returnStart) / Math.max(2.0, this.homeStart - this.returnStart));
        Vec3 pos = this.center.subtract(this.forward.scale(Mth.lerp(k, 48.0, 26.0))).add(this.right.scale(Mth.lerp(k, 8.0, 0.0)))
                .add(0.0, Mth.lerp(k, rise + 16.0, 17.0), 0.0);
        return new View(pos, this.center.add(0.0, Mth.lerp(k, 6.0, 3.0), 0.0));
    }

    /** Die Dunkelheit steigt: auf die Säule zu, bis Nyxar das Bild beherrscht. */
    private View darkShot(double t) {
        double k = smooth((t - this.riseStart) / Math.max(3.0, this.arriveStart + 0.6 - this.riseStart));
        double rise = this.hover - this.center.y;
        Vec3 pos = this.center.subtract(this.forward.scale(Mth.lerp(k, 74.0, 33.0))).add(this.right.scale(Mth.lerp(k, -6.0, 9.0)))
                .add(0.0, Mth.lerp(k, 9.0, 13.0), 0.0);
        Vec3 target = this.center.add(0.0, Mth.lerp(smooth((t - this.riseStart) / Math.max(2.5, this.riseEnd - this.riseStart)), 8.0, rise * 0.95), 0.0);
        return new View(pos, target);
    }

    /** Die Drachen kommen: weit und hoch, das ganze Sechseck im Bild. */
    private View wideShot(double t) {
        double rise = this.hover - this.center.y;
        double drift = (t - this.arriveStart) * 0.6;
        Vec3 pos = this.center.subtract(this.forward.scale(84.0 - drift)).add(this.right.scale(26.0)).add(0.0, rise + 22.0, 0.0);
        return new View(pos, this.center.add(0.0, rise - 5.0, 0.0));
    }

    /** Das Siegel wird geschmiedet: langsam um die Mitte herum, der Blick folgt der Lichtkugel nach unten. */
    private View orbitShot(double t) {
        double k = smooth((t - this.beamStart) / Math.max(1.0, this.seal + 0.5 - this.beamStart));
        double angle = Math.atan2(-this.forward.z, -this.forward.x) + Math.toRadians(Mth.lerp(k, 22.0, 62.0));
        double radius = Mth.lerp(k, 72.0, 58.0);
        double rise = this.hover - this.center.y;
        Vec3 pos = new Vec3(this.center.x + Math.cos(angle) * radius, this.center.y + Mth.lerp(k, rise + 14.0, rise * 0.55),
                this.center.z + Math.sin(angle) * radius);
        Vec3 focus = this.focus(1.0f);
        Vec3 target = focus == null ? this.center.add(0.0, 4.0, 0.0)
                : new Vec3(this.center.x, Math.max(this.center.y + 3.0, focus.y), this.center.z);
        return new View(pos, target);
    }

    /** Das Siegel am Boden und die sechs Splitter, die aus ihm in die Herzen der Drachen fliegen: schräg von oben. */
    private View glyphShot(double t) {
        double rise = this.hover - this.center.y;
        double k = smooth((t - this.seal) / Math.max(1.0, this.cuts[0] - this.seal));
        Vec3 pos = this.center.subtract(this.forward.scale(Mth.lerp(k, 46.0, 40.0))).add(this.right.scale(Mth.lerp(k, 18.0, 10.0)))
                .add(0.0, rise + Mth.lerp(k, 24.0, 30.0), 0.0);
        return new View(pos, this.center.add(0.0, rise * Mth.lerp(k, 0.15, 0.4), 0.0));
    }

    /** Pyrrhon aus der Nähe: der Splitter leuchtet in seinem Herzen. */
    private View shardShot(double t) {
        Vec3 chest = this.chest(FIRE, 1.0f);
        if (chest == null) {
            return this.wideShot(t);
        }
        Vec3 inward = this.dir(FIRE).scale(-1.0);
        Vec3 side = new Vec3(-inward.z, 0.0, inward.x);
        double drift = (t - this.cuts[0]) * 0.8;
        Vec3 pos = chest.add(inward.scale(19.0 - drift)).add(side.scale(9.0)).add(0.0, 2.5, 0.0);
        return new View(pos, chest.add(0.0, 1.0, 0.0));
    }

    /** Verfolgung eines Drachen von hinten-seitlich. */
    private View chaseShot(int i, double t, double sideSign, double back, double up) {
        Vec3 pos = this.dragonPosition(i, t);
        Vec3 ahead = this.dragonPosition(i, t + 0.3);
        if (pos == null || ahead == null) {
            return new View(this.center.add(0.0, 30.0, -40.0), this.center);
        }
        Vec3 velocity = ahead.subtract(pos);
        Vec3 fwd = velocity.lengthSqr() < 1.0e-6 ? this.dir(i) : new Vec3(velocity.x, 0.0, velocity.z).normalize();
        Vec3 side = new Vec3(-fwd.z, 0.0, fwd.x);
        Vec3 cam = pos.subtract(fwd.scale(back)).add(side.scale(sideSign * back * 0.45)).add(0.0, up, 0.0);
        return new View(cam, pos.add(fwd.scale(6.0)).add(0.0, 3.0, 0.0));
    }

    /** Die schnellen Schnitte: jeder Drache in seinem Element. */
    private View montageShot(int j, double t) {
        DragonType type = MONTAGE[j];
        int i = indexOf(type);
        if (i == EARTH) {
            // Terragon versinkt im Fels: Blick von schräg unten über den Boden
            Vec3 spot = this.groundSpot[EARTH];
            Vec3 out = this.dir(EARTH);
            Vec3 side = new Vec3(-out.z, 0.0, out.x);
            Vec3 pos = spot.add(out.scale(-17.0)).add(side.scale(9.0)).add(0.0, 3.5, 0.0);
            return new View(pos, spot.add(0.0, 4.0, 0.0));
        }
        double sideSign = j % 2 == 0 ? 1.0 : -1.0;
        double shotStart = this.cuts[1 + j];
        double push = (t - shotStart) * 1.5;
        return this.chaseShot(i, t, sideSign, 20.0 - push, 4.0 + (j % 3));
    }

    /** Das Heer: auf Augenhöhe an seinen Gesichtern entlang, hinter ihm am Horizont die Lichtsäulen; dann salutiert es. */
    private View homeShot(double t) {
        double k = smooth((t - this.homeStart) / Math.max(2.5, this.finalStart - this.homeStart));
        Vec3 s = this.soldierCenter;
        Vec3 pos = s.subtract(this.forward.scale(Mth.lerp(k, 7.4, 9.6))).add(this.right.scale(Mth.lerp(k, -2.8, 1.6))).add(0.0, Mth.lerp(k, 2.3, 3.0), 0.0);
        return new View(pos, s.subtract(this.forward.scale(1.0)).add(0.0, Mth.lerp(k, 1.4, 2.2), 0.0));
    }

    /** Zum Schluss: Die Kamera steigt über das Heer auf, der Blick geht über das Land zu den Lichtsäulen; dann der Titel. */
    private View finalShot(double t) {
        Vec3 s = this.soldierCenter;
        double u = t - this.finalStart;
        Vec3 pos = s.subtract(this.forward.scale(9.6 + u * 0.9)).add(this.right.scale(1.6)).add(0.0, 3.0 + u * u * 0.42 + u * 0.9, 0.0);
        Vec3 target = s.add(0.0, 2.2, 0.0).lerp(s.add(this.forward.scale(90.0)).add(0.0, 26.0, 0.0), smooth(u / 3.8));
        return new View(pos, target);
    }

    // Die Schlussbilder

    /** Der Flug durch die Nacht: dicht hinter Pyrrhon her, dann an seiner Seite entlang nach vorn, bis man ihm ins Gesicht sieht. */
    private View rideShot(double t) {
        Vec3 pos = this.ridePosition(FIRE, t);
        Vec3 ahead = this.ridePosition(FIRE, t + 0.3);
        if (pos == null || ahead == null) {
            return this.finalShot(t);
        }
        Vec3 fwd = new Vec3(ahead.x - pos.x, 0.0, ahead.z - pos.z).normalize();
        Vec3 out = new Vec3(pos.x - this.center.x, 0.0, pos.z - this.center.z).normalize();
        double k = smooth((this.progress(t) - 0.12) / 0.88);
        Vec3 cam = pos.subtract(fwd.scale(Mth.lerp(k, 23.0, -15.0))).add(out.scale(Mth.lerp(k, 5.0, 17.0) + 5.0 * Math.sin(k * Math.PI)))
                .add(0.0, Mth.lerp(k, 7.0, -1.5), 0.0);
        return new View(cam, pos.add(fwd.scale(Mth.lerp(k, 9.0, 0.0))).add(0.0, Mth.lerp(k, 3.0, 4.0), 0.0));
    }

    /** Die Wacht: über dem goldenen Siegel, die sechs Drachen im Kreis darum; die Kamera senkt sich und zieht herum. */
    private View watchShot(double t) {
        double k = smooth(this.progress(t));
        double rise = this.hover - this.center.y;
        double angle = Math.atan2(-this.forward.z, -this.forward.x) - Math.toRadians(Mth.lerp(k, 34.0, 4.0));
        double radius = Mth.lerp(k, 74.0, 56.0);
        Vec3 pos = new Vec3(this.center.x + Math.cos(angle) * radius, this.center.y + Mth.lerp(k, rise + 30.0, rise + 9.0),
                this.center.z + Math.sin(angle) * radius);
        return new View(pos, this.center.add(0.0, rise * Mth.lerp(k, 0.45, 0.62), 0.0));
    }

    /** Das Morgenrot: dicht an den Gesichtern des Heeres entlang, dahinter das Land im ersten Sonnenlicht. */
    private View facesShot(double t) {
        double k = this.progress(t);
        Vec3 s = this.soldierCenter;
        Vec3 pos = s.add(this.forward.scale(Mth.lerp(k, 6.6, 5.4))).add(this.right.scale(Mth.lerp(k, -6.0, 2.5))).add(0.0, Mth.lerp(k, 2.3, 1.7), 0.0);
        return new View(pos, s.add(this.right.scale(Mth.lerp(k, -1.5, 0.5))).add(0.0, 1.55, 0.0));
    }

    /** Der Morgen: hinter dem jubelnden Heer im Morgenlicht; die Kamera steigt weit über das Land, der Titel. */
    private View morningShot(double t, IntroScript.Scene scene) {
        Vec3 s = this.soldierCenter;
        double u = t - (this.finaleStart + scene.from() * this.finaleBar);
        double up = smooth((u - 0.8) / 10.0);
        Vec3 pos = s.subtract(this.forward.scale(8.0 + 20.0 * up + 0.4 * u)).add(this.right.scale(Mth.lerp(up, -2.6, 3.0)))
                .add(0.0, 1.9 + 27.0 * up + 0.12 * u, 0.0);
        Vec3 target = s.add(0.0, 2.2, 0.0).lerp(s.add(this.forward.scale(90.0)).add(0.0, 26.0, 0.0), smooth((u - 1.4) / 6.5));
        return new View(pos, target);
    }

    /** Hebt die Kamera aus Blumen, Büschen und Laub heraus (höchstens ein paar Blöcke). */
    private double above(Vec3 pos) {
        double y = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(pos.x), Mth.floor(pos.z)) + 1.4;
        y = Math.max(y, pos.y);
        for (int i = 0; i < 12 && !this.level.getBlockState(BlockPos.containing(pos.x, y, pos.z)).isAir(); i++) {
            y = Math.floor(y) + 1.4;
        }
        return y;
    }

    // =====================================================================================
    // Aufräumen
    // =====================================================================================

    void removeAll() {
        for (LightningBolt bolt : this.bolts) {
            if (!bolt.isRemoved()) {
                this.level.removeEntity(bolt.getId(), Entity.RemovalReason.DISCARDED);
            }
        }
        this.bolts.clear();
        for (int i = 0; i < this.dragons.length; i++) {
            if (this.dragons[i] != null) {
                this.level.removeEntity(this.dragons[i].getId(), Entity.RemovalReason.DISCARDED);
                this.dragons[i] = null;
            }
        }
        if (this.nyxar != null) {
            this.level.removeEntity(this.nyxar.getId(), Entity.RemovalReason.DISCARDED);
            this.nyxar = null;
        }
        if (this.vision != null) {
            this.level.removeEntity(this.vision.getId(), Entity.RemovalReason.DISCARDED);
            this.vision = null;
        }
        for (SoldierEntity soldier : this.soldiers) {
            this.level.removeEntity(soldier.getId(), Entity.RemovalReason.DISCARDED);
        }
        this.soldiers.clear();
        if (active == this) {
            active = null;
        }
    }

    // =====================================================================================
    // Mathematik
    // =====================================================================================

    static double smooth(double v) {
        double c = Mth.clamp(v, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }

    private static double ease(double v) {
        double c = Mth.clamp(v, 0.0, 1.0);
        return c < 0.5 ? 4.0 * c * c * c : 1.0 - Math.pow(-2.0 * c + 2.0, 3.0) / 2.0;
    }

    private static double easeOut(double v) {
        double c = Mth.clamp(v, 0.0, 1.0);
        return 1.0 - (1.0 - c) * (1.0 - c) * (1.0 - c);
    }

    private static Vec3 bezier(Vec3 a, Vec3 b, Vec3 c, double u) {
        double v = 1.0 - u;
        return a.scale(v * v).add(b.scale(2.0 * v * u)).add(c.scale(u * u));
    }

    private static Vec3 rotate(Vec3 v, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
    }

    /** Blickwinkel (Grad, wie bei Minecraft) für eine Richtung. */
    private static float yawOf(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }
}
