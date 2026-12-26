package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Nur für die Prüfung der Bauwerke ({@link SiteAudit}): kein Nebel in der Luft, auch nicht der dichte der Unterwelt – sonst
 * zeigten die Bilder dort von außen nur Rot. In Wasser und Lava bleibt er.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
final class AuditFog {
    /** Gesetzt, solange die Prüfung läuft. */
    static volatile boolean clear;

    private AuditFog() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!clear || event.getType() == FogType.LAVA || event.getType() == FogType.WATER || event.getType() == FogType.POWDER_SNOW) {
            return;
        }
        float far = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0f;
        event.setNearPlaneDistance(far * 0.85f);
        event.setFarPlaneDistance(far);
        FogData fog = event.getFogData();
        fog.skyEnd = far;
        fog.cloudEnd = far;
    }
}
