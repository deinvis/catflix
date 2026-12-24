import io, os, re, shutil

ROOT = r"G:\davis\catflix-new"
OLD, NEW = "com.euthopiar", "com.catflix"

SKIP_DIRS = {"build", ".git", ".gradle", ".idea", "tools"}
TEXT_EXT = {".kt", ".kts", ".java", ".xml", ".pro", ".gradle", ".properties", ".json", ".md", ".txt", ".toml"}

# 1) move source trees
for base in ("app", "core"):
    for kind in ("main", "test", "androidTest"):
        src = os.path.join(ROOT, base, "src", kind, "java", "com", "euthopiar")
        if not os.path.isdir(src):
            continue
        dst_root = os.path.join(ROOT, base, "src", kind, "java", "com")
        dst = os.path.join(dst_root, "catflix")
        if os.path.isdir(dst):
            # merge into existing dir
            for name in os.listdir(src):
                s, d = os.path.join(src, name), os.path.join(dst, name)
                if os.path.isdir(s) and os.path.isdir(d):
                    for n2 in os.listdir(s):
                        shutil.move(os.path.join(s, n2), os.path.join(d, n2))
                    shutil.rmtree(s)
                else:
                    shutil.move(s, d)
            os.rmdir(src)
        else:
            shutil.move(src, dst)
        print("moved", src.replace(ROOT + "\\", ""))

# 2) rewrite package / import / namespace references
changed = []
for dirpath, dirnames, files in os.walk(ROOT):
    dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
    for fn in files:
        ext = os.path.splitext(fn)[1].lower()
        if ext not in TEXT_EXT:
            continue
        p = os.path.join(dirpath, fn)
        try:
            t = io.open(p, encoding="utf-8").read()
        except UnicodeDecodeError:
            continue
        if OLD not in t:
            continue
        n = t.replace(OLD, NEW)
        io.open(p, "w", encoding="utf-8", newline="\n").write(n)
        changed.append(os.path.relpath(p, ROOT))

print("rewritten files:", len(changed))
for c in sorted(changed)[:15]:
    print(" ", c)
