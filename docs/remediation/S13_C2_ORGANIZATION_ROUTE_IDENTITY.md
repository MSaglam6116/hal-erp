# S13-C2 — Organization Detail Route Identity

Finding: S13-C2  
Severity: Medium  
Status: remediated in current source

## Original race

`App.tsx` mounts stable route elements for `companies/:companyId` and `branches/:branchId`. React Router can therefore retain the same detail-page component when only the route parameter changes.

Before remediation, both detail pages started asynchronous requests without cancellation or a route-generation check and retained their previous entity state during navigation. A late response for entity A could consequently replace the state loaded for route B. Activation/deactivation used the retained `row.id`, and operating-mode save used the retained `branch.id`, so the UI could send a valid, authorized mutation for A while the URL identified B. Company branch-list state, branch company state, errors, busy state and confirmation dialogs also survived parameter changes until later work happened to replace them.

## Fix strategy

`RouteIdentityGuard` binds each load or mutation to both:

- the route ID that started it; and
- the current route generation.

Effect cleanup cancels the request token, and a response is committed only while its entity ID, starting route ID and generation all still match. The pages also derive their actionable row by requiring `row.id === current route parameter`, which makes prior state non-actionable immediately on the render that observes a new parameter, before the route-change effect runs.

On every company route change, the company row, branch list, error, confirmation and busy state are reset. On every branch route change, the branch row, parent-company state, error, confirmation and busy state are reset. Branch data and its dependent company data are committed together only after both remain current and the returned company is the branch's parent.

## Mutation identity

Company activation and branch activation use the current route parameter as the API target, after verifying that the displayed row has the same ID. `BranchOperatingModePanel` receives the authoritative route ID and uses the same guard before invoking the API and before accepting its response. A mutation response arriving after navigation is ignored.

The operating-mode panel is keyed by branch route ID. Its policy/default draft, busy state and error state are therefore recreated for a different branch; its synchronization effect also includes `branch.id` as an identity dependency. An old panel cannot save after the route guard has advanced.

No backend authorization, API endpoint or mutation payload behavior changed.

## Files changed

- `desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx`
- `desktop/src/renderer/features/definitions/routeIdentity.ts`
- `desktop/tests/organizationRouteIdentity.test.ts`
- `desktop/package.json`
- `docs/remediation/S13_C2_ORGANIZATION_ROUTE_IDENTITY.md`

## Tests

The focused test uses controllable promises to exercise the production route-identity guard with deliberately out-of-order company, branch and parent-company responses. It verifies that:

- company A cannot replace company B or B's branch list after navigation;
- activation uses company B and rejects a displayed company A identity;
- branch A's late parent-company response cannot replace branch B state;
- branch activation and operating-mode mutation use branch B only;
- a mutation response from the previous route is ignored;
- both pages clear entity-specific state and the operating-mode panel is keyed and synchronized by branch identity.

Executed:

`npm run test:organization-route-identity`

Result: 4 tests passed, 0 failures. The first invocation was blocked before test execution by a sandbox subprocess `EPERM`; the script was changed to the repository's established in-process Node test-runner mode and the focused suite passed.

`npm run typecheck`

Result: passed.

`npm run test:navigation`

Result: 5 tests passed, 0 failures.

## Migration and limitations

Migration added: none.

The repository does not currently include a browser DOM/React component test framework. The race is covered with deferred promises against the production guard plus source-wiring assertions for the actual detail components; a full browser-level navigation test was not added. No database, backend, provider or external service was used.

No other product finding was changed or marked resolved.
