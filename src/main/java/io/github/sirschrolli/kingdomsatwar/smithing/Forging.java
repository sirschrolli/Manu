package io.github.sirschrolli.kingdomsatwar.smithing;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.network.ForgeStartPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

/**
 * Ein Schmiedegang auf dem Server (seit 2.2): Er beginnt am Amboss, das Spiel meldet jeden der fünf Schläge (wie gut er saß), und
 * nach dem fünften wird das Stück geschmiedet. Das kostet ein Stück seines Materials, und zwar gleich zu Beginn (seit 1.1.2,
 * gewünscht): Wer aufhört, bekommt es nicht zurück – vorher brach man nach einem schlechten Schlag einfach ab und fing umsonst von vorn an.
 * Die anderen hören den Hammer und sehen die Funken. Wer zu schnell schlägt (schneller, als ein Zeiger wandern kann), dem zählt der
 * Schlag nicht; wer sich vom Amboss entfernt oder das Stück aus der Hand gibt, bricht ab.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Forging {
    /**
     * So viele Ticks braucht ein Schlag mindestens (vom Beginn des Gangs an gezählt: Schlag {@code n} frühestens nach
     * {@code n * PACE} Ticks). Gezählt vom Beginn, nicht vom letzten Schlag – kommen zwei Schläge nach einem Ruckeln im Netz
     * gleichzeitig an, zählen sie trotzdem.
     */
    public static final int PACE = 8;
    private static final double REACH = 6.0;
    /** Klickt jemand den Amboss gleich noch einmal an (Ticks), ehe sein Fenster aufging, ist das kein zweiter Gang – und kostet nichts. */
    private static final int TWICE = 20;

    private record Session(int id, BlockPos anvil, InteractionHand hand, Item item, long seed, List<Integer> strikes, long start) {
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static int nextId = 1;

    private Forging() {}

    /** Beginnt einen Schmiedegang mit dem Stück in {@code hand} (die Nummer des Gangs, oder -1). */
    public static int start(ServerPlayer player, BlockPos anvil, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!ForgeQuality.forgeable(stack)) {
            return -1;
        }
        Session open = SESSIONS.get(player.getUUID());
        if (open != null && open.strikes().isEmpty() && open.anvil().equals(anvil) && player.level().getGameTime() - open.start() < TWICE
                && stack.is(open.item())) {
            return open.id();
        }
        if (!player.isCreative()) {
            int slot = ForgeQuality.materialSlot(player, stack);
            if (slot < 0) {
                player.sendOverlayMessage(Component.translatable("block.kingdomsatwar.smithing_anvil.material",
                        ForgeQuality.material(stack).getHoverName()).withStyle(ChatFormatting.RED));
                return -1;
            }
            player.getInventory().getItem(slot).shrink(1);
        }
        int id = nextId++;
        long seed = player.getRandom().nextLong();
        SESSIONS.put(player.getUUID(), new Session(id, anvil.immutable(), hand, stack.getItem(), seed, new ArrayList<>(),
                player.level().getGameTime()));
        player.level().playSound(null, anvil, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.7f, 0.9f);
        io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player, new ForgeStartPayload(id, hand == InteractionHand.MAIN_HAND, seed));
        return id;
    }

    /** Der Samen eines laufenden Gangs (für Tests), oder 0. */
    public static long seed(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session == null ? 0L : session.seed();
    }

    /** Ein Schlag ({@code rating}: 0–2; unter 0: abgebrochen). */
    public static void strike(ServerPlayer player, int id, int index, int rating) {
        strike(player, id, index, rating, player.level().getGameTime());
    }

    /** Wie {@link #strike(ServerPlayer, int, int, int)}, mit der Uhrzeit (für Tests). Gibt die Güte zurück, wenn der Gang fertig ist. */
    public static @Nullable ForgeQuality strike(ServerPlayer player, int id, int index, int rating, long now) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.id() != id) {
            return null;
        }
        if (rating < 0 || player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(session.anvil())) > REACH * REACH || !player.getItemInHand(session.hand()).is(session.item())) {
            SESSIONS.remove(player.getUUID());
            if (!player.isCreative()) {
                player.sendOverlayMessage(Component.translatable("block.kingdomsatwar.smithing_anvil.wasted").withStyle(ChatFormatting.RED));
                player.level().playSound(null, session.anvil(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 1.3f);
            }
            return null;
        }
        if (index != session.strikes().size()) {
            return null;
        }
        // zu schnell (schneller, als ein Zeiger wandern kann): zählt nicht
        int counted = now - session.start() < (long) index * PACE ? ForgeRhythm.MISS : Math.clamp(rating, ForgeRhythm.MISS, ForgeRhythm.PERFECT);
        session.strikes().add(counted);
        ServerLevel level = player.level();
        BlockPos anvil = session.anvil();
        // die anderen hören den Hammer (der Schmied hört ihn in seinem Fenster) und alle sehen die Funken
        level.playSound(player, anvil, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, counted == ForgeRhythm.MISS ? 0.35f : 0.6f,
                counted == ForgeRhythm.PERFECT ? 1.35f : counted == ForgeRhythm.GOOD ? 1.05f : 0.7f);
        if (counted > ForgeRhythm.MISS) {
            level.sendParticles(ParticleTypes.LAVA, anvil.getX() + 0.5, anvil.getY() + 0.95, anvil.getZ() + 0.5, counted * 2, 0.15, 0.05, 0.15, 0.0);
            level.sendParticles(ParticleTypes.SMALL_FLAME, anvil.getX() + 0.5, anvil.getY() + 0.95, anvil.getZ() + 0.5, 4 + counted * 3, 0.2, 0.05, 0.2, 0.04);
        }
        if (session.strikes().size() < ForgeRhythm.STRIKES) {
            return null;
        }
        SESSIONS.remove(player.getUUID());
        return finish(player, session);
    }

    private static @Nullable ForgeQuality finish(ServerPlayer player, Session session) {
        ItemStack stack = player.getItemInHand(session.hand());
        if (!ForgeQuality.forgeable(stack)) {
            return null;
        }
        int points = session.strikes().stream().mapToInt(Integer::intValue).sum();
        ForgeQuality quality = ForgeRhythm.tier(points);
        // Meisterschmied (Talentbaum, seit 3.6.2): mitunter gerät ein gelungenes Stück noch eine Güte besser
        boolean master = quality != ForgeQuality.NONE && quality != ForgeQuality.LEGENDARY
                && player.getRandom().nextFloat() < io.github.sirschrolli.kingdomsatwar.hero.HeroSkills.masterSmith(player);
        if (master) {
            quality = ForgeQuality.values()[quality.ordinal() + 1];
        }
        ForgeQuality.apply(stack, quality);
        player.sendOverlayMessage(Component.translatable(master ? "block.kingdomsatwar.smithing_anvil.master_hand"
                : "block.kingdomsatwar.smithing_anvil.done", Component.translatable("forge_quality.kingdomsatwar." + quality.key()),
                "★".repeat(quality.stars())).withStyle(quality.color()));
        ServerLevel level = player.level();
        if (master) {
            level.playSound(null, session.anvil(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 1.3f);
            level.sendParticles(ParticleTypes.WAX_OFF, session.anvil().getX() + 0.5, session.anvil().getY() + 1.1, session.anvil().getZ() + 0.5,
                    12, 0.3, 0.2, 0.3, 0.6);
        }
        level.playSound(null, session.anvil(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 0.6f);
        if (quality.ordinal() >= ForgeQuality.MASTER.ordinal()) {
            level.playSound(null, session.anvil(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.2f);
        }
        Achievements.grant(player, "kingdoms/forge");
        if (quality.ordinal() >= ForgeQuality.MASTER.ordinal()) {
            Achievements.grant(player, "kingdoms/masterwork");
        }
        if (quality == ForgeQuality.LEGENDARY) {
            Achievements.grant(player, "kingdoms/legendary_forge");
        }
        return quality;
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity().getUUID());
    }
}
