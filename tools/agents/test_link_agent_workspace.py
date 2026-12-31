import tempfile
import unittest
from pathlib import Path

from link_agent_workspace import ensure_link


class LinkAgentWorkspaceTest(unittest.TestCase):
    def test_creates_and_reuses_directory_link(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            target = root / ".agents" / "rules"
            target.mkdir(parents=True)
            destination = root / ".claude" / "rules"
            self.assertEqual("linked", ensure_link(destination, target))
            self.assertTrue(destination.samefile(target))
            self.assertEqual("already linked", ensure_link(destination, target))

    def test_preserves_existing_directory(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            target = root / "source"
            target.mkdir()
            destination = root / "existing"
            destination.mkdir()
            existing_file = destination / "rule.md"
            existing_file.write_text("keep", encoding="utf-8")
            with self.assertRaises(FileExistsError):
                ensure_link(destination, target)
            self.assertEqual("keep", existing_file.read_text(encoding="utf-8"))

    def test_missing_source_does_not_create_link(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            with self.assertRaises(FileNotFoundError):
                ensure_link(root / "link", root / "missing")
            self.assertFalse((root / "link").exists())


if __name__ == "__main__":
    unittest.main()
