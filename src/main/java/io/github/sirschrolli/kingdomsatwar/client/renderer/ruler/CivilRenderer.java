package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.festival.RevelClient;
import io.github.sirschrolli.kingdomsatwar.client.kitchen.ServePose;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet die Leute im Alltag (seit 2.0 räumlich, aus dem Kleiderschrank der Truppen und dem, was nur sie tragen): Bürger, Dorfbewohner, Händler, Pilger … Was jeder Beruf trägt und womit er
 * arbeitet, steht in {@code troop/civil.json}, die Bewegungen in {@code ruler/troop_alltag.moves}. Jeder steht auf seine eigene Weise herum, kratzt sich am Kopf, reckt sich, redet mit dem
 * Nachbarn und winkt, wenn ein Spieler kommt.
 */
public class CivilRenderer<T extends Mob & Townsfolk> extends WardrobeRenderer<T> {
    /** In seiner Hand ist nichts zu sehen, auch wenn er etwas hält. */
    static final String EMPTY = "-";
    private static final String CROOK = "wt_crook";
    private static final String TRUMPET = "wt_trumpet";
    private static final String DOLL = "wt_doll";
    /** Lange Stiele trägt man im Gehen aufrecht wie einen Stab. */
    private static final Set<String> LONG = Set.of("wt_hoe", "wt_fork", "wt_broom", "wt_rod", "wt_pick", CROOK);
    private static final List<String> IDLE = List.of("steht", "wartet_huefte", "wartet_ruecken", "wartet_arme", "wartet_guertel");
    /** In diesen Haltungen schaut er sich um (sonst auf seine Arbeit). */
    private static final Set<String> GLANCING = Set.of("steht", "wartet_huefte", "wartet_ruecken", "wartet_arme", "wartet_guertel", "sitzt_da", "sitzt_krug", "traegt", "steht_stab", "werkt_stab",
            "werkt_krug", "werkt_angel");
    private static final List<String> ALONE = List.of("schaut", "schaut", "kratzt", "streckt", "gaehnt", "stirn", "nickt");
    private static final List<String> COMPANY = List.of("redet_a", "redet_b", "redet_c", "redet_a", "redet_b", "nickt", "nickt", "lacht", "zeigt");
    /** Hält er etwas in der Rechten, bleibt sie ruhig. */
    private static final Set<String> ONE_HANDED = Set.of("schaut", "nickt", "redet_a");
    /** So nah (Blöcke) stehen zwei, die miteinander reden, und so nah muss ein Spieler kommen, damit man ihn grüßt. */
    private static final double CHAT = 3.2;
    private static final double GREET = 5.0;
    /** Dasselbe Bild wird manchmal zweimal ausgerechnet, das zweite Mal für einen Augenblick davor: So weit (Ticks) darf die Zeit zurückgehen, ohne dass eine Geste verloren geht. */
    private static final float BACK = 2.0f;
    /** So lange (Ticks) rennt er noch kopflos, nachdem ihm jemand wehgetan hat. */
    private static final float SCARED = 160.0f;
    /** So hoch über seinen Füßen sitzt er (Blöcke): in tools/entitygen/rulers/truppen_alltag.py die Haltung „sitzt_da“. */
    private static final float SEAT = 0.27f;

    private final Map<T, Habit> habits = new WeakHashMap<>();

    /** Solange man mit jemandem redet (sein Bild steht im Rahmen), schwebt kein Name über den Köpfen. */
    @Override
    protected boolean shouldShowName(T who, double distanceSquared) {
        return !(net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.army.TalkScreen) && super.shouldShowName(who, distanceSquared);
    }

    /** Wie einer gerade herumsteht und wann er das nächste Mal etwas tut (nur im Bild). */
    private static final class Habit {
        private final Random random;
        private final List<String> likes;
        private String idle;
        private float idleUntil;
        private @Nullable String gesture;
        private float from;
        private float next;
        private float hurt = -1000.0f;
        private float greeted = -2400.0f;
        /** Die letzte Geste, die der Server verlangt hat ({@link Townsfolk#act()}), und welche davon gerade läuft. */
        private int act = Integer.MIN_VALUE;
        private @Nullable String told;

