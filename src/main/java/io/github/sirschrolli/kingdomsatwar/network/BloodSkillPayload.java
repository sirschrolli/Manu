package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.vampire.BloodPath;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 2.3.1): Der Vampir steigert eine Fähigkeit seines Blutpfads – der Server prüft Punkte und Stufe nach. */
public record BloodSkillPayload(int skill) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BloodSkillPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("blood_skill"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BloodSkillPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BloodSkillPayload::skill, BloodSkillPayload::new);

    @Override
    public CustomPacketPayload.Type<BloodSkillPayload> type() {
        return TYPE;
    }

    static void handle(BloodSkillPayload payload, IPayloadContext context) {
        BloodPath.Skill[] skills = BloodPath.Skill.values();
        if (context.player() instanceof ServerPlayer player && payload.skill() >= 0 && payload.skill() < skills.length) {
            BloodPath.learn(player, skills[payload.skill()]);
        }
    }
}
