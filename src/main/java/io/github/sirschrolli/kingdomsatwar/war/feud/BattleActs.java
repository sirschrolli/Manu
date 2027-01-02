package io.github.sirschrolli.kingdomsatwar.war.feud;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopFighter;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopOrder;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.ScreenShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.captain.Quirk;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wie eine Feldschlacht beginnt (seit 2.0, Teil 10): Beide Heere ziehen mit Trommeln ein und treten an, vorn die Schilde, vor der Reihe Hauptmann und Banner. Dann hagelt es Pfeile, die
 * Hörner blasen, und beide Reihen stürmen aufeinander zu. Nach dem Zusammenprall kämpft jeder, wie er kann, und die Reiter fallen von den Flügeln ein.
 * Nichts davon wird gespeichert: Wird die Welt mittendrin geladen, stehen sie einfach angetreten da.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class BattleActs {
    enum Act {
        /** Sie ziehen ein. */
        MARCH,
        /** Sie stehen einander gegenüber. */
        STAND,
        /** Drei Salven über das leere Feld. */
        HAIL,
        /** Beide Reihen laufen los. */
        STORM,
        /** Das Getümmel. */
        FRAY
    }

    /** So weit (Blöcke) vor der Mitte treten sie auf (das erste, wofür Platz ist) … */
    private static final double[] START = {38.0, 30.0, 23.0};
    /** … und so weit davor treten sie an. */
    static final double STAND = 15.0;
    /** Alle so viele Ticks rückt die Aufstellung nach. */
    private static final int STEP = 5;
    private static final int SALVO = 66;
    private static final int SALVOS = 3;

    private static final Map<UUID, Scene> SCENES = new HashMap<>();

    private BattleActs() {}

    /**
     * Ein Platz in der Aufstellung.
     *
     * @param back so weit hinter der vorderen Reihe (davor: weniger als 0)
     * @param off  so weit neben der Mitte
     * @param wall er steht vorn und hält den Schild
     * @param wing er wartet am Flügel und kommt von der Seite
     */
    record Slot(double back, double off, boolean wall, boolean wing) {}

    /** Wo eine Seite steht und wohin sie blickt. */
    record Frame(Vec3 mid, Vec3 ahead, Vec3 across, float yaw) {
        static Frame of(Feud feud, int side) {
            double a = Math.toRadians(feud.toward);
            // von der Mitte zurück zum eigenen Land (a steht auf der Seite, von der die Richtung kommt)
            Vec3 ahead = new Vec3(Math.cos(a), 0.0, Math.sin(a)).scale(side);
            return new Frame(Vec3.atBottomCenterOf(feud.field == null ? BlockPos.ZERO : feud.field), ahead, new Vec3(-ahead.z, 0.0, ahead.x),
                    (float) (Mth.atan2(-ahead.x, ahead.z) * Mth.RAD_TO_DEG));
        }

        Vec3 at(double back, double off) {
            return this.mid.subtract(this.ahead.scale(back)).add(this.across.scale(off));
        }
    }

    static final class Scene {
        Act act = Act.MARCH;
        int ticks;
        /** So weit vor der Mitte steht die vordere Reihe jeder Seite. */
        final double[] back = {STAND, STAND};
        final Map<UUID, Slot> slots = new HashMap<>();
        int salvos;
        int met = -1;
    }

    private static int nr(int side) {
        return side > 0 ? 0 : 1;
    }

    // =====================================================================================
    // Aufstellung
    // =====================================================================================

    /** Wo jeder steht: vorn die Schilde, dahinter Spieße und schwere Waffen, dann die Schützen, zuletzt Trommler und Heiler; Reiter und Hunde an den Flügeln, Hauptmann und Banner vor der Reihe. */
    static List<Slot> lineup(List<WarriorRole> roles) {
        Slot[] out = new Slot[roles.size()];
        List<Integer> front = new ArrayList<>();
        List<Integer> second = new ArrayList<>();
        List<Integer> bows = new ArrayList<>();
        List<Integer> rear = new ArrayList<>();
        List<Integer> wings = new ArrayList<>();
        List<Integer> leaders = new ArrayList<>();
        List<Integer> standards = new ArrayList<>();
        for (int i = 0; i < roles.size(); i++) {
            switch (roles.get(i)) {
                case CAPTAIN -> leaders.add(i);
                case BANNERMAN -> standards.add(i);
                case FOOTMAN, KNIGHT, GUARD -> front.add(i);
                case ARCHER, LONGBOWMAN, CROSSBOWMAN, PAVISIER, DRAGONHUNTER, FIREPOT, BATTLEMAGE -> bows.add(i);
                case HEALER, DRUMMER -> rear.add(i);
                case LANCER, HORSE_ARCHER, HOUND, CHARIOT -> wings.add(i);
                default -> second.add(i);
            }
        }
        int wide = Mth.clamp((front.size() + second.size() + 1) / 2, 5, 14);
        // fehlen vorn Schilde, füllen die schweren Waffen auf
        while (front.size() < wide && !second.isEmpty()) {
            front.add(second.removeFirst());
        }
        double next = rows(out, front, 0.0, 1.35, wide, true);
        next = rows(out, second, next, 1.35, wide, false);
        next = rows(out, bows, next + 1.4, 1.7, 11, false);
        rows(out, rear, next, 2.4, 8, false);
        spread(out, leaders, -2.7, 7.5, 0.0);
        spread(out, standards, -1.5, 6.0, 1.6);
        for (int i = 0; i < wings.size(); i++) {
            double off = wide * 0.675 + 2.6 + i / 2 * 1.9;
            out[wings.get(i)] = new Slot(1.0 + i / 2 % 2 * 1.8, i % 2 == 0 ? off : -off, false, true);
        }
        return List.of(out);
    }

    /** In Reihen zu je {@code wide}; gibt zurück, wie weit hinten die nächste Reihe beginnt. */
    private static double rows(Slot[] out, List<Integer> who, double back, double gap, int wide, boolean wall) {
        for (int i = 0; i < who.size(); i++) {
            int line = i / wide;
            int here = Math.min(wide, who.size() - line * wide);
            out[who.get(i)] = new Slot(back + line * 1.5, (i % wide - (here - 1) * 0.5) * gap, wall && line == 0, false);
        }
        return back + (who.size() + wide - 1) / wide * 1.5;
    }

    private static void spread(Slot[] out, List<Integer> who, double back, double gap, double shift) {
        for (int i = 0; i < who.size(); i++) {
            out[who.get(i)] = new Slot(back, (i - (who.size() - 1) * 0.5) * gap + shift, false, false);
        }
    }

    /** So weit vor der Mitte kann diese Seite auftreten: möglichst weit weg, damit man sie kommen sieht. */
    static double begin(ServerLevel level, Feud feud, int side) {
        Frame frame = Frame.of(feud, side);
        for (double back : START) {
            boolean fits = true;
            for (int k = -2; k <= 2 && fits; k++) {
                BlockPos ground = FieldBattle.ground(level, BlockPos.containing(frame.at(back + 5.0, k * 4.5)));
                fits = ground != null && Math.abs(ground.getY() - frame.mid.y) <= 9.0;
            }
            if (fits) {
                return back;
            }
        }
        return STAND;
    }

    // =====================================================================================
    // Der Ablauf
    // =====================================================================================

    static Scene open(Feud feud, double backA, double backB) {
        Scene scene = new Scene();
        scene.back[0] = backA;
        scene.back[1] = backB;
        SCENES.put(feud.id, scene);
        return scene;
    }

    static void forget(Feud feud) {
        SCENES.remove(feud.id);
    }

    static void reset() {
        SCENES.clear();
    }

    /** Der laufende Akt; nach dem Laden der Welt stehen sie angetreten da (oder sind mitten im Kampf). */
    static Scene scene(ServerLevel level, Feud feud) {
        Scene scene = SCENES.get(feud.id);
        if (scene == null) {
            scene = open(feud, STAND, STAND);
            scene.act = feud.charged ? Act.FRAY : Act.STAND;
            for (int side : new int[] {1, -1}) {
                enlist(scene, FieldBattle.men(level, feud, side));
            }
        }
        return scene;
    }

    static void enlist(Scene scene, List<RealmWarriorEntity> men) {
        List<Slot> slots = lineup(men.stream().map(RealmWarriorEntity::role).toList());
        for (int i = 0; i < men.size(); i++) {
            scene.slots.put(men.get(i).getUUID(), slots.get(i));
        }
    }

    /** Es ist so weit: Die Hauptleute geben das Zeichen, die Schützen spannen. */
    static void signal(ServerLevel level, Feud feud) {
        Scene scene = scene(level, feud);
        if (scene.act != Act.MARCH && scene.act != Act.STAND) {
            return;
        }
        next(scene, Act.HAIL);
        FieldBattle.horns(level, feud, ModSounds.TROOP_HORN_ADVANCE.get());
        for (int side : new int[] {1, -1}) {
            for (RealmWarriorEntity man : FieldBattle.men(level, feud, side)) {
                if (man.role() == WarriorRole.CAPTAIN && man.fighter() != null) {
                    man.fighter().start(level, "befehl");
                }
            }
        }
    }

    private static void next(Scene scene, Act act) {
        scene.act = act;
        scene.ticks = 0;
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level != level.getServer().overworld() || level.getGameTime() % STEP != 2 || !level.tickRateManager().runsNormally()) {
            return;                                                                          // (steht die Zeit per /tick freeze, warten auch die Heere)
        }
        for (Feud feud : List.copyOf(Feuds.book(level).feuds)) {
            if (feud.stage == Feud.Stage.BATTLE && feud.field != null && level.isPositionEntityTicking(feud.field)) {
                tick(level, feud);
            }
        }
    }

    private static void tick(ServerLevel level, Feud feud) {
        Scene scene = scene(level, feud);
        if (scene.act == Act.FRAY) {
            return;
        }
        scene.ticks += STEP;
        switch (scene.act) {
            case MARCH -> {
                boolean there = true;
                for (int side : new int[] {1, -1}) {
                    int nr = nr(side);
                    if (scene.back[nr] > STAND) {
                        there = false;
                        // im Gleichschritt: Die Reihe geht nur weiter, wenn die Leute nachkommen
                        if (settled(level, feud, scene, side) > 0.5f || scene.ticks > 500) {
                            scene.back[nr] = Math.max(STAND, scene.back[nr] - 0.55);
                        }
                    }
                    form(level, feud, scene, side, false);
                    drums(level, feud, scene, side);
                }
                if (there) {
                    next(scene, Act.STAND);
                }
            }
            case STAND -> {
                form(level, feud, scene, 1, true);
                form(level, feud, scene, -1, true);
                if (scene.ticks % 120 == 60) {
                    call(level, feud, level.getRandom().nextBoolean() ? 1 : -1);
                }
            }
            case HAIL -> {
                int beat = scene.ticks % SALVO;
                if (beat >= 10 && beat < 10 + STEP && scene.salvos < SALVOS) {
                    scene.salvos++;
                    salvo(level, feud, 1);
                    salvo(level, feud, -1);
                } else if (beat >= 46 && beat < 46 + STEP) {
                    whistle(level, feud, scene);
                }
                form(level, feud, scene, 1, true);
                form(level, feud, scene, -1, true);
                if (scene.ticks >= SALVOS * SALVO + 14) {
                    next(scene, Act.STORM);
                    FieldBattle.charge(level, feud);
                    storm(level, feud, scene);
                }
            }
            case STORM -> rush(level, feud, scene);
            default -> { }
        }
    }

    /** Wie viele (0 bis 1) an ihrem Platz sind. */
    private static float settled(ServerLevel level, Feud feud, Scene scene, int side) {
        Frame frame = Frame.of(feud, side);
        int all = 0;
        int here = 0;
        for (RealmWarriorEntity man : FieldBattle.men(level, feud, side)) {
            Slot slot = scene.slots.get(man.getUUID());
            if (slot != null) {
                all++;
                here += man.position().subtract(frame.at(scene.back[nr(side)] + slot.back, slot.off)).horizontalDistanceSqr() < 4.5 ? 1 : 0;
            }
        }
        return all == 0 ? 1.0f : here / (float) all;
    }

    /** Jeder auf seinen Platz (und mit der Reihe weiter, wenn sie vorrückt). */
    private static void form(ServerLevel level, Feud feud, Scene scene, int side, boolean shields) {
        Frame frame = Frame.of(feud, side);
        long now = level.getGameTime();
        for (RealmWarriorEntity man : FieldBattle.men(level, feud, side)) {
            Slot slot = scene.slots.get(man.getUUID());
            if (slot == null) {
                continue;
            }
            // im Pfeilhagel tritt hinter die Schilde, wer davor stand
            Vec3 at = onGround(level, man, frame.at(scene.back[nr(side)] + (scene.act == Act.HAIL && slot.back < 0.0 ? 0.75 : slot.back), slot.off));
            TroopFighter fighter = man.fighter();
            if (fighter == null) {
                if (man.position().subtract(at).horizontalDistanceSqr() > 4.0) {
                    man.getNavigation().moveTo(at.x, at.y, at.z, 0.9);
                } else {
                    man.getNavigation().stop();
                }
                continue;
            }
            TroopOrder order = fighter.order();
            if (order != null && order.kind() == TroopOrder.Kind.VOLLEY && order.until() + 12 > now) {
                continue;                                                                    // er wartet mit gespannter Sehne auf das Zeichen
            }
            fighter.order(new TroopOrder(TroopOrder.Kind.FORM, at, frame.yaw, now + 40, shields && slot.wall));
        }
    }

    private static Vec3 onGround(ServerLevel level, RealmWarriorEntity man, Vec3 at) {
        BlockPos top = FieldBattle.ground(level, BlockPos.containing(at));
        return new Vec3(at.x, top == null ? man.getY() : top.getY(), at.z);
    }

    /** Trommeln und Tritte: Man hört ein Heer, bevor man es sieht. */
    private static void drums(ServerLevel level, Feud feud, Scene scene, int side) {
        int beat = (scene.ticks + (side > 0 ? 0 : 30)) % 60;
        Frame frame = Frame.of(feud, side);
        Vec3 at = frame.at(scene.back[nr(side)] + 3.0, 0.0);
        if (beat == 0) {
            play(level, at, ModSounds.WAR_MARCH.get(), 3.2f, side > 0 ? 0.96f : 1.04f);
        }
        // „Bumm – bumm, bumm, bumm“, genau auf die Tritte
        if (beat == 0 || beat == 20 || beat == 30 || beat == 40) {
            play(level, at, ModSounds.TROOP_DRUM.get(), 3.6f, beat == 0 ? 0.86f : 0.98f);
        }
        if (scene.ticks % 40 == 0) {
            for (RealmWarriorEntity man : FieldBattle.men(level, feud, side)) {
                if (man.role() == WarriorRole.DRUMMER && man.fighter() != null && !man.fighter().acting()) {
                    man.fighter().gesture("trommelt");
                }
            }
        }
    }

    private static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y + 1.0, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    /** Einer der Hauptleute ruft seinen Leuten zu, und sie antworten. */
    private static void call(ServerLevel level, Feud feud, int side) {
        List<RealmWarriorEntity> men = FieldBattle.men(level, feud, side);
        for (RealmWarriorEntity man : men) {
            if (man.fighter() == null || man.fighter().busy() && !man.fighter().plays("schildwall")) {
                continue;
            }
            if (man.role() == WarriorRole.CAPTAIN) {
                man.fighter().start(level, "befehl");
            } else if (man.role() == WarriorRole.BANNERMAN) {
                man.fighter().gesture("schwenkt");
            } else if (level.getRandom().nextInt(3) == 0 && !man.fighter().plays("schildwall")) {
                man.fighter().gesture("jubelt");
            }
        }
        Frame frame = Frame.of(feud, side);
        play(level, frame.at(STAND, 0.0), ModSounds.TROOP_SHIELDS.get(), 3.0f, 0.95f);
        play(level, frame.at(STAND, 0.0), ModSounds.SOLDIER_WARCRY.get(), 2.6f, 0.82f);
    }

    /** Alle Schützen dieser Seite spannen zugleich und lassen auf ein Zeichen los (der Brandschütze unter den Hauptleuten lässt die Pfeile anzünden). */
    private static void salvo(ServerLevel level, Feud feud, int side) {
        List<RealmWarriorEntity> men = FieldBattle.men(level, feud, side);
        List<RealmWarriorEntity> foes = FieldBattle.men(level, feud, -side);
        if (foes.isEmpty()) {
            return;
        }
        RandomSource random = level.getRandom();
        long now = level.getGameTime();
        boolean fire = men.stream().anyMatch(man -> man.mind() != null && man.mind().quirk() == Quirk.TORCH);
        float yaw = Frame.of(feud, side).yaw;
        for (RealmWarriorEntity man : men) {
            TroopFighter fighter = man.fighter();
            if (fighter == null || !man.role().archer() || man.role().mounted()) {
                continue;
            }
            man.setTarget(foes.get(random.nextInt(foes.size())));
            if (fire) {
                man.lightArrows(now + 70);
            }
            if (!fighter.busy()) {
                fighter.order(new TroopOrder(TroopOrder.Kind.VOLLEY, man.position(), yaw, now + 34, false));
            }
        }
    }

    /** Das Rauschen der Pfeile über dem Feld. */
    private static void whistle(ServerLevel level, Feud feud, Scene scene) {
        for (int side : new int[] {1, -1}) {
            play(level, Frame.of(feud, side).at(scene.back[nr(side)] * 0.5, 0.0).add(0.0, 8.0, 0.0), ModSounds.WAR_ARROWS.get(), 3.4f, side > 0 ? 0.95f : 1.05f);
        }
    }

    /** Die Hörner rufen: Beide Reihen laufen los, alle gleich schnell, und treffen in der Mitte aufeinander. */
    private static void storm(ServerLevel level, Feud feud, Scene scene) {
        long now = level.getGameTime();
        for (int side : new int[] {1, -1}) {
            Frame frame = Frame.of(feud, side);
            for (RealmWarriorEntity man : FieldBattle.men(level, feud, side)) {
                Slot slot = scene.slots.get(man.getUUID());
                TroopFighter fighter = man.fighter();
                if (slot == null || fighter == null) {
                    continue;
                }
                fighter.order(null);
                if (man.role().archer() && !man.role().mounted() || man.role() == WarriorRole.HEALER || man.role() == WarriorRole.DRUMMER) {
                    // die Schützen gehen ein Stück mit und schießen weiter
                    fighter.order(new TroopOrder(TroopOrder.Kind.FORM, onGround(level, man, frame.at(7.0 + Math.max(0.0, slot.back), slot.off)), frame.yaw, now + 90, false));
                } else if (!slot.wing) {
                    fighter.rouse(now + 200);
                    fighter.order(new TroopOrder(TroopOrder.Kind.STORM, onGround(level, man, frame.at(0.9 + Math.max(-1.4, slot.back) * 0.8, slot.off * 0.94)), frame.yaw, now + 260, false));
                }
            }
            play(level, frame.at(scene.back[nr(side)] - 3.0, 0.0), ModSounds.WAR_CHARGE.get(), 4.5f, side > 0 ? 0.96f : 1.04f);
        }
    }

    /** Nachschub: Die Neuen laufen geschlossen in den Kampf. */
    static void relieve(ServerLevel level, Feud feud, int side, List<RealmWarriorEntity> men) {
        Frame frame = Frame.of(feud, side);
        List<Slot> slots = lineup(men.stream().map(RealmWarriorEntity::role).toList());
        for (int i = 0; i < men.size(); i++) {
            RealmWarriorEntity man = men.get(i);
            if (man.fighter() != null) {
                man.fighter().order(new TroopOrder(TroopOrder.Kind.STORM, onGround(level, man, frame.at(man.role().archer() ? 11.0 : 1.5 + slots.get(i).back, slots.get(i).off)), frame.yaw,
                        level.getGameTime() + 320, false));
            }
            if (feud.field != null) {
                man.setRaidGoal(feud.field);
            }
        }
        play(level, men.getFirst().position(), ModSounds.WAR_CHARGE.get(), 3.6f, 1.0f);
    }

    /** Während sie laufen: Staub unter den Füßen – und dann der Zusammenprall. */
    private static void rush(ServerLevel level, Feud feud, Scene scene) {
        List<RealmWarriorEntity> one = FieldBattle.men(level, feud, 1);
        List<RealmWarriorEntity> two = FieldBattle.men(level, feud, -1);
        dust(level, one);
        dust(level, two);
        if (scene.ticks >= 55 && scene.ticks < 55 + STEP) {
            ride(level, feud, scene, one, two);
            ride(level, feud, scene, two, one);
        }
        if (scene.met < 0) {
            List<RealmWarriorEntity> first = new ArrayList<>();
            for (RealmWarriorEntity man : one) {
                for (RealmWarriorEntity foe : two) {
                    if (man.distanceToSqr(foe) < 3.3 * 3.3) {
                        first.add(man);
                        first.add(foe);
                        break;
                    }
                }
            }
            if (first.size() >= 6 || first.size() >= 2 && scene.ticks > 120) {
                scene.met = scene.ticks;
                clash(level, first);
            }
        }
        if (scene.met >= 0 && scene.ticks > scene.met + 60 || scene.ticks > 260) {
            next(scene, Act.FRAY);
        }
    }

    /** Die Reiter kommen von den Flügeln. */
    private static void ride(ServerLevel level, Feud feud, Scene scene, List<RealmWarriorEntity> men, List<RealmWarriorEntity> foes) {
        if (foes.isEmpty()) {
            return;
        }
        for (RealmWarriorEntity man : men) {
            Slot slot = scene.slots.get(man.getUUID());
            if (slot != null && slot.wing && man.fighter() != null) {
                man.fighter().order(null);
                man.fighter().rouse(level.getGameTime() + 200);
                man.setTarget(foes.get(level.getRandom().nextInt(foes.size())));
            }
        }
    }

    private static void dust(ServerLevel level, List<RealmWarriorEntity> men) {
        if (men.isEmpty()) {
            return;
        }
        for (int i = 0; i < 9; i++) {
            RealmWarriorEntity man = men.get(level.getRandom().nextInt(men.size()));
            Vec3 way = man.getDeltaMovement();
            if (man.onGround() && (way.horizontalDistanceSqr() > 0.004 || man.getNavigation().isInProgress())) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(man.blockPosition().below())), man.getX(), man.getY() + 0.1, man.getZ(), 4, 0.25, 0.05, 0.25, 0.08);
                level.sendParticles(ParticleTypes.DUST_PLUME, man.getX(), man.getY() + 0.1, man.getZ(), 1, 0.2, 0.05, 0.2, 0.01);
            }
        }
    }

    /** Schild gegen Schild: Funken, Staub, und der Boden bebt für jeden, der danebensteht. */
    private static void clash(ServerLevel level, List<RealmWarriorEntity> first) {
        Vec3 mid = Vec3.ZERO;
        for (RealmWarriorEntity man : first) {
            mid = mid.add(man.position());
        }
        mid = mid.scale(1.0 / first.size());
        play(level, mid, ModSounds.WAR_CLASH.get(), 5.0f, 1.0f);
        int sparks = 0;
        for (RealmWarriorEntity man : first) {
            if (sparks++ < 16) {
                Vec3 at = man.position().add(man.getLookAngle().multiply(1.0, 0.0, 1.0).scale(0.8)).add(0.0, 1.25, 0.0);
                level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 7, 0.2, 0.25, 0.2, 0.35);
                level.sendParticles(ParticleTypes.DUST_PLUME, at.x, man.getY() + 0.2, at.z, 3, 0.4, 0.1, 0.4, 0.02);
                Vec3 away = man.getLookAngle().multiply(-1.0, 0.0, -1.0);
                man.push(away.x * 0.22, 0.08, away.z * 0.22);
            }
        }
        for (ServerPlayer player : level.players()) {
            double d = player.position().distanceTo(mid);
            if (d < 44.0) {
                ModNetwork.send(player, new ScreenShakePayload(0.75f * (float) (1.0 - d / 44.0), 14));
            }
        }
    }

    /** (Für Tests und Vorführungen.) */
    static @Nullable String act(Feud feud) {
        Scene scene = SCENES.get(feud.id);
        return scene == null ? null : scene.act.name();
    }
}
