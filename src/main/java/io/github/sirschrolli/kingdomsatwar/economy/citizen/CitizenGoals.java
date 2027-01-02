package io.github.sirschrolli.kingdomsatwar.economy.citizen;

import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Tagesabläufe der Bürger: schlafen, arbeiten, Kunden bedienen, sich nach der Arbeit am Banner treffen und in der Siedlung
 * bleiben. Seit 1.0 Beta 13 wie in den Dörfern: morgens zur Arbeit, am Nachmittag Feierabend (nur der Baumeister baut bis zum
 * Abend), dann trifft man sich am Banner, abends geht es heim ins eigene Haus, und nachts wird geschlafen.
 */
final class CitizenGoals {
    private CitizenGoals() {}

    /** Tageszeit (0 = Sonnenaufgang … 24000). */
    static long time(CitizenEntity citizen) {
        return Math.floorMod(citizen.level().getOverworldClockTime(), 24000L);
    }

    /** Feierabend dieses Bürgers: der Baumeister am Abend, alle anderen am Nachmittag. */
    static long workUntil(CitizenEntity citizen) {
        if (citizen.getProfession() == io.github.sirschrolli.kingdomsatwar.economy.town.Profession.BUILDER) {
            return CitizenEntity.BUILDER_UNTIL;
        }
        // an einem Festtag wird nur am Vormittag gearbeitet, dann gehen alle zum Fest am Banner (seit 2.0)
        return io.github.sirschrolli.kingdomsatwar.festival.Festivals.active(citizen.level()) != null ? Math.min(FESTIVE, CitizenEntity.WORK_UNTIL) : CitizenEntity.WORK_UNTIL;
    }

    /** Bis wann an einem Festtag gearbeitet wird: halb zwölf. */
    private static final long FESTIVE = 5500L;

    /** Arbeitszeit: vom Morgen bis zum Feierabend. */
    static boolean workHours(CitizenEntity citizen) {
        long t = time(citizen);
        return t >= CitizenEntity.WORK_FROM && t < workUntil(citizen);
    }

    /** Nach der Arbeit, bevor es heimgeht: Treffen am Banner. */
    static boolean gatherHours(CitizenEntity citizen) {
        long t = time(citizen);
        return t >= workUntil(citizen) && t < CitizenEntity.HOME_FROM;
    }

    /** Heimweg und Schlafenszeit (geschlafen wird ab {@link CitizenEntity#SLEEP_FROM}). */
    static boolean bedtime(CitizenEntity citizen) {
        long t = time(citizen);
        return t >= CitizenEntity.HOME_FROM && t < CitizenEntity.WAKE;
    }

    // =====================================================================================
    // Schlafen
    // =====================================================================================

    /** Abends ins eigene Bett, morgens wieder auf. Wer (noch) kein Bett hat, bleibt nachts am Lager beim Banner. */
    static final class Sleep extends Goal {
        /** So lange (Ticks) darf er ohne Vorankommen zum Bett unterwegs sein, dann geht er – ungesehen – gleich hinein. */
        private static final int STUCK = 600;
        private final CitizenEntity citizen;
        private int repath;
        private int stuck;
        private double best;

        Sleep(CitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return bedtime(this.citizen) && !this.watches() && this.target() != null;
        }

        @Override
        public boolean canContinueToUse() {
            return bedtime(this.citizen) && !this.watches() && this.target() != null;
        }

        /** Heute Nacht gibt es etwas zu sehen (ein Zug oder das Feuerwerk zur Krönung): Da geht keiner ins Bett. */
        private boolean watches() {
            return io.github.sirschrolli.kingdomsatwar.war.honour.Triumph.spot(this.citizen) != null && !this.citizen.isSleeping();
        }

        /** Das Bett (Kopfende) oder – ohne Bett – ein Platz am Lagerfeuer beim Banner. */
        private @Nullable BlockPos target() {
            BlockPos bed = this.citizen.getBed();
            // (steht sein Haus gerade nicht in der geladenen Welt, lädt er sie nicht deswegen nach, sondern bleibt beim Banner)
            if (bed != null && this.citizen.level().isLoaded(bed)) {
                BlockState state = this.citizen.level().getBlockState(bed);
                if (state.getBlock() instanceof BedBlock) {
                    return bed;
                }
            }
            Town town = this.citizen.town();
            return town != null && town.hasBanner() && this.citizen.level().isLoaded(town.banner()) ? town.banner() : null;
        }

