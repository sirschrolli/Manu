package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.army.ArmyRoster;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Wie sehr ein Spieler den Reichen Angst macht (seit 2.0): seine Siedlung, sein Heer, seine Drachen, eroberte Burgen, sein Rang als Held.
 * Solange er klein ist, streitet jedes Reich für sich; wird er mächtig, leihen sie einander Truppen, sperren den Handel, setzen ein
 * Kopfgeld aus – und zuletzt setzen sich ihre Herrscher an einen Tisch.
 */
public final class Threat {
    /** Ab hier schicken befreundete Reiche einem Heerhaufen ein paar Leute mit. */
    public static final int LEND = 35;
    /** Ab hier sperren sie den Handel und setzen ein Kopfgeld aus. */
    public static final int BOUNTY = 55;
    /** Ab hier beraten die Herrscher einen gemeinsamen Krieg. */
    public static final int COUNCIL = 70;
    /** Ab hier zieht der Herrscher selbst mit in den Krieg. */
    public static final int KING = 120;

    private Threat() {}

    /** Die Bedrohung in Punkten (0: niemand kennt ihn; über 100: ein Großkönig). */
    public static int of(ServerLevel level, ServerPlayer player, Town town) {
        double points = town.tier().ordinal() * 11.0 + Math.min(12.0, town.residents().size() * 0.5);
        if (town.crowned()) {
            points += 12.0;
        }
        points += Math.min(36.0, ArmyRoster.of(level.getServer()).count(player.getUUID()) * 1.2);
        points += Math.min(24.0, DragonWar.warDragons(level, player.getUUID(), player.position(), 128.0).size() * 8.0);
        points += Math.min(24.0, HeroLevel.of(player).level() * 0.5);
        RealmState state = RealmState.of(level);
        for (Realm realm : state.known()) {
            if (state.isConquered(realm) && player.getUUID().equals(state.conqueror(realm))) {
                points += realm.great() ? 18.0 : 9.0;
            }
        }
        return (int) Math.round(points);
    }
}
