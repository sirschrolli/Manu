package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.SoldierModel;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Zeichnet den Gesandten eines Reichs (seit 3.0.2): das Soldatenmodell mit Umhang und Federhut, im Rock seines Reichs (die großen
 * Reiche haben je einen eigenen, die kleineren einen in der Farbe ihres Feldes). Nach einem Vertrag verneigt er sich (wie ein Gruß).
 */
public class RealmEnvoyRenderer extends HumanoidMobRenderer<RealmEnvoyEntity, KingdomHumanoidRenderState, SoldierModel> {
    public RealmEnvoyRenderer(EntityRendererProvider.Context context) {
        super(context, new SoldierModel(context.bakeLayer(ModModelLayers.SOLDIER)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    public static Identifier texture(Realm realm) {
        if (!realm.great()) {
            return KingdomsAtWar.id("textures/entity/realm/lesser/" + realm.field().getSerializedName() + "/envoy.png");
        }
        return KingdomsAtWar.id("textures/entity/realm/" + realm.id() + "/envoy.png");
    }

    @Override
    public KingdomHumanoidRenderState createRenderState() {
        return new KingdomHumanoidRenderState();
    }

    @Override
    public void extractRenderState(RealmEnvoyEntity envoy, KingdomHumanoidRenderState state, float partialTicks) {
        super.extractRenderState(envoy, state, partialTicks);
        state.texture = texture(envoy.realm());
        state.cape = true;
        state.plume = true;
        state.quiver = false;
        state.rank = 0;
        state.salute = envoy.bowAmount() > 0.0f ? 0.5f : 0.0f;
        SoldierRenderer.extractCape(envoy, state, partialTicks);
        state.relief = SkinReliefLayer.wanted(state);
    }

    /** Im Fenster des Gesandten (sein Bild im Rahmen) steht kein Namensschild über ihm. */
    @Override
    protected boolean shouldShowName(RealmEnvoyEntity envoy, double distanceSquared) {
        return !(net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.army.EnvoyScreen)
                && super.shouldShowName(envoy, distanceSquared);
    }

    @Override
    public Identifier getTextureLocation(KingdomHumanoidRenderState state) {
        return state.texture != null ? state.texture : texture(Realm.EISENMARK);
    }
}
