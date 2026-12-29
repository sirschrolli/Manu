package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Wer die Krone eines Reichs trägt (seit 2.0): der erste Herrscher ({@code reign} 0) – der, den es bei der Entstehung der Welt hatte – oder
 * nach ihm seine Erben, einer nach dem anderen. Name, Geschlecht und Beiname eines Erben folgen wie beim ersten aus der Kennung des Reichs,
 * auf dem Server wie im Client; aus dem Beinamen folgt, wie er kämpft und wie er aussieht.
 */
public record RulerHead(Realm realm, int reign) {
    /** Mehr Namen hat keine Familie (danach geht es von vorn los). */
    public static final int LAST = 100;

    public static RulerHead first(Realm realm) {
        return new RulerHead(realm, 0);
    }

    private RealmNames.@Nullable Names names() {
        return this.reign == 0 ? this.realm.names() : RealmNames.heir(this.realm, this.reign);
    }

    /** Einer der vier großen Herrscher mit fester Gestalt (nicht mehr seine Erben)? */
    public boolean great() {
        return this.realm.great() && this.reign == 0;
    }

    /** „König Harald der Graue“, sein Erbe „König Arnulf der Kühne“. */
    public Component name() {
        RealmNames.Names names = this.names();
        return names == null ? this.realm.ruler() : Realm.rulerName(this.realm.kind(), names);
    }

    public boolean female() {
        RealmNames.Names names = this.names();
        return names == null ? this.realm.femaleRuler() : names.female();
    }

    /** Der Beiname (bei den vier großen Herrschern selbst {@code null}). */
    public @Nullable String epithet() {
        RealmNames.Names names = this.names();
        return names == null ? null : names.epithet();
    }

    public RulerLook look() {
        return RulerLook.of(this);
    }

    /** Woraus sein Aussehen folgt: für jeden Erben eine andere Zahl. */
    public long seed() {
        long base = this.realm.great() ? 0x5EEDL * (this.realm.ordinal() + 1) : this.realm.seed();
        return base ^ this.reign * 0x632BE59BD9B4E019L;
    }

    /** Kennung (die des Reichs, bei Erben mit ihrer Nummer). */
    public String key() {
        return this.reign == 0 ? this.realm.id() : this.realm.id() + "#" + this.reign;
    }

    public static RulerHead byKey(String key) {
        int at = key.indexOf('#');
        if (at < 0) {
            return first(Realm.byId(key));
        }
        try {
            return new RulerHead(Realm.byId(key.substring(0, at)), Math.clamp(Integer.parseInt(key.substring(at + 1)), 0, LAST));
        } catch (NumberFormatException error) {
            return first(Realm.byId(key.substring(0, at)));
        }
    }
}
