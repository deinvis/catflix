import io, json, os, re

ROOT = r"G:\davis\catflix-new"
UI = os.path.join(ROOT, "app", "src", "main", "java", "com", "euthopiar", "ui")

KEYS = ("text","title","subtitle","label","description","message","placeholder",
        "contentDescription","hint","confirmText","cancelText","actionLabel",
        "header","body","emptyTitle","emptySubtitle","summary","detail",
        "supportingText","headline","caption","name","badge","tooltip")

PAT_NAMED = re.compile(r'\b(%s)\s*=\s*"([^"\\\r\n]{1,200})"' % "|".join(KEYS))
PAT_TEXT = re.compile(r'\bText\(\s*"([^"\\\r\n]{1,200})"')

FUN_RE = re.compile(r'^((?:@\w+[^\n]*\n\s*)*)(?:@Composable\s+)?((?:private |internal |public )?)fun\s')

def line_of(src, idx):
    return src.count("\n", 0, idx) + 1

def is_composable_at(src, idx):
    """Scan backwards for the enclosing fun declaration and check for @Composable."""
    start = src.rfind("\nfun ", 0, idx)
    # gather all fun starts before idx; take the closest one
    cands = []
    for m in re.finditer(r'\n((?:\s*@[A-Za-z0-9_.]+(?:\([^)]*\))?\s*\n)*)\s*((?:private |internal |public |override |suspend )*)fun\s+([A-Za-z0-9_]+)', src[:idx]):
        cands.append((m.start(), m.group(1), m.group(3)))
    if not cands:
        return True, "root"
    start_pos, annos, name = cands[-1]
    # make sure we're still inside that function's body (no closing at col 0 after it)
    tail = src[start_pos:idx]
    body = tail[tail.find("{") :]
    depth = 0
    for ch in body:
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth <= 0:
                return True, "root"
    return ("@Composable" in annos), name


def snake(s):
    s = re.sub(r"[^A-Za-z0-9]+", "_", s).strip("_").lower()
    return s[:60]


def main():
    plan = json.load(io.open(os.path.join(ROOT, "i18n_analysis.json"), encoding="utf-8"))
    todo = [c for c in plan if c["action"] in ("new", "skip-brand")]
    out = []
    for c in todo:
        occ = []
        for rel in c["files"]:
            p = os.path.join(ROOT, rel)
            src = io.open(p, encoding="utf-8").read()
            for pat, kind in ((PAT_NAMED, "named"), (PAT_TEXT, "text")):
                for m in pat.finditer(src):
                    if m.group(m.lastindex) != c["en"]:
                        continue
                    comp, fname = is_composable_at(src, m.start())
                    occ.append({"file": rel, "line": line_of(src, m.start()),
                                "kind": kind, "composable": comp, "fn": fname})
        c["occ"] = occ
        c["non_composable"] = [o for o in occ if not o["composable"]]
        out.append(c)

    json.dump(out, io.open(os.path.join(ROOT, "i18n_plan.json"), "w", encoding="utf-8"),
              ensure_ascii=False, indent=1)

    nc = [c for c in out if c["non_composable"] and c["action"] == "new"]
    print("strings:", len(out))
    print("strings with non-composable occurrence:", len(nc))
    byfn = {}
    for c in nc:
        for o in c["non_composable"]:
            byfn[(o["file"], o["fn"])] = byfn.get((o["file"], o["fn"]), 0) + 1
    for k, v in sorted(byfn.items(), key=lambda kv: -kv[1])[:25]:
        print(v, k[0], k[1])


main()
