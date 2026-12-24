import io, json, os, re

ROOT = r"G:\davis\catflix-new"
KOT = os.path.join(ROOT, "app", "src", "main", "java", "com", "euthopiar", "ui")

KEYS = ("text","title","subtitle","label","description","message","placeholder",
        "contentDescription","hint","confirmText","cancelText","actionLabel",
        "header","body","emptyTitle","emptySubtitle","summary","detail",
        "supportingText","headline","caption","name","badge","tooltip")
NAMES = "|".join(KEYS)

mapping = json.load(io.open(os.path.join(ROOT, "tools", "i18n_keys.json"), encoding="utf-8"))
lit_to_key = mapping

def is_composable_at(src, idx):
    cands = []
    for m in re.finditer(r'\n((?:\s*@[A-Za-z0-9_.]+(?:\([^)]*\))?\s*\n)*)\s*((?:private |internal |public |override |suspend )*)fun\s+([A-Za-z0-9_]+)', src[:idx]):
        cands.append((m.start(), m.group(1)))
    if not cands:
        return True
    start_pos, annos = cands[-1]
    tail = src[start_pos:idx]
    body = tail[tail.find("{") :]
    depth = 0
    for ch in body:
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth <= 0:
                return True
    return "@Composable" in annos

stats = {"replaced": 0, "skipped_noncomp": 0, "files": 0}
per_file = {}

for dirpath, _, files in os.walk(KOT):
    for fn in files:
        if not fn.endswith(".kt"):
            continue
        path = os.path.join(dirpath, fn)
        src = io.open(path, encoding="utf-8").read()
        orig = src
        n = 0
        skipped = 0

        def sub_named(m):
            global n, skipped
            key = lit_to_key.get(m.group(2))
            if not key:
                return m.group(0)
            if not is_composable_at(src, m.start()):
                stats["skipped_noncomp"] += 1
                return m.group(0)
            n += 1
            return f'{m.group(1)} = stringResource(R.string.{key})'

        def sub_text(m):
            global n, skipped
            key = lit_to_key.get(m.group(1))
            if not key:
                return m.group(0)
            if not is_composable_at(src, m.start()):
                stats["skipped_noncomp"] += 1
                return m.group(0)
            n += 1
            return f'Text(stringResource(R.string.{key})'

        src = re.sub(r'\b(%s)\s*=\s*"([^"\\\r\n]{1,200})"' % NAMES, sub_named, src)
        src = re.sub(r'\bText\(\s*"([^"\\\r\n]{1,200})"', sub_text, src)

        if n:
            if "import androidx.compose.ui.res.stringResource" not in src:
                src = src.replace("import androidx.compose.ui.Modifier",
                                  "import androidx.compose.ui.Modifier\nimport androidx.compose.ui.res.stringResource", 1)
            if not re.search(r'^import com\.euthopiar\.R$', src, re.M):
                m = re.search(r'^import com\.euthopiar\.', src, re.M)
                if m:
                    src = src[:m.start()] + "import com.euthopiar.R\n" + src[m.start():]
                else:
                    m2 = list(re.finditer(r'^import ', src, re.M))
                    pos = m2[-1].end() if m2 else 0
                    src = src[:pos] + "\nimport com.euthopiar.R" + src[pos:]
            io.open(path, "w", encoding="utf-8", newline="\n").write(src)
            stats["files"] += 1
            per_file[os.path.relpath(path, ROOT)] = n

stats["replaced"] = sum(per_file.values())
print(json.dumps(stats, indent=1))
for f, c in sorted(per_file.items(), key=lambda kv: -kv[1])[:15]:
    print(c, f)
