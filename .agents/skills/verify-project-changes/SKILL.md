---
name: verify-project-changes
description: Review Smart Checklist changes and run appropriate verification. Use when asked to validate changes or prepare them for a pull request.
---

# Verify project changes

1. Read `AGENTS.md` and the applicable rules in `.agents/rules/`.
2. Inspect `git status` and the diff. Preserve unrelated changes.
3. For Kotlin tests, follow `.agents/rules/testing.md`. Run relevant Gradle tests with the wrapper and JDK 17. Run `./gradlew test` for full CI-equivalent unit test coverage when requested or practical.
4. For agent configuration changes, run `python -m unittest discover -s tools/agents -p "test_*.py"` and `git diff --check`.
5. Report checks run, failures, and any checks not run. Do not commit or push unless requested.
