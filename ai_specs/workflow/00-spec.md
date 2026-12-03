# Workflow: execute chained actions on systems (master spec)

Source requirements: `ai_specs/actions_workflow.md`, `ai_specs/UI_print.png`.
Implementation steps (do them in order, each file is self-contained):

1. `01-schema-and-model.md`
2. `02-engine.md`
3. `03-menu-and-editor.md`
4. `04-system-group-tabs-and-one-off-runs.md`
5. `05-recurring-integration.md`
6. `06-xmlrpc.md`

Stopping after step 4 still gives a usable PoC.

## Test seams (please confirm or correct)

Highest seams, fewest possible:

1. **Workflow manager** (Java): the single entry point that every channel
   (JSON controllers, XML-RPC, Taskomatic recurring job) calls. It takes a
   `User` and returns plain domain objects. Tested with DB-backed JUnit.
2. **Action-completion handler** (Java): the engine's only entry point,
   called when a `ServerAction` reaches a final state. Tested with DB-backed
   JUnit by completing/failing real `ServerAction` fixtures.
3. **Editor component** (React): tested with Jest through user-visible
   behavior only.

No new seams below these. Do not test private helpers or table layout directly.

## Problem Statement

Administrators can apply Salt states to systems, once or on a recurring
schedule, but each recurring action is a single, independent apply. There is no
way to say "apply these states, and if that works reboot, and if it fails run
this cleanup". Operators emulate this by hand-timing several recurring actions
or by watching runs and reacting. This is error-prone, cannot be reused across
systems and groups, and cannot be automated end to end, especially around
reboots on transactional systems.

## Solution

A new **Workflow** feature, enabled by a global server flag. Users define
reusable workflows: a tree of steps. Each step schedules one action on a
system (apply highstate, apply custom states, or reboot). When the action
finishes, the result decides which child step runs next: on success, on
failure, or always. Workflows can be started once on a system, a group or a
selection of systems, or attached to recurring actions at system, group and
organization level. Every system gets its own independent run with a visible
history.

## User Stories

