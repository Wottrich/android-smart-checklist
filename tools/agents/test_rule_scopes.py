import re
import unittest
from pathlib import Path


RULES = Path(__file__).resolve().parents[2] / ".agents" / "rules"


def scope_patterns(frontmatter: str, field: str):
    """Read the block-list format used by the shared rule files."""
    match = re.search(rf"^{field}:\n((?:  - .+\n?)+)", frontmatter, re.MULTILINE)
    return match.group(1).splitlines() if match else None


class RuleScopesTest(unittest.TestCase):
    def test_claude_paths_and_codex_globs_match(self):
        rules = list(RULES.glob("*.md"))
        self.assertTrue(rules)
        for rule in rules:
            with self.subTest(rule=rule.name):
                text = rule.read_text(encoding="utf-8")
                self.assertTrue(text.startswith("---\n"))
                frontmatter = text.split("\n---\n", 1)[0]
                self.assertEqual(scope_patterns(frontmatter, "paths"),
                                 scope_patterns(frontmatter, "globs"))


if __name__ == "__main__":
    unittest.main()
