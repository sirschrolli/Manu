package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Die Reiche lernen aus ihren Kämpfen (seit 2.0): Wer immer mit dem Bogen schießt, trifft beim nächsten Mal auf mehr Schilde und Reiter; wer
 * sich hinter dem Schild versteckt, auf Berserker mit Äxten; wer mit Drachen kommt, auf Drachenjäger. Gemerkt wird je Spieler, wie die
 * Krieger der Reiche gefallen sind – mit der Zeit verblasst es wieder. Die Reiche erzählen es einander.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WarLessons {
    /** So viel zählt ein neuer Kampf gegen alles Frühere. */
    private static final float FORGET = 0.94f;

    private WarLessons() {}

    /** Wie ein Spieler kämpft: je Art, wie oft zuletzt (Anteile von 0 bis 1). */
    public record Lesson(float arrows, float blades, float shield, float riding, float dragons, float magic) {
        public static final Lesson NONE = new Lesson(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        static final Codec<Lesson> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("arrows", 0.0f).forGetter(Lesson::arrows),
                Codec.FLOAT.optionalFieldOf("blades", 0.0f).forGetter(Lesson::blades),
                Codec.FLOAT.optionalFieldOf("shield", 0.0f).forGetter(Lesson::shield),
                Codec.FLOAT.optionalFieldOf("riding", 0.0f).forGetter(Lesson::riding),
                Codec.FLOAT.optionalFieldOf("dragons", 0.0f).forGetter(Lesson::dragons),
                Codec.FLOAT.optionalFieldOf("magic", 0.0f).forGetter(Lesson::magic)).apply(i, Lesson::new));

        /** Verblasst ein wenig und nimmt das Neue auf. */
        Lesson with(boolean arrow, boolean blade, boolean shielded, boolean rode, boolean dragon, boolean spell) {
            float add = 1.0f - FORGET;
            return new Lesson(this.arrows * FORGET + (arrow ? add : 0.0f), this.blades * FORGET + (blade ? add : 0.0f), this.shield * FORGET + (shielded ? add : 0.0f),
                    this.riding * FORGET + (rode ? add : 0.0f), this.dragons * FORGET + (dragon ? add : 0.0f), this.magic * FORGET + (spell ? add : 0.0f));
        }
    }

    /** Was die Reiche von den Spielern wissen (gespeichert an der Oberwelt). */
    public static final class Book {
        public static final Codec<Book> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Lesson.CODEC).xmap(Book::new, book -> Map.copyOf(book.players));
        private final Map<UUID, Lesson> players = new HashMap<>();

        public Book() {}

        Book(Map<UUID, Lesson> players) {
            this.players.putAll(players);
        }
    }

    public static Lesson of(ServerLevel level, UUID player) {
        return level.getServer().overworld().getData(ModAttachments.WAR_LESSONS).players.getOrDefault(player, Lesson.NONE);
    }

    static void learn(ServerLevel level, UUID player, Lesson lesson) {
        ServerLevel overworld = level.getServer().overworld();
        Book book = overworld.getData(ModAttachments.WAR_LESSONS);
        book.players.put(player, lesson);
        overworld.setData(ModAttachments.WAR_LESSONS, book);
    }

    /** Ein Krieger ist gefallen: Woran lag es? */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof RealmWarriorEntity) || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        DamageSource source = event.getSource();
        UUID owner = source.getEntity() == null ? null : io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar.ownerOf(source.getEntity());
        if (source.getEntity() instanceof ServerPlayer player) {
            boolean arrow = source.getDirectEntity() instanceof Projectile;
            boolean blade = source.getDirectEntity() == player;
            boolean shielded = player.getOffhandItem().has(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS)
                    || player.getMainHandItem().has(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS);
            boolean dragon = player.getVehicle() instanceof DragonEntity;
            learn(level, player.getUUID(), of(level, player.getUUID()).with(arrow, blade, shielded, player.isPassenger() && !dragon, dragon, !arrow && !blade));
        } else if (owner != null && source.getEntity() instanceof DragonEntity) {
            learn(level, owner, of(level, owner).with(false, false, false, false, true, false));
        }
    }

    /** Wie sehr sie sich auf ihn eingestellt haben (0 bis 1), für die Anzeige und die Kriegsräte. */
    public static float wary(Lesson lesson) {
        return Mth.clamp(lesson.arrows() + lesson.blades() + lesson.dragons() + lesson.magic(), 0.0f, 1.0f);
    }
}
