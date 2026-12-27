package io.github.sirschrolli.kingdomsatwar.lock;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arena.MageArena;
import io.github.sirschrolli.kingdomsatwar.network.BarrelPinResultPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenBarrelPinPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Locks;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Prediction;
import net.minecraft.util.TriState;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

/**
 * Fässer mit Schloss (seit 1.1, ein Wunsch des Auftraggebers): Mit einem Fassschloss in der Hand auf ein Fass geklickt, wählt man vier Ziffern –
 * danach ist es zu, und <em>jedes</em> Öffnen fragt nach ihnen, auch den, der sie gewählt hat. Fünfmal falsch, und man wartet eine halbe Minute.
 *
 * <p>Ein verschlossenes Fass baut nur ab, wer es verschlossen hat (Inhalt und Schloss fallen heraus; eine vergessene PIN kostet also nichts).
 * Kein anderer Spieler, keine Explosion, kein Belagerungsgerät und kein Wesen bricht es auf, Trichter holen nichts heraus und schieben nichts
 * hinein, und Bürger, Plünderer und Lager der Siedlungen lassen es in Ruhe. Spielleiter im Kreativmodus dürfen es abbauen und kommen
 * schleichend auch ohne PIN hinein.
 *
 * <p>Geprüft wird alles hier auf dem Server; die PIN verlässt ihn nie.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class BarrelLocks {
    /** So oft darf man falsch liegen … */
    public static final int TRIES = 5;
    /** … dann wartet man so lange (Ticks). */
    public static final int PAUSE = 600;

    /** Was man im PIN-Fenster tut: verschließen, die PIN prüfen lassen, öffnen, das Schloss abnehmen. */
    public enum Action { LOCK, CHECK, OPEN, REMOVE }

    /** Was das Fenster darauf erfährt (bei {@code WRONG} mit den Versuchen, die bleiben, bei {@code WAIT} mit den Sekunden). */
    public enum Result { LOCKED, RIGHT, WRONG, WAIT, DONE }

    /** So oft lag jemand falsch, zuletzt zu dieser Zeit – und das Fass, wenn es immer dasselbe war (sonst {@code null}). */
    private record Fails(int count, long last, @Nullable GlobalPos where) {}

    /** Wer zuletzt falsch lag (nur für die laufende Welt; nach {@link #PAUSE} Ticks ist es vergessen). */
    private static final Map<UUID, Fails> FAILS = new HashMap<>();

    private BarrelLocks() {}

    // =====================================================================================
    // Ist es verschlossen?
    // =====================================================================================

    /** Das Schloss an diesem Fass – oder {@code null}. (Beim Client ohne die PIN.) */
    public static @Nullable BarrelLock of(@Nullable BlockEntity block) {
        return block instanceof BarrelBlockEntity barrel ? barrel.getExistingDataOrNull(ModAttachments.BARREL_LOCK) : null;
    }

    public static boolean locked(@Nullable BlockEntity block) {
        return of(block) != null;
    }

    /** Der Behälter, wenn ihn jemand anderes als ein Spieler benutzen darf (Bürger, Lager, Plünderer) – ein verschlossenes Fass nicht. */
    public static @Nullable Container container(@Nullable BlockEntity block) {
        return block instanceof Container container && !locked(block) ? container : null;
    }

    /** Darf der Spieler das verschlossene Fass abbauen? */
    public static boolean mayBreak(Player player, BarrelLock lock) {
        return lock.owner().equals(player.getUUID()) || player.canUseGameMasterBlocks();
    }

    // =====================================================================================
    // Das PIN-Fenster
    // =====================================================================================

    /** (Spät an der Reihe: Wer am Boden liegt, versteinert ist oder als Fledermaus fliegt, den halten andere schon vorher auf.) */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        BlockPos pos = event.getPos();
        if (!(event.getLevel().getBlockEntity(pos) instanceof BarrelBlockEntity barrel)) {
            return;
        }
        boolean fresh = of(barrel) == null;
        if (fresh) {
            if (!event.getItemStack().is(Locks.BARREL_LOCK.get()) || !barrel.getBlockState().is(Blocks.BARREL) || player.isSpectator()
                    || !player.mayBuild() || MageArena.forbidden(player, event.getLevel()) || !event.getLevel().mayInteract(player, pos)) {
                return;
            }
        } else if (player.isSecondaryUseActive() && !player.isSpectator()) {
            // Ein Spielleiter im Kreativmodus kommt schleichend ohne PIN hinein – sonst fragt es auch ihn, damit er sieht, dass sein Schloss
            // hält. Alle anderen bauen schleichend mit etwas in der Hand an das Fass an, statt es zu öffnen (ausdrücklich nicht: Werkzeuge
            // anderer Mods dürfen Blöcke auch schleichend benutzen). Ein Zuschauer sähe auch dann hinein, für ihn bleibt es zu
            if (player.canUseGameMasterBlocks()) {
                return;
            }
            if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
                event.setUseBlock(TriState.FALSE);
                return;
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer server && !player.isSpectator()) {
            ModNetwork.send(server, new OpenBarrelPinPayload(pos, fresh));
        }
    }

    /** Was ein Spieler im PIN-Fenster tut. Der Client weiß nichts und behauptet nichts: Hier wird alles geprüft. */
    public static void handle(ServerPlayer player, BlockPos pos, Action action, int pin) {
        ServerLevel level = player.level();
        if (pin < 0 || pin > 9999 || player.isSpectator() || !player.isAlive() || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel) || !Container.stillValidBlockEntity(barrel, player)) {
            reply(player, pos, Result.DONE, 0);
            return;
        }
        BarrelLock lock = of(barrel);
        if (action == Action.LOCK) {
            lock(player, level, pos, barrel, lock, pin);
            return;
        }
        if (lock == null) {
            reply(player, pos, Result.DONE, 0);   // (inzwischen hat es jemand abgenommen)
            return;
        }
        long now = level.getServer().overworld().getGameTime();
        Fails fails = FAILS.get(player.getUUID());
        if (fails != null && (now < fails.last() || now >= fails.last() + PAUSE)) {
            FAILS.remove(player.getUUID());   // (vergessen – oder aus einer anderen Welt)
            fails = null;
        }
        if (fails != null && fails.count() >= TRIES) {
            reply(player, pos, Result.WAIT, seconds(fails.last() + PAUSE - now));
            return;
        }
        GlobalPos here = GlobalPos.of(level.dimension(), pos.immutable());
        if (lock.pin() != pin) {
            sound(level, pos, SoundEvents.CHEST_LOCKED, 1.0f);
            int count = fails == null ? 1 : fails.count() + 1;
            FAILS.put(player.getUUID(), new Fails(count, now, fails == null || here.equals(fails.where()) ? here : null));
            boolean pause = count >= TRIES;
            reply(player, pos, pause ? Result.WAIT : Result.WRONG, pause ? seconds(PAUSE) : TRIES - count);
            return;
        }
        if (fails != null && here.equals(fails.where())) {
            // Die richtige PIN macht nur die Fehler an diesem Fass gut: Sonst stellte man sein eigenes daneben, öffnete es nach jedem
            // vierten Versuch und probierte am fremden ohne Pause weiter
            FAILS.remove(player.getUUID());
        }
        switch (action) {
            case OPEN -> {
                player.openMenu(barrel);
                player.awardStat(Stats.OPEN_BARREL);
                PiglinAi.angerNearbyPiglins(level, player, true);
            }
            case REMOVE -> {
                barrel.removeData(ModAttachments.BARREL_LOCK);
                player.getInventory().placeItemBackInInventory(new ItemStack(Locks.BARREL_LOCK.get()), Prediction.SERVER_ONLY);
                sound(level, pos, SoundEvents.CHAIN_BREAK, 1.2f);
                player.sendOverlayMessage(Component.translatable("lock.kingdomsatwar.removed").withStyle(ChatFormatting.GRAY));
                reply(player, pos, Result.DONE, 0);
            }
            default -> {
                sound(level, pos, SoundEvents.IRON_TRAPDOOR_OPEN, 1.6f);
                reply(player, pos, Result.RIGHT, 0);
            }
        }
    }

    private static void lock(ServerPlayer player, ServerLevel level, BlockPos pos, BarrelBlockEntity barrel, @Nullable BarrelLock lock, int pin) {
        InteractionHand hand = player.getMainHandItem().is(Locks.BARREL_LOCK.get()) ? InteractionHand.MAIN_HAND
                : player.getOffhandItem().is(Locks.BARREL_LOCK.get()) ? InteractionHand.OFF_HAND : null;
        if (lock != null || hand == null || !level.getBlockState(pos).is(Blocks.BARREL) || !player.mayBuild() || !level.mayInteract(player, pos)
                || MageArena.forbidden(player, level)) {
            reply(player, pos, Result.DONE, 0);   // (jemand war schneller, oder das Schloss ist nicht mehr in der Hand)
            return;
        }
        player.getItemInHand(hand).consume(1, player);
        barrel.setData(ModAttachments.BARREL_LOCK, new BarrelLock(player.getUUID(), pin));
        // wer gerade noch hineinschaut, dem fällt der Deckel zu
        for (ServerPlayer other : List.copyOf(level.players())) {
            if (other.containerMenu instanceof ChestMenu menu && menu.getContainer() == barrel) {
                other.closeContainer();
            }
        }
        sound(level, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.4f);
        sound(level, pos, SoundEvents.CHAIN_PLACE, 1.2f);
        player.sendOverlayMessage(Component.translatable("lock.kingdomsatwar.locked").withStyle(ChatFormatting.GOLD));
        reply(player, pos, Result.LOCKED, 0);
    }

    private static int seconds(long ticks) {
        return (int) ((ticks + 19L) / 20L);
    }

    private static void reply(ServerPlayer player, BlockPos pos, Result result, int number) {
        ModNetwork.send(player, new BarrelPinResultPayload(pos, result.ordinal(), number));
    }

    private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8f, pitch);
    }

    // =====================================================================================
    // Niemand bricht es auf
    // =====================================================================================

    /** Wer es nicht verschlossen hat, erfährt beim ersten Schlag, warum nichts geschieht. */
    @SubscribeEvent
    static void onStrike(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && event.getEntity() instanceof ServerPlayer player) {
            BarrelLock lock = of(event.getLevel().getBlockEntity(event.getPos()));
            if (lock != null && !mayBreak(player, lock)) {
                refuse(player);
            }
        }
    }

    private static void refuse(Player player) {
        if (player instanceof ServerPlayer server) {
            server.sendOverlayMessage(Component.translatable("lock.kingdomsatwar.not_yours").withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (event.getState().is(Blocks.BARREL) && event.getPosition().isPresent()) {
            BarrelLock lock = of(player.level().getBlockEntity(event.getPosition().get()));
            if (lock != null && !mayBreak(player, lock)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        BarrelLock lock = of(event.getLevel().getBlockEntity(event.getPos()));
        if (lock != null && !mayBreak(event.getPlayer(), lock)) {
            event.setCanceled(true);
            refuse(event.getPlayer());
        }
    }

    /** Das Schloss fällt mit dem Inhalt heraus. */
    @SubscribeEvent
    static void onDrops(BlockDropsEvent event) {
        if (locked(event.getBlockEntity())) {
            BlockPos pos = event.getPos();
            event.getDrops().add(new ItemEntity(event.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(Locks.BARREL_LOCK.get())));
        }
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        event.getAffectedBlocks().removeIf(pos -> level.getBlockState(pos).is(Blocks.BARREL) && locked(level.getBlockEntity(pos)));
    }

    /** Wither, Drachen und wer sonst Blöcke zertrampelt. */
    @SubscribeEvent
    static void onTrampled(LivingDestroyBlockEvent event) {
        if (event.getState().is(Blocks.BARREL) && locked(event.getEntity().level().getBlockEntity(event.getPos()))) {
            event.setCanceled(true);
        }
    }
}
