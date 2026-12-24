import io, json, os, re
import xml.etree.ElementTree as ET

ROOT = r"G:\davis\catflix-new"
RES = os.path.join(ROOT, "app", "src", "main", "res")

def load(path):
    tree = ET.parse(path)
    return {e.get("name"): (e.text or "") for e in tree.getroot().findall("string")}

en = load(os.path.join(RES, "values", "strings.xml"))
pt = load(os.path.join(RES, "values-pt-rBR", "strings.xml"))

by_value = {}
for k, v in en.items():
    by_value.setdefault(v.strip(), []).append(k)

cands = json.load(io.open(os.path.join(ROOT, "i18n_candidates.json"), encoding="utf-8"))

# strings that are certainly not UI copy (brands, formats, demo/placeholder content)
NO_TRANSLATE = {
    "CATFLIX", "IMDb", "HDR10+", "OAuth 2.0 PKCE", "REAL-DEBRID", "UTF-8",
    "Live TV", "1080p", "720p", "480p", "2160", "1080", "720",
}
DEMO_FILES = ()  # filled after inspection

reuse, new = [], []
for c in cands:
    s = c["en"]
    if s in NO_TRANSLATE:
        c["action"] = "skip-brand"
        new.append(c); continue
    hits = by_value.get(s.strip())
    if hits:
        c["action"] = "reuse"
        c["key"] = hits[0]
        c["pt_missing"] = hits[0] not in pt
        reuse.append(c)
    else:
        c["action"] = "new"
        new.append(c)

print("reuse:", len(reuse), "with pt missing:", sum(1 for r in reuse if r["pt_missing"]))
print("new/skip:", len(new))

json.dump(cands, io.open(os.path.join(ROOT, "i18n_analysis.json"), "w", encoding="utf-8"),
          ensure_ascii=False, indent=1)

# how many candidates live in non-composable kotlin files
print("\n-- files of new candidates --")
fs = {}
for c in new:
    for f in c["files"]:
        fs[f] = fs.get(f, 0) + 1
for f, n in sorted(fs.items(), key=lambda kv: -kv[1]):
    print(n, f)
