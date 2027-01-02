package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopFighter;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Stage;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Geplante Kriege (seit 2.0): Wird ein Spieler den Reichen zu mächtig ({@link Threat}), verbünden sie sich. Ihre Herrscher treffen sich zum
 * Rat ({@link WarCouncil}: man kann ihn belauschen oder stören), schicken Späher vor die Siedlung, schlagen in der Nacht davor ein
 * Heerlager auf ({@link WarCamp}: man kann es überfallen und die Vorräte verbrennen) und greifen im Morgengrauen an – mit mehr als
 * hundertfünfzig Kriegern, in Wellen, aus mehreren Richtungen. Läuft es schlecht, ziehen sie sich zurück, sammeln sich und kommen mit
 * einem neuen Plan wieder. Steht am Banner niemand mehr, plündern sie die Siedlung.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WarPlans {
    static final long DAY = 24000L;
    /** So viele Krieger stehen höchstens zugleich im Feld (weniger, wenn der Server nicht mitkommt). */
    public static final int FIELD = 72;
    private static final int FIELD_SLOW = 40;
    /** So viele Leute hat eine Kolonne – jede kommt aus einer Richtung und hat ihren Hauptmann. */
    public static final int COLUMN = 14;
    /** So stark ist das kleinste Heer und das größte. */
    public static final int LEAST = 150;
    public static final int MOST = 240;
    /** So nah am Banner muss der Spieler sein, damit Späher, Heer und Angriff kommen. */
    private static final double PRESENT = 128.0;
    private static final double BAR_RANGE = 176.0;
    /** So lange (Ticks) sammeln sie sich nach einem Rückzug. */
    private static final int REGROUP = 2600;
    /** So lange muss das Banner unverteidigt sein, bis sie plündern. */
    private static final int PLUNDER = 500;
    /** So lange wartet das Heer auf einen Spieler, der nicht da ist. */
    static final long PATIENCE = DAY * 6;
    /** So lange haben die Reiche nach einem Krieg genug. */
    private static final long PEACE_WON = DAY * 14;
    private static final long PEACE_LOST = DAY * 10;

    /** Laufende Leisten (nicht gespeichert). */
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    private WarPlans() {}

    // =====================================================================================
    // Daten
    // =====================================================================================

    public static WarState state(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.WARS);
    }

    static void save(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        overworld.setData(ModAttachments.WARS, state(level));
    }

    public static @Nullable War byId(ServerLevel level, UUID id) {
        for (War war : state(level).wars) {
            if (war.id.equals(id)) {
                return war;
            }
        }
        return null;
    }

    /** Der geplante Krieg gegen diese Siedlung (oder keiner). */
    public static @Nullable War against(ServerLevel level, UUID town) {
        for (War war : state(level).wars) {
            if (war.town.equals(town)) {
                return war;
            }
        }
        return null;
    }

    /** Ist der Herrscher dieses Reichs gerade selbst im Feld? */
    static boolean led(ServerLevel level, Realm realm) {
        for (War war : state(level).wars) {
            if (war.kingOut && war.leader() == realm) {
                return true;
            }
        }
        return false;
    }

    /** Ziehen Krieger mit dieser Kennung noch in einem Krieg? */
    public static boolean underway(ServerLevel level, UUID id) {
        if (io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.underway(level, id)) {
            return true;                                                                     // Teil 10: ein Nachschubzug oder ein Ausfall
        }
        return io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.isCamp(id) ? io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.underway(level, id) : byId(level, id) != null;
    }

    /** Hat dieses Reich gerade schon mit einem Spieler zu tun (geplanter Krieg oder Heerhaufen)? */
    public static boolean busy(ServerLevel level, Realm realm) {
        for (War war : state(level).wars) {
            if (war.allies.contains(realm)) {
                return true;
            }
        }
        for (RealmRaids.Raid raid : RealmRaids.state(level).raids()) {
            if (realm.equals(raid.realm)) {
                return true;
            }
        }
        return false;
    }

    /** Gegen wen dieser Heerhaufen oder dieser Krieg zieht ({@code null}: gegen niemanden mehr). */
    public static @Nullable UUID quarry(ServerLevel level, UUID raid) {
        War war = byId(level, raid);
        if (war != null) {
            return war.player;
        }
        for (RealmRaids.Raid other : RealmRaids.state(level).raids()) {
            if (other.id().equals(raid)) {
                return other.player;
            }
        }
        return null;
    }

    /** Sperrt dieses Reich dem Spieler den Handel (es hat sich mit anderen gegen ihn verbündet)? */
    public static boolean blockaded(ServerLevel level, Realm realm, UUID player) {
        for (War war : state(level).wars) {
            if (war.player.equals(player) && war.stage != Stage.COUNCIL && war.allies.contains(realm)) {
                return true;
            }
        }
        return state(level).bountyUntil.getOrDefault(player, 0L) > level.getGameTime() && RealmState.of(level).atWar(realm, player);
    }

    // =====================================================================================
    // Jede Sekunde, jede Minute
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        long now = level.getGameTime();
        if (now % 20 == 3) {
            tick(level);
        }
        if (now % 1200 == 7 && ModServerConfig.REALM_RAIDS.get()) {
            brew(level);
        }
        if (now % 100 == 17) {
            WarCamp.restore(level, false);
        }
        if (now % 200 == 11 && ModServerConfig.REALM_RAIDS.get()) {
            BountyHunters.tick(level);
        }
    }

    /** So viele Ticks sind es bis zur nächsten Tageszeit {@code clock} (0 = Sonnenaufgang). */
    static long until(ServerLevel level, long clock) {
        return Math.floorMod(clock - level.getOverworldClockTime(), DAY);
    }

    static long clock(ServerLevel level) {
        return Math.floorMod(level.getOverworldClockTime(), DAY);
    }

    /** Die Reiche, die mit dem Spieler im Krieg liegen und noch einen Herrscher auf dem Thron haben. */
    static List<Realm> hostile(ServerLevel level, UUID player) {
        RealmState realms = RealmState.of(level);
        List<Realm> out = new ArrayList<>();
        for (Realm realm : realms.wars(player)) {
            if (!realms.isConquered(realm) && !realms.isLordFallen(realm) && realms.throne(realm).fate != RealmState.Fate.CAPTIVE) {
                out.add(realm);
            }
        }
        return out;
    }

    /** Braut sich etwas zusammen? Für jeden Spieler mit einer Siedlung. */
    private static void brew(ServerLevel level) {
        WarState state = state(level);
        long now = level.getGameTime();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            if (player.isSpectator() || town == null || !town.hasBanner() || town.dimension() != Level.OVERWORLD || against(level, town.id()) != null) {
                continue;
            }
            List<Realm> hostile = hostile(level, player.getUUID());
            if (hostile.isEmpty()) {
                continue;
            }
            int threat = Threat.of(level, player, town);
            if (threat >= Threat.BOUNTY && state.bountyUntil.getOrDefault(player.getUUID(), 0L) < now) {
                BountyHunters.post(level, player, hostile, threat);
            }
            if (threat < Threat.COUNCIL) {
                continue;
            }
            Long quiet = state.quietUntil.get(player.getUUID());
            if (quiet == null) {
                state.quietUntil.put(player.getUUID(), now + DAY);                             // sie merken es, aber sie brauchen eine Weile
                save(level);
            } else if (now >= quiet) {
                call(level, player, town, threat);
                return;
            }
        }
    }

    // =====================================================================================
    // Der Rat wird einberufen
    // =====================================================================================

    /** Die Herrscher verabreden sich: Das mächtigste verfeindete Reich lädt ein, die anderen kommen dazu. */
    public static @Nullable War call(ServerLevel level, ServerPlayer player, Town town, int threat) {
        List<Realm> hostile = hostile(level, player.getUUID());
        if (hostile.isEmpty()) {
            return null;
        }
        hostile.sort(Comparator.comparingInt((Realm realm) -> realm.great() ? 1 : 0).thenComparingInt(realm -> realm.kind().ordinal()).reversed());
        int count = threat >= 140 ? 4 : threat >= 100 ? 3 : 2;
        List<Realm> allies = new ArrayList<>(List.of(hostile.getFirst()));
        for (Realm realm : hostile) {
            if (allies.size() < count && !allies.contains(realm)) {
                allies.add(realm);
            }
        }
        // die Nachbarn: wer nichts mit ihm abgemacht hat, lässt sich überreden
        RealmState realms = RealmState.of(level);
        List<RealmMap.Site> near = new ArrayList<>(RealmMap.around(level, town.banner(), 2));
        near.sort(Comparator.comparingDouble(site -> town.banner().distToCenterSqr(site.x(), town.banner().getY(), site.z())));
        for (RealmMap.Site site : near) {
            Realm realm = site.realm();
            RealmState.Pact pact = realms.pactIfPresent(realm, player.getUUID());
            // (wer ihn gern hat, lässt sich gegen ihn nicht überreden)
            boolean bound = pact != null && (pact.treaty() != RealmState.Treaty.NONE || pact.tributary()) || Goodwill.friendly(level, realm, player.getUUID())
                    || io.github.sirschrolli.kingdomsatwar.embassy.Wards.binds(level, realm, player.getUUID());
            if (allies.size() < count && !allies.contains(realm) && !bound && !realms.isConquered(realm) && !realms.isLordFallen(realm)) {
                allies.add(realm);
            }
        }
        War war = new War(UUID.randomUUID(), player.getUUID(), town.id(), town.banner(), allies);
        long now = level.getGameTime();
        war.since = now;
        war.due = now + until(level, 14000L) + DAY;
        war.king = threat >= Threat.KING;
        plan(level, war);
        war.total = Mth.clamp(LEAST + (allies.size() - 2) * 16 + (threat - Threat.COUNCIL) / 2, LEAST, MOST);
        state(level).wars.add(war);
        save(level);
        Component where = WarCouncil.where(level, war, player);
        io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("war.kingdomsatwar.council.rumour", names(allies), where).withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(Component.translatable("war.kingdomsatwar.council.hint").withStyle(ChatFormatting.YELLOW));
        player.level().playSound(null, player.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.5f, 0.7f);
        KingdomsAtWar.LOGGER.info("Rat der Herrscher gegen {} ({}): {} – {} Krieger, Bedrohung {}", player.getScoreboardName(), town.name(), allies.stream().map(Realm::id).toList(),
                war.total, threat);
        return war;
    }

    /** „Eisenmark, Rabenstein und Dornfels“. */
    static MutableComponent names(List<Realm> realms) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < realms.size(); i++) {
            if (i > 0) {
                out.append(i == realms.size() - 1 ? Component.translatable("war.kingdomsatwar.and") : Component.literal(", "));
            }
            out.append(realms.get(i).shortName());
        }
        return out;
    }

    // =====================================================================================
    // Jede Sekunde
    // =====================================================================================

    private static void tick(ServerLevel level) {
        WarState state = state(level);
        if (state.wars.isEmpty()) {
            if (!BARS.isEmpty()) {
                BARS.values().forEach(ServerBossEvent::removeAllPlayers);
                BARS.clear();
            }
            return;
        }
        for (War war : List.copyOf(state.wars)) {
            Town town = Towns.of(level.getServer()).byId(war.town);
            if (town == null || !town.hasBanner() || war.allies.isEmpty()) {
                cancel(level, war);
                continue;
            }
            switch (war.stage) {
                case COUNCIL -> council(level, war);
                case SCOUTS -> scouts(level, war, town);
                case CAMP -> camp(level, war, town);
                case ASSAULT -> assault(level, war, town);
                case REGROUP -> regroup(level, war, town);
                case SIEGE -> TownLeaguer.tick(level, war, town);
            }
        }
    }

    /** Der Spieler (oder wer mit ihm regiert), wenn er bei seiner Siedlung ist. */
    static @Nullable ServerPlayer present(ServerLevel level, War war, double range) {
        Town town = Towns.of(level.getServer()).byId(war.town);
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.isAlive() && (player.getUUID().equals(war.player) || town != null && town.mayManage(player.getUUID()))
                    && player.distanceToSqr(Vec3.atCenterOf(war.banner)) < range * range) {
                return player;
            }
        }
        return null;
    }

    private static void council(ServerLevel level, War war) {
        WarCouncil.tick(level, war);
        if (level.getGameTime() < war.due || !state(level).wars.contains(war)) {
            return;
        }
        // sie sind sich einig
        WarCouncil.adjourn(level, war);
        long now = level.getGameTime();
        war.stage = Stage.SCOUTS;
        war.since = now;
        war.due = now + until(level, 11800L) + (until(level, 11800L) < 8000L ? DAY : 0L);
        for (Realm realm : war.allies) {
            Diplomacy.war(level, realm, war.player, true);
        }
        tell(level, war, Component.translatable("war.kingdomsatwar.declared", names(war.allies)).withStyle(ChatFormatting.RED));
        if ((war.known & War.HEARD) != 0) {
            tell(level, war, details(level, war).withStyle(ChatFormatting.GOLD));
        }
        save(level);
    }

    /** Aus welchen Richtungen: die erste von der Burg des Anführers her, die anderen über die Flanken. */
    private static void plan(ServerLevel level, War war) {
        RandomSource random = level.getRandom();
        BlockPos castle = RealmState.of(level).castle(war.leader());
        if (castle == null) {
            castle = RealmLocator.approximateCenter(level, war.leader());
        }
        int base = castle != null ? (int) Math.round(Math.toDegrees(Math.atan2(castle.getZ() - war.banner.getZ(), castle.getX() - war.banner.getX()))) : random.nextInt(360);
        base += war.attempt * (60 + random.nextInt(60));
        int count = Mth.clamp(war.allies.size() + (war.attempt > 0 ? 1 : 0), 2, 4);
        war.sides.clear();
        int step = count == 2 ? 100 + random.nextInt(60) : 360 / count;
        for (int i = 0; i < count; i++) {
            war.sides.add(Math.floorMod(base + i * step, 360));
        }
    }

    /** Was der Plan verrät: wie viele, woher, wann. */
    public static MutableComponent details(ServerLevel level, War war) {
        MutableComponent from = Component.empty();
        for (int i = 0; i < war.sides.size(); i++) {
            if (i > 0) {
                from.append(i == war.sides.size() - 1 ? Component.translatable("war.kingdomsatwar.and") : Component.literal(", "));
            }
            double a = Math.toRadians(war.sides.get(i));
            from.append(Reign.compass((int) Math.round(Math.cos(a) * 100.0), (int) Math.round(Math.sin(a) * 100.0)));
        }
        return Component.translatable("war.kingdomsatwar.details", war.total, from);
    }

    // =====================================================================================
    // Späher
    // =====================================================================================

    private static void scouts(ServerLevel level, War war, Town town) {
        long now = level.getGameTime();
        long clock = clock(level);
        ServerPlayer player = present(level, war, PRESENT);
        if (!war.scoutsOut && player != null && clock > 800L && clock < 10500L && now - war.since > 600L) {
            int sent = 0;
            for (int i = 0; i < 3; i++) {
                BlockPos at = ring(level, war.banner, level.getRandom().nextInt(360), town.radius() + 26.0);
                RealmWarriorEntity scout = at == null ? null : muster(level, war, WarriorRole.SCOUT, war.allies.get(i % war.allies.size()), at);
                if (scout != null) {
                    scout.spy(true);
                    sent++;
                }
            }
            if (sent > 0) {
                war.scoutsOut = true;
                save(level);
                KingdomsAtWar.LOGGER.info("{} Späher vor {}", sent, town.name());
            }
        }
        if (war.scoutsOut && !war.men.isEmpty()) {
            List<RealmWarriorEntity> men = men(level, war);
            boolean enough = war.scouted >= 100 || clock > 11200L;
            for (RealmWarriorEntity scout : men) {
                double off = Math.sqrt(scout.distanceToSqr(Vec3.atCenterOf(war.banner)));
                if (enough) {
                    scout.goHome(ringSpot(level, war.banner, war.sides.isEmpty() ? 0 : war.sides.getFirst(), town.radius() + 90.0));
                    war.men.remove(scout.getUUID());
                    continue;
                }
                if (off < town.radius() + 34.0 && scout.getTarget() == null) {
                    war.scouted = Math.min(100, war.scouted + 1);
                }
                // er hält sich von allen fern und schaut sich die Siedlung von allen Seiten an
                Player close = level.getNearestPlayer(scout, 17.0);
                if (close != null && !close.isSpectator() && !close.isCreative()) {
                    Vec3 away = scout.position().subtract(close.position()).multiply(1.0, 0.0, 1.0).normalize().scale(22.0).add(scout.position());
                    BlockPos to = ground(level, BlockPos.containing(away));
                    if (to != null) {
                        scout.setRaidGoal(to);
                    }
                } else if (level.getRandom().nextInt(14) == 0) {
                    double angle = Math.toDegrees(Math.atan2(scout.getZ() - war.banner.getZ(), scout.getX() - war.banner.getX())) + 25.0 + level.getRandom().nextInt(30);
                    BlockPos to = ring(level, war.banner, (int) angle, town.radius() + 8.0 + level.getRandom().nextInt(16));
                    if (to != null) {
                        scout.setRaidGoal(to);
                    }
                }
            }
            if (io.github.sirschrolli.kingdomsatwar.world.Tidings.told() && now % 600 < 20 && player != null && !men.isEmpty() && !enough) {
                RealmWarriorEntity seen = men.getFirst();
                tell(level, war, Component.translatable("war.kingdomsatwar.scouts", town.name(),
                        Reign.compass(seen.getBlockX() - war.banner.getX(), seen.getBlockZ() - war.banner.getZ())).withStyle(ChatFormatting.YELLOW));
            }
            save(level);
        }
        if (now >= war.due && player != null) {
            pitch(level, war, town);
        } else if (now > war.due + PATIENCE) {
            cancel(level, war);
        }
    }

    /** Ein Späher ist gefallen: Er trug einen Brief bei sich. */
    private static void letter(ServerLevel level, War war, RealmWarriorEntity scout, ServerPlayer player) {
        war.total = Math.max(60, war.total - Math.round(war.total * 0.06f));
        if ((war.known & War.LETTER) != 0) {
            return;
        }
        war.known |= War.LETTER;
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(Component.translatable("war.kingdomsatwar.letter.page1", war.leader().ruler(), player.getDisplayName())));
        pages.add(Filterable.passThrough(Component.translatable("war.kingdomsatwar.letter.page2", names(war.allies), details(level, war))));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Kriegsbrief"), scout.getName().getString(), 0, pages, true));
        book.set(DataComponents.CUSTOM_NAME, Component.translatable("war.kingdomsatwar.letter").withStyle(style -> style.withItalic(false)));
        ItemEntity item = new ItemEntity(level, scout.getX(), scout.getY() + 0.6, scout.getZ(), book);
        level.addFreshEntity(item);
        player.sendSystemMessage(Component.translatable("war.kingdomsatwar.letter.found").withStyle(ChatFormatting.GOLD));
        Achievements.grant(player, "kingdoms/war_letter");
    }

    // =====================================================================================
    // Das Heerlager
    // =====================================================================================

    private static void pitch(ServerLevel level, War war, Town town) {
        long now = level.getGameTime();
        for (RealmWarriorEntity scout : men(level, war)) {
            scout.discard();
        }
        war.men.clear();
        BlockPos site = WarCamp.site(level, war, town);
        war.stage = Stage.CAMP;
        war.since = now;
        war.due = now + until(level, 23200L);
        if (war.due - now < 5000L) {
            war.due += DAY;
        }
        if (site != null) {
            WarCamp.build(level, war, site);
            tell(level, war, Component.translatable("war.kingdomsatwar.camp", Reign.compass(site.getX() - war.banner.getX(), site.getZ() - war.banner.getZ()), town.name(),
                    (int) Math.round(Math.sqrt(site.distSqr(war.banner)))).withStyle(ChatFormatting.RED));
        } else {
            tell(level, war, Component.translatable("war.kingdomsatwar.camp.hidden", town.name()).withStyle(ChatFormatting.RED));
        }
        save(level);
    }

    private static void camp(ServerLevel level, War war, Town town) {
        long now = level.getGameTime();
        updateBar(level, war);
        if (war.camp != null) {
            int burnt = WarCamp.burnt(level, war);
            if (burnt > 0) {
                int loss = Math.round(war.total * 0.08f) * burnt;
                war.total = Math.max(40, war.total - loss);
                tell(level, war, Component.translatable("war.kingdomsatwar.camp.supplies", loss, war.supplies.size()).withStyle(ChatFormatting.GREEN));
                save(level);
            }
            if (war.supplies.isEmpty() && war.men.isEmpty() && level.isLoaded(war.camp)) {
                // das Lager ist geschleift, die Wachen sind geschlagen: Der Krieg fällt aus
                tell(level, war, Component.translatable("war.kingdomsatwar.camp.razed", names(war.allies)).withStyle(ChatFormatting.GREEN));
                for (ServerPlayer player : near(level, war.camp, 64.0)) {
                    Achievements.grant(player, "kingdoms/war_camp");
                }
                win(level, war, town);
                return;
            }
        }
        if (now >= war.due && present(level, war, PRESENT) != null) {
            if (TownLeaguer.wanted(level, war, town)) {
                TownLeaguer.surround(level, war, town);
            } else {
                begin(level, war, town);
            }
        } else if (now > war.due + PATIENCE) {
            tell(level, war, Component.translatable("war.kingdomsatwar.leaves", names(war.allies)).withStyle(ChatFormatting.GRAY));
            cancel(level, war);
        }
    }

    // =====================================================================================
    // Der Angriff
    // =====================================================================================

    static void begin(ServerLevel level, War war, Town town) {
        long now = level.getGameTime();
        war.stage = Stage.ASSAULT;
        war.attempt++;
        war.wave = 0;
        war.waveAt = now - 10000L;
        war.since = now;
        war.quiet = 0;
        war.fallenBefore = war.fallen;
        if (war.sides.isEmpty()) {
            plan(level, war);
        }
        for (Realm realm : war.allies) {
            Diplomacy.war(level, realm, war.player, true);
        }
        // die Lagerwache zieht mit der ersten Welle
        for (RealmWarriorEntity man : men(level, war)) {
            man.setRaidGoal(war.banner);
        }
        war.left = Math.max(0, war.total - war.fallen - war.men.size());
        Component title = Component.translatable(war.attempt == 1 ? "war.kingdomsatwar.title" : "war.kingdomsatwar.title.again").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        Component subtitle = Component.translatable("war.kingdomsatwar.subtitle", names(war.allies), war.total - war.fallen).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer player : audience(level, war)) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            player.sendSystemMessage(Component.translatable("war.kingdomsatwar.begins", names(war.allies), town.name(), war.total - war.fallen).withStyle(ChatFormatting.RED));
            if (war.known != 0 || war.attempt > 1) {
                player.sendSystemMessage(details(level, war).withStyle(ChatFormatting.GOLD));
            }
        }
        io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar.defend(level, war.player, war.banner, (int) (DAY / 2));
        save(level);
        KingdomsAtWar.LOGGER.info("Angriff Nr. {} auf {}: {} Krieger aus {} Richtungen", war.attempt, town.name(), war.total - war.fallen, war.sides.size());
    }

    private static void assault(ServerLevel level, War war, Town town) {
        long now = level.getGameTime();
        updateBar(level, war);
        if (present(level, war, BAR_RANGE) == null) {
            return;                                                                         // ohne Verteidiger ruht der Kampf (sie warten auf ihn)
        }
        boolean slow = level.getServer().getAverageTickTimeNanos() > 44_000_000L;
        int cap = slow ? FIELD_SLOW : FIELD;
        long gap = war.wave < war.sides.size() ? 60L : 320L;
        if (war.left > 0 && war.men.size() <= cap - COLUMN && now - war.waveAt >= gap) {
            column(level, war, town);
        }
        int lost = war.fallen - war.fallenBefore;
        int strength = war.total - war.fallenBefore;
        if (war.left <= 0 && war.men.isEmpty()) {
            win(level, war, town);
            return;
        }
        if (war.attempt == 1 && strength >= 60 && lost >= Math.round(strength * 0.5f)) {
            retreat(level, war);
            return;
        }
        if (war.attempt > 1 && lost >= Math.round(strength * 0.85f)) {
            win(level, war, town);
            return;
        }
        boolean atBanner = false;
        for (RealmWarriorEntity man : men(level, war)) {
            atBanner |= man.distanceToSqr(Vec3.atCenterOf(war.banner)) < RealmRaids.PLUNDER_RADIUS * RealmRaids.PLUNDER_RADIUS;
        }
        if (atBanner && !defended(level, war)) {
            war.quiet += 20;
            if (war.quiet >= PLUNDER) {
                lose(level, war, town);
                return;
            }
        } else {
            war.quiet = 0;
        }
        if (now % 100 < 20) {
            save(level);
        }
    }

    /** Verteidigt jemand das Banner? */
    private static boolean defended(ServerLevel level, War war) {
        if (present(level, war, 24.0) != null) {
            return true;
        }
        return !level.getEntitiesOfClass(SoldierEntity.class, new AABB(war.banner).inflate(24.0), s -> s.isAlive() && war.player.equals(s.getOwnerId())).isEmpty();
    }

    /** Die nächste Kolonne: aus der Richtung, die an der Reihe ist, mit eigenem Hauptmann und den Farben ihres Reichs. */
    private static void column(ServerLevel level, War war, Town town) {
        int side = war.sides.get(war.wave % war.sides.size());
        Realm realm = war.allies.get(war.wave % war.allies.size());
        BlockPos at = null;
        for (double distance : new double[] {Mth.clamp(town.radius() * 0.6 + 26.0, 46.0, 76.0), 52.0, 42.0}) {
            for (int off : new int[] {0, 12, -12, 25, -25}) {
                at = at == null ? ring(level, war.banner, side + off, distance) : at;
            }
        }
        war.waveAt = level.getGameTime();
        if (at == null) {
            war.wave++;
            return;
        }
        int size = Math.min(COLUMN, war.left);
        int might = 2 + war.attempt + war.wave / 3;
        List<WarriorRole> roles = new ArrayList<>(Muster.troop(realm, size, might, WarLessons.of(level, war.player), level.getRandom()));
        int placed = 0;
        for (WarriorRole role : roles) {
            BlockPos spot = ground(level, at.offset(level.getRandom().nextInt(9) - 4, 0, level.getRandom().nextInt(9) - 4));
            RealmWarriorEntity man = muster(level, war, role, realm, spot == null ? at : spot);
            if (man != null) {
                placed++;
                if (war.attempt > 1 && role.archer()) {
                    man.lightArrows(Long.MAX_VALUE);                                       // beim zweiten Mal mit Feuer
                }
            }
        }
        war.left = Math.max(0, war.left - placed);
        war.wave++;
        // der Herrscher selbst führt die letzte Kolonne
        if (war.king && war.attempt > 1 && war.left <= 0) {
            war.king = false;
            RealmLordEntity lord = Dynasty.warlord(level, war.leader());
            if (lord != null) {
                lord.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
                lord.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
                lord.joinRaid(war.id, war.banner);
                lord.setPersistenceRequired();
                level.addFreshEntity(lord);
                war.men.add(lord.getUUID());
                war.kingOut = true;
                war.total++;
                tell(level, war, Component.translatable("war.kingdomsatwar.king", lord.rulerName()).withStyle(ChatFormatting.DARK_RED));
            }
        }
        level.playSound(null, at, ModSounds.TROOP_HORN_CHARGE.get(), SoundSource.HOSTILE, 10.0f, 0.94f + level.getRandom().nextFloat() * 0.1f);
        save(level);
    }

    /** Ein Krieger dieses Kriegs an dieser Stelle, auf dem Weg zum Banner. */
    static @Nullable RealmWarriorEntity muster(ServerLevel level, War war, WarriorRole role, Realm realm, BlockPos at) {
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.EVENT);
        if (man == null) {
            return null;
        }
        man.setRealm(realm);
        float yaw = (float) (Mth.atan2(war.banner.getZ() - at.getZ(), war.banner.getX() - at.getX()) * Mth.RAD_TO_DEG) - 90.0f;
        man.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0f);
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
        man.setRealm(realm);
        man.joinRaid(war.id, war.banner);
        man.setPersistenceRequired();
        level.addFreshEntity(man);
        war.men.add(man.getUUID());
        return man;
    }

    // =====================================================================================
    // Zurück und noch einmal
    // =====================================================================================

    private static void retreat(ServerLevel level, War war) {
        war.stage = Stage.REGROUP;
        war.since = level.getGameTime();
        war.due = war.since + REGROUP;
        BlockPos to = war.camp != null ? war.camp : ringSpot(level, war.banner, war.sides.getFirst(), 78.0);
        for (RealmWarriorEntity man : men(level, war)) {
            man.setTarget(null);
            man.setRaidGoal(to);
            TroopFighter fighter = man.fighter();
            if (fighter != null) {
                fighter.order(null);
            }
        }
        tell(level, war, Component.translatable("war.kingdomsatwar.retreat", names(war.allies)).withStyle(ChatFormatting.GOLD));
        level.playSound(null, war.banner, ModSounds.TROOP_HORN_RETREAT.get(), SoundSource.HOSTILE, 5.0f, 0.95f);
        save(level);
    }

    private static void regroup(ServerLevel level, War war, Town town) {
        updateBar(level, war);
        long now = level.getGameTime();
        List<RealmWarriorEntity> men = men(level, war);
        for (RealmWarriorEntity man : men) {
            if (man.getTarget() == null && man.getHealth() < man.getMaxHealth()) {
                man.heal(1.5f);
            }
        }
        if (war.total - war.fallen < 20) {
            win(level, war, town);
            return;
        }
        if (now >= war.due && present(level, war, BAR_RANGE) != null) {
            plan(level, war);                                                               // aus anderen Richtungen, mit anderen Leuten
            begin(level, war, town);
        } else if (now > war.due + PATIENCE) {
            cancel(level, war);
        }
    }

    // =====================================================================================
    // Ausgang
    // =====================================================================================

    /** Geschlagen: Kriegskasse, Ruhm – und ihre Burgen stehen eine Weile fast leer. */
    static void win(ServerLevel level, War war, Town town) {
        war.allies.forEach(realm -> io.github.sirschrolli.kingdomsatwar.war.fall.Hold.shake(level, realm, 18, io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Cause.DEFEAT));
        int silver = 10 + war.total / 6;
        List<ItemStack> loot = List.of(new ItemStack(Coin.SILVER.item(), Math.min(64, silver)), new ItemStack(Coin.GOLD.item(), Math.max(1, war.total / 70)),
                new ItemStack(Items.IRON_INGOT, 24), new ItemStack(ModItems.STEEL_INGOT.get(), 8), new ItemStack(Items.EMERALD, 8), new ItemStack(ModItems.GEMSTONE.get(), 3),
                new ItemStack(Items.ARROW, 64));
        for (ItemStack stack : loot) {
            ItemStack rest = TownStorage.store(level, town, stack, war.banner);
            if (!rest.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, war.banner.getX() + 0.5, war.banner.getY() + 1.0, war.banner.getZ() + 0.5, rest));
            }
        }
        RealmState realms = RealmState.of(level);
        for (Realm realm : war.allies) {
            for (int i = 0; i < 8; i++) {
                realms.warriorFallen(realm);
            }
        }
        realms.save(level);
        tell(level, war, Component.translatable("war.kingdomsatwar.won", names(war.allies), silver).withStyle(ChatFormatting.GREEN));
        tell(level, war, Component.translatable("war.kingdomsatwar.won.hint").withStyle(ChatFormatting.YELLOW));
        io.github.sirschrolli.kingdomsatwar.war.honour.Triumph.victory(level.getServer(), town.owner(), names(war.allies));
        for (ServerPlayer player : audience(level, war)) {
            Achievements.grant(player, "kingdoms/war_won");
            io.github.sirschrolli.kingdomsatwar.advancement.Tally.add(player, "war/warband");
        }
        level.playSound(null, war.banner, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.5f, 0.9f);
        state(level).quietUntil.put(war.player, level.getGameTime() + PEACE_WON);
        end(level, war);
        KingdomsAtWar.LOGGER.info("Der Krieg gegen {} ist abgewehrt ({} von {} gefallen)", town.name(), war.fallen, war.total);
    }

    /** Verloren: Sie plündern die Siedlung und ziehen ab. */
    private static void lose(ServerLevel level, War war, Town town) {
        int taken = RealmRaids.loot(level, town) + RealmRaids.loot(level, town);
        tell(level, war, Component.translatable("war.kingdomsatwar.lost", names(war.allies), town.name(), taken).withStyle(ChatFormatting.DARK_RED));
        level.playSound(null, war.banner, SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 3.0f, 0.8f);
        List<RealmWarriorEntity> victors = men(level, war);
        for (RealmWarriorEntity man : victors) {
            if (man.fighter() != null) {
                man.fighter().gesture("jubelt");
            }
        }
        io.github.sirschrolli.kingdomsatwar.war.captain.Captains.triumph(level, victors, war.player);
        state(level).quietUntil.put(war.player, level.getGameTime() + PEACE_LOST);
        end(level, war);
        KingdomsAtWar.LOGGER.info("{} ist geplündert ({} Gegenstände)", town.name(), taken);
    }

    /** Der Krieg findet nicht statt. */
    static void cancel(ServerLevel level, War war) {
        WarCouncil.adjourn(level, war);
        state(level).quietUntil.put(war.player, level.getGameTime() + DAY * 5);
        end(level, war);
    }

    private static void end(ServerLevel level, War war) {
        // wer noch lebt, zieht ab
        BlockPos away = ringSpot(level, war.banner, war.sides.isEmpty() ? 0 : war.sides.getFirst(), 110.0);
        for (RealmWarriorEntity man : men(level, war)) {
            man.goHome(away);
        }
        WarCamp.strike(level, war);
        state(level).wars.remove(war);
        if (war.kingOut) {
            Dynasty.home(level, war.leader());
        }
        ServerBossEvent bar = BARS.remove(war.id);
        if (bar != null) {
            bar.removeAllPlayers();
        }
        save(level);
    }

    /** Ein Krieger ist gefallen: Der Krieg zählt mit. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof RealmWarriorEntity man) || man.raid() == null || !(man.level() instanceof ServerLevel level)) {
            return;
        }
        fallen(level, man, event.getSource().getEntity() instanceof ServerPlayer player ? player : null);
    }

    /** Er ist gefallen (oder hat sich ergeben). */
    static void fallen(ServerLevel level, RealmWarriorEntity man, @Nullable ServerPlayer by) {
        War war = man.raid() == null ? null : byId(level, man.raid());
        if (war == null || !war.men.remove(man.getUUID())) {
            return;
        }
        if (war.stage == Stage.SCOUTS) {
            if (by != null) {
                letter(level, war, man, by);
            }
        } else {
            war.fallen++;
        }
        save(level);
    }

    /** Noch zwei Mann mehr: Lenker und Schütze eines Streitwagens. */
    static void enlist(ServerLevel level, UUID id, RealmWarriorEntity man) {
        War war = byId(level, id);
        if (war != null && !war.men.contains(man.getUUID())) {
            war.men.add(man.getUUID());
            war.total++;
            save(level);
        }
    }

    /** Ein Reiter kämpft zu Fuß weiter. */
    static void replaced(ServerLevel level, RealmWarriorEntity rider, RealmWarriorEntity man) {
        War war = rider.raid() == null ? null : byId(level, rider.raid());
        if (war != null && war.men.remove(rider.getUUID())) {
            war.men.add(man.getUUID());
            save(level);
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Die geladenen, lebenden Krieger dieses Kriegs (wer spurlos verschwand, rückt später nach). */
    static List<RealmWarriorEntity> men(ServerLevel level, War war) {
        List<RealmWarriorEntity> out = new ArrayList<>();
        for (UUID id : List.copyOf(war.men)) {
            if (level.getEntity(id) instanceof RealmWarriorEntity man) {
                if (man.isAlive()) {
                    out.add(man);
                }
            } else if (war.stage == Stage.ASSAULT && level.isPositionEntityTicking(war.banner)) {
                war.men.remove(id);
                war.left++;
            }
        }
        return out;
    }

    static List<ServerPlayer> near(ServerLevel level, BlockPos at, double range) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(Vec3.atCenterOf(at)) < range * range) {
                out.add(player);
            }
        }
        return out;
    }

    /** Wen der Krieg angeht: den Spieler, wer mit ihm regiert, und wer in der Nähe ist. */
    static List<ServerPlayer> audience(ServerLevel level, War war) {
        Town town = Towns.of(level.getServer()).byId(war.town);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.getUUID().equals(war.player) || town != null && town.mayManage(player.getUUID())
                    || player.level() == level && player.distanceToSqr(Vec3.atCenterOf(war.banner)) < BAR_RANGE * BAR_RANGE) {
                out.add(player);
            }
        }
        return out;
    }

    static void tell(ServerLevel level, War war, Component message) {
        for (ServerPlayer player : audience(level, war)) {
            player.sendSystemMessage(message);
        }
    }

    static void updateBar(ServerLevel level, War war) {
        ServerBossEvent bar = BARS.computeIfAbsent(war.id, id -> {
            ServerBossEvent b = new ServerBossEvent(id, Component.empty(), war.leader().barColor(), BossEvent.BossBarOverlay.NOTCHED_20);
            b.setDarkenScreen(false);
            return b;
        });
        int alive = Math.max(0, war.total - war.fallen);
        bar.setName(war.stage == Stage.SIEGE ? Component.translatable("war.kingdomsatwar.bar.siege", names(war.allies), war.siege + 1, TownLeaguer.DAYS)
                : Component.translatable("war.kingdomsatwar.bar." + war.stage.getSerializedName(), names(war.allies), alive, war.total));
        bar.setProgress(war.total == 0 ? 0.0f : Mth.clamp((float) alive / war.total, 0.0f, 1.0f));
        Vec3 banner = Vec3.atCenterOf(war.banner);
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
            if (player.isRemoved() || !player.isAlive() || player.level() != level || player.distanceToSqr(banner) >= BAR_RANGE * BAR_RANGE) {
                bar.removePlayer(player);
            }
        }
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && player.distanceToSqr(banner) < BAR_RANGE * BAR_RANGE && !bar.getPlayers().contains(player)) {
                bar.addPlayer(player);
            }
        }
    }

    /** Fester Boden in dieser Richtung (Grad) und Entfernung vom Banner ({@code null}: nicht geladen, Wasser, kein Platz). */
    static @Nullable BlockPos ring(ServerLevel level, BlockPos center, int angle, double distance) {
        double a = Math.toRadians(angle);
        return ground(level, center.offset((int) Math.round(Math.cos(a) * distance), 0, (int) Math.round(Math.sin(a) * distance)));
    }

    static BlockPos ringSpot(ServerLevel level, BlockPos center, int angle, double distance) {
        double a = Math.toRadians(angle);
        BlockPos at = center.offset((int) Math.round(Math.cos(a) * distance), 0, (int) Math.round(Math.sin(a) * distance));
        BlockPos ground = ground(level, at);
        return ground == null ? at : ground;
    }

    static @Nullable BlockPos ground(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.isPositionEntityTicking(pos)) {
            return null;
        }
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
        var below = level.getBlockState(top.below());
        if (!below.getFluidState().isEmpty() || below.getCollisionShape(level, top.below()).isEmpty() || !level.getBlockState(top).getCollisionShape(level, top).isEmpty()
                || !level.getBlockState(top.above()).getCollisionShape(level, top.above()).isEmpty()) {
            return null;
        }
        return top;
    }

    static void puff(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 1.0, at.z, 12, 0.3, 0.6, 0.3, 0.02);
    }

    // =====================================================================================
    // Für Befehle, Tests und Vorführungen
    // =====================================================================================

    /** Ein Krieg gegen diese Siedlung, gleich in dieser Stufe. */
    public static War force(ServerLevel level, UUID player, Town town, List<Realm> allies, Stage stage, int total) {
        War war = new War(UUID.randomUUID(), player, town.id(), town.banner(), allies);
        war.total = total;
        war.since = level.getGameTime();
        war.due = level.getGameTime();
        war.stage = stage;
        state(level).wars.add(war);
        plan(level, war);
        if (stage == Stage.CAMP || stage == Stage.SIEGE) {
            war.stage = Stage.SCOUTS;
            pitch(level, war, town);
            if (stage == Stage.SIEGE) {
                TownLeaguer.surround(level, war, town);
            }
        } else if (stage == Stage.ASSAULT) {
            begin(level, war, town);
        }
        save(level);
        return war;
    }

    /** Ein Herold des Heers vor der Siedlung: Er nennt seinen Preis, der Spieler antwortet. */
    public static void ransom(ServerPlayer player, io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity herald) {
        TownLeaguer.terms(player, herald);
    }

    public static void answer(ServerPlayer player, io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity herald, int choice) {
        TownLeaguer.answer(player, herald, choice);
    }

    /** Liegt ein Heer vor dieser Siedlung? Dann kommt niemand herein. */
    public static boolean surrounded(ServerLevel level, UUID town) {
        War war = against(level, town);
        return war != null && war.stage == Stage.SIEGE;
    }

    /** Steht das hier in einer Siedlung, vor der gerade ein Heer liegt? */
    public static boolean surrounded(ServerLevel level, BlockPos pos) {
        Town town = Towns.of(level.getServer()).at(level.dimension(), pos);
        return town != null && surrounded(level.getServer().overworld(), town.id());
    }

    /** (Für Tests und Vorführungen:) Ein Tag der Belagerung vergeht; ein Herold kommt. */
    public static void devDawn(ServerLevel level, War war) {
        Town town = Towns.of(level.getServer()).byId(war.town);
        if (town != null) {
            TownLeaguer.dawn(level, war, town);
        }
    }

    public static io.github.sirschrolli.kingdomsatwar.war.feud.@Nullable MessengerEntity devHerald(ServerLevel level, War war) {
        Town town = Towns.of(level.getServer()).byId(war.town);
        return town == null ? null : TownLeaguer.herald(level, war, town);
    }

    /** Dieser Krieg findet nicht statt; seine Krieger verschwinden. */
    public static void dismiss(ServerLevel level, War war) {
        for (RealmWarriorEntity man : men(level, war)) {
            man.discard();
        }
        war.men.clear();
        cancel(level, war);
    }

    /** Bis zur nächsten Stufe dauert es noch so lange (Ticks). */
    public static void delay(ServerLevel level, War war, long ticks) {
        war.due = level.getGameTime() + ticks;
        save(level);
    }

    /** Die nächste Stufe beginnt, sobald es geht. */
    public static void hurry(ServerLevel level, War war) {
        war.due = level.getGameTime();
        war.waveAt = level.getGameTime() - 10000L;
        save(level);
    }

    /** Stellt das Land unter einem abgebrochenen Lager gleich wieder her. Gibt zurück, wie viele Blöcke noch fehlen. */
    public static int restoreAll(ServerLevel level) {
        WarState state = state(level);
        WarCamp.restore(level, true);
        return state.ruins.size();
    }

    /** Alles vergessen (die Krieger laufender Kriege verschwinden, die Lager auch). */
    public static void reset(ServerLevel level) {
        WarState state = state(level);
        for (War war : List.copyOf(state.wars)) {
            for (RealmWarriorEntity man : men(level, war)) {
                man.discard();
            }
            war.men.clear();
            WarCouncil.adjourn(level, war);
            WarCamp.strike(level, war);
        }
        state.wars.clear();
        state.quietUntil.clear();
        state.bountyUntil.clear();
        state.huntedAt.clear();
        state.ruins.clear();
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
        save(level);
    }
}
