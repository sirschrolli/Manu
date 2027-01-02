package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Mission;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Outcome;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Rule;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Tax;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Herrschen (seit 3.0.4): Wer eine Siedlung regiert, legt Steuern fest, die jeden Morgen in die Stadtkasse fließen – je höher, desto
 * unzufriedener die Bürger. Sinkt ihre Stimmung unter {@value #UNREST}, gärt es; jeden Morgen kann dann ein Aufstand losbrechen: Ein Teil
 * der Bürger greift zu Werkzeug und Fackel und geht auf den Herrn, seine Mitregenten und ihre Soldaten los. Wer besiegt wird, gibt auf
 * (er stirbt nicht); sind alle besiegt, ist der Aufstand niedergeschlagen – senkt der Herr die Steuern ganz, legen sie die Waffen nieder.
 *
 * <p>Die Dörfer im eigenen Land (Lehensdörfer) zahlen jeden Tag {@value #FIEF_TRIBUTE} Bronze in die Stadtkasse und stellen auf Ruf
 * den Heerbann – Bauern mit Spieß und Bogen, die einen Tag lang mitziehen. Ein gekrönter Herrscher erlässt Gesetze (je mit Vor- und
 * Nachteil), und jeder Herr kann Spione in die Reiche schicken, die er kennt: Kriegspläne stehlen, sabotieren, Gerüchte streuen.
 */
public final class Reign {
    /** So zufrieden sind die Bürger einer neuen Siedlung. */
    public static final int START_MOOD = 60;
    /** Darunter gärt es: Jeden Morgen kann ein Aufstand losbrechen. */
    public static final int UNREST = 25;
    /** Je Prozentpunkt unter {@link #UNREST} die Wahrscheinlichkeit eines Aufstands am Morgen. */
    private static final float UPRISING_PER_POINT = 0.04f;
    /** Mindestens so viele Bürger braucht ein Aufstand. */
    private static final int UPRISING_MIN_RESIDENTS = 3;
    public static final int MAX_REBELS = 6;
    /** So zufrieden (mindestens) sind die Bürger nach einem niedergeschlagenen Aufstand … */
    public static final int QUELLED_MOOD = 40;
    /** … und so viel zufriedener, wenn der Herr die Steuern erlässt und sie die Waffen niederlegen. */
    public static final int APPEASED_BONUS = 10;
    /** Hungern viele Bürger, sinkt die Stimmung jeden Tag so viel. */
    public static final int HUNGER_MOOD = -5;
    /** Was jedes Lehensdorf am Tag in die Stadtkasse zahlt (Bronze). */
    public static final int FIEF_TRIBUTE = 4;
    /** Standgeld: Was jeder Händler am Markt am Tag in die Stadtkasse legt (Bronze; seit 1.0 Beta 17). */
    public static final int MARKET_FEE = 2;
    /** Festtage kosten jeden Tag so viel aus der Stadtkasse (1 Silber). */
    public static final int FEAST_COST = 9;
    /** In der Stadtkasse liegt höchstens, was in einer Woche einkommt (mindestens 1 Gold). */
    public static final int TREASURY_DAYS = 7;
    /** So viele Tage werden höchstens nachgerechnet (wenn die Zeit gesprungen ist). */
    private static final int MAX_CATCH_UP = 7;
    /** Der Heerbann: so viele Mann je Lehensdorf (mit Wehrpflicht einer mehr), aus höchstens so vielen Dörfern … */
    public static final int LEVY_PER_FIEF = 2;
    public static final int LEVY_FIEFS = 3;
    /** … für einen Tag; gerufen werden darf er alle drei Tage (mit Wehrpflicht alle zwei). */
    public static final long LEVY_TIME = 24000L;
    public static final int LEVY_COOLDOWN = 3;
    /** Ein Spion kostet 2 Silber und ist einen halben Tag unterwegs; was er erreicht, wirkt drei Tage. */
    public static final int SPY_COST = 18;
    public static final long SPY_TIME = 12000L;
    public static final long SPY_EFFECT = 3L * 24000L;
    /** So oft gelingt eine Mission (vor den Eigenschaften des Reichs). */
    public static final float SPY_CHANCE = 0.65f;
    /** Gestohlene Kriegspläne: so viel härter treffen die eigenen Soldaten die Krieger des Reichs. */
    public static final float INTEL_BONUS = 1.15f;
    /** Sabotage: so stark schlagen die Krieger des Reichs noch zu. */
    public static final float SABOTAGE_WEAKNESS = 0.8f;
    /** Marktrecht: so viel mehr Steuern (in Viertel) und so viel mehr Rabatt bei den Händlern im eigenen Land (Prozent). */
    public static final int MARKET_RABATT = 5;
    /** Wie weit um den Herrn herum die Bürger im Aufstand nach ihm suchen. */
    private static final double RIOT_RANGE = 24.0;

    private Reign() {}

    /** Ergebnis einer Handlung im Stadtfenster. */
    public record Result(boolean success, Component message) {}

    // =====================================================================================
    // Lesen
    // =====================================================================================

    public static Rule rule(MinecraftServer server, UUID town) {
        return ReignState.of(server).rule(town);
    }

    public static @Nullable Rule ruleIfPresent(MinecraftServer server, @Nullable UUID town) {
        return town == null ? null : ReignState.of(server).ruleIfPresent(town);
    }

    /** Der wievielte Tag es ist. */
    public static long day(MinecraftServer server) {
        return PlayerRealms.day(server);
    }

    /** Die Steuer der Bürger an einem Tag (Bronze); mit Marktrecht ein Viertel mehr. */
    public static int taxes(Town town, Rule rule) {
        int base = rule.tax().perHead() * town.residents().size();
        return rule.decree() == Decree.MARKET ? (base * 5 + 3) / 4 : base;
    }

    /** Das Standgeld der Händler am Markt (seit 1.0 Beta 17) – es kommt auch herein, wenn der Herr keine Steuern nimmt. */
    public static int market(Town town) {
        return MARKET_FEE * TownLife.employed(town, Profession.MERCHANT);
    }

    /** Was am Tag in die Stadtkasse fließt: Steuern, Standgeld und der Zins der Lehensdörfer (im Aufstand nichts). */
    public static int income(Town town, Rule rule) {
        return rule.rising() ? 0 : taxes(town, rule) + market(town) + rule.fiefs() * FIEF_TRIBUTE;
    }

    /** Wie viel die Stadtkasse fasst: was in einer Woche einkommt, mindestens 1 Gold. */
    public static int capacity(Town town, Rule rule) {
        return Math.max(81, TREASURY_DAYS * (taxes(town, rule) + market(town) + rule.fiefs() * FIEF_TRIBUTE));
    }

    /** Was Steuer und Erlass jeden Tag mit der Stimmung machen. */
    public static int trend(Rule rule) {
        return rule.tax().mood() + rule.decree().mood();
    }

    /**
     * Wie sich die Stimmung jeden Tag ändert (ohne Hunger): Steuer, Erlass und seit 1.0 Beta 17 auch, wie es sich in der Siedlung lebt
     * ({@link TownLife#comforts}).
     */
    public static int trend(@Nullable ServerLevel level, Town town, Rule rule) {
        return trend(rule) + TownLife.comfort(level, town);
    }

    /** Wird morgen früh vielleicht ein Aufstand losbrechen (in Prozent)? */
    public static int uprisingChance(Town town, Rule rule) {
        if (rule.rising() || rule.mood() >= UNREST || rule.decree() == Decree.HARSH_LAW || town.residents().size() < UPRISING_MIN_RESIDENTS) {
            return 0;
        }
        return Math.min(100, Math.round((UNREST - rule.mood()) * UPRISING_PER_POINT * 100.0f));
    }

    /** Wie viele Mann der Heerbann stellt. */
    public static int levySize(Rule rule) {
        int per = rule.decree() == Decree.CONSCRIPTION ? LEVY_PER_FIEF + 1 : LEVY_PER_FIEF;
        return per * Math.min(LEVY_FIEFS, rule.fiefs());
    }

    /** In wie vielen Tagen der Heerbann wieder gerufen werden darf (0: jetzt). */
    public static int levyWait(MinecraftServer server, Rule rule) {
        if (rule.levyDay() == Long.MIN_VALUE) {
            return 0;
        }
        int cooldown = rule.decree() == Decree.CONSCRIPTION ? LEVY_COOLDOWN - 1 : LEVY_COOLDOWN;
        return (int) Math.max(0L, rule.levyDay() + cooldown - day(server));
    }

    /** Wie oft eine Mission im Reich gelingt (zerstrittene und schwach besetzte Höfe sind leichter, wehrhafte schwerer). */
    public static float spyChance(Realm realm) {
        float chance = SPY_CHANCE;
        if (realm.has(Realm.Trait.QUARRELSOME)) {
            chance += 0.15f;
        }
        if (realm.has(Realm.Trait.UNDERMANNED)) {
            chance += 0.1f;
        }
        if (realm.has(Realm.Trait.STALWART)) {
            chance -= 0.1f;
        }
        return Mth.clamp(chance, 0.3f, 0.9f);
    }

    /** Die Reiche, in die der Spieler Spione schicken kann: die er kennt, die noch einen Herrscher haben und keinem gehören. */
    public static List<Realm> spyTargets(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        RealmState state = RealmState.of(overworld);
        List<Realm> out = new ArrayList<>();
        for (String id : player.getData(ModAttachments.REALMS_SEEN)) {
            Realm realm = Realm.byId(id);
            if (realm.id().equals(id) && !state.isConquered(realm) && !state.isLordFallen(realm) && !out.contains(realm)) {
                out.add(realm);
            }
        }
        return out;
    }

    // =====================================================================================
    // Was andere Teile der Mod fragen
    // =====================================================================================

    /** Die Regel der Siedlung, die {@code player} regiert ({@code null}: keine). */
    private static @Nullable Rule ruleOf(MinecraftServer server, @Nullable UUID player) {
        if (player == null) {
            return null;
        }
        Town town = Towns.of(server).ruledBy(player);
        return town == null ? null : ruleIfPresent(server, town.id());
    }

    /** Gilt in der Siedlung ein Erlass? */
    public static boolean decreed(MinecraftServer server, @Nullable Town town, Decree decree) {
        Rule rule = town == null ? null : ruleIfPresent(server, town.id());
        return rule != null && rule.decree() == decree && town.crowned();
    }

    /** Marktrecht: zusätzlicher Rabatt bei den Händlern im eigenen Land (Prozent). */
    public static int marketBonus(MinecraftServer server, Town land) {
        return decreed(server, land, Decree.MARKET) ? MARKET_RABATT : 0;
    }

    /** Frondienst: Bauen die Baumeister der Siedlung schneller? */
    public static boolean corvee(MinecraftServer server, @Nullable Town town) {
        return decreed(server, town, Decree.CORVEE);
    }

    /** Gestohlene Kriegspläne: Faktor für den Schaden, den die Soldaten von {@code owner} den Kriegern des Reichs zufügen. */
    public static float intelBonus(ServerLevel level, Realm realm, @Nullable UUID owner) {
        if (owner == null) {
            return 1.0f;
        }
        RealmState.Pact pact = RealmState.of(level).pactIfPresent(realm, owner);
        return pact != null && pact.intelUntil() > level.getGameTime() ? INTEL_BONUS : 1.0f;
    }

    /** Sabotage: Faktor für den Schaden, den die Krieger des Reichs austeilen. */
    public static float sabotage(ServerLevel level, Realm realm) {
        return RealmState.of(level).sabotaged(realm, level.getGameTime()) ? SABOTAGE_WEAKNESS : 1.0f;
    }

    /** Gerüchte: Gehen im Reich gerade Gerüchte über seine Schwäche um, die die Spione des Spielers gestreut haben? */
    public static boolean rumoured(ServerLevel level, Realm realm, @Nullable UUID player) {
        if (player == null) {
            return false;
        }
        RealmState.Pact pact = RealmState.of(level).pactIfPresent(realm, player);
        return pact != null && pact.rumourUntil() > level.getGameTime();
    }

    /** Sühnegeld für den Frieden mit dem Reich – mit Gerüchten ein Drittel weniger. */
    public static int peacePrice(ServerLevel level, Realm realm, UUID player) {
        int price = Diplomacy.peacePrice(level, realm);
        return rumoured(level, realm, player) ? price - price / 3 : price;
    }

    // =====================================================================================
    // Jeden Morgen
    // =====================================================================================

    /**
     * Alle fünf Sekunden (aus {@link RealmWar}): Spione zurückholen, Lehensdörfer zählen, Aufständische abgleichen – und an jedem
     * neuen Tag Steuern und Zins einnehmen, die Stimmung fortschreiben und vielleicht einen Aufstand auslösen.
     */
    public static void tick(ServerLevel overworld) {
        MinecraftServer server = overworld.getServer();
        ReignState state = ReignState.of(server);
        Towns towns = Towns.of(server);
        long day = day(server);
        long now = overworld.getGameTime();
        boolean changed = state.rules().keySet().removeIf(id -> towns.byId(id) == null);
        for (Town town : towns.all()) {
            if (!town.hasBanner()) {
                continue;
            }
            Rule rule = state.rule(town.id());
            if (rule.day() == Long.MIN_VALUE) {
                rule.setDay(day);
                changed = true;
            }
            if (now - rule.fiefsAt >= 1200L || now < rule.fiefsAt) {
                int fiefs = countFiefs(server, town);
                changed |= fiefs != rule.fiefs();
                rule.setFiefs(fiefs, now);
            }
            ReignState.Spy spy = rule.spy();
            if (spy != null && now >= spy.back()) {
                resolve(overworld, town, rule, spy);
                changed = true;
            }
            if (rule.rising() && rule.rebels().removeIf(id -> town.resident(id) == null)) {
                changed = true;
                if (!rule.rising()) {
                    quelled(server, town, rule);
                }
            }
            if (day > rule.day()) {
                newDay(server, town, rule, day);
                changed = true;
            }
        }
        if (changed) {
            state.save(server);
        }
    }

    /** Ein neuer Tag (oder mehrere, wenn die Zeit gesprungen ist). */
    private static void newDay(MinecraftServer server, Town town, Rule rule, long day) {
        int days = (int) Math.min(MAX_CATCH_UP, day - rule.day());
        rule.setDay(day);
        ServerLevel level = server.getLevel(town.dimension());
        boolean starving = starving(level, town);
        int comfort = TownLife.comfort(level, town);
        for (int i = 0; i < days; i++) {
            int income = income(town, rule);
            if (income > 0 && rule.treasury() < capacity(town, rule)) {
                rule.setTreasury(Math.min(capacity(town, rule), rule.treasury() + income));
            }
            if (rule.decree() == Decree.FEAST) {
                if (rule.treasury() >= FEAST_COST) {
                    rule.setTreasury(rule.treasury() - FEAST_COST);
                } else {
                    rule.setDecree(Decree.NONE, day);
                    tellRulers(server, town, Component.translatable("reign.kingdomsatwar.feast_over", name(town)).withStyle(ChatFormatting.YELLOW));
                }
            }
            if (!town.crowned() && rule.decree() != Decree.NONE) {
                rule.setDecree(Decree.NONE, day); // ohne Krone gilt kein Erlass
            }
            rule.setMood(rule.mood() + trend(rule) + comfort + (starving ? HUNGER_MOOD : 0));
        }
        if (rule.rising() || rule.mood() >= UNREST) {
            return;
        }
        int chance = uprisingChance(town, rule);
        if (level != null && chance > 0 && level.getRandom().nextInt(100) < chance && rise(level, town, rule)) {
            return;
        }
        // es gärt: der Herr erfährt es
        tellRulers(server, town, Component.translatable(rule.decree() == Decree.HARSH_LAW ? "reign.kingdomsatwar.unrest.law" : "reign.kingdomsatwar.unrest",
                name(town)).withStyle(ChatFormatting.YELLOW));
    }

    /** Hungert mindestens ein Drittel der Bürger (die gerade da sind)? */
    private static boolean starving(@Nullable ServerLevel level, Town town) {
        if (level == null) {
            return false;
        }
        int loaded = 0;
        int hungry = 0;
        for (Town.Resident r : town.residents()) {
            if (level.getEntity(r.entity()) instanceof CitizenEntity citizen) {
                loaded++;
                if (citizen.isHungry()) {
                    hungry++;
                }
            }
        }
        return loaded > 0 && hungry * 3 >= loaded;
    }

    /** Wie viele Dörfer im abgesteckten Land der Siedlung liegen (Vampirdörfer zählen nicht). */
    static int countFiefs(MinecraftServer server, Town town) {
        if (!town.dimension().equals(Level.OVERWORLD) || TownLand.stones(server, town.id()).size() < TownLand.MIN_STONES) {
            return 0;
        }
        ServerLevel overworld = server.overworld();
        int n = 0;
        for (VillageLocator.Found village : VillageLocator.within(overworld, town.banner(), TownLand.reach(server, town) + 48)) {
            if (!village.night() && TownLand.contains(server, town, Level.OVERWORLD, village.center())) {
                n++;
            }
        }
        return n;
    }

    // =====================================================================================
    // Aufstand
    // =====================================================================================

    /** Ein Aufstand bricht los: Ein Teil der Bürger, die gerade da sind, erhebt sich. Gibt zurück, ob es geschah. */
    static boolean rise(ServerLevel level, Town town, Rule rule) {
        return rise(level, town, rule, null);
    }

    /** Wie oben; {@code chosen}: genau diese Bürger erheben sich (für Vorführungen), sonst ein Drittel (zwei bis sechs). */
    private static boolean rise(ServerLevel level, Town town, Rule rule, @Nullable List<CitizenEntity> chosen) {
        List<CitizenEntity> present = new ArrayList<>();
        for (Town.Resident r : town.residents()) {
            if (level.getEntity(r.entity()) instanceof CitizenEntity citizen && citizen.isAlive() && (chosen == null || chosen.contains(citizen))) {
                present.add(citizen);
            }
        }
        if (present.size() < (chosen == null ? 2 : 1)) {
            return false;
        }
        int count = chosen != null ? present.size() : Math.min(present.size(), Mth.clamp(town.residents().size() / 3, 2, MAX_REBELS));
        if (chosen == null) {
            net.minecraft.util.Util.shuffle(present, level.getRandom());
        }
        rule.rebels().clear();
        for (CitizenEntity citizen : present.subList(0, count)) {
            citizen.rise();
            rule.rebels().add(citizen.getUUID());
        }
        rule.setRisen(count);
        MinecraftServer server = level.getServer();
        for (ServerPlayer ruler : rulers(server, town)) {
            ruler.sendSystemMessage(Component.translatable("reign.kingdomsatwar.uprising", name(town), count).withStyle(ChatFormatting.RED));
            ruler.sendSystemMessage(Component.translatable("reign.kingdomsatwar.uprising.hint").withStyle(ChatFormatting.GRAY));
            sound(ruler, SoundEvents.RAID_HORN, 0.5f, 0.85f);
        }
        return true;
    }

    /** Für Befehle und Tests: sofort einen Aufstand auslösen. */
    public static boolean forceUprising(ServerLevel level, Town town) {
        return forceUprising(level, town, null);
    }

    /** Für Vorführungen: sofort einen Aufstand dieser Bürger auslösen ({@code null}: wie am Morgen ein Drittel). */
    public static boolean forceUprising(ServerLevel level, Town town, @Nullable List<CitizenEntity> chosen) {
        Rule rule = rule(level.getServer(), town.id());
        boolean risen = rise(level, town, rule, chosen);
        ReignState.of(level.getServer()).save(level.getServer());
        return risen;
    }

    /** Wen ein Bürger im Aufstand angreift: den Herrn und die Mitregenten seiner Siedlung – und ihre Soldaten. */
    public static boolean oppressor(MinecraftServer server, CitizenEntity citizen, @Nullable Entity target) {
        Town town = citizen.town();
        if (town == null || target == null) {
            return false;
        }
        if (target instanceof Player player) {
            return town.mayManage(player.getUUID()) && !player.isSpectator() && !player.isCreative();
        }
        if (target instanceof SoldierEntity soldier) {
            UUID owner = soldier.getOwnerId();
            return owner != null && town.mayManage(owner);
        }
        return false;
    }

    /** Wird {@code citizen} von {@code attacker} (oder dessen Herrn) unterdrückt – für den Schutz der Besiegten. */
    public static boolean byRulers(CitizenEntity citizen, @Nullable Entity attacker) {
        Town town = citizen.town();
        if (town == null || attacker == null) {
            return false;
        }
        UUID lord = attacker instanceof Player player ? player.getUUID()
                : attacker instanceof OwnableEntity ownable && ownable.getOwnerReference() != null ? ownable.getOwnerReference().getUUID()
                : attacker instanceof net.minecraft.world.entity.projectile.Projectile projectile && projectile.getOwner() != null
                        ? lordOf(projectile.getOwner()) : null;
        return lord != null && town.mayManage(lord);
    }

    private static @Nullable UUID lordOf(Entity entity) {
        return PlayerRealms.lordOf(entity);
    }

    /** Soll dieser Bürger (noch) im Aufstand sein? 0: nein, 1: kämpfen, 2: hat aufgegeben und wartet, bis es vorbei ist. */
    public static int rebelState(MinecraftServer server, CitizenEntity citizen) {
        Rule rule = ruleIfPresent(server, citizen.getTownId());
        if (rule == null || !rule.rising()) {
            return 0;
        }
        return rule.rebels().contains(citizen.getUUID()) ? 1 : citizen.hasSurrendered() ? 2 : 0;
    }

    /** Ein Aufständischer gibt auf (oder fällt): Sind alle besiegt, ist der Aufstand niedergeschlagen. */
    public static void rebelDown(ServerLevel level, CitizenEntity citizen, @Nullable Entity by) {
        MinecraftServer server = level.getServer();
        Town town = citizen.town();
        Rule rule = ruleIfPresent(server, citizen.getTownId());
        if (town == null || rule == null || !rule.rebels().remove(citizen.getUUID())) {
            return;
        }
        if (by instanceof ServerPlayer player && citizen.isAlive()) {
            player.sendSystemMessage(Component.translatable("reign.kingdomsatwar.rebel_yields", citizen.getName(),
                    rule.risen() - rule.rebels().size(), rule.risen()).withStyle(ChatFormatting.GOLD), true);
        }
        if (!rule.rising()) {
            quelled(server, town, rule);
            for (ServerPlayer ruler : rulers(server, town)) {
                if (ruler.level() == level && ruler.distanceToSqr(citizen) < 64.0 * 64.0) {
                    Achievements.grant(ruler, "kingdoms/uprising");
                }
            }
        }
        ReignState.of(server).save(server);
    }

    /** Alle Aufständischen sind besiegt: Die Bürger kehren an die Arbeit zurück, verdrossen, aber still. */
    private static void quelled(MinecraftServer server, Town town, Rule rule) {
        rule.rebels().clear();
        rule.setMood(Math.max(rule.mood(), QUELLED_MOOD));
        calmAll(server, town);
        for (ServerPlayer ruler : rulers(server, town)) {
            ruler.sendSystemMessage(Component.translatable("reign.kingdomsatwar.quelled", name(town)).withStyle(ChatFormatting.GOLD));
            sound(ruler, SoundEvents.BELL_BLOCK, 0.6f, 0.9f);
        }
    }

    /** Der Herr erlässt die Steuern: Die Aufständischen legen die Waffen nieder. */
    private static void appeased(MinecraftServer server, Town town, Rule rule) {
        rule.rebels().clear();
        rule.setMood(rule.mood() + APPEASED_BONUS);
        calmAll(server, town);
        for (ServerPlayer ruler : rulers(server, town)) {
            ruler.sendSystemMessage(Component.translatable("reign.kingdomsatwar.appeased", name(town)).withStyle(ChatFormatting.GREEN));
        }
    }

    /** Alle Bürger der Siedlung, die gerade da sind, kommen zur Ruhe (die anderen, sobald sie wieder da sind). */
    private static void calmAll(MinecraftServer server, Town town) {
        ServerLevel level = server.getLevel(town.dimension());
        if (level == null) {
            return;
        }
        for (Town.Resident r : town.residents()) {
            if (level.getEntity(r.entity()) instanceof CitizenEntity citizen && citizen.rebelState() != 0) {
                citizen.calm();
            }
        }
    }

    // =====================================================================================
    // Was im Fenster angeklickt wird
    // =====================================================================================

    /** Die Steuer festsetzen (Herr und Mitregenten). */
    public static Result setTax(ServerPlayer player, Town town, int level) {
        if (!town.mayManage(player.getUUID()) || level < 0 || level >= Tax.values().length) {
            return fail("not_ruler");
        }
        MinecraftServer server = player.level().getServer();
        Rule rule = rule(server, town.id());
        Tax tax = Tax.values()[level];
        if (rule.tax() == tax) {
            return new Result(true, Component.translatable("reign.kingdomsatwar.tax.set", tax(tax)));
        }
        rule.setTax(tax);
        if (rule.rising() && tax == Tax.NONE) {
            appeased(server, town, rule);
        }
        ReignState.of(server).save(server);
        if (tax.perHead() > 0) {
            Achievements.grant(player, "kingdoms/taxes");
        }
        return new Result(true, Component.translatable("reign.kingdomsatwar.tax.set", tax(tax)));
    }

    /** Einen Erlass verkünden – nur ein gekrönter Herrscher, und nur einmal am Tag. */
    public static Result setDecree(ServerPlayer player, Town town, int index) {
        if (!town.mayManage(player.getUUID()) || index < 0 || index >= Decree.values().length) {
            return fail("not_ruler");
        }
        if (!town.crowned()) {
            return fail("not_crowned");
        }
        MinecraftServer server = player.level().getServer();
        Rule rule = rule(server, town.id());
        Decree decree = Decree.values()[index];
        long day = day(server);
        if (rule.decree() == decree) {
            return new Result(true, Component.translatable("reign.kingdomsatwar.decree.set." + decree.id()));
        }
        if (rule.decreeDay() == day) {
            return fail("decree_today");
        }
        if (decree == Decree.FEAST && rule.treasury() < FEAST_COST) {
            return new Result(false, Component.translatable("reign.kingdomsatwar.refused.feast", Coins.format(FEAST_COST)));
        }
        rule.setDecree(decree, day);
        ReignState.of(server).save(server);
        if (decree != Decree.NONE) {
            Achievements.grant(player, "kingdoms/decree");
            // ein Herold verkündet den Erlass allen, die gerade in der Siedlung sind
            Component herald = Component.translatable("reign.kingdomsatwar.decree.herald", name(town),
                    Component.translatable("reign.kingdomsatwar.decree." + decree.id())).withStyle(ChatFormatting.GOLD);
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (other.level().dimension().equals(town.dimension()) && town.contains(other.level().dimension(), other.blockPosition())) {
                    other.sendSystemMessage(herald);
                    sound(other, SoundEvents.NOTE_BLOCK_BELL, 0.5f, 0.8f);
                }
            }
        }
        return new Result(true, Component.translatable("reign.kingdomsatwar.decree.set." + decree.id()));
    }

    /** Die Stadtkasse leeren: Was darin liegt, kommt in den Geldbeutel. */
    public static Result collect(ServerPlayer player, Town town) {
        if (!town.mayManage(player.getUUID())) {
            return fail("not_ruler");
        }
        MinecraftServer server = player.level().getServer();
        Rule rule = rule(server, town.id());
        int amount = rule.treasury();
        if (amount <= 0) {
            return fail("empty");
        }
        rule.setTreasury(0);
        ReignState.of(server).save(server);
        Coins.give(player, amount);
        player.level().playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8f, 1.4f);
        Achievements.grant(player, "kingdoms/taxes");
        return new Result(true, Component.translatable("reign.kingdomsatwar.collected", Coins.format(amount)));
    }

    /**
     * Den Heerbann rufen: Aus jedem Lehensdorf (höchstens {@value #LEVY_FIEFS}) kommen {@value #LEVY_PER_FIEF} Bauern mit Spieß oder
     * Bogen (mit Wehrpflicht drei) und ziehen einen Tag lang mit dem Herrn.
     */
    public static Result levy(ServerPlayer player, Town town) {
        if (!town.mayManage(player.getUUID())) {
            return fail("not_ruler");
        }
        MinecraftServer server = player.level().getServer();
        Rule rule = rule(server, town.id());
        if (rule.fiefs() <= 0) {
            return fail("no_fiefs");
        }
        int wait = levyWait(server, rule);
        if (wait > 0) {
            return new Result(false, Component.translatable(wait == 1 ? "reign.kingdomsatwar.refused.levy_day" : "reign.kingdomsatwar.refused.levy_days", wait));
        }
        ServerLevel level = player.level();
        int size = levySize(rule);
        long until = level.getGameTime() + LEVY_TIME;
        RandomSource random = level.getRandom();
        int came = 0;
        for (int i = 0; i < size; i++) {
            SoldierType type = i % 3 == 2 ? SoldierType.ARCHER : SoldierType.SPEARMAN;
            SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.EVENT);
            if (soldier == null) {
                continue;
            }
            BlockPos spot = spotNear(level, player.blockPosition(), random);
            soldier.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, random.nextFloat() * 360.0f, 0.0f);
            soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.EVENT, null);
            soldier.setRank(0);
            soldier.setLevy(until);
            level.addFreshEntity(soldier);
            soldier.recruitIntoField(player);
            level.sendParticles(ParticleTypes.CLOUD, soldier.getX(), soldier.getY() + 0.4, soldier.getZ(), 6, 0.3, 0.2, 0.3, 0.02);
            came++;
        }
        if (came == 0) {
            return fail("no_fiefs");
        }
        rule.setLevyDay(day(server));
        ReignState.of(server).save(server);
        level.playSound(null, player.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.5f, 1.3f);
        Achievements.grant(player, "kingdoms/levy");
        Component message = Component.translatable("reign.kingdomsatwar.levy", came, Math.min(LEVY_FIEFS, rule.fiefs()));
        player.sendSystemMessage(message.copy().withStyle(ChatFormatting.GOLD));
        return new Result(true, message);
    }

    /** Eine freie Stelle in der Nähe, auf der ein Mann stehen kann (sonst die Stelle selbst). */
    private static BlockPos spotNear(ServerLevel level, BlockPos center, RandomSource random) {
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double r = 2.5 + random.nextDouble() * 3.5;
            int x = center.getX() + (int) Math.round(Math.cos(angle) * r);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * r);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, center.getY(), z));
            if (Math.abs(top.getY() - center.getY()) <= 3 && level.getBlockState(top.below()).isFaceSturdy(level, top.below(), net.minecraft.core.Direction.UP)
                    && level.getBlockState(top).isAir() && level.getBlockState(top.above()).isAir()) {
                return top;
            }
        }
        return center;
    }

    /** Einen Spion in ein Reich schicken (kostet {@value #SPY_COST} Bronze; einer zur Zeit je Siedlung). */
    public static Result spy(ServerPlayer player, Town town, String realmId, int missionIndex) {
        if (!town.mayManage(player.getUUID()) || missionIndex < 0 || missionIndex >= Mission.values().length) {
            return fail("not_ruler");
        }
        MinecraftServer server = player.level().getServer();
        Rule rule = rule(server, town.id());
        if (rule.spy() != null) {
            return fail("spy_away");
        }
        Realm realm = null;
        for (Realm candidate : spyTargets(player)) {
            if (candidate.id().equals(realmId)) {
                realm = candidate;
            }
        }
        if (realm == null) {
            return fail("unknown_realm");
        }
        if (!player.hasInfiniteMaterials()) {
            if (!Coins.canAfford(player, SPY_COST)) {
                return new Result(false, Component.translatable("reign.kingdomsatwar.refused.poor", Coins.format(SPY_COST)));
            }
            Coins.pay(player, SPY_COST);
        }
        Mission mission = Mission.values()[missionIndex];
        rule.setSpy(new ReignState.Spy(realm.id(), mission, player.getUUID(), player.level().getGameTime() + SPY_TIME));
        ReignState.of(server).save(server);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.8f);
        return new Result(true, Component.translatable("reign.kingdomsatwar.spy.sent." + mission.id(), realm.displayName()));
    }

    /** Der Spion ist zurück: Gelingt die Mission (oder misslingt sie – und wird er dabei gefasst)? */
    private static void resolve(ServerLevel overworld, Town town, Rule rule, ReignState.Spy spy) {
        RandomSource random = overworld.getRandom();
        Outcome outcome = random.nextFloat() < spyChance(Realm.byId(spy.realm())) ? Outcome.SUCCESS
                : random.nextBoolean() ? Outcome.FAILED : Outcome.CAUGHT;
        finish(overworld, town, rule, spy, outcome);
    }

    /** Für Tests und Vorführungen: den Spion der Siedlung sofort mit diesem Ausgang zurückkehren lassen. */
    public static boolean finishSpy(ServerLevel overworld, Town town, Outcome outcome) {
        Rule rule = rule(overworld.getServer(), town.id());
        ReignState.Spy spy = rule.spy();
        if (spy == null) {
            return false;
        }
        finish(overworld, town, rule, spy, outcome);
        ReignState.of(overworld.getServer()).save(overworld.getServer());
        return true;
    }

    /** Was er erreicht hat, wirkt sofort; der Herr erfährt es. */
    private static void finish(ServerLevel overworld, Town town, Rule rule, ReignState.Spy spy, Outcome outcome) {
        MinecraftServer server = overworld.getServer();
        rule.setSpy(null);
        Realm realm = Realm.byId(spy.realm());
        RealmState state = RealmState.of(overworld);
        long now = overworld.getGameTime();
        rule.setReport(new ReignState.Report(realm.id(), spy.mission(), outcome, now));
        ServerPlayer sender = server.getPlayerList().getPlayer(spy.sender());
        ServerPlayer reader = sender != null ? sender : server.getPlayerList().getPlayer(town.owner());
        List<Component> lines = new ArrayList<>();
        switch (outcome) {
            case SUCCESS -> {
                switch (spy.mission()) {
                    case PLANS -> {
                        for (UUID ruler : rulerIds(town, spy.sender())) {
                            RealmState.Pact pact = state.pact(realm, ruler);
                            pact.setIntelUntil(Math.max(pact.intelUntil(), now + SPY_EFFECT));
                        }
                        lines.add(Component.translatable("reign.kingdomsatwar.spy.plans", realm.displayName()).withStyle(ChatFormatting.GOLD));
                        lines.add(plansReport(overworld, town, realm).withStyle(ChatFormatting.GRAY));
                        // seit 2.0, Teil 10: und er hat sich unter den Hauptleuten umgehört
                        if (reader != null) {
                            var captain = io.github.sirschrolli.kingdomsatwar.war.captain.Captains.rumour(overworld, realm, reader, overworld.getRandom().nextFloat() < 0.6f);
                            if (captain != null) {
                                lines.add(Component.translatable("captain.kingdomsatwar.rumour", captain.fullName().withStyle(ChatFormatting.WHITE), captain.title()).withStyle(ChatFormatting.GRAY));
                            }
                        }
                    }
                    case SABOTAGE -> {
                        state.setSabotagedUntil(realm, Math.max(state.sabotagedUntil(realm), now + SPY_EFFECT));
                        lines.add(Component.translatable("reign.kingdomsatwar.spy.sabotage", realm.displayName()).withStyle(ChatFormatting.GOLD));
                    }
                    case RUMOURS -> {
                        for (UUID ruler : rulerIds(town, spy.sender())) {
                            RealmState.Pact pact = state.pact(realm, ruler);
                            pact.setRumourUntil(Math.max(pact.rumourUntil(), now + SPY_EFFECT));
                        }
                        io.github.sirschrolli.kingdomsatwar.war.fall.Hold.shake(overworld, realm, 16, io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Cause.RUMOURS);
                        lines.add(Component.translatable("reign.kingdomsatwar.spy.rumours", realm.displayName()).withStyle(ChatFormatting.GOLD));
                    }
                }
                state.save(overworld);
                if (reader != null) {
                    Achievements.grant(reader, "kingdoms/spy");
                }
            }
            case FAILED -> lines.add(Component.translatable("reign.kingdomsatwar.spy.failed", realm.displayName()).withStyle(ChatFormatting.GRAY));
            case CAUGHT -> {
                boolean already = state.atWar(realm, spy.sender());
                lines.add(Component.translatable(already ? "reign.kingdomsatwar.spy.caught_war" : "reign.kingdomsatwar.spy.caught",
                        realm.displayName(), state.ruler(realm)).withStyle(ChatFormatting.RED));
                Diplomacy.war(overworld, realm, spy.sender());
            }
        }
        if (reader != null) {
            for (Component line : lines) {
                reader.sendSystemMessage(line);
            }
            if (outcome == Outcome.CAUGHT) {
                sound(reader, SoundEvents.RAID_HORN, 0.4f, 0.8f);
            } else {
                sound(reader, SoundEvents.BOOK_PAGE_TURN, 1.0f, 1.1f);
            }
        }
    }

    /** Was die gestohlenen Kriegspläne verraten: wo die Burg liegt und wie viele Krieger sie bewachen. */
    static MutableComponent plansReport(ServerLevel overworld, Town town, Realm realm) {
        RealmState state = RealmState.of(overworld);
        int garrison = io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan.of(realm).garrison(realm).size();
        int standing = Math.max(0, garrison - state.fallen(realm));
        net.minecraft.world.level.ChunkPos seat = RealmWar.seatChunk(overworld, realm);
        if (seat == null) {
            return Component.translatable("reign.kingdomsatwar.spy.plans.guards", standing, garrison);
        }
        int dx = seat.getMiddleBlockX() - town.banner().getX();
        int dz = seat.getMiddleBlockZ() - town.banner().getZ();
        int distance = (int) Math.round(Math.sqrt((double) dx * dx + (double) dz * dz) / 10.0) * 10;
        return Component.translatable("reign.kingdomsatwar.spy.plans.where", distance, compass(dx, dz), name(town), seat.getMiddleBlockX(),
                seat.getMiddleBlockZ(), standing, garrison);
    }

    /** Die Himmelsrichtung (acht Striche) von einem Ort zum anderen. */
    public static Component compass(int dx, int dz) {
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        int index = Math.floorMod((int) Math.round(angle / 45.0), 8);
        String[] ids = {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};
        return Component.translatable("reign.kingdomsatwar.compass." + ids[index]);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static Result fail(String reason) {
        return new Result(false, Component.translatable("reign.kingdomsatwar.refused." + reason));
    }

    public static Component tax(Tax tax) {
        return Component.translatable("reign.kingdomsatwar.tax." + tax.id());
    }

    private static MutableComponent name(Town town) {
        return Component.literal(town.name()).withStyle(ChatFormatting.BOLD);
    }

    /** Der Herr und die Mitregenten, die gerade da sind. */
    private static List<ServerPlayer> rulers(MinecraftServer server, Town town) {
        List<ServerPlayer> out = new ArrayList<>();
        ServerPlayer lord = server.getPlayerList().getPlayer(town.owner());
        if (lord != null) {
            out.add(lord);
        }
        for (Town.CoRuler co : town.coRulers()) {
            ServerPlayer player = server.getPlayerList().getPlayer(co.id());
            if (player != null && !out.contains(player)) {
                out.add(player);
            }
        }
        return out;
    }

    /** Wer von den Erfolgen der Spione etwas hat: der Herr, die Mitregenten und wer den Spion geschickt hat. */
    private static List<UUID> rulerIds(Town town, UUID sender) {
        List<UUID> out = new ArrayList<>();
        out.add(town.owner());
        for (Town.CoRuler co : town.coRulers()) {
            out.add(co.id());
        }
        if (!out.contains(sender)) {
            out.add(sender);
        }
        return out;
    }

    private static void tellRulers(MinecraftServer server, Town town, Component message) {
        for (ServerPlayer ruler : rulers(server, town)) {
            ruler.sendSystemMessage(message);
        }
    }

    /** Ein Klang nur für diesen Spieler (an seinem Ohr). */
    private static void sound(ServerPlayer player, Holder<SoundEvent> sound, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS, player.getX(), player.getEyeY(), player.getZ(), volume, pitch,
                player.getRandom().nextLong()));
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        sound(player, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), volume, pitch);
    }

    /** Eine Siedlung gibt es nicht mehr. */
    public static void forget(MinecraftServer server, UUID town) {
        ReignState state = ReignState.of(server);
        if (state.forget(town)) {
            state.save(server);
        }
    }

    /** Ist {@code entity} ein lebendes Wesen, das zur Siedlung gehört? (für die Soldaten) */
    public static boolean rebelAgainst(LivingEntity target, @Nullable UUID owner) {
        return owner != null && target instanceof CitizenEntity citizen && citizen.isRebel() && citizen.town() != null
                && citizen.town().mayManage(owner);
    }
}
