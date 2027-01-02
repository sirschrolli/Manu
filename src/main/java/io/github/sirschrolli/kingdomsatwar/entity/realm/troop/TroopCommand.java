package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.captain.Quirk;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Kopf eines Hauptmanns (seit 2.0): Sieht er den Feind von weitem, lässt er seine Leute antreten – vorn die Schilde, dahinter die Spieße,
 * dann die Schützen, ganz hinten Trommler und Heiler –, schickt Reiter, Berserker und Meuchler um den Feind herum und lässt die Schützen
 * gemeinsam schießen. Dann rückt die ganze Reihe vor und stürmt aus der Nähe los. Fällt die Hälfte seiner Leute, bricht er ab, sammelt sie
 * weiter hinten, lässt die Verwundeten versorgen und kommt noch einmal – mit einem anderen Plan.
 */
public final class TroopCommand {
    /** So viele Leute braucht es für eine Aufstellung. */
    private static final int ENOUGH = 5;
    private static final double SIGHT = 26.0;
    /** Aus dieser Entfernung stürmen sie los. */
    private static final double RUSH = 7.5;

    public enum Plan {
        /** Jeder kämpft für sich. */
        NONE,
        /** Antreten. */
        FORM,
        /** Vorrücken. */
        ADVANCE,
        /** Sturm. */
        CHARGE,
        /** Zurück und sammeln. */
        RETREAT
    }

    private final TroopFighter f;
    private final RealmWarriorEntity me;
    private Plan plan = Plan.NONE;
    private int ticks;
    private Vec3 anchor = Vec3.ZERO;
    private float yaw;
    private List<RealmWarriorEntity> men = List.of();
    private int strength;
    private int tries;
    private long volleyAt;
    /** Beim zweiten Versuch greift er anders an: über die Flanken statt durch die Mitte (oder umgekehrt). */
    private boolean wide;

    TroopCommand(TroopFighter fighter) {
        this.f = fighter;
        this.me = fighter.me;
    }

    public Plan plan() {
        return this.plan;
    }

    public List<RealmWarriorEntity> men() {
        return this.men;
    }

    /** Führt er (und kein anderer Hauptmann in der Nähe)? */
    private boolean leads(ServerLevel level) {
        for (RealmWarriorEntity other : this.f.comrades(level, 16.0)) {
            if (other != this.me && other.role() == WarriorRole.CAPTAIN && other.getTarget() != null && other.getId() < this.me.getId()) {
                return false;
            }
        }
        return true;
    }

