package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server: Der Spieler steckt einen Punkt in den Knoten {@code skill} des Talentbaums (Nummer in {@link HeroSkill}, seit
 * 3.6.2 – zuvor ein freies Talent) – oder verteilt mit {@code skill = -1} alle Talentpunkte (Kampf), mit {@code -2} alle
 * Handwerkspunkte neu. Der Server prüft alles noch einmal, auch, ob der Knoten schon offen ist.
 */
public record HeroTalentPayload(int skill) implements CustomPacketPayload {
    public static final int RESET = -1;
    /** Die Handwerkspunkte neu verteilen (seit 1.11). */
    public static final int RESET_CRAFT = -2;
    /** Den ganzen Talentbaum neu verteilen – beide Töpfe (seit 3.6.2). */
    public static final int RESET_ALL = -3;
    public static final CustomPacketPayload.Type<HeroTalentPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("hero_talent"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HeroTalentPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HeroTalentPayload::skill, HeroTalentPayload::new);

    @Override
    public CustomPacketPayload.Type<HeroTalentPayload> type() {
        return TYPE;
    }

    static void handle(HeroTalentPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        HeroSkill[] skills = HeroSkill.values();
        if (payload.skill() == RESET) {
            HeroLevel.reset(player, HeroLevel.Pot.COMBAT);
        } else if (payload.skill() == RESET_CRAFT) {
            HeroLevel.reset(player, HeroLevel.Pot.CRAFT);
        } else if (payload.skill() == RESET_ALL) {
            HeroLevel.resetAll(player);
        } else if (payload.skill() >= 0 && payload.skill() < skills.length) {
            HeroLevel.spend(player, skills[payload.skill()]);
        }
    }
}
