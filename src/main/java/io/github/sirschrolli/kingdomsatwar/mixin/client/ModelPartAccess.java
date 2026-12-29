package io.github.sirschrolli.kingdomsatwar.mixin.client;

import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Woraus ein gebackenes Modellteil besteht – so teilt ZombieJoints Arme und Beine an ihren Gelenken. */
@Mixin(ModelPart.class)
public interface ModelPartAccess {
    @Accessor("cubes")
    List<ModelPart.Cube> kingdomsatwar$cubes();

    @Accessor("children")
    Map<String, ModelPart> kingdomsatwar$children();
}
