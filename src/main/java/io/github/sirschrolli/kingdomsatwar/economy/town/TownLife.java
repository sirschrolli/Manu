package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.war.RealmRaids;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Rule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Das Leben in der Siedlung (seit 1.0 Beta 17) – was die Bürger zufrieden macht, wie schnell ihnen die Arbeit von der Hand geht, was die
 * nächste Baustelle braucht, wann Fremde zuziehen und was bei Gefahr geschieht:
 * <ul>
 * <li><b>Stimmung</b>: Zu Steuern und Erlassen kommen Brunnen, Garten und Wirt (gut), Obdachlose, beschädigte Häuser und Trauer
 * (schlecht) – {@link #comforts} nennt jeden Grund.</li>
 * <li><b>Arbeit</b>: Gutes Werkzeug vom Schmied und gute Stimmung machen schneller ({@link #pace}); der Wirt kocht, dann reicht das Essen
 * länger ({@link #meal}).</li>
 * <li><b>Bedarf</b>: Was der ältesten Baustelle fehlt ({@link #needs}), bringen Holzfäller und Bergmann gleich statt erst am Abend.</li>
 * <li><b>Zuzug</b>: In eine zufriedene Siedlung mit freiem Bett, freier Werkstatt und genug Essen zieht ab und zu von selbst jemand.</li>
 * <li><b>Alarm</b>: Greift ein Monster einen Bürger an oder rückt ein Heerhaufen an, laufen alle heim, und die Garnison eilt herbei.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class TownLife {
    /** Nährwert einer Mahlzeit, wenn der Wirt in der Taverne kocht (sonst {@link TownFood#MEAL}). */
    public static final int COOKED_MEAL = 4;
    /** So viel schneller arbeitet, wer gutes Werkzeug vom Schmied hat. */
    public static final float TOOLS = 1.2f;
    /** Ab dieser Stimmung geht die Arbeit leichter von der Hand … */
    public static final int MERRY = 80;
    /** … unter dieser schwerer. */
    public static final int GLUM = 40;
    /** So lange (Ticks) nach dem letzten Angriff gilt der Alarm. */
    private static final int ALARM = 400;
    /** Höchstens so oft (Ticks) wird den Herren ein Alarm gemeldet. */
    private static final int WARN_EVERY = 6000;
    /** So lange gilt der ausgerechnete Bedarf. */
    private static final int NEEDS_FRESH = 200;
    /** Ab dieser Stimmung ziehen Fremde zu. */
    public static final int WELCOMING = 55;

    /** Was der Baustelle fehlt und was im Lager für andere übrig ist (Einheiten je {@link Material}), gerechnet zur Spielzeit {@code at}. */
    private record Needs(int[] units, int[] spare, long at) {}

    private static final Map<UUID, Long> ALARMS = new HashMap<>();
    private static final Map<UUID, Long> WARNED = new HashMap<>();
    private static final Map<UUID, Needs> NEEDS = new HashMap<>();
    /** Nur für die Spieltests: Auf dem Testserver zieht niemand von selbst zu, wenn es nicht geprüft wird. */
    public static boolean trial;

    private TownLife() {}

    /** Der wievielte Tag es ist (Tageszeit-Uhr der Welt). */
    public static long day(ServerLevel level) {
        return Math.floorDiv(level.getOverworldClockTime(), 24000L);
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) {
            return;
        }
        long now = level.getGameTime();
        for (Town town : Towns.of(level.getServer()).all()) {
            if (!town.hasBanner() || !town.dimension().equals(level.dimension()) || !level.isPositionEntityTicking(town.banner())) {
                continue;
            }
            if (now % 40 == 0 && RealmRaids.threatens(level, town)) {
                ALARMS.put(town.id(), now + ALARM);
            }
            if (now % 100 == 0) {
                Upkeep.check(level, town);
                TownManager.checkBeds(level, town);
                settlers(level, town);
            }
        }
    }

    // =====================================================================================
    // Stimmung
    // =====================================================================================

    /** Ein Grund für die Stimmung: Kennung (Text {@code reign.kingdomsatwar.reason.<id>}) und was er jeden Tag ausmacht. */
    public record Reason(String id, int value) {}

    /** Was die Bürger freut und ärgert, außer Steuern, Erlass und Hunger (die rechnet {@link Reign}). */
    public static List<Reason> comforts(@Nullable ServerLevel level, Town town) {
        List<Reason> reasons = new ArrayList<>();
        if (town.count(BuildingType.WELL) > 0) {
            reasons.add(new Reason("well", 1));
        }
        if (town.count(BuildingType.HERB_GARDEN) + town.count(BuildingType.ROSE_GARDEN) + town.count(BuildingType.HEDGE_GARDEN) > 0) {
            reasons.add(new Reason("garden", 1));
        }
        if (town.count(BuildingType.MEMORIAL) > 0) {
            reasons.add(new Reason("memorial", 1));
        }
        if (level != null && io.github.sirschrolli.kingdomsatwar.war.honour.Triumph.glows(level.getServer(), town.owner())) {
            reasons.add(new Reason("triumph", 2));
        }
        if (employed(town, Profession.INNKEEPER) > 0) {
            reasons.add(new Reason("tavern", 1));
        }
        // im Lager der ersten Tage schläft man eben am Feuer
        if (town.tier() != TownTier.CAMP) {
            int homeless = homeless(town);
            if (homeless > 0) {
                reasons.add(new Reason("homeless", homeless * 3 >= town.residents().size() ? -2 : -1));
            }
        }
        if (level != null) {
            for (Town.Building building : town.buildings()) {
                if (Upkeep.state(level, town, building).damaged() && town.project(building.origin()) == null) {
                    reasons.add(new Reason("damage", -1));
                    break;
                }
            }
            long since = town.life().griefDay == Town.Life.NEVER ? Long.MAX_VALUE : day(level) - town.life().griefDay;
            if (since >= 0 && since <= 1) {
                reasons.add(new Reason("grief", -3));
            }
        }
        return reasons;
    }

    /** Die Summe von {@link #comforts}. */
    public static int comfort(@Nullable ServerLevel level, Town town) {
        return comforts(level, town).stream().mapToInt(Reason::value).sum();
    }

    /** Bürger ohne Bett. */
    public static int homeless(Town town) {
        int n = 0;
        for (Town.Resident r : town.residents()) {
            if (r.bed().isEmpty()) {
                n++;
            }
        }
        return n;
    }

    /** Wie viele Bürger dieses Berufs eine Werkstatt haben. */
    public static int employed(Town town, Profession profession) {
        int n = 0;
        for (Town.Resident r : town.residents()) {
            if (r.profession() == profession && r.work().isPresent()) {
                n++;
            }
        }
        return n;
    }

    // =====================================================================================
    // Arbeit und Küche
    // =====================================================================================

    /** Braucht dieser Beruf Werkzeug vom Schmied? */
    public static boolean usesTools(Profession profession) {
        return switch (profession) {
            case BUILDER, FARMER, LUMBERJACK, MINER -> true;
            default -> false;
        };
    }

    /** Hat der Schmied für heute gutes Werkzeug gemacht? */
    public static boolean tooled(ServerLevel level, Town town) {
        return town.life().toolsDay != Town.Life.NEVER && town.life().toolsDay == day(level);
    }

    /** So viel Eisen braucht der Schmied am Tag, damit alle gutes Werkzeug haben: einen Barren für je vier Leute. */
    public static int toolIron(Town town) {
        int users = 0;
        for (Town.Resident r : town.residents()) {
            if (usesTools(r.profession())) {
                users++;
            }
        }
        return (users + 3) / 4;
    }

    /** Der Schmied hat das Werkzeug für heute fertig (aus rohem Eisen oder Barren, die er sich im Lager geholt hat). */
    public static void toolsMade(ServerLevel level, Town town) {
        town.life().toolsDay = day(level);
        Towns.of(level.getServer()).save(level.getServer());
    }

    /** Wie schnell den Leuten eines Berufs die Arbeit von der Hand geht (1: wie immer). */
    public static float pace(ServerLevel level, Town town, Profession profession) {
        return (usesTools(profession) && tooled(level, town) ? TOOLS : 1.0f) * spirit(level, town);
    }

    /** Was die Stimmung mit der Arbeit macht: In einer fröhlichen Siedlung geht sie leichter von der Hand, in einer verdrossenen schwerer. */
    public static float spirit(ServerLevel level, Town town) {
        Rule rule = Reign.ruleIfPresent(level.getServer(), town.id());
        int mood = rule == null ? Reign.START_MOOD : rule.mood();
        return mood >= MERRY ? 1.1f : mood < Reign.UNREST ? 0.8f : mood < GLUM ? 0.9f : 1.0f;
    }

    /** Kocht in der Siedlung ein Wirt für alle? */
    public static boolean cooks(Town town) {
        return employed(town, Profession.INNKEEPER) > 0;
    }

    /** Nährwert, den eine Mahlzeit in dieser Siedlung braucht: Aus dem Topf des Wirts reicht das Essen um die Hälfte länger. */
    public static int meal(Town town) {
        return cooks(town) ? COOKED_MEAL : TownFood.MEAL;
    }

    /** Wer aus dem Lager isst: die Bürger und die Soldaten der Garnison, die gerade da sind. */
    public static int eaters(@Nullable ServerLevel level, Town town) {
        return town.residents().size() + (level == null ? 0 : garrison(level, town).size());
    }

    /** Die Soldaten des Herrn und seiner Mitregenten, die in der Siedlung Wache stehen. */
    static List<SoldierEntity> garrison(ServerLevel level, Town town) {
        return level.getEntitiesOfClass(SoldierEntity.class, new AABB(town.banner()).inflate(town.radius() + 16.0),
                s -> s.isAlive() && s.getOwnerId() != null && town.mayManage(s.getOwnerId()) && !s.isOnCampaign());
    }

    // =====================================================================================
    // Bedarf
    // =====================================================================================

    /**
     * Was der Baustelle, die gerade dran ist, für den Rest des Baus noch fehlt (Einheiten je {@link Material}, über das Lager und das
     * hinaus, was die Baumeister schon tragen) – höchstens alle zehn Sekunden neu gerechnet.
     */
    public static int[] needs(ServerLevel level, Town town) {
        return reckon(level, town).units();
    }

    /**
     * Wie viel von einem Baustoff im Lager übrig bleibt, wenn die Baustelle, die gerade dran ist, alles bekommt, was sie noch braucht
     * (Einheiten). Nur davon nimmt sich der Schmied: Vorher verschmiedete er das Eisen, das gerade noch für den Bau gereicht hätte.
     */
    public static int spare(ServerLevel level, Town town, Material material) {
        return reckon(level, town).spare()[material.ordinal()];
    }

    private static Needs reckon(ServerLevel level, Town town) {
        long now = level.getGameTime();
        Needs old = NEEDS.get(town.id());
        if (old != null && now >= old.at() && now - old.at() < NEEDS_FRESH) {
            return old;
        }
        int[] stock = TownStorage.counts(level, town);
        int[] units = new int[Material.values().length];
        int[] spare = java.util.Arrays.copyOf(stock, units.length);
        if (!town.projects().isEmpty()) {
            TownView.Supply supply = new TownView.Supply(level, town, stock);
            TownView.Lack lack = TownView.lack(level, town.projects().getFirst(), supply);
            for (Material m : Material.values()) {
                units[m.ordinal()] = lack.units(m);
                spare[m.ordinal()] = Math.min(stock[m.ordinal()], supply.left(m));
            }
        }
        Needs needs = new Needs(units, spare, now);
        NEEDS.put(town.id(), needs);
        return needs;
    }

    /** Beim nächsten Mal neu rechnen (eine Baustelle kam dazu, wurde vorgezogen oder abgebrochen, jemand hat etwas aus dem Lager geholt). */
    public static void forgetNeeds(Town town) {
        NEEDS.remove(town.id());
    }

    /** Hungert gerade jemand in der Siedlung (von denen, die da sind)? */
    public static boolean hungry(ServerLevel level, Town town) {
        for (Town.Resident r : town.residents()) {
            if (level.getEntity(r.entity()) instanceof CitizenEntity citizen && citizen.isHungry()) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Alarm
    // =====================================================================================

    /** Ist in der Siedlung gerade Alarm? */
    public static boolean alarm(ServerLevel level, Town town) {
        Long until = ALARMS.get(town.id());
        return until != null && level.getGameTime() < until;
    }

    /**
     * Ein Bürger wurde angegriffen: Die anderen laufen heim, die Garnison greift ein, und die Herren erfahren, wo es brennt. (Herr und
     * Mitregenten, ihre Soldaten und Tiere, ein Aufstand und die Ziege, die nur ihren Rammbock übt, sind kein Grund für Alarm.)
     */
    public static void raiseAlarm(ServerLevel level, CitizenEntity citizen, @Nullable LivingEntity attacker) {
        Town town = citizen.town();
        if (town == null || attacker == null || !town.dimension().equals(level.dimension()) || citizen.rebelState() != 0
                || attacker instanceof CitizenEntity || Reign.byRulers(citizen, attacker)
                || !(attacker instanceof net.minecraft.world.entity.monster.Enemy || attacker instanceof net.minecraft.world.entity.player.Player
                        || attacker instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() != null)) {
            return;
        }
        long now = level.getGameTime();
        ALARMS.put(town.id(), now + ALARM);
        for (SoldierEntity soldier : garrison(level, town)) {
            if (soldier.getTarget() == null && soldier.canAttack(attacker) && !soldier.isAlliedTo(attacker)) {
                soldier.setTarget(attacker);
            }
        }
        Long warned = WARNED.get(town.id());
        if (warned != null && now >= warned && now - warned < WARN_EVERY) {
            return;
        }
        WARNED.put(town.id(), now);
        BlockPos at = citizen.blockPosition();
        level.playSound(null, town.banner(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0f, 0.8f);
        TownManager.tell(level, town, Component.translatable("message.kingdomsatwar.town.alarm", Component.literal(town.name()),
                attacker.getDisplayName(), citizen.getName(), distance(town.banner(), at), direction(town.banner(), at)).withStyle(ChatFormatting.RED));
    }

    /** Waagrechte Entfernung in Blöcken. */
    public static int distance(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return (int) Math.round(Math.sqrt(dx * dx + dz * dz));
    }

    /** Die Himmelsrichtung von einer Stelle zur anderen („Nordosten“; Text {@code direction.kingdomsatwar.<id>}). */
    public static Component direction(BlockPos from, BlockPos to) {
        return Component.translatable("gui.kingdomsatwar.town.direction." + directionId(from, to));
    }

    /** 0 Osten, 1 Südosten, 2 Süden … 7 Nordosten. */
    public static int directionId(BlockPos from, BlockPos to) {
        double angle = Math.toDegrees(Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX()));
        return Math.floorMod(Math.round((float) (angle / 45.0)), 8);
    }

    // =====================================================================================
    // Zuzug
    // =====================================================================================

    /** Ob gerade jemand zuziehen könnte – und wenn nicht, woran es liegt. */
    public enum Welcome {
        OPEN, CLOSED, TROUBLE, NO_BED, NO_WORK, NO_FOOD, BAD_MOOD;

        public String key() {
            return "gui.kingdomsatwar.town.settlers." + this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** @param chance wie wahrscheinlich morgen früh jemand zuzieht (Prozent) */
    public record Outlook(Welcome state, int chance) {}

    /** Betten in Häusern, in denen noch niemand wohnt (das Lager am Banner zählt nicht – dorthin zieht kein Fremder). */
    public static int freeHomes(Town town) {
        int n = 0;
        for (BlockPos bed : town.beds()) {
            if (!town.bedTaken(bed)) {
                n++;
            }
        }
        return n;
    }

    /** Für welchen Beruf gerade jemand gebraucht wird: erst wer satt macht, dann wer Baustoffe bringt, dann die anderen. */
    public static @Nullable Profession vacancy(Town town, int foodDays) {
        List<Profession> order = new ArrayList<>(List.of(Profession.LUMBERJACK, Profession.MINER, Profession.FARMER, Profession.SMITH,
                Profession.INNKEEPER, Profession.MERCHANT, Profession.GLASSBLOWER, Profession.CARTOGRAPHER, Profession.DRAGON_KEEPER));
        if (foodDays < 4) {
            order.remove(Profession.FARMER);
            order.addFirst(Profession.FARMER);
        }
        if (town.count(Profession.BUILDER) == 0) {
            order.addFirst(Profession.BUILDER);
        }
        for (Profession profession : order) {
            if (TownManager.hasWorkplace(town, profession)) {
                return profession;
            }
        }
        return null;
    }

    public static Outlook outlook(ServerLevel level, Town town, int pantry) {
        Rule rule = Reign.rule(level.getServer(), town.id());
        int days = TownFood.days(pantry, eaters(level, town) + 1, meal(town));
        Welcome state = !town.life().settlers ? Welcome.CLOSED
                : rule.rising() || alarm(level, town) ? Welcome.TROUBLE
                : freeHomes(town) <= 0 ? Welcome.NO_BED
                : vacancy(town, days) == null ? Welcome.NO_WORK
                : days < 2 ? Welcome.NO_FOOD
                : rule.mood() < WELCOMING ? Welcome.BAD_MOOD : Welcome.OPEN;
        if (state != Welcome.OPEN) {
            return new Outlook(state, 0);
        }
        // eine Herberge und die Karten des Kartografen führen Reisende her
        int chance = 20 + (rule.mood() - WELCOMING) * 3 / 5 + (town.count(BuildingType.INN) > 0 ? 10 : 0)
                + (employed(town, Profession.CARTOGRAPHER) > 0 ? 10 : 0);
        return new Outlook(state, Mth.clamp(chance, 5, 60));
    }

    /** Einmal am Tag, morgens: Vielleicht zieht jemand zu. */
    private static void settlers(ServerLevel level, Town town) {
        if (level.getServer() instanceof GameTestServer && !trial) {
            return;
        }
        long day = day(level);
        Town.Life life = town.life();
        if (life.settlerDay == Town.Life.NEVER || life.settlerDay > day) {
            life.settlerDay = day;
            Towns.of(level.getServer()).save(level.getServer());
            return;
        }
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        if (life.settlerDay == day || time < CitizenEntity.WORK_FROM || time > CitizenEntity.WORK_UNTIL) {
            return;
        }
        life.settlerDay = day;
        Towns.of(level.getServer()).save(level.getServer());
        if (io.github.sirschrolli.kingdomsatwar.war.WarPlans.surrounded(level, town.id())) {
            return;                                                                          // (seit 2.0: Ein Heer sperrt alle Wege)
        }
        Outlook outlook = outlook(level, town, TownFood.pantry(level, town));
        if (outlook.state() == Welcome.OPEN && level.getRandom().nextInt(100) < outlook.chance()) {
            settle(level, town);
        }
    }

    /** Ein Fremder zieht zu und nimmt eine freie Stelle an ({@code null}: Es gibt keine). */
    public static @Nullable CitizenEntity settle(ServerLevel level, Town town) {
        Profession profession = vacancy(town, TownFood.days(TownFood.pantry(level, town), eaters(level, town) + 1, meal(town)));
        CitizenEntity citizen = profession == null ? null : TownManager.spawnCitizen(level, town, profession);
        if (citizen != null) {
            level.playSound(null, town.banner(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.0f, 1.2f);
            TownManager.tell(level, town, Component.translatable("message.kingdomsatwar.town.settled", citizen.getName(),
                    Component.literal(town.name()), Component.translatable(profession.translationKey())).withStyle(ChatFormatting.GREEN));
        }
        return citizen;
    }

    /** Darf man noch zuziehen? (Schalter im Stadtfenster.) */
    public static void toggleSettlers(ServerPlayer player, Town town) {
        if (town.mayManage(player.getUUID())) {
            town.life().settlers = !town.life().settlers;
            Towns.of(player.level().getServer()).save(player.level().getServer());
        }
    }

    // =====================================================================================
    // Für Tests
    // =====================================================================================

    /** Vergisst Alarm und Bedarf einer Siedlung. */
    public static void forget(Town town) {
        ALARMS.remove(town.id());
        WARNED.remove(town.id());
        NEEDS.remove(town.id());
    }
}
