package io.github.sirschrolli.kingdomsatwar.court;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.network.NobleViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Courtiers;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import org.jspecify.annotations.Nullable;

/**
 * Verschwörungen (seit 2.0): Jemand am Hof will den Herrn stürzen. Drei kommen in Frage, und jeder hat drei Merkmale (mit welcher Hand er schreibt, wonach er riecht, womit er siegelt). Drei
 * Hinweise gibt es: einen Brief ohne Namen, einen Bürger, der etwas gesehen hat, und ein Treffen in der Nacht, das man belauschen kann. Angeklagt wird auf dem Thron. Wer zu lange wartet oder den
 * Falschen beschuldigt, bekommt nachts Besuch – und wer seine Soldaten in der Nähe hat, wird rechtzeitig gewarnt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Plots {
    /** Die Hinweise: der Brief (Hand), der Zeuge (Geruch), das Treffen (Siegel). */
    static final int LETTER = 1;
    static final int WITNESS = 2;
    static final int MEETING = 4;
    static final int ALL = LETTER | WITNESS | MEETING;
    /** So viele Tage hat er Zeit, ehe sie zuschlagen. */
    private static final int PATIENCE = 3;
    /** Frühestens so viele Tage nach einer Verschwörung beginnt die nächste. */
    private static final int QUIET = 9;
    private static final String[] OFFICES = {"steward", "cupbearer", "cook", "captain", "physician"};
    private static final int BOUNTY = 45;
    private static final double EARSHOT = 8.5;
    private static final int LISTEN = 70;

    /** Wer gerade nachts am Brunnen flüstert, und wer schon mit dem Dolch unterwegs ist (nicht gespeichert). */
    private static final Map<UUID, Whisper> WHISPERS = new HashMap<>();
    private static final Map<UUID, Strike> STRIKES = new HashMap<>();

    private Plots() {}

    /** Einer von dreien: ein Amt am Hof oder das Oberhaupt eines Hauses ({@code house} leer: keins). */
    public record Suspect(String name, boolean female, String office, String house, int hand, int scent, int wax) {
        static final Codec<Suspect> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Suspect::name), Codec.BOOL.optionalFieldOf("female", false).forGetter(Suspect::female),
                Codec.STRING.optionalFieldOf("office", "").forGetter(Suspect::office), Codec.STRING.optionalFieldOf("house", "").forGetter(Suspect::house),
                Codec.INT.fieldOf("hand").forGetter(Suspect::hand), Codec.INT.fieldOf("scent").forGetter(Suspect::scent), Codec.INT.fieldOf("wax").forGetter(Suspect::wax)
        ).apply(i, Suspect::new));

        /** Wie er aussieht (Bild und Figur). */
        public String look() {
            if (!this.house.isEmpty()) {
                return Nobles.house(this.house).look();
            }
            return switch (this.office) {
                case "steward" -> "scribe";
                case "cupbearer" -> "innkeeper";
                case "cook" -> "baker";
                case "captain" -> "mercenary";
                default -> "herbalist";
            };
        }

        public Component title() {
            return this.house.isEmpty() ? Component.translatable("plot.kingdomsatwar.office." + this.office + (this.female ? ".female" : ""))
                    : Component.translatable("plot.kingdomsatwar.office.house", Nobles.house(this.house).title());
        }
    }

    static final class Plot {
        static final Codec<Plot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Suspect.CODEC.listOf().fieldOf("suspects").forGetter(p -> p.suspects),
                Codec.INT.fieldOf("traitor").forGetter(p -> p.traitor),
                Codec.INT.optionalFieldOf("clues", 0).forGetter(p -> p.clues),
                Codec.LONG.fieldOf("strike").forGetter(p -> p.strike),
                Codec.INT.optionalFieldOf("wrong", 0).forGetter(p -> p.wrong),
                UUIDUtil.CODEC.optionalFieldOf("witness").forGetter(p -> java.util.Optional.ofNullable(p.witness)),
                Codec.BOOL.optionalFieldOf("over", false).forGetter(p -> p.over),
                Codec.LONG.optionalFieldOf("next", 0L).forGetter(p -> p.next)
        ).apply(i, Plot::new));

        final List<Suspect> suspects;
        final int traitor;
        int clues;
        /** An diesem Tag (nachts) schlagen sie zu. */
        long strike;
        /** Wen er schon zu Unrecht beschuldigt hat (Bits). */
        int wrong;
        @Nullable UUID witness;
        /** An diesem Tag haben sie sich zuletzt getroffen (nur einmal in der Nacht; nicht gespeichert). */
        long met = Long.MIN_VALUE;
        /** Aufgedeckt; ab {@code next} kann die nächste beginnen. */
        boolean over;
        long next;

        Plot(List<Suspect> suspects, int traitor, int clues, long strike, int wrong, java.util.Optional<UUID> witness, boolean over, long next) {
            this.suspects = List.copyOf(suspects);
            this.traitor = traitor;
            this.clues = clues;
            this.strike = strike;
            this.wrong = wrong;
            this.witness = witness.orElse(null);
            this.over = over;
            this.next = next;
        }

        Suspect culprit() {
            return this.suspects.get(this.traitor);
        }
    }

    private static final class Whisper {
        final List<CourtierEntity> people = new ArrayList<>();
        int heard;
        int age;
        /** So lange (Ticks) gehen sie schon auseinander (0: Sie flüstern noch). */
        int parting;
    }

    private static final class Strike {
        final List<UUID> men = new ArrayList<>();
        boolean alarm;
        boolean woken;
        int age;
    }

    static boolean knows(CourtierEntity who) {
        for (Whisper whisper : WHISPERS.values()) {
            if (whisper.people.contains(who)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Jemand fängt an zu flüstern
    // =====================================================================================

    /** Alle fünf Sekunden für jeden, der einen Hof hat. */
    static void pass(ServerPlayer lord, Nobles.Peers peers) {
        ServerLevel level = lord.level();
        MinecraftServer server = level.getServer();
        long day = PlayerRealms.day(server);
        Town town = Towns.of(server).ruledBy(lord.getUUID());
        if (town == null || !town.hasBanner() || lord.isSpectator() || !lord.isAlive()) {
            return;
        }
        Plot plot = peers.plot;
        boolean home = level.dimension().equals(town.dimension()) && town.banner().distSqr(lord.blockPosition()) < 64.0 * 64.0;
        if (plot == null || plot.over) {
            boolean sulky = peers.sworn.stream().anyMatch(s -> s.loyalty < Nobles.SULKY);
            // (ohne unzufriedenes Haus nur selten, und erst wenn sein Hof schon ein paar Tage besteht)
            if (home && day >= (plot == null ? 0L : plot.next) && Court.heard(server, lord.getUUID()) >= 10 && time(level) < 11_000L
                    && level.getRandom().nextInt(sulky ? 24 : 420) == 0) {
                begin(lord, peers, town);
            }
            return;
        }
        if (!home) {
            return;
        }
        long time = time(level);
        if ((plot.clues & WITNESS) == 0 && time < 12_500L) {
            witness(level, lord, plot, town);
        }
        if (day >= plot.strike && time > 14_500L && time < 22_000L && !STRIKES.containsKey(lord.getUUID()) && !WHISPERS.containsKey(lord.getUUID()) && lord.gameMode.isSurvival()) {
            strike(lord, plot);
        } else if ((plot.clues & MEETING) == 0 && plot.met != day && time > 13_200L && time < 18_500L && !WHISPERS.containsKey(lord.getUUID()) && !STRIKES.containsKey(lord.getUUID())
                && !lord.isSleeping() && level.getRandom().nextInt(6) == 0 && whisper(lord, town)) {
            plot.met = day;
        }
    }

    private static long time(ServerLevel level) {
        return Math.floorMod(level.getOverworldClockTime(), 24_000L);
    }

    static void begin(ServerPlayer lord, Nobles.Peers peers, Town town) {
        ServerLevel level = lord.level();
        MinecraftServer server = level.getServer();
        RandomSource random = level.getRandom();
        long day = PlayerRealms.day(server);
        // die Merkmale: Der Verräter teilt jedes mit einem der anderen, eines mit beiden – ein Hinweis allein genügt nie
        int[] a = {random.nextInt(3), random.nextInt(3), random.nextInt(3)};
        int shared = random.nextInt(3);
        int first = (shared + 1) % 3;
        int[][] marks = {a.clone(), a.clone(), a.clone()};
        marks[1][first] = (a[first] + 1 + random.nextInt(2)) % 3;
        marks[2][(shared + 2) % 3] = (a[(shared + 2) % 3] + 1 + random.nextInt(2)) % 3;
        List<Nobles.Sworn> houses = new ArrayList<>(peers.sworn);
        houses.sort(Comparator.comparingInt(s -> s.loyalty));
        List<String> offices = new ArrayList<>(List.of(OFFICES));
        List<Suspect> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            // der Unzufriedenste steht zuerst: Er ist es (gibt es keinen, ist es irgendein Amt)
            boolean noble = i < houses.size() && (i > 0 || houses.getFirst().loyalty < 50);
            if (noble) {
                Nobles.Sworn sworn = houses.get(i);
                out.add(new Suspect(sworn.head, sworn.female, "", sworn.house, marks[i][0], marks[i][1], marks[i][2]));
            } else {
                boolean female = random.nextBoolean();
                out.add(new Suspect(TownNames.citizen(random, female), female, offices.remove(random.nextInt(offices.size())), "", marks[i][0], marks[i][1], marks[i][2]));
            }
        }
        Suspect traitor = out.getFirst();
        java.util.Collections.shuffle(out, new java.util.Random(random.nextLong()));
        peers.plot = new Plot(out, out.indexOf(traitor), LETTER, day + PATIENCE, 0, java.util.Optional.empty(), false, 0L);
        Nobles.save(server);
        lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.letter").withStyle(ChatFormatting.DARK_PURPLE).append(" ").append(read()));
        level.playSound(null, lord.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 1.0f, 0.7f);
        KingdomsAtWar.LOGGER.info("Verschwörung am Hof von {} in {}", lord.getName().getString(), town.name());
    }

    private static MutableComponent read() {
        return Component.translatable("plot.kingdomsatwar.read").withStyle(style -> style.withColor(ChatFormatting.GREEN).withUnderlined(true).withClickEvent(new ClickEvent.RunCommand("/kaw adel"))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("plot.kingdomsatwar.read.tip"))));
    }

    private static void clue(ServerPlayer lord, Plot plot, int clue, String how, Object... args) {
        plot.clues |= clue;
        Nobles.save(lord.level().getServer());
        lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.clue." + how, args).withStyle(ChatFormatting.LIGHT_PURPLE));
        lord.sendSystemMessage(Component.literal("» ").append(hint(plot, clue)).withStyle(ChatFormatting.WHITE).append(" ").append(read()));
        lord.level().playSound(null, lord.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0f, 0.8f);
        if (plot.clues == ALL) {
            lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.enough").withStyle(ChatFormatting.GOLD));
        }
    }

    /** Was ein Hinweis verrät. */
    static Component hint(Plot plot, int clue) {
        Suspect who = plot.culprit();
        return switch (clue) {
            case LETTER -> Component.translatable("plot.kingdomsatwar.hint.hand." + who.hand);
            case WITNESS -> Component.translatable("plot.kingdomsatwar.hint.scent." + who.scent);
            default -> Component.translatable("plot.kingdomsatwar.hint.wax." + who.wax);
        };
    }

    // =====================================================================================
    // Der Zeuge
    // =====================================================================================

    /** Ein Bürger hat etwas gesehen: Über seinem Kopf blinkt es, aber nur für seinen Herrn. */
    private static void witness(ServerLevel level, ServerPlayer lord, Plot plot, Town town) {
        if (plot.witness != null && level.getEntity(plot.witness) instanceof CitizenEntity citizen && citizen.isAlive()) {
            level.sendParticles(lord, ParticleTypes.GLOW, true, false, citizen.getX(), citizen.getY() + citizen.getBbHeight() + 0.45, citizen.getZ(), 7, 0.12, 0.10, 0.12, 0.0);
            return;
        }
        List<CitizenEntity> awake = new ArrayList<>();
        for (Town.Resident resident : town.residents()) {
            if (level.getEntity(resident.entity()) instanceof CitizenEntity citizen && citizen.isAlive() && !citizen.isSleeping() && citizen.rebelState() == 0) {
                awake.add(citizen);
            }
        }
        if (!awake.isEmpty()) {
            boolean first = plot.witness == null;
            plot.witness = awake.get(level.getRandom().nextInt(awake.size())).getUUID();
            Nobles.save(level.getServer());
            if (first) {
                lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.witness", town.name()).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
    }

    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer lord) || event.getHand() != InteractionHand.MAIN_HAND || !(event.getTarget() instanceof CitizenEntity citizen)) {
            return;
        }
        Nobles.Peers peers = Nobles.known(lord.level().getServer(), lord.getUUID());
        if (peers != null && peers.plot != null && !peers.plot.over && citizen.getUUID().equals(peers.plot.witness) && (peers.plot.clues & WITNESS) == 0) {
            clue(lord, peers.plot, WITNESS, "witness", citizen.getDisplayName());
            citizen.playSound(ModSounds.humanYes(citizen.isFeminine()), 0.8f, citizen.getVoicePitch());
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    // =====================================================================================
    // Das Treffen in der Nacht
    // =====================================================================================

    /** Zwei mit Kapuze treffen sich am Rand der Siedlung; wer sich anschleicht, kann mithören. */
    static boolean whisper(ServerPlayer lord, Town town) {
        ServerLevel level = lord.level();
        RandomSource random = level.getRandom();
        for (int tries = 0; tries < 24; tries++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = 15.0 + random.nextDouble() * 14.0;
            Vec3 at = Court.ground(level, Vec3.atBottomCenterOf(town.banner()).add(Math.cos(a) * r, 0.0, Math.sin(a) * r), 7);
            if (at == null || at.distanceTo(lord.position()) < 13.0 || !level.canSeeSky(BlockPos.containing(at).above())) {
                continue;
            }
            Vec3 beside = Court.ground(level, at.add(1.5, 0.0, 0.3), 1);
            if (beside == null) {
                continue;
            }
            Whisper whisper = new Whisper();
            for (Vec3 spot : new Vec3[] {at, beside}) {
                CourtierEntity who = Courtiers.COURTIER.get().create(level, EntitySpawnReason.EVENT);
                if (who == null) {
                    return false;
                }
                who.become("dungeon_trader", "?", random.nextBoolean(), lord.getUUID());
                who.snapTo(spot.x, spot.y, spot.z, 0.0f, 0.0f);
                level.addFreshEntity(who);
                whisper.people.add(who);
            }
            WHISPERS.put(lord.getUUID(), whisper);
            lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.whisper", io.github.sirschrolli.kingdomsatwar.war.Reign.compass((int) (at.x - lord.getX()), (int) (at.z - lord.getZ())))
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            return true;
        }
        return false;
    }

    private static boolean whispers(ServerLevel level, ServerPlayer lord, Whisper whisper) {
        whisper.age++;
        CourtierEntity first = whisper.people.getFirst();
        CourtierEntity second = whisper.people.getLast();
        // (in den Prüfungen ist es immer Tag)
        boolean day = time(level) < 12_800L && !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer);
        if (!first.isAlive() || !second.isAlive() || first.isRemoved() || second.isRemoved() || lord.level() != level || whisper.age > 4000 || day) {
            return false;
        }
        if (whisper.parting > 0) {
            if (++whisper.parting > 90) {
                for (CourtierEntity who : whisper.people) {
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, who.getX(), who.getY() + 0.9, who.getZ(), 14, 0.3, 0.6, 0.3, 0.01);
                }
                return false;
            }
            return true;
        }
        first.face(second.getEyePosition());
        second.face(first.getEyePosition());
        if (whisper.age % 70 == 20) {
            CourtierEntity talks = whisper.age % 140 == 20 ? first : second;
            talks.act(whisper.age % 280 < 140 ? "redet_b" : "nickt");
            level.playSound(null, talks, ModSounds.humanNo(talks.isFeminine()), SoundSource.NEUTRAL, 0.22f, 0.7f);
        }
        double far = Math.min(lord.distanceTo(first), lord.distanceTo(second));
        boolean quiet = lord.isCrouching() || lord.isInvisible() || lord.getDeltaMovement().horizontalDistanceSqr() < 1.0e-4;
        if (far < 9.5 && !quiet || far < 2.6) {
            // entdeckt: Sie laufen fort, und heute erfährt er nichts mehr
            lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.spotted").withStyle(ChatFormatting.RED));
            level.playSound(null, first, ModSounds.humanNo(first.isFeminine()), SoundSource.NEUTRAL, 0.9f, 1.1f);
            part(level, lord, whisper, 0.95);
            return true;
        }
        if (far < EARSHOT && level.clip(new net.minecraft.world.level.ClipContext(lord.getEyePosition(), first.getEyePosition(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, lord)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
            whisper.heard++;
            if (whisper.heard % 10 == 1) {
                lord.sendOverlayMessage(Component.translatable("plot.kingdomsatwar.listening", "▮".repeat(Math.min(7, whisper.heard / 10)) + "▯".repeat(Math.max(0, 7 - whisper.heard / 10)))
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            if (whisper.heard >= LISTEN) {
                Nobles.Peers peers = Nobles.known(level.getServer(), lord.getUUID());
                if (peers != null && peers.plot != null && !peers.plot.over) {
                    clue(lord, peers.plot, MEETING, "meeting");
                    Achievements.grant(lord, "kingdoms/eavesdropper");
                }
                part(level, lord, whisper, 0.45);
            }
        }
        return true;
    }

    /** Sie gehen (oder rennen) auseinander, jeder vom Lauscher weg in eine andere Richtung, und verschwinden im Dunkeln. */
    private static void part(ServerLevel level, ServerPlayer lord, Whisper whisper, double pace) {
        whisper.parting = 1;
        for (int i = 0; i < whisper.people.size(); i++) {
            CourtierEntity who = whisper.people.get(i);
            Vec3 away = who.position().subtract(lord.position()).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            for (int turn : new int[] {42, 70, 15, 100}) {
                Vec3 to = Court.ground(level, who.position().add(away.yRot((float) Math.toRadians(i == 0 ? turn : -turn)).scale(15.0)), 6);
                if (to != null) {
                    who.send(to, pace);
                    break;
                }
            }
        }
    }

    // =====================================================================================
    // Die Attentäter
    // =====================================================================================

    /** Zwei mit Dolchen schleichen heran. */
    static void strike(ServerPlayer lord, Plot plot) {
        ServerLevel level = lord.level();
        RandomSource random = level.getRandom();
        Realm realm = Court.foe(level);
        Strike strike = new Strike();
        for (int i = 0; i < 2; i++) {
            Vec3 at = null;
            for (int tries = 0; tries < 20 && at == null; tries++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = 22.0 + random.nextDouble() * 10.0;
                at = Court.ground(level, lord.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r), 8);
            }
            RealmWarriorEntity man = at == null ? null : ModEntities.REALM_WARRIORS.get(WarriorRole.ASSASSIN).get().create(level, EntitySpawnReason.EVENT);
            if (man == null) {
                continue;
            }
            Realm colours = realm == null ? Realm.values()[random.nextInt(Realm.values().length)] : realm;
            BlockPos pos = BlockPos.containing(at);
            man.setRealm(colours);
            man.snapTo(at.x, at.y, at.z, lord.getYRot(), 0.0f);
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
            man.setRealm(colours);
            man.setCustomName(Component.translatable("plot.kingdomsatwar.assassin"));
            man.joinPatrol(pos, lord, level.getGameTime() + 3600L);
            man.setPersistenceRequired();
            level.addFreshEntity(man);
            man.setTarget(lord);
            strike.men.add(man.getUUID());
        }
        if (strike.men.isEmpty()) {
            return;
        }
        STRIKES.put(lord.getUUID(), strike);
        plot.strike = PlayerRealms.day(level.getServer()) + PATIENCE;
        Nobles.save(level.getServer());
        KingdomsAtWar.LOGGER.info("{} Attentäter sind unterwegs zu {}", strike.men.size(), lord.getName().getString());
    }

    /** {@code false}: Es ist vorbei. */
    private static boolean strikes(ServerLevel level, ServerPlayer lord, Strike strike) {
        strike.age++;
        List<RealmWarriorEntity> alive = new ArrayList<>();
        for (UUID id : strike.men) {
            if (level.getEntity(id) instanceof RealmWarriorEntity man && man.isAlive()) {
                alive.add(man);
            }
        }
        if (alive.isEmpty() && strike.age > 20) {
            Nobles.Peers peers = Nobles.known(level.getServer(), lord.getUUID());
            if (lord.isAlive() && peers != null && peers.plot != null && !peers.plot.over) {
                lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.survived").withStyle(ChatFormatting.GREEN));
                Achievements.grant(lord, "kingdoms/survived_assassins");
                int missing = ALL & ~peers.plot.clues;
                if (missing != 0) {
                    clue(lord, peers.plot, Integer.lowestOneBit(missing), "body");
                }
            }
            return false;
        }
        if (!lord.isAlive() || lord.level() != level || strike.age > 3600) {
            for (RealmWarriorEntity man : alive) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, man.getX(), man.getY() + 0.9, man.getZ(), 26, 0.35, 0.7, 0.35, 0.02);
                man.discard();
            }
            return false;
        }
        double near = alive.stream().mapToDouble(man -> man.distanceToSqr(lord)).min().orElse(1.0e9);
        if (!strike.alarm && strike.age % 10 == 0) {
            // eine Wache sieht sie kommen
            for (RealmWarriorEntity man : alive) {
                SoldierEntity guard = level.getEntitiesOfClass(SoldierEntity.class, man.getBoundingBox().inflate(15.0, 6.0, 15.0),
                        s -> s.isAlive() && !s.isSleeping() && lord.getUUID().equals(s.getOwnerId()) && s.hasLineOfSight(man)).stream().findFirst().orElse(null);
                if (guard != null) {
                    strike.alarm = true;
                    for (RealmWarriorEntity one : alive) {
                        one.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0, false, false));
                    }
                    guard.setTarget(man);
                    lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.alarm", guard.getDisplayName()).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                    level.playSound(null, guard, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 2.0f, 1.25f);
                    wake(lord, strike, false);
                    break;
                }
            }
        }
        if (!strike.woken && near < 5.5 * 5.5) {
            wake(lord, strike, !strike.alarm);
        }
        return true;
    }

    private static void wake(ServerPlayer lord, Strike strike, boolean close) {
        if (strike.woken) {
            return;
        }
        strike.woken = true;
        if (lord.isSleeping()) {
            lord.stopSleepInBed(true, true);
        }
        if (close) {
            lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.shadow").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            lord.level().playSound(null, lord.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.NEUTRAL, 1.4f, 1.2f);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (WHISPERS.isEmpty() && STRIKES.isEmpty() || !server.tickRateManager().runsNormally()) {
            return;
        }
        for (Iterator<Map.Entry<UUID, Whisper>> it = WHISPERS.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            ServerPlayer lord = server.getPlayerList().getPlayer(entry.getKey());
            if (lord == null || !whispers((ServerLevel) entry.getValue().people.getFirst().level(), lord, entry.getValue())) {
                entry.getValue().people.forEach(CourtierEntity::discard);
                it.remove();
            }
        }
        for (Iterator<Map.Entry<UUID, Strike>> it = STRIKES.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            ServerPlayer lord = server.getPlayerList().getPlayer(entry.getKey());
            if (lord == null || !strikes(lord.level(), lord, entry.getValue())) {
                it.remove();
            }
        }
    }

    // =====================================================================================
    // Die Anklage
    // =====================================================================================

    /** Was das Fenster davon zeigt ({@code null}: Es gibt keine Verschwörung). */
    static NobleViewPayload.@Nullable Case view(Nobles.Peers peers) {
        Plot plot = peers.plot;
        if (plot == null || plot.over) {
            return null;
        }
        List<Component> hints = new ArrayList<>();
        for (int clue : new int[] {LETTER, WITNESS, MEETING}) {
            hints.add((plot.clues & clue) != 0 ? hint(plot, clue) : Component.empty());
        }
        return new NobleViewPayload.Case(plot.suspects, hints, plot.wrong);
    }

    /** Der Herr klagt jemanden an; das geht nur auf seinem Thron. */
    public static void accuse(ServerPlayer lord, int number) {
        ServerLevel level = lord.level();
        MinecraftServer server = level.getServer();
        Nobles.Peers peers = Nobles.known(server, lord.getUUID());
        Plot plot = peers == null ? null : peers.plot;
        if (plot == null || plot.over || number < 0 || number >= plot.suspects.size() || (plot.wrong >> number & 1) != 0) {
            return;
        }
        if (!Court.enthroned(lord)) {
            lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.throne").withStyle(ChatFormatting.YELLOW));
            return;
        }
        Suspect who = plot.suspects.get(number);
        Town town = Towns.of(server).ruledBy(lord.getUUID());
        Component name = Component.literal(who.name()).withStyle(ChatFormatting.WHITE);
        if (number == plot.traitor) {
            plot.over = true;
            plot.next = PlayerRealms.day(server) + QUIET;
            Nobles.Sworn sworn = who.house().isEmpty() ? null : peers.of(who.house());
            if (sworn != null) {
                // das Haus bekommt ein neues Oberhaupt, und das weiß, was es ihm schuldet
                sworn.female = !sworn.female;
                sworn.head = TownNames.citizen(level.getRandom(), sworn.female);
                sworn.loyalty = 65;
                lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.right.house", name, who.title(), sworn.full()).withStyle(ChatFormatting.GREEN));
            } else {
                lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.right", name, who.title()).withStyle(ChatFormatting.GREEN));
            }
            Coins.give(lord, BOUNTY);
            Reputation.add(lord, 4);
            if (town != null) {
                Court.mood(server, town.id(), 8);
            }
            lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.reward", Coins.format(BOUNTY)).withStyle(ChatFormatting.GRAY));
            level.playSound(null, lord.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 0.8f, 1.0f);
            Achievements.grant(lord, "kingdoms/traitor_found");
        } else {
            plot.wrong |= 1 << number;
            plot.strike = PlayerRealms.day(server);
            Nobles.Sworn sworn = who.house().isEmpty() ? null : peers.of(who.house());
            if (sworn != null) {
                sworn.loyalty = Math.max(0, sworn.loyalty - 22);
            }
            if (town != null) {
                Court.mood(server, town.id(), -6);
            }
            lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.wrong", name, who.title()).withStyle(ChatFormatting.RED));
            lord.sendSystemMessage(Component.translatable("plot.kingdomsatwar.wrong.hint").withStyle(ChatFormatting.GRAY));
            level.playSound(null, lord.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.8f, 0.6f);
        }
        Nobles.save(server);
    }

    // =====================================================================================
    // Für Befehle, Prüfungen und Vorführungen
    // =====================================================================================

    /** Es beginnt sofort. */
    public static boolean force(ServerPlayer lord) {
        MinecraftServer server = lord.level().getServer();
        Town town = Towns.of(server).ruledBy(lord.getUUID());
        if (town == null) {
            return false;
        }
        begin(lord, Nobles.peers(server, lord.getUUID()), town);
        return true;
    }

    public static boolean forceWhisper(ServerPlayer lord) {
        Town town = Towns.of(lord.level().getServer()).ruledBy(lord.getUUID());
        return town != null && whisper(lord, town);
    }

    public static boolean forceStrike(ServerPlayer lord) {
        Nobles.Peers peers = Nobles.known(lord.level().getServer(), lord.getUUID());
        if (peers == null || peers.plot == null || peers.plot.over) {
            return false;
        }
        strike(lord, peers.plot);
        return true;
    }

    /** Die Wahrsagerin auf dem Jahrmarkt verrät einen Hinweis, der ihm noch fehlt ({@code null}: Niemand tuschelt, oder er weiß schon alles). */
    public static @Nullable Component reveal(ServerPlayer lord) {
        Nobles.Peers peers = Nobles.known(lord.level().getServer(), lord.getUUID());
        int missing = peers == null || peers.plot == null || peers.plot.over ? 0 : ALL & ~peers.plot.clues;
        if (missing == 0) {
            return null;
        }
        int clue = Integer.lowestOneBit(missing);
        clue(lord, peers.plot, clue, "oracle");
        return hint(peers.plot, clue);
    }

    /** Will ihn gerade jemand stürzen? */
    public static boolean running(ServerPlayer lord) {
        return traitor(lord.level().getServer(), lord.getUUID()) >= 0;
    }

    /** Wer es ist (−1: Es gibt keine Verschwörung), welche Hinweise er hat, ob sie vorbei ist. */
    public static int traitor(MinecraftServer server, UUID lord) {
        Nobles.Peers peers = Nobles.known(server, lord);
        return peers == null || peers.plot == null || peers.plot.over ? -1 : peers.plot.traitor;
    }

    public static int clues(MinecraftServer server, UUID lord) {
        Nobles.Peers peers = Nobles.known(server, lord);
        return peers == null || peers.plot == null ? 0 : peers.plot.clues;
    }

    public static List<Suspect> suspects(MinecraftServer server, UUID lord) {
        Nobles.Peers peers = Nobles.known(server, lord);
        return peers == null || peers.plot == null ? List.of() : peers.plot.suspects;
    }

    public static List<CourtierEntity> whisperers(UUID lord) {
        Whisper whisper = WHISPERS.get(lord);
        return whisper == null ? List.of() : List.copyOf(whisper.people);
    }

    public static boolean struck(UUID lord) {
        return STRIKES.containsKey(lord);
    }

    public static boolean alarmed(UUID lord) {
        Strike strike = STRIKES.get(lord);
        return strike != null && strike.alarm;
    }

    public static void reset(UUID lord) {
        Whisper whisper = WHISPERS.remove(lord);
        if (whisper != null) {
            whisper.people.forEach(CourtierEntity::discard);
        }
        STRIKES.remove(lord);
    }
}
