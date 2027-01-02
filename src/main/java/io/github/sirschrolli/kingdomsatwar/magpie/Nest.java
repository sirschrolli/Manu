package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowKnifeGoal;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Das Nest der Elstern (seit 2.0): ein toter, hohler Baum in der Wildnis, darunter ihre Halle. Solange jemand in der Nähe ist, sitzt dort die ganze Bande. Man kann sich hineinschleichen (an den
 * Glöckchen vorbei, und nicht gerade dann, wenn einer hersieht), man kann bezahlen, sich mit der Elster duellieren oder gegen alle zugleich kämpfen. Was sie einem gestohlen haben, liegt in der
 * Truhe hinter dem Gitter.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Nest {
    /** Der Bauplan (tools/schoepfung/nest.py); alle Maße hier zählen vom obersten Erdblock unter dem Baum aus. */
    public static final String PLAN = "nest";
    /** So hoch steht man in der Halle und auf dem Podest. */
    private static final double FLOOR = -11.0;
    private static final double DAIS = -10.0;
    /** So nah muss jemand sein, damit dort Leben ist; so lange (Ticks) ist es danach noch da. */
    private static final double ALIVE = 84.0;
    private static final int LINGERS = 300;
    /** So fern müssen alle sein, damit gebaut wird. */
    private static final double UNSEEN = 44.0;
    /** Was sie verlangt, wenn man sich hat erwischen lassen (Bronze), und so viel weniger für jeden, den man laufen ließ; was sie will, damit man an die Truhe darf. */
    private static final int HIRE = 162;
    private static final int THANKS = 40;
    private static final int RANSOM = 81;
    private static final int SEATS = 62;

    private enum Part {GUARD, DICE_A, DICE_B, THROWER, SLEEPER, COUNTER, DEALER}

    private enum Mode {CALM, FIGHT, DUEL, BEATEN, LEAVING}

    /** Die Wege des Wächters: wo er stehen bleibt und wohin er dann schaut. */
    private static final double[][] ROUND = {{0.4, -7.4, 0.0}, {5.4, -12.6, -90.0}, {-1.2, -19.4, 180.0}, {-5.6, -11.9, 60.0}};

    private static final class Den {
        final ServerLevel level;
        final BlockPos root;
        final List<Entity> props = new ArrayList<>();
        final Map<Part, ThiefEntity> crew = new HashMap<>();
        @Nullable MagpieEntity magpie;
        @Nullable FlockEntity flock;
        Mode mode = Mode.CALM;
        /** Hat ihn jemand bemerkt? */
        boolean noticed;
        /** Er darf an die Truhe. */
        @Nullable UUID allowed;
        @Nullable UUID rival;
        int t;
        int away;
        int stop;
        int waits;
        int knife;
        long again;
        long warned = Long.MIN_VALUE / 2;

        Den(ServerLevel level, BlockPos root) {
            this.level = level;
            this.root = root;
        }

        Vec3 at(double x, double y, double z) {
            return new Vec3(this.root.getX() + 0.5 + x, this.root.getY() + y, this.root.getZ() + 0.5 + z);
        }

        void mode(Mode mode) {
            this.mode = mode;
            this.t = 0;
        }

        boolean inside(Vec3 at) {
            double x = at.x - this.root.getX() - 0.5;
            double y = at.y - this.root.getY();
            double z = at.z - this.root.getZ() - 0.5;
            return Math.abs(x) < 22.0 && y > -14.0 && y < 1.0 && z > -30.0 && z < 5.0 || Math.hypot(x, z) < 6.5 && y > -2.0 && y < 8.0;
        }
    }

    private static final Map<BlockPos, Den> DENS = new HashMap<>();
    private static final Map<BlockPos, NestSite.Work> WORKS = new HashMap<>();
    private static final Map<BlockPos, Integer> PATIENCE = new HashMap<>();
    /** Für Vorführungen und Prüfungen: Sie bemerken niemanden. */
    public static boolean blind;

    private Nest() {}

    // =====================================================================================
    // Wo es steht
    // =====================================================================================

    /** Sucht dieser Bande ein Nest, falls sie noch keins hat. */
    static boolean seek(ServerLevel level, Guild guild, BlockPos around) {
        if (guild.nest != null) {
            return true;
        }
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        long started = System.nanoTime();
        guild.nest = NestSite.find(level, around, level.getRandom());
        guild.built = false;
        KingdomsAtWar.LOGGER.info("[Elstern] Platz für ein Nest: {} ({} ms)", guild.nest == null ? "keiner" : guild.nest.toShortString(), (System.nanoTime() - started) / 1_000_000L);
        return guild.nest != null;
    }

    private static List<Map.Entry<UUID, Guild>> guilds(MinecraftServer server, BlockPos root) {
        return Guild.book(server).guilds.entrySet().stream().filter(entry -> root.equals(entry.getValue().nest)).toList();
    }

    /** Arbeiten die, die hier wohnen, für ihn? */
    private static boolean friend(Den den, UUID player) {
        Guild guild = Guild.book(den.level.getServer()).guilds.get(player);
        return guild != null && guild.state == Guild.PACT && den.root.equals(guild.nest);
    }

    /** Das nächste Nest (gleich wessen), vom Spieler aus. */
    static @Nullable BlockPos nearest(ServerLevel level, Vec3 from) {
        return Guild.book(level.getServer()).guilds.values().stream().map(Guild::nest).filter(java.util.Objects::nonNull)
                .min(java.util.Comparator.comparingDouble(nest -> nest.distToCenterSqr(from.x, nest.getY(), from.z))).orElse(null);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 20 == 9) {
            look(server);
        }
        if (!WORKS.isEmpty()) {
            WORKS.values().removeIf(work -> work.step(6));
        }
        for (Den den : List.copyOf(DENS.values())) {
            tick(den);
        }
    }

    /** Muss irgendwo gebaut werden, kommt jemand näher? */
    private static void look(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (Guild guild : List.copyOf(Guild.book(server).guilds.values())) {
            BlockPos root = guild.nest;
            if (root == null) {
                continue;
            }
            double near = level.players().stream().filter(player -> !player.isSpectator()).mapToDouble(player -> Math.hypot(player.getX() - root.getX(), player.getZ() - root.getZ())).min().orElse(9_999.0);
            if (!guild.built) {
                if (near < 320.0 && NestSite.loaded(level, root)) {
                    int patience = PATIENCE.merge(root, 1, Integer::sum);
                    if (near > UNSEEN || patience > 60 && near > 30.0) {
                        raise(level, guild, root);
                    }
                }
            } else if (near < ALIVE && !DENS.containsKey(root) && !WORKS.containsKey(root) && NestSite.loaded(level, root) && level.isPositionEntityTicking(root)) {
                open(level, root);
            }
        }
    }

    /** Jetzt ist das Land da: Hier entsteht es – oder sie suchen sich etwas anderes. */
    private static void raise(ServerLevel level, Guild guild, BlockPos planned) {
        BlockPos root = NestSite.settle(level, planned);
        PATIENCE.remove(planned);
        for (Map.Entry<UUID, Guild> entry : guilds(level.getServer(), planned)) {
            entry.getValue().nest = root;
            entry.getValue().built = root != null;
        }
        if (root == null) {
            KingdomsAtWar.LOGGER.info("[Elstern] Bei {} geht es nicht, sie suchen weiter", planned.toShortString());
            seek(level, guild, planned);
        } else {
            WORKS.put(root, new NestSite.Work(level, root));
        }
        Guild.save(level.getServer());
    }

    /** Baut es sofort, genau hier (Vorführung, Prüfung, Befehl). */
    public static void build(ServerLevel level, UUID owner, BlockPos root) {
        NestSite.Work work = new NestSite.Work(level, root);
        while (!work.step(64)) {
            Thread.onSpinWait();
        }
        Guild guild = Guild.of(level.getServer(), owner);
        guild.nest = root.immutable();
        guild.built = true;
        Guild.save(level.getServer());
    }

    // =====================================================================================
    // Die Bande ist da
    // =====================================================================================

    /** Passt hier ein Nest hin? (Für Prüfungen und den Befehl.) */
    public static @Nullable BlockPos settle(ServerLevel level, BlockPos planned) {
        return NestSite.settle(level, planned);
    }

    public static void open(ServerLevel level, BlockPos root) {
        Den den = new Den(level, root.immutable());
        DENS.put(den.root, den);
        den.flock = FlockEntity.tree(level, root);
        den.props.add(DenPropEntity.place(level, DenPropEntity.Piece.THRONE, den.at(0.0, DAIS, -24.3), 0.0f));
        den.props.add(DenPropEntity.place(level, DenPropEntity.Piece.DICE, den.at(-6.5, FLOOR, -14.6), 90.0f));
        den.props.add(DenPropEntity.place(level, DenPropEntity.Piece.STALL, den.at(7.4, FLOOR, -17.0), 90.0f));
        den.props.add(DenPropEntity.place(level, DenPropEntity.Piece.HAMMOCK, den.at(-15.0, FLOOR, -11.5), 14.0f));
        den.props.add(DenPropEntity.place(level, DenPropEntity.Piece.HAMMOCK, den.at(-15.0, FLOOR, -16.5), -14.0f));
        den.props.add(DenPropEntity.place(level, DenPropEntity.Piece.TARGET, den.at(-5.2, FLOOR + 0.45, -10.95), -127.7f));
        chest(den);
        if (guilds(level.getServer(), root).stream().anyMatch(entry -> entry.getValue().state != Guild.GONE)) {
            people(den);
        }
    }

    private static void people(Den den) {
        for (Part part : Part.values()) {
            ThiefEntity thief = MagpieGuild.THIEF.get().create(den.level, EntitySpawnReason.EVENT);
            if (thief != null) {
                thief.setVariant(part.ordinal() % 3);
                thief.mood(ThiefEntity.HOME);
                thief.setPersistenceRequired();
                den.crew.put(part, thief);
                post(den, part);
                den.level.addFreshEntity(thief);
            }
        }
        den.magpie = MagpieGuild.MAGPIE.get().create(den.level, EntitySpawnReason.EVENT);
        if (den.magpie != null) {
            den.magpie.mood(ThiefEntity.HOME);
            den.magpie.setPersistenceRequired();
            seat(den);
            den.level.addFreshEntity(den.magpie);
        }
    }

    private static void stand(Den den, ThiefEntity thief, double x, double y, double z, float yaw) {
        Vec3 at = den.at(x, y, z);
        thief.getNavigation().stop();
        thief.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        thief.setYBodyRot(yaw);
        thief.setYHeadRot(yaw);
        thief.setDeltaMovement(Vec3.ZERO);
    }

    /** Jeder an seinen Platz. */
    private static void post(Den den, Part part) {
        ThiefEntity thief = den.crew.get(part);
        if (thief == null) {
            return;
        }
        thief.go(null, 0.0);
        thief.eyes(null);
        thief.stay("");
        thief.setPose(Pose.STANDING);
        switch (part) {
            case GUARD -> {
                stand(den, thief, ROUND[0][0], FLOOR, ROUND[0][1], (float) ROUND[0][2]);
                den.stop = 0;
                den.waits = 120;
            }
            case DICE_A -> {
                stand(den, thief, -6.5, FLOOR, -15.66, 0.0f);
                thief.stay("sitzt_krug");
            }
            case DICE_B -> {
                stand(den, thief, -6.5, FLOOR, -13.54, 180.0f);
                thief.stay("sitzt_da");
            }
            case THROWER -> {
                stand(den, thief, -2.1, FLOOR + 0.07, -13.3, 52.3f);                           // (auf dem Teppich)
                thief.stay(ThiefEntity.ARMED);
            }
            case SLEEPER -> {
                stand(den, thief, -14.8, FLOOR, -11.45, 104.0f);                               // (er schwebt nicht: Die Haltung liegt auf der Höhe der Matte)
                thief.stay("matte");
            }
            case COUNTER -> stand(den, thief, 13.2, FLOOR, -14.7, 180.0f);
            case DEALER -> {
                stand(den, thief, 8.5, FLOOR, -17.0, 90.0f);
                thief.stay("wartet_arme");
            }
        }
    }

    /** Die Elster auf ihrem Sessel. */
    private static void seat(Den den) {
        if (den.magpie != null) {
            stand(den, den.magpie, 0.0, DAIS, -24.2, 0.0f);
            den.magpie.go(null, 0.0);
            den.magpie.eyes(null);
            den.magpie.stay("thront");
        }
    }

    private static void close(Den den) {
        den.props.forEach(Entity::discard);
        if (den.flock != null) {
            den.flock.discard();
        }
        for (ThiefEntity thief : den.crew.values()) {
            if (!thief.isCaptive()) {
                thief.discard();
            }
        }
        if (den.magpie != null) {
            den.magpie.discard();
        }
        DENS.remove(den.root);
    }

    /** Die Truhe mit dem Diebesgut: Ist sie fort, stellen sie eine neue hin. */
    private static void chest(Den den) {
        List<Guild> guilds = guilds(den.level.getServer(), den.root).stream().map(Map.Entry::getValue).filter(guild -> !guild.hoard.isEmpty()).toList();
        if (guilds.isEmpty()) {
            return;
        }
        BlockPos pos = den.root.offset(18, (int) FLOOR, -14);
        if (!(den.level.getBlockState(pos).getBlock() instanceof ChestBlock)) {
            if (!den.level.getBlockState(pos).canBeReplaced()) {
                return;                                                                        // (dort hat jemand etwas anderes gebaut: Sie behalten es, bis man sie fragt)
            }
            den.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
        }
        BlockState state = den.level.getBlockState(pos);
        Container chest = state.getBlock() instanceof ChestBlock block ? ChestBlock.getContainer(block, state, den.level, pos, true) : null;
        if (chest == null) {
            return;
        }
        for (Guild guild : guilds) {
            guild.hoard.removeIf(stack -> {
                ItemStack left = put(chest, stack.copy());
                stack.setCount(left.getCount());
                return left.isEmpty();
            });
        }
        chest.setChanged();
        Guild.save(den.level.getServer());
    }

    private static ItemStack put(Container chest, ItemStack stack) {
        for (int i = 0; i < chest.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack there = chest.getItem(i);
            if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack)) {
                int room = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
                if (room > 0) {
                    there.grow(room);
                    stack.shrink(room);
                }
            }
        }
        for (int i = 0; i < chest.getContainerSize() && !stack.isEmpty(); i++) {
            if (chest.getItem(i).isEmpty()) {
                chest.setItem(i, stack.split(stack.getMaxStackSize()));
            }
        }
        return stack;
    }

    // =====================================================================================
    // Was sie tun
    // =====================================================================================

    private static void tick(Den den) {
        den.t++;
        ServerLevel level = den.level;
        boolean near = level.players().stream().anyMatch(player -> !player.isSpectator() && Math.hypot(player.getX() - den.root.getX(), player.getZ() - den.root.getZ()) < ALIVE + 12.0);
        den.away = near ? 0 : den.away + 1;
        if (den.away > LINGERS || !level.isLoaded(den.root)) {
            close(den);
            return;
        }
        den.crew.values().removeIf(thief -> thief.isRemoved() || !thief.isAlive() || thief.isCaptive());
        if (den.magpie != null && den.magpie.isRemoved()) {
            den.magpie = null;
        }
        if (den.t % 100 == 50) {
            chest(den);
        }
        switch (den.mode) {
            case CALM -> calm(den);
            case FIGHT -> {
                if (den.t == 9 || den.t == 16) {
                    ServerPlayer rival = rival(den);
                    for (ThiefEntity thief : den.crew.values()) {
                        if (rival != null && thief.mood() != ThiefEntity.FIGHTS && (den.t == 16 || thief.getVariant() == 0)) {
                            draw(thief, rival);
                        }
                    }
                }
            }
            case DUEL -> watch(den);
            case BEATEN -> {
                if (den.t == 40 && den.magpie != null && rival(den) instanceof ServerPlayer winner && winner.distanceTo(den.magpie) < 7.0f) {
                    talk(winner, den.magpie);
                }
                if (den.t > 2_400) {
                    settleDown(den);                                                           // (er will nichts: Dann geht alles weiter wie vorher)
                }
            }
            case LEAVING -> {
                if (den.t == 14) {
                    den.crew.values().forEach(thief -> Smoke.burst(level, thief.position()));
                    if (den.magpie != null) {
                        FlockEntity.swarm(level, den.magpie.position(), den.at(0.0, FLOOR + 1.0, -4.0), 30);
                    }
                }
                if (den.t == 18) {
                    den.crew.values().forEach(Entity::discard);
                    den.crew.clear();
                    if (den.magpie != null) {
                        den.magpie.discard();
                        den.magpie = null;
                    }
                }
            }
        }
    }

    private static @Nullable ServerPlayer rival(Den den) {
        return den.rival == null ? null : den.level.getServer().getPlayerList().getPlayer(den.rival) instanceof ServerPlayer player && player.level() == den.level ? player : null;
    }

    private static void calm(Den den) {
        ServerLevel level = den.level;
        RandomSource random = level.getRandom();
        if (den.t % 4 == 0 && !den.noticed && !blind) {
            for (ServerPlayer player : level.players()) {
                if (!den.inside(player.position()) || player.isSpectator() || player.isCreative() || friend(den, player.getUUID())) {
                    continue;
                }
                for (Map.Entry<Part, ThiefEntity> entry : den.crew.entrySet()) {
                    if (entry.getKey() != Part.SLEEPER && entry.getValue().notices(player)) {
                        notice(den, player, entry.getValue());
                        return;
                    }
                }
            }
        }
        if (den.noticed && den.t % 40 == 0 && level.players().stream().noneMatch(player -> den.inside(player.position()))) {
            settleDown(den);                                                                   // er ist wieder fort
            return;
        }
        ThiefEntity first = den.crew.get(Part.DICE_A);
        if (first != null && den.t % 140 == 60) {
            first.act(random.nextBoolean() ? "trinkt_sitzend" : "isst_sitzend");
        }
        ThiefEntity second = den.crew.get(Part.DICE_B);
        if (second != null && den.t % 170 == 20) {
            second.act("trinkt_sitzend");
        }
        ThiefEntity counter = den.crew.get(Part.COUNTER);
        if (counter != null && den.t % 64 == 10) {
            counter.act("zaehlt");
        }
        ThiefEntity dealer = den.crew.get(Part.DEALER);
        if (dealer != null && den.t % 210 == 100) {
            dealer.act(random.nextBoolean() ? "kratzt" : "gaehnt");
        }
        ThiefEntity thrower = den.crew.get(Part.THROWER);
        if (thrower != null && !den.noticed) {
            if (den.t % 130 == 30) {
                thrower.act("messerwurf");
                den.knife = 7;
            }
            if (den.knife > 0 && --den.knife == 0) {
                knife(den, thrower);
            }
        }
        if (!den.noticed) {
            round(den);
        }
        if (den.magpie != null && !den.magpie.stayed().equals("thront") && den.magpie.mood() == ThiefEntity.HOME && den.t > SEATS) {
            home(den);
        }
    }

    /** Die Elster geht zurück zu ihrem Sessel. */
    private static void home(Den den) {
        MagpieEntity magpie = den.magpie;
        Vec3 before = den.at(0.0, DAIS, -22.9);
        if (magpie == null) {
            return;
        }
        magpie.stay("");
        if (magpie.position().distanceTo(before) < 1.1 || den.t > 420) {
            seat(den);
        } else if (den.t % 20 == 0) {
            magpie.go(before, 0.62);
        }
    }

    /** Ein Messer auf die Scheibe. */
    private static void knife(Den den, ThiefEntity thrower) {
        Vec3 goal = den.at(-5.5, FLOOR + 1.02, -10.73).add((den.level.getRandom().nextDouble() - 0.5) * 0.5, (den.level.getRandom().nextDouble() - 0.5) * 0.5, 0.0);
        ThrownWeaponEntity knife = new ThrownWeaponEntity(den.level, thrower, new ItemStack(Knights.THROWING_KNIFE.get()), ThrowingWeaponItem.Kind.KNIFE, 0.0f);
        knife.pickup = AbstractArrow.Pickup.DISALLOWED;
        Vec3 d = goal.subtract(knife.position());
        knife.shoot(d.x, d.y + d.horizontalDistance() * 0.03, d.z, 1.7f, 0.4f);
        den.level.addFreshEntity(knife);
    }

    /** Der Wächter macht seine Runde. */
    private static void round(Den den) {
        ThiefEntity guard = den.crew.get(Part.GUARD);
        if (guard == null) {
            return;
        }
        double[] spot = ROUND[den.stop];
        Vec3 at = den.at(spot[0], FLOOR, spot[1]);
        if (den.waits > 0) {
            if (guard.there(0.8)) {
                float yaw = (float) spot[2];
                guard.eyes(guard.getEyePosition().add(Vec3.directionFromRotation(0.0f, yaw).scale(4.0)));
                if (--den.waits == 0) {
                    den.stop = (den.stop + 1) % ROUND.length;
                    guard.eyes(null);
                    guard.go(den.at(ROUND[den.stop][0], FLOOR, ROUND[den.stop][1]), 0.55);
                    den.waits = 110 + den.level.getRandom().nextInt(50);
                } else if (den.waits == 70 && den.level.getRandom().nextInt(3) == 0) {
                    guard.act("gaehnt");
                }
            } else if (guard.way() == null) {
                guard.go(at, 0.55);
            }
        }
    }

    // =====================================================================================
    // Bemerkt
    // =====================================================================================

    /** Jemand ist an eine Glöckchenschnur gestoßen. */
    static void rings(ServerLevel level, BlockPos pos, Entity by) {
        if (blind || !(by instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        for (Den den : List.copyOf(DENS.values())) {
            if (den.level == level && den.inside(Vec3.atCenterOf(pos)) && den.mode == Mode.CALM && !den.noticed && !friend(den, player.getUUID()) && !den.crew.isEmpty()) {
                notice(den, player, den.crew.getOrDefault(Part.GUARD, den.crew.values().iterator().next()));
            }
        }
    }

    /** Einer hat ihn gesehen: Jetzt wissen es alle. Sie tun ihm nichts, solange er nichts tut – aber sie lassen ihn nicht mehr aus den Augen. */
    private static void notice(Den den, ServerPlayer player, ThiefEntity by) {
        den.noticed = true;
        den.rival = player.getUUID();
        den.level.playSound(null, by.blockPosition(), MagpieGuild.WHISTLE.get(), SoundSource.NEUTRAL, 1.4f, 1.0f);
        player.sendOverlayMessage(Component.translatable("magpie.kingdomsatwar.seen." + den.level.getRandom().nextInt(3)).withStyle(ChatFormatting.GOLD));
        by.act("zeigt");
        ThiefEntity sleeper = den.crew.get(Part.SLEEPER);
        if (sleeper != null) {
            sleeper.stay("");
            stand(den, sleeper, -12.4, FLOOR, -14.0, -90.0f);
            sleeper.act("gaehnt");
        }
        double[][] places = {{2.8, -20.2}, {-2.8, -20.2}};
        int i = 0;
        for (Part part : new Part[] {Part.GUARD, Part.THROWER}) {
            ThiefEntity thief = den.crew.get(part);
            if (thief != null) {
                thief.stay("");
                thief.eyes(null);
                thief.go(den.at(places[i][0], FLOOR, places[i][1]), 0.8);
            }
            i++;
        }
        den.knife = 0;
    }

    /** Alle wieder an ihre Plätze. */
    private static void settleDown(Den den) {
        den.mode(Mode.CALM);
        den.noticed = false;
        den.rival = null;
        den.allowed = null;
        for (Part part : List.copyOf(den.crew.keySet())) {
            ThiefEntity thief = den.crew.get(part);
            thief.mood(ThiefEntity.HOME);
            thief.setHealth(thief.getMaxHealth());
            post(den, part);
        }
        if (den.magpie != null) {
            den.magpie.rests();
            den.magpie.setHealth(den.magpie.getMaxHealth());
            seat(den);
        }
    }

    // =====================================================================================
    // Kampf
    // =====================================================================================

    private static @Nullable Den of(Entity who) {
        for (Den den : DENS.values()) {
            if (den.magpie == who || den.crew.containsValue(who) || den.props.contains(who) || den.flock == who) {
                return den;
            }
        }
        return null;
    }

    static boolean knows(Entity who) {
        return of(who) != null;
    }

    private static void draw(ThiefEntity thief, ServerPlayer rival) {
        thief.setPose(Pose.STANDING);
        thief.stay("");
        thief.eyes(null);
        thief.go(null, 0.0);
        thief.mood(ThiefEntity.FIGHTS);
        thief.setTarget(rival);
    }

    /** Jemand hat einen von ihnen angegriffen. */
    static void struck(ServerLevel level, ThiefEntity thief, @Nullable Entity by) {
        Den den = of(thief);
        if (den == null || !(by instanceof ServerPlayer player) || den.mode == Mode.FIGHT || den.mode == Mode.BEATEN || den.mode == Mode.LEAVING) {
            return;
        }
        if (friend(den, player.getUUID()) && level.getGameTime() - den.warned > 200L) {
            den.warned = level.getGameTime();                                                  // (das war vielleicht ein Versehen)
            player.sendOverlayMessage(Component.translatable("magpie.kingdomsatwar.careful").withStyle(ChatFormatting.GOLD));
            return;
        }
        fight(den, player);
    }

    /** Einer, der beim Zweikampf nur zusieht. */
    static boolean looksOn(ThiefEntity thief) {
        Den den = of(thief);
        return den != null && den.mode == Mode.DUEL && thief != den.magpie;
    }

    /** Alle gegen einen. */
    private static void fight(Den den, ServerPlayer player) {
        if (friend(den, player.getUUID())) {
            Guild guild = Guild.of(den.level.getServer(), player.getUUID());
            guild.state = Guild.THIEVES;                                                       // (damit ist der Vertrag zerrissen)
            guild.job = null;
            guild.next = PlayerRealms.day(den.level.getServer()) + 2;
            Guild.save(den.level.getServer());
        }
        den.mode(Mode.FIGHT);
        den.noticed = true;
        den.rival = player.getUUID();
        den.level.playSound(null, den.root.below(9), MagpieGuild.WHISTLE.get(), SoundSource.HOSTILE, 1.6f, 0.9f);
        if (den.magpie != null) {
            den.magpie.fights(player, false);
        }
    }

    /** Nur die beiden; die anderen stehen im Kreis und feuern sie an. */
    private static void duel(Den den, ServerPlayer player) {
        if (den.magpie == null) {
            return;
        }
        den.mode(Mode.DUEL);
        den.noticed = true;
        den.rival = player.getUUID();
        den.magpie.fights(player, true);
        int i = 0;
        for (Map.Entry<Part, ThiefEntity> entry : den.crew.entrySet()) {
            ThiefEntity thief = entry.getValue();
            double a = Math.PI * (0.18 + 0.64 * i / Math.max(1, den.crew.size() - 1)) * (i % 2 == 0 ? 1.0 : -1.0);
            thief.setPose(Pose.STANDING);
            thief.stay("");
            thief.go(den.at(Math.sin(a) * 7.3, FLOOR, -15.0 + Math.cos(a) * 7.3), 0.85);
            i++;
        }
    }

    private static void watch(Den den) {
        if (den.t % 10 != 0) {
            return;
        }
        Vec3 centre = den.at(0.0, FLOOR + 1.3, -15.0);
        for (ThiefEntity thief : den.crew.values()) {
            if (thief.there(1.4) || den.t > 160) {
                thief.go(null, 0.0);
                thief.eyes(den.magpie == null ? centre : den.magpie.getEyePosition());
                int k = (den.t / 10 + thief.getId() * 3) / 9 % 3;
                thief.stay(k == 0 ? "klatscht" : k == 1 ? "jubelt" : "wartet_arme");
            }
        }
    }

    /** Sie ist besiegt: Sie kniet, und alle lassen die Messer sinken. */
    static void beaten(ServerLevel level, MagpieEntity magpie, @Nullable ServerPlayer player) {
        Den den = of(magpie);
        if (den == null) {
            magpie.rests();
            magpie.act("kniet_nieder");
            magpie.stay("kniet");
            return;
        }
        den.mode(Mode.BEATEN);
        if (player != null) {
            den.rival = player.getUUID();
            Achievements.grant(player, "kingdoms/magpie_beaten");
        }
        magpie.rests();
        magpie.setTarget(null);
        if (player != null) {
            magpie.eyes(player.getEyePosition());                                              // sie kniet vor ihm, nicht irgendwohin
        }
        magpie.act("kniet_nieder");
        magpie.stay("kniet");
        for (ThiefEntity thief : den.crew.values()) {
            thief.mood(ThiefEntity.HOME);
            thief.go(null, 0.0);
            thief.stay("wartet_arme");
            thief.eyes(magpie.getEyePosition());
        }
        level.playSound(null, magpie.blockPosition(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.NEUTRAL, 1.0f, 0.8f);
    }

    /** Ihr Gegner ist tot oder geflohen. */
    static void won(ServerLevel level, MagpieEntity magpie) {
        Den den = of(magpie);
        if (den == null) {
            magpie.rests();
            return;
        }
        settleDown(den);
    }

    /** Im Zweikampf hat sie gewonnen: Sie hört auf, bevor es ernst wird. */
    static void lost(ServerLevel level, MagpieEntity magpie, ServerPlayer player) {
        Den den = of(magpie);
        magpie.rests();
        magpie.act("verbeugt");
        magpie.setHealth(magpie.getMaxHealth());
        player.sendSystemMessage(Component.translatable("magpie.kingdomsatwar.duel.lost", magpie.getDisplayName()).withStyle(ChatFormatting.GRAY));
        if (den != null) {
            den.mode(Mode.CALM);
            den.again = level.getGameTime() + 1_200L;
            for (ThiefEntity thief : den.crew.values()) {
                thief.stay("lacht".equals(thief.stayed()) ? "" : "klatscht");
            }
        }
    }

    // =====================================================================================
    // Reden
    // =====================================================================================

    private static int price(Guild guild) {
        return Math.max(40, HIRE - THANKS * guild.mercy);
    }

    /** Die Bande, zu deren Nest das hier gehört: am liebsten seine eigene. */
    private static Guild guild(Den den, ServerPlayer player) {
        List<Map.Entry<UUID, Guild>> all = guilds(den.level.getServer(), den.root);
        for (Map.Entry<UUID, Guild> entry : all) {
            if (entry.getKey().equals(player.getUUID())) {
                return entry.getValue();
            }
        }
        return all.isEmpty() ? Guild.of(den.level.getServer(), player.getUUID()) : all.getFirst().getValue();
    }

    private static TalkPayload.Choice choice(String key, int price, boolean open) {
        return new TalkPayload.Choice(Component.translatable("magpie.kingdomsatwar.choice." + key), price, open);
    }

    private static void say(ServerPlayer player, ThiefEntity who, String text, List<TalkPayload.Choice> choices) {
        TalkPayload.say(player, who, Component.translatable("magpie.kingdomsatwar.title"), new ItemStack(MagpieGuild.FEATHER.get()),
                Component.translatable("magpie.kingdomsatwar." + (who.leads() ? "mistress" : "thief") + ".role"), Component.translatable("magpie.kingdomsatwar.talk." + text), choices);
    }

    /** Jemand spricht einen von ihnen an. */
    static void talk(ServerPlayer player, ThiefEntity who) {
        Den den = of(who);
        if (den == null) {
            Contacts.talk(player, who);
            return;
        }
        if (den.mode == Mode.FIGHT || den.mode == Mode.DUEL || den.mode == Mode.LEAVING) {
            return;
        }
        boolean friend = friend(den, player.getUUID());
        if (who != den.magpie) {
            Part part = den.crew.entrySet().stream().filter(entry -> entry.getValue() == who).map(Map.Entry::getKey).findFirst().orElse(Part.GUARD);
            if (!friend && !den.noticed && !player.isCreative()) {
                notice(den, player, who);
            } else if (part == Part.DEALER) {
                say(player, who, "dealer", Contacts.wares(player));
            } else if (part == Part.SLEEPER || part == Part.COUNTER) {
                boolean sleeps = who.stayed().equals("matte");
                player.sendOverlayMessage(Component.translatable("magpie.kingdomsatwar.chat." + (sleeps ? "sleeper" : part == Part.COUNTER ? "counter" : "yawns")));
                if (!sleeps) {
                    who.act("nickt");
                }
            } else {
                player.sendOverlayMessage(Component.translatable("magpie.kingdomsatwar.chat." + (friend ? "friend" : "stranger") + "." + part.ordinal() % 4));
                who.act("nickt");
            }
            return;
        }
        Guild guild = guild(den, player);
        if (den.mode == Mode.BEATEN) {
            say(player, who, "beaten", List.of(choice("hire", 0, true), choice("banish", 0, true), choice("back", 0, true)));
        } else if (friend) {
            Contacts.offer(player, who);
        } else {
            boolean unseen = !den.noticed;
            if (unseen) {
                Achievements.grant(player, "kingdoms/magpie_unseen");
            }
            boolean rested = den.level.getGameTime() >= den.again;
            say(player, who, unseen ? "unseen" : "seen", List.of(choice("hire", unseen ? 0 : price(guild), true), choice("back", unseen ? 0 : RANSOM, true), choice("duel", 0, rested), choice("leave", 0, true)));
        }
    }

    static void answered(ServerPlayer player, ThiefEntity who, int option) {
        Den den = of(who);
        if (den == null) {
            Contacts.answered(player, who, option);
            return;
        }
        if (den.mode == Mode.FIGHT || den.mode == Mode.DUEL || den.mode == Mode.LEAVING) {
            return;
        }
        if (who != den.magpie) {
            if (den.crew.get(Part.DEALER) == who) {
                Contacts.buys(player, who, option);
            }
            return;
        }
        if (den.mode == Mode.BEATEN) {
            switch (option) {
                case 0 -> hire(den, player);
                case 1 -> banish(den, player);
                case 2 -> {
                    settleDown(den);
                    den.noticed = true;
                    allow(den, player);
                }
                default -> {
                }
            }
            return;
        }
        if (friend(den, player.getUUID())) {
            Contacts.answered(player, who, option);
            return;
        }
        boolean unseen = !den.noticed;
        switch (option) {
            case 0 -> {
                if (unseen || Coins.pay(player, price(guild(den, player)))) {
                    hire(den, player);
                }
            }
            case 1 -> {
                if (unseen || Coins.pay(player, RANSOM)) {
                    allow(den, player);
                }
            }
            case 2 -> {
                if (den.level.getGameTime() >= den.again) {
                    duel(den, player);
                }
            }
            default -> {
            }
        }
    }

    /** Ab jetzt arbeiten sie für ihn – und bestehlen weder ihn noch den, in dessen Nähe sie wohnen. */
    private static void hire(Den den, ServerPlayer player) {
        MinecraftServer server = den.level.getServer();
        Guild own = Guild.of(server, player.getUUID());
        own.nest = den.root;
        own.built = true;
        own.job = null;
        for (Map.Entry<UUID, Guild> entry : guilds(server, den.root)) {
            entry.getValue().state = Guild.PACT;
            entry.getValue().mercy = 0;
        }
        Guild.save(server);
        boolean beaten = den.mode == Mode.BEATEN;
        if (beaten) {
            settleDown(den);
            Contacts.trophy(player);
        }
        den.noticed = false;
        den.allowed = player.getUUID();
        if (den.magpie != null) {
            den.magpie.stay("");
            den.magpie.act("verbeugt");
            den.mode(Mode.CALM);                                                               // (danach setzt sie sich wieder)
            say(player, den.magpie, "hired", List.of());
        }
        for (Part part : new Part[] {Part.GUARD, Part.THROWER, Part.SLEEPER}) {
            post(den, part);
        }
        if (!player.getInventory().hasAnyMatching(stack -> stack.is(MagpieGuild.FEATHER.get()))) {
            Heists.give(player, new ItemStack(MagpieGuild.FEATHER.get()));
        }
        Achievements.grant(player, "kingdoms/magpie_pact");
    }

    /** Er darf an die Truhe. */
    private static void allow(Den den, ServerPlayer player) {
        chest(den);
        den.allowed = player.getUUID();
        if (den.magpie != null) {
            say(player, den.magpie, "open", List.of());
        }
    }

    /** Fort mit ihnen: Für lange Zeit ist Ruhe. */
    private static void banish(Den den, ServerPlayer player) {
        MinecraftServer server = den.level.getServer();
        long until = PlayerRealms.day(server) + 30 + den.level.getRandom().nextInt(11);
        for (Map.Entry<UUID, Guild> entry : guilds(server, den.root)) {
            entry.getValue().state = Guild.GONE;
            entry.getValue().next = until;
            entry.getValue().job = null;
        }
        Guild.save(server);
        den.allowed = player.getUUID();
        den.mode(Mode.LEAVING);
        for (ThiefEntity thief : den.crew.values()) {
            thief.stay("");
            thief.act("erschrickt");
        }
        if (den.magpie != null) {
            den.magpie.stay("");
            den.magpie.act("steht_auf");
        }
        Contacts.trophy(player);
        player.sendSystemMessage(Component.translatable("magpie.kingdomsatwar.banished").withStyle(ChatFormatting.GRAY));
    }

    // =====================================================================================
    // Finger weg
    // =====================================================================================

    /** Wer an die Truhe geht, obwohl sie ihn sehen, hat alle gegen sich. */
    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isCreative() && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof ChestBlock && touches(player, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative()) {
            touches(player, event.getPos());
        }
    }

    /** {@code true}: Sie haben es gesehen, und jetzt gibt es Ärger. */
    private static boolean touches(ServerPlayer player, BlockPos pos) {
        for (Den den : List.copyOf(DENS.values())) {
            if (den.level != player.level() || den.mode != Mode.CALM || den.crew.isEmpty() || !den.inside(Vec3.atCenterOf(pos)) || friend(den, player.getUUID()) || player.getUUID().equals(den.allowed)) {
                continue;
            }
            if (den.noticed) {
                player.sendOverlayMessage(Component.translatable("magpie.kingdomsatwar.hands_off").withStyle(ChatFormatting.RED));
                fight(den, player);
                return true;
            }
            if (!blind) {
                for (Map.Entry<Part, ThiefEntity> entry : den.crew.entrySet()) {
                    if (entry.getKey() != Part.SLEEPER && entry.getValue().distanceTo(player) < 7.0f && entry.getValue().hasLineOfSight(player) && player.level().getRandom().nextInt(3) == 0) {
                        notice(den, player, entry.getValue());                                 // (das hat einer gehört)
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // =====================================================================================
    // Prüfen und vorführen
    // =====================================================================================

    public static List<ThiefEntity> crew(BlockPos root) {
        Den den = DENS.get(root);
        return den == null ? List.of() : List.copyOf(den.crew.values());
    }

    public static @Nullable MagpieEntity magpie(BlockPos root) {
        Den den = DENS.get(root);
        return den == null ? null : den.magpie;
    }

    public static String mode(BlockPos root) {
        Den den = DENS.get(root);
        return den == null ? "" : den.mode.name() + (den.noticed ? "!" : "");
    }

    /** Beginnt einen Zweikampf, ohne zu fragen (Vorführung und Prüfung). */
    public static void challenge(BlockPos root, ServerPlayer player) {
        Den den = DENS.get(root);
        if (den != null) {
            duel(den, player);
        }
    }

    public static void stop() {
        List.copyOf(DENS.values()).forEach(Nest::close);
        DENS.clear();
        WORKS.clear();
        PATIENCE.clear();
        blind = false;
    }
}
