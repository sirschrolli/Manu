package io.github.sirschrolli.kingdomsatwar.block.secret;

import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Eine Stufe, die ein Stufenstein aus der Wand geschoben hat (seit 3.2.3): eine Steinziegeltreppe, die nichts fallen lässt und wieder
 * in der Wand verschwindet, wenn sich die Treppe schließt. Einen Gegenstand dazu gibt es nicht.
 */
public class SecretStepBlock extends StairBlock {
    public SecretStepBlock(BlockState base, Properties properties) {
        super(base, properties);
    }
}
