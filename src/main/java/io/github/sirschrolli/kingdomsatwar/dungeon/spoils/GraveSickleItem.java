package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Die Grabsichel (Dungeonbeute der Gruft, seit 3.2.7): eine Sichel aus fahlem Seelenstahl an einem Stiel aus Sargholz. Wen sie
 * niederstreckt, dessen Seele fängt sie – höchstens fünf. Rechtsklick lässt die Seelen frei: Sie fahren in alle Feinde ringsum (je
 * Seele {@link #SOUL_DAMAGE} Schaden) und heilen den Träger (je Seele einen halben Herzen). Mit fünf Seelen schimmert die Klinge.
 */
public class GraveSickleItem extends Item {
    public static final int MAX_SOULS = 5;
    /** Schaden je Seele an jedem Feind im Umkreis. */
    public static final float SOUL_DAMAGE = 3.0f;
    /** Heilung je Seele. */
    public static final float SOUL_HEAL = 1.0f;
    public static final double RADIUS = 6.0;
    public static final int COOLDOWN = 40;

    public GraveSickleItem(Properties properties) {
        super(properties);
    }

    /** Wie viele Seelen die Sichel trägt. */
    public static int souls(ItemStack stack) {
        return stack.getOrDefault(DungeonSpoils.SOULS.get(), 0);
    }

    /** Ein Feind fiel durch die Sichel: Seine Seele fährt in die Klinge (höchstens fünf). */
    public static boolean harvest(ServerLevel level, ItemStack stack, LivingEntity dead, LivingEntity reaper) {
        int souls = souls(stack);
        if (souls >= MAX_SOULS) {
            return false;
        }
        stack.set(DungeonSpoils.SOULS.get(), souls + 1);
        // die Seele zieht vom Gefallenen zum Träger
        Vec3 from = new Vec3(dead.getX(), dead.getY(0.6), dead.getZ());
        Vec3 to = new Vec3(reaper.getX(), reaper.getY(0.6), reaper.getZ());
        for (int k = 0; k <= 6; k++) {
            Vec3 at = from.lerp(to, k / 6.0);
            level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
        level.playSound(null, reaper.getX(), reaper.getY(), reaper.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.6f,
                0.8f + 0.1f * souls);
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int souls = souls(stack);
        if (souls <= 0) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            release(server, player, stack);
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS;
    }

    /** Die Seelen fahren aus: in jeden Feind ringsum, und was bleibt, heilt den Träger. Gibt die Zahl der Getroffenen zurück. */
    public static int release(ServerLevel level, LivingEntity reaper, ItemStack stack) {
        int souls = souls(stack);
        if (souls <= 0) {
            return 0;
        }
        stack.remove(DungeonSpoils.SOULS.get());
        int hit = 0;
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, reaper.getBoundingBox().inflate(RADIUS),
                e -> e != reaper && e.isAlive() && e instanceof Enemy && e.distanceToSqr(reaper) <= RADIUS * RADIUS)) {
            foe.hurtServer(level, level.damageSources().indirectMagic(reaper, reaper), SOUL_DAMAGE * souls);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, foe.getX(), foe.getY(0.5), foe.getZ(), 8 + 2 * souls, 0.3, 0.5, 0.3, 0.02);
            hit++;
        }
        reaper.heal(SOUL_HEAL * souls);
        // ein Ring aus Seelen um den Träger, dann steigen sie auf
        for (int k = 0; k < 10 * souls; k++) {
            double a = k * Math.PI * 2.0 / (10 * souls);
            level.sendParticles(ParticleTypes.SOUL, reaper.getX() + Math.cos(a) * 1.4, reaper.getY() + 0.3, reaper.getZ() + Math.sin(a) * 1.4,
                    0, Math.cos(a) * 0.6, 0.25, Math.sin(a) * 0.6, 0.3);
        }
        level.playSound(null, reaper.getX(), reaper.getY(), reaper.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.5f, 1.7f);
        level.playSound(null, reaper.getX(), reaper.getY(), reaper.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2.0f, 0.6f);
        return hit;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return souls(stack) >= MAX_SOULS || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder,
            TooltipFlag flag) {
        int souls = souls(stack);
        builder.accept(Component.translatable("item.kingdomsatwar.grave_sickle.souls", souls, MAX_SOULS)
                .withStyle(souls > 0 ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
    }
}
