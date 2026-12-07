package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Manuel der Dungeon Master (seit 3.2.8). Er steht gemächlich da, der Mantel und der Umhang wiegen sich, die Spitze des Huts wippt, und
 * über seiner rechten Schulter dreht sich der leuchtende Zwanzigseiter. Das Regelwerk hält er in der linken Hand.
 * <ul>
 *     <li>am Tor: die rechte Hand einladend geöffnet – ab und zu winkt er heran;</li>
 *     <li>wartend am Ende: er streicht sich den Spitzbart;</li>
 *     <li>Lachen: Kopf in den Nacken, die Hand am Bauch, die Schultern beben;</li>
 *     <li>Schlag: das Regelwerk über den Kopf, dann nieder;</li>
 *     <li>W20-Wurf: weit ausholen, der Würfel fliegt zur Hand – und los;</li>
 *     <li>Fallen: im Buch lesen, mit der Rechten über den Boden zeigen, dann ein Fingerschnippen;</li>
 *     <li>Zufallsbegegnung: beide Arme empor, dann nach vorn geworfen;</li>
 *     <li>Fluch: das Buch vor dem Gesicht, die Rechte zieht Kreise und zeigt dann auf die Spieler;</li>
 *     <li>Regelbuch-Schlag: das Buch hoch über den Kopf, dann mit Wucht zu Boden;</li>
 *     <li>Spielzug: in den Umhang geduckt, dann ein Rückhandhieb;</li>
 *     <li>Spielleiterschirm: der Schirm klappt vor ihm auf, er liest dahinter und wirft ab und zu einen Würfel;</li>
 *     <li>Natürliche Zwanzig: den Würfel hoch über dem Kopf, dann beide Arme empor;</li>
 *     <li>Tod: er sinkt in die Knie, das Buch fällt, der Würfel rollt zu Boden.</li>
 * </ul>
 */
public class DungeonMasterModel extends EntityModel<DungeonMasterRenderState> {
    private static final float D = Anim.DEG;
    private static final DungeonMasterEntity.Attack[] ATTACKS = DungeonMasterEntity.Attack.values();
    private static final DungeonMasterEntity.Mode[] MODES = DungeonMasterEntity.Mode.values();

    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart hatMid;
    private final ModelPart hatTip;
    private final ModelPart armR;
    private final ModelPart foreR;
    private final ModelPart armL;
    private final ModelPart foreL;
    private final ModelPart book;
    private final ModelPart cape;
    private final ModelPart robe;
    private final ModelPart legR;
    private final ModelPart legL;
    private final ModelPart die;
    private final ModelPart dieTwist;
    private final ModelPart screen;
    private final ModelPart screenL;
    private final ModelPart screenR;
    /** Haltung der Arme in Grad: Schulter x, y, z, Ellbogen x, y, z (zu den Grundwinkeln hinzu). */
    private final float[] r = new float[6];
    private final float[] l = new float[6];

