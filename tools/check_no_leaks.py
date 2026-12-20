"""Bloque les secrets, secrets de signature et artefacts de build suivis par Git."""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path

FORBIDDEN_PATHS = [
    re.compile(pattern)
    for pattern in (
        r"^\.tooling/",
        r"(^|/)build/",
        r"^\.gradle/",
        r"^\.kotlin/",
        r"^local\.properties$",
        r"^dist/",
        r"\.(apk|aab|ap_|jks|keystore|p12|pfx|so|dex|class|aar|zip)$",
    )
]
ALLOWED_BINARIES = {"gradle/wrapper/gradle-wrapper.jar"}
SECRET_PATTERNS = [
    ("clé privée PEM", re.compile(r"-----BEGIN (?:RSA |EC |DSA |OPENSSH )?PRIVATE KEY-----")),
    ("clé API Google", re.compile(r"AIza[0-9A-Za-z_-]{35}")),
    ("clé AWS", re.compile(r"AKIA[0-9A-Z]{16}")),
    ("token GitHub", re.compile(r"ghp_[A-Za-z0-9]{36}")),
    ("token Slack", re.compile(r"xox[baprs]-[A-Za-z0-9-]{10,}")),
]


def git(*args: str) -> bytes:
    return subprocess.check_output(["git", *args])


def selected_files(staged: bool) -> list[str]:
    if staged:
        raw = git("diff", "--cached", "--name-only", "--diff-filter=ACMR", "-z")
    else:
        raw = git("ls-files", "-z")
    return [item for item in raw.decode("utf-8", "surrogateescape").split("\0") if item]


def main() -> int:
    parser = argparse.ArgumentParser()
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--staged", action="store_true")
    group.add_argument("--all", action="store_true")
    args = parser.parse_args()

    root = Path(git("rev-parse", "--show-toplevel").decode("utf-8").strip())
    failures: list[str] = []
    files = selected_files(staged=args.staged)
    for relative in files:
        normalized = relative.replace("\\", "/")
        if normalized in ALLOWED_BINARIES:
            continue
        if any(pattern.search(normalized) for pattern in FORBIDDEN_PATHS):
            failures.append(f"chemin interdit : {normalized}")
            continue
        path = root / relative
        if not path.is_file():
            continue
        data = path.read_bytes()
        if b"\0" in data[:8192]:
            failures.append(f"binaire non autorisé : {normalized}")
            continue
        text = data.decode("utf-8", "ignore")
        for label, pattern in SECRET_PATTERNS:
            for match in pattern.finditer(text):
                line = text.count("\n", 0, match.start()) + 1
                failures.append(f"{label} probable dans {normalized}:{line}")

    if failures:
        print("Contrôle anti-fuite ÉCHOUÉ :")
        for failure in failures:
            print(" - " + failure)
        return 1
    print(f"Contrôle anti-fuite OK : {len(files)} fichier(s).")
    return 0


if __name__ == "__main__":
    sys.exit(main())

