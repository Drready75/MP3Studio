"""Vérifie que VERSION, le numéro Gradle et le README sont alignés."""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def main() -> int:
    errors: list[str] = []
    version = (ROOT / "VERSION").read_text(encoding="utf-8").strip()
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        errors.append(f"VERSION invalide : {version!r}")

    gradle = (ROOT / "app" / "build.gradle.kts").read_text(encoding="utf-8")
    match = re.search(r'versionName\s*=\s*"([^"]+)"', gradle)
    gradle_version = match.group(1) if match else None
    if gradle_version != version:
        errors.append(f"app/build.gradle.kts versionName={gradle_version!r} != {version!r}")

    readme = (ROOT / "README.md").read_text(encoding="utf-8")
    match = re.search(r"Version courante\s*:\s*\*\*([^*]+)\*\*", readme)
    readme_version = match.group(1) if match else None
    if readme_version != version:
        errors.append(f"README.md version={readme_version!r} != {version!r}")

    if errors:
        print("Version incohérente :")
        for error in errors:
            print(" - " + error)
        return 1
    print(f"Version cohérente : {version}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

