package io.github.sirschrolli.kingdomsatwar.client.beast;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Was jeder Zeichner geformter Wesen von Minecraft wissen muss: wie es sich bewegt, wohin es schaut, von wo man es sieht. */
public final class BeastView {
    /** Zeichnet jemand auch Schatten aus dem Blick der Sonne? Dann darf nichts wegfallen, was nur dem Auge abgewandt ist. */
    private static final boolean SHADERS = ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus");

    private BeastView() {}

    /** Trägt ein, was für alle Lebewesen gleich ist. */
    public static void fill(BeastAnimator.Input in, LivingEntity mob, LivingEntityRenderState state, float partialTicks) {
        in.time = mob.tickCount + partialTicks;
        in.x = Mth.lerp(partialTicks, mob.xo, mob.getX());
        in.y = Mth.lerp(partialTicks, mob.yo, mob.getY());
        in.z = Mth.lerp(partialTicks, mob.zo, mob.getZ());
        in.yaw = state.bodyRot;
        in.scale = Math.max(0.05f, state.scale);
        float yaw = state.bodyRot * Mth.DEG_TO_RAD;
        double dx = mob.isPassenger() ? 0.0 : mob.getX() - mob.xo;
        double dz = mob.isPassenger() ? 0.0 : mob.getZ() - mob.zo;
        in.ahead = (float) (-dx * Mth.sin(yaw) + dz * Mth.cos(yaw));
        in.flat = (float) Math.sqrt(dx * dx + dz * dz);
        in.hurt = mob.hurtTime > 0 && mob.hurtDuration > 0 ? Mth.clamp((mob.hurtTime - partialTicks) / mob.hurtDuration, 0.0f, 1.0f) : 0.0f;
        in.death = mob.deathTime > 0 ? mob.deathTime + partialTicks : 0.0f;
        in.lookYaw = state.yRot;
        in.lookPitch = state.xRot;
        in.act = null;
        in.since = 0.0f;
        in.byWay = false;
        in.swell = 0.0f;
        in.burst = -1.0f;
        in.swims = false;
        in.beat = -1.0f;
        in.stares = false;
        in.shine = 1.0f;
        in.gone = 0L;
        in.pace = -1.0f;
        in.runAt = 0.16f;
        in.bends = null;
    }

    /** Darf weggelassen werden, was dem Auge abgewandt ist? In Menüs (und mit fremden Schatten) steht das Auge woanders. */
    public static boolean culls() {
        return !SHADERS && Minecraft.getInstance().gui.screen() == null;
    }
}
