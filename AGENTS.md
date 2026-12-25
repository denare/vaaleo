# VaaLeo engineering agreement

Codex, Gemini and any successor can own architecture, implementation, debugging, testing, review and release preparation. Keep enough evidence in the repository for another engineer to take over without chat history. Continue autonomously through the closed-beta acceptance criteria within the assigned scope and the owner's authorization.

## Mandatory Context, Token and Quota Management

All current and future VaaLeo agents must apply this policy before acting on every prompt. Reuse instructions already in context while current. Maximize engineering value per token while completing the required work.

### 1. Context recovery

On a fresh thread, read AGENTS.md, [docs/HANDOFF.md](docs/HANDOFF.md) and `git status --short --branch`. Treat the repository as authoritative over conversation history. Verify handoff claims against Git and relevant files. Recover gaps incrementally. Read other documents only as needed for the assignment. Never load the whole repository into context or repeatedly inspect unchanged files.

### 2. Task scoping

Divide large projects into independently executable milestones. Complete one coherent milestone at a time using the smallest necessary set of files. Avoid unrelated refactoring, speculative improvements and unnecessary exploration. Expand scope only for a demonstrated requirement within owner authorization.

### 3. Tool execution

Prefer `rg` and targeted line ranges to directory dumps or full large files. Batch independent searches and commands where practical. Wait for running work without excessive polling. Avoid calls when the answer is available. Repeat a command only after a relevant change in inputs, environment, process state or verification requirements.

### 4. Output management

Keep output concise. Start with `git diff --stat` and targeted diffs before requesting full diffs. Redirect long build and test logs to ignored local files, protect sensitive data and inspect summaries, errors and relevant excerpts. Avoid printing generated files, binaries or dependency trees. Capture screenshots only for relevant visual verification. Preserve necessary debugging and verification evidence.

### 5. Testing efficiency

Use targeted tests during implementation. Reuse evidence only for unchanged scope where inputs and environment remain valid and fresh execution is not required. Run broader regressions after integration and at milestone acceptance. Minor documentation or isolated cosmetic edits alone do not trigger a full application suite. Always run mandatory acceptance, security and regression checks when due. Record commands, exit codes and results without pasting long logs into chat.

### 6. Multi-agent coordination

Default to one implementation agent. Use another agent for independent review at milestone boundaries. Follow product specification §12 for implementation review, including its self-review fallback when unavailable. Mark independent review pending in that case. Never duplicate implementation assignments. Parallelize only genuinely independent work. Transfer state through docs/HANDOFF.md instead of copying conversations. Avoid repeated review of unchanged work.

### 7. Model and reasoning selection

Where supported, use low effort for documentation, simple edits, configuration and routine tasks, medium for ordinary implementation and debugging, and high only for complex architecture, data integrity, security, concurrency or difficult defects. Avoid defaulting to the most expensive setting. Disable unrelated MCP servers and unnecessary integrations for the session when practical and authorized.

### 8. Session lifecycle

Prefer fresh threads for independent milestones. Avoid inheriting lengthy history when repository documentation suffices. Recommend context compaction for oversized active threads when supported. Before closing a milestone or transferring responsibility, update the concise handoff as specified below. Archive historical detail instead of continually appending it.

### 9. Communication efficiency

Skip long introductions, requirement restatements, command-by-command narration and copies of repository code. Report meaningful progress, decisions and blockers. Focus final responses on completed changes, tests, outstanding issues and next steps.

### 10. Anti-loop protection

After two failed attempts with essentially the same approach, reassess the cause before retrying. Avoid blind retries. Consult authoritative documentation only as needed. Preserve completed work when blocked and ask the owner only when progress genuinely requires unavailable information, permissions or credentials.

### 11. Quality protection

Efficiency never justifies incomplete implementation, fabricated results, skipped mandatory security checks, compromised data integrity, weaker privacy protections or unverified production readiness.

## Before changing anything

1. Apply the context and scope rules above. Consult relevant sections of the owner's [product specification](docs/PRODUCT_SPEC.txt), including §§9–13 for testing, review and delivery. Keep the original brief intact. Record later product decisions and justified deviations in `docs/ADR.md`.
2. Inspect relevant staged, unstaged and untracked changes. Use `git diff --cached --stat` and focused diffs. For concurrent work, integration or uncertain provenance, check `git worktree list` and `git log -5 --oneline` to locate the latest implementation. Uncommitted edits stay in their original checkout.
3. Consult docs/IMPLEMENTATION_PLAN.md, docs/ADR.md, docs/THREAT_MODEL.md, test reports, docs/RELEASE_EVIDENCE.md and docs/REVIEW_HANDOFF.md as relevant. Record missing required evidence as unknown.
4. Identify the next unfinished acceptance criterion in scope and check who owns it. For concurrent edits use separate branches and worktrees. Coordinate the base revision, files and integration owner. Never overwrite another agent's edits or recreate work just because it is absent from your branch.

## Development and verification

- Preserve working behavior and established conventions. Diagnose reported defects against the code, reproduce them when possible, and add regression coverage. Avoid preference-driven rewrites, speculative infrastructure and unnecessary dependencies.
- Keep wardrobe storage, availability checks and deterministic recommendation logic on Android. Keep provider credentials behind the Java gateway. Follow the specification's consent, data minimization, deletion and offline requirements. Keep unverified calendar integration disabled.
- Run relevant automated tests before and after a functional change. From the repository root, use `(cd android && ./gradlew :app:testDebugUnitTest :app:lintDebug)` and `(cd backend && ./mvnw test)` as applicable. With an attached test device, use `(cd android && ./gradlew :app:connectedDebugAndroidTest)`. Verify tasks against the current wrappers and modules. Record results separately after execution.
- Record the revision, working-tree changes, environment, exact commands, exit codes, test counts and report paths. Distinguish failures, skipped checks, blocked checks and checks never run. A successful build alone proves no user journey. Repeat affected checks after fixes and integration.
- Keep the acceptance checklist current. Record decisions and rationale in the ADR, release evidence in `docs/RELEASE_EVIDENCE.md`, and independent findings and their disposition in `docs/REVIEW_HANDOFF.md`. Identify self-review explicitly. Keep credentials and personal data out of all evidence.
- Keep work local unless the owner authorizes a specific GitHub push. Do not publish, deploy, incur charges, use real personal data or sign a release without the applicable owner authorization. Report blockers precisely and continue independent work.

## Before milestone completion or transfer

Update [docs/HANDOFF.md](docs/HANDOFF.md) in the branch being handed over. Include the date, branch, current and base revisions, uncommitted work, completed scope, files modified, decisions, test commands and results, known defects, unresolved blockers and exact next task. Include reproduction steps and relevant evidence paths. Explain how pending work will reach the receiving checkout. Check the final diff. Claim readiness only when the evidence supports every applicable gate.

## Local implementation conventions

Keep the Android closet local. Use stable IDs and Engine for every suggestion. For string changes, update both language resources and test parity. Never store production secrets, deploy, push, sign releases or collect personal data without explicit permission. At integration and acceptance, run applicable README checks, update docs/RELEASE_EVIDENCE.md and flag any unexecuted gates.
