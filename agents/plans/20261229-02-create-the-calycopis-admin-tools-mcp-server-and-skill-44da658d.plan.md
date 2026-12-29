<!-- 44da658d-d425-4b9b-a60c-2dd41e45f428 -->
---
todos:
  - id: "bootstrap"
    content: "Create the repository layout, agent infrastructure, package metadata and CI skeleton"
    status: pending
  - id: "readonly"
    content: "Implement configuration, authentication, the read-only tools and their tests"
    status: pending
  - id: "writes"
    content: "Add the opt-in write tools and their tests"
    status: pending
  - id: "skill"
    content: "Write the admin SKILL.md and reference.md"
    status: pending
  - id: "tests"
    content: "Add unit, protocol and gated integration tests"
    status: pending
  - id: "ci"
    content: "Add the build, test and Nexus publish workflow"
    status: pending
  - id: "deliver"
    content: "Run the integration check and open the first pull request"
    status: pending
isProject: false
---
# Plan: Create the Calycopis-admin-tools MCP server and skill

Date: 2026-12-29
Scope: `Calycopis-admin-tools` — a standalone MCP server and agent skill for the Calycopis-broker admin API. No broker, schema, generated client, public broker API or demo changes. This plan is staged in `Calycopis-broker` until the target repository exists.

## Goal

Create a Python package, MCP server and skill that let an agent inspect and,
when explicitly enabled, administer the Calycopis-broker compute and storage
admin resources.

Success means:

 * the repository follows the Calycopis fork/PR and agent-tooling conventions;
 * `calycopis-admin-tools` starts a stdio MCP server that maps all 29 admin
   operations, with a read-only default and an explicitly enabled write mode;
 * the server uses `calycopis_adminapi_client` and the generated `AdminClient`,
   requires an `ADMIN` identity and handles the admin allocation-creation `303`;
 * the skill requires read-first inspection and explicit user confirmation for
   every create, update and delete, and never prints credentials;
 * unit tests, an MCP protocol test and a gated integration check pass, and the
   Python wheel and CI workflow build;
 * the README and skill document configuration, the read-only default and the
   write-tool opt-in.

## Context

 * The target repository does not exist yet. The maintainer will create the
   upstream repository, fork and clone and restart the DSH container with the
   clone mounted; see **Repository setup** below. The agent must not attempt to
   create the GitHub repository with the current token.
 * `Calycopis-adminapi` defines the Calycopis-specific `/admin` interface. It
   has 29 operations across identity creation, compute and storage pools,
   allocations and policies. The admin API is not part of the IVOA
   ExecutionBroker standard and must remain a separate skill from
   `Calycopis-broker-tools`.
 * The generated Python client is `calycopis_adminapi_client`; its `AdminClient`
   wrapper adds Basic or bearer authentication and follows the `303` allocation
   creation response. The generated base-class models for updates and policy
   creation require `from_dict()` to select concrete discriminator variants.
 * The broker enforces the `ADMIN` authority. The admin tools therefore need a
   privileged identity; the skill must treat write tools as high-impact even
   though the server itself is only an API client.
 * The admin API supports JSON and YAML, but the generated Python client is
   JSON-only. The tools use JSON.
 * There is no code generation in this project and no `config.yaml`.
   `pyproject.toml` is the source of the package version and exact client
   dependency pin.

## Repository setup

The maintainer must do the following before implementation starts:

 1. Create `uksrc/Calycopis-admin-tools` as a public repository with a minimal
    README so that the default `main` branch exists.
 2. Create a fork under `Zarquan` and a local clone at the agreed path, then
    add the `uksrc` remote. The plan recommends the names and paths in the
    staging plan, but it only relies on `origin` being the fork and `uksrc`
    being the upstream.
 3. Mount the clone in the DSH container and export the corresponding code
    variable, then restart the container.
 4. Make the UKSRC Nexus repository credentials available to GitHub Actions as
    `UKSRC_REPO_USERNAME` and `UKSRC_REPO_PASSWORD`; they are needed to install
    the generated client and publish the wheel.
 5. Confirm the clone is clean, the `origin` and `uksrc` remotes are correct,
    and the plan has been copied into the new repository as its first plan for
    2026-12-29.

## Design

### Package and repository layout

The Python distribution is `calycopis_admin_tools` and the console script is
`calycopis-admin-tools`. It requires Python 3.11 or later. The initial version
is `0.1.0.dev0`. The dependency pin is
`calycopis_adminapi_client==1.0.0.dev0`, updated only in an explicit
dependency-change PR. The MCP framework is the current stable FastMCP release,
pinned in `pyproject.toml`.

