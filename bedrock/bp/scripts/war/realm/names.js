// Woraus Namen und Eigenschaften der kleineren Reiche gewürfelt werden (wie RealmNames in der Java-Mod): ein Ortsname aus zwei Teilen, Herrscher oder
// Herrscherin mit Beinamen, je eine Stärke und eine Schwäche. Reine Rechnung: `dice` ist ein Würfel mit next(), int(n) und pick(liste).
const list = text => text.split(" ");
const FIRST = list("Falken Wolfs Eschen Eichen Hirsch Adler Bären Linden Birken Grauen Roten Schwarzen Weißen Hohen Tannen Stern Sonnen Mond Nebel Sturm Winter Kalten Ulmen Erlen Greifen"
  + " Löwen Lerchen Gold Kupfer Moos Heide Hasel Buchen Ahorn Rosen Drachen Hagen Kronen Eber Luchs Habichts Kranich Lilien Wilden Stillen Alten Tiefen Breiten Langen Blauen Hirten Mühl"
  + " Brunnen Schatten Dunkel Licht Wetter Donner Reif");
const SECOND = list("stein burg berg fels au tal grund feld mark wald hain furt bruck eck heim wacht horst kron see hof rode bach hagen lohe wart brunn fried gau");
const TAKEN = ["eisenmark", "rabenstein", "dornfels", "silberau"];
const MEN = list("Konrad Albrecht Heinrich Otto Friedrich Ludwig Wilhelm Rupert Eberhard Gottfried Leopold Dietrich Bernhard Ulrich Siegfried Lothar Arnulf Berthold Hartmut Walther Reinhard Wolfram Gerhard"
  + " Hugo Burkhard Engelbert Kuno Udo Volkmar Anselm");
const WOMEN = list("Adelheid Mathilde Kunigunde Gisela Hedwig Agnes Elisabeth Margarethe Irmgard Gertrud Sophia Richenza Beatrix Ermengard Isolde Liutgard Hildegard Judith Ida Walburga");
export const EPITHETS = list("bold wise pious stern just red old young iron quiet splendid black mild cunning grim fair great lame proud generous");
export const STRENGTHS = ["rich", "stalwart", "marksmen", "cavalry", "host", "traders"], WEAKNESSES = ["poor", "undermanned", "poor_aim", "slow", "quarrelsome", "hungry"];

/** Stärke und Schwäche, die einander aufheben würden. */
export const opposed = (strength, weakness) => strength === "rich" && weakness === "poor" || (strength === "host" || strength === "stalwart") && weakness === "undermanned"
  || strength === "marksmen" && weakness === "poor_aim";

/** Ein Ortsname – nie einer der großen Reiche, nie doppelt gemoppelt. */
export function placeName(dice) {
  for (;;) {
    const first = dice.pick(FIRST), second = dice.pick(SECOND), low = first.toLowerCase();
    if (!TAKEN.includes(low + second) && !low.startsWith(second) && !low.endsWith(second)) return first + second;
  }
}
/** Der Erbe eines Herrschers: ein anderer Vorname und ein anderer Beiname als sein Vorgänger, und alt ist er noch nicht. */
export function heir(dice, { place = "", first, epithet }) {
  const female = dice.int(3) === 0;
  for (;;) {
    const own = { place, female, first: dice.pick(female ? WOMEN : MEN), epithet: dice.pick(EPITHETS) };
    if (own.first !== first && own.epithet !== epithet && own.epithet !== "old") return own;
  }
}
/** { place, first, female, epithet, strength, weakness } */
export function generate(dice) {
  const strength = dice.pick(STRENGTHS);
  let weakness = dice.pick(WEAKNESSES);
  while (opposed(strength, weakness)) weakness = dice.pick(WEAKNESSES);
  const place = placeName(dice), female = dice.int(3) === 0;
  return { place, female, first: dice.pick(female ? WOMEN : MEN), epithet: dice.pick(EPITHETS), strength, weakness };
}
