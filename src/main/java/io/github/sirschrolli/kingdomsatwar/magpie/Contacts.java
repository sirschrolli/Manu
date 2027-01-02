package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmLocator;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarPlans;
import io.github.sirschrolli.kingdomsatwar.war.WarState;
import io.github.sirschrolli.kingdomsatwar.war.fall.Hold;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was die Elstern für einen tun (seit 2.0): Wer mit ihnen im Bund ist, pfeift auf der Feder, und einer tritt aus dem Schatten. Er nimmt einen Auftrag an – immer nur einen –, und am nächsten
 * Morgen weiß er, wie es ausging. Was er erzählt, steht nur im Fenster; angekündigt wird nichts.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Contacts {
    /** Die Aufträge und was sie kosten (Bronze). */
    enum Job {
        SCOUT(45), STEAL(0), RUMOURS(120), SPOIL(90);

        final int price;

        Job(int price) {
            this.price = price;
        }

        String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        static @Nullable Job of(String id) {
            for (Job job : values()) {
                if (job.id().equals(id)) {
                    return job;
                }
            }
            return null;
        }
    }

    /** So viele Reiche stehen höchstens zur Wahl, und so weit (Felder der Reichskarte) kennen sie sich aus. */
    private static final int REALMS = 5;
    private static final int CELLS = 3;
    /** So viel Wohlwollen kostet es, wenn einer erwischt wird. */
    private static final int CAUGHT = 14;
    /** So lange (Ticks) wartet er höchstens. */
    private static final int WAITS = 900;

    /** Wonach er gerade gefragt wird: für welchen Auftrag, und welche Reiche zur Wahl stehen. */
    private record Ask(Job job, List<Realm> realms) {}

    private static final class Visit {
        final ThiefEntity who;
        final UUID player;
        int t;
        boolean there;
        boolean leaves;

        Visit(ThiefEntity who, UUID player) {
            this.who = who;
            this.player = player;
        }
    }

    private static final Map<UUID, Ask> ASKS = new HashMap<>();
    private static final Map<UUID, Visit> VISITS = new HashMap<>();
    /** Wem schon gesagt wurde, dass sie zurück sind. */
    private static final Set<UUID> TOLD = new HashSet<>();

    private Contacts() {}

    // =====================================================================================
    // Einer kommt
    // =====================================================================================

    /** Ein Pfiff auf der Feder: Einer kommt. {@code false}: Hier kann sich niemand verstecken. */
    static boolean call(ServerPlayer player) {
        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), MagpieGuild.WHISTLE.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
        Visit old = VISITS.get(player.getUUID());
        if (old != null && !old.who.isRemoved() && !old.leaves && old.who.level() == level && old.who.distanceTo(player) < 24.0f) {
            old.t = 0;
            old.there = false;
            return true;
        }
        Vec3 look = player.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        look = look.lengthSqr() < 1.0e-3 ? new Vec3(0.0, 0.0, 1.0) : look.normalize();
        Vec3 from = null;
        for (double far : new double[] {7.0, 5.5, 9.0, 4.0}) {
            for (double turn : new double[] {2.4, -2.4, 1.9, -1.9, 3.1, 1.3, -1.3}) {
                Vec3 at = Court.ground(level, player.position().add(look.yRot((float) turn).scale(far)), 3);
                if (from == null && at != null && Math.abs(at.y - player.getY()) < 3.0) {
                    from = at;
                }
            }
        }
        ThiefEntity who = from == null ? null : MagpieGuild.THIEF.get().create(level, EntitySpawnReason.EVENT);
        if (who == null) {
            return false;
        }
        who.snapTo(from.x, from.y, from.z, 0.0f, 0.0f);
        who.setVariant(player.getRandom().nextInt(3));
        who.mood(ThiefEntity.HOME);
        who.stay("!");
        who.setPersistenceRequired();
        level.addFreshEntity(who);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y + 0.8, from.z, 16, 0.3, 0.6, 0.3, 0.01);
        VISITS.put(player.getUUID(), new Visit(who, player.getUUID()));
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        VISITS.values().removeIf(visit -> !tick(server, visit));
        if (server.getTickCount() % 200 == 117) {
            long today = PlayerRealms.day(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Guild guild = Guild.book(server).guilds.get(player.getUUID());
                if (guild != null && guild.job != null && guild.state == Guild.PACT && today >= guild.job.due() && TOLD.add(player.getUUID())) {
                    player.sendSystemMessage(Component.translatable("magpie.kingdomsatwar.job.back").withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    private static boolean tick(MinecraftServer server, Visit visit) {
        ThiefEntity who = visit.who;
        ServerPlayer player = server.getPlayerList().getPlayer(visit.player);
        visit.t++;
        if (who.isRemoved() || !who.isAlive()) {
            return false;
        }
        if (visit.leaves && visit.t > 26 || visit.t > WAITS || player == null || player.level() != who.level() || player.distanceTo(who) > 40.0f) {
            Smoke.burst((ServerLevel) who.level(), who.position());
            who.discard();
            return false;
        }
        if (visit.leaves) {
            return true;
        }
        who.eyes(player.getEyePosition());
        double far = player.distanceTo(who);
        if (!visit.there) {
            if (far < 2.9 || visit.t > 160) {
                visit.there = true;
                who.go(null, 0.0);
                who.stay("!wartet");
                who.act("verbeugt");
                if (far < 6.0) {
                    offer(player, who);
                }
            } else if (visit.t % 10 == 1) {
                who.go(player.position(), 0.7);
            }
        }
        return true;
    }

    /** Gehört er zu niemandem im Nest? Dann ist es einer, den man gerufen hat. */
    private static @Nullable Visit visit(ThiefEntity who) {
        for (Visit visit : VISITS.values()) {
            if (visit.who == who) {
                return visit;
            }
        }
        return null;
    }

    static void talk(ServerPlayer player, ThiefEntity who) {
        Visit visit = visit(who);
        if (visit != null && visit.player.equals(player.getUUID()) && !visit.leaves) {
            offer(player, who);
        }
    }

    private static void leave(ThiefEntity who) {
        Visit visit = visit(who);
        if (visit != null) {
            visit.leaves = true;
            visit.t = 0;
            who.act("verbeugt");
        }
    }

    // =====================================================================================
    // Aufträge
    // =====================================================================================

    private static void say(ServerPlayer player, ThiefEntity who, Component text, List<TalkPayload.Choice> choices) {
        TalkPayload.say(player, who, Component.translatable("magpie.kingdomsatwar.title"), new ItemStack(MagpieGuild.FEATHER.get()),
                Component.translatable("magpie.kingdomsatwar." + (who.leads() ? "mistress" : "thief") + ".role"), text, choices);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("magpie.kingdomsatwar." + key, args);
    }

    private static TalkPayload.Choice choice(Component text, int price, boolean open) {
        return new TalkPayload.Choice(text, price, open);
    }

    /** Hat jemand Arbeit für sie? Erst kommt, wie der letzte Auftrag ausging. */
    static void offer(ServerPlayer player, ThiefEntity who) {
        MinecraftServer server = player.level().getServer();
        Guild guild = Guild.of(server, player.getUUID());
        ASKS.remove(player.getUUID());
        if (guild.state != Guild.PACT) {
            return;
        }
        if (guild.job != null) {
            if (PlayerRealms.day(server) < guild.job.due()) {
                say(player, who, text("talk.busy"), List.of());
                return;
            }
            Component report = report(player, guild, guild.job);
            guild.job = null;
            TOLD.remove(player.getUUID());
            Guild.save(server);
            say(player, who, report, List.of(choice(text("choice.more"), 0, true)));
            return;
        }
        List<TalkPayload.Choice> choices = new ArrayList<>();
        boolean work = !realms(player).isEmpty();
        for (Job job : Job.values()) {
            choices.add(choice(text("job." + job.id()), job.price, work));
        }
        choices.add(choice(text("choice.end"), 0, true));
        choices.add(choice(text("choice.nothing"), 0, true));
        say(player, who, text(who.leads() ? "talk.pact" : "talk.contact"), choices);
    }

    /** Die Reiche in der Gegend, das nächste zuerst (ohne die, die er selbst erobert hat). */
    private static List<Realm> realms(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        Town town = Towns.of(overworld.getServer()).byOwner(player.getUUID());
        BlockPos from = player.level() == overworld ? player.blockPosition() : town != null && town.hasBanner() ? town.banner() : player.blockPosition();
        RealmState state = RealmState.of(overworld);
        Map<Realm, Double> far = new HashMap<>();
        for (RealmMap.Site site : RealmMap.around(overworld, from, CELLS)) {
            far.putIfAbsent(site.realm(), Math.hypot(site.x() - from.getX(), site.z() - from.getZ()));
        }
        for (Map.Entry<Realm, ChunkPos> great : RealmLocator.all(overworld).entrySet()) {
            far.putIfAbsent(great.getKey(), Math.hypot(great.getValue().getMiddleBlockX() - from.getX(), great.getValue().getMiddleBlockZ() - from.getZ()));
        }
        return far.entrySet().stream().filter(entry -> !state.isConquered(entry.getKey())).sorted(Map.Entry.comparingByValue()).limit(REALMS).map(Map.Entry::getKey).toList();
    }

    private static @Nullable BlockPos seat(ServerLevel overworld, Realm realm) {
        RealmMap.Site site = RealmMap.site(overworld, realm);
        if (site != null) {
            return new BlockPos(site.x(), 64, site.z());
        }
        ChunkPos great = RealmLocator.find(overworld, realm);
        return great == null ? null : new BlockPos(great.getMiddleBlockX(), 64, great.getMiddleBlockZ());
    }

    static void answered(ServerPlayer player, ThiefEntity who, int option) {
        MinecraftServer server = player.level().getServer();
        Guild guild = Guild.of(server, player.getUUID());
        if (guild.state != Guild.PACT || option < 0) {
            return;
        }
        Ask ask = ASKS.remove(player.getUUID());
        if (ask != null) {
            if (option < ask.realms.size()) {
                assign(player, who, guild, ask.job, ask.realms.get(option));
            } else {
                offer(player, who);
            }
            return;
        }
        Job[] jobs = Job.values();
        if (guild.job != null) {
            offer(player, who);
        } else if (option < jobs.length) {
            ServerLevel overworld = server.overworld();
            List<Realm> realms = realms(player);
            List<TalkPayload.Choice> choices = new ArrayList<>();
            for (Realm realm : realms) {
                boolean open = jobs[option] != Job.RUMOURS || !realm.great() && Hold.mood(overworld, realm) != Hold.Mood.TORN;
                choices.add(choice(realm.shortName(), jobs[option].price, open && Coins.canAfford(player, jobs[option].price)));
            }
            choices.add(choice(text("choice.other"), 0, true));
            ASKS.put(player.getUUID(), new Ask(jobs[option], realms));
            say(player, who, text("where." + jobs[option].id()), choices);
        } else if (option == jobs.length) {
            guild.state = Guild.THIEVES;
            guild.next = PlayerRealms.day(server) + 3;
            Guild.save(server);
            say(player, who, text("talk.ended"), List.of());
            leave(who);
        } else {
            leave(who);
        }
    }

    private static void assign(ServerPlayer player, ThiefEntity who, Guild guild, Job job, Realm realm) {
        ServerLevel overworld = player.level().getServer().overworld();
        if (job == Job.RUMOURS && realm.great() || !Coins.pay(player, job.price)) {
            return;
        }
        RandomSource random = player.getRandom();
        boolean works = job != Job.STEAL || random.nextInt(100) < chance(overworld, realm);
        guild.job = new Guild.Job(job.id(), realm.id(), PlayerRealms.day(overworld.getServer()) + 1, works, job == Job.STEAL ? loot(realm, random) : 0);
        TOLD.remove(player.getUUID());
        Guild.save(overworld.getServer());
        Achievements.grant(player, "kingdoms/magpie_job");
        say(player, who, text("talk.going." + job.id(), realm.shortName()), List.of());
        leave(who);
    }

    /** In so vielen von hundert Fällen kommen sie heil zurück: Große Reiche haben bessere Wachen, ein wankendes Reich hat andere Sorgen. */
    static int chance(ServerLevel level, Realm realm) {
        int chance = switch (realm.kind()) {
            case BARONY -> 86;
            case COUNTY, MARCH -> 76;
            case DUCHY, PRINCIPALITY -> 66;
            case KINGDOM -> 54;
        };
        return chance + (realm.great() || Hold.mood(level, realm) == Hold.Mood.FIRM ? 0 : 10);
    }

    /** Sein Anteil (Bronze). */
    private static int loot(Realm realm, RandomSource random) {
        int most = switch (realm.kind()) {
            case BARONY -> 60;
            case COUNTY, MARCH -> 90;
            case DUCHY, PRINCIPALITY -> 130;
            case KINGDOM -> 200;
        };
        return most / 2 + random.nextInt(most / 2 + 1);
    }

    /** Wie es ausging – und was davon bleibt. */
    private static Component report(ServerPlayer player, Guild guild, Guild.Job done) {
        ServerLevel overworld = player.level().getServer().overworld();
        Realm realm = io.github.sirschrolli.kingdomsatwar.war.fall.Successions.now(Realm.byId(done.realm()));
        Job job = Job.of(done.kind());
        if (job == null) {
            return text("talk.contact");
        }
        return switch (job) {
            case SCOUT -> scouted(player, overworld, realm);
            case STEAL -> {
                if (!done.works()) {
                    Goodwill.add(overworld, realm, player.getUUID(), -CAUGHT);
                    yield text("report.steal.caught", realm.shortName());
                }
                Coins.give(player, done.reward());
                yield text("report.steal", realm.shortName(), Coins.format(done.reward()));
            }
            case RUMOURS -> {
                Hold.shake(overworld, realm, 15 + player.getRandom().nextInt(8), Hold.Cause.RUMOURS);
                yield text("report.rumours." + Hold.mood(overworld, realm).id(), realm.shortName());
            }
            case SPOIL -> {
                if (!guild.gates.contains(realm.id())) {
                    guild.gates.add(realm.id());
                }
                yield text("report.spoil", realm.shortName());
            }
        };
    }

    private static Component scouted(ServerPlayer player, ServerLevel overworld, Realm realm) {
        UUID id = player.getUUID();
        BlockPos seat = seat(overworld, realm);
        MutableComponent out = Component.empty().append(seat == null ? text("report.scout.nowhere", realm.shortName()) : text("report.scout", realm.shortName(), Bounties.direction(player.blockPosition(), seat)));
        out.append(" ").append(text("report.scout.guards." + realm.kind().id()));
        Hold.Mood mood = Hold.mood(overworld, realm);
        out.append(" ").append(mood == Hold.Mood.FIRM ? text("report.scout.firm") : Hold.reason(Hold.trouble(overworld, realm).ordinal()));
        Town town = Towns.of(overworld.getServer()).byOwner(id);
        WarState.War war = town == null ? null : WarPlans.against(overworld, town.id());
        boolean atWar = RealmState.of(overworld).atWar(realm, id);
        out.append(" ").append(text(war != null && war.allies().contains(realm) ? "report.scout.marches" : atWar ? "report.scout.war" : "report.scout.peace"));
        return out.append(" ").append(text("report.scout.you", Goodwill.mood(overworld, realm, id).displayName()));
    }

    /** Haben sie diesem Reich die Speicher verdorben? Dann hält die Burg nur halb so lange durch (einmal). */
    public static boolean spoiled(ServerLevel level, UUID player, Realm realm) {
        Guild guild = Guild.book(level.getServer()).guilds.get(player);
        if (guild == null || !guild.gates.remove(realm.id())) {
            return false;
        }
        Guild.save(level.getServer());
        return true;
    }

    // =====================================================================================
    // Der Hehler, und was die Elster dem gibt, der sie besiegt
    // =====================================================================================

    private static final int[] PRICES = {12, 9, 18, 60};

    static List<TalkPayload.Choice> wares(ServerPlayer player) {
        List<TalkPayload.Choice> out = new ArrayList<>();
        for (int i = 0; i < PRICES.length; i++) {
            out.add(choice(text("ware." + i), PRICES[i], Coins.canAfford(player, PRICES[i])));
        }
        return out;
    }

    static void buys(ServerPlayer player, ThiefEntity who, int option) {
        if (option < 0 || option >= PRICES.length || !Coins.pay(player, PRICES[option])) {
            return;
        }
        ServerLevel level = player.level();
        ItemStack bought = switch (option) {
            case 0 -> new ItemStack(MagpieGuild.SMOKE_BALL.get(), 3);
            case 1 -> new ItemStack(MagpieGuild.BELL_STRING.get(), 3);
            case 2 -> new ItemStack(MagpieGuild.TRINKET.get(), 4);
            default -> {
                var table = level.getServer().reloadableRegistries().getLootTable(ModLootTables.MAGPIE_WARES);
                List<ItemStack> found = table.getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY));
                yield found.isEmpty() ? new ItemStack(MagpieGuild.SMOKE_BALL.get(), 6) : found.getFirst();
            }
        };
        level.playSound(null, who.blockPosition(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.NEUTRAL, 0.7f, 1.2f);
        Component name = bought.getHoverName();
        int count = bought.getCount();
        Heists.give(player, bought);
        who.act("nickt");
        say(player, who, text("talk.sold", count, name), wares(player));
    }

    /** Ihr Ring (wer ihn schon hat, bekommt Gold). */
    static void trophy(ServerPlayer player) {
        ItemStack ring = new ItemStack(AccessoryItems.get(Accessory.MAGPIE_RING));
        if (player.getInventory().hasAnyMatching(stack -> stack.is(ring.getItem())) || io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories.wears(player, Accessory.MAGPIE_RING)) {
            Coins.give(player, 162);
        } else {
            Heists.give(player, ring);
        }
    }

    // =====================================================================================
    // Prüfen und vorführen
    // =====================================================================================

    public static @Nullable ThiefEntity contact(UUID player) {
        Visit visit = VISITS.get(player);
        return visit == null ? null : visit.who;
    }

    public static void stop() {
        VISITS.values().forEach(visit -> visit.who.discard());
        VISITS.clear();
        ASKS.clear();
        TOLD.clear();
    }
}
