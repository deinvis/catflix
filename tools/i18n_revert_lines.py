import io, json, os, re, collections

ROOT = r"G:\davis\catflix-new"
errors = os.path.join(ROOT, "build_errors.txt")

keys = json.load(io.open(os.path.join(ROOT, "tools", "i18n_keys.json"), encoding="utf-8"))
rev = {v: k for k, v in keys.items()}

# collect file -> set(lines)
targets = collections.defaultdict(set)
for line in io.open(errors, encoding="utf-8", errors="replace"):
    m = re.match(r"e: file:///(\S+?):(\d+):(\d+)", line)
    if m:
        targets[m.group(1).replace("/", os.sep)].add(int(m.group(2)))

PAT = re.compile(r'stringResource\(R\.string\.([A-Za-z0-9_]+)\)')

def esc(s):
    return s.replace("\\", "\\\\").replace('"', '\\"')

for rel, lines in targets.items():
    p = os.path.join(ROOT, rel)
    src = io.open(p, encoding="utf-8").read().split("\n")
    n = 0
    for ln in sorted(lines):
        i = ln - 1
        if i >= len(src):
            continue
        def sub(m):
            global n
            en = rev.get(m.group(1))
            if en is None:
                return m.group(0)
            n += 1
            return '"' + esc(en) + '"'
        src[i] = PAT.sub(sub, src[i])
    io.open(p, "w", encoding="utf-8", newline="\n").write("\n".join(src))
    print(f"{rel}: {n} reverted on {len(lines)} line(s)")
