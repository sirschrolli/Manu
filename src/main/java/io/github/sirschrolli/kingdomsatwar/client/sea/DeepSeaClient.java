package io.github.sirschrolli.kingdomsatwar.client.sea;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.DeepAct;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.GulperEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.Paralysis;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.StormEelEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.sky.DeepLight;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerBiomes;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerTerrain;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Vector3f;

/**
 * Was man selbst vom tiefen Urmeer spürt (seit 2.0): Es wird dunkel, je tiefer man kommt – Minecraft gewöhnt das Auge sonst nach einer halben Minute an jedes Wasser,
 * bis auch der schwärzeste Grund hell leuchtet; hier bleibt nur ein Schimmer in der Farbe der Landschaft. Trifft einen der Strom des Blitzaals, zuckt es kurz hell am Rand des Bildes, die Arme werden schwer, und der
 * Blick folgt der Maus nur noch mühsam – bis die Lähmung nachlässt. Lauert ein Tiefenschlinger in der Nähe, hört man das eigene Herz schlagen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DeepSeaClient {
    public static final Identifier LAYER = KingdomsAtWar.id("paralysis");

    /** So weit (Blöcke) spürt man einen Tiefenschlinger; so viele Ticks liegen zwischen zwei Herzschlägen (er ist weit weg, er ist ganz nah). */
    private static final double FEAR = 30.0;
    private static final int CALM = 36;
    private static final int PANIC = 14;
    private static int beat;

    /** Hier oben (Höhe) ist es noch so hell wie in jedem Meer; in der Dämmerzone und ganz unten bleibt so viel davon. */
    private static final double BRIGHT = UrmeerTerrain.SEA_LEVEL - 26.0;
    private static final float DUSK = 0.66f;
    /** So hell leuchtet das Wasser ganz unten noch (sofort, und wenn sich das Auge daran gewöhnt hat), und mit Nachtsicht. */
    private static final float NIGHT = 0.11f;
    private static final float USED = 0.10f;
    private static final float SEEING = 0.42f;
    /** Wie tief man ist (0 wie in jedem Meer, 1 ganz unten) und wie hell gerade ein Blitzaal zuckt. */
    private static float deep;
    private static float deepO;
    private static float flash;
    private static float flashO;
    /** Die Farbe des Wassers ringsum, auf volle Stärke gebracht. */
    private static final Vector3f HUE = new Vector3f(0.2f, 0.6f, 1.0f);

    private DeepSeaClient() {}

    /** Wie gelähmt man gerade ist (1 frisch getroffen, 0 gar nicht). */
    private static float numb(LocalPlayer player) {
        MobEffectInstance effect = player.getEffect(ModEffects.PARALYZED);
        return effect == null ? 0.0f : Mth.clamp(effect.getDuration() / 14.0f, 0.25f, 1.0f);
    }

    /** Der eigene Spieler bewegt sich auf dem Bildschirm selbst: Also wird er auch hier gebremst. */
    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            deep = deepO = flash = flashO = 0.0f;
            return;
        }
        light(Minecraft.getInstance(), player);
        if (player.hasEffect(ModEffects.PARALYZED) && !player.isPassenger() && !player.getAbilities().flying) {
            player.setDeltaMovement(player.getDeltaMovement().multiply(Paralysis.DRAG, player.isInWater() ? Paralysis.DRAG : 1.0, Paralysis.DRAG));
        }
        if (!Minecraft.getInstance().isPaused() && beat-- <= 0) {
            heart(player);
        }
    }

    // =====================================================================================
    // Licht und Dunkel
    // =====================================================================================

    /** Wie dunkel es in dieser Höhe ist. */
    private static float darkness(double y) {
        if (y >= BRIGHT) {
            return 0.0f;
        }
        return y >= UrmeerBiomes.TWILIGHT ? (float) Mth.inverseLerp(y, BRIGHT, UrmeerBiomes.TWILIGHT) * DUSK
                : DUSK + (1.0f - DUSK) * (float) Math.min(1.0, Mth.inverseLerp(y, UrmeerBiomes.TWILIGHT, UrmeerBiomes.MIDNIGHT));
    }

    private static void light(Minecraft minecraft, LocalPlayer player) {
        deepO = deep;
        flashO = flash;
        Camera camera = minecraft.gameRenderer.mainCamera();
        boolean under = player.level().dimension() == UrmeerDimension.LEVEL && camera.getFluidInCamera() == FogType.WATER;
        float want = under ? darkness(camera.position().y) : 0.0f;
        // (nach einem Sprung durch die Welt sofort, sonst weich)
        deep = !under || Math.abs(want - deep) > 0.4f ? want : deep + (want - deep) * 0.15f;
        flash *= 0.74f;
        if (!under) {
            DeepLight.show(0.0f, 0.0f, 0.0f, 0.0f);
            return;
        }
        for (StormEelEntity eel : player.level().getEntitiesOfClass(StormEelEntity.class, new AABB(camera.position(), camera.position()).inflate(40.0))) {
            float near = 1.0f - (float) Math.min(1.0, eel.position().distanceTo(camera.position()) / 42.0);
            if (eel.act() == DeepAct.DISCHARGE && eel.actTime(1.0f) < 5.0f) {
                flash = Math.max(flash, near * (eel.getRandom().nextInt(4) == 0 ? 0.55f : 1.0f));
            } else if (eel.act() == DeepAct.CHARGE && eel.getRandom().nextInt(5) == 0) {
                flash = Math.max(flash, near * 0.16f);
            }
        }
        var fog = camera.attributeProbe().getValue(EnvironmentAttributes.WATER_FOG_COLOR, 1.0f);
        float most = Math.max(0.004f, Math.max(fog.x(), Math.max(fog.y(), fog.z())));
        HUE.lerp(new Vector3f(fog.x() / most, fog.y() / most, fog.z() / most), 0.12f);
        // ganz unten bleibt ein Rest: ein wenig Grau, ein wenig von der Farbe des Wassers; der Blitz ist fast weiß
        DeepLight.show(Math.max(deep, flash), Mth.lerp(flash, 0.045f + 0.09f * HUE.x, 0.55f), Mth.lerp(flash, 0.045f + 0.09f * HUE.y, 0.72f),
                Mth.lerp(flash, 0.045f + 0.09f * HUE.z, 0.80f));
    }

    /** Die Farbe der Ferne unter Wasser: Der Ton bleibt, nur leuchtet er mit der Tiefe immer schwächer. */
    @SubscribeEvent
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float partial = (float) event.getPartialTick();
        float k = Mth.lerp(partial, deepO, deep);
        LocalPlayer player = Minecraft.getInstance().player;
        if (k <= 0.001f || player == null || event.getCamera().getFluidInCamera() != FogType.WATER) {
            return;
        }
        float most = Math.max(event.getRed(), Math.max(event.getGreen(), event.getBlue()));
        if (most < 0.004f) {
            return;
        }
        // Das Auge gewöhnt sich (Minecraft macht „most“ mit der Zeit größer); Violett und Rot wirken bei gleicher Stärke dunkler als Türkis und dürfen kräftiger sein
        float bright = (0.21f * event.getRed() + 0.72f * event.getGreen() + 0.07f * event.getBlue()) / most;
        float used = (NIGHT + USED * Math.min(1.0f, most)) * Mth.clamp(Mth.sqrt(0.66f / Math.max(0.1f, bright)), 0.85f, 1.55f);
        if (player.hasEffect(MobEffects.NIGHT_VISION) || player.hasEffect(MobEffects.CONDUIT_POWER)) {
            used = SEEING;
        }
        float factor = Mth.lerp(k, most, Math.min(used, most * 1.6f)) / most;
        float zap = Mth.lerp(partial, flashO, flash) * 0.55f;
        event.setRed(Mth.lerp(zap, event.getRed() * factor, 0.50f));
        event.setGreen(Mth.lerp(zap, event.getGreen() * factor, 0.82f));
        event.setBlue(Mth.lerp(zap, event.getBlue() * factor, 0.95f));
    }

    /** Das eigene Herz: Es schlägt umso schneller, je näher der Schlinger ist, der einen belauert. So spürt man ihn, bevor man ihn sieht. */
    private static void heart(LocalPlayer player) {
        beat = 10;
        if (!player.isInWater() || player.isCreative() || player.isSpectator() || !ModClientConfig.CAVE_SCARES.get()) {
            return;
        }
        double best = FEAR;
        for (GulperEntity fish : player.level().getEntitiesOfClass(GulperEntity.class, player.getBoundingBox().inflate(FEAR))) {
            if (fish.isAlive() && (fish.act() == DeepAct.LURK || fish.act() == DeepAct.HUNT || fish.act() == DeepAct.WARN)) {
                best = Math.min(best, fish.distanceTo(player));
            }
        }
        if (best >= FEAR) {
            return;
        }
        float near = (float) (1.0 - best / FEAR);
        beat = Math.round(Mth.lerp(near, CALM, PANIC));
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(KingdomsAtWar.id("ambient.spot.deep_heart"), SoundSource.AMBIENT, 0.3f + 0.5f * near,
                1.15f + 0.3f * near, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
    }

    @SubscribeEvent
    static void onTurn(CalculatePlayerTurnEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        float numb = player == null ? 0.0f : numb(player);
        if (numb > 0.0f) {
            double factor = event.getMouseSensitivity() * 0.6 + 0.2;
            event.setMouseSensitivity((factor * (1.0 - numb * 0.55) - 0.2) / 0.6);
        }
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, LAYER, DeepSeaClient::render);
    }

    /** Ein blauer Schein kriecht vom Rand herein und zuckt; nie greller als ein Viertel. */
    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        LocalPlayer player = Minecraft.getInstance().player;
        float numb = player == null ? 0.0f : numb(player);
        if (numb <= 0.0f) {
            return;
        }
        float time = player.tickCount + delta.getGameTimeDeltaPartialTick(false);
        float flicker = 0.62f + 0.38f * Mth.sin(time * 1.9f) * Mth.sin(time * 0.7f + 1.0f);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int rim = Math.max(8, height / 5);
        int edge = ARGB.color(Math.round(96.0f * numb * flicker), 120, 220, 255);
        int clear = ARGB.color(0, 120, 220, 255);
        graphics.fillGradient(0, 0, width, rim, edge, clear);
        graphics.fillGradient(0, height - rim, width, height, clear, edge);
    }
}
