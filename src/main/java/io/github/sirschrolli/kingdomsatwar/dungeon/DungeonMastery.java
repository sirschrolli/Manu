package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Manuel der Dungeon Master (seit 3.2.8): Vor jedem Schlund, durch den noch niemand ging, steht Manuel – bei ihm macht man den Dungeon
 * dahinter schwerer. Was die Stufen bewirken, steht hier (seit 1.0 Beta 6 deutlich härter):
 * <ul>
 *   <li><b>Stufe 1</b> – Manuel würfelt einen Fluch oder Segen dazu (drei von vier ein Fluch), und die Gegner haben die Hälfte mehr
 *   Leben;</li>
 *   <li><b>Stufe 2</b> – drei Flüche oder Segen (vier von fünf ein Fluch), die Gegner doppelt so viel Leben und ein Viertel mehr
 *   Schaden;</li>
 *   <li><b>Stufe 3</b> – vier (fünf von sechs ein Fluch), dreifaches Leben, die Hälfte mehr Schaden, und Manuel verschwindet mit einem
 *   dreckigen Lachen: Er wartet am Ende des Dungeons, und wer ihn dort anspricht, muss gegen ihn kämpfen ({@link DungeonMasterEntity}).</li>
 * </ul>
 * Jede Stufe bringt mehr Erfahrung (×1,25, ×1,5, ×2) und mehr Beute (je Stufe ein weiterer Griff in jede Truhe, mit zwei Fünfteln
 * Wahrscheinlichkeit, und die Kargheit milder). (Bis 1.0 Beta 5: ein und zwei Extra-Würfe, die Hälfte mehr Leben ab Stufe 2.)
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonMastery {
    /** Die höchste Stufe. */
    public static final int MAX = 3;
    /** Manuels Farbe (Titel, Nachrichten): ein helles Violett. */
    public static final int COLOR = 0xC79BFF;
    /** Die Kennung des Mehr an Leben, das die Gegner auf Manuels Stufen haben – sein Betrag verrät auch die Stufe ({@link #harder}). */
    public static final Identifier HEALTH = KingdomsAtWar.id("dungeon_mastery");
    /** So viel mehr Leben haben die Gegner je Stufe: +50 %, +100 %, +200 %. */
    private static final double[] TOUGHER = {0.0, 0.5, 1.0, 2.0};
    /** So viel mehr Schaden machen sie je Stufe: auf Stufe 2 ein Viertel, auf Stufe 3 die Hälfte. */
    private static final float[] HARDER = {0.0f, 0.0f, 0.25f, 0.5f};
    /** Flüche und Segen, die Manuel je Stufe dazuwürfelt. */
    private static final int[] EXTRA_BANES = {0, 1, 3, 4};
    /** Jeder wievielte dieser Würfe ein Segen wird (die anderen Flüche): jeder vierte, fünfte, sechste. */
    private static final int[] BLESSING_ODDS = {4, 4, 5, 6};
    /** Erfahrung je Stufe. */
    private static final float[] EXPERIENCE = {1.0f, 1.25f, 1.5f, 2.0f};
    /** So wahrscheinlich ist je Stufe ein weiterer Griff in eine Truhe. */
    public static final float EXTRA_ROLL = 0.4f;
    /** So viel milder ist die Kargheit je Stufe. */
    public static final float MILDNESS = 0.08f;

    private DungeonMastery() {}

    private static int clamp(int stage) {
        return Math.max(0, Math.min(MAX, stage));
    }

    /** Wie viele Flüche und Segen Manuel auf dieser Stufe dazuwürfelt (1, 3, 4). */
    public static int extraBanes(int stage) {
        return EXTRA_BANES[clamp(stage)];
    }

    /** Jeder wievielte Extra-Wurf auf dieser Stufe ein Segen wird (4, 5, 6 – je höher, desto öfter ein Fluch). */
    public static int blessingOdds(int stage) {
        return BLESSING_ODDS[clamp(stage)];
    }

    /** So viel mehr Leben haben die Gegner auf dieser Stufe (Anteil: 0,5, 1, 2). */
    public static double health(int stage) {
        return TOUGHER[clamp(stage)];
    }

    /** So viel mehr Schaden machen die Gegner auf dieser Stufe (Anteil: 0, 0,25, 0,5). */
    public static float damage(int stage) {
        return HARDER[clamp(stage)];
    }

    /** Wie viel mehr Erfahrung es auf dieser Stufe gibt (Faktor). */
    public static float experience(int stage) {
        return EXPERIENCE[clamp(stage)];
    }

    /** Mehr Leben (für jeden Gegner, der im Dungeon erwacht) – einmal, voll geheilt; den Schaden hebt {@link #onIncomingDamage}. */
    public static void toughen(Mob mob, int stage) {
        double more = health(stage);
        if (more <= 0.0) {
            return;
        }
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getModifier(HEALTH) == null) {
            health.addPermanentModifier(new AttributeModifier(HEALTH, more, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            mob.setHealth(mob.getMaxHealth());
        }
    }

    /**
     * Wie viel härter dieser Gegner trifft (Anteil, 0: nicht) – nach dem Mehr an Leben, das ihm Manuels Stufe gab. (Gegner aus Dungeons
     * von vor 1.0 Beta 6 tragen dort nur die Hälfte und treffen wie bisher.)
     */
    public static float harder(LivingEntity mob) {
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        AttributeModifier more = health == null ? null : health.getModifier(HEALTH);
        if (more == null) {
            return 0.0f;
        }
        for (int stage = MAX; stage >= 1; stage--) {
            if (more.amount() >= TOUGHER[stage] - 1.0e-6) {
                return HARDER[stage];
            }
        }
        return 0.0f;
    }

    /** Seit 1.0 Beta 6: Gegner von Manuels Stufe 2 und 3 treffen härter – mit der Waffe, mit Pfeilen, mit Zaubern. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker != event.getEntity()) {
            float more = harder(attacker);
            if (more > 0.0f) {
                event.setAmount(event.getAmount() * (1.0f + more));
            }
        }
    }

    /** Die Stufe des Dungeons an dieser Stelle (0: keiner, oder Manuel hat nichts gewählt). */
    public static int at(ServerLevel level, Vec3 pos) {
        if (!DungeonWorlds.isRealm(level)) {
            return 0;
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).byIndex(DungeonRealm.index(pos.x));
        if (dungeon == null) {
            return 0;
        }
        DungeonTheme theme = DungeonTheme.of(level.dimension());
        return theme == null || theme == dungeon.theme() ? dungeon.mastery() : 0;
    }

    public static int at(Entity entity) {
        return entity.level() instanceof ServerLevel level ? at(level, entity.position()) : 0;
    }

    /** Heldenerfahrung im Dungeon: je Stufe mehr. */
    public static int scaleExperience(ServerPlayer player, int amount) {
        int stage = at(player);
        return stage <= 0 ? amount : Math.round(amount * experience(stage));
    }

    /**
     * Der Endgegner ist gefallen: Auf Stufe 3 tritt Manuel jetzt in der Mitte seiner Halle aus dem Schatten und wartet – wer ihn anspricht,
     * muss gegen ihn kämpfen. (Einmal je Dungeon; ist er besiegt, kommt er nicht wieder.)
     */
    public static void endgame(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party) {
        if (dungeon.mastery() < MAX || dungeon.masteryState().manuel() != 0) {
            return;
        }
        BlockPos at = hall(dungeon);
        if (at == null) {
            return;
        }
        DungeonMasterEntity manuel = ModEntities.DUNGEON_MASTER.get().create(realm, EntitySpawnReason.EVENT);
        if (manuel == null) {
            return;
        }
        manuel.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180.0f, 0.0f);
        manuel.waitAtEnd(dungeon.index());
        realm.addFreshEntity(manuel);
        manuel.arrive(realm);
        dungeon.setManuel(DungeonWorlds.Mastery.WAITING);
        for (ServerPlayer player : party) {
            io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.dungeon_master.waiting").withColor(COLOR));
        }
    }

    /** Die Mitte der Halle des Endgegners (auf ihrem Boden) – oder {@code null}. */
    public static BlockPos hall(DungeonWorlds.Dungeon dungeon) {
        DungeonPlan plan = dungeon.plan();
        DungeonPlan.Room boss = plan.first(DungeonPlan.Kind.BOSS);
        if (boss == null) {
            return null;
        }
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        return new BlockPos(corner.getX() + (boss.i0 + boss.i1 + 1) * DungeonRealm.CELL / 2, DungeonRealm.floorY(boss.floor),
                corner.getZ() + (boss.j0 + boss.j1 + 1) * DungeonRealm.CELL / 2);
    }
}
