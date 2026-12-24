import io, json, os, re

ROOT = r"G:\davis\catflix-new"
BASE = os.path.join(ROOT, "app", "src", "main", "java", "com", "euthopiar", "ui")

keys = json.load(io.open(os.path.join(ROOT, "tools", "i18n_keys.json"), encoding="utf-8"))
rev = {v: k for k, v in keys.items()}

def esc(s):
    return s.replace("\\", "\\\\").replace('"', '\\"')

targets = [
    os.path.join(BASE, "longpress", "LongPressStyle.kt"),
    os.path.join(BASE, "player", "subtitles", "SubtitlePreset.kt"),
]

for p in targets:
    t = io.open(p, encoding="utf-8").read()

    def sub(m):
        k = m.group(1)
        en = rev.get(k)
        if en is None:
            raise SystemExit("unknown key " + k)
        return '"' + esc(en) + '"'

    t = re.sub(r'stringResource\(R\.string\.([A-Za-z0-9_]+)\)', sub, t)
    # drop now-unused imports
    t = t.replace("import androidx.compose.ui.res.stringResource\n", "")
    if "R.string" not in t and "R." not in t:
        t = t.replace("import com.euthopiar.R\n", "")
    io.open(p, "w", encoding="utf-8", newline="\n").write(t)
    print("reverted", os.path.relpath(p, ROOT))
