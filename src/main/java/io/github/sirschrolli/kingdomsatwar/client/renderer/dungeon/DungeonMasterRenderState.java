package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Zeichenzustand Manuels des Dungeon Masters (seit 3.2.8). */
public class DungeonMasterRenderState extends LivingEntityRenderState {
    /** Wo er gerade ist (Ordinalzahl von {@code DungeonMasterEntity.Mode}): am Tor, wartend am Ende, im Kampf. */
    public int mode;
    /** Laufende Kunst (Ordinalzahl von {@code DungeonMasterEntity.Attack}) und Ticks darin. */
    public int attack;
    public float attackTime;
    /** Unter der Natürlichen Zwanzig (goldener Schein). */
    public boolean rage;
    /** Wie schnell er gerade geht (Blöcke je Tick). */
    public float speed;
}
