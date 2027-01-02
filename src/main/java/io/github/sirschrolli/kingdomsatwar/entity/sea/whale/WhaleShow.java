package io.github.sirschrolli.kingdomsatwar.entity.sea.whale;

import net.minecraft.world.phys.Vec3;

/** Was auf dem Bildschirm spritzt, wenn ein Wal bläst, springt, aufschlägt oder durchs Wasser zieht. Der Server sagt bloß, wann; gezeichnet wird es in {@code client.sea.WhaleSpray}. */
public interface WhaleShow {
    WhaleShow NONE = new WhaleShow() {};

    /** Der Blas. */
    default void blow(WhaleEntity whale) {}

    /** Er bricht durch die Oberfläche. */
    default void leap(WhaleEntity whale) {}

    /** Etwas Großes schlägt aufs Wasser; {@code size}: wie lang es ist (Blöcke). */
    default void crash(WhaleEntity whale, Vec3 at, double size) {}

    /** Jeden Tick: Wasser, das von ihm herabströmt, Schaum hinter ihm. */
    default void follow(WhaleEntity whale) {}
}
