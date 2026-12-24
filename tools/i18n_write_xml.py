import io, json, os, re, sys

ROOT = r"G:\davis\catflix-new"
RES = os.path.join(ROOT, "app", "src", "main", "res")

todo = json.load(io.open(os.path.join(ROOT, "tools", "i18n_todo.json"), encoding="utf-8"))
pt = json.load(io.open(os.path.join(ROOT, "tools", "i18n_pt.json"), encoding="utf-8"))

# demo/showcase titles stay in English
SKIP = {
    "Love of Your Life.2024.1080p.Direct",
    "Love of Your Life.2024.1080p.Web-DL",
    "Love of Your Life.2024.2160p.HDR.DDP5.1",
    "Love of Your Life.2024.720p.Direct",
    "Love of Your Life.2024.720p.Web-DL",
    "The Architecture of Silence",
}

existing = set(re.findall(r'name="([A-Za-z0-9_]+)"',
                          io.open(os.path.join(RES, "values", "strings.xml"), encoding="utf-8").read()))

def slug(s):
    s = s.lower()
    s = re.sub(r"[^a-z0-9]+", "_", s).strip("_")
    return s[:48] or "text"

mapping = {}
used = set(existing)
for en in todo:
    if en in SKIP:
        continue
    base = "ui_" + slug(en)
    key, n = base, 2
    while key in used:
        key = f"{base}_{n}"
        n += 1
    used.add(key)
    mapping[en] = key

json.dump(mapping, io.open(os.path.join(ROOT, "tools", "i18n_keys.json"), "w", encoding="utf-8"),
          ensure_ascii=False, indent=1)
print("keys:", len(mapping))

def esc(s):
    return (s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
             .replace("'", "\\'").replace('"', '\\"').replace("\u2026", "…"))

lines_en, lines_pt, missing = [], [], []
for en, key in sorted(mapping.items(), key=lambda kv: kv[1]):
    p = pt.get(en)
    if not p:
        missing.append(en)
        continue
    lines_en.append(f'    <string name="{key}">{esc(en)}</string>')
    lines_pt.append(f'    <string name="{key}">{esc(p)}</string>')

block_en = "\n    <!-- Ported UI copy (Settings, Player, Gifts, Profiles, TV) -->\n" + "\n".join(lines_en) + "\n"
block_pt = "\n    <!-- Textos de interface (Configurações, Player, Presentes, Perfis, TV) -->\n" + "\n".join(lines_pt) + "\n"

for path, block in ((os.path.join(RES, "values", "strings.xml"), block_en),
                    (os.path.join(RES, "values-pt-rBR", "strings.xml"), block_pt)):
    t = io.open(path, encoding="utf-8").read()
    if "</resources>" not in t:
        sys.exit("bad xml " + path)
    t = t.replace("</resources>", block + "</resources>")
    io.open(path, "w", encoding="utf-8", newline="\n").write(t)

print("missing pt:", missing)
