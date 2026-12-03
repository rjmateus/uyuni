# Step 2: run engine

Read `00-spec.md` first. Depends on: step 1.

## Goal
Start a run on a minion, schedule steps, and advance the run when each step's action
reaches a final state. No UI.

## Deliverables

### Starting runs
- `WorkflowManager.startRun(user, workflow, minions, earliest)` creates one
  independent run per minion with the JSON snapshot, then schedules the root step.
  - Empty workflow: run finishes immediately as `succeeded`.
  - Skip, with a log entry, any minion that already has an active run of the same
    workflow. Report skipped systems in the return value.
  - Non-minions are reported as skipped.
- Target resolution helpers (system, group, organization, set -> minions) live in the
  manager and snapshot membership at call time.

### Scheduling a step
- Highstate / Custom state: reuse the existing apply-states scheduling used by the
  recurring job, honoring test mode and "use transactional update". Do not change
  transactional behavior.
- Reboot: reuse the existing reboot action. For "only if needed", a reboot is
  needed if **either** rule says so; if neither does, the step succeeds without
  scheduling:
  1. The existing `rebootifneeded` check (the same logic the `rebootifneeded` state
     uses, including its per-OS conditions and the reboot-required information the
     server already tracks for the minion).
  2. A pending snapshot: the transactional action history shows a reboot required
     and pending for the minion (only applies to transactional minions).
  Evaluate both and reboot when at least one succeeds. Locate how rule 1 can be
  evaluated from Java by reading the code (the state itself is Salt-side); if it can
  only run on the minion, schedule the existing `rebootifneeded` state for that
  check and take its outcome, and keep rule 2 as a Java-side check made first.
- Store the action id on the run step.

### Completion handler (the engine's single entry point)
- Hook into the point where a `ServerAction` reaches a final state (near the Salt
  server action service result handling). Look up a run step by action id; ignore
  actions that do not belong to a workflow.
- Resolution rules:
  - Final `COMPLETED` -> step succeeded; `FAILED` -> step failed.
  - Reboot step: resolves on its final state, which happens after the minion is back.
  - Exception, Highstate only: a Highstate step on a transactional minion whose action
    is still picked up and whose transactional history shows a pending reboot counts
    as succeeded. When the action later reaches its final state and it failed, mark the
    run step `failed_after_reboot` and the run `failed`. Do not undo branches already
    taken. Custom state steps never get this exception.
- Next step: pick the child by trigger. `success` and `failure` per result; `always`
  regardless. No child -> run ends.
- Run result: `failed` if any step failed (including `failed_after_reboot`) even when
  a failure child ran; otherwise `succeeded`. Failure/always children still run.
- Branches not taken are never scheduled and have no run step rows.
- Persist transitions in the same transaction as the status update.

### Cancel
- `WorkflowManager.cancelRun(user, run)`: mark `cancelled`, schedule nothing further,
  leave the in-flight action untouched. A late completion of that action is recorded
  but does not schedule a child.

## Acceptance criteria
Every scenario listed under "Engine scenarios" in `00-spec.md` passes.

## Tests
DB-backed JUnit calling `WorkflowManager.startRun` and the completion handler with real
`ServerAction` fixtures moved to COMPLETED/FAILED/PICKED_UP. Prior art: recurring
action manager tests and transactional action manager tests (the latter for the
pending-reboot history setup).

## Out of scope
Recovery sweep for stuck runs, UI, endpoints, retention, notifications.

## Notes
- Do not run live Salt. Do not add timers; rely on the existing action timeout.
- Guard against the handler firing twice for one action (idempotent resolution).