The repository contains:

 * `AGENTS.md`, `README.md`, `LICENSE` (GPL-3.0), `CONTRIBUTING.md` and
   `CODE_OF_CONDUCT.md`;
 * `agents/rules/`, `agents/hooks/commit-msg`, `agents/git-identity.env`,
   `agents/plans/` and `agents/skills/calycopis-admin/`;
 * `bin/agent-commit`, `bin/setup-agent-git` and `bin/gh`;
 * `src/calycopis_admin_tools/`, `tests/` and `.github/workflows/`;
 * `pyproject.toml` and `.gitignore`.

The agent rules, hooks and git tooling are copied from the current
`Calycopis-broker`/Acsala baseline. The repository's `AGENTS.md` records the
fork/PR workflow, the MCP server and skill purpose, the read-only default and
the client-version pin. The skill files are repository artifacts, not wheel
contents. No container image is part of the initial scope. The README will show
a stdio MCP client configuration and note that DSH can connect through a
configuration-only MCP bundle, with credentials supplied through the client's
secret or loader mechanism.

### MCP server

The server runs over stdio and handles one broker per process. It is
read-only by default. The 12 read tools are:

| Resource | Tools |
|---|---|
| Compute pools | `admin_list_compute_pools`, `admin_get_compute_pool` |
| Compute allocations | `admin_list_compute_allocations`, `admin_get_compute_allocation` |
| Compute policies | `admin_list_compute_policies`, `admin_get_compute_policy` |
| Storage pools | `admin_list_storage_pools`, `admin_get_storage_pool` |
| Storage allocations | `admin_list_storage_allocations`, `admin_get_storage_allocation` |
| Storage policies | `admin_list_storage_policies`, `admin_get_storage_policy` |

The allocation and policy list tools take the parent `pool_uuid`; the get tools
take the resource UUID. The read tools are always available.

When `CALYCOPIS_ADMIN_ALLOW_WRITES` is explicitly true, 17 additional tools are
registered:

| Resource | Tools |
|---|---|
| Identity | `admin_create_identity` |
| Compute pools | `admin_create_compute_pool`, `admin_update_compute_pool` |
| Compute allocations | `admin_create_compute_allocation`, `admin_update_compute_allocation`, `admin_delete_compute_allocation` |
| Compute policies | `admin_create_compute_policy`, `admin_update_compute_policy`, `admin_delete_compute_policy` |
| Storage pools | `admin_create_storage_pool`, `admin_update_storage_pool` |
| Storage allocations | `admin_create_storage_allocation`, `admin_update_storage_allocation`, `admin_delete_storage_allocation` |
| Storage policies | `admin_create_storage_policy`, `admin_update_storage_policy`, `admin_delete_storage_policy` |

Write tools are absent, not merely failing, when the flag is off. Tool
annotations mark read tools as read-only and write tools as non-read-only, with
delete operations marked destructive. Input bodies are JSON objects converted
through the appropriate generated `from_dict()` method; update endpoints use
`AdminUpdate.from_dict`, policy creation uses the compute or storage policy
create dispatcher, and the other create operations use their concrete create
models. Path identifiers are typed UUIDs. The server uses `AdminClient`,
including its `create_compute_allocation` and `create_storage_allocation`
helpers for the `303` responses.

### Configuration and errors

The broker base URL uses the shared `CALYCOPIS_BROKER_URL` variable, so one
deployment setting can configure both MCP servers. Admin authentication is
exactly one of:

 * `CALYCOPIS_ADMIN_USERNAME` and either `CALYCOPIS_ADMIN_PASSWORD` or its
   `CALYCOPIS_ADMIN_PASSWORD_FILE` sibling; or
 * `CALYCOPIS_ADMIN_BEARER_TOKEN` or its
   `CALYCOPIS_ADMIN_BEARER_TOKEN_FILE` sibling.

Setting both modes, or both the direct and file form of a secret, is a
configuration error. Write mode is enabled only by an explicit true value of
`CALYCOPIS_ADMIN_ALLOW_WRITES`; unset, false and other values leave the server
read-only. The entry point validates configuration at startup without making a
network call. The configured identity must have the `ADMIN` authority; the
server does not attempt to elevate it.

Generated client and API exceptions, Pydantic/`from_dict()` validation errors,
and transport failures become MCP tool errors with status, type, title, detail
and messages where available. The server does not include stack traces,
authorization headers or secrets in results or logs. Credentials are never
logged, and tool output never echoes authorization headers.

