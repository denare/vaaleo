# VaaLeo engineering agreement

Codex, Gemini and any successor can own architecture, implementation, debugging, testing, review and release preparation. Keep enough evidence in the repository for another engineer to take over without chat history. Continue autonomously through the closed-beta acceptance criteria within the assigned scope and the owner's authorization.

## Token efficiency (read first before executing)

Minimize token usage on every prompt — every tool call re-sends the full conversation history:

- **Read selectively**: For scoped or follow-up tasks, read only the files and line ranges needed (start with `docs/HANDOFF.md` instead of re-reading every `docs/*.md` file unless your task changes spec, architecture, or release gates).
- **Batch tool calls**: Issue independent reads, searches, and edits in parallel, and chain related shell commands with `&&` / `;` rather than running one command per turn.
- **Keep command output small**: Suppress verbose Gradle/Maven/git noise (`-q`, `--quiet`, `--stat`, `tail -n 40`, `grep`) so large logs do not bloat subsequent turns.
- **Run targeted checks**: Run only the tests/checks relevant to your edit during iteration; save full build/lint/instrumentation suites for final verification.
- **Avoid unnecessary media**: Do not capture or inspect screenshots/images unless visual verification is explicitly required.
- **Stay concise**: Keep replies brief and avoid repeating unchanged file contents or checklists. Suggest `/compact` on long threads or a fresh thread for unrelated tasks.

## Before changing anything

1. Read this file and the owner's [product specification](docs/PRODUCT_SPEC.txt). Sections 9–13 define tests, review and delivery. Keep the original brief intact. Record later owner decisions and any justified deviations in `docs/ADR.md`.
2. Inspect the checkout and history with `git status --short --branch`, `git worktree list`, `git log -5 --oneline`, `git diff` and `git diff --cached`. Inspect relevant untracked files too. Check which worktree contains the latest implementation. Uncommitted edits stay in their original checkout.
3. Read `docs/IMPLEMENTATION_PLAN.md`, `docs/ADR.md`, `docs/THREAT_MODEL.md`, [the handoff](docs/HANDOFF.md), and available test reports, `docs/RELEASE_EVIDENCE.md` and `docs/REVIEW_HANDOFF.md`. Record missing evidence as unknown. Verify the handoff against the files and Git state.
4. Identify the next unfinished acceptance criterion and check who owns it. For concurrent edits use separate branches and worktrees. Coordinate the base revision, files and integration owner. Never overwrite another agent's edits or recreate work just because it is absent from your branch.

## Development and verification

- Preserve working behavior and established conventions. Diagnose reported defects against the code, reproduce them when possible, and add regression coverage. Avoid preference-driven rewrites, speculative infrastructure and unnecessary dependencies.
- Keep wardrobe storage, availability checks and deterministic recommendation logic on Android. Keep provider credentials behind the Java gateway. Follow the specification's consent, data minimization, deletion and offline requirements. Keep unverified calendar integration disabled.
- Run relevant automated tests before and after a functional change. From the repository root, use `(cd android && ./gradlew :app:testDebugUnitTest :app:lintDebug)` and `(cd backend && ./mvnw test)` as applicable. With an attached test device, use `(cd android && ./gradlew :app:connectedDebugAndroidTest)`. Verify tasks against the current wrappers and modules. Record results separately after execution.
- Record the revision, working-tree changes, environment, exact commands, exit codes, test counts and report paths. Distinguish failures, skipped checks, blocked checks and checks never run. A successful build alone proves no user journey. Repeat affected checks after fixes and integration.
- Keep the acceptance checklist current. Record decisions and rationale in the ADR, release evidence in `docs/RELEASE_EVIDENCE.md`, and independent findings and their disposition in `docs/REVIEW_HANDOFF.md`. Identify self-review explicitly. Keep credentials and personal data out of all evidence.
- Keep work local unless the owner authorizes a specific GitHub push. Do not publish, deploy, incur charges, use real personal data or sign a release without the applicable owner authorization. Report blockers precisely and continue independent work.

## Before transferring responsibility

Update [docs/HANDOFF.md](docs/HANDOFF.md) in the branch being handed over. Include the date, branch and base revision, uncommitted work, completed scope, files modified, decisions, test commands and results, known defects, unresolved blockers and next recommended task. Include reproduction steps and relevant evidence paths. Explain how pending work will reach the receiving checkout. Check the final diff. Claim readiness only when the evidence supports every applicable gate.

## Local implementation conventions

Keep the Android closet local. Use stable IDs and Engine for every suggestion. Update both string resources and test parity. Never store production secrets, deploy, push, sign releases or collect personal data without explicit permission. Run the README checks, update docs/RELEASE_EVIDENCE.md and flag any unexecuted gates.
