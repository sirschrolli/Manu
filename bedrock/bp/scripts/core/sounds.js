// Klänge: Jeder Name aus dem Java-Quelltext gilt auch hier. `sound()` in core/fx.js nimmt ihn direkt; `soundId` übersetzt ihn, wo eine Kennung
// von Bedrock gebraucht wird (JSON, playSound, playMusic).
//
//   soundId("kingdomsatwar:entity.fire_dragon.roar")   -> "kaw.entity.fire_dragon.roar"
//   soundId("minecraft:block.amethyst_block.chime")    -> "chime.amethyst_block"
//   soundId("SoundEvents.AMETHYST_BLOCK_CHIME")        -> dasselbe (der Name der Konstanten geht auch ohne „SoundEvents.“)
//   soundId("SHATTERED_KING_QUAKE")                    -> "kaw.entity.shattered_king.quake" (ebenso die Konstanten unserer eigenen)
//   soundId("random.orb")                              -> unverändert (schon eine Kennung von Bedrock)
//   soundReach("entity.fire_dragon.roar")              -> 96  (so viele Blöcke weit ist er zu hören)
import { CONSTANTS, OWN, VANILLA } from "../data/sounds.js";
import { report } from "./time.js";

/** Eigener Klang (ohne Namensraum) -> Reichweite in Blöcken */
const own = new Map();
for (const [head, text] of Object.entries(OWN)) {
  const words = text.split(" ");
  for (let i = 0; i < words.length; i += 2) own.set(`${head}.${words[i]}`, Number(words[i + 1]));
}

/** Konstante der Java-Fassung, klein geschrieben -> Kennung der Java-Fassung; erst gebaut, wenn jemand sie braucht. */
let constants;
function byConstant(name) {
  if (!constants) {
    constants = new Map();
    // eigene Klänge zuerst („SHATTERED_KING_QUAKE“), damit bei gleichem Namen der von Minecraft gilt
    for (const id of own.keys()) constants.set(id.slice(id.indexOf(".") + 1).replaceAll(".", "_"), id);
    for (const id of Object.keys(VANILLA)) {
      const parts = id.split(".");
      constants.set(parts.join("_"), id);
      constants.set(parts.slice(1).join("_"), id);
    }
    for (const [constant, id] of Object.entries(CONSTANTS)) constants.set(constant, id);
  }
  return constants.get(name.slice(name.lastIndexOf(".") + 1).toLowerCase());
}

function find(name) {
  if (name.startsWith("kaw.")) return name;
  const plain = name.slice(name.indexOf(":") + 1);
  if (own.has(plain)) return "kaw." + plain;
  if (name.startsWith("kingdomsatwar:")) {
    if (own.size) report("Klang", `${name} gibt es nicht`);
    return "kaw." + plain;
  }
  if (plain in VANILLA) return VANILLA[plain];
  if (/[A-Z]/.test(plain)) {
    const id = byConstant(plain);
    if (id !== undefined) return VANILLA[id] ?? (own.has(id) ? "kaw." + id : "");
    report("Klang", `${name} ist nicht zugeordnet`);
  }
  return plain;
}

const found = new Map();
/** Die Kennung in Bedrock; „“, wenn der Klang dort stumm ist. */
export function soundId(name) {
  let id = found.get(name);
  if (id === undefined) found.set(name, (id = find(name)));
  return id;
}

/** Wie viele Blöcke weit ein Klang zu hören ist (16, wenn nichts anderes bekannt ist). */
export const soundReach = name => own.get(soundId(name).replace(/^kaw\./, "")) || 16;

/**
 * Die Lautstärke, mit der man ihn abspielen muss: Über 1 wird ein Klang nicht lauter, sondern reicht weiter (16 Blöcke je 1.0) – was in Java
 * mit voller Lautstärke spielt, soll in seiner ganzen Reichweite ankommen. Leise Klänge bleiben leise.
 */
export const soundVolume = (name, volume = 1) => (volume >= 1 ? Math.max(volume, soundReach(name) / 16) : volume);
