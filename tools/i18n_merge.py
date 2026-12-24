import io, json, os, glob

ROOT = r"G:\davis\catflix-new"
todo = json.load(io.open(os.path.join(ROOT, "tools", "i18n_todo.json"), encoding="utf-8"))
tr = {}
for p in sorted(glob.glob(os.path.join(ROOT, "tools", "tr_*.json"))):
    d = json.load(io.open(p, encoding="utf-8"))
    for k, v in d.items():
        if k in tr and tr[k] != v:
            print("CONFLICT:", k)
        tr[k] = v

miss = [s for s in todo if s not in tr]
print("todo:", len(todo), "translated:", len(tr), "missing:", len(miss))
for m in miss:
    print("MISSING:", m)
extra = [k for k in tr if k not in set(todo)]
print("extra:", len(extra))
for e in extra:
    print("EXTRA:", e)

json.dump(tr, io.open(os.path.join(ROOT, "tools", "i18n_pt.json"), "w", encoding="utf-8"),
          ensure_ascii=False, indent=1)
