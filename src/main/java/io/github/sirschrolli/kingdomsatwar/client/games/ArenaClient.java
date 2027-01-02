package io.github.sirschrolli.kingdomsatwar.client.games;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.boss.BossBarRenderer;
import io.github.sirschrolli.kingdomsatwar.games.CrowdEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/** Was man von der Großen Arena hört und sieht, ohne dass es in der Welt steht (seit 2.0): das Gemurmel der Ränge und, wenn man kämpft, die Gunst der Menge als Lorbeerzweig. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ArenaClient {
    /** Der Zweig (tools/arena_leiste.py): oben welk, darunter vergoldet. */
    private static final Identifier BRANCH = KingdomsAtWar.id("textures/gui/arena/gunst.png");
    private static final int WIDE = 122;
    private static final int HIGH = 16;

    private static @Nullable Murmur murmur;
    /** Die Menge, die gerade zusieht, und wann sie zuletzt da war. */
    private static @Nullable CrowdEntity crowd;
    private static float favour;
    private static float fade;
    private static float flash;
    private static int before = -1;

    private ArenaClient() {}

    // =====================================================================================
    // Das Gemurmel
    // =====================================================================================

    private static final class Murmur extends AbstractTickableSoundInstance {
        private final CrowdEntity from;

        Murmur(CrowdEntity from) {
            super(ArenaGames.CROWD_MURMUR.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.from = from;
            this.looping = true;
            this.delay = 0;
            this.relative = true;                                                              // (sie sitzen ringsum: In der Mitte kommt es von überall)
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 0.01f;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Minecraft minecraft = Minecraft.getInstance();
            if (this.from.isRemoved() || minecraft.player == null || minecraft.level != this.from.level()) {
                this.stop();
                return;
            }
            double far = minecraft.player.position().distanceTo(this.from.position().add(0.0, 4.0, 0.0));
            float wish = Mth.clamp((float) (1.3 - far / 46.0), 0.0f, 1.0f) * 0.55f * Mth.sqrt(this.from.shown(1.0f) / CrowdEntity.MOST);
            if (this.from.stirred()) {
                wish *= 0.35f;                                                                 // (solange sie jubeln, redet keiner)
            }
            this.volume += Mth.clamp(wish - this.volume, -0.03f, 0.02f);
        }
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof CrowdEntity there) || !there.level().isClientSide()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        if (there.count() > 3 && (murmur == null || murmur.isStopped() || murmur.from != there) && minecraft.player.distanceTo(there) < 60.0f) {
            murmur = new Murmur(there);
            minecraft.getSoundManager().play(murmur);
        }
        if (crowd == null || crowd.isRemoved() || crowd.level() != there.level() || there.distanceTo(minecraft.player) < crowd.distanceTo(minecraft.player)) {
            crowd = there;
        }
        if (crowd == there) {
            boolean counts = there.favour() >= 0 && there.distanceTo(minecraft.player) < 34.0f;
            fade = Mth.clamp(fade + (counts ? 0.08f : -0.05f), 0.0f, 1.0f);
            if (counts) {
                if (before >= 0 && there.favour() < before - 30) {
                    flash = 1.0f;                                                              // (die Gunst war voll und wurde eingelöst)
                }
                before = there.favour();
                favour += (before - favour) * 0.16f;
            } else {
                before = -1;
            }
            flash = Math.max(0.0f, flash - 0.03f);
        }
    }

    // =====================================================================================
    // Die Gunst der Menge
    // =====================================================================================

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, KingdomsAtWar.id("arena_favour"), ArenaClient::render);
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || crowd == null || crowd.level() != minecraft.level || crowd.isRemoved() || fade <= 0.02f || minecraft.gui.hud.isHidden()) {
            return;
        }
        int x = (g.guiWidth() - WIDE) / 2;
        int y = BossBarRenderer.HEIGHT + 6;
        int white = ARGB.color(fade, 0xFFFFFFFF);
        g.blit(RenderPipelines.GUI_TEXTURED, BRANCH, x, y, 0.0f, 0.0f, WIDE, HIGH, WIDE, HIGH, 128, 64, white);
        // der Zweig vergoldet sich von der Mitte nach außen
        int half = Math.round(WIDE / 2.0f * Mth.clamp(favour / 100.0f, 0.0f, 1.0f));
        if (half > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, BRANCH, x + WIDE / 2 - half, y, WIDE / 2.0f - half, 16.0f, half * 2, HIGH, half * 2, HIGH, 128, 64, white);
        }
        float glow = Math.max(flash, favour > 84.0f ? 0.25f + 0.25f * Mth.sin(Util.getMillis() * 0.008f) : 0.0f) * fade;
        if (glow > 0.02f) {
            g.blit(RenderPipelines.GUI_TEXTURED, BRANCH, x, y, 0.0f, 32.0f, WIDE, HIGH, WIDE, HIGH, 128, 64, ARGB.color(glow, 0xFFFFFFFF));
        }
        g.centeredText(minecraft.font, Component.translatable("games.kingdomsatwar.favour"), g.guiWidth() / 2, y + HIGH + 1, ARGB.color(fade * 0.9f, 0xFFF1DDA0));
    }
}
