package io.github.sirschrolli.kingdomsatwar.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import org.jspecify.annotations.Nullable;

/** Besitzer, wie ihre Soldaten und Tiere sie sehen. */
public final class Owners {
    private Owners() {}

    /**
     * Der Besitzer, wenn er hier ist: in derselben Welt und kein Zuschauer ({@code null}: gerade nicht da). Minecraft kennt ihn auch noch, wenn er durch ein Tor gegangen ist – wer dann seinem
     * Ort nachläuft, rennt zu Koordinaten aus einer anderen Welt und stürzt dort von der nächsten Klippe.
     */
    public static @Nullable LivingEntity here(OwnableEntity pet) {
        LivingEntity owner = pet.getOwner();
        return owner != null && owner.level() == pet.level() && !owner.isSpectator() ? owner : null;
    }
}
