package io.github.sirschrolli.kingdomsatwar.festival.fair;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import org.jspecify.annotations.Nullable;

/** Hau den Lukas (seit 2.0): Ein Licht läuft die Leiter hinauf und hinunter. Wer mit voller Kraft zuschlägt, wenn es oben ist, lässt die Glocke klingen. */
public final class Striker extends Game {
    /** So lange (Ticks) braucht das Licht hinauf und wieder hinunter. */
    private static final double PERIOD = 34.0;
    /** Ab dieser Höhe klingt die Glocke. */
    public static final float BELL = 0.93f;
    /** Zwischen zwei Schlägen muss der Klotz erst wieder unten sein. */
    private static final int AGAIN = 34;

    private long last = -1000L;
    private float height;
    private @Nullable ServerPlayer striker;

    Striker(Fair fair, FairPropEntity prop, Ground.Plot plot) {
        super(fair, prop, plot);
    }

    /** Wie hoch das Licht gerade steht (0 bis 1). */
    public static float light(double time) {
        return (float) (0.5 - 0.5 * Math.cos(time / PERIOD * Math.PI * 2.0));
    }

    /** So lange (Ticks) fliegt der Klotz hinauf. */
    public static float rise(float height) {
        return 4.0f + 9.0f * Mth.sqrt(Math.max(0.0f, height));
    }

    /** Wo der Klotz {@code t} Ticks nach dem Schlag ist. */
    public static float puck(float height, float t) {
        float up = rise(height);
        if (t < 0.0f || height <= 0.0f) {
            return 0.0f;
        }
        float u = t / up;
        return u >= 2.0f ? 0.0f : Math.max(0.0f, height * (1.0f - (1.0f - u) * (1.0f - u)));
    }

    @Override
    void click(ServerLevel level, ServerPlayer player) {
        player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.striker.how").withStyle(ChatFormatting.GOLD));
    }

    @Override
    void hit(ServerLevel level, ServerPlayer player) {
        long now = level.getGameTime();
        if (now - this.last < AGAIN) {
            return;
        }
        // was er sah, war einen Hauch früher als das, was der Server gerade zeigt
        double seen = now - Mth.clamp(player.connection.latency() / 50.0, 0.0, 5.0);
        this.strike(level, player, light(seen) * (0.3f + 0.7f * player.getAttackStrengthScale(0.5f)));
    }

    void strike(ServerLevel level, @Nullable ServerPlayer player, float height) {
        this.last = level.getGameTime();
        this.striker = player;
        this.height = height;
        this.prop.show(Math.round(height * 1000.0f), this.last);
        level.playSound(null, this.prop, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35f, 1.5f);
        level.playSound(null, this.prop, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1.0f, 0.7f);
    }

    @Override
    void tick(ServerLevel level) {
        if (this.striker == null && this.height <= 0.0f || level.getGameTime() - this.last != Math.round(rise(this.height))) {
            return;
        }
        boolean bell = this.height >= BELL;
        int step = bell ? 5 : Mth.clamp((int) (this.height / BELL * 5.0f), 0, 4);
        if (bell) {
            level.playSound(null, this.prop.getX(), this.prop.getY() + 5.0, this.prop.getZ(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.6f, 1.3f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.prop.getX(), this.prop.getY() + 5.2, this.prop.getZ(), 16, 0.5, 0.3, 0.5, 0.05);
        } else {
            level.playSound(null, this.prop.getX(), this.prop.getY() + 1.0, this.prop.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 0.8f, 0.6f + this.height * 0.7f);
        }
        ServerPlayer player = this.striker;
        this.striker = null;
        this.height = 0.0f;
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.striker." + step).withStyle(bell ? ChatFormatting.GOLD : ChatFormatting.YELLOW));
            if (bell) {
                this.fair.cheer(level);
                this.fair.prize(player, FairProp.STRIKER);
            }
        }
    }
}
