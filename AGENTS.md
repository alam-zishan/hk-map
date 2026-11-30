# HK Map

## Device setup

Follow [agent-setup.md](agent-setup.md) to set up and verify HK Map on an AYN Thor over ADB.

## Worktree workflow

1. Keep the primary checkout on `main` as the baseline for known-good builds.
2. Before editing, check `git status --short --branch` and `git worktree list`.
3. Create or reuse a linked worktree on a task branch.
   For a new task, run `git worktree add -b <task-branch> <path-outside-primary-checkout> main` from the primary checkout.
4. Make changes, build, and test in the task worktree.
   Verify that the task branch contains only changes for the task before integration.
5. Keep experiments on their task branches until they are ready for the requested integration workflow.
   Preserve pending changes and worktrees from other tasks.
