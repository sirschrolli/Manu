package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.DungeonEchoPayload;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Realm;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Den Wächter einer Dungeon-Ebene hört man, bevor man ihn sieht (seit 2.0): Er atmet hinter den Mauern, und wer nahe genug ist, hört sein Herz. Wo er steht,
 * sagt der Server ({@link DungeonEchoPayload}). Was sonst in den Gängen scharrt und schnauft, gehört zu {@link CaveAmbience}.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
final class DungeonSounds {
    private static final float LOUD = 1.25f;
    private static @Nullable Vec3 guardian;
    private static int until;
    private static int next;
    private static int now;

    private DungeonSounds() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(DungeonEchoPayload.TYPE, (payload, context) -> {
            guardian = payload.at();
            until = now + 70;
        });
    }

    static void reset() {
        guardian = null;
        next = 0;
    }

    static void tick(Scene scene) {
        now = scene.ticks();
        if (guardian == null || now > until || scene.realm() != Realm.DUNGEON) {
            guardian = null;
            return;
        }
        if (now < next || BiomeAmbience.fight() > 0.2f) {
            return;
        }
        double away = guardian.distanceTo(scene.ear());
        if (away > 72.0 || away < 5.0) {
            return;
        }
        RandomSource random = scene.level().getRandom();
        float near = (float) Mth.clamp(1.0 - away / 72.0, 0.0, 1.0);
        boolean heart = away < 32.0 && random.nextFloat() < 0.55f;
        SpotVoice.play(heart ? "boss_heart" : "boss_breath", guardian, (0.6f + 0.4f * near) * scene.master() * LOUD, 1.0f);
        next = now + Math.round(Mth.lerp(near, 210.0f, 85.0f)) + random.nextInt(60);
    }
}
