from pathlib import Path
import re
root = Path(__file__).resolve().parents[1]
version = (root / "VERSION").read_text(encoding="utf-8").strip()
gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
notes = (root / f"RELEASE_NOTES_V{version}.md")
checks = {
    "VERSION is semantic numeric version": bool(re.fullmatch(r"\d+\.\d+\.\d+", version)),
    "Gradle versionName matches VERSION": f'versionName = "{version}"' in gradle,
    "Gradle versionCode matches milestone": bool(re.search(r"versionCode\s*=\s*13\b", gradle)),
    "matching release notes exist": notes.is_file(),
}
for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + ": " + label)
if not all(checks.values()):
    raise SystemExit(1)
print(f"Release metadata checks: {len(checks)} passed ({version})")
