package io.github.sirschrolli.kingdomsatwar.client.bounty;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.BanditRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.KingdomHumanoidRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Zeichnet den Hauptmann einer gesuchten Bande (seit 2.3.2): das Modell der Banditen in weinrotem Rock, mit schwarzem Hut und Goldband,
 * weiß-roter Feder und einem Umhang, der beim Gehen nach hinten weht.
 */
public class BanditCaptainRenderer extends BanditRenderer {
    public BanditCaptainRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** Die Haut eines Hauptmanns (eine je Gesicht der Banditen). */
    public static Identifier texture(int face) {
        return KingdomsAtWar.id("textures/entity/bandit/bandit_captain_" + (Mth.clamp(face, 0, BanditEntity.VARIANTS - 1) + 1) + ".png");
    }

    @Override
    public void extractRenderState(BanditEntity bandit, KingdomHumanoidRenderState state, float partialTicks) {
        super.extractRenderState(bandit, state, partialTicks);
        state.texture = texture(bandit.getVariant());
        state.cape = true;
        state.plume = true;
        float speed = bandit.walkAnimation.speed(partialTicks);
        float pos = bandit.walkAnimation.position(partialTicks);
        state.capeLean = Mth.clamp(speed * 55.0f, 0.0f, 60.0f);
        state.capeFlap = Mth.sin(pos * 0.45f) * speed * 6.0f + Mth.sin(state.ageInTicks * 0.09f) * 1.5f;
        state.relief = io.github.sirschrolli.kingdomsatwar.client.renderer.SkinReliefLayer.wanted(state);
    }
}
