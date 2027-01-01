package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.monster.UndeadCitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderState;
import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.UndeadVillager;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/**
 * Untote Dorfbewohner: Modell und Berufstracht der lebenden Dorfbewohner (gleiche Zusatzteile je Beruf), verweste Haut
 * und glimmende Augen; Rüstung, Gegenstände in der Hand, Jungtiere und das Zittern beim Heilen wie bei Vanilla.
 */
public class UndeadVillagerRenderer extends HumanoidMobRenderer<UndeadVillager, CitizenRenderState, UndeadCitizenModel> {
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();
    private static final Map<String, RenderType> GLOWS = new HashMap<>();

    /** Was einer dieses Berufs zu Lebzeiten trug: Strohhut, Filzhut, Strickmütze, Bäckermütze, Gugel, Köcher, Umhängetasche, Schürze, Kutte. */
    private static int parts(VillageProfession profession) {
        return switch (profession) {
            case PEASANT -> CitizenModel.HOOD;
            case FARMER -> CitizenModel.BRIM | CitizenModel.CROWN;
            case FISHER -> CitizenModel.CAP | CitizenModel.SATCHEL;
            case SHEPHERD -> CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.SATCHEL;
            case FLETCHER -> CitizenModel.CAP | CitizenModel.FEATHER | CitizenModel.QUIVER;
            case SCRIBE -> CitizenModel.ROBE | CitizenModel.SATCHEL;
            case CARTOGRAPHER -> CitizenModel.CAP | CitizenModel.QUIVER;
            case HERBALIST -> CitizenModel.HOOD | CitizenModel.ROBE | CitizenModel.SATCHEL;
            case ARMORER, WEAPONSMITH, TANNER, INNKEEPER -> CitizenModel.APRON;
            case TOOLSMITH, BUTCHER -> CitizenModel.CAP | CitizenModel.APRON;
            case MASON -> CitizenModel.CAP | CitizenModel.POUCH;
            case BAKER -> CitizenModel.TALL_HAT | CitizenModel.APRON;
            case MERCHANT -> CitizenModel.CAP | CitizenModel.FEATHER | CitizenModel.POUCH;
        };
    }

    public UndeadVillagerRenderer(EntityRendererProvider.Context context) {
        super(context, new UndeadCitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)),
                new UndeadCitizenModel(context.bakeLayer(MonsterRenderers.UNDEAD_CITIZEN_BABY)), 0.5f);
        ArmorModelSet<JointedArmorModel<CitizenRenderState>> grown = ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR, context.getModelSet(), JointedArmorModel::grown);
        ArmorModelSet<JointedArmorModel<CitizenRenderState>> child = ArmorModelSet.bake(MonsterRenderers.HUMANOID_BABY_ARMOR, context.getModelSet(), JointedArmorModel::grown);
        this.addLayer(new HumanoidArmorLayer<>(this, grown, child, context.getEquipmentRenderer()));
        this.addLayer(new GlowLayer<>(this, state -> state instanceof UndeadVillagerRenderState undead ? undead.glow : null));
        this.addLayer(new ZombiePartsLayer<>(this, context, Shambler.Kind.VILLAGER, this::getTextureLocation));
    }

    private static String key(VillageProfession profession, int variant) {
        return profession.id() + "_" + (variant + 1);
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new UndeadVillagerRenderState();
    }

    @Override
    public void extractRenderState(UndeadVillager entity, CitizenRenderState citizen, float partialTicks) {
        super.extractRenderState(entity, citizen, partialTicks);
        if (!(citizen instanceof UndeadVillagerRenderState state)) {
            return;
        }
        VillageProfession profession = entity.getProfession();
        String key = key(profession, entity.getVariant());
        state.texture = TEXTURES.computeIfAbsent(key, k -> KingdomsAtWar.id("textures/entity/undead_villager/" + k + ".png"));
        state.glow = GLOWS.computeIfAbsent(key, k -> RenderTypes.eyes(KingdomsAtWar.id("textures/entity/undead_villager/" + k + "_glow.png")));
        state.parts = parts(profession);
        state.feminine = entity.isFeminine();
        state.working = false;
        state.hammer = false;
        state.isAggressive = entity.isAggressive();
        state.isConverting = entity.isConverting();
    }

    @Override
    protected boolean isShaking(CitizenRenderState state) {
        return super.isShaking(state) || state instanceof UndeadVillagerRenderState undead && undead.isConverting;
    }

    /** Er kippt im Tod nicht zur Seite: Er fällt, wie es seine Bewegung sagt. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    /** Wer fällt oder kriecht, ragt über seinen Kasten hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(UndeadVillager entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.2, 0.8, 1.2);
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : KingdomsAtWar.id("textures/entity/undead_villager/peasant_1.png");
    }
}