1. As an org admin, I want a "Workflow" main menu item, so that I can manage workflows in one place.
2. As an org admin, I want to create a workflow with a unique name and a description, so that I can identify and reuse it.
3. As an org admin, I want to save a workflow with no steps, so that I can build it in several sessions.
4. As an org admin, I want a clear "name already in use" error that does not reveal other organizations' workflows, so that I can pick another name safely.
5. As an org admin, I want to add a Highstate step, so that I can apply the full highstate as part of a workflow.
6. As an org admin, I want to add a Custom state step using the same states picker as recurring actions, so that I can choose exactly which states run.
7. As an org admin, I want `reboot` and `rebootifneeded` removed from the Custom state picker, so that reboot is always an explicit step.
8. As an org admin, I want a dedicated Reboot step with an "only if needed" option, so that I can reboot unconditionally or only when required.
9. As an org admin, I want to set test mode per state step, so that I can dry-run part of a workflow.
10. As an org admin, I want a "Use transactional update" checkbox on Custom state steps, so that I control whether states run inside the transaction on transactional systems.
11. As an org admin, I want a hint explaining that the transactional option only affects transactional systems and which states still run live, so that I am not surprised.
12. As an org admin, I want each step to have an "On success", "On failure" and "Always" slot, so that I model what happens next.
13. As an org admin, I want a step to accept either an "Always" child or the success/failure pair, so that the flow stays a simple tree.
14. As an org admin, I want the editor to be a nested, indented list of step cards with an "Add step" button, so that the structure is easy to read.
15. As an org admin, I want the editor to reject a state step with no states selected, so that I do not save a meaningless step.
16. As an org admin, I want the editor to stop me from exceeding 20 steps or a depth of 10, so that workflows stay manageable.
17. As an org admin, I want to edit a workflow, so that I can improve it over time.
18. As an org admin, I want runs already in flight to keep using the definition they started with, so that an edit never changes a running execution.
19. As an org admin, I want the next run to use the latest definition, so that edits take effect without extra steps.
20. As an org admin, I want to delete a workflow that no schedule uses, so that I can clean up.
21. As an org admin, I want deletion blocked while a recurring schedule references the workflow, and to see which schedules reference it, so that I do not break automation.
22. As a system administrator, I want to run a workflow once on a system from its States > Workflow tab, so that I can execute it on demand.
23. As a system group administrator, I want the same tab on a system group, so that I can run a workflow on every member.
24. As an org admin, I want a "Run" action on the Workflow page with a target picker for systems, groups or the current System Set Manager selection, so that I can start a workflow from where I manage it.
25. As an operator, I want an optional earliest execution time when running a workflow, so that I can run it later.
26. As an operator, I want a confirmation page listing the resolved minions and the systems that will be skipped because they are not Salt minions, so that I know exactly what will happen.
27. As an operator, I want a group target expanded at scheduling time into one independent run per member, so that one system's failure does not affect the others.
28. As an operator, I want running an empty workflow to finish immediately as a successful no-op, so that incomplete workflows do not cause errors.
29. As an operator, I want each step's action to appear in the normal Schedule pages, so that I can use the tools I already know.
30. As an operator, I want a step to advance only when its action reaches a final state, so that the next step never starts on a half-finished system.
31. As an operator, I want a Reboot step to count as finished only after the system is back up, so that following steps run on a booted system.
32. As an operator, I want "Reboot if needed" to succeed without rebooting when no reboot is needed, so that workflows stay generic.
33. As an operator, I want a Highstate step on a transactional system to count as successful once its changes are applied and a reboot is pending, so that a following Reboot step can run and the workflow can be fully automated.
34. As an operator, I want a failure of the live phase after that reboot to be recorded as "failed after reboot" on the run, so that late failures are not hidden.
35. As an operator, I want a Custom state step with post-reboot work to keep waiting visibly, so that I understand why the run is not moving.
36. As an operator, I want a failed step with no matching child to end the run as failed, so that nothing runs on a broken system.
37. As an operator, I want any failed step to make the whole run failed even if an "On failure" step handled it, so that failures are never hidden by cleanup.
38. As an operator, I want "On failure" and "Always" steps to still run after a failure, so that cleanup happens.
39. As an operator, I want branches that are not taken to never be scheduled, so that I only see what actually ran.
40. As an operator, I want a Runs view with system, start time, overall status and the path of steps taken, with links to the underlying actions, so that I can follow and troubleshoot a run.
41. As an operator, I want a run history per workflow and per system, so that I can answer "what happened on this system".
42. As an operator, I want to cancel a run, which stops further steps from being scheduled and leaves the in-flight action alone, so that I can stop a workflow that is going wrong.
43. As an org admin, I want to attach a workflow to a recurring action at system level, so that a system runs it regularly.
44. As an org admin, I want the same at system group level and organization level, so that I can apply a standard maintenance flow broadly.
45. As an org admin, I want workflow schedules to appear in the existing recurring actions lists and forms, so that I manage all schedules in one place.
46. As an operator, I want a recurring schedule that fires while the same workflow is still running on a system to skip that system and log it, so that runs never overlap.
47. As an org admin, I want group and organization schedules to resolve their member systems at fire time, so that new systems are covered automatically.
48. As a server administrator, I want a global flag `java.workflow_enabled` (default off), so that I can expose the feature to everyone at once.
49. As a server administrator, I want turning the flag off to hide the UI and entry points but leave existing data and recurring schedules running, so that automation does not silently stop.
50. As an integrator, I want an XML-RPC API for workflows built on the same manager layer, so that I can automate definition and runs.
51. As a security-minded admin, I want only org admins to create, edit or delete workflow definitions, and run visibility to follow system visibility, so that access matches existing rules.
52. As a maintainer, I want workflow tables separate from recurring-action tables, so that the two concepts can evolve independently.
53. As a maintainer, I want the step kind modeled so a Playbook or Hardware refresh kind can be added later without touching existing tables or the engine, so that the design stays extensible.

## Implementation Decisions

### Concepts
- **Workflow**: named, per-organization, globally unique name, description, a tree of steps (possibly empty).
- **Step**: has a kind and at most one parent trigger. Children attach under a trigger: success, failure, always. A step has either an always child or the success/failure pair.
- **Run**: one execution of a workflow on one Salt minion, created with a JSON snapshot of the definition at start.
- **Run step**: the record of a step actually scheduled in a run, linking to the scheduled action and its result.

### Step kinds
- Highstate (test mode).
- Custom state (list of internal states and config channels using the existing state-reference model, test mode, "use transactional update"). `reboot` and `rebootifneeded` are excluded from the pickable list.
- Reboot (with an "only if needed" flag).
- A kind discriminator column with per-kind detail tables. Playbook and Hardware refresh are later kinds.