        @Override
        public void start() {
            this.repath = 0;
            this.stuck = 0;
            this.best = Double.MAX_VALUE;
            this.citizen.setWorking(false);
        }

        @Override
        public void tick() {
            BlockPos target = this.target();
            if (target == null || this.citizen.isSleeping()) {
                return;
            }
            boolean bed = this.citizen.level().getBlockState(target).getBlock() instanceof BedBlock;
            double dist = this.citizen.position().distanceToSqr(Vec3.atCenterOf(target));
            if (bed && dist < 2.6 * 2.6) {
                // daheim: bis zur Schlafenszeit steht er am Bett, dann legt er sich hin (unter dem Blutmond bleibt er wach stehen)
                this.citizen.getNavigation().stop();
                if (time(this.citizen) >= CitizenEntity.SLEEP_FROM && !this.citizen.level().getBlockState(target).getValue(BedBlock.OCCUPIED)
                        && !io.github.sirschrolli.kingdomsatwar.sky.BloodMoon.sleepless(this.citizen.level())) {
                    this.citizen.startSleeping(target);
                }
                return;
            }
            if (!bed && dist < 5 * 5) {
                this.citizen.getNavigation().stop();
                return;
            }
            // seit 1.0 Beta 13: um Mitternacht noch unterwegs – oder kommt er eine halbe Minute nicht voran (an einer Kante hängen
            // geblieben), und es sieht niemand zu? Dann kommt er gleich ins Bett (ohne Bett an seinen Platz beim Banner)
            double d = Math.sqrt(dist);
            if (d < this.best - 0.5) {
                this.best = d;
                this.stuck = 0;
            } else {
                this.stuck++;
            }
            if (io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals.allowShortcuts
                    && (time(this.citizen) >= io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals.LATE
                    || this.stuck > STUCK && !io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals.seen(this.citizen,
                            Vec3.atBottomCenterOf(target)))) {
                this.arrive(target, bed);
                return;
            }
            if (--this.repath <= 0) {
                this.repath = 40;
                this.citizen.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 0.75);
            }
        }

