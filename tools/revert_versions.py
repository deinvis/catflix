import io

def edit(path, pairs):
    t = io.open(path, encoding="utf-8").read()
    for a, b in pairs:
        if a not in t:
            print("MISS", path, a)
        t = t.replace(a, b)
    io.open(path, "w", encoding="utf-8", newline="\n").write(t)
    print("ok", path)

edit("gradle/libs.versions.toml", [
    ('agp = "9.4.1"', 'agp = "8.7.3"'),
    ('kotlin = "2.2.10"', 'kotlin = "2.0.21"'),
    ('ksp = "2.3.6"', 'ksp = "2.0.21-1.0.28"'),
])

edit("gradle/wrapper/gradle-wrapper.properties", [
    ("gradle-9.6.0-bin.zip", "gradle-8.10.2-bin.zip"),
])

edit("settings.gradle.kts", [
    ('plugins {\n    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"\n}\n', ""),
])
