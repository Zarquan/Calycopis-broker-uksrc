<!-- 8feb3761-c02f-40cb-827e-5890c1cae9c2 -->
---
todos:
  - id: "readme"
    content: "Document the state-test profile and configuration requirements in a README under tests/python/states"
    status: completed
  - id: "results"
    content: "Record the 2026-12-27 verification runs and results in the README"
    status: completed
  - id: "deliver"
    content: "Commit, push, open the pull request, and close issue #274 with a link to the README"
    status: pending
isProject: false
---
# Plan: Document the state test configuration and last run

Date: 2026-12-28
Scope: `Calycopis-broker` — document the profile, race and expiry requirements of the `tests/python/states` suite and record its last verification. No test, broker or API behaviour changes.
Issue: #274 — the failing state tests were a test-invocation and configuration issue.
Branch: `20261228-zrq-states-readme`.

## Goal

Make the state-test requirements discoverable to anyone running the suite, and
record the conditions and results of the latest verification.

Success means:

 * `tests/python/states/README.md` states that the suite is not part of the
   normal integration test run or CI;
 * it describes the prerequisites, the per-file profile and extra
   configuration requirements, and the common testing-delay, one-slot compute,
   normal-compute and short-expiry settings;
 * it records the 2026-12-27 verification runs and results;
 * the pull request adds the README and the plan, and the issue #274 closing
   comment links to the README.

## Context

 * The root cause of #274 was running all state tests against a mock-profile
   broker. The docker-profile run of the non-mock state files reproduces the
   recorded baseline of 18 passed and 9 skipped, and all nine tests that failed
   in #274 pass under that profile.
 * The mock-only and session-expiry tests pass under the mock profile with a
   short session expiry timeout. The race tests pass under their documented
   one-slot compute and testing-delay configuration; the storage atomicity
   tests need the testing delay with normal compute capacity rather than the
   one-slot compute pool.
 * The state suite is not part of CI. Its per-file requirements were previously
   recorded only in the test docstrings, the plans and the notes. The README
   consolidates them for the next run.
 * This is a documentation change. No source, schema, test logic or
   configuration file changes.

## Changes

 * Add `tests/python/states/README.md` with:
   * the notice that the suite is separate from the normal integration run and
     CI, the direct database access and the deployment prerequisites;
   * a per-file table of platform and additional configuration requirements;
   * the common testing-delay, one-slot compute, normal-compute and short-expiry
     settings;
   * a final "Last verified run" section recording the 2026-12-27 commands,
     conditions and results.
 * Add this plan document.

## Verification

 * Check the README table against the test module docstrings and the recorded
   2026-12-27 runs.
 * Confirm the README has its licence and AIMetrics header, and that the file
   ends with the last-run section.
 * Do not rerun the broker or Python suites for this documentation-only change;
   the README records the verification already performed for #274.

## Status

status: implemented
details: Added the README in commit
  [`9445b810`](https://github.com/Zarquan/Calycopis-broker-uksrc/commit/9445b810dca954d2a8713ac29c4181b6e1574f4c)
  and opened as [PR #276](https://github.com/uksrc/Calycopis-broker/pull/276).
  Issue #274 was closed with a comment linking the README. No tests were rerun
  for this documentation-only change.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-28T14:23:36",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-28T14:25:26",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 2,
      "units": "%"
      }
    }
  ]
```