        Habit(int seed, float time) {
            this.random = new Random(seed * 0x9E3779B97F4A7C15L);
            this.random.nextInt();
            List<String> all = new java.util.ArrayList<>(IDLE);
            java.util.Collections.shuffle(all, this.random);
            this.likes = List.copyOf(all.subList(0, 3));
            this.idle = this.likes.get(0);
            this.idleUntil = time + 200 + this.random.nextInt(300);
            this.next = time + 20 + this.random.nextInt(160);
        }
    }

    public CivilRenderer(EntityRendererProvider.Context context) {
        super(context, ModModelLayers.TROOP_CIVIL, TroopModel.Part.CIVIL);
        // die Vampire der Vampirdörfer: rot glühende Augen, auch in finsterer Nacht
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, TroopRenderState state, float yRot, float xRot) {
                if (!state.isInvisible && state instanceof CivilRenderState civil && civil.eyes != null) {
                    collector.order(1).submitModel(CivilRenderer.this.folk, state, poseStack, RenderTypes.eyes(civil.eyes), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
                }
            }
        });
    }

    @Override
    public TroopRenderState createRenderState() {
        return new CivilRenderState();
    }

    /** Wer er ist: Daraus folgen Gesicht, Haar, Kleidung und Gewohnheiten. */
    private static int seed(Mob mob) {
        return mob.getUUID().hashCode();
    }

    /** Ein Söldner im Dienst: mit blankem Schwert, und er ficht wie die Schwertkämpfer der Reiche. */
    private boolean armed(T mob) {
        return mob.trade().equals("mercenary") && mob.getMainHandItem().is(Items.IRON_SWORD);
    }

    @Override
    String motions(T mob) {
        return this.armed(mob) ? "sword" : "alltag";
    }

    @Override
    @Nullable String weapon(T mob) {
        if (this.armed(mob)) {
            return "wp_sword";
        }
        if (mob.trade().equals("crier")) {
            return TRUMPET;
        }
        if (mob.trade().equals("child")) {
            return mob.isFeminine() && (seed(mob) & 1) == 0 ? DOLL : EMPTY;                     // (manches Mädchen hat ihre Puppe gerettet)
        }
        ItemStack held = mob.getMainHandItem();
        if (!held.isEmpty() && !mob.isWorking()) {
            // am Feierabend: der Krug und das Brot aus dem Kleiderschrank
            if (held.is(ModItems.ALE.get())) {
                return "wt_mug";
            }
            if (held.is(Items.BREAD)) {
                return "wt_loaf";
            }
        }
        TroopData.Work work = TroopData.WORK.get(mob.trade());
        boolean own = work != null && !held.isEmpty() && ItemStack.isSameItem(held, mob.tradeItem());
        if (work != null && work.tool() != null && (own || held.isEmpty() && mob.isWorking())) {
            return work.tool().isEmpty() ? EMPTY : work.tool();
        }
        if (!held.isEmpty()) {
            return "";
        }
        return TroopData.STAFF.contains(mob.trade()) && !mob.isPassenger() && mob.posture() == null ? CROOK : EMPTY;
    }

    @Override
    TroopLook dress(T mob, TroopRenderState state, String kind, @Nullable String weapon) {
        int seed = seed(mob);
        boolean asleep = mob.hasPose(Pose.SLEEPING);
        String tool = weapon == null || weapon.isEmpty() || weapon.equals(EMPTY) ? null : weapon;
        TroopLook look = TroopLook.civil(mob.trade(), mob.isFeminine(), seed, tool, asleep, kind);
        List<String> colors = TroopData.COLORS.getOrDefault(mob.trade(), TroopData.COLORS.get("peasant"));
        String palette = mob.isVampire() ? (seed & 16) == 0 ? "nacht" : "blutnacht" : colors.get(Math.floorMod(seed >> 5, colors.size()));
        state.gear = TroopTextures.wardrobe(palette);
        state.badges = TroopTextures.homespun(palette);
        state.folk = mob.isVampire() ? TroopTextures.pale(TroopData.PEOPLE.get(look.people()).get(1)) : TroopTextures.folk(look.people());
        state.child = TroopData.YOUNG.contains(mob.trade());
        if (state instanceof CivilRenderState civil) {
            civil.eyes = mob.isVampire() && !asleep ? TroopTextures.embers() : null;
        }
        return look;
    }

    private static boolean serves(Mob mob) {
        return mob.getMainHandItem().is(Items.BREAD) || ServePose.of(mob.getMainHandItem()) != null;
    }

    @Override
    @Nullable String stance(T mob) {
        if (this.armed(mob)) {
            return null;
        }

        String told = mob.posture();
        if (told != null) {
            return told;
        }
        if (mob.hasSurrendered()) {
            return "ergeben";
        }
        if (mob.isRebel()) {
            return "droht";
        }
        if (mob.isPassenger()) {
            return serves(mob) ? "sitzt_krug" : "sitzt_da";
        }
        TroopData.Work work = mob.isWorking() ? TroopData.WORK.get(mob.trade()) : null;
        if (work != null && work.stance() != null) {
            return work.stance();
        }
        if (serves(mob)) {
            return "traegt";
        }
        if (CROOK.equals(this.weapon(mob))) {
            return "steht_stab";
        }
        // mit Pinsel oder Laterne in der Hand verschränkt man nicht die Arme
        if (!mob.getMainHandItem().isEmpty()) {
            return "steht";
        }
        // beim Dorffest: Er schaut dem Reigen zu und klatscht im Takt
        return !mob.isWorking() && RevelClient.claps(mob, 1.0f) >= 0.0f ? "klatscht" : this.habit(mob).idle;
    }

    @Override
    void adjust(T mob, TroopRenderState state, float partialTicks) {
        float claps = RevelClient.claps(mob, partialTicks);
        RulerMotion.Clip clip = claps < 0.0f ? null : RulerMotion.of("troop_alltag").clip("klatscht");
        state.input.stanceTime = clip == null || !"klatscht".equals(this.stance(mob)) ? Float.NaN : claps * clip.ticks;
    }

    @Override
    @Nullable String gait(T mob) {
        if (this.armed(mob)) {
            return null;
        }
        if (serves(mob)) {
            return "traegt_geht";
        }
        String tool = this.weapon(mob);
        return tool != null && LONG.contains(tool) && !mob.isRebel() ? "geht_stab" : null;
    }

    @Override
    boolean glances(T mob, @Nullable String stance) {
        return stance == null || GLANCING.contains(stance);
    }

    @Override
    float seat(T mob) {
        return mob.getVehicle() == null ? 0.0f : (float) mob.getVehicleAttachmentPoint(mob.getVehicle()).y - SEAT;
    }

    @Override
    @Nullable Stroke stroke(T mob, RulerMotion motion) {
        if (this.armed(mob)) {
            return super.stroke(mob, motion);
        }
        if (!mob.isWorking() && !mob.isRebel() && serves(mob)) {
            return new Stroke((mob.getMainHandItem().is(Items.BREAD) ? "isst" : "trinkt") + (mob.isPassenger() ? "_sitzend" : ""), 0.0f);
        }
        TroopData.Work work = mob.isRebel() ? null : TroopData.WORK.get(mob.trade());
        String clip = mob.isRebel() ? "hieb" : work != null && mob.isWorking() ? work.stroke() : "redet_b";
        RulerMotion.Clip move = motion.clip(clip);
        if (move == null || move.loop) {
            return null;                                                                       // fegen: Das tut er ohnehin die ganze Zeit
        }
        float[] hit = TroopTimes.of("alltag").get(clip).at("hit");
        // der Server sagt erst, dass er zuschlägt, wenn es schon so weit ist: Vom Ausholen ist nur noch das Ende zu sehen
        return new Stroke(clip, hit == null || hit.length == 0 ? 0.0f : Math.max(0.0f, hit[0] - 2.5f));
    }

    private Habit habit(T mob) {
        float time = mob.tickCount;
        Habit habit = this.habits.get(mob);
        if (habit == null) {
            habit = new Habit(seed(mob), time);
            this.habits.put(mob, habit);
        }
        if (time > habit.idleUntil || time < habit.idleUntil - 2000.0f) {
            habit.idle = habit.likes.get(habit.random.nextInt(habit.likes.size()));
            habit.idleUntil = time + 260 + habit.random.nextInt(520);
        }
        return habit;
    }

    /** Ob er im Stehen kleine Gesten macht (die Leibwache mit dem Schwert vor der Brust nicht). */
    boolean idles(T mob) {
        return true;
    }

    /** Kleine Gesten zwischendurch: wer allein ist, schaut sich um, kratzt sich, gähnt; wer Gesellschaft hat, redet; und wer einen Spieler kommen sieht, grüßt ihn. */
    @Override
    @Nullable String gesture(T mob, float partialTicks, float[] at) {
        float time = mob.tickCount + partialTicks;
        Habit habit = this.habit(mob);
        if (mob.hurtTime > 0) {
            habit.hurt = time;
        }
        if (mob.isUsingItem()) {
            at[0] = Math.min(0.99f, (mob.getTicksUsingItem() + partialTicks) / 32.0f);          // er trinkt seinen Trank
            return mob.isPassenger() ? "trinkt_sitzend" : "trinkt";
        }
        // eine Geste, die der Server verlangt (sich verbeugen, ins Horn blasen), geht allen anderen vor
        int act = mob.act();
        if (act != habit.act) {
            boolean first = habit.act == Integer.MIN_VALUE;
            habit.act = act;
            int number = act & (1 << Townsfolk.ACT_BITS) - 1;

            if (!first && number > 0 && number < Townsfolk.ACTS.size()) {
                habit.gesture = null;
                habit.told = Townsfolk.ACTS.get(number);
                habit.from = time;
            }
        }
        if (habit.told != null) {
            float ticks = TroopTimes.of("alltag").get(habit.told).ticks();
            if (time >= habit.from - BACK && time < habit.from + ticks) {
                at[0] = Math.max(0.0f, time - habit.from) / ticks;
                habit.next = Math.max(habit.next, time + 30.0f);
                return habit.told;
            }
            habit.told = null;
        }
        boolean free = this.idles(mob) && !this.armed(mob) && !mob.isWorking() && !mob.isRebel() && !mob.hasSurrendered() && mob.posture() == null && !mob.isPassenger() && !serves(mob)
                && !TroopData.STAFF.contains(mob.trade());
        double dx = mob.getX() - mob.xo;
        double dz = mob.getZ() - mob.zo;
        if (!free || dx * dx + dz * dz > 4.0e-4) {
            habit.gesture = null;
            habit.next = Math.max(habit.next, time + 12.0f);
            return null;
        }
        if (habit.gesture != null) {
            float ticks = TroopTimes.of("alltag").get(habit.gesture).ticks();
            if (time < habit.from + ticks && time >= habit.from - BACK) {
                at[0] = Math.max(0.0f, time - habit.from) / ticks;
                return habit.gesture;
            }
            habit.gesture = null;
        }
        if (time < habit.next && time > habit.next - 1200.0f) {
            return null;
        }
        Player player = mob.level().getNearestPlayer(mob, GREET);
        boolean company = !mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(CHAT, 1.0, CHAT), m -> m != mob && m instanceof Townsfolk && m.isAlive() && !m.isSleeping()).isEmpty();
        long day = Math.floorMod(mob.level().getOverworldClockTime(), 24000L);
        if (player != null && !player.isSpectator() && Math.abs(time - habit.greeted) > 1800.0f) {
            habit.greeted = time;
            habit.gesture = habit.random.nextInt(3) == 0 ? "nickt" : "winkt";
        } else if (company || player != null && habit.random.nextInt(3) == 0) {
            habit.gesture = COMPANY.get(habit.random.nextInt(COMPANY.size()));
        } else if (day < 1500L && habit.random.nextInt(3) > 0) {
            habit.gesture = habit.random.nextBoolean() ? "streckt" : "gaehnt";                 // gerade erst aufgestanden
        } else {
            habit.gesture = ALONE.get(habit.random.nextInt(ALONE.size()));
        }
        if (!mob.getMainHandItem().isEmpty() && !ONE_HANDED.contains(habit.gesture)) {
            habit.gesture = company ? "redet_a" : "schaut";
        }
        habit.from = time;
        habit.next = time + (company ? 70 + habit.random.nextInt(90) : 190 + habit.random.nextInt(360));
        return null;
    }

    @Override
    public void extractRenderState(T mob, TroopRenderState state, float partialTicks) {
        float since = mob.tickCount + partialTicks - this.habit(mob).hurt;
        state.input.run = !this.armed(mob) && since >= 0.0f && since < SCARED ? "flieht" : null;
        state.input.fade = 7.0f;
        super.extractRenderState(mob, state, partialTicks);
    }
}
