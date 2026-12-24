import io, os

BASE = r"G:\davis\catflix-new\app\src\main\java\com\euthopiar\ui"

# 1) LucideIcons.kt: stray empty import line + R sandwiched into dp import
p = os.path.join(BASE, "icons", "LucideIcons.kt")
t = io.open(p, encoding="utf-8").read()
t = t.replace("import \nimport com.euthopiar.Randroidx.compose.ui.unit.dp",
              "import androidx.compose.ui.unit.dp\nimport com.euthopiar.R")
io.open(p, "w", encoding="utf-8", newline="\n").write(t)

# 2) files where the R import got glued onto the package declaration
fixes = [
    (os.path.join(BASE, "longpress", "LongPressStyle.kt"), "package com.euthopiar.ui.longpress"),
    (os.path.join(BASE, "player", "subtitles", "SubtitlePreset.kt"), "package com.euthopiar.ui.player.subtitles"),
]
for path, pkg in fixes:
    t = io.open(path, encoding="utf-8").read().lstrip("\n")
    t = t.replace("import com.euthopiar.R" + pkg, pkg + "\n\nimport com.euthopiar.R", 1)
    io.open(path, "w", encoding="utf-8", newline="\n").write(t)

for path, _ in fixes[:0]:
    pass
print("fixed")