    public DungeonMasterModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        ModelPart hat = this.head.getChild("hat");
        this.hatMid = hat.getChild("hat_mid");
        this.hatTip = this.hatMid.getChild("hat_tip");
        this.armR = this.chest.getChild("right_arm");
        this.foreR = this.armR.getChild("right_forearm");
        this.armL = this.chest.getChild("left_arm");
        this.foreL = this.armL.getChild("left_forearm");
        this.book = this.foreL.getChild("book");
        this.cape = this.chest.getChild("cape");
        this.robe = this.body.getChild("robe");
        this.legR = this.body.getChild("right_leg");
        this.legL = this.body.getChild("left_leg");
        this.die = root.getChild("die");
        this.dieTwist = this.die.getChild("die_twist");
        this.screen = root.getChild("screen");
        this.screenL = this.screen.getChild("screen_left");
        this.screenR = this.screen.getChild("screen_right");
    }

    private static void set(float[] arm, float ax, float ay, float az, float fx, float fy, float fz) {
        arm[0] = ax;
        arm[1] = ay;
        arm[2] = az;
        arm[3] = fx;
        arm[4] = fy;
        arm[5] = fz;
    }

    /** Blendet die Armhaltung mit dem Gewicht {@code w} zur Zielhaltung über. */
    private static void toward(float[] arm, float w, float ax, float ay, float az, float fx, float fy, float fz) {
        if (w <= 0.0f) {
            return;
        }
        arm[0] += (ax - arm[0]) * w;
        arm[1] += (ay - arm[1]) * w;
        arm[2] += (az - arm[2]) * w;
        arm[3] += (fx - arm[3]) * w;
        arm[4] += (fy - arm[4]) * w;
        arm[5] += (fz - arm[5]) * w;
    }

    private static void add(ModelPart part, float x, float y, float z) {
        part.xRot += x * D;
        part.yRot += y * D;
        part.zRot += z * D;
    }

    @Override
    public void setupAnim(DungeonMasterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float a = state.attackTime;
        DungeonMasterEntity.Attack attack = state.attack >= 0 && state.attack < ATTACKS.length ? ATTACKS[state.attack] : DungeonMasterEntity.Attack.NONE;
        DungeonMasterEntity.Mode mode = state.mode >= 0 && state.mode < MODES.length ? MODES[state.mode] : DungeonMasterEntity.Mode.GATE;
        float death = Mth.clamp(state.deathTime / DungeonMasterEntity.DEATH_TICKS * 1.5f, 0.0f, 1.0f);
        float walk = Mth.clamp(state.walkAnimationSpeed, 0.0f, 1.0f);
        float stride = state.walkAnimationPos * 0.6662f;

        // ---------------------------------------------------------- Grundhaltung: das Regelwerk links, die Rechte je nach Lage
        set(this.l, -24.0f + Mth.sin(t * 0.05f + 1.0f) * 2.0f, 0.0f, 6.0f, -36.0f, 0.0f, 0.0f);
        switch (mode) {
            case GATE -> {
                set(this.r, -26.0f + Mth.sin(t * 0.05f) * 3.0f, 0.0f, 16.0f, -40.0f, 0.0f, 0.0f);
                // ab und zu winkt er heran
                float beckon = Anim.bump(t % 180.0f - 110.0f, 6.0f, 34.0f, 44.0f);
                toward(this.r, beckon, -72.0f, -18.0f, 22.0f, -88.0f + Mth.sin(t * 0.7f) * 16.0f, 0.0f, 0.0f);
            }
            case WAITING -> set(this.r, -64.0f, 0.0f, -30.0f, -94.0f + Mth.sin(t * 0.22f) * 6.0f, 0.0f, 0.0f);
            default -> set(this.r, -32.0f + Mth.sin(t * 0.08f) * 4.0f, 0.0f, 22.0f, -30.0f, 0.0f, 0.0f);
        }
        float bow = 0.0f;
        float lean = 0.0f;
        float lookUp = 0.0f;
        float crouch = 0.0f;
        float shake = 0.0f;
        float flare = 0.0f;
        float screenOpen = 0.0f;
        float dieToHand = 0.0f;
        float dieUp = 0.0f;
        boolean dieThrown = false;

        // ---------------------------------------------------------- Gesten je Kunst
        switch (attack) {
            case LAUGH -> {
                float k = Anim.bump(a, 4.0f, 24.0f, 30.0f);
                toward(this.r, k, -30.0f, 0.0f, -36.0f, -70.0f, 0.0f, 0.0f);
                lookUp = 0.9f * k;
                lean = 0.6f * k;
                shake = k;
            }
            case MELEE -> {
                float wind = Anim.bump(a, 5.0f, 6.0f, 9.0f);
                float hit = Anim.bump(a - 6.0f, 2.0f, 5.0f, 10.0f);
                toward(this.l, wind, -155.0f, 0.0f, -18.0f, -20.0f, 0.0f, 0.0f);
                toward(this.l, hit, -42.0f, 0.0f, 14.0f, -8.0f, 0.0f, 0.0f);
                lean = 0.3f * wind;
                bow = 0.45f * hit;
            }
            case DIE -> {
                float wind = Anim.bump(a, 12.0f, 15.0f, 17.0f);
                float thr = Anim.bump(a - 15.0f, 2.0f, 5.0f, 12.0f);
                toward(this.r, wind, -165.0f, 0.0f, 18.0f, -45.0f, 0.0f, 0.0f);
                toward(this.r, thr, -55.0f, 0.0f, 8.0f, -5.0f, 0.0f, 0.0f);
                lean = 0.35f * wind;
                bow = 0.35f * thr;
                dieToHand = wind;
                dieThrown = a >= 16.0f;
            }
            case TRAPS -> {
                float read = Anim.bump(a, 6.0f, 36.0f, 44.0f);
                toward(this.l, read, -62.0f, 0.0f, 12.0f, -40.0f, 0.0f, 0.0f);
                float point = Anim.bump(a - 4.0f, 6.0f, 32.0f, 40.0f);
                toward(this.r, point, -40.0f + Mth.sin(a * 0.2f) * 6.0f, Mth.sin(a * 0.15f) * 30.0f, 25.0f, -10.0f, 0.0f, 0.0f);
                float snap = Anim.bump(a - 36.0f, 2.0f, 4.0f, 10.0f);
                toward(this.r, snap, -130.0f, 0.0f, 30.0f, -30.0f, 0.0f, 0.0f);
                bow = 0.2f * read;
            }
            case ENCOUNTER -> {
                float rise = Anim.bump(a, 14.0f, 28.0f, 31.0f);
                toward(this.r, rise, -25.0f, 0.0f, 125.0f, -15.0f, 0.0f, 0.0f);
                toward(this.l, rise, -25.0f, 0.0f, -125.0f, -15.0f, 0.0f, 0.0f);
                float fling = Anim.bump(a - 28.0f, 3.0f, 6.0f, 10.0f);
                toward(this.r, fling, -85.0f, 0.0f, 35.0f, -5.0f, 0.0f, 0.0f);
                toward(this.l, fling, -85.0f, 0.0f, -35.0f, -5.0f, 0.0f, 0.0f);
                lookUp = 0.6f * rise;
                bow = 0.3f * fling;
                flare = 0.5f * rise;
            }
            case CURSE -> {
                float read = Anim.bump(a, 6.0f, 24.0f, 34.0f);
                toward(this.l, read, -105.0f, 0.0f, 18.0f, -25.0f, 0.0f, 0.0f);
                float circle = Anim.bump(a, 6.0f, 22.0f, 26.0f);
                toward(this.r, circle, -70.0f + Mth.sin(a * 0.5f) * 15.0f, 0.0f, 30.0f + Mth.cos(a * 0.5f) * 15.0f, -30.0f, 0.0f, 0.0f);
                float point = Anim.bump(a - 24.0f, 2.0f, 8.0f, 14.0f);
                toward(this.r, point, -92.0f, 0.0f, 6.0f, 0.0f, 0.0f, 0.0f);
                bow = 0.15f * point;
            }
            case SLAM -> {
                float up = Anim.bump(a, 12.0f, 13.0f, 16.5f);
                float down = Anim.bump(a - 14.0f, 2.5f, 12.0f, 22.0f);
                toward(this.r, up, -170.0f, 0.0f, -12.0f, -20.0f, 0.0f, 0.0f);
                toward(this.l, up, -170.0f, 0.0f, 12.0f, -20.0f, 0.0f, 0.0f);
                toward(this.r, down, -45.0f, 0.0f, -6.0f, -5.0f, 0.0f, 0.0f);
                toward(this.l, down, -45.0f, 0.0f, 6.0f, -5.0f, 0.0f, 0.0f);
                lean = 0.6f * up;
                bow = down;
                crouch = 0.6f * down;
            }
            case MOVE -> {
                float duck = Anim.bump(a, 3.0f, 5.0f, 8.0f);
                crouch = duck;
                flare = duck;
                bow = 0.4f * duck;
                float wind = Anim.bump(a - 6.0f, 3.0f, 4.0f, 7.0f);
                float sweep = Anim.bump(a - 9.0f, 3.0f, 6.0f, 11.0f);
                toward(this.r, wind, -60.0f, 0.0f, 85.0f, -20.0f, 0.0f, 0.0f);
                toward(this.r, sweep, -75.0f, 0.0f, -35.0f, -15.0f, 0.0f, 0.0f);
            }
            case SCREEN -> {
                screenOpen = Mth.clamp(Math.min(a / 8.0f, (120.0f - a) / 8.0f), 0.0f, 1.0f);
                float on = Anim.bump(a, 8.0f, 112.0f, 120.0f);
                bow = 0.25f * on;
                toward(this.l, on, -70.0f, 0.0f, 12.0f, -35.0f, 0.0f, 0.0f);
                // ab und zu fliegt ein Würfel über den Schirm (alle 32 Ticks)
                float flick = a > 12.0f ? Anim.bump((a + 6.0f) % 32.0f, 4.0f, 6.0f, 10.0f) : 0.0f;
                toward(this.r, flick * on, -115.0f, 0.0f, 15.0f, -30.0f, 0.0f, 0.0f);
            }
            case NAT20 -> {
                float raise = Anim.bump(a, 8.0f, 26.0f, 30.0f);
                toward(this.r, raise, -10.0f, 0.0f, 165.0f, -5.0f, 0.0f, 0.0f);
                float joy = Anim.bump(a - 18.0f, 3.0f, 8.0f, 12.0f);
                toward(this.l, joy, -20.0f, 0.0f, -130.0f, -15.0f, 0.0f, 0.0f);
                lookUp = 0.7f * raise;
                dieUp = raise;
            }
            default -> {
            }
        }

        // ---------------------------------------------------------- im Tod: in die Knie, die Arme hängen
        if (death > 0.0f) {
            toward(this.r, death, 12.0f, 0.0f, 14.0f, -8.0f, 0.0f, 0.0f);
            toward(this.l, death, 12.0f, 0.0f, -14.0f, -8.0f, 0.0f, 0.0f);
            bow = Math.max(bow, 0.9f * death);
            crouch = Math.max(crouch, death);
            lookUp *= 1.0f - death;
        }

        // ---------------------------------------------------------- Arme anwenden
        add(this.armR, this.r[0], this.r[1], this.r[2]);
        add(this.foreR, this.r[3], this.r[4], this.r[5]);
        add(this.armL, this.l[0], this.l[1], this.l[2]);
        add(this.foreL, this.l[3], this.l[4], this.l[5]);
        // im Gehen schwingen die Arme ein wenig mit
        this.armR.xRot += Mth.cos(stride + Mth.PI) * 0.35f * walk;
        this.armL.xRot += Mth.cos(stride) * 0.2f * walk;
        this.book.visible = death < 0.6f;

        // ---------------------------------------------------------- Leib: atmen, verbeugen, zurücklehnen, beben, sinken
        this.body.y += Mth.sin(t * 0.06f) * 0.3f * (1.0f - death) + crouch * 5.0f + Math.abs(Mth.sin(stride)) * -0.6f * walk;
        add(this.chest, 30.0f * bow - 14.0f * lean + shake * Mth.sin(t * 1.7f) * 2.5f, 0.0f, shake * Mth.sin(t * 1.1f) * 2.0f);
        this.head.yRot += Mth.clamp(state.yRot, -60.0f, 60.0f) * D * (1.0f - death);
        this.head.xRot += Mth.clamp(state.xRot, -35.0f, 35.0f) * D * 0.7f * (1.0f - death);
        add(this.head, 24.0f * death - 26.0f * lookUp, 0.0f, Mth.sin(t * 0.04f) * 2.0f * (1.0f - death));
        // die Spitze des Huts wippt (und knickt beim Lachen nach hinten)
        add(this.hatMid, -6.0f * lookUp, 0.0f, Mth.sin(t * 0.05f - 0.6f) * 2.0f);
        add(this.hatTip, -14.0f * lookUp + Mth.sin(t * 0.09f) * 2.0f + 8.0f * walk * Mth.sin(stride * 2.0f), 0.0f, Mth.sin(t * 0.05f) * 5.0f);

        // ---------------------------------------------------------- Mantel, Umhang, Beine
        this.robe.xRot += Mth.cos(stride) * 0.06f * walk;
        this.robe.zRot += Mth.sin(t * 0.07f) * 1.2f * D;
        add(this.cape, Mth.sin(t * 0.07f) * 2.0f + Math.min(state.speed * 70.0f, 25.0f) + 32.0f * flare + 8.0f * crouch, 0.0f,
                Mth.sin(t * 0.05f) * 1.5f);
        this.legR.xRot += Mth.cos(stride) * 0.9f * walk;
        this.legL.xRot += Mth.cos(stride + Mth.PI) * 0.9f * walk;

        // ---------------------------------------------------------- der Zwanzigseiter: schwebt, dreht sich, fliegt zur Hand
        this.die.visible = !dieThrown;
        float calm = 1.0f - death;
        this.die.y += Mth.sin(t * 0.1f) * 1.2f * calm + death * 24.5f;
        this.die.x += 2.0f * dieToHand + 0.5f * dieUp;
        this.die.y -= 12.5f * dieToHand + 15.0f * dieUp;
        float spin = t * (0.05f + 0.25f * (dieToHand + dieUp)) * calm;
        this.die.xRot += spin;
        this.die.yRot += spin * 1.6f;
        this.dieTwist.zRot += t * 0.11f * calm;
        float grow = 1.0f + 0.5f * dieUp;
        this.die.xScale = grow;
        this.die.yScale = grow;
        this.die.zScale = grow;

        // ---------------------------------------------------------- der Spielleiterschirm: klappt aus dem Boden hoch
        this.screen.visible = screenOpen > 0.001f;
        if (this.screen.visible) {
            float closed = 1.0f - screenOpen * screenOpen * (3.0f - 2.0f * screenOpen);
            this.screen.xRot += closed * 90.0f * D;
            this.screenL.yRot += closed * 38.0f * D;
            this.screenR.yRot -= closed * 38.0f * D;
        }
    }
}
