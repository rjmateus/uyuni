# Step 3: feature flag, menu and workflow editor

Read `00-spec.md` first. Depends on: steps 1 and 2.

## Goal
Add the global flag, the "Workflow" menu, and pages to list, create, edit and delete
workflows and to view runs.

## Deliverables

### Global flag
- New `rhn.conf` boolean `java.workflow_enabled`, default `false`, read through the
  central config defaults.
- A new nav ACL function for it (follow the existing ACL handler pattern). Expose the
  flag to the page templates through the existing model so React can read it.
- Document the key next to other config keys.

### Menu
- New top-level "Workflow" item placed after "Schedule", visible only when the flag is
  on and the user is authorized. Children: "Workflows" and "Runs".

### Controller (thin wrapper over `WorkflowManager`)
- Page routes for the list/editor and the runs views, and JSON endpoints under the
  workflows API prefix: list, get, create, update, delete, list runs (with filters),
  cancel run, list the pickable states (reuse the existing states endpoint and filter
  out `reboot` and `rebootifneeded`).
- All routes and endpoints return 403 when the flag is off. Definition changes require
  org admin.

### React
- Workflows list with search, create, edit, delete (delete shows the referencing
  schedules when blocked).
- Editor: nested, indented list of step cards. Each card has the step kind selector
  (Custom state or Reboot only; no Highstate), kind options and three slots, "On success", "On failure" and "Always", each with
  "Add step". Enforce in the UI: either Always or the success/failure pair, 20 steps,
  depth 10, state steps need at least one state. Custom state card reuses the existing
  states picker with the transactional checkbox and its hint text. Reboot card has the
  "only if needed" checkbox. Test-mode checkbox on state steps.
- Runs view: table with system, workflow, start, status, path of steps taken, links
  to the underlying actions; per-workflow filter; cancel button.
- Error messages from the server are shown as-is (they are already generic).

## Acceptance criteria
1. With the flag off: no menu item, pages and endpoints return 403.
2. With the flag on: a workflow with nested steps can be created, saved, reopened and
   deleted; an empty workflow can be saved.
3. The editor refuses every invalid structure listed above before submit and the server
   still validates.
4. Runs created by tests/earlier steps appear in the Runs view with the path taken.

## Tests
- JUnit for the controller's authorization and flag behavior only.
- Jest for the editor through visible behavior: add/remove steps, slot rules, caps,
  no Highstate kind offered, picker excludes reboot states, transactional checkbox, validation messages. Prior art:
  the recurring actions Jest test.

## Out of scope
System/group tabs, run-from-UI, recurring integration, XML-RPC.

## Checks before finishing
`npm run lint`, `npm run tsc`, focused `npm run test -- <pattern>`; do not edit or
commit the built web assets; changelog fragment for the visible feature.
