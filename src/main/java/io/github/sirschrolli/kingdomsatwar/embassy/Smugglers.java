package io.github.sirschrolli.kingdomsatwar.embassy;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Schmuggler (seit 2.0): Solange eine {@link Embargoes Handelssperre} gilt, schleichen sich in mancher Nacht drei Gestalten mit einer Kiste an der Siedlung vorbei, vorn einer mit einer Fackel. Wer sie
 * anspricht, entscheidet: die Ware beschlagnahmen, Schweigegeld nehmen oder sie ziehen lassen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Smugglers {
    private static final long FROM = 14_500L;
    private static final long UNTIL = 20_500L;
    /** In so vielen von hundert Nächten versuchen sie es. */
    private static final int CHANCE = 55;
    /** So viel mehr drückt es, wenn sie erwischt werden; so viel weniger, wenn sie durchkommen, und wenn man sich bestechen lässt. */
    private static final int CAUGHT = 11;
    private static final int THROUGH = -5;
    private static final int BRIBED = -9;
    private static final int THANKS = 7;

    private enum Stage {SNEAKS, STOPPED, FLEES}

    private static final class Run {
        final ResourceKey<Level> dimension;
        final Realm realm;
        final Convoy convoy;
        /** Die Stellen, an denen sie vorbeiwollen; die letzte liegt schon wieder draußen. */
        final List<Vec3> way;
        Stage stage = Stage.SNEAKS;
        int t;
        /** Wer sie aufgehalten hat. */
        @Nullable UUID by;
        /** Der Schein der Laterne. */
        final WanderLight light = new WanderLight(10);

        Run(ResourceKey<Level> dimension, Realm realm, Convoy convoy, List<Vec3> way) {
            this.dimension = dimension;
            this.realm = realm;
            this.convoy = convoy;
            this.way = way;
        }

        void stage(Stage stage) {
            this.stage = stage;
            this.t = 0;
        }
    }

    private static final Map<UUID, Run> RUNNING = new HashMap<>();
    /** Die Laterne des Ersten: Woran der Zeichner erkennt, dass er sie trägt (und wie er dann geht). */
    public static final String LAMP = "lamp";
    /** Für Vorführungen: Sie gehen links (-1) oder rechts herum (1); 0: wie es der Zufall will. */
    public static int around;

    private Smugglers() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 100 == 83) {
            if (RUNNING.isEmpty()) {
                WanderLight.sweep(server);
            }
            night(server);
        }
        for (Map.Entry<UUID, Run> entry : List.copyOf(RUNNING.entrySet())) {
            ServerLevel level = server.getLevel(entry.getValue().dimension);
            if (level == null || !tick(level, entry.getKey(), entry.getValue())) {
                vanish(entry.getValue());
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
        for (Embargo embargo : List.copyOf(EmbassyBook.of(server).embargoes)) {
            ServerPlayer host = server.getPlayerList().getPlayer(embargo.host);
            Town town = Towns.of(server).byOwner(embargo.host);
            if (embargo.night >= today || host == null || town == null || embargo.pressure >= Embargo.FULL || RUNNING.containsKey(embargo.host) || !host.level().dimension().equals(town.dimension())
                    || !town.hasBanner() || !town.banner().closerToCenterThan(host.position(), town.radius() + 40.0)) {
                continue;
            }
            embargo.night = today;
            EmbassyBook.save(server);
            if (host.getRandom().nextInt(100) < CHANCE) {
                send(host, town, embargo.target(), host.getRandom().nextDouble() * Math.PI * 2.0);
            }
        }
    }

    /** Sie schleichen los: am Rand der Siedlung entlang, von dieser Richtung aus. {@code false}: Es gibt keinen Weg. */
    public static boolean send(ServerPlayer host, Town town, Realm realm, double from) {
        ServerLevel level = host.level();
        RandomSource random = level.getRandom();
        int turn = around != 0 ? around : random.nextBoolean() ? 1 : -1;
        Vec3 start = Embassies.border(level, town, from);
        List<Vec3> way = new ArrayList<>();
        Vec3 banner = Vec3.atBottomCenterOf(town.banner());
        double near = Math.min(Embassies.edge * 0.7, Math.max(17.0, town.radius() * 0.8));
        for (double a : new double[] {0.7, 1.4, 2.1}) {
            for (double r : new double[] {near, near + 5.0, near - 4.0}) {
                Vec3 at = Embassies.ground(level, banner.add(Math.cos(from + a * turn) * r, 0.0, Math.sin(from + a * turn) * r));
                if (at != null && Embassies.open(level, at)) {
                    way.add(at);
                    break;
                }
            }
        }
        Vec3 out = Embassies.border(level, town, from + 2.9 * turn);
        if (start == null || out == null || way.isEmpty()) {
            return false;
        }
        way.add(out);
        RevellerEntity[] people = new RevellerEntity[3];
        for (int i = 0; i < people.length; i++) {
            boolean female = random.nextInt(4) == 0;
            people[i] = Embassies.person(level, "dungeon_trader", female, TownNames.citizen(random, female), start, host.getUUID());
            if (people[i] == null) {
                return false;
            }
            people[i].setCustomName(Component.translatable("smuggler.kingdomsatwar.name"));
        }
        people[0].tool(LAMP);
        GiftChestEntity crate = Embassies.chest(level, start, 0.0f);
        if (crate == null) {
            return false;
        }
        crate.crate(true);
        Convoy convoy = new Convoy(people[0], people[1], people[2], crate, way.getFirst().subtract(start));
        convoy.lift(level);
        convoy.leader.send(way.getFirst(), 0.46);
        RUNNING.put(host.getUUID(), new Run(town.dimension(), realm, convoy, way));
        KingdomsAtWar.LOGGER.info("[Schmuggler] unterwegs für {} bei {}", realm.id(), town.name());
        return true;
    }

    private static boolean tick(ServerLevel level, UUID host, Run run) {
        run.t++;
        Convoy convoy = run.convoy;
        if (convoy.leader.isRemoved() || convoy.chest.isRemoved()) {
            return false;
        }
        convoy.tick();
        if (run.t % 3 == 1) {
            // (die Laterne hält er vor sich)
            run.light.follow(level, convoy.leader.position().add(Vec3.directionFromRotation(0.0f, convoy.leader.getYRot()).scale(0.7)).add(0.0, 1.1, 0.0));
        }
        switch (run.stage) {
            case SNEAKS -> {
                if (convoy.leader.there(1.8)) {
                    run.way.removeFirst();
                    if (run.way.isEmpty()) {
                        Embargoes.press(level.getServer(), host, run.realm, THROUGH);
                        ServerPlayer player = level.getServer().getPlayerList().getPlayer(host);
                        if (player != null) {
                            player.sendSystemMessage(Component.translatable("smuggler.kingdomsatwar.through", run.realm.shortName()).withStyle(ChatFormatting.GRAY));
                        }
                        return false;
                    }
                    convoy.leader.send(run.way.getFirst(), 0.46);
                }
                return run.t < 3_600;
            }
            case STOPPED -> {
                ServerPlayer player = run.by == null ? null : level.getServer().getPlayerList().getPlayer(run.by);
                if (player != null && convoy.leader.tickCount % 4 == 0) {
                    convoy.people().forEach(who -> who.face(player.getEyePosition()));
                }
                // (wer nur dasteht und nichts sagt, lässt sie am Ende laufen)
                if (run.t > 900 || player == null || player.distanceToSqr(convoy.leader) > 20.0 * 20.0) {
                    convoy.turn(level, run.way.getFirst().subtract(convoy.leader.position()));
                    convoy.leader.send(run.way.getFirst(), 0.56);
                    run.stage(Stage.SNEAKS);
                }
            }
            case FLEES -> {
                if (run.t > 0 || convoy.leader.there(1.8)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void vanish(Run run) {
        if (run.convoy.leader.level() instanceof ServerLevel level) {
            run.light.out(level.getServer());
        }
        List<Entity> all = new ArrayList<>(run.convoy.people());
        all.add(run.convoy.chest);
        for (Entity who : all) {
            if (!who.isRemoved() && who.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SMOKE, who.getX(), who.getY() + 0.8, who.getZ(), 10, 0.25, 0.5, 0.25, 0.01);
                who.discard();
            }
        }
    }

    // =====================================================================================
    // Erwischt
    // =====================================================================================

    private static Map.@Nullable Entry<UUID, Run> of(Entity who) {
        for (Map.Entry<UUID, Run> entry : RUNNING.entrySet()) {
            if (who == entry.getValue().convoy.chest || entry.getValue().convoy.people().contains(who)) {
                return entry;
            }
        }
        return null;
    }

    public static boolean knows(Entity who) {
        return of(who) != null;
    }

    /** Jemand spricht sie an (oder haut zu): Sie stellen die Kiste ab, und er muss sich entscheiden. */
    public static boolean talk(ServerPlayer player, Entity who) {
        Map.Entry<UUID, Run> entry = of(who);
        if (entry == null || entry.getValue().stage == Stage.FLEES) {
            return false;
        }
        Town town = Towns.of(player.level().getServer()).byOwner(entry.getKey());
        if (town == null || !town.mayManage(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("smuggler.kingdomsatwar.line.other").withStyle(ChatFormatting.GRAY));
            return true;
        }
        Run run = entry.getValue();
        if (run.stage == Stage.SNEAKS) {
            run.stage(Stage.STOPPED);
            run.by = player.getUUID();
            run.convoy.leader.send(null, 0.4);
            run.convoy.set(player.level());
            player.level().playSound(null, run.convoy.chest.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.9f, 0.6f);
        }
        show(player, run);
        return true;
    }

    private static int bribe(Realm realm) {
        return 36 + 18 * io.github.sirschrolli.kingdomsatwar.war.Diplomacy.size(realm);
    }

    private static void show(ServerPlayer player, Run run) {
        List<TalkPayload.Choice> choices = List.of(new TalkPayload.Choice(Component.translatable("smuggler.kingdomsatwar.answer.seize"), 0, true),
                new TalkPayload.Choice(Component.translatable("smuggler.kingdomsatwar.answer.bribe", Coins.format(bribe(run.realm))), 0, true),
                new TalkPayload.Choice(Component.translatable("smuggler.kingdomsatwar.answer.go"), 0, true));
        TalkPayload.say(player, run.convoy.leader, Component.translatable("smuggler.kingdomsatwar.title"), new ItemStack(Items.BARREL), Component.translatable("smuggler.kingdomsatwar.role"),
                Component.translatable("smuggler.kingdomsatwar.ask", run.realm.shortName()), choices);
    }

    public static void answered(ServerPlayer player, RevellerEntity who, int option) {
        Map.Entry<UUID, Run> entry = of(who);
        if (entry == null || entry.getValue().stage != Stage.STOPPED || !player.getUUID().equals(entry.getValue().by) || option < 0 || option > 2) {
            return;
        }
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        Run run = entry.getValue();
        UUID host = entry.getKey();
        switch (option) {
            case 0 -> {
                Embargoes.press(server, host, run.realm, CAUGHT);
                for (ItemStack ware : ware(run.realm, level.getRandom())) {
                    Vec3 at = run.convoy.chest.position();
                    net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y + 0.9, at.z, ware);
                    drop.setDeltaMovement(level.getRandom().nextGaussian() * 0.06, 0.24, level.getRandom().nextGaussian() * 0.06);
                    level.addFreshEntity(drop);
                }
                level.sendParticles(ParticleTypes.POOF, run.convoy.chest.getX(), run.convoy.chest.getY() + 0.5, run.convoy.chest.getZ(), 14, 0.5, 0.3, 0.5, 0.02);
                level.playSound(null, run.convoy.chest.blockPosition(), SoundEvents.BARREL_OPEN, SoundSource.NEUTRAL, 1.0f, 0.8f);
                run.convoy.chest.discard();
                player.sendSystemMessage(Component.translatable("smuggler.kingdomsatwar.seized", run.realm.shortName(), Math.max(0, Embargoes.pressure(server, host, run.realm))).withStyle(ChatFormatting.GOLD));
                Achievements.grant(player, "kingdoms/smugglers");
                flee(level, run);
                RUNNING.remove(host);
                FLEEING.add(run);
            }
            case 1 -> {
                Coins.give(player, bribe(run.realm));
                Embargoes.press(server, host, run.realm, BRIBED);
                player.sendSystemMessage(Component.translatable("smuggler.kingdomsatwar.bribed", Coins.format(bribe(run.realm))).withStyle(ChatFormatting.GRAY));
                on(level, run);
            }
            default -> {
                Goodwill.add(level, run.realm, player.getUUID(), THANKS);
                Embargoes.press(server, host, run.realm, THROUGH);
                player.sendSystemMessage(Component.translatable("smuggler.kingdomsatwar.spared", run.realm.shortName()).withStyle(ChatFormatting.GRAY));
                on(level, run);
            }
        }
    }

    /** Sie dürfen weiter: Sie nehmen die Kiste auf und machen, dass sie fortkommen. */
    private static void on(ServerLevel level, Run run) {
        run.convoy.leader.act("verneigt");
        Vec3 out = run.way.getLast();
        run.way.clear();
        run.way.add(out);
        run.convoy.turn(level, out.subtract(run.convoy.leader.position()));
        run.convoy.leader.send(out, 0.58);
        run.by = null;
        run.stage(Stage.FLEES);
        run.t = -900;
    }

    /** Die, denen man die Kiste abgenommen hat: Sie rennen in drei Richtungen davon. */
    private static final List<Run> FLEEING = new ArrayList<>();

    private static void flee(ServerLevel level, Run run) {
        run.stage(Stage.FLEES);
        run.light.out(level.getServer());
        int i = 0;
        for (RevellerEntity who : run.convoy.people()) {
            who.led(false);
            who.loop("", 0L);
            who.tool("");
            double a = level.getRandom().nextDouble() * 0.8 + i++ * 2.1;
            Vec3 to = Embassies.ground(level, who.position().add(Math.cos(a) * 18.0, 0.0, Math.sin(a) * 18.0));
            who.send(to == null ? run.way.getLast() : to, 0.78);
        }
    }

    @SubscribeEvent
    static void onFleeing(ServerTickEvent.Post event) {
        if (!event.getServer().tickRateManager().runsNormally()) {
            return;
        }
        for (Run run : List.copyOf(FLEEING)) {
            if (++run.t > 130) {
                for (RevellerEntity who : run.convoy.people()) {
                    if (!who.isRemoved() && who.level() instanceof ServerLevel level) {
                        level.sendParticles(ParticleTypes.SMOKE, who.getX(), who.getY() + 0.8, who.getZ(), 10, 0.25, 0.5, 0.25, 0.01);
                        who.discard();
                    }
                }
                FLEEING.remove(run);
            }
        }
    }

    public static boolean flees(Entity who) {
        return FLEEING.stream().anyMatch(run -> run.convoy.people().contains(who));
    }

    /** Was in der Kiste ist. */
    private static List<ItemStack> ware(Realm realm, RandomSource random) {
        List<ItemStack> all = new ArrayList<>(List.of(new ItemStack(ModItems.WINE.get(), 2 + random.nextInt(2)), new ItemStack(Items.GOLD_INGOT, 2 + random.nextInt(3)), new ItemStack(Items.SPECTRAL_ARROW, 8),
                new ItemStack(Items.EMERALD, 2 + random.nextInt(3)), new ItemStack(Items.WOOL.pick(realm.field()), 12), new ItemStack(Items.GLOWSTONE_DUST, 10), new ItemStack(Items.DIAMOND),
                new ItemStack(Items.HONEY_BOTTLE, 4), new ItemStack(ModItems.STEEL_INGOT.get(), 3)));
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            out.add(all.remove(random.nextInt(all.size())));
        }
        return out;
    }

    // =====================================================================================
    // Abbrechen, prüfen, vorführen
    // =====================================================================================

    public static List<Entity> cast(UUID host) {
        Run run = RUNNING.get(host);
        if (run == null) {
            return List.of();
        }
        List<Entity> out = new ArrayList<>(run.convoy.people());
        out.add(run.convoy.chest);
        return out;
    }

    public static void stop() {
        RUNNING.values().forEach(Smugglers::vanish);
        RUNNING.clear();
        FLEEING.forEach(Smugglers::vanish);
        FLEEING.clear();
    }

    /** Für Vorführungen: Ein anderer sieht das Fenster, das der Burgherr sähe. */
    public static void peek(ServerPlayer player, UUID host) {
        Run run = RUNNING.get(host);
        if (run != null) {
            show(player, run);
        }
    }
}
