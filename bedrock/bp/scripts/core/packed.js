// Große Tabellen als Text. Eine Reihe aus vier kleinen Zahlen braucht als Objekt fast zweihundert Byte, als Text zehn; das Verzeichnis der Bauwerke belegte so allein
// neun Megabyte, obwohl ein Spieler nur ein paar Bauten auf einmal zu sehen bekommt. (Ab hundert Megabyte warnt der Server, bei 250 schließt er die Welt.)
// Darum steht das Schwere jeder Spielart als JSON in einer Zeichenkette und wird erst ausgepackt, wenn es jemand braucht; die zuletzt gebrauchten bleiben liegen.
// Geschrieben wird das von tools/kaw/structures.py (`packed`). Was herauskommt, ist nur zum Lesen: Eine Änderung daran wäre mit dem Aufräumen wieder fort.

/** So viele Bauwerke bleiben höchstens ausgepackt */
const KEEP = 48;
const ready = new Map();                       // Bauwerk -> sein Inhalt; das zuletzt gebrauchte steht hinten
let latest, content;

function open(design, text) {
  if (latest === design) return content;       // (meist fragt jemand dasselbe gleich noch einmal)
  let found = ready.get(design);
  if (found) ready.delete(design);
  else {
    found = JSON.parse(text);
    if (ready.size >= KEEP) ready.delete(ready.keys().next().value);
  }
  ready.set(design, found);
  latest = design;
  return (content = found);
}

/** Eine Spielart: Was man ständig braucht (Name, Kasten, Angaben), liegt offen da, das übrige packt sich beim ersten Zugriff aus. */
class Design {
  constructor(light, text) {
    Object.assign(this, light);
    this.text = text;
  }
  inside(field) {
    return open(this, this.text)[field];
  }
}
for (const field of ["parts", "rows", "tiles", "corners", "people", "marks", "chests", "books", "posts", "signs"]) {
  Object.defineProperty(Design.prototype, field, {
    get() {
      return this.inside(field);
    },
  });
}

/** Macht aus der geschriebenen Tabelle { Art: { …, variants: [[Leichtes, Text], …] } } die, mit der alle rechnen. */
export function designs(sites) {
  for (const site of Object.values(sites)) site.variants = site.variants.map(([light, text]) => new Design(light, text));
  return sites;
}
