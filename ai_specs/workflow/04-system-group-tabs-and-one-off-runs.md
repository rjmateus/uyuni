# Step 4: system/group tabs and one-off runs

Read `00-spec.md` first. Depends on: steps 1 to 3.

## Goal
Let users start a workflow once on a system, a group, or a selection, and see the
results. After this step the PoC is complete.

## Deliverables

### Entry points (all call the same `WorkflowManager` methods)
1. System > States > new "Workflow" tab. ACL same as the States tab (including the Salt
   entitlement) plus the flag. Shows a workflow picker, an optional earliest execution
   time, a confirmation panel, and that system's run history.
2. System group > equivalent tab. ACL follows the group States/recurring pattern plus
   the flag. Shows the same plus the groups' member runs.
3. "Run" action on the Workflow page with a target picker for systems, groups or the
   current System Set Manager selection.

### Confirmation page
- Shows the resolved minions and the systems that will be skipped (not a Salt minion,
  or already running this workflow). Nothing is scheduled until the user confirms.

### Manager and endpoints
- Reuse `startRun` from step 2. Add a manager method that previews a target resolution
  without scheduling, used by the confirmation page.
- JSON endpoints: preview, run, per-system run list. Flag-gated (403 when off).
- Permissions: running needs permission over the target systems; run lists follow
  system visibility.

## Acceptance criteria
1. From a system tab, a workflow with a success then reboot path runs end to end in a
   test fixture and the history shows each step.
2. From a group tab, N members produce N independent runs; one failing member does not
   affect others.
3. The SSM selection target works from the Workflow page.
4. Skipped systems and the reason are shown before confirmation and in the result.
5. With the flag off none of the tabs or endpoints are reachable.

## Tests
- JUnit on the manager preview/run for each target type and the skip reasons.
- Jest for the tab: picker, confirmation panel, history rendering.

## Out of scope
Recurring integration, XML-RPC, cancelling in-flight actions.

## Checks before finishing
Navigation entries in the nav XML follow existing ACL syntax; lint/tsc/tests as in
step 3; changelog fragment.
