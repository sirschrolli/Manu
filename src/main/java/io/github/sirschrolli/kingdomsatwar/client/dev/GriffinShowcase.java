package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.renderer.biome.GriffinRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.GriffinEntity;
import io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldBiomes;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung „Greif zähmen“ (2.5.3, {@code greif_zaehmen}) in der Felsschlucht der Tier-Vorführung: der wilde Greif auf seiner
 * Felsnadel; geduckt mit rohem Kaninchen – er nimmt an (Herzen); gezähmt sitzend mit seinem Jungen; gesattelt (der goldene und der
 * Rostgreif); aufgesessen am Boden; das Abheben mit erhobenen Schwingen; hoch über der Schlucht von hinten, von der Seite, von vorn
 * und aus eigener Sicht; der Sturzflug auf einen Banditen und der Zugriff mit den Fängen. Die Bilder zeigen gestellte Greife (ohne
 * eigenen Willen, Haltung fest); zum Schluss ein echter Probeflug mit Sprungtaste und Vorwärts, dessen Weg im Protokoll steht.
 */
final class GriffinShowcase {
    private GriffinShowcase() {}

    /** Die Felsschlucht der Tier-Vorführung (dieselbe Stelle). */
    private static final int KX = 6900;
    private static final int KZ = 6000;
    private static final int SY = 200;
    private static final String TAG = "kaw_griffin_stage";
    /** Haltungen (Zeit, Flügelschlag, Sekunden seit dem Zugriff): Gleiten, Schwingen ganz oben, der Zugriff. */
    private static final float[] GLIDE = {100.0f, 0.0f, -1.0f};
    private static final float[] WINGS_UP = {15.7f, 1.0f, -1.0f};
    private static final float[] STRIKE = {200.0f, 0.0f, 0.24f};

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Der Zuschauer schwebt mit dem Auge bei {@code eye} und schaut auf {@code at}. */
    private static void hover(ServerPlayer player, Vec3 eye, Vec3 at) {
        if (player.getVehicle() != null) {
            player.stopRiding();
        }
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        CaravanShowcase.look(player, eye.x, eye.y - 1.62, eye.z, at.x, at.y, at.z);
    }

    /** Blickrichtung des Spielers auf dem Client (auch im Sattel; die Kamera folgt). */
    private static void aim(Minecraft minecraft, float yaw, float pitch) {
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
        minecraft.player.setYHeadRot(yaw);
    }

    private static void aimAt(Minecraft minecraft, Vec3 at) {
        Vec3 d = at.subtract(minecraft.player.getEyePosition());
        aim(minecraft, (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI), (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI));
    }

    /** Ein Greif ohne eigenen Willen (er steht, sitzt oder schwebt, wie gestellt). */
    private static GriffinEntity griffin(ServerLevel level, double x, double y, double z, float yaw, int variant) {
        GriffinEntity griffin = BiomeBeasts.GRIFFIN.get().create(level, EntitySpawnReason.COMMAND);
        griffin.snapTo(x, y, z, yaw, 0.0f);
        griffin.setYBodyRot(yaw);
        griffin.setYHeadRot(yaw);
        griffin.setVariant(variant);
        griffin.setNoAi(true);
        griffin.setPersistenceRequired();
        griffin.addTag(TAG);
        level.addFreshEntity(griffin);
        return griffin;
    }

    /** Ein gezähmter, gesattelter Greif des Spielers; {@code flying}: schon in der Luft. */
    private static GriffinEntity steed(ServerLevel level, double x, double y, double z, float yaw, int variant, boolean flying) {
        GriffinEntity griffin = griffin(level, x, y, z, yaw, variant);
        own(griffin, player(level));
        griffin.setOrderedToSit(false);
        griffin.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        if (flying) {
            griffin.setFlying(true);
        }
        return griffin;
    }

    /** Gehört dem Spieler (ohne Fortschritt – sonst stünde die Meldung im Bild). */
    private static void own(GriffinEntity griffin, ServerPlayer player) {
        griffin.setTame(true, true);
        griffin.setOwner(player);
    }

    /** Der Spieler steigt auf (ohne Kreativflug). */
    private static void mount(ServerPlayer player, GriffinEntity griffin) {
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.snapTo(griffin.getX(), griffin.getY() + 1.0, griffin.getZ(), griffin.getYRot(), 0.0f);
        player.startRiding(griffin, true, true);
    }

