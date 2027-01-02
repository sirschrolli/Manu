package io.github.sirschrolli.kingdomsatwar.economy.citizen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.economy.town.Upkeep;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Seit 1.0 Beta 15 (beim Testen gewünscht: „Auch wenn man das Spiel verlässt, soll der Baumeister etc. weiterarbeiten“; auf
 * Nachfrage: beim Zurückkommen nachholen, nach Spielzeit): Ist niemand in der Nähe, wird eine Siedlung nicht geladen und steht
 * in Minecraft still. Kommt jemand zurück, holt sie nach, was in der verpassten Arbeitszeit geschafft worden wäre:
 * <ul>
 * <li>der Baumeister baut an der ältesten Baustelle weiter – Schritt für Schritt nach dem Plan, mit den Baustoffen, die er bei
 * sich hat, und denen aus dem Lager (fehlt etwas, wartet die Baustelle darauf wie sonst auch); Großbaustellen wachsen nur,
 * solange jemand da ist;</li>
 * <li>Bauer, Holzfäller und Bergmann legen ihre Ausbeute in die Truhe ihrer Werkstatt (ist die voll, ins Lager) – seit 1.0 Beta 17
 * gleich ins Lager, was dort dringend fehlt (Baustoffe der Baustelle, Essen); der Schmied schmilzt Erz.</li>
 * </ul>
 * Gezählt wird nur die Arbeitszeit (der Baumeister bis zum Abend, die anderen bis zum Nachmittag), höchstens zwei Arbeitstage,
 * und etwas langsamer als vor Ort. Solange das Spiel aus ist, vergeht keine Zeit (wie in Minecraft) – dafür wird nichts
 * nachgeholt. Und wer da war, als die Zeit sprang (Schlafen, Zeitbefehle), hat nichts verpasst.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class CatchUp {
    /** So lange (Uhr der Welt, Ticks) muss eine Siedlung fort gewesen sein, damit nachgeholt wird (eine Minute). */
    public static final long GAP = 1200;
    /** Höchstens so viele Arbeitstage werden nachgeholt. */
    public static final int MAX_DAYS = 2;
    /**
     * Gesetzte Blöcke je Arbeitstick und Baumeister – etwa halb so schnell wie vor Ort (dort setzt er rund 0,15 Blöcke je Tick:
     * ein Wohnhaus mit gut 400 Blöcken in etwa 2800 Ticks); Schritte, an denen nichts zu tun ist, zählen nicht.
     */
    public static final double BUILD_RATE = 0.08;
    /** Erst ab so langer Abwesenheit (Ticks) gibt es eine Nachricht im Chat (kurze Wege bleiben still). */
    static final long TELL_FROM = 6000;
    /** Je so viele Arbeitsticks ein Fund des Bergmanns … */
    public static final int MINE_TICKS = 220;
    /** … und ein gefällter Baum des Holzfällers. */
    public static final int TREE_TICKS = 1700;
    /** Ernten je Pflanze an einem ganzen Arbeitstag (so schnell reifen die Felder etwa). */
    public static final double HARVESTS_PER_DAY = 0.5;
    /** Alle so viele Ticks wird nachgesehen. */
    private static final int CHECK = 40;
    /** War die Siedlung beim letzten Nachsehen (höchstens so viele Ticks zuvor) geladen, war sie die ganze Zeit da. */
    private static final int PRESENT = 100;
    /** So lange wartet das Nachholen höchstens darauf, dass die Baustelle und alle Bewohner geladen sind. */
    private static final int WAIT = 600;
    /** So oft wird die Uhrzeit der Siedlungen zum Speichern vorgemerkt. */
    private static final int SAVE = 400;
    /** So viele Einheiten eines Baustoffs nimmt der Baumeister auf einmal aus dem Lager (den Rest trägt er danach bei sich). */
    private static final int BATCH = 32;

    /** Wann (Spielticks) eine Siedlung zuletzt geladen war – nur im Speicher, nach einem Neustart zählt die gespeicherte Uhrzeit. */
    private static final Map<UUID, Long> SEEN = new HashMap<>();
    /** Seit wann auf das Laden von Baustelle und Bewohnern gewartet wird. */
    private static final Map<UUID, Long> WAITING = new HashMap<>();
    /** Wie oft seit dem Start etwas nachgeholt wurde (für Tests). */
    private static int runs;

    private CatchUp() {}

    /** Was nachgeholt wurde: Bauschritte und Gegenstände (geerntet, Holz, Erz). */
    public record Result(int built, int harvest, int wood, int ore) {
        public static final Result NONE = new Result(0, 0, 0, 0);

        public int items() {
            return this.harvest + this.wood + this.ore;
        }

        public boolean any() {
            return this.built > 0 || this.items() > 0;
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % CHECK != 0) {
            return;
        }
        long now = level.getOverworldClockTime();
        long tick = level.getGameTime();
        Towns towns = Towns.of(level.getServer());
        boolean changed = false;
        for (Town town : towns.all()) {
            if (!town.hasBanner() || !town.dimension().equals(level.dimension()) || !level.isPositionEntityTicking(town.banner())) {
                continue;
            }
            Long seen = SEEN.get(town.id());
            long last = town.lastActive();
            if ((seen == null || tick - seen > PRESENT) && last > 0 && now - last > GAP
                    && level.getBlockState(town.banner()).getBlock() instanceof TownBannerBlock) {
                if (!ready(level, town) && waiting(town.id(), tick)) {
                    continue; // noch nicht alles geladen (die Welt lädt Stück für Stück): beim nächsten Mal
                }
                run(level, town, last, now);
            }
            SEEN.put(town.id(), tick);
            WAITING.remove(town.id());
            changed |= guard(level, town, tick);
            if (last != now) {
                town.setLastActive(now);
                changed = true;
            }
        }
        if (changed && tick % SAVE == 0) {
            towns.save(level.getServer());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SEEN.clear();
        WAITING.clear();
        PACE.clear();
    }

    // ------------------------------------------------------------------ die Sicherung

    /** Wie weit die Baustelle war, als sie zuletzt vorankam, und wann (Spielticks) das war. */
    private record Pace(Town.Project project, int progress, long since) {}

    private static final Map<UUID, Pace> PACE = new HashMap<>();
    /** So lange (Ticks) darf eine Baustelle bei der Arbeit stillstehen, obwohl Baumeister und Baustoffe da sind. */
    static final int STANDSTILL = 400;
    /** Wie oft die Sicherung seit dem Start eingegriffen hat (für Tests). */
    private static int rescues;

    /** Für Tests: wie oft die Sicherung eingegriffen hat. */
    public static int rescues() {
        return rescues;
    }

    /**
     * Die Sicherung (seit 1.0 Beta 17, beim Testen gewünscht: Die Bauarbeiter sollen zuverlässig arbeiten): Kommt die Baustelle während der
     * Arbeitszeit zwanzig Sekunden lang nicht voran, obwohl ein Baumeister da ist und die Baustoffe im Lager liegen, wächst sie trotzdem
     * weiter – mit denselben Baustoffen und etwa halb so schnell wie sonst –, ganz gleich, was den Baumeister gerade aufhält. Fehlt etwas, ist
     * Nacht oder Alarm, wartet sie wie immer.
     */
    private static boolean guard(ServerLevel level, Town town, long tick) {
        Town.Project project = town.projects().isEmpty() ? null : town.projects().getFirst();
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        if (project == null || project.sectioned() || time < CitizenEntity.WORK_FROM + 200 || time > CitizenEntity.BUILDER_UNTIL - 100
                || TownLife.alarm(level, town)) {
            PACE.remove(town.id());
            return false;
        }
        int progress = project.whole().progress();
        Pace pace = PACE.get(town.id());
        if (pace == null || pace.project() != project || pace.progress() != progress || tick < pace.since()) {
            PACE.put(town.id(), new Pace(project, progress, tick));
            return false;
        }
        if (tick - pace.since() < STANDSTILL) {
            return false;
        }
        PACE.put(town.id(), new Pace(project, progress, tick)); // greift frühestens nach der nächsten Frist wieder ein
        List<CitizenEntity> builders = new ArrayList<>();
        for (Town.Resident r : town.residents()) {
            if (r.profession() == Profession.BUILDER && level.getEntity(r.entity()) instanceof CitizenEntity c && c.isAlive() && !c.isSleeping()
                    && c.rebelState() == 0 && c.getCustomer() == null) {
                builders.add(c);
            }
        }
        if (builders.isEmpty() || !supplied(level, town, project, builders)) {
            return false;
        }
        Material waiting = project.waiting;
        Item waitingItem = project.waitingItem;
        BlockPos at = project.whole().steps().get(Math.min(progress, project.whole().steps().size() - 1)).pos();
        int built = build(level, town, builders, Math.round(STANDSTILL * BUILD_RATE));
        // (geht dabei etwas aus, meldet es der Baumeister selbst, wenn er das nächste Mal am Lager steht)
        project.waiting = waiting;
        project.waitingItem = waitingItem;
        if (built <= 0) {
            return false;
        }
        rescues++;
        CitizenEntity first = builders.getFirst();
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 8, 1.2, 0.4, 1.2, 0.01);
        level.playSound(null, at, net.minecraft.sounds.SoundEvents.WOOD_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 0.8f);
        KingdomsAtWar.LOGGER.info("[Siedlung] {}: Die Baustelle {} stand still bei Schritt {} ({}) – {} Schritte nachgeholt; Baumeister bei {}, {}",
                town.name(), project.type.id(), progress, at.toShortString(), built, first.blockPosition().toShortString(), first.idle());
        return true;
    }

    /** Ist für den nächsten Schritt alles da – beim Baumeister oder im Lager? */
    private static boolean supplied(ServerLevel level, Town town, Town.Project project, List<CitizenEntity> builders) {
        List<Blueprint.Step> steps = project.whole().steps();
        for (int i = project.whole().progress(); i < steps.size(); i++) {
            Blueprint.Step step = steps.get(i);
            if (!level.isLoaded(step.pos())) {
                return false;
            }
            if (!project.needsWork(level, step)) {
                continue;
            }
            if (project.kind().tearsDown()) {
                return true;
            }
            Material need = Town.Project.cost(project, step);
            Item precious = Town.Project.precious(project, step);
            boolean material = need == null || TownStorage.counts(level, town)[need.ordinal()] > 0 || builders.stream().anyMatch(c -> c.stock(need) > 0);
            return material && (precious == null || TownStorage.count(level, town, precious) > 0
                    || builders.stream().anyMatch(c -> c.carried().countItem(precious) > 0));
        }
        return true; // nur noch der Abschluss fehlt
    }

    /** Für Tests: als wäre die Siedlung gerade erst wieder geladen worden (etwa nach einem Neustart). */
    public static void forget(Town town) {
        SEEN.remove(town.id());
        WAITING.remove(town.id());
    }

    /** Für Tests: wie oft seit dem Start etwas nachgeholt wurde. */
    public static int runs() {
        return runs;
    }

    /** Sind die älteste Baustelle und alle Bewohner geladen? */
    private static boolean ready(ServerLevel level, Town town) {
        for (Town.Resident r : town.residents()) {
            if (!(level.getEntity(r.entity()) instanceof CitizenEntity)) {
                return false;
            }
        }
        if (town.projects().isEmpty()) {
            return true;
        }
        BoundingBox b = town.projects().getFirst().bounds();
        return level.isLoaded(new BlockPos(b.minX(), b.minY(), b.minZ())) && level.isLoaded(new BlockPos(b.maxX(), b.minY(), b.maxZ()))
                && level.isLoaded(new BlockPos(b.minX(), b.minY(), b.maxZ())) && level.isLoaded(new BlockPos(b.maxX(), b.minY(), b.minZ()));
    }

    /** {@code true}, solange noch gewartet werden soll. */
    private static boolean waiting(UUID town, long tick) {
        Long since = WAITING.putIfAbsent(town, tick);
        return since == null || tick - since < WAIT;
    }

    /**
     * Arbeitsticks zwischen zwei Zeitpunkten der Uhr in den täglichen Arbeitsstunden {@code [start, end)} – höchstens
     * {@link #MAX_DAYS} Arbeitstage.
     */
    public static long workTicks(long from, long to, long start, long end) {
        long limit = MAX_DAYS * (end - start);
        long total = 0;
        for (long day = Math.floorDiv(from, 24000L); day <= Math.floorDiv(to, 24000L) && total < limit; day++) {
            long a = Math.max(from, day * 24000L + start);
            long b = Math.min(to, day * 24000L + end);
            if (b > a) {
                total += b - a;
            }
        }
        return Math.min(total, limit);
    }

    /** Holt die Arbeit zwischen {@code from} und {@code to} (Uhr der Welt) nach. */
    public static Result run(ServerLevel level, Town town, long from, long to) {
        if (to <= from) {
            return Result.NONE;
        }
        List<CitizenEntity> present = new ArrayList<>();
        for (Town.Resident r : town.residents()) {
            if (level.getEntity(r.entity()) instanceof CitizenEntity citizen && citizen.isAlive() && !citizen.isRebel()) {
                present.add(citizen);
            }
        }
        // seit 1.0 Beta 17 wie vor Ort: Wer hungert, hat nichts geschafft (nur Bauer und Baumeister), mit guter Laune geht es schneller; und erst kommt,
        // was gesammelt wurde – was die Baustelle braucht, gleich ins Lager –, dann baut der Baumeister damit weiter
        float spirit = TownLife.spirit(level, town);
        long gather = Math.round(workTicks(from, to, CitizenEntity.WORK_FROM, CitizenEntity.WORK_UNTIL) * spirit);
        int harvest = 0;
        int wood = 0;
        int ore = 0;
        for (CitizenEntity citizen : present) {
            if (citizen.getProfession() == Profession.FARMER) {
                harvest += farm(level, town, citizen, gather);
            }
        }
        for (CitizenEntity citizen : present) {
            if (citizen.isHungry()) {
                continue;
            }
            switch (citizen.getProfession()) {
                case LUMBERJACK -> wood += fell(level, town, citizen, gather);
                case MINER -> ore += mine(level, town, citizen, gather);
                default -> {
                }
            }
        }
        TownLife.forgetNeeds(town);
        for (CitizenEntity citizen : present) {
            if (citizen.getProfession() == Profession.SMITH && citizen.getWork() != null && !citizen.isHungry()) {
                smelt(level, town, gather);
            }
        }
        // (der Baumeister baut auch mit leerem Magen, nur langsamer – wie vor Ort)
        List<CitizenEntity> builders = present.stream().filter(c -> c.getProfession() == Profession.BUILDER).toList();
        double hands = builders.stream().mapToDouble(c -> c.isHungry() ? CitizenEntity.HUNGRY_PACE : 1.0).sum();
        int built = builders.isEmpty() ? 0 : build(level, town, builders,
                Math.round(workTicks(from, to, CitizenEntity.WORK_FROM, CitizenEntity.BUILDER_UNTIL) * spirit * BUILD_RATE * hands));
        TownLife.forgetNeeds(town);
        eat(level, town, (int) present.stream().filter(c -> !c.isHungry()).count(), from, to);
        Result result = new Result(built, harvest, wood, ore);
        if (result.any()) {
            runs++;
            Towns.of(level.getServer()).save(level.getServer());
            if (to - from >= TELL_FROM) {
                TownManager.tell(level, town, Component.translatable("message.kingdomsatwar.town.catch_up", Component.literal(town.name()),
                        result.built(), result.items()).withStyle(ChatFormatting.GOLD));
            }
            KingdomsAtWar.LOGGER.info("[Siedlung] {}: nach {} Ticks Abwesenheit nachgeholt – {} Bauschritte, {} Ernte, {} Holz, {} Erz",
                    town.name(), to - from, built, harvest, wood, ore);
        }
        return result;
    }

    /**
     * Wer gearbeitet hat, hat auch gegessen (seit 1.0 Beta 17 – vorher kam in der Zeit nur Essen dazu): eine Mahlzeit für jeden und jeden
     * ganzen Tag dazwischen, höchstens für so viele Tage, wie Arbeit nachgeholt wird. Für heute bleibt immer genug übrig: Niemand soll
     * heimkommen und lauter Hungrige vorfinden.
     */
    private static void eat(ServerLevel level, Town town, int eaters, long from, long to) {
        long days = Math.min(MAX_DAYS, Math.floorDiv(to, 24000L) - Math.floorDiv(from, 24000L) - 1);
        if (days <= 0 || eaters <= 0) {
            return;
        }
        int meals = TownLife.meal(town) * eaters;
        // (genommen werden ganze Stücke, das kann etwas mehr sein als verlangt – darum bleibt ein wenig mehr liegen als eine Mahlzeit für alle)
        int points = (int) Math.min(days * meals, TownFood.pantry(level, town) - meals - 10L);
        if (points > 0) {
            TownFood.take(level, town, points);
        }
    }

    // ------------------------------------------------------------------ Baumeister

    /** Der Baumeister baut weiter: höchstens {@code budget} Schritte, so weit die Baustoffe reichen. */
    static int build(ServerLevel level, Town town, List<CitizenEntity> builders, long budget) {
        int[] stock = new int[Material.values().length];
        int[] torn = new int[Material.values().length];
        int placed = 0;
        try {
            while (placed < budget && !town.projects().isEmpty()) {
                Town.Project project = town.projects().getFirst();
                if (project.sectioned()) {
                    break; // Großbaustellen wachsen nur, solange jemand da ist
                }
                Town.Work work = project.whole();
                List<Blueprint.Step> steps = work.steps();
                while (placed < budget && work.progress() < steps.size()) {
                    Blueprint.Step step = steps.get(work.progress());
                    if (!level.isLoaded(step.pos())) {
                        return placed;
                    }
                    if (!project.needsWork(level, step)) {
                        work.advance();
                        continue;
                    }
                    if (project.kind().tearsDown()) {
                        // seit 1.0 Beta 17: auch der Abriss geht weiter (die Hälfte der Baustoffe hebt er auf)
                        Material kept = Upkeep.tear(level, town, project, step, false);
                        if (kept != null && ++torn[kept.ordinal()] % 2 == 0) {
                            stock[kept.ordinal()]++;
                        }
                        work.advance();
                        placed++;
                        continue;
                    }
                    Material need = Town.Project.cost(project, step);
                    if (need != null && !use(level, town, builders, stock, need)) {
                        project.waiting = need;
                        return placed;
                    }
                    Item precious = Town.Project.precious(project, step);
                    if (precious != null && !usePrecious(level, town, builders, precious)) {
                        if (need != null) {
                            stock[need.ordinal()]++;
                        }
                        project.waitingItem = precious;
                        return placed;
                    }
                    Blueprint.apply(level, step);
                    work.advance();
                    placed++;
                }
                if (work.progress() < steps.size()) {
                    break;
                }
                project.waiting = null;
                project.waitingItem = null;
                TownManager.completeProject(level, town, project);
                if (!town.projects().isEmpty() && town.projects().getFirst() == project) {
                    break; // sicher ist sicher: nie zweimal dieselbe Baustelle
                }
            }
        } finally {
            // was übrig ist, trägt der Baumeister bei sich (er baut damit weiter)
            CitizenEntity first = builders.getFirst();
            for (Material m : Material.values()) {
                if (stock[m.ordinal()] > 0) {
                    first.addStock(m, stock[m.ordinal()]);
                }
            }
        }
        return placed;
    }

    /** Eine Einheit Baustoff: aus dem, was schon geholt ist, von den Baumeistern, sonst aus dem Lager. */
    private static boolean use(ServerLevel level, Town town, List<CitizenEntity> builders, int[] stock, Material material) {
        int i = material.ordinal();
        if (stock[i] > 0) {
            stock[i]--;
            return true;
        }
        for (CitizenEntity builder : builders) {
            if (builder.stock(material) > 0) {
                builder.addStock(material, -1);
                return true;
            }
        }
        int got = TownStorage.take(level, town, material, BATCH);
        if (got <= 0) {
            return false;
        }
        stock[i] += got - 1;
        return true;
    }

    /** Ein kostbarer Block eines eigenen Plans: von den Baumeistern oder aus dem Lager. */
    private static boolean usePrecious(ServerLevel level, Town town, List<CitizenEntity> builders, Item item) {
        for (CitizenEntity builder : builders) {
            SimpleContainer carried = builder.carried();
            for (int i = 0; i < carried.getContainerSize(); i++) {
                if (carried.getItem(i).is(item)) {
                    carried.getItem(i).shrink(1);
                    carried.setChanged();
                    return true;
                }
            }
        }
        return !TownStorage.takeItem(level, town, item, 1).isEmpty();
    }

    // ------------------------------------------------------------------ Bauer, Holzfäller, Bergmann

    /** Der Bauer erntet sein Feld (so oft, wie es in der Zeit reif geworden wäre; ein Samen je Ernte geht ins Nachsäen). */
    static int farm(ServerLevel level, Town town, CitizenEntity farmer, long ticks) {
        Town.Building field = workplace(town, farmer);
        if (field == null) {
            return 0;
        }
        List<BlockPos> spots = new ArrayList<>();
        List<CropBlock> kinds = new ArrayList<>();
        for (Blueprint.Entry e : field.plan().blocks()) {
            if (e.state().getBlock() instanceof CropBlock crop) {
                spots.add(field.world(e.pos()));
                kinds.add(crop);
            }
        }
        if (spots.isEmpty()) {
            return 0;
        }
        int harvests = (int) Math.round(spots.size() * HARVESTS_PER_DAY * ticks / (double) (CitizenEntity.WORK_UNTIL - CitizenEntity.WORK_FROM));
        List<ItemStack> yield = new ArrayList<>();
        RandomSource random = farmer.getRandom();
        for (int i = 0; i < harvests; i++) {
            int k = random.nextInt(spots.size());
            CropBlock crop = kinds.get(k);
            boolean seeded = false;
            for (ItemStack drop : Block.getDrops(crop.getStateForAge(crop.getMaxAge()), level, spots.get(k), null)) {
                if (!seeded && drop.is(crop.asItem())) {
                    drop.shrink(1);
                    seeded = true;
                }
                if (!drop.isEmpty()) {
                    yield.add(drop);
                }
            }
        }
        // reicht das Essen im Lager keinen Tag, bringt er die Ernte gleich hin
        boolean hungry = TownFood.pantry(level, town) < TownLife.meal(town) * TownLife.eaters(level, town);
        return deliver(level, town, field, yield, stack -> hungry && TownFood.nutrition(stack) > 0);
    }

    /**
     * Der Schmied schmilzt Erz aus dem Lager (halb so schnell wie vor Ort). Der Baustelle fehlt dadurch nichts: Die Barren liegen gleich
     * wieder im Lager, und der Baumeister nimmt sie so gern wie rohes Eisen.
     */
    static int smelt(ServerLevel level, Town town, long ticks) {
        int left = (int) (ticks / (2L * Jobs.ShopJob.SMELT));
        int done = 0;
        for (Item[] melt : Jobs.ShopJob.MELTS) {
            int n = Math.min(left, TownStorage.count(level, town, melt[0]));
            if (n <= 0) {
                continue;
            }
            int coal = (n + Jobs.ShopJob.PER_COAL - 1) / Jobs.ShopJob.PER_COAL;
            int fuel = TownStorage.takeItem(level, town, Items.COAL, coal).getCount();
            if (fuel <= 0) {
                fuel = TownStorage.takeItem(level, town, Items.CHARCOAL, coal).getCount();
            }
            ItemStack raw = TownStorage.takeItem(level, town, melt[0], Math.min(n, fuel * Jobs.ShopJob.PER_COAL));
            if (!raw.isEmpty()) {
                TownStorage.store(level, town, new ItemStack(melt[1], raw.getCount()), town.banner());
                left -= raw.getCount();
                done += raw.getCount();
            }
        }
        return done;
    }

    /** Der Holzfäller fällt Bäume (Holz von der Art, die rund um seine Hütte wächst). */
    static int fell(ServerLevel level, Town town, CitizenEntity lumberjack, long ticks) {
        Town.Building hut = workplace(town, lumberjack);
        if (hut == null) {
            return 0;
        }
        int trees = (int) (ticks / TREE_TICKS);
        if (trees <= 0) {
            return 0;
        }
        Item log = logAround(level, hut.bounds().inflatedBy(14));
        List<ItemStack> yield = new ArrayList<>();
        RandomSource random = lumberjack.getRandom();
        for (int i = 0; i < trees; i++) {
            yield.add(new ItemStack(log, 4 + random.nextInt(3)));
        }
        int[] needs = TownLife.needs(level, town);
        return deliver(level, town, hut, yield, stack -> needed(needs, stack));
    }

    /** Fehlt der Baustelle, was in diesem Stapel steckt? Dann bringt er es gleich ins Lager. */
    private static boolean needed(int[] needs, ItemStack stack) {
        Material material = Material.of(stack);
        return material != null && needs[material.ordinal()] > 0;
    }

    /** Der Bergmann hackt an der Erzwand. */
    static int mine(ServerLevel level, Town town, CitizenEntity miner, long ticks) {
        Town.Building mine = workplace(town, miner);
        if (mine == null) {
            return 0;
        }
        List<ItemStack> yield = new ArrayList<>();
        int[] needs = TownLife.needs(level, town); // wartet die Baustelle auf Stein oder Metall, hat er danach gesucht
        for (long i = 0; i < ticks / MINE_TICKS; i++) {
            yield.add(Jobs.MinerJob.find(miner.getRandom(), needs));
        }
        return deliver(level, town, mine, yield, stack -> needed(needs, stack));
    }

    private static Town.@Nullable Building workplace(Town town, CitizenEntity citizen) {
        BlockPos work = citizen.getWork();
        return work == null ? null : town.building(work);
    }

    /** Das Holz der Bäume rund um die Hütte (Eiche, wenn keiner da ist). */
    private static Item logAround(ServerLevel level, BoundingBox area) {
        for (BlockPos p : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY() + 12, area.maxZ())) {
            if (level.isLoaded(p)) {
                BlockState state = level.getBlockState(p);
                if (state.is(BlockTags.LOGS) && level.getBlockState(p.above()).is(BlockTags.LOGS)) {
                    return state.getBlock().asItem();
                }
            }
        }
        return Items.OAK_LOG;
    }

    /**
     * In die Truhe der Werkstatt (ist die voll oder fehlt sie, ins Lager; was dort dringend fehlt – {@code urgent} –, gleich dorthin);
     * gibt zurück, wie viele Gegenstände untergekommen sind.
     */
    private static int deliver(ServerLevel level, Town town, Town.Building work, List<ItemStack> stacks,
            java.util.function.Predicate<ItemStack> urgent) {
        BlockPos chestLocal = work.plan().chest();
        Container chest = chestLocal != null ? io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks.container(level.getBlockEntity(work.world(chestLocal)))
                : null;
        BlockPos near = chestLocal != null ? work.world(chestLocal) : work.origin();
        int stored = 0;
        for (ItemStack stack : stacks) {
            int count = stack.getCount();
            boolean first = urgent.test(stack);
            ItemStack rest = first ? TownStorage.store(level, town, stack, near) : stack;
            if (first && TownFood.nutrition(stack) > 0) {
                town.life().brought(TownLife.day(level), TownFood.nutrition(stack) * (count - rest.getCount()));
            }
            if (!rest.isEmpty() && chest != null) {
                rest = TownStorage.insert(chest, rest);
            }
            if (!rest.isEmpty() && !first) {
                rest = TownStorage.store(level, town, rest, near);
            }
            stored += count - rest.getCount();
        }
        if (chest != null) {
            chest.setChanged();
        }
        return stored;
    }
}
