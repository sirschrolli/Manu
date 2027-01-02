package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.magpie.Contacts;
import io.github.sirschrolli.kingdomsatwar.magpie.Guild;
import io.github.sirschrolli.kingdomsatwar.magpie.Heists;
import io.github.sirschrolli.kingdomsatwar.magpie.MagpieEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.MagpieTestAccess;
import io.github.sirschrolli.kingdomsatwar.magpie.Nest;
import io.github.sirschrolli.kingdomsatwar.magpie.ThiefEntity;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

/** Vorführungen zur Diebesgilde (seit 2.0): der Diebeszug bei Nacht, das Nest im hohlen Baum, der Zweikampf mit der Elster, und was sie für einen tun. */
final class MagpieShowcase {
    private static final int OX = HonourShowcase.OX;
    private static final int OZ = HonourShowcase.OZ;

    private MagpieShowcase() {}

    private static MinecraftServer server() {
        return Minecraft.getInstance().getSingleplayerServer();
    }

    private static ServerPlayer me() {
        return server().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID());
    }

    private static void film(Deque<Step> steps, int[] y, String name, int ticks, DoubleFunction<Vec3[]> path) {
        HonourShowcase.film(steps, y, name, ticks, f -> { }, path);
    }

    private static Vec3 mix(double ax, double ay, double az, double bx, double by, double bz, double t) {
        return HonourShowcase.mix(new Vec3(ax, ay, az), new Vec3(bx, by, bz), t);
    }

    private static Vec3 rel(int[] y, Vec3 at) {
        return at.subtract(OX, y[0], OZ);
    }

    // =====================================================================================
    // Der Diebeszug
    // =====================================================================================

    private static List<ThiefEntity> crew() {
        return Heists.crew(CourtShowcase.LORD[0].getUUID());
    }

    /** Wo der Erste gerade ist (auf dem Bildschirm, damit die Kamera nicht ruckelt), vom Banner aus. */
    private static Vec3 first(int[] y, Vec3 last) {
        List<ThiefEntity> crew = crew();
        if (crew.isEmpty() || Minecraft.getInstance().level == null || Minecraft.getInstance().level.getEntity(crew.getFirst().getId()) == null) {
            return last;
        }
        return rel(y, Minecraft.getInstance().level.getEntity(crew.getFirst().getId()).getPosition(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)));
    }

    static void heist(Deque<Step> steps) {
        int[] y = new int[1];
        Vec3[] at = {Vec3.ZERO, Vec3.ZERO};
        CourtShowcase.town(steps, y, false);
        steps.add(Step.command("time set 13400"));                                             // (noch nicht stockfinster, sonst sieht man im Film nichts)
        steps.add(Step.command("kill @e[type=item]"));
        BlockPos[] chest = {null};
        steps.add(Step.server(level -> {
            MagpieTestAccess.reset(level.getServer());
            // (für die Kamera: Niemand läuft durchs Bild)
            level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity.class, new net.minecraft.world.phys.AABB(new BlockPos(OX, y[0], OZ)).inflate(70.0)).forEach(net.minecraft.world.entity.Entity::discard);
            chest[0] = new BlockPos(OX + 3, y[0], OZ - 3);
            level.setBlockAndUpdate(chest[0], Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(chest[0].offset(2, 0, 0), Blocks.LANTERN.defaultBlockState());
            level.setBlockAndUpdate(chest[0].offset(1, 0, 0), Blocks.BARREL.defaultBlockState());
            if (level.getBlockEntity(chest[0]) instanceof ChestBlockEntity box) {
                box.setItem(3, new ItemStack(Items.GOLD_INGOT, 20));
                box.setItem(4, new ItemStack(Items.DIAMOND, 12));
                box.setItem(12, new ItemStack(Items.EMERALD, 30));
            }
            CourtShowcase.LORD[0].snapTo(OX + 40.0, y[0], OZ + 40.0, 0.0f, 0.0f);
            Heists.blind = true;
            KingdomsAtWar.LOGGER.info("[Showcase] Diebe unterwegs: {}", Heists.send(level, CourtShowcase.LORD[0].getUUID(), Towns.of(level.getServer()).byOwner(CourtShowcase.LORD[0].getUUID()).name(), chest[0],
                    new Vec3(OX - 12.5, y[0], OZ + 19.5)));
        }));
        steps.add((minecraft, t) -> t > 80 || !crew().isEmpty());
        steps.add(Step.waitTicks(24));
        film(steps, y, "film_schleicht", 170, t -> {
            at[0] = first(y, at[0]);
            at[1] = at[1].equals(Vec3.ZERO) ? at[0] : at[1].lerp(at[0], 0.12);
            return new Vec3[] {at[1].add(4.6 - 1.2 * t, 1.25 + 0.5 * t, -1.4 - 1.6 * t), at[1].add(-0.4, 0.75, 1.0)};
        });
        steps.add(Step.screenshot("schleicht"));
        steps.add((minecraft, t) -> t > 1_200 || Heists.stage(CourtShowcase.LORD[0].getUUID()).equals("WORKS"));
        film(steps, y, "film_truhe", 128, t -> new Vec3[] {mix(6.9, 1.9, 0.4, 6.1, 1.4, -1.0, t), new Vec3(3.1, 0.75, -2.0)});
        steps.add(Step.screenshot("truhe"));
        film(steps, y, "film_sack", 130, t -> {
            at[0] = first(y, at[0]);
            at[1] = at[1].lerp(at[0], 0.14);
            return new Vec3[] {at[1].add(2.6 + t, 1.5, -3.4 + 1.2 * t), at[1].add(0.0, 0.9, 0.0)};
        });
        steps.add(Step.screenshot("sack"));
        steps.add(Step.server(level -> {
            Heists.stop();
            // und noch einmal: Diesmal werden sie überrascht
            if (level.getBlockEntity(chest[0]) instanceof ChestBlockEntity box) {
                box.clearContent();
                box.setItem(3, new ItemStack(Items.GOLD_INGOT, 20));
            }
            Heists.blind = true;
            Heists.send(level, CourtShowcase.LORD[0].getUUID(), "", chest[0], new Vec3(OX + 1.5, y[0], OZ + 5.5));
        }));
        steps.add((minecraft, t) -> t > 700 || Heists.stage(CourtShowcase.LORD[0].getUUID()).equals("WORKS"));
        steps.add(Step.waitTicks(30));
        ThiefEntity[] caught = {null};
        steps.add(Step.server(level -> {
            // er steht hinter dem, der nicht an der Truhe kniet, und tippt ihm gleich auf die Schulter
            ServerPlayer lord = CourtShowcase.LORD[0];
            List<ThiefEntity> crew = crew();
            caught[0] = crew.get(Math.min(1, crew.size() - 1));
            Vec3 back = Vec3.directionFromRotation(0.0f, caught[0].yBodyRot).scale(-1.35);
            float yaw = caught[0].yBodyRot;
            lord.snapTo(caught[0].getX() + back.x, y[0], caught[0].getZ() + back.z, yaw, 20.0f);
            lord.setYHeadRot(yaw);
            lord.setYBodyRot(yaw);
        }));
        steps.add(Step.waitTicks(4));
        HonourShowcase.film(steps, y, "film_erwischt", 190, f -> server().execute(() -> {
            if (f == 24) {
                CourtShowcase.LORD[0].swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            }
            if (f == 27 && caught[0] != null) {
                caught[0].interact(CourtShowcase.LORD[0], InteractionHand.MAIN_HAND, Vec3.ZERO);
            }
        }), t -> {
            Vec3 spot = caught[0] == null ? new Vec3(2.0, 0.0, -1.0) : rel(y, caught[0].position());
            return new Vec3[] {spot.add(mix(4.4, 1.9, 2.6, 3.0, 1.5, 3.1, t)), spot.add(mix(0.3, 1.1, -0.4, 0.0, 1.2, 0.3, t))};
        });
        steps.add(Step.screenshot("erwischt"));
        steps.add(Step.server(level -> {
            MagpieTestAccess.reset(level.getServer());
            ShowcaseGuest.leave(level, CourtShowcase.LORD[0]);
        }));
    }

    // =====================================================================================
    // Das Nest
    // =====================================================================================

    private static BlockPos root(int[] y) {
        return new BlockPos(OX, y[0] - 1, OZ);
    }

    /** Der Baum steht auf einer Wiese; (0, 0, 0) ist für die Kamera der Boden vor ihm. */
    private static void tree(Deque<Step> steps, int[] y, int time) {
        HonourShowcase.land(steps, y, time, false);
        steps.add(HonourShowcase.look(y, 20.0, 12.0, 40.0, 0.0, 14.0, 0.0));
        steps.add(Step.server(level -> {
            MagpieTestAccess.reset(level.getServer());
            long started = System.nanoTime();
            Nest.build(level, me().getUUID(), root(y));
            KingdomsAtWar.LOGGER.info("[Showcase] Nest gebaut in {} ms, Boden {} (tiefster {})", (System.nanoTime() - started) / 1_000_000L, y[0], level.getMinY());
            Nest.blind = true;
            Nest.open(level, root(y));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1200));
    }

    private static final double F = -12.0;

    static void nest(Deque<Step> steps) {
        int[] y = new int[1];
        ServerPlayer[] near = {null};
        tree(steps, y, 12_700);
        // (jemand muss in der Nähe sein, sonst schläft das Nest: Er steckt tief im Boden hinter dem Baum)
        steps.add(Step.server(level -> {
            near[0] = ShowcaseGuest.join(level, "Beobachter", new Vec3(OX + 0.5, y[0] - 40.0, OZ - 44.5), 0.0f, ItemStack.EMPTY, GameType.CREATIVE);
            Nest.open(level, root(y));
        }));
        steps.add(Step.waitTicks(40));
        film(steps, y, "film_baum", 190, t -> {
            double a = 0.35 + 0.9 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * (46.0 - 16.0 * t), 4.0 + 9.0 * t, Math.cos(a) * (46.0 - 16.0 * t)), new Vec3(0.0, 17.0, 1.0)};
        });
        steps.add(Step.screenshot("baum"));
        film(steps, y, "film_horst", 110, t -> new Vec3[] {mix(-7.0, 23.0, 25.0, 6.5, 26.0, 20.0, t), new Vec3(1.0, 23.6, 5.0)});
        steps.add(Step.screenshot("horst"));
        // ein Vogel aus der Nähe: einer, der auf dem Nest sitzt oder am nächsten dabei ist
        Vec3[] bird = {new Vec3(1.0, 30.0, 5.0)};
        steps.add(Step.once(minecraft -> {
            for (io.github.sirschrolli.kingdomsatwar.magpie.FlockEntity flock : minecraft.level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.magpie.FlockEntity.class,
                    new net.minecraft.world.phys.AABB(root(y)).inflate(6.0))) {
                flock.birds().stream().filter(b -> b.sits).map(b -> rel(y, b.at)).min(java.util.Comparator.comparingDouble(at -> at.distanceToSqr(1.0, 29.0, 9.0))).ifPresent(at -> bird[0] = at);
            }
        }));
        film(steps, y, "film_vogel", 110, t -> new Vec3[] {bird[0].add(mix(-1.3, 0.55, 1.5, 1.3, 0.6, 1.5, t)), bird[0].add(0.0, 0.25, 0.0)});
        film(steps, y, "film_tand", 90, t -> new Vec3[] {mix(6.0, 6.4, 15.0, 9.5, 7.6, 13.0, t), mix(3.0, 12.0, 6.0, 5.0, 12.6, 5.0, t)});
        film(steps, y, "film_tor", 90, t -> new Vec3[] {mix(2.0, 1.8, 15.0, 0.2, 1.5, 7.2, t), mix(0.0, 3.0, 0.0, 0.0, 0.4, 0.0, t)});
        steps.add(Step.screenshot("tor"));
        film(steps, y, "film_halle", 200, t -> new Vec3[] {mix(0.2, F + 2.0, -5.0, 0.6, F + 2.3, -14.6, t), mix(0.0, F + 2.2, -16.0, 0.0, F + 2.4, -24.0, t)});
        steps.add(Step.screenshot("halle"));
        film(steps, y, "film_wuerfel", 110, t -> new Vec3[] {mix(-3.8, F + 2.0, -12.6, -3.6, F + 1.9, -16.2, t), new Vec3(-6.5, F + 0.95, -14.6)});
        steps.add(Step.screenshot("wuerfel"));
        film(steps, y, "film_messer", 130, t -> new Vec3[] {mix(0.4, F + 2.0, -15.4, -0.6, F + 1.9, -16.0, t), new Vec3(-3.4, F + 1.2, -12.2)});
        steps.add(Step.screenshot("messer"));
        film(steps, y, "film_hehler", 100, t -> new Vec3[] {mix(4.0, F + 1.9, -14.6, 4.2, F + 1.8, -18.6, t), new Vec3(7.9, F + 1.1, -17.0)});
        steps.add(Step.screenshot("hehler"));
        film(steps, y, "film_schatz", 110, t -> new Vec3[] {mix(8.2, F + 2.0, -13.3, 11.6, F + 2.2, -13.2, t), mix(13.0, F + 1.1, -14.4, 17.0, F + 0.8, -13.6, t)});
        steps.add(Step.screenshot("schatz"));
        film(steps, y, "film_schlaeft", 90, t -> new Vec3[] {mix(-11.6, F + 2.2, -13.8, -12.6, F + 2.3, -14.2, t), new Vec3(-15.6, F + 0.9, -11.9)});
        steps.add(Step.screenshot("schlaeft"));
        film(steps, y, "film_thron", 150, t -> new Vec3[] {mix(1.9, F + 2.9, -20.2, -0.9, F + 2.6, -21.3, t), new Vec3(0.0, F + 2.15, -24.2)});
        steps.add(Step.screenshot("thron"));
        steps.add(Step.server(level -> {
            MagpieTestAccess.reset(level.getServer());
            ShowcaseGuest.leave(level, near[0]);
        }));
    }

    // =====================================================================================
    // Der Zweikampf
    // =====================================================================================

    private static MagpieEntity magpie(int[] y) {
        return Nest.magpie(root(y));
    }

    private static Vec3 seen(int[] y, net.minecraft.world.entity.Entity who, Vec3 last) {
        Minecraft minecraft = Minecraft.getInstance();
        if (who == null || minecraft.level == null || minecraft.level.getEntity(who.getId()) == null) {
            return last;
        }
        return rel(y, minecraft.level.getEntity(who.getId()).getPosition(minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true)));
    }

    /** Am Rand des Kampfs: immer seitlich von den beiden, ruhig nachgeführt. */
    private static DoubleFunction<Vec3[]> ringside(int[] y, ServerPlayer[] guest, double far, double high, int start) {
        Vec3[] at = {null, null, new Vec3(0.5, F + 1.0, -12.5), new Vec3(0.0, F + 1.0, -16.0)};
        return t -> {
            at[2] = seen(y, guest[0], at[2]);
            MagpieEntity magpie = magpie(y);
            if (magpie != null && !magpie.duel().hidden()) {
                at[3] = seen(y, magpie, at[3]);
            }
            Vec3 middle = at[2].add(at[3]).scale(0.5);
            Vec3 d = at[3].subtract(at[2]).multiply(1.0, 0.0, 1.0);
            Vec3 side = d.lengthSqr() < 0.3 ? new Vec3(start, 0.0, 0.0) : new Vec3(-d.z, 0.0, d.x).normalize();
            Vec3 had = at[0] == null ? new Vec3(start, 0.0, 0.4) : at[0].subtract(middle);
            if (side.dot(had) < 0.0) {
                side = side.scale(-1.0);
            }
            Vec3 want = middle.add(side.scale(far + d.length() * 0.3)).add(0.0, high, 0.0);
            at[0] = at[0] == null ? want : at[0].lerp(want, 0.03);
            at[1] = at[1] == null ? middle.add(0.0, 1.05, 0.0) : at[1].lerp(middle.add(0.0, 1.05, 0.0), 0.07);
            return new Vec3[] {at[0], at[1]};
        };
    }

    private static void say(Deque<Step> steps, String shot) {
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(70));                                                         // (bis der Satz ganz dasteht)
        steps.add(Step.screenshot(shot));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));
    }

    static void duel(Deque<Step> steps) {
        int[] y = new int[1];
        ServerPlayer[] guest = {null};
        tree(steps, y, 14_000);
        steps.add(HonourShowcase.look(y, 4.0, F + 2.4, -10.0, 0.0, F + 1.4, -15.0));
        steps.add(Step.server(level -> {
            guest[0] = ShowcaseGuest.join(level, "SirSchrolli", new Vec3(OX + 0.5, y[0] + F + 1.0, OZ - 12.5), 180.0f, new ItemStack(Items.DIAMOND_SWORD), GameType.SURVIVAL, who -> {
                who.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                who.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                who.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            });
            guest[0].addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 99_999, 3, false, false));
            Nest.challenge(root(y), guest[0]);
        }));
        java.util.function.IntConsumer fights = f -> server().execute(() -> {
            ServerPlayer who = guest[0];
            MagpieEntity magpie = magpie(y);
            if (who == null || magpie == null) {
                return;
            }
            who.setHealth(who.getMaxHealth());
            magpie.setHealth(Math.max(magpie.getHealth(), 420.0f));
            Vec3 d = magpie.position().subtract(who.position());
            float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
            if (!magpie.duel().hidden()) {
                who.setYRot(yaw);
                who.setYHeadRot(yaw);
                who.setYBodyRot(yaw);
            }
            if (f % 34 == 17 && d.length() < 3.4 && !magpie.duel().hidden()) {
                who.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                magpie.hurtServer(who.level(), who.damageSources().playerAttack(who), 9.0f);
            }
        });
        HonourShowcase.film(steps, y, "film_duell", 260, fights, ringside(y, guest, 3.9, 1.5, 1));
        steps.add(Step.screenshot("duell"));
        steps.add(Step.server(level -> magpie(y).duel().start(level, guest[0], "schwarm")));
        HonourShowcase.film(steps, y, "film_schwarm", 96, fights, t -> new Vec3[] {mix(5.2, F + 2.3, -12.0, 4.4, F + 2.5, -10.6, t), new Vec3(0.2, F + 1.6, -13.8)});
        steps.add(Step.screenshot("schwarm"));
        HonourShowcase.film(steps, y, "film_duell2", 200, fights, ringside(y, guest, 3.4, 1.2, -1));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("leiste"));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> magpie(y).hurtServer(level, guest[0].damageSources().playerAttack(guest[0]), 9_000.0f)));
        film(steps, y, "film_kniet", 90, ringside(y, guest, 2.5, 1.0, 1));
        steps.add(Step.screenshot("kniet"));
        steps.add(Step.server(level -> {
            MagpieTestAccess.reset(level.getServer());
            ShowcaseGuest.leave(level, guest[0]);
        }));
    }

    // =====================================================================================
    // Reden, Feder, Aufträge
    // =====================================================================================

    static void pact(Deque<Step> steps) {
        int[] y = new int[1];
        tree(steps, y, 13_300);
        steps.add(Step.command("gamemode creative"));
        steps.add(HonourShowcase.look(y, 0.6, F + 3.6, -21.4, 0.0, F + 2.3, -24.2));
        steps.add(Step.server(level -> {
            me().snapTo(OX + 0.6, y[0] + F + 2.0, OZ - 21.4, 180.0f, 0.0f);
            MagpieTestAccess.state(level.getServer(), me().getUUID(), Guild.THIEVES, root(y));
            Coins.give(me(), 500);
            MagpieTestAccess.talk(me(), magpie(y));
        }));
        say(steps, "fenster_ungesehen");
        steps.add(Step.server(level -> {
            MagpieTestAccess.state(level.getServer(), me().getUUID(), Guild.PACT, root(y));
            MagpieTestAccess.talk(me(), magpie(y));
        }));
        say(steps, "fenster_auftrag");
        steps.add(Step.server(level -> {
            MagpieTestAccess.talk(me(), magpie(y));
            magpie(y).answered(me(), 1);
        }));
        say(steps, "fenster_reiche");
        steps.add(Step.server(level -> {
            var sites = RealmMap.around(level.getServer().overworld(), me().blockPosition(), 3);
            String realm = sites.isEmpty() ? io.github.sirschrolli.kingdomsatwar.war.Realm.DORNFELS.id() : sites.getFirst().realm().id();
            MagpieTestAccess.job(level.getServer(), me().getUUID(), "scout", realm, PlayerRealms.day(level.getServer()), true, 0);
            MagpieTestAccess.talk(me(), magpie(y));
        }));
        say(steps, "fenster_bericht");
        steps.add(HonourShowcase.look(y, 5.6, F + 2.6, -17.0, 8.5, F + 1.9, -17.0));
        steps.add(Step.server(level -> {
            me().snapTo(OX + 5.6, y[0] + F + 1.0, OZ - 17.0, -90.0f, 0.0f);
            Nest.crew(root(y)).stream().filter(thief -> thief.distanceToSqr(OX + 9.0, y[0] + F + 1.0, OZ - 16.5) < 4.0).findFirst().ifPresent(dealer -> MagpieTestAccess.talk(me(), dealer));
        }));
        say(steps, "fenster_hehler");
        // draußen: die Feder fliegt voraus, und auf einen Pfiff kommt einer
        steps.add(HonourShowcase.look(y, 24.0, 1.62, 24.0, 0.0, 6.0, 0.0));
        steps.add(Step.server(level -> {
            me().snapTo(OX + 24.0, y[0], OZ + 24.0, 135.0f, 0.0f);
            me().getInventory().clearContent();
            me().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagpieGuild.FEATHER.get()));
            MagpieTestAccess.state(level.getServer(), me().getUUID(), Guild.THIEVES, root(y));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.server(level -> me().getMainHandItem().use(level, me(), InteractionHand.MAIN_HAND)));
        film(steps, y, "film_feder", 84, t -> new Vec3[] {new Vec3(24.0, 1.62, 24.0), mix(18.0, 2.4, 18.0, 10.0, 4.4, 11.0, Math.min(1.0, t * 1.4))});
        steps.add(Step.server(level -> {
            MagpieTestAccess.state(level.getServer(), me().getUUID(), Guild.PACT, root(y));
            me().getCooldowns().removeCooldown(me().getCooldowns().getCooldownGroup(me().getMainHandItem()));
            me().getMainHandItem().use(level, me(), InteractionHand.MAIN_HAND);
        }));
        steps.add(Step.waitTicks(2));
        film(steps, y, "film_kontakt", 120, t -> {
            ThiefEntity who = Contacts.contact(me().getUUID());
            Vec3 at = who == null ? new Vec3(24.0, 1.0, 28.0) : rel(y, who.position());
            return new Vec3[] {new Vec3(24.0, 1.62, 24.0), at.add(0.0, 1.0, 0.0)};
        });
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.screenshot("kontakt"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.server(level -> MagpieTestAccess.reset(level.getServer())));
    }
}
