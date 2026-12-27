# Antigravity workflow

## Workspace setup
1. Extract the project into `D:\Layan_Dev_Items\BondLink`.
2. Open the folder in Google Antigravity.
3. Ensure `AGENTS.md` is at the workspace root.
4. Ask the agent to read the project docs before making changes.
5. Work in small tasks and build after each task.

## Recommended agent loop
For every feature:
1. Ask Antigravity to inspect existing code and list relevant files.
2. Ask for a short implementation plan.
3. Approve the plan before edits.
4. Ask it to implement only that feature.
5. Ask it to run Gradle/Rust tests and build.
6. Review diffs and test on the phone.
7. Update docs and commit to Git.

## Rules for autonomous changes
- Do not let the agent rewrite the whole project in one prompt.
- Do not let it add a default VPN route prematurely.
- Do not accept claims like “bonding complete” without packet-level evidence from both paths.
- Require the exact commands and results for each test.
- Keep a rollback point before changes to VPN lifecycle, packet parsing, crypto, routing or firewall.

## Git checkpoints
```powershell
git init
git add .
git commit -m "Initial BondLink specifications"
```
After each verified milestone:
```powershell
git status
git diff
git add .
git commit -m "Implement network path monitoring"
```
