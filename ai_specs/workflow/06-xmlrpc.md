# Step 6: XML-RPC API (planned, build after the PoC)

Read `00-spec.md` first. Depends on: steps 1 to 5.

## Goal
Expose workflows through XML-RPC as one more thin entry point to the same
`WorkflowManager`. No behavior may live in the handlers.

## Deliverables
- New XML-RPC namespace `workflow` with handlers for: list, get, create, update, delete
  definitions; start a run on systems or a group; list and get runs; cancel a run.
- A serializer for the workflow, step and run objects, following the existing recurring
  action serializer pattern.
- Handlers only translate arguments and the session user, call the manager, and map
  exceptions to the existing XML-RPC fault types (invalid arguments, no such object,
  permission). Same validation, same errors as the JSON endpoints.
- Flag-gated: every call fails with a clear fault when `java.workflow_enabled` is off.
- API documentation updated through the existing handler documentation mechanism.

## Acceptance criteria
1. Each handler produces the same result as the corresponding manager call.
2. Permission and validation failures match the JSON endpoints.
3. All calls fail when the flag is off.

## Tests
JUnit on the handlers with the existing XML-RPC test base. Test mapping and faults only;
the behavior is already covered by manager tests.

## Out of scope
`spacecmd` commands, any new behavior not available through the manager.

## Notes
If step 1 to 5 needed manager changes for XML-RPC (for example plain-object returns),
make them there, not in the handlers.