        /** Gleich ins Bett (unter dem Blutmond oder wenn es belegt ist: daneben) – ohne Bett auf einen freien Platz beim Banner. */
        private void arrive(BlockPos target, boolean bed) {
            this.citizen.getNavigation().stop();
            this.stuck = 0;
            this.best = Double.MAX_VALUE;
            net.minecraft.world.level.Level level = this.citizen.level();
            if (bed) {
                BlockState state = level.getBlockState(target);
                if (time(this.citizen) >= CitizenEntity.SLEEP_FROM && !state.getValue(BedBlock.OCCUPIED)
                        && !io.github.sirschrolli.kingdomsatwar.sky.BloodMoon.sleepless(level)) {
                    this.citizen.startSleeping(target);
                    return;
                }
                Vec3 spot = BedBlock.findStandUpPosition(this.citizen.getType(), level, target, state.getValue(BedBlock.FACING),
                        this.citizen.getYRot()).orElse(Vec3.atBottomCenterOf(target.above()));
                this.citizen.teleportTo(spot.x, spot.y, spot.z);
                return;
            }
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                BlockPos spot = Jobs.standingSpot(server, target);
                if (spot != null) {
                    this.citizen.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
                }
            }
        }

        @Override
        public void stop() {
            if (this.citizen.isSleeping()) {
                this.citizen.stopSleeping();
            }
        }
    }

    // =====================================================================================
    // Kunden bedienen
    // =====================================================================================

    /** Solange ein Spieler mit dem Bürger handelt, bleibt er stehen und schaut ihn an. */
    static final class Serve extends Goal {
        private final CitizenEntity citizen;

        Serve(CitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.citizen.getCustomer() != null && !this.citizen.isSleeping();
        }

        @Override
        public void start() {
            this.citizen.getNavigation().stop();
        }

        @Override
        public void tick() {
            Player customer = this.citizen.getCustomer();
            if (customer != null) {
                this.citizen.getLookControl().setLookAt(customer, 30.0f, 30.0f);
            }
        }
    }

    // =====================================================================================
    // Arbeiten
    // =====================================================================================

    /** Tagsüber die Arbeit des Berufs (siehe {@link Jobs}). */
    static final class Work extends Goal {
        private final CitizenEntity citizen;
        private Jobs.@Nullable Job job;
        private float pace = 1.0f;
        private float credit;
        private int repace;

        Work(CitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private Jobs.Job job() {
            if (this.job == null || this.job.profession() != this.citizen.getProfession()) {
                this.job = Jobs.create(this.citizen);
            }
            return this.job;
        }

        @Override
        public boolean canUse() {
            // wer hungrig ist, arbeitet nicht (siehe CitizenEntity.mealTick) – nur der Bauer erntet weiter, und der Baumeister baut langsamer
            return workHours(this.citizen) && !this.citizen.isSleeping() && !this.citizen.tooHungry() && this.citizen.town() != null
                    && this.citizen.restTicks() <= 0 && this.job().canStart();
        }

        @Override
        public boolean canContinueToUse() {
            return workHours(this.citizen) && !this.citizen.isSleeping() && !this.citizen.tooHungry() && this.citizen.restTicks() <= 0 && this.job().running();
        }

        @Override
        public void start() {
            this.citizen.onJob = true;
            this.citizen.setIdle(Idle.NONE);
            this.job().start();
        }

        /**
         * Seit 1.0 Beta 17 geht die Arbeit mal schneller, mal langsamer von der Hand ({@link TownLife#pace}: gutes Werkzeug vom Schmied,
         * die Stimmung in der Siedlung): Bei Tempo 1,2 tut er jeden fünften Tick zwei Handgriffe, bei 0,8 jeden fünften keinen.
         */
        @Override
        public void tick() {
            if (--this.repace <= 0) {
                this.repace = 100;
                Town town = this.citizen.town();
                this.pace = town != null && this.citizen.level() instanceof net.minecraft.server.level.ServerLevel level
                        ? TownLife.pace(level, town, this.citizen.getProfession()) : 1.0f;
                if (this.citizen.isHungry() && this.citizen.getProfession() == io.github.sirschrolli.kingdomsatwar.economy.town.Profession.BUILDER) {
                    this.pace *= CitizenEntity.HUNGRY_PACE; // mit leerem Magen baut er weiter, nur langsamer
                }
            }
            this.credit = Math.min(2.0f, this.credit + this.pace);
            // (ein Hauch weniger als eins: Mit Tempo 1 darf durch das Runden nie ein Tick ausfallen)
            while (this.credit >= 0.999f && this.job().running()) {
                this.credit -= 1.0f;
                this.job().tick();
            }
        }

        @Override
        public void stop() {
            this.citizen.onJob = false;
            this.job().stop();
            this.citizen.setWorking(false);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    // =====================================================================================
    // In der Siedlung bleiben
    // =====================================================================================

    /** Wer sich zu weit vom Banner entfernt hat, geht zurück in die Siedlung. */
    static final class StayInTown extends Goal {
        private final CitizenEntity citizen;

        StayInTown(CitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Town town = this.citizen.town();
            if (town == null || !town.hasBanner() || this.citizen.tickCount % 40 != 0) {
                return false;
            }
            double r = town.radius() * 0.9;
            return this.citizen.distanceToSqr(Vec3.atCenterOf(town.banner())) > r * r;
        }

        @Override
        public void start() {
            Town town = this.citizen.town();
            if (town != null) {
                BlockPos banner = town.banner();
                this.citizen.getNavigation().moveTo(banner.getX() + 0.5, banner.getY(), banner.getZ() + 0.5, 0.8);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return !this.citizen.getNavigation().isDone();
        }
    }

    // =====================================================================================
    // Unter Dach und in Sicherheit (seit 1.0 Beta 17)
    // =====================================================================================

    /** Ein Platz neben dem eigenen Bett ({@code null}: Er hat keins, oder es ist fort oder zugestellt). */
    static @Nullable BlockPos bedside(CitizenEntity citizen) {
        BlockPos bed = citizen.getBed();
        if (bed == null || !citizen.level().isLoaded(bed)) {
            return null;
        }
        BlockState state = citizen.level().getBlockState(bed);
        if (!(state.getBlock() instanceof BedBlock)) {
            return null;
        }
        return BedBlock.findStandUpPosition(citizen.getType(), citizen.level(), bed, state.getValue(BedBlock.FACING), citizen.getYRot())
                .map(BlockPos::containing).orElse(null);
    }

    /** Ist er daheim unter Dach (ein paar Schritte vom eigenen Bett)? */
    static boolean atHome(CitizenEntity citizen) {
        BlockPos bed = citizen.getBed();
        return bed != null && citizen.position().distanceToSqr(Vec3.atBottomCenterOf(bed)) < 5.0 * 5.0 && !citizen.level().canSeeSky(citizen.blockPosition());
    }

    /**
     * Vor Monstern läuft er davon – aber nicht aus dem Haus (seit 1.0 Beta 17): Sah ein Schlafender durchs Fenster einen Zombie, stand er
     * auf und lief hinaus in die Nacht. Wer im Bett liegt oder nachts und bei Alarm daheim ist, bleibt jetzt drinnen; erst wenn das Monster
     * im Haus steht, sucht er das Weite. Und wer bei der Arbeit ist, lässt sich nicht mehr von jedem Ungeheuer verjagen, das irgendwo am
     * Waldrand steht: erst, wenn es nahe kommt oder es auf ihn abgesehen hat (sonst käme der Baumeister kaum zum Bauen).
     */
    static final class Flee extends net.minecraft.world.entity.ai.goal.AvoidEntityGoal<net.minecraft.world.entity.monster.Monster> {
        private static final double IN_THE_HOUSE = 3.5;
        /** So nah darf ein Ungeheuer einem Arbeitenden kommen (ein Kriecher etwas weniger nah). */
        private static final double AT_WORK = 5.0;
        private static final double CREEPING = 7.5;
        private final CitizenEntity citizen;

        Flee(CitizenEntity citizen) {
            super(citizen, net.minecraft.world.entity.monster.Monster.class, 10.0f, 1.0, 1.3);
            this.citizen = citizen;
        }

        @Override
        public boolean canUse() {
            if (this.citizen.rebelState() != 0 || this.citizen.isSleeping() || !super.canUse()) {
                return false;
            }
            if (this.toAvoid != null && this.citizen.onJob && workHours(this.citizen) && this.toAvoid.getTarget() != this.citizen) {
                double near = this.toAvoid instanceof net.minecraft.world.entity.monster.Creeper ? CREEPING : AT_WORK;
                if (this.toAvoid.distanceToSqr(this.citizen) > near * near) {
                    return false;
                }
            }
            boolean stay = atHome(this.citizen) && (bedtime(this.citizen) || this.citizen.level() instanceof net.minecraft.server.level.ServerLevel level
                    && this.citizen.town() instanceof Town town && TownLife.alarm(level, town));
            return !stay || this.toAvoid != null && this.toAvoid.distanceToSqr(this.citizen) < IN_THE_HOUSE * IN_THE_HOUSE;
        }
    }

    /**
     * Alarm (siehe {@link TownLife#alarm}): Alle lassen die Arbeit liegen und laufen heim an ihr Bett – wer keins hat, zum Banner. Dort
     * bleiben sie, bis die Luft rein ist. Der Bergmann bleibt unten in seiner Mine, dort ist er sicher.
     */
    static final class Hide extends Goal {
        private final CitizenEntity citizen;
        private @Nullable BlockPos spot;
        private int repath;

        Hide(CitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        private boolean wanted() {
            Town town = this.citizen.town();
            return town != null && this.citizen.level() instanceof net.minecraft.server.level.ServerLevel level
                    && (TownLife.alarm(level, town) || this.citizen.restTicks() > 0) && !this.citizen.isSleeping() && this.citizen.rebelState() == 0 && this.citizen.getCustomer() == null && !bedtime(this.citizen);
        }

        @Override
        public boolean canUse() {
            return this.wanted();
        }

        @Override
        public boolean canContinueToUse() {
            return this.wanted();
        }

        @Override
        public void start() {
            this.repath = 0;
            this.citizen.setWorking(false);
            this.spot = null;
            Town town = this.citizen.town();
            BlockPos work = this.citizen.getWork();
            boolean below = work != null && this.citizen.getProfession() == io.github.sirschrolli.kingdomsatwar.economy.town.Profession.MINER
                    && this.citizen.getY() < work.getY() - 3;
            if (!below && town != null) {
                this.spot = bedside(this.citizen);
                if (this.spot == null && town.hasBanner()) {
                    this.spot = town.banner();
                }
            }
        }

        @Override
        public void tick() {
            if (this.spot == null) {
                return;
            }
            if (this.citizen.position().distanceToSqr(Vec3.atBottomCenterOf(this.spot)) < 1.6 * 1.6) {
                this.citizen.getNavigation().stop();
            } else if (--this.repath <= 0) {
                this.repath = 30;
                this.citizen.getNavigation().moveTo(this.spot.getX() + 0.5, this.spot.getY(), this.spot.getZ() + 0.5, 1.15);
            }
        }

        @Override
        public void stop() {
            this.spot = null;
            this.citizen.getNavigation().stop();
        }
    }

    // =====================================================================================
    // Nach der Arbeit: Treffen am Banner
    // =====================================================================================

    /**
     * Seit 1.0 Beta 13: Nach der Arbeit (am Nachmittag, bis es heimgeht) treffen sich die Bürger am Banner der Siedlung – wie die
     * Dorfbewohner auf ihrem Platz: Jeder sucht sich einen Platz ein paar Schritte vom Banner, bleibt eine Weile stehen, schaut
     * den anderen zu und wechselt dann den Platz. Seit 1.0 Beta 17 zieht es manche in die Taverne, und wenn es regnet, gehen alle unter
     * Dach: in die Taverne oder heim.
     */
    static final class Gather extends Goal {
        private final CitizenEntity citizen;
        private @Nullable BlockPos spot;
        private int linger;
        private int repath;

        Gather(CitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean wanted() {
            return gatherHours(this.citizen) && !this.citizen.isSleeping() && this.citizen.getCustomer() == null && this.citizen.rebelState() == 0;
        }

        @Override
        public boolean canUse() {
            if (!this.wanted() || this.citizen.getRandom().nextInt(20) != 0) {
                return false;
            }
            this.spot = this.pick();
            return this.spot != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.spot != null && this.wanted();
        }

        @Override
        public void start() {
            this.linger = 0;
            this.repath = 0;
            this.citizen.setWorking(false);
            this.sitDown();
        }

        /** Seit 2.0: Mancher setzt sich lieber – in der Taverne oder auf eine Bank im Freien (nicht in fremden Stuben). */
        private void sitDown() {
            Town town = this.citizen.town();
            if (town == null || !town.hasBanner() || this.citizen.getRandom().nextInt(5) < 2) {
                return;
            }
            net.minecraft.world.level.Level level = this.citizen.level();
            boolean rain = this.raining();
            net.minecraft.world.level.levelgen.structure.BoundingBox tavern = null;
            for (Town.Building b : town.buildings()) {
                if (b.type() == io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.TAVERN) {
                    tavern = b.bounds();
                }
            }
            // seit 2.0: Wer schon in den Hängenden Gärten ist, sitzt dort zwischen den Blumen
            if (!rain && io.github.sirschrolli.kingdomsatwar.gardens.GardenSites.inside(town, this.citizen.position())) {
                this.citizen.seating().choose(io.github.sirschrolli.kingdomsatwar.gardens.GardenSites.benches(town), level::isLoaded);
                return;
            }
            if (this.spot != null && io.github.sirschrolli.kingdomsatwar.gardens.GardenSites.inside(town, Vec3.atBottomCenterOf(this.spot))) {
                return;                                                                        // (er ist auf dem Weg dorthin)
            }
            if (tavern != null && (rain || this.citizen.getRandom().nextInt(3) > 0) && this.citizen.seating().choose(tavern, pos -> true)) {
                return;
            }
            if (!rain) {
                BlockPos banner = town.banner();
                this.citizen.seating().choose(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(banner.offset(-14, -3, -14), banner.offset(14, 4, 14)),
                        pos -> level.canSeeSky(pos.above()));
            }
        }

        @Override
        public void tick() {
            if (this.spot == null || this.citizen.seating().tick()) {
                return;
            }
            Vec3 at = Vec3.atBottomCenterOf(this.spot);
            if (this.citizen.position().distanceToSqr(at) > 1.5 * 1.5) {
                Town home = this.citizen.town();
                if (home != null) {
                    at = Vec3.atBottomCenterOf(io.github.sirschrolli.kingdomsatwar.gardens.GardenSites.way(home, this.citizen.position(), this.spot));
                }
                if (--this.repath <= 0 || this.citizen.getNavigation().isDone()) {
                    this.repath = 40;
                    this.citizen.getNavigation().moveTo(at.x, at.y, at.z, 0.55);
                }
                return;
            }
            this.citizen.getNavigation().stop();
            // nach einer Weile ein anderer Platz (und gleich, wenn es zu regnen anfängt und er draußen steht)
            if (++this.linger > 300 + this.citizen.getRandom().nextInt(300)
                    || this.linger % 40 == 0 && this.raining() && this.citizen.level().canSeeSky(this.spot)) {
                this.linger = 0;
                BlockPos next = this.pick();
                if (next != null) {
                    this.spot = next;
                }
                this.sitDown();
            }
        }

        @Override
        public void stop() {
            this.citizen.seating().rise();
            this.spot = null;
            this.citizen.getNavigation().stop();
        }

        /** Regnet (oder schneit) es in der Siedlung? */
        private boolean raining() {
            Town town = this.citizen.town();
            net.minecraft.world.level.Level level = this.citizen.level();
            return town != null && level.isRaining() && level.isLoaded(town.banner()) && level.getBiome(town.banner()).value().hasPrecipitation();
        }

        /** Ein Platz unter dem Dach einer Taverne ({@code null}: Es gibt keine). */
        private @Nullable BlockPos tavern(Town town) {
            net.minecraft.world.level.Level level = this.citizen.level();
            for (Town.Building b : town.buildings()) {
                if (b.type() != io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.TAVERN) {
                    continue;
                }
                net.minecraft.world.level.levelgen.structure.BoundingBox box = b.bounds();
                for (int attempt = 0; attempt < 24; attempt++) {
                    BlockPos p = new BlockPos(box.minX() + this.citizen.getRandom().nextInt(box.getXSpan()), b.origin().getY() + 1,
                            box.minZ() + this.citizen.getRandom().nextInt(box.getZSpan()));
                    if (level.isLoaded(p) && !level.canSeeSky(p)
                            && io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals.standable(level, p)) {
                        return p;
                    }
                }
            }
            return null;
        }

        /** Ein Platz drei bis sieben Schritte vom Banner, auf dem man stehen kann – bei Regen (und manchmal auch so) einer unter Dach. */
        private @Nullable BlockPos pick() {
            Town town = this.citizen.town();
            if (town == null || !town.hasBanner()) {
                return null;
            }
            boolean rain = this.raining();
            if (rain || this.citizen.getRandom().nextInt(4) == 0) {
                BlockPos dry = this.tavern(town);
                if (dry == null && rain) {
                    dry = bedside(this.citizen);
                }
                if (dry != null) {
                    return dry;
                }
            }
            BlockPos banner = town.banner();
            net.minecraft.world.level.Level level = this.citizen.level();
            // ein Spaziergang durch die Hängenden Gärten
            BlockPos bed = !rain && this.citizen.getRandom().nextInt(5) < 3 ? io.github.sirschrolli.kingdomsatwar.gardens.GardenSites.stroll(town, this.citizen.getRandom()) : null;
            if (bed != null && level.isLoaded(bed) && io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals.standable(level, bed)) {
                return bed;
            }
            for (int attempt = 0; attempt < 16; attempt++) {
                double angle = this.citizen.getRandom().nextDouble() * Math.PI * 2.0;
                double r = 3.0 + this.citizen.getRandom().nextDouble() * 4.0;
                BlockPos p = BlockPos.containing(banner.getX() + 0.5 + Math.cos(angle) * r, banner.getY(), banner.getZ() + 0.5 + Math.sin(angle) * r);
                for (int dy : new int[] {0, 1, -1, 2, -2}) {
                    BlockPos q = p.above(dy);
                    if (level.isLoaded(q) && io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals.standable(level, q)) {
                        return q.immutable();
                    }
                }
            }
            return null;
        }
    }
}
