package io.github.sirschrolli.kingdomsatwar.iridia;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arena.ArenaFights;
import io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind;
import io.github.sirschrolli.kingdomsatwar.arena.BossArenas;
import io.github.sirschrolli.kingdomsatwar.arena.BossFights;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import io.github.sirschrolli.kingdomsatwar.arena.MageArena;
import io.github.sirschrolli.kingdomsatwar.arena.StagePlan;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.LiftSwarmEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.ButterflyEntity;
import io.github.sirschrolli.kingdomsatwar.network.IridiaCallPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Iridias Ruf (2.0, sein Wunsch vom 2.1.2027): „Ich möchte das wenn man Schmetterlinge Tötet mit 1% wahrscheinlichkeit von einem Schmetterling Boss in eine Kampf Dimension gezogen
 * wird.“ – Wer einen Schmetterling tötet, um den sammeln sich einmal unter hundert alle Falter der Gegend. Sie kreisen um ihn, er schrumpft und schrumpft, zwei gläserne Flügel
 * schließen sich vor seinen Augen – und wenn sie wieder aufgehen, steht er zwischen Grashalmen, hoch wie Bäume. Nur er, sonst niemand.
 *
 * <p>Während er schrumpft, wird drüben schon die Wiese gebaut ({@link GiantMeadow}), Stück für Stück, damit der Server nicht stockt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class IridiaCall {
    /** Wie oft ein getöteter Schmetterling sie ruft. */
    public static final float CHANCE = 0.01f;
    /** So lange (Ticks) dauert es, bis er fort ist. */
    public static final int TICKS = 96;
    /** So klein (Anteil seiner Größe) ist er zuletzt. */
    private static final double TINY = 0.07;
    private static final int CHUNKS_PER_TICK = 4;
    /** Erst bekommen die Chunks drüben Zeit zu entstehen. */
    private static final int BUILD_FROM = 10;
    private static final Identifier SHRINK = KingdomsAtWar.id("iridia_shrink");

    /** Wen sie gerade ruft. */
    private static final Map<UUID, Call> CALLS = new HashMap<>();

    private static final class Call {
        final ServerLevel arena;
        final int slot;
        final BlockPos center;
        final StagePlan.Job job;
        int ticks;

        Call(ServerLevel arena, int slot, BlockPos center) {
            this.arena = arena;
            this.slot = slot;
            this.center = center;
            this.job = GiantMeadow.begin(arena, center);
        }
    }

    private IridiaCall() {}

    /** Ruft sie ihn gerade? */
    public static boolean calls(ServerPlayer player) {
        return CALLS.containsKey(player.getUUID());
    }

    /** Kann sie ihn holen (er steckt nicht schon in einem anderen Kampf)? */
    public static boolean may(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        return player.isAlive() && !player.isSpectator() && !calls(player) && !BossArenaKind.isArena(player.level()) && !MageArena.forbidden(player, player.level())
                && BossFights.of(server).byFighter(player.getUUID()) == null && ArenaFights.of(server).byFighter(player.getUUID()) == null
                && server.getLevel(BossArenaKind.IRIDIA.level()) != null;
    }

    /** Sie holt ihn. Gibt zurück, ob sie es tut. */
    public static boolean begin(ServerPlayer player) {
        if (!may(player)) {
            return false;
        }
        MinecraftServer server = player.level().getServer();
        ServerLevel arena = server.getLevel(BossArenaKind.IRIDIA.level());
        int slot = BossFights.of(server).freeSlot(BossArenaKind.IRIDIA);
        while (taken(server, slot)) {
            slot++;
        }
        Call call = new Call(arena, slot, BossArenaKind.center(slot, BossArenaKind.IRIDIA.arenaY(0)));
        CALLS.put(player.getUUID(), call);
        hold(call, true, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), Iridia.CALL.get(), SoundSource.HOSTILE, 1.6f, 1.0f);
        LiftSwarmEntity.call(player.level(), player);
        ModNetwork.send(player, new IridiaCallPayload(player.getId(), IridiaCallPayload.BEGIN));
        KingdomsAtWar.LOGGER.info("Iridia ruft {}", player.getGameProfile().name());
        return true;
    }

    private static boolean taken(MinecraftServer server, int slot) {
        return CALLS.values().stream().anyMatch(c -> c.slot == slot)
                || BossFights.of(server).all().stream().anyMatch(f -> f.kind() == BossArenaKind.IRIDIA && f.slot() == slot);
    }

    /** Hält die Chunks drüben geladen (oder lässt sie los); {@code inner}: auch die des Kampfplatzes selbst. */
    private static void hold(Call call, boolean on, boolean inner) {
        java.util.Set<Long> keep = new java.util.HashSet<>();
        if (!inner) {
            BossArenas.chunks(call.center, BossArenaKind.IRIDIA.reach()).forEach(c -> keep.add(c[0] << 32 | c[1] & 0xFFFFFFFFL));
        }
        for (long[] c : BossArenas.chunks(call.center, GiantMeadow.BUILD)) {
            if (!keep.contains(c[0] << 32 | c[1] & 0xFFFFFFFFL)) {
                call.arena.setChunkForced((int) c[0], (int) c[1], on);
            }
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ButterflyEntity butterfly && butterfly.level() instanceof ServerLevel && event.getSource().getEntity() instanceof ServerPlayer player
                && !player.isCreative() && butterfly.getRandom().nextFloat() < CHANCE) {
            begin(player);
        }
    }

    /** Wen sie ruft, dem geschieht unterwegs nichts. */
    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        if (!CALLS.isEmpty() && event.getEntity() instanceof ServerPlayer player && calls(player)
                && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (CALLS.isEmpty() || !event.getServer().tickRateManager().runsNormally()) {
            return;
        }
        for (UUID id : CALLS.keySet().toArray(UUID[]::new)) {
            Call call = CALLS.get(id);
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(id);
            if (player == null || !player.isAlive() || player.isSpectator()) {
                CALLS.remove(id);
                hold(call, false, true);
                if (player != null) {
                    shrink(player, 0.0f);
                    ModNetwork.send(player, new IridiaCallPayload(player.getId(), IridiaCallPayload.END));
                }
                continue;
            }
            call.ticks++;
            if (call.ticks >= BUILD_FROM && !call.job.done()) {
                call.job.stepChunks(CHUNKS_PER_TICK);
            }
            float k = Mth.clamp((call.ticks - 18) / (TICKS - 30.0f), 0.0f, 1.0f);
            shrink(player, k * k * (3.0f - 2.0f * k));
            if (call.ticks >= TICKS) {
                CALLS.remove(id);
                arrive(player, call);
            }
        }
    }

    private static void arrive(ServerPlayer player, Call call) {
        call.job.finish();
        shrink(player, 0.0f);
        var fight = BossArenas.pullAlone(player, BossArenaKind.IRIDIA, call.arena, call.slot, call.center, GiantMeadow::settle);
        hold(call, false, fight == null);
        ModNetwork.send(player, new IridiaCallPayload(player.getId(), fight == null ? IridiaCallPayload.END : IridiaCallPayload.ARRIVED));
    }

    /** 0: so groß wie immer, 1: winzig. */
    private static void shrink(ServerPlayer player, float k) {
        AttributeInstance scale = player.getAttribute(Attributes.SCALE);
        if (scale == null) {
            return;
        }
        if (k <= 0.0f) {
            scale.removeModifier(SHRINK);
        } else {
            scale.addOrUpdateTransientModifier(new AttributeModifier(SHRINK, (TINY - 1.0) * k, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** {@code /kaw falter} (mit Cheats): Iridia holt dich sofort. */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("falter").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            if (!begin(player)) {
                context.getSource().sendFailure(Component.translatable("command.kingdomsatwar.iridia.busy", player.getDisplayName()));
                return 0;
            }
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.iridia.called", player.getDisplayName()), true);
            return 1;
        });
    }
}