    private static void clear(ServerLevel level) {
        ServerPlayer player = player(level);
        if (player.getVehicle() != null) {
            player.stopRiding();
        }
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(KX - 60, SY - 10, KZ - 40, KX + 60, SY + 80, KZ + 70),
                e -> e.entityTags().contains(TAG))) {
            e.discard();
        }
        BiomeBeastShowcase.clear(level, KX, SY, KZ);
    }

    /** Eine feste Haltung für diesen Greif (auf dem Client). */
    private static Step pose(GriffinEntity[] g, int i, float[] pose) {
        return Step.once(minecraft -> GriffinRenderer.DEV_POSE.put(g[i].getUUID(), pose));
    }

    private static Step fov(int degrees) {
        return Step.once(minecraft -> minecraft.options.fov().set(degrees));
    }

    private static String where(Minecraft minecraft) {
        Entity v = minecraft.player.getVehicle();
        if (!(v instanceof GriffinEntity griffin)) {
            return "kein Greif";
        }
        return String.format(Locale.ROOT, "x=%.2f y=%.2f z=%.2f fliegt=%s Tempo=%.2f", v.getX(), v.getY(), v.getZ(), griffin.isFlying(),
                v.getDeltaMovement().length());
    }

    static void griffins(Deque<Step> steps) {
        GriffinEntity[] g = new GriffinEntity[3];
        Mob[] bandit = new Mob[1];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 4500", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(o -> {
            ServerPlayer p = player(o);
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(Items.RABBIT, 3));
            p.getInventory().setItem(1, new ItemStack(Items.CHICKEN, 2));
            p.getInventory().setItem(2, new ItemStack(Items.SADDLE));
            p.getInventory().setSelectedSlot(0);
            hover(p, new Vec3(KX + 4.4, SY + 10.0, KZ + 9.2), new Vec3(KX + 6.5, SY + 10.8, KZ + 13.5));
        }));
        // die Felsschlucht (wie in der Tier-Vorführung)
        BiomeBeastShowcase.build(steps, level -> BiomeBeastShowcase.gorge(level, KX, SY, KZ), OverworldBiomes.ROCK_GORGES, KX, SY, KZ);
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(30));

        // 1: der wilde Greif auf seiner Felsnadel
        steps.add(fov(60));
        steps.add(Step.server(o -> {
            clear(o);
            g[0] = griffin(o, KX + 6.5, SY + 10.0, KZ + 13.5, 160.0f, 0);
            g[0].setResting(true);
            hover(player(o), new Vec3(KX + 4.9, SY + 11.2, KZ + 10.2), new Vec3(KX + 6.5, SY + 11.0, KZ + 13.5));
        }));
        steps.add(Step.waitTicks(50));
        steps.add(Step.screenshot("greif_1_horst"));

        // 2: geduckt mit rohem Kaninchen – er nimmt an (Herzen); der Greif rechts neben dem Spieler
        steps.add(Step.server(o -> {
            clear(o);
            g[0] = griffin(o, KX + 0.5, SY, KZ + 4.6, -147.0f, 0);
            ServerPlayer p = player(o);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            CaravanShowcase.look(p, KX + 2.2, SY, KZ + 2.0, KX + 0.5, SY + 1.2, KZ + 4.6);
            p.getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            minecraft.options.keyShift.setDown(true);
            aim(minecraft, 11.0f, 18.0f);
        }));
        steps.add(Step.waitTicks(25));
        steps.add(Step.server(o -> BiomeBeastShowcase.event(g[0], (byte) 7)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] geduckt: Taste {} schleicht {} Haltung {}",
                minecraft.options.keyShift.isDown(), minecraft.player.isShiftKeyDown(), minecraft.player.getPose())));
        steps.add(Step.screenshot("greif_2_zaehmen"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.keyShift.setDown(false);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }));

        // 3: gezähmt, auf Befehl sitzend, daneben sein Junges
        steps.add(fov(55));
        steps.add(Step.server(o -> {
            clear(o);
            g[0] = griffin(o, KX - 4.5, SY + 1.0, KZ + 3.5, 125.0f, 0);
            own(g[0], player(o));
            g[0].setOrderedToSit(true);
            g[0].setInSittingPose(true);
            g[1] = griffin(o, KX - 2.4, SY, KZ + 2.0, 150.0f, 0);
            g[1].setAge(AgeableMob.BABY_START_AGE);
            own(g[1], player(o));
            hover(player(o), new Vec3(KX - 0.9, SY + 2.0, KZ - 0.9), new Vec3(KX - 3.6, SY + 1.3, KZ + 2.8));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("greif_3_gezaehmt"));

        // 4: gesattelt – nah der goldene (von hinten seitlich: Decke, Sitz, Taschen), dahinter der Rostgreif
        steps.add(Step.server(o -> {
            clear(o);
            g[0] = steed(o, KX + 0.5, SY, KZ + 4.4, 110.0f, 0, false);
            g[1] = steed(o, KX - 2.4, SY, KZ + 7.6, 150.0f, 1, false);
            hover(player(o), new Vec3(KX + 0.9, SY + 2.6, KZ + 0.6), new Vec3(KX - 0.3, SY + 1.0, KZ + 5.0));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("greif_4_sattel"));

        // 5: aufgesessen, am Boden (von hinten)
        steps.add(fov(50));
        steps.add(Step.server(o -> {
            clear(o);
            g[0] = steed(o, KX + 0.5, SY, KZ - 4.0, 0.0f, 0, false);
            mount(player(o), g[0]);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 8.0f, 16.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("greif_5_aufgesessen"));

        // 6: das Abheben – die Schwingen ganz oben, die Nase hoch (schräg von vorn, ein wenig von unten)
        steps.add(fov(55));
        steps.add(Step.server(o -> {
            clear(o);
            g[0] = steed(o, KX + 0.5, SY + 2.6, KZ - 2.0, 0.0f, 0, true);
            g[0].setXRot(-22.0f);
            mount(player(o), g[0]);
        }));
        steps.add(pose(g, 0, WINGS_UP));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, -22.0f, 12.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("greif_6_abheben"));

        // 7, 8, 12, 9: hoch über der Schlucht im Gleitflug – von hinten, von der Seite, von vorn und aus eigener Sicht
        steps.add(Step.server(o -> {
            clear(o);
            g[0] = steed(o, KX + 0.5, SY + 22.0, KZ - 6.0, 0.0f, 0, true);
            mount(player(o), g[0]);
        }));
        steps.add(pose(g, 0, GLIDE));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 0.0f, 24.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("greif_7_hoch"));
        steps.add(fov(42));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 92.0f, -3.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("greif_8_seite"));
        steps.add(Step.once(minecraft -> aim(minecraft, -18.0f, 9.0f)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("greif_12_vorn"));
        steps.add(fov(70));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 0.0f, 5.0f);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("greif_9_ich"));
        steps.add(Step.hud(false));

        // 10: der Sturzflug auf einen Banditen (Schwingen zurück, Nase hinab; von der Seite, der Bandit vorn unten)
        steps.add(fov(55));
        steps.add(Step.server(o -> {
            clear(o);
            bandit[0] = BiomeBeastShowcase.creature(o, ModEntities.BANDIT.get(), KX + 0.9, SY, KZ + 7.6, 160.0f, b -> { });
            g[0] = steed(o, KX + 0.5, SY + 3.6, KZ + 2.8, 0.0f, 0, true);
            g[0].setDiving(true);
            g[0].setXRot(50.0f);
            mount(player(o), g[0]);
        }));
        steps.add(pose(g, 0, GLIDE));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 66.0f, 8.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("greif_10_sturz"));

        // 11: der Zugriff – die Fänge vor, die Schwingen bremsen, der Bandit getroffen (genau von der Seite)
        steps.add(fov(64));
        steps.add(Step.server(o -> {
            clear(o);
            bandit[0] = BiomeBeastShowcase.creature(o, ModEntities.BANDIT.get(), KX + 2.4, SY, KZ + 4.6, 100.0f, b -> { });
            g[0] = steed(o, KX + 0.5, SY + 1.6, KZ + 4.0, 0.0f, 0, true);
            g[0].setXRot(-6.0f);
            mount(player(o), g[0]);
        }));
        steps.add(pose(g, 0, STRIKE));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 34.0f, -12.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.waitTicks(16));
        steps.add(Step.waitTicks(3));
        steps.add(Step.once(minecraft -> {
            Entity b = minecraft.level.getEntity(bandit[0].getId());
            KingdomsAtWar.LOGGER.info("[Showcase] Zugriff: Bandit {} Kamera {} Greif {}", b == null ? "?" : b.position(),
                    minecraft.gameRenderer.mainCamera().position(), minecraft.player.getVehicle() == null ? "?" : minecraft.player.getVehicle().position());
        }));
        steps.add(Step.screenshot("greif_11_zugriff"));
        steps.add(fov(70));

        // Probeflug mit einem echten Greif (mit eigenem Willen): Sprungtaste – er hebt ab und steigt; vorwärts; steil hinab
        steps.add(Step.server(o -> {
            clear(o);
            g[0] = steed(o, KX + 0.5, SY, KZ - 8.0, 0.0f, 0, false);
            g[0].setNoAi(false);
            mount(player(o), g[0]);
        }));
        steps.add(Step.once(minecraft -> GriffinRenderer.DEV_POSE.clear()));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 0.0f, 0.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            KingdomsAtWar.LOGGER.info("[Probeflug] am Boden: {}", where(minecraft));
            minecraft.options.keyJump.setDown(true);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> {
            KingdomsAtWar.LOGGER.info("[Probeflug] nach 30 Takten Sprungtaste: {}", where(minecraft));
            minecraft.options.keyJump.setDown(false);
            minecraft.options.keyUp.setDown(true);
            aim(minecraft, 0.0f, -5.0f);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Probeflug] nach 30 Takten vorwärts: {}", where(minecraft))));
        steps.add(Step.screenshot("greif_probe_flug"));
        steps.add(Step.once(minecraft -> aim(minecraft, 0.0f, 55.0f)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Probeflug] nach 8 Takten steil hinab: {}", where(minecraft))));
        steps.add(Step.screenshot("greif_probe_sturz"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.keyUp.setDown(false);
            aim(minecraft, 0.0f, 0.0f);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Probeflug] 40 Takte ohne Eingabe: {}", where(minecraft))));
        steps.add(Step.until(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            return !(minecraft.player.getVehicle() instanceof GriffinEntity griffin) || !griffin.isFlying();
        }, 600));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Probeflug] gelandet: {}", where(minecraft))));
        steps.add(Step.server(o -> clear(o)));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            KingdomsAtWar.LOGGER.info("[Showcase] Greif zähmen fertig");
        }));
        steps.add(Step.waitTicks(10));
    }
}
