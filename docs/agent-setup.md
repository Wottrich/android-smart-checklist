# Agent workspace

The shared source of truth lives in `.agents/`.

- `.agents/rules/` contains project guidance. `AGENTS.md` tells Codex which rules to read for each file. Codex does not automatically discover these Markdown rules.
- `.agents/skills/` contains skills in `SKILL.md` format. Codex discovers project skills here natively.
- `CLAUDE.md` imports `AGENTS.md`. Claude Code also discovers rules and skills through `.claude/rules` and `.claude/skills` after local links are created. Rule `paths` scope Claude rules to matching files. Rules without `paths` apply globally.
- Scoped rules contain both `paths` and `globs` with identical repository-relative patterns. Claude Code uses `paths` for rule matching. For Codex, `AGENTS.md` directs the assistant to match `globs` when reading rules. Codex does not natively apply either field to arbitrary Markdown files.

## Local setup

From the repository root, run the following with Python 3 before starting Claude Code.

```sh
python tools/agents/link_agent_workspace.py
```

The script links `.claude/rules` and `.claude/skills` to the shared directories. Links point to the same files without copying them. It also creates `.codex/project-rules` and `.codex/skills` as local convenience links. Codex uses `AGENTS.md` and `.agents/skills` directly, so these `.codex` links are optional for Codex itself. Markdown project guidance must not be placed in `.codex/rules`, which is reserved for command execution policies.

Links are ignored by Git and must be created in each checkout. On Windows the script tries directory symlinks and falls back to junctions. Existing files and directories are never replaced. If an existing path conflicts, inspect it and move it manually before retrying. The script can be run repeatedly.

Edit the files under `.agents/` to update both assistants. Restart the assistant session after changing instructions or adding skills so discovery can run again.

## Verification

```sh
python -m unittest discover -s tools/agents -p "test_*.py"
git diff --check
```
