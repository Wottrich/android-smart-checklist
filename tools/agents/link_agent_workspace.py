"""Create local agent directory links to the shared .agents workspace."""

import argparse
import os
from pathlib import Path
import subprocess
import sys


LINKS = {
    ".claude/rules": ".agents/rules",
    ".claude/skills": ".agents/skills",
    # These Codex links are for browsing only. Codex discovers skills in
    # .agents/skills and reads project guidance through AGENTS.md.
    ".codex/project-rules": ".agents/rules",
    ".codex/skills": ".agents/skills",
}


def ensure_link(destination: Path, target: Path) -> str:
    """Create a directory link without replacing existing user files."""
    if not target.is_dir():
        raise FileNotFoundError(f"Missing source directory: {target}")
    if os.path.lexists(destination):
        if destination.is_dir() and destination.samefile(target):
            return "already linked"
        raise FileExistsError(f"Refusing to replace existing path: {destination}")
    destination.parent.mkdir(parents=True, exist_ok=True)
    try:
        os.symlink(os.path.relpath(target, destination.parent), destination, target_is_directory=True)
    except OSError:
        if os.name != "nt":
            raise
        # Directory junctions generally do not require Windows developer mode.
        subprocess.run(
            ["cmd", "/d", "/c", "mklink", "/J", str(destination), str(target)],
            check=True, capture_output=True, text=True,
        )
    return "linked"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[2],
                        help="Repository root (defaults to this script's repository)")
    root = parser.parse_args().root.resolve()
    failed = False
    for destination, target in LINKS.items():
        try:
            status = ensure_link(root / destination, root / target)
            print(f"{destination}: {status}")
        except (OSError, subprocess.CalledProcessError) as error:
            print(f"{destination}: {error}", file=sys.stderr)
            failed = True
    return int(failed)


if __name__ == "__main__":
    sys.exit(main())
