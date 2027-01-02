package io.github.sirschrolli.kingdomsatwar.war.captain;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.war.Courage;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Hauptleute mit Namen im Dienst eines Spielers (Teil 10): Ihre Eigenart hilft jetzt seinen Soldaten, solange sie in der Nähe sind – der Wall
 * deckt sie, der Eiserne hält sie bei der Stange, der Rufer macht sie stärker, der Fuchs schneller, der Feldscher versorgt ihre Wunden, die Fackel
 * steckt ihre Pfeile an, das Falkenauge schärft ihren Blick. Bär und Klinge kämpfen selbst besser.
 */
public final class OwnCaptains {
    /** So weit (Blöcke) reicht ihre Wirkung. */
    public static final double REACH = 20.0;
    private static final Identifier LED = KingdomsAtWar.id("led_by_captain");
    private static final Identifier SELF = KingdomsAtWar.id("captain_himself");

    private OwnCaptains() {}

    /** Einmal in der Sekunde: Welche Hauptleute sind in seiner Nähe? */
    public static Set<Quirk> refresh(ServerLevel level, SoldierEntity soldier) {
        EnumSet<Quirk> led = EnumSet.noneOf(Quirk.class);
        for (SoldierEntity captain : level.getEntitiesOfClass(SoldierEntity.class, soldier.getBoundingBox().inflate(REACH, 10.0, REACH),
                s -> s.isAlive() && s.quirk() != null && s.getSoldierType() == SoldierType.CAPTAIN && (s == soldier || Courage.mates(soldier, s)))) {
            led.add(captain.quirk());
        }
        set(soldier, Attributes.ATTACK_DAMAGE, LED, (led.contains(Quirk.HORN) ? 0.12 : 0.0) + (led.contains(Quirk.HOUNDS) ? 0.06 : 0.0));
        set(soldier, Attributes.MOVEMENT_SPEED, LED, led.contains(Quirk.FOX) ? 0.08 : 0.0);
        if (soldier.quirk() == Quirk.DUEL) {
            set(soldier, Attributes.ATTACK_DAMAGE, SELF, 0.3);
        }
        if (soldier.quirk() == Quirk.BEAR) {
            set(soldier, Attributes.MAX_HEALTH, SELF, 0.4);
        }
        if (led.contains(Quirk.LEECH) && soldier.getHealth() < soldier.getMaxHealth() && soldier.tickCount % 60 < 20) {
            soldier.heal(1.5f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, soldier.getX(), soldier.getY(0.7), soldier.getZ(), 2, 0.3, 0.3, 0.3, 0.0);
        }
        return led;
    }

    private static void set(SoldierEntity soldier, Holder<Attribute> attribute, Identifier name, double by) {
        AttributeInstance value = soldier.getAttribute(attribute);
        if (value == null) {
            return;
        }
        AttributeModifier now = value.getModifier(name);
        if (by == 0.0) {
            if (now != null) {
                value.removeModifier(name);
            }
        } else if (now == null || now.amount() != by) {
            value.addOrUpdateTransientModifier(new AttributeModifier(name, by, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** Wirkt diese Eigenart gerade auf ihn? */
    public static boolean near(ServerLevel level, SoldierEntity soldier, Quirk quirk) {
        return soldier.ledBy().contains(quirk);
    }

    /** Wie viel von einem Treffer bei ihm ankommt. */
    public static float shield(ServerLevel level, SoldierEntity soldier) {
        return soldier.ledBy().contains(Quirk.WALL) ? 0.86f : 1.0f;
    }
}
