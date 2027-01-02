package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.embassy.Embassies;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Diebeszug (seit 2.0): In mancher Nacht, wenn der Herr der Siedlung daheim ist, schleichen drei Elstern heran. Einer räumt eine Truhe des Lagers aus (nur Glänzendes, nie alles, und nie
 * hinter einem Schloss), einer steht Schmiere, einer hilft tragen. Zurück bleibt nur eine Feder. Angekündigt wird nichts. Wer sie bemerkt, kann sie überraschen, verjagen oder jagen: Der mit
 * dem Sack ist langsamer. Verloren ist nichts: Was sie mitnehmen, liegt in ihrem {@link Nest}.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Heists {
    private static final long FROM = 14_000L;
    private static final long UNTIL = 21_000L;
    /** In so vielen von hundert Nächten, in denen sie kommen könnten, kommen sie. */
    private static final int CHANCE = 45;
    /** So viele Stapel nehmen sie höchstens mit, und von jedem höchstens die Hälfte. */
    private static final int STACKS = 4;
    /** So lange (Ticks) räumt er die Truhe aus; wann der Deckel aufgeht und wann er einsteckt (Bewegung „raeumt_aus“). */
    private static final int WORK = 106;
    private static final int LID = 7;
    private static final int GRAB = 74;
    /** So lange macht einer sich klein, wenn er jemanden sieht, bevor er davonrennt. */
    private static final int FREEZE = 30;

    private enum Stage {COMES, WORKS, LEAVES, FLEES}

    private static final class Heist {
        final ResourceKey<Level> dimension;
        final UUID owner;
        final String town;
        final BlockPos chest;
        final Vec3 out;
        /** 0: der Dieb, 1: der Schmiere steht, 2: der Helfer. */
        final List<ThiefEntity> crew = new ArrayList<>();
        final List<Vec3> spots = new ArrayList<>();
        final List<ItemStack> haul = new ArrayList<>();
        Stage stage = Stage.COMES;
        int t;
        int freeze;
        int pause;
        boolean alarm;
        boolean open;

        Heist(ResourceKey<Level> dimension, UUID owner, String town, BlockPos chest, Vec3 out) {
            this.dimension = dimension;
            this.owner = owner;
            this.town = town;
            this.chest = chest;
            this.out = out;
        }

        void stage(Stage stage) {
            this.stage = stage;
            this.t = 0;
        }
    }

    private static final Map<UUID, Heist> RUNNING = new HashMap<>();
    /** Für Vorführungen und Prüfungen: Sie bemerken niemanden. */
    public static boolean blind;

    private Heists() {}

    // =====================================================================================
    // Wann sie kommen
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 100 == 61) {
            night(server);
        }
        for (Map.Entry<UUID, Heist> entry : List.copyOf(RUNNING.entrySet())) {
            Heist heist = entry.getValue();
            ServerLevel level = server.getLevel(heist.dimension);
            if (level == null || !tick(level, heist)) {
                vanish(heist);
                RUNNING.remove(entry.getKey());
            }
        }
    }

    private static void night(MinecraftServer server) {
        long hour = Math.floorMod(server.overworld().getOverworldClockTime(), 24_000L);
        if (hour < FROM || hour > UNTIL) {
            return;
        }
        long today = PlayerRealms.day(server);
        for (ServerPlayer host : server.getPlayerList().getPlayers()) {
            Town town = Towns.of(server).byOwner(host.getUUID());
            if (town == null || RUNNING.containsKey(host.getUUID()) || !town.hasBanner() || host.isSpectator() || !host.isAlive() || !host.level().dimension().equals(town.dimension())
                    || !town.banner().closerToCenterThan(host.position(), town.radius() + 24.0)) {
                continue;
            }
            Guild guild = Guild.of(server, host.getUUID());
            if (guild.next > today || guild.state == Guild.PACT) {
                continue;
            }
            guild.state = Guild.THIEVES;                                                        // (die Vertriebenen sind zurück)
            guild.next = today + 1;
            if (host.getRandom().nextInt(100) < CHANCE && send(host.level(), host.getUUID(), town, host.getRandom().nextDouble() * Math.PI * 2.0)) {
                guild.next = today + 4 + host.getRandom().nextInt(4);
                guild.raids++;
            }
            Guild.save(server);
        }
    }

    /** Glänzt es? Münzen, Edles und Steine; Werkzeug, Rüstung und Schmuck lassen sie liegen. */
    static boolean shines(ItemStack stack) {
        return !stack.isEmpty() && stack.getMaxStackSize() > 1 && (Coins.value(stack) > 0 || stack.is(Tags.Items.GEMS) || stack.is(Tags.Items.NUGGETS_GOLD) || stack.is(Tags.Items.INGOTS_GOLD)
                || stack.is(Tags.Items.RAW_MATERIALS_GOLD) || stack.is(Items.GOLDEN_APPLE) || stack.is(Items.GOLDEN_CARROT) || stack.is(Tags.Items.INGOTS_COPPER) || stack.is(Items.GLOWSTONE_DUST));
    }

    private static int shine(Container chest) {
        int sum = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            ItemStack stack = chest.getItem(i);
            sum += shines(stack) ? Math.min(32, stack.getCount()) * (stack.is(Tags.Items.INGOTS_COPPER) || stack.is(Items.GLOWSTONE_DUST) ? 1 : 4) : 0;
        }
        return sum;
    }

    /** Drei machen sich auf, aus dieser Richtung. {@code false}: Es gibt nichts zu holen oder keinen Weg. */
    public static boolean send(ServerLevel level, UUID owner, Town town, double from) {
        BlockPos chest = null;
        int best = 7;
        for (BlockPos pos : TownStorage.containers(level, town)) {
            Container container = BarrelLocks.container(level.getBlockEntity(pos));
            int shine = container == null ? 0 : shine(container);
            if (shine > best && side(level, pos) != null) {
                best = shine;
                chest = pos;
            }
        }
        Vec3 start = Embassies.border(level, town, from);
        return chest != null && start != null && send(level, owner, town.name(), chest, start);
    }

    /** Die freie Seite, an der man vor der Truhe kniet. */
    private static @Nullable Vec3 side(ServerLevel level, BlockPos chest) {
        BlockState state = level.getBlockState(chest);
        List<Direction> order = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        if (state.hasProperty(ChestBlock.FACING)) {
            order.sort(java.util.Comparator.comparingInt(d -> d == state.getValue(ChestBlock.FACING) ? 0 : 1));
        }
        for (Direction d : order) {
            Vec3 at = Vec3.atBottomCenterOf(chest).add(d.getStepX() * 1.05, 0.0, d.getStepZ() * 1.05);
            Vec3 on = Court.ground(level, at, 1);
            if (on != null && Math.abs(on.y - chest.getY()) < 0.6) {
                return on;
            }
        }
        return null;
    }

    public static boolean send(ServerLevel level, UUID owner, String town, BlockPos chest, Vec3 start) {
        Vec3 knees = side(level, chest);
        if (knees == null) {
            return false;
        }
        Heist heist = new Heist(level.dimension(), owner, town, chest.immutable(), start);
        Vec3 in = Vec3.atBottomCenterOf(chest).subtract(start).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 aside = new Vec3(-in.z, 0.0, in.x);
        Vec3 away = knees.subtract(Vec3.atBottomCenterOf(chest)).multiply(1.0, 0.0, 1.0).normalize();
        heist.spots.add(knees);
        heist.spots.add(spot(level, knees, away.scale(4.5).add(aside.scale(2.0)), away.scale(3.0), away.scale(1.4).add(aside.scale(1.4))));
        heist.spots.add(spot(level, knees, away.scale(1.3).subtract(aside.scale(1.2)), away.scale(1.6), aside.scale(-1.6)));
        for (int i = 0; i < 3; i++) {
            Vec3 at = Court.ground(level, start.subtract(in.scale(1.6 * i)).add(aside.scale(i == 1 ? 1.0 : i == 2 ? -0.8 : 0.0)), 4);
            ThiefEntity thief = MagpieGuild.THIEF.get().create(level, EntitySpawnReason.EVENT);
            if (thief == null) {
                return false;
            }
            Vec3 on = at == null ? start : at;
            float yaw = (float) (Math.atan2(in.z, in.x) * 180.0 / Math.PI) - 90.0f;
            thief.snapTo(on.x, on.y, on.z, yaw, 0.0f);
            thief.setYBodyRot(yaw);
            thief.setYHeadRot(yaw);
            thief.finalizeSpawn(level, level.getCurrentDifficultyAt(thief.blockPosition()), EntitySpawnReason.EVENT, null);
            thief.setVariant(i);
            thief.mood(ThiefEntity.SNEAKS);
            level.addFreshEntity(thief);
            heist.crew.add(thief);
        }
        for (int i = 0; i < 3; i++) {
            heist.crew.get(i).go(heist.spots.get(i), 0.62);
        }
        RUNNING.put(owner, heist);
        KingdomsAtWar.LOGGER.info("[Elstern] unterwegs zu einer Truhe in {} bei {}", town, chest.toShortString());
        return true;
    }

    private static Vec3 spot(ServerLevel level, Vec3 around, Vec3... tries) {
        for (Vec3 off : tries) {
            Vec3 at = Court.ground(level, around.add(off), 2);
            if (at != null) {
                return at;
            }
        }
        return around;
    }

    // =====================================================================================
    // Der Zug
    // =====================================================================================

    private static boolean tick(ServerLevel level, Heist heist) {
        heist.t++;
        heist.crew.removeIf(thief -> thief.isRemoved() || thief.isCaptive() || !thief.isAlive());
        if (heist.crew.isEmpty()) {
            return false;
        }
        if (heist.stage != Stage.FLEES && heist.freeze == 0 && heist.t % 4 == 0) {
            guards(level, heist);
            watch(level, heist);
        }
        if (heist.stage == Stage.FLEES) {
            return flees(level, heist);
        }
        if (heist.freeze > 0) {
            if (--heist.freeze == 0) {
                if (seen(level, heist) != null) {
                    flee(level, heist);
                } else {
                    heist.crew.forEach(thief -> thief.go(target(heist, thief), 0.62));           // niemand mehr da: weiter
                }
            }
            return true;
        }
        ThiefEntity first = heist.crew.getFirst();
        switch (heist.stage) {
            case COMES -> {
                if (heist.pause > 0) {
                    if (--heist.pause == 0) {
                        heist.crew.forEach(thief -> thief.go(target(heist, thief), 0.62));
                    }
                } else if (heist.t % 170 == 90 && !first.there(8.0)) {
                    // sie halten an und horchen
                    heist.pause = 44;
                    heist.crew.forEach(thief -> thief.go(null, 0.0));
                    first.act("lauscht");
                }
                for (ThiefEntity thief : heist.crew) {
                    thief.stay(thief.getNavigation().isDone() && heist.pause == 0 ? "lauert" : "");
                }
                if (heist.pause == 0 && (first.there(0.8) || heist.t > 1_500 && first.there(3.0))) {
                    first.go(null, 0.0);
                    first.stay("");
                    first.eyes(Vec3.atCenterOf(heist.chest));
                    first.act("raeumt_aus");
                    heist.stage(Stage.WORKS);
                    for (ThiefEntity thief : heist.crew) {
                        if (thief != first) {
                            thief.eyes(thief.position().add(thief.position().subtract(Vec3.atCenterOf(heist.chest)).normalize().scale(5.0)).add(0.0, 1.2, 0.0));
                        }
                    }
                } else if (heist.t > 2_400) {
                    leave(heist);
                }
            }
            case WORKS -> {
                if (heist.t == LID) {
                    lid(level, heist, true);
                }
                if (heist.t == GRAB) {
                    grab(level, heist, first);
                }
                for (ThiefEntity thief : heist.crew) {
                    if (thief != first) {
                        thief.stay(thief.there(1.2) ? "lauert" : "");
                    }
                }
                if (heist.t == WORK) {
                    lid(level, heist, false);
                    if (heist.haul.isEmpty()) {
                        leave(heist);
                    } else {
                        first.act("schultert");
                    }
                }
                if (heist.t == WORK + 11 && !heist.haul.isEmpty()) {
                    first.pack(heist.haul);
                }
                if (heist.t >= WORK + 18) {
                    if (heist.crew.size() > 1) {
                        heist.crew.get(1).act("winkt_ran");
                    }
                    leave(heist);
                }
            }
            case LEAVES -> {
                boolean gone = heist.t > 1_600;
                if (heist.t > 30) {
                    gone |= heist.crew.stream().allMatch(thief -> thief.there(3.0) || far(level, thief, 40.0));
                }
                if (gone) {
                    KingdomsAtWar.LOGGER.info("[Elstern] sind mit {} Stapeln davon", heist.haul.size());
                    return false;
                }
            }
            default -> {
            }
        }
        return true;
    }

    private static Vec3 target(Heist heist, ThiefEntity thief) {
        return heist.stage == Stage.LEAVES ? heist.out : heist.spots.get(Math.min(2, Math.max(0, thief.getVariant())));
    }

    private static boolean far(ServerLevel level, ThiefEntity thief, double far) {
        return level.getNearestPlayer(thief, far) == null;
    }

    private static void leave(Heist heist) {
        heist.stage(Stage.LEAVES);
        for (ThiefEntity thief : heist.crew) {
            thief.stay("");
            thief.eyes(null);
            thief.go(heist.out, 0.66);
        }
    }

    private static void lid(ServerLevel level, Heist heist, boolean open) {
        BlockState state = level.getBlockState(heist.chest);
        if (heist.open == open || !level.isLoaded(heist.chest)) {
            return;
        }
        heist.open = open;
        level.blockEvent(heist.chest, state.getBlock(), 1, open ? 1 : 0);
        level.playSound(null, heist.chest, open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.28f, 0.8f);
    }

    /** Er greift zu: von höchstens vier Stapeln höchstens die Hälfte, das Wertvollste zuerst. An ihrer Stelle liegt dann eine Feder. */
    private static void grab(ServerLevel level, Heist heist, ThiefEntity thief) {
        Container chest = BarrelLocks.container(level.getBlockEntity(heist.chest));
        if (chest == null) {
            return;
        }
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (shines(chest.getItem(i))) {
                slots.add(i);
            }
        }
        slots.sort(java.util.Comparator.comparingInt(i -> -Coins.value(chest.getItem(i)) * 4 - (chest.getItem(i).is(Tags.Items.GEMS) ? 60 : 0) - (chest.getItem(i).is(Tags.Items.INGOTS_COPPER) ? -50 : 0)));
        for (int slot : slots.subList(0, Math.min(STACKS, slots.size()))) {
            ItemStack stack = chest.getItem(slot);
            heist.haul.add(chest.removeItem(slot, (stack.getCount() + 1) / 2));
        }
        if (heist.haul.isEmpty()) {
            return;
        }
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (chest.getItem(i).isEmpty()) {
                chest.setItem(i, new ItemStack(MagpieGuild.FEATHER.get()));
                break;
            }
        }
        chest.setChanged();
        Guild guild = Guild.of(level.getServer(), heist.owner);
        heist.haul.forEach(stack -> guild.hoard.add(stack.copy()));
        Nest.seek(level, guild, heist.chest);
        Guild.save(level.getServer());
        level.playSound(null, thief.blockPosition(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.NEUTRAL, 0.35f, 1.3f);
    }


    // =====================================================================================
    // Bemerkt
    // =====================================================================================

    /** Wen sie gerade bemerken (der Herr der Siedlung, seine Freunde, jeder Spieler). */
    private static @Nullable ServerPlayer seen(ServerLevel level, Heist heist) {
        if (blind) {
            return null;
        }
        for (ServerPlayer player : level.players()) {
            for (ThiefEntity thief : heist.crew) {
                if (thief.notices(player)) {
                    return player;
                }
            }
        }
        return null;
    }

    private static void watch(ServerLevel level, Heist heist) {
        ServerPlayer player = seen(level, heist);
        if (player == null) {
            return;
        }
        ThiefEntity nearest = heist.crew.stream().min(java.util.Comparator.comparingDouble(thief -> thief.distanceToSqr(player))).orElseThrow();
        if (nearest.distanceTo(player) < 5.0 || heist.stage == Stage.WORKS || heist.alarm) {
            flee(level, heist);
            return;
        }
        // erst machen sie sich klein und hoffen, dass er vorbeigeht
        heist.freeze = FREEZE;
        level.playSound(null, nearest.blockPosition(), MagpieGuild.WHISTLE.get(), SoundSource.NEUTRAL, 0.5f, 1.0f);
        nearest.act("pfeift");
        for (ThiefEntity thief : heist.crew) {
            thief.go(null, 0.0);
            thief.stay("");
            if (thief != nearest) {
                thief.act("duckt");
            }
        }
    }

    /** Die eigenen Wachen und Soldaten: Wer einen aus der Nähe sieht, schlägt Alarm. */
    private static void guards(ServerLevel level, Heist heist) {
        if (heist.alarm || blind) {
            return;
        }
        for (ThiefEntity thief : heist.crew) {
            List<SoldierEntity> guards = level.getEntitiesOfClass(SoldierEntity.class, thief.getBoundingBox().inflate(7.0), soldier -> soldier.isAlive() && !soldier.isSleeping()
                    && soldier.hasLineOfSight(thief));
            if (!guards.isEmpty()) {
                heist.alarm = true;
                SoldierEntity guard = guards.getFirst();
                level.playSound(null, guard.blockPosition(), ModSounds.TROOP_HORN_SCOUT.get(), SoundSource.NEUTRAL, 1.8f, 1.0f);
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(heist.owner);
                if (owner != null) {
                    owner.sendSystemMessage(Component.translatable("magpie.kingdomsatwar.alarm", guard.getDisplayName()).withStyle(ChatFormatting.RED));
                }
                flee(level, heist);
                return;
            }
        }
    }

    /** Eine Rauchkugel, und sie rennen in alle Richtungen. */
    private static void flee(ServerLevel level, Heist heist) {
        if (heist.stage == Stage.FLEES) {
            return;
        }
        boolean worked = heist.stage == Stage.WORKS;
        if (worked && heist.t > GRAB && !heist.haul.isEmpty() && !heist.crew.isEmpty()) {
            heist.crew.getFirst().pack(heist.haul);
        }
        lid(level, heist, false);
        heist.stage(Stage.FLEES);
        heist.freeze = 0;
        RandomSource random = level.getRandom();
        int i = 0;
        double base = Math.atan2(heist.out.z - heist.chest.getZ(), heist.out.x - heist.chest.getX());
        for (ThiefEntity thief : heist.crew) {
            thief.stay("");
            thief.eyes(null);
            thief.act("rauch");
            thief.go(null, 0.0);
            double a = base + (i - 1) * 1.1 + random.nextDouble() * 0.3;
            Vec3 to = Court.ground(level, thief.position().add(Math.cos(a) * 46.0, 0.0, Math.sin(a) * 46.0), 12);
            heist.spots.set(Math.min(2, i), to == null ? heist.out : to);
            i++;
        }
    }

    private static boolean flees(ServerLevel level, Heist heist) {
        if (heist.t == 6) {
            for (ThiefEntity thief : heist.crew) {
                Smoke.burst(level, thief.position());
            }
        }
        if (heist.t == 11) {
            int i = 0;
            for (ThiefEntity thief : heist.crew) {
                thief.mood(ThiefEntity.RUNS);
                thief.go(heist.spots.get(Math.min(2, i++)), thief.isLoaded() ? 1.12 : 1.34);
            }
        }
        if (heist.t > 60) {
            for (ThiefEntity thief : List.copyOf(heist.crew)) {
                if (thief.there(3.0) && far(level, thief, 14.0) || far(level, thief, 34.0)) {
                    puff(level, thief);
                    thief.discard();
                    heist.crew.remove(thief);
                }
            }
        }
        return heist.t < 900 && !heist.crew.isEmpty();
    }

    private static void puff(ServerLevel level, Entity thief) {
        level.sendParticles(ParticleTypes.SMOKE, thief.getX(), thief.getY() + 0.8, thief.getZ(), 12, 0.25, 0.5, 0.25, 0.01);
    }

    private static void vanish(Heist heist) {
        for (ThiefEntity thief : heist.crew) {
            if (!thief.isRemoved() && !thief.isCaptive() && thief.level() instanceof ServerLevel level) {
                puff(level, thief);
                thief.discard();
            }
        }
    }

    // =====================================================================================
    // Erwischt
    // =====================================================================================

    private static @Nullable Heist of(ThiefEntity thief) {
        for (Heist heist : RUNNING.values()) {
            if (heist.crew.contains(thief)) {
                return heist;
            }
        }
        return null;
    }

    /** Hat er ihn überrascht? Ja, solange der ihn nicht bemerkt hat (oder gerade am Boden kauert). */
    static boolean surprises(ServerLevel level, ThiefEntity thief, ServerPlayer player) {
        Heist heist = of(thief);
        return heist != null && heist.stage != Stage.FLEES && player.distanceTo(thief) < 3.4;
    }

    /** Jemand hat einen getroffen: Die anderen lassen ihn im Stich. */
    static void struck(ServerLevel level, ThiefEntity thief, @Nullable Entity by) {
        Heist heist = of(thief);
        if (heist != null) {
            flee(level, heist);
        }
    }

    /** Einer ist an eine Glöckchenschnur gestoßen, die der Burgherr aufgehängt hat: Jetzt ist es vorbei mit der Heimlichkeit. */
    static void rang(ServerLevel level, ThiefEntity thief) {
        Heist heist = of(thief);
        if (heist != null) {
            heist.alarm = true;
            flee(level, heist);
        }
    }

    static void caught(ServerLevel level, ThiefEntity thief) {
        Heist heist = of(thief);
        if (heist == null) {
            return;
        }
        heist.crew.remove(thief);
        ServerPlayer player = (ServerPlayer) level.getNearestPlayer(thief, 8.0);
        if (player != null) {
            Achievements.grant(player, "kingdoms/caught_thief");
        }
        flee(level, heist);
    }

    /** Diese Sachen liegen wieder vor dem Bestohlenen: Sie sind nicht im Nest. */
    static void back(ServerLevel level, ThiefEntity thief, List<ItemStack> sack) {
        if (sack.isEmpty()) {
            return;
        }
        for (Guild guild : Guild.book(level.getServer()).guilds.values()) {
            if (sack.stream().allMatch(stack -> guild.hoard.stream().anyMatch(other -> ItemStack.matches(stack, other)))) {
                for (ItemStack stack : sack) {
                    for (int i = 0; i < guild.hoard.size(); i++) {
                        if (ItemStack.matches(stack, guild.hoard.get(i))) {
                            guild.hoard.remove(i);
                            break;
                        }
                    }
                }
                Guild.save(level.getServer());
                return;
            }
        }
    }

    /** Was er einem erzählt, der ihn erwischt hat. */
    static void talk(ServerPlayer player, ThiefEntity thief) {
        boolean irons = player.getInventory().hasAnyMatching(stack -> stack.is(Jails.SHACKLES.get()));
        List<TalkPayload.Choice> choices = List.of(new TalkPayload.Choice(Component.translatable("magpie.kingdomsatwar.caught.nest"), 0, true),
                new TalkPayload.Choice(Component.translatable("magpie.kingdomsatwar.caught.jail"), 0, irons), new TalkPayload.Choice(Component.translatable("magpie.kingdomsatwar.caught.free"), 0, true));
        TalkPayload.say(player, thief, Component.translatable("magpie.kingdomsatwar.title"), new ItemStack(MagpieGuild.FEATHER.get()), Component.translatable("magpie.kingdomsatwar.thief.role"),
                Component.translatable("magpie.kingdomsatwar.caught.line." + Math.floorMod(thief.getUUID().hashCode(), 4)), choices);
    }

    static void answered(ServerPlayer player, ThiefEntity thief, int option) {
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        UUID owner = owner(level, player);
        Guild guild = Guild.of(server, owner);
        switch (option) {
            case 0 -> {
                // er verrät, wo sie wohnen – und darf gehen
                Nest.seek(level, guild, player.blockPosition());
                give(player, new ItemStack(MagpieGuild.FEATHER.get()));
                player.sendSystemMessage(Component.translatable("magpie.kingdomsatwar.told").withStyle(ChatFormatting.GRAY));
                off(level, thief);
            }
            case 1 -> {
                for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                    if (stack.is(Jails.SHACKLES.get())) {
                        stack.consume(1, player);
                        thief.bind(level, player);
                        return;
                    }
                }
            }
            case 2 -> {
                guild.mercy++;
                player.sendSystemMessage(Component.translatable("magpie.kingdomsatwar.spared").withStyle(ChatFormatting.GRAY));
                off(level, thief);
            }
            default -> {
            }
        }
        Guild.save(server);
    }

    private static UUID owner(ServerLevel level, ServerPlayer player) {
        Town town = Towns.of(level.getServer()).at(level.dimension(), player.blockPosition());
        return town != null && town.owner() != null ? town.owner() : player.getUUID();
    }

    static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** Er darf laufen: eine Verbeugung, eine Rauchwolke, und er ist fort. */
    private static void off(ServerLevel level, ThiefEntity thief) {
        Smoke.burst(level, thief.position());
        thief.discard();
    }

    // =====================================================================================
    // Prüfen und vorführen
    // =====================================================================================

    public static List<ThiefEntity> crew(UUID owner) {
        Heist heist = RUNNING.get(owner);
        return heist == null ? List.of() : List.copyOf(heist.crew);
    }

    public static String stage(UUID owner) {
        Heist heist = RUNNING.get(owner);
        return heist == null ? "" : heist.stage.name();
    }

    public static int age(UUID owner) {
        Heist heist = RUNNING.get(owner);
        return heist == null ? -1 : heist.t;
    }

    public static void stop() {
        RUNNING.values().forEach(Heists::vanish);
        RUNNING.clear();
        blind = false;
    }

    /** Ist er (auch) noch frei? Für die Prüfung. */
    static boolean free(BanditEntity thief) {
        return !thief.isCaptive() && !thief.isRemoved();
    }
}
