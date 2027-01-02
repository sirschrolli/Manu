package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.network.HeroGesturePayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import java.util.function.ObjIntConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Kurze Bewegungen, die kein Hieb sind (seit 2.0): die Parade, der Stoß ins Blasrohr, der Rückstoß der Donnerbüchse. Der eigene Spieler sieht seine sofort, alle anderen
 * in der Nähe bekommen eine kleine Nachricht.
 */
public final class Gestures {
    public static final int PARRY = 0;
    public static final int BLOW = 1;
    public static final int RECOIL = 2;
    /** Der Himmelsspeer: Ansturm und Wurf; die Lichtklinge: Lichtsichel und Weltenklinge. */
    public static final int DASH = 3;
    public static final int HURL = 4;
    public static final int SICKLE = 5;
    public static final int WORLD_BLADE = 6;

    /** Zeigt eine Bewegung an einer Figur (auf dem Bildschirm; die Spielseite trägt sich hier ein). */
    public static @Nullable ObjIntConsumer<LivingEntity> screen;

    private Gestures() {}

    /** Beide Seiten rufen das auf: Der eigene Bildschirm zeigt es gleich, der Server sagt es den anderen. */
    public static void show(LivingEntity who, int gesture) {
        if (who.level() instanceof ServerLevel level) {
            HeroGesturePayload payload = new HeroGesturePayload(who.getId(), gesture);
            for (ServerPlayer near : level.players()) {
                if (near != who && near.distanceToSqr(who) < 64.0 * 64.0) {
                    ModNetwork.send(near, payload);
                }
            }
        } else if (screen != null && who instanceof Player) {
            screen.accept(who, gesture);
        }
    }

    /** Sagt es auch dem, der sie macht – wenn sein Bildschirm es nicht selbst wissen konnte. */
    static void tell(ServerPlayer who, int gesture) {
        ModNetwork.send(who, new HeroGesturePayload(who.getId(), gesture));
    }
}