### Execution
- State steps run exactly as recurring actions run today. Reuse the existing apply-states scheduling and the existing transactional handling unchanged.
- Reboot steps reuse the existing reboot action. "Only if needed" counts as success when no reboot is needed. "Needed" means either rule succeeds: the existing `rebootifneeded` check, or a pending snapshot recorded in the transactional action history. If either says reboot, reboot; if neither does, the step succeeds without rebooting. How rule 1 is evaluated from Java is settled in step 2 after reading the code.
- The engine is event-driven from `ServerAction` completion. The scheduled action is linked to its run step in a table.
- A step resolves only on a final action state, with one exception: a Highstate step on a transactional minion whose action is picked up and whose transactional history shows a pending reboot counts as success. If the live phase later fails, record "failed after reboot" on the run step and the run, with no retroactive branching. This exception applies to Highstate only.
- Overall run result: failed if any step failed, even when an "On failure" child handled it. "On failure" and "Always" children still run. A step with no child for its result ends the run.
- Cancelling a run stops scheduling further steps, marks the run cancelled and leaves the in-flight action alone.
- No overlapping runs: if a run of the same workflow is active on a system, a new trigger for that system is skipped and logged.
- Targets are Salt minions only. Group, organization and set targets expand into per-minion runs at the moment of scheduling.
- Runs use their snapshot; no versioning or version pinning.

### Validation
- Name non-empty and unique across the whole system, with a generic error message.
- At most 20 steps and depth 10.
- State step needs at least one state or Highstate kind. Empty workflow is allowed and runs as an immediate success.
- Workflow referenced by a recurring schedule cannot be deleted (database foreign key without cascade, plus a friendly error listing the schedules).

### Schema
- New tables for workflow definition, step, per-kind step detail, step-to-state references, run, and run step. Separate from every recurring-action table.
- One thin recurring child table linking a recurring action to a workflow, plus a new recurring action type value.
- Forward migration scripts under the schema upgrade "next" folder. Update individual source files, never the generated aggregate.

### Interfaces
- Manager layer (single source of behavior): create, update, delete, get, list workflows; validate; start runs for a list of targets with optional earliest time; resolve a target (system, group, organization, set) to minions; cancel run; list runs with filters. Takes a `User`, returns plain domain objects.
- JSON endpoints for the React pages under the workflows API prefix. Thin wrappers only.
- XML-RPC handlers (step 6) are further thin wrappers.
- Action-completion handler: the engine's single entry point.

### UI and permissions
- Global flag `java.workflow_enabled` (default false) read through the central config defaults. Exposed to nav via a new ACL function and to templates through the existing model. It gates the menu item, system and group tabs, routes, JSON/XML-RPC entry points and the recurring `WORKFLOW` option. It never gates the engine or data.
- New top-level menu item after "Schedule" with children "Workflows" and "Runs".
- System and group tabs use the States tab's ACL (plus the Salt entitlement on systems) and the flag.
- Definitions: org admin only. Runs: visible to anyone who can see the target systems.

## Testing Decisions

- A good test drives external behavior only: call the manager or the completion handler, then assert on returned objects, persisted run state and scheduled actions. Do not assert on SQL, private helpers or internal ordering.
- Manager and engine: DB-backed JUnit using the existing test fixtures and base test classes for actions, minions and users (prior art: the recurring-action manager tests and the transactional action manager tests).
- Engine scenarios to cover: success path, failure path, always path, no child for result, any-failure-fails-run, cancelled run, empty workflow, Reboot resolution after minion start, "only if needed" with no reboot required, transactional Highstate pending-reboot exception, late live-phase failure, overlap skip, snapshot isolation after edit, group expansion into independent runs.
- Validation: unique name, caps, empty state step, deletion blocked by a schedule.
- Editor: Jest tests with user-visible behavior only (prior art: the recurring actions Jest test). No snapshot tests of internals.
- Do not run acceptance tests locally; CI covers them.

## Out of Scope

- Playbook, SCAP and Hardware refresh step kinds.
- Per-step "reboot after" options; reboot is always its own step.
- Version pinning or versioned workflows.
- Parallel branches; traditional (non-Salt) clients.
- Cancelling the in-flight Salt action; notifications; run retention and cleanup.
- `spacecmd` commands.
- Fixing the existing recurring-action gap where `hardware.profileupdate` runs without its pre-step on transactional systems. Raise separately.
- A periodic recovery sweep for stuck runs (planned follow-up).

## Further Notes

- The per-user beta flag was considered and rejected in favor of a global flag, because workflows run unattended across many systems and every user must see the same thing.
- The Salt-side transactional module is outside this repo, so activation semantics of `transactional_update.apply` were not verified. Treat the pending-reboot record as the source of truth.
- Follow `AGENTS.md`: REUSE headers on new source files, changelog fragments for user-visible changes, smallest complete change, no edits to generated schema aggregates or built web assets.
