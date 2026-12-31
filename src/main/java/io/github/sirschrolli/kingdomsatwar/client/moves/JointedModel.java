package io.github.sirschrolli.kingdomsatwar.client.moves;

import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import org.jspecify.annotations.Nullable;

/** Eine Menschengestalt von Minecraft, die Gelenke bekommen hat (Spieler und ihre Rüstungen; siehe HumanoidModelMixin). */
public interface JointedModel {
    @Nullable ZombieJoints kingdomsatwar$joints();

    void kingdomsatwar$setJoints(@Nullable ZombieJoints joints);
}