    void tick(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null || this.me.hasYielded()) {
            if (this.plan != Plan.NONE) {
                this.dismiss();
            }
            return;
        }
        if (io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.isCamp(this.me.raid())) {
            return;                                                                          // (in einer Feldschlacht führt der Ablauf der Schlacht: BattleActs)
        }
        CaptainMind mind = this.me.mind();
        if (mind != null && mind.distracted(level)) {
            // er läuft davon, einem Schützen hinterher oder bückt sich nach Gold: Seine Leute kämpfen so lange ohne ihn
            if (this.plan != Plan.NONE) {
                this.dismiss();
            }
            return;
        }
        this.ticks++;
        if (this.me.tickCount % 10 != 4) {
            return;
        }
        this.muster(level, target);
        if (mind != null && mind.duels()) {
            return;
        }
        this.tend(level);
        if (this.plan != Plan.NONE && !this.leads(level)) {
            this.dismiss();
            return;
        }
        double distance = this.f.flat(target);
        switch (this.plan) {
            case NONE -> {
                if (this.men.size() >= ENOUGH && distance > 13.0 && distance < 42.0 && this.leads(level) && this.level(level, target)) {
                    this.strength = Math.max(this.strength, this.men.size());
                    this.form(level, target);
                } else if (this.men.size() >= ENOUGH && distance <= 13.0 && this.leads(level)) {
                    this.strength = Math.max(this.strength, this.men.size());
                    this.charge(level, target);
                }
            }
            case FORM -> {
                if (this.pressed(target)) {
                    this.charge(level, target);
                } else {
                    this.line(level, target);
                    this.volley(level, target);
                    if (this.ticks > 60 && this.settled() > 0.7f || this.ticks > 150) {
                        this.plan = Plan.ADVANCE;
                        this.ticks = 0;
                        this.f.start(level, "befehl");
                    }
                }
            }
            case ADVANCE -> {
                Vec3 way = target.position().subtract(this.anchor).multiply(1.0, 0.0, 1.0);
                if (this.pressed(target) || way.length() < RUSH || this.ticks > 260) {
                    this.charge(level, target);
                } else {
                    // im Gleichschritt: Die Reihe geht nur weiter, wenn die Leute nachkommen
                    if (this.settled() > 0.55f) {
                        this.anchor = this.anchor.add(way.normalize().scale(1.25));
                    }
                    this.line(level, target);
                    this.volley(level, target);
                }
            }
            case CHARGE -> {
                boolean beaten = this.strength >= ENOUGH && this.men.size() + 1 <= Math.max(2, Math.round(this.strength * 0.45f));
                if (this.ticks > 80 && this.tries < 2 && (beaten || this.me.getHealth() < this.me.getMaxHealth() * 0.28f && this.men.size() >= 2)) {
                    this.retreat(level, target);
                } else if (this.ticks > 260 && distance > 18.0 && this.men.size() >= ENOUGH && this.level(level, target)) {
                    this.form(level, target);
                }
            }
            case RETREAT -> {
                if (this.ticks > 220 || this.ticks > 100 && this.settled() > 0.8f && this.healthy() > 0.7f) {
                    this.tries++;
                    this.wide = !this.wide;
                    this.strength = this.men.size();
                    if (this.men.size() >= 3 && distance > 11.0 && this.level(level, target)) {
                        this.form(level, target);
                    } else {
                        this.charge(level, target);
                    }
                }
            }
        }
    }

    private @Nullable Quirk quirk() {
        return this.me.mind() == null ? null : this.me.mind().quirk();
    }

    /** Der Feldscher (Eigenart): Wer in der Reihe steht oder sich sammelt, dessen Wunden werden verbunden. */
    private void tend(ServerLevel level) {
        if (this.quirk() != Quirk.LEECH || this.me.tickCount % 40 != 4 || this.plan == Plan.NONE || this.plan == Plan.CHARGE) {
            return;
        }
        for (RealmWarriorEntity man : this.men) {
            if (man.getHealth() < man.getMaxHealth() && man.distanceToSqr(this.me) < 18.0 * 18.0) {
                man.heal(this.plan == Plan.RETREAT ? 5.0f : 2.5f);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, man.getX(), man.getY(0.7), man.getZ(), 3, 0.3, 0.3, 0.3, 0.0);
            }
        }
    }

    /** Zweikampf: Alle treten zurück und bilden einen Kreis um {@code center}. */
    void circle(ServerLevel level, LivingEntity rival, Vec3 center) {
        if (this.plan != Plan.NONE) {
            this.plan = Plan.NONE;
            this.ticks = 0;
            this.f.order(null);
        }
        this.muster(level, rival);
        List<RealmWarriorEntity> ring = new ArrayList<>(this.men);
        ring.sort(Comparator.comparingDouble(man -> Mth.atan2(man.getZ() - center.z, man.getX() - center.x)));
        long until = level.getGameTime() + 45;
        double first = ring.isEmpty() ? 0.0 : Mth.atan2(ring.getFirst().getZ() - center.z, ring.getFirst().getX() - center.x);
        for (int i = 0; i < ring.size(); i++) {
            TroopFighter fighter = ring.get(i).fighter();
            if (fighter != null) {
                double a = first + Math.PI * 2.0 * i / ring.size();
                Vec3 at = this.f.ground(center.add(Math.cos(a) * CaptainMind.RING, 0.0, Math.sin(a) * CaptainMind.RING));
                fighter.order(new TroopOrder(TroopOrder.Kind.RING, at, CaptainMind.turn(at, center), until, false));
            }
        }
    }

    /** Der Zweikampf ist geplatzt: Alle auf einmal. */
    void stormy(ServerLevel level) {
        LivingEntity target = this.f.target();
        if (target != null) {
            this.muster(level, target);
            this.plan = Plan.FORM;
            this.strength = Math.max(this.strength, this.men.size());
            this.charge(level, target);
        }
    }

    /** Wer hört auf ihn? Alle in der Nähe, die frei sind: keine Posten auf der Mauer, nicht der Herrscher. */
    private void muster(ServerLevel level, LivingEntity target) {
        this.men = new ArrayList<>(this.f.comrades(level, SIGHT));
        this.men.removeIf(man -> man == this.me || man.fighter() == null || man.role() == WarriorRole.LORD || man.role() == WarriorRole.CAPTAIN || man.holdsPost() || man.courage().panics()
                || man.escortOf() != null != (this.me.escortOf() != null));
        // immer in derselben Reihenfolge: Sonst tauschten sie beim Aufstellen ständig die Plätze
        this.men.sort(java.util.Comparator.comparingInt(RealmWarriorEntity::getId));
        if (this.plan != Plan.NONE) {
            for (RealmWarriorEntity man : this.men) {
                if (man.getTarget() == null) {
                    man.setTarget(target);
                }
            }
        }
    }

    /** Steht ihnen schon jemand auf den Füßen? */
    private boolean pressed(LivingEntity target) {
        if (this.f.flat(target) < 6.0) {
            return true;
        }
        for (RealmWarriorEntity man : this.men) {
            if (man.distanceToSqr(target) < 5.0 * 5.0 && !TroopStyle.of(man.role()).way().equals(TroopStyle.Way.RIDER)) {
                return true;
            }
        }
        return false;
    }

    /** So viele (0 bis 1) stehen auf ihrem Platz. */
    private float settled() {
        int count = 0;
        int there = 0;
        for (RealmWarriorEntity man : this.men) {
            TroopOrder order = man.fighter() == null ? null : man.fighter().order();
            if (order != null && order.kind() != TroopOrder.Kind.FLANK) {
                count++;
                if (man.position().subtract(order.place()).horizontalDistanceSqr() < 2.6) {
                    there++;
                }
            }
        }
        return count == 0 ? 1.0f : there / (float) count;
    }

    private float healthy() {
        float sum = this.me.getHealth() / this.me.getMaxHealth();
        for (RealmWarriorEntity man : this.men) {
            sum += man.getHealth() / man.getMaxHealth();
        }
        return sum / (this.men.size() + 1);
    }

    /** Ist hier Platz für eine Reihe? (Auf einer Treppe oder im Gang stürmen sie gleich.) */
    private boolean level(ServerLevel level, LivingEntity target) {
        Vec3 to = this.f.toward(target.position());
        Vec3 side = new Vec3(-to.z, 0.0, to.x);
        int good = 0;
        for (int i = -3; i <= 3; i++) {
            Vec3 at = this.me.position().add(side.scale(i * 1.4)).add(to.scale(1.5));
            Vec3 ground = this.f.ground(at);
            BlockPos pos = BlockPos.containing(ground.x, ground.y + 0.1, ground.z);
            if (Math.abs(ground.y - this.me.getY()) < 1.6 && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() && level.getFluidState(pos).isEmpty()) {
                good++;
            }
        }
        return good >= 5;
    }

    private void form(ServerLevel level, LivingEntity target) {
        this.plan = Plan.FORM;
        this.ticks = 0;
        Vec3 to = this.f.toward(target.position());
        double distance = this.f.flat(target);
        this.anchor = this.me.position().add(to.scale(distance > 24.0 ? 4.0 : 1.5));
        this.volleyAt = level.getGameTime() + 50;
        this.f.sound(ModSounds.SOLDIER_WARCRY.get(), 1.5f, 0.8f);
        this.f.start(level, "befehl");
        this.line(level, target);
    }

    /** Jedem seinen Platz: vorn die Schilde, dahinter die Spieße, die schweren Waffen an den Flügeln, die Schützen, zuletzt die Helfer. */
    private void line(ServerLevel level, LivingEntity target) {
        Vec3 to = target.position().subtract(this.anchor).multiply(1.0, 0.0, 1.0);
        if (to.lengthSqr() < 1.0) {
            return;
        }
        to = to.normalize();
        this.yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0f;
        List<RealmWarriorEntity> shields = new ArrayList<>();
        List<RealmWarriorEntity> pikes = new ArrayList<>();
        List<RealmWarriorEntity> heavy = new ArrayList<>();
        List<RealmWarriorEntity> bows = new ArrayList<>();
        List<RealmWarriorEntity> rear = new ArrayList<>();
        List<RealmWarriorEntity> wings = new ArrayList<>();
        for (RealmWarriorEntity man : this.men) {
            switch (man.role()) {
                case DRAGON_RIDER -> { }                                                   // (ist am Himmel)
                case FOOTMAN, KNIGHT -> shields.add(man);
                case PIKEMAN -> pikes.add(man);
                case HALBERDIER, GREATSWORD, GUARD -> heavy.add(man);
                case ARCHER, LONGBOWMAN, CROSSBOWMAN, PAVISIER, DRAGONHUNTER -> bows.add(man);
                case LANCER, HORSE_ARCHER, BERSERKER, ASSASSIN, SCOUT -> wings.add(man);
                default -> rear.add(man);
            }
        }
        if (this.quirk() == Quirk.FOX) {
            // der Fuchs: Vorn steht nur ein dünner Schirm, die anderen kommen von hinten
            wings.addAll(heavy);
            heavy.clear();
            for (int i = shields.size() - 1; i > 1; i -= 2) {
                wings.add(shields.remove(i));
            }
        } else if (this.wide) {
            wings.addAll(heavy);
            heavy.clear();
        }
        // ohne Schildträger stehen die Hellebarden vorn
        List<RealmWarriorEntity> front = new ArrayList<>(shields);
        if (front.size() < 3) {
            front.addAll(heavy);
        } else {
            // die schweren Waffen an die Enden der vorderen Reihe
            for (int i = 0; i < heavy.size(); i++) {
                front.add(i % 2 == 0 ? 0 : front.size(), heavy.get(i));
            }
        }
        this.row(front, to, 0.0, 1.15, true);
        this.row(pikes, to, 1.35, 1.15, false);
        this.row(bows, to, 3.8, 1.5, false);
        this.row(rear, to, 6.2, 1.8, false);
        // der Bär steht in der ersten Reihe, die anderen führen von hinten
        this.place(this.me, this.quirk() == Quirk.BEAR ? this.anchor.add(to.scale(1.6)) : this.anchor.subtract(to.scale(2.5)), false);
        if (this.quirk() == Quirk.WALL) {
            for (RealmWarriorEntity man : this.men) {
                if (man.fighter() != null) {
                    man.fighter().shelter(this.me.level().getGameTime() + 30);
                }
            }
        }
        long until = this.me.level().getGameTime() + 60;
        for (int i = 0; i < wings.size(); i++) {
            RealmWarriorEntity man = wings.get(i);
            TroopFighter fighter = man.fighter();
            if (fighter != null && (fighter.order() == null || fighter.order().kind() != TroopOrder.Kind.FLANK) && !fighter.flanked()) {
                double side = i % 2 == 0 ? 1.0 : -1.0;
                Vec3 across = new Vec3(-to.z, 0.0, to.x).scale(side);
                Vec3 spot = this.f.ground(target.position().add(across.scale(11.0 + i)).add(to.scale(man.role() == WarriorRole.ASSASSIN || this.quirk() == Quirk.FOX ? 7.0 : 2.0)));
                fighter.order(new TroopOrder(TroopOrder.Kind.FLANK, spot, this.yaw, until + 100, false));
            }
        }
    }

    private void row(List<RealmWarriorEntity> men, Vec3 to, double back, double gap, boolean wall) {
        if (men.isEmpty()) {
            return;
        }
        // möglichst jeder da, wo er schon steht: nach der Seite geordnet, so kreuzen sich die Wege nicht
        Vec3 side = new Vec3(-to.z, 0.0, to.x);
        men.sort(Comparator.comparingDouble(man -> man.position().subtract(this.anchor).dot(side)));
        int wide = 11;
        for (int i = 0; i < men.size(); i++) {
            int line = i / wide;
            int inLine = Math.min(wide, men.size() - line * wide);
            double off = (i % wide - (inLine - 1) * 0.5) * gap;
            this.place(men.get(i), this.anchor.add(side.scale(off)).subtract(to.scale(back + line * 1.2)), wall && line == 0);
        }
    }

    private void place(RealmWarriorEntity man, Vec3 at, boolean wall) {
        TroopFighter fighter = man.fighter();
        if (fighter == null) {
            return;
        }
        TroopOrder now = fighter.order();
        if (now != null && now.kind() == TroopOrder.Kind.VOLLEY && now.until() > man.level().getGameTime()) {
            return;                                                                         // er wartet mit gespannter Sehne auf das Zeichen
        }
        fighter.order(new TroopOrder(TroopOrder.Kind.FORM, this.f.ground(at), this.yaw, man.level().getGameTime() + 60, wall));
    }

    /** Alle Schützen spannen zugleich und lassen auf sein Zeichen los. */
    private void volley(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (now < this.volleyAt || this.anchor.distanceTo(target.position()) < 10.0 || !level.canSeeSky(target.blockPosition().above(2))) {
            return;
        }
        int count = 0;
        for (RealmWarriorEntity man : this.men) {
            TroopFighter fighter = man.fighter();
            if (fighter != null && man.role().archer() && !man.role().mounted() && fighter.order() != null && fighter.ways.readyToVolley(level)) {
                if (this.quirk() == Quirk.TORCH) {
                    man.lightArrows(now + 60);
                }
                fighter.order(new TroopOrder(TroopOrder.Kind.VOLLEY, man.position(), this.yaw, now + 32, false));
                count++;
            }
        }
        if (count > 0) {
            this.volleyAt = now + (this.quirk() == Quirk.HAWK ? 58 : 110);
            this.f.start(level, "befehl");
        }
    }

    /** „Zum Angriff!“ – ab jetzt kämpft jeder, wie er kann. */
    private void charge(ServerLevel level, LivingEntity target) {
        boolean formed = this.plan == Plan.FORM || this.plan == Plan.ADVANCE;
        this.plan = Plan.CHARGE;
        this.ticks = 0;
        long until = level.getGameTime() + 160;
        for (RealmWarriorEntity man : this.men) {
            TroopFighter fighter = man.fighter();
            if (fighter != null) {
                if (fighter.order() != null && fighter.order().kind() != TroopOrder.Kind.FLANK) {
                    fighter.order(null);
                }
                if (formed) {
                    fighter.rouse(until);
                }
                if (man.getTarget() == null) {
                    man.setTarget(target);
                }
            }
        }
        this.f.order(null);
        if (formed) {
            this.f.sound(ModSounds.SOLDIER_WARCRY.get(), 2.0f, 0.75f);
            this.f.sound(ModSounds.TROOP_HORN_CHARGE.get(), 2.5f, 1.0f);
        }
        if (this.quirk() == Quirk.HORN && !this.called && this.me.raid() != null) {
            this.called = true;
            this.reinforce(level, target);
        }
    }

    /** Hat er seine Verstärkung schon gerufen? */
    private boolean called;

    /** Der Rufer: Auf sein Horn kommen noch einmal vier Mann. */
    private void reinforce(ServerLevel level, LivingEntity target) {
        Vec3 away = this.f.toward(target.position()).scale(-1.0);
        int came = 0;
        for (WarriorRole role : List.of(WarriorRole.FOOTMAN, WarriorRole.HALBERDIER, WarriorRole.PIKEMAN, WarriorRole.LONGBOWMAN)) {
            Vec3 spot = this.f.ground(this.me.position().add(away.scale(24.0)).add(new Vec3(-away.z, 0.0, away.x).scale(came * 1.6 - 2.4)));
            RealmWarriorEntity man = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.REALM_WARRIORS.get(role).get().create(level, net.minecraft.world.entity.EntitySpawnReason.REINFORCEMENT);
            if (man == null || !level.isLoaded(BlockPos.containing(spot)) || !level.noCollision(man, man.getBoundingBox().move(spot.subtract(man.position())))) {
                continue;
            }
            man.setRealm(this.me.realm());
            man.snapTo(spot.x, spot.y, spot.z, this.yaw, 0.0f);
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(spot)), net.minecraft.world.entity.EntitySpawnReason.REINFORCEMENT, null);
            man.joinRaid(this.me.raid(), this.me.raidGoal() == null ? this.me.blockPosition() : this.me.raidGoal());
            level.addFreshEntity(man);
            io.github.sirschrolli.kingdomsatwar.war.RealmRaids.enlist(level, this.me.raid(), man);
            man.setTarget(target);
            came++;
        }
        if (came > 0) {
            this.f.sound(ModSounds.TROOP_HORN_ADVANCE.get(), 3.0f, 0.9f);
            if (target instanceof net.minecraft.server.level.ServerPlayer player) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("captain.kingdomsatwar.reinforced", this.me.getDisplayName())
                        .withStyle(net.minecraft.ChatFormatting.RED));
            }
        }
    }

    /** Zurück, außer Reichweite: Dort sammeln sie sich. */
    private void retreat(ServerLevel level, LivingEntity target) {
        this.plan = Plan.RETREAT;
        this.ticks = 0;
        Vec3 away = this.f.toward(target.position()).scale(-1.0);
        BlockPos home = this.me.post();
        if (home != null) {
            Vec3 to = Vec3.atBottomCenterOf(home).subtract(this.me.position()).multiply(1.0, 0.0, 1.0);
            if (to.length() > 6.0 && to.normalize().dot(away) > -0.2) {
                away = to.normalize();
            }
        }
        this.anchor = this.f.ground(this.me.position().add(away.scale(20.0)));
        this.yaw = (float) (Mth.atan2(-away.z, -away.x) * Mth.RAD_TO_DEG) - 90.0f;
        this.f.sound(ModSounds.TROOP_HORN_RETREAT.get(), 2.5f, 1.0f);
        long until = level.getGameTime() + 220;
        int i = 0;
        for (RealmWarriorEntity man : this.men) {
            if (man.fighter() != null && man.role() != WarriorRole.BERSERKER) {
                double a = i++ * 2.4;
                Vec3 at = this.f.ground(this.anchor.add(Math.cos(a) * Math.sqrt(i) * 1.1, 0.0, Math.sin(a) * Math.sqrt(i) * 1.1));
                man.fighter().order(new TroopOrder(TroopOrder.Kind.RETREAT, at, this.yaw, until, false));
            }
        }
        this.f.order(new TroopOrder(TroopOrder.Kind.RETREAT, this.anchor, this.yaw, until, false));
    }

    /** Kein Feind mehr (oder kein Hauptmann mehr): Die Befehle gelten nicht länger. */
    void dismiss() {
        this.plan = Plan.NONE;
        this.ticks = 0;
        for (RealmWarriorEntity man : this.men) {
            if (man.fighter() != null) {
                man.fighter().order(null);
            }
        }
        this.f.order(null);
        if (this.me.getTarget() == null) {
            this.tries = 0;
            this.strength = 0;
            this.wide = false;
        }
    }
}
