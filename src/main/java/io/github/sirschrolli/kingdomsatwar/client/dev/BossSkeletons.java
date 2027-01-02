package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.mixin.client.ModelPartAccess;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Schreibt die Gelenke der Drachen-Bosse ins Protokoll (Name, Ort und Drehung in Ruhe, Kästen), damit tools/wesen/drachenbosse.py ihnen neue Leiber auf dieselben Knochen
 * bauen kann. Zeilen: {@code GELENK boss|pfad|x|y|z|xRot|yRot|zRot|kästen}.
 */
final class BossSkeletons {
    private BossSkeletons() {}

    static void dump(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> {
            Map<String, ModelLayerLocation> all = Map.of("pyrrhon", ModModelLayers.PYRRHON, "glaciara", ModModelLayers.GLACIARA, "verdantis", ModModelLayers.VERDANTIS,
                    "terragon", ModModelLayers.TERRAGON, "voltarion", ModModelLayers.VOLTARION, "thalassa", ModModelLayers.THALASSA, "nyxar", ModModelLayers.NYXAR);
            all.forEach((name, layer) -> part(name, "", minecraft.getEntityModels().bakeLayer(layer)));
        }));
    }

    private static void part(String boss, String path, ModelPart part) {
        ModelPartAccess access = (ModelPartAccess) (Object) part;
        StringBuilder cubes = new StringBuilder();
        List<ModelPart.Cube> list = access.kingdomsatwar$cubes();
        for (ModelPart.Cube cube : list) {
            cubes.append(String.format(Locale.ROOT, "%.2f,%.2f,%.2f,%.2f,%.2f,%.2f;", cube.minX, cube.minY, cube.minZ, cube.maxX, cube.maxY, cube.maxZ));
        }
        KingdomsAtWar.LOGGER.info(String.format(Locale.ROOT, "GELENK %s|%s|%.3f|%.3f|%.3f|%.4f|%.4f|%.4f|%s", boss, path, part.x, part.y, part.z, part.xRot, part.yRot, part.zRot, cubes));
        access.kingdomsatwar$children().forEach((name, child) -> part(boss, path.isEmpty() ? name : path + "/" + name, child));
    }
}
