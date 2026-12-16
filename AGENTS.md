# HK Map

## Current features

Read [FEATURES.md](FEATURES.md) before editing. Update it in the same change every time you edit this project.
Keep behavior, limits, test evidence, relevant design notes and source links with symbols and line numbers current.
For maintenance changes, record the check performed. Separate device observations, automated tests and plans.
Keep game images, raw logs, route imports and saves out of Git.

## Device setup

Follow [agent-setup.md](agent-setup.md) to set up and verify the complete release ZIP over ADB. Test against the actual device and installed Eden package. Record host and hardware coverage separately. Keep signing material outside Git.

## Worktree workflow

1. Keep the primary checkout on `main` as the baseline for known-good builds.
2. Before editing, check `git status --short --branch` and `git worktree list`.
3. Create or reuse a linked worktree on a task branch.
   For a new task, run `git worktree add -b <task-branch> <path-outside-primary-checkout> main` from the primary checkout.
4. Make changes, build, and test in the task worktree.
   Verify that the task branch contains only changes for the task before integration.
5. Keep experiments on their task branches until they are ready for the requested integration workflow.
   Preserve pending changes and worktrees from other tasks.