## Implementation stages

 1. **Bootstrap the repository.** Add the baseline files, agent rules/tooling,
    plan, `pyproject.toml`, package skeleton, pytest configuration and CI
    skeleton. Verify the clone's remotes and `main` branch.
 2. **Configuration and read-only tools.** Add environment/file configuration,
    Basic and bearer authentication, a reusable client factory and error
    mapping. Add the 12 read tools and their tests. Add the FastMCP server and
    protocol test.
 3. **Write tools.** Add the 17 write tools behind the explicit opt-in, with
    annotations, request-body conversion, update-kind dispatch, deletion
    results and the `303` allocation-create handling. Test both server modes.
 4. **Skill and documentation.** Write `agents/skills/calycopis-admin/SKILL.md`
    and `reference.md`, update the README with installation, MCP client
    configuration, the read-only default and the write opt-in, and add the
    DSH-compatible skill frontmatter. The skill requires read-first inspection
    and explicit user confirmation for every write. It must not suggest bulk
    changes or delete resources without a clear request.
 5. **Tests and CI.** Add the skill/tool consistency check, wheel build and the
    Nexus publishing workflow. Add a gated integration test against a running
    broker; it must not run in CI without an explicitly supplied broker and
    admin credentials.
 6. **Deliver the first PR.** Run the unit and protocol tests, build the wheel
    and perform the integration check against the available broker. Open the
    PR from the fork branch to `uksrc/Calycopis-admin-tools`.

## Tests and acceptance

 * Unit tests cover the read-only and write-enabled tool sets, strict flag
   parsing, Basic and bearer authentication, both file-secret variants,
   missing/conflicting configuration, problem-details mapping, update-union
   conversion, policy-kind dispatch, allocation `303` handling, deletion
   results, secret redaction and tool annotations.
 * A FastMCP client lists the tools and invokes at least one read tool through
   the protocol against a local fake HTTP broker.
 * The skill's documented tool names are checked against the registered tools.
 * The integration check lists the pools, creates a temporary compute identity
   or pool as appropriate, exercises an allocation and policy create/update/
   delete cycle, re-reads the results and removes all temporary resources. It
   uses an `ADMIN` identity supplied through the environment.
 * The project is complete when the read-only default and write-enabled modes
   both pass, the wheel and CI workflow build, and the README and skill
   describe the real tool contracts and the risks of write mode.

## Risks and open items

 * The admin API is privileged and Calycopis-specific. The read-only default and
   the explicit write flag are the server-side controls; the skill's
   confirmation step is an agent-behaviour control and does not replace
   restricting who can configure the server.
 * The generated client pin is a pre-release version. A client bump may change
   generated model names, update kinds or API signatures; it needs its own
   reviewed change and test run.
 * The admin API has no identity list/select operation in this scope; there is
   no read tool for identities. Identity creation is a write tool and is gated
   with the others.
 * A live-broker integration suite is not available in CI initially. The
   documented integration procedure and its result are part of the first
   delivery.
 * Publishing requires the Nexus credentials in the new repository. Until they
   are configured, the wheel can be built and tested but not published.

## Status

status: implemented
details: Implemented in `Calycopis-admin-tools`; the canonical target [plan](https://github.com/uksrc/Calycopis-admin-tools/blob/main/agents/plans/20261229-02-create-the-calycopis-admin-tools-mcp-server-and-skill-44da658d.plan.md) records the full implementation. The implementation is [`2f41b52`](https://github.com/uksrc/Calycopis-admin-tools/commit/2f41b52), with plan updates in [`1c6d8ed`](https://github.com/uksrc/Calycopis-admin-tools/commit/1c6d8ed) and [`206fe4c`](https://github.com/uksrc/Calycopis-admin-tools/commit/206fe4c), merged as [PR #1](https://github.com/uksrc/Calycopis-admin-tools/pull/1) in [`16eefa9`](https://github.com/uksrc/Calycopis-admin-tools/commit/16eefa9); the plan-status update was merged via [PR #2](https://github.com/uksrc/Calycopis-admin-tools/pull/2) in [`c072d98`](https://github.com/uksrc/Calycopis-admin-tools/commit/c072d98). Unit and protocol tests passed (50 passed, 1 skipped), the Actions secrets were confirmed, and the [publish job](https://github.com/uksrc/Calycopis-admin-tools/actions/runs/52526863470/job/162510815485) published [`calycopis_admin_tools-0.1.0.dev0-py3-none-any.whl`](https://repo.dev.uksrc.org/repository/localpypi/packages/calycopis-admin-tools/0.1.0.dev0/calycopis_admin_tools-0.1.0.dev0-py3-none-any.whl). The adminapi delete-operation feature request remains open as [uksrc/Calycopis-adminapi#8](https://github.com/uksrc/Calycopis-adminapi/issues/8).

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-29T06:13:03",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-29T06:42:34",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 2,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-29T13:21:00",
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
