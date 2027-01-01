package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Hufeisenwerfen (seit 2.0): drei geliehene Hufeisen, ein Pflock sieben Blöcke hinter der Linie. Je näher, desto mehr Punkte; wer den Pflock umwirft oder umringt, bekommt drei. */
final class Horseshoes extends Game {
    static final int THROWS = 3;
    /** Ab so vielen Punkten gibt es einen Preis. */
    static final int GOOD = 5;
    /** Linie und Pflock, gemessen von der Mitte des Platzes (nach vorn). */
    static final double LINE = 3.4;
    static final double STAKE = -3.6;

    private static final class Turn {
        int thrown;
        int landed;
        int points;
        long since;
    }

    private final Map<UUID, Turn> turns = new HashMap<>();
    final Vec3 stake;
    final Vec3 line;

    Horseshoes(Fair fair, FairPropEntity prop, Ground.Plot plot) {
        super(fair, prop, plot);
        this.stake = this.at(0.0, STAKE);
        this.line = this.at(0.0, LINE);
    }

    @Override
    void click(ServerLevel level, ServerPlayer player) {
        if (this.turns.containsKey(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.horseshoes.how").withStyle(ChatFormatting.GOLD));
            return;
        }
        Turn turn = new Turn();
        turn.since = level.getGameTime();
        this.turns.put(player.getUUID(), turn);
        ItemStack lent = HorseshoeItem.lent(THROWS);
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, lent);
        } else if (!player.getInventory().add(lent)) {
            this.turns.remove(player.getUUID());
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.horseshoes.hands").withStyle(ChatFormatting.RED));
            return;
        }
        level.playSound(null, this.prop, SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.BLOCKS, 0.8f, 1.3f);
        player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.horseshoes.how").withStyle(ChatFormatting.GOLD));
    }

    boolean plays(UUID player) {
        return this.turns.containsKey(player);
    }

    /** Er hat eins geworfen; {@code false}: Er ist gar nicht dran, oder er steht zu nah. */
    boolean thrown(ServerPlayer player) {
        Turn turn = this.turns.get(player.getUUID());
        if (turn == null) {
            return false;
        }
        Vec3 ahead = Revel.ahead(this.plot.turn());
        boolean over = player.position().subtract(this.line).dot(ahead) < -0.45;
        if (over) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.horseshoes.line").withStyle(ChatFormatting.RED));
            return false;
        }
        turn.thrown++;
        return true;
    }

    /** Ein Hufeisen liegt: Punkte zählen. */
    void landed(ServerLevel level, UUID owner, Vec3 at) {
        Turn turn = this.turns.get(owner);
        if (turn == null) {
            return;
        }
        double far = Math.hypot(at.x - this.stake.x, at.z - this.stake.z);
        int points = far < 0.5 ? 3 : far < 1.25 ? 2 : far < 2.3 ? 1 : 0;
        turn.points += points;
        turn.landed++;
        if (points == 3) {
            level.playSound(null, this.stake.x, this.stake.y, this.stake.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.4f, 1.5f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.stake.x, this.stake.y + 1.0, this.stake.z, 10, 0.3, 0.3, 0.3, 0.02);
        }
        if (level.getPlayerByUUID(owner) instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.horseshoes." + points, turn.points, THROWS - turn.landed).withStyle(points == 3 ? ChatFormatting.GOLD : ChatFormatting.YELLOW));
        }
        if (turn.landed >= THROWS) {
            this.finish(level, owner, turn);
        }
    }

    private void finish(ServerLevel level, UUID owner, Turn turn) {
        this.turns.remove(owner);
        if (level.getPlayerByUUID(owner) instanceof ServerPlayer player) {
            HorseshoeItem.takeBack(player);
            player.sendSystemMessage(Component.translatable(turn.points >= GOOD ? "fair.kingdomsatwar.horseshoes.good" : "fair.kingdomsatwar.horseshoes.end", turn.points).withStyle(ChatFormatting.GOLD));
            if (turn.points >= GOOD) {
                this.fair.cheer(level);
                this.fair.prize(player, FairProp.HORSESHOES);
            }
        }
    }

    @Override
    void tick(ServerLevel level) {
        if (level.getGameTime() % 20 != 9 || this.turns.isEmpty()) {
            return;
        }
        for (UUID id : java.util.List.copyOf(this.turns.keySet())) {
            Turn turn = this.turns.get(id);
            ServerPlayer player = level.getPlayerByUUID(id) instanceof ServerPlayer there ? there : null;
            if (player == null || !player.isAlive() || player.position().distanceTo(this.plot.at()) > 20.0 || level.getGameTime() - turn.since > 1800L) {
                this.turns.remove(id);                                                         // (er ist weggelaufen: Die Hufeisen verschwinden von selbst)
                if (player != null) {
                    HorseshoeItem.takeBack(player);
                }
            }
        }
    }

    @Override
    void over(ServerLevel level) {
        for (UUID id : java.util.List.copyOf(this.turns.keySet())) {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer player) {
                HorseshoeItem.takeBack(player);
            }
        }
        this.turns.clear();
    }

    @Nullable Integer points(UUID id) {
        Turn turn = this.turns.get(id);
        return turn == null ? null : turn.points;
    }
}
