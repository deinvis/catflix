import io, re, json, os, sys

ROOT = r"G:\davis\catflix-new"
UI = os.path.join(ROOT, "app", "src", "main", "java", "com", "euthopiar", "ui")

KEYS = ("text","title","subtitle","label","description","message","placeholder",
        "contentDescription","hint","confirmText","cancelText","actionLabel",
        "header","body","emptyTitle","emptySubtitle","summary","detail",
        "supportingText","headline","caption","name","badge","tooltip")

PAT_NAMED = re.compile(r'\b(%s)\s*=\s*"([^"\\\r\n]{1,200})"' % "|".join(KEYS))
PAT_TEXT = re.compile(r'\bText\(\s*"([^"\\\r\n]{1,200})"')
PAT_STRRES = re.compile(r'\bstringResource\(R\.string\.([A-Za-z0-9_]+)')

BAD_WORDS = set("""true false null None it this that the a an of to in on at is are was
px dp sp ms s""".split())

def looks_user_facing(s: str) -> bool:
    if not s or len(s) < 2:
        return False
    if "$" in s:
        return False
    if s.startswith("http") or s.startswith("android") or s.startswith("/"):
        return False
    if re.fullmatch(r"[a-z][A-Za-z0-9_]*", s):      # camelCase var / key
        return False
    if re.fullmatch(r"[A-Z][a-z0-9]+([A-Z][a-z0-9]+)+", s):  # PascalCase anim key
        return False
    if s.lower() in BAD_WORDS:
        return False
    if len(s.split()) == 1 and not s[0].isupper():
        return False
    if re.fullmatch(r"[\d\s.,:%/+-]+", s):
        return False
    return True

hits = {}
for dirpath, _, files in os.walk(UI):
    for fn in files:
        if not fn.endswith(".kt"):
            continue
        p = os.path.join(dirpath, fn)
        src = io.open(p, encoding="utf-8").read()
        rel = os.path.relpath(p, ROOT)
        for pat, kind in ((PAT_NAMED, "named"), (PAT_TEXT, "text")):
            for m in pat.finditer(src):
                s = m.group(m.lastindex)
                if not looks_user_facing(s):
                    continue
                rec = hits.setdefault(s, {"count": 0, "files": set(), "kinds": set()})
                rec["count"] += 1
                rec["files"].add(rel)
                rec["kinds"].add(kind)

out = [
    {"en": k, "count": v["count"], "files": sorted(v["files"]), "kinds": sorted(v["kinds"])}
    for k, v in sorted(hits.items(), key=lambda kv: (-kv[1]["count"], kv[0]))
]
with io.open(os.path.join(ROOT, "i18n_candidates.json"), "w", encoding="utf-8") as f:
    json.dump(out, f, ensure_ascii=False, indent=1)

print("candidates:", len(out))
print("files:", len({f for r in out for f in r["files"]}))
