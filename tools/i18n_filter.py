import io, json, os

ROOT = r"G:\davis\catflix-new"
plan = json.load(io.open(os.path.join(ROOT, "i18n_plan.json"), encoding="utf-8"))

EXCLUDE_FILES = (
    "settings\\search\\SettingsSearch.kt",
    "MediaDetailsLayoutPresets.kt",
    "OnboardingPosterMarquee.kt",
    "SpotlightWalkthroughOverlay.kt",
)
# demo/sample copy that must stay English
EXCLUDE_STRINGS = {
    "Love of Your Life", "Across Spider-Verse", "An archivist reconstructs a demolished wing from cassette logs, uncovering who erased the final floor.",
    "AIzaSy…", "1. Open…  2. Tap…", "BUILD 2026.10", "Build 2026.10",
    "1. Loaded (Mixed P2P and Direct)", "2. Single Type (No Tabs)", "3. Loading State",
    "4. Empty Filter State", "5. Error State", "6. Downloading State",
}

keep, skipped, noncomp = [], [], []
for c in plan:
    s = c["en"]
    if s in EXCLUDE_STRINGS or c["action"] == "skip-brand":
        skipped.append(s); continue
    occ, occ_nc = [], []
    for o in c["occ"]:
        if any(x in o["file"] for x in EXCLUDE_FILES):
            continue
        (occ if o["composable"] else occ_nc).append(o)
    if not occ and occ_nc:
        noncomp.append(s); continue
    if not occ:
        skipped.append(s); continue
    c["occ"] = occ
    c["non_composable"] = occ_nc
    keep.append(c)

print("to translate:", len(keep), "| skipped:", len(skipped), "| non-composable only:", len(noncomp))

out = [c["en"] for c in keep]
with io.open(os.path.join(ROOT, "tools", "i18n_todo.json"), "w", encoding="utf-8") as f:
    json.dump(out, f, ensure_ascii=False, indent=1)
with io.open(os.path.join(ROOT, "i18n_keep.json"), "w", encoding="utf-8") as f:
    json.dump(keep, f, ensure_ascii=False, indent=1)

print("\n".join(noncomp))
print("--- batch sizes ---")
n = len(out)
size = 90
for i in range(0, n, size):
    print(i, min(i + size, n))
