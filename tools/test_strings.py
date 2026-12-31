"""Verify resource parity. Generate a temporary R.string stand-in for the SDK-free Java checks."""
from pathlib import Path
import json
import re
import sys
import xml.etree.ElementTree as ET

dest = Path(sys.argv[1])
base = Path("app/src/main")
def catalog(folder):
    values = {}
    for entry in ET.parse(base / "res" / folder / "strings.xml").getroot():
        key = entry.attrib["name"]
        assert key not in values and entry.text and entry.text.strip(), key
        values[key] = json.loads(entry.text.replace(r"\@", "@").replace(r"\'", "'"))
    return values

pl, en = catalog("values-pl"), catalog("values")
assert pl.keys() == en.keys()
assert all(not re.search("[ąćęłóńśżźĄĆĘŁÓŃŚŻŹ]", v) for v in en.values())
files = list((base/"java").rglob("*.java"))
used = set()
for file in files:
    text=file.read_text()
    used.update(re.findall(r"R\.string\.(\w+)", text))
    if file.name not in ("Languages.java","Login.java"):
        assert not re.search("[ąćęłóńśżźĄĆĘŁÓŃŚŻŹ]", text), file
assert used==pl.keys(), (used - pl.keys(), pl.keys() - used)
keys=sorted(used)
print("PL / EN resource pairs:",len(keys))
package = "package space.calisil.proxboard;\n"
(dest / "R.java").write_text(package+"final class R { static final class string {\n"+
        "".join(f"static final int {k}={i};\n" for i,k in enumerate(keys))+"}}\n")
def array(values):
    return ",".join(json.dumps(values[key],ensure_ascii=False) for key in keys)
(dest / "Run.java").write_text(package+"""
public final class Run {
  public static void main(String[] args) {
    String[] pl={"""+array(pl)+"""};
    String[] en={"""+array(en)+"""};
    Lang.use("pl", id->pl[id]);
    CoreChecks.main(args);
    Lang.use("en", id->en[id]);
    CoreChecks.bilingual();
    Lang.use("pl", id->pl[id]);
    if(!Lang.s(GuestPlan.Power.RESET.label).equals("Twardy reset")) throw new AssertionError("restore PL");
    System.out.println("OK: "+CoreChecks.count()+" checks in total");
  }
}
""")
