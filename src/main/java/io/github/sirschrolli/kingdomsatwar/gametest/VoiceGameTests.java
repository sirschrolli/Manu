package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der eigenen Stimmen (4.0.2): Die Wesen der Dungeons und Kerker – Spinnen, Knochen, Pilze, Uhrwerk, Schlacke, Runen,
 * Hammerknecht, Gorrak, Manuel – klingen bei Schmerz und Tod nach sich selbst (Klänge der Mod, „entity.&lt;wesen&gt;.hurt/death“),
 * die gewöhnlichen auch in Ruhe; keiner leiht sich mehr einen Klang von Minecraft.
 */
final class VoiceGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OWN =
            ModGameTests.TEST_FUNCTIONS.register("voices_dungeon", () -> VoiceGameTests::own);

    private VoiceGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(OWN.getId(), new FunctionGameTestInstance(OWN.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    /** Wesen, Name der Stimme, ob es schon ohne Kampf ruft (Bosse rufen erst, wenn sie erwacht sind). */
    private record Fall(DeferredHolder<EntityType<?>, ? extends EntityType<?>> type, String voice, boolean ruft) {}

    private static void own(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Fall> faelle = List.of(
                new Fall(ModEntities.SPIDERLING, "spiderling", true), new Fall(ModEntities.WEB_WEAVER, "web_weaver", true),
                new Fall(ModEntities.SPIDER_KNIGHT, "spider_knight", false), new Fall(ModEntities.BROOD_MOTHER, "brood_mother", false),
                new Fall(ModEntities.SPIDER_QUEEN, "spider_queen", false), new Fall(ModEntities.CRYPT_KING, "crypt_king", false),
                new Fall(ModEntities.CHAIN_LORD, "chain_lord", false), new Fall(ModEntities.GRAVE_WARDEN, "grave_warden", true),
                new Fall(ModEntities.BONE_CALLER, "bone_caller", true), new Fall(ModEntities.CRYPT_CRAWLER, "crypt_crawler", true),
                new Fall(ModEntities.THORN_WIGHT, "thorn_wight", true), new Fall(ModEntities.THORN_QUEEN, "thorn_wight", false),
                new Fall(ModEntities.MYCELIUM_MOTHER, "mycelium_mother", false), new Fall(ModEntities.FUNGAL_COLOSSUS, "fungal_colossus", false),
                new Fall(ModEntities.SHROOM_WALKER, "shroom_walker", true), new Fall(ModEntities.SPORE_PUFFER, "spore_puffer", true),
                new Fall(ModEntities.GEAR_ROLLER, "gear_roller", true), new Fall(ModEntities.CLOCKWORK_SOLDIER, "clockwork_soldier", true),
                new Fall(ModEntities.BRASS_SENTINEL, "brass_sentinel", false), new Fall(ModEntities.SLAG_GOLEM, "slag_golem", true),
                new Fall(ModEntities.RUNE_WARDEN, "rune_warden", false), new Fall(ModEntities.HAMMER_THRALL, "hammer_thrall", true),
                new Fall(ModEntities.GORRAK, "gorrak", false), new Fall(ModEntities.DUNGEON_MASTER, "dungeon_master", false));
        try {
            Method hurt = LivingEntity.class.getDeclaredMethod("getHurtSound", DamageSource.class);
            Method death = LivingEntity.class.getDeclaredMethod("getDeathSound");
            Method ambient = net.minecraft.world.entity.Mob.class.getDeclaredMethod("getAmbientSound");
            hurt.setAccessible(true);
            death.setAccessible(true);
            ambient.setAccessible(true);
            for (Fall f : faelle) {
                Entity e = f.type().get().create(level, EntitySpawnReason.COMMAND);
                helper.assertTrue(e instanceof LivingEntity, "kein Lebewesen: " + f.voice());
                LivingEntity living = (LivingEntity) e;
                pruefe(helper, (SoundEvent) hurt.invoke(living, level.damageSources().generic()), f.voice(), "hurt");
                pruefe(helper, (SoundEvent) death.invoke(living), f.voice(), "death");
                if (f.ruft()) {
                    pruefe(helper, (SoundEvent) ambient.invoke(living), f.voice(), "ambient");
                }
                e.discard();
            }
        } catch (ReflectiveOperationException ex) {
            helper.fail("Stimmen nicht prüfbar: " + ex);
        }
        helper.succeed();
    }

    private static void pruefe(GameTestHelper helper, SoundEvent sound, String voice, String art) {
        helper.assertTrue(sound != null, voice + ": kein Klang für " + art);
        Identifier id = sound.location();
        helper.assertTrue(KingdomsAtWar.MODID.equals(id.getNamespace()) && id.getPath().equals("entity." + voice + "." + art),
                voice + ": " + art + " klingt nach " + id + " statt nach seiner eigenen Stimme");
    }
}
