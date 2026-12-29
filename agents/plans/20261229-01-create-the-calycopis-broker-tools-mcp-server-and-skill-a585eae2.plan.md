<!-- a585eae2-ba68-45b5-9aed-f92bca6cf552 -->
---
todos:
  - id: "bootstrap"
    content: "Create the repository layout, agent infrastructure, package metadata and CI skeleton"
    status: pending
  - id: "client-server"
    content: "Implement configuration, authentication, the reusable client layer and the standard MCP operations"
    status: pending
  - id: "helpers"
    content: "Add the phase, wait and connector helper tools"
    status: pending
  - id: "skill"
    content: "Write the broker SKILL.md and reference.md"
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
# Plan: Create the Calycopis-broker-tools MCP server and skill

Date: 2026-12-29
Scope: `Calycopis-broker-tools` — a standalone MCP server and agent skill for the standard IVOA ExecutionBroker API. No broker, schema, generated client, admin API or demo changes. This plan is staged in `Calycopis-broker` until the target repository exists.

## Goal

Create a Python package and MCP server that exposes the standard IVOA
ExecutionBroker API to an agent, plus a `calycopis-broker` skill that tells the
agent how to use it safely.

Success means:

 * the repository follows the Calycopis fork/PR and agent-tooling conventions;
 * `calycopis-broker-tools` starts a stdio MCP server with the five standard
   broker operations and a small set of documented convenience helpers;
 * the server uses `calycopis_openapi_client`, configured for one broker and
   authenticated with Basic or bearer credentials from the environment or
   mounted secret files;
 * request and response bodies preserve the generated discriminator models;
 * the skill covers the offer, acceptance, monitoring and output workflows and
   requires user confirmation before accepting or directly executing work;
 * unit tests, an MCP protocol test and a gated integration check pass, and the
   Python wheel and CI workflow build;
 * the README documents installation, MCP client registration and skill
   installation, and the skill names match the registered tools.

## Context

 * The target repository does not exist yet. The maintainer will create the
   upstream repository, fork and clone and restart the DSH container with the
   clone mounted; see **Repository setup** below. The agent must not attempt to
   create the GitHub repository with the current token.
 * `Calycopis-openapi` publishes the Python client `calycopis_openapi_client`
   and its `ExecutionBrokerClient` wrapper. The standard API has five
   operations: `POST /requests`, `POST /direct`, `GET /offersets/{uuid}`,
   `GET /sessions/{uuid}` and `POST /sessions/{uuid}`.
 * The generated models are Pydantic models, but unions are represented by
   base classes with a custom `from_dict()` dispatcher. Tool arguments that
   used those base classes directly would silently lose the concrete
   discriminator fields. The server must accept JSON objects and call the
   generated `from_dict()` methods.
 * The broker's local identities use HTTP Basic authentication. The generated
   admin client also supports bearer tokens; the standard tools will accept
   either mode so that a deployment providing bearer tokens can use the same
   interface.
 * The existing `demo/` broker CLI and its `agents/skills/calycopis-broker`
   skill are a reference for the workflows and connector behaviour. The demo is
   out of scope and is not modified. The new skill supersedes the demo skill
   name and does not expose the demo's multi-broker profiles.
 * The admin API is a separate project and a separate skill. This server must
   not call `/admin` or depend on `calycopis_adminapi_client`.
 * There is no code generation in this project and no `config.yaml`.
   `pyproject.toml` is the source of the package version and exact client
   dependency pin.

## Repository setup

The maintainer must do the following before implementation starts:

 1. Create `uksrc/Calycopis-broker-tools` as a public repository with a minimal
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

The Python distribution is `calycopis_broker_tools` and the console script is
`calycopis-broker-tools`. It requires Python 3.11 or later. The initial version
is `0.1.0.dev0`. The dependency pin is
`calycopis_openapi_client==1.0.11.dev0`, updated only in an explicit
dependency-change PR. The MCP framework is the current stable FastMCP release,
pinned in `pyproject.toml`.

The repository contains:

 * `AGENTS.md`, `README.md`, `LICENSE` (GPL-3.0), `CONTRIBUTING.md` and
   `CODE_OF_CONDUCT.md`;
 * `agents/rules/`, `agents/hooks/commit-msg`, `agents/git-identity.env`,
   `agents/plans/` and `agents/skills/calycopis-broker/`;
 * `bin/agent-commit`, `bin/setup-agent-git` and `bin/gh`;
 * `src/calycopis_broker_tools/`, `tests/` and `.github/workflows/`;
 * `pyproject.toml` and `.gitignore`.

The agent rules, hooks and git tooling are copied from the current
`Calycopis-broker`/Acsala baseline. The repository's `AGENTS.md` records the
fork/PR workflow, the MCP server and skill purpose, and the client-version pin.
The skill files are repository artifacts, not wheel contents. No container image
is part of the initial scope. The README will show a stdio MCP client
configuration and note that DSH can connect through a configuration-only MCP
bundle, with credentials supplied through the client's secret or loader
mechanism.

### MCP server

The server runs over stdio and handles one broker per process. It exposes the
five standard operations:

| Tool | Behaviour |
|---|---|
| `broker_submit_execution` | `POST /requests` with a JSON `IvoaExecutionRequest`; follows `303` to the offer set and returns it. |
| `broker_direct_execute` | `POST /direct` with a JSON execution request; follows `303` to the created session and returns it. |
| `broker_get_offer_set` | `GET /offersets/{uuid}`. |
| `broker_get_session` | `GET /sessions/{uuid}`. |
| `broker_update_session` | `POST /sessions/{uuid}` with a JSON `IvoaAbstractUpdate`. |

It also exposes three convenience tools that use standard response data:

| Tool | Behaviour |
|---|---|
| `broker_set_session_phase` | Builds the `IvoaEnumValueUpdate` for `/phase` and returns the updated session. |
| `broker_wait_for_session` | Polls until a requested phase or the default terminal set (`COMPLETED`, `FAILED`, `CANCELLED`, `EXPIRED`, `REJECTED`) is reached, or a timeout expires. |
| `broker_read_connector` | Finds the standard stdout or stderr Docker connector, resolves its location against the broker URL, fetches it with the configured credentials and returns the text; a byte limit and truncation flag bound the result. |

The server does not include a multi-broker comparison model, a request builder,
image digest resolution or demo broker profiles. Tool annotations mark reads as
read-only and writes as non-read-only. Server instructions and tool
descriptions are concise; the skill carries the workflow guidance.

### Configuration and errors

`CALYCOPIS_BROKER_URL` is required. Authentication is exactly one of:

 * `CALYCOPIS_BROKER_USERNAME` and either `CALYCOPIS_BROKER_PASSWORD` or its
   `CALYCOPIS_BROKER_PASSWORD_FILE` sibling; or
 * `CALYCOPIS_BROKER_BEARER_TOKEN` or its
   `CALYCOPIS_BROKER_BEARER_TOKEN_FILE` sibling.

Setting both modes, or both the direct and file form of a secret, is a
configuration error. The entry point validates the URL and credentials at
startup without making a network call. A successful configuration creates no
network listener and logs no credentials.

Generated client and API exceptions, Pydantic/`from_dict()` validation errors,
and transport failures become MCP tool errors with status, type, title, detail
and messages where available. The server does not include stack traces,
authorization headers or secrets in results or logs. Request bodies are
validated through the generated model before the HTTP call.

## Implementation stages

 1. **Bootstrap the repository.** Add the baseline files, agent rules/tooling,
    plan, `pyproject.toml`, package skeleton, pytest configuration and CI
    skeleton. Verify the clone's remotes and `main` branch.
 2. **Client and server.** Add environment/file configuration, Basic and bearer
    authentication, a reusable client factory and error mapping. Add the
    FastMCP server, the five standard tools and request-body conversion. Add
    unit tests for redirect handling, validation and error mapping.
 3. **Helpers.** Add the phase, wait and connector tools with bounded output and
    tests for timeouts, unavailable connectors and truncation.
 4. **Skill and documentation.** Write `agents/skills/calycopis-broker/SKILL.md`
    and `reference.md`, update the README with installation, MCP client
    configuration and skill installation, and add the DSH-compatible skill
    frontmatter. The skill requires user confirmation before accepting an offer
    and before direct execution. It forbids blind retries after a write failure
    and explains offer expiry, session phases and connector output.
 5. **Tests and CI.** Add the FastMCP protocol test, skill/tool consistency
    check, wheel build and the Nexus publishing workflow. Add a gated
    integration test that uses a running mock-profile broker; it must not run in
    CI without an explicitly supplied broker.
 6. **Deliver the first PR.** Run the unit and protocol tests, build the wheel
    and perform the integration check against the available broker. Open the
    PR from the fork branch to `uksrc/Calycopis-broker-tools`.

## Tests and acceptance

 * Unit tests cover tool registration, both redirect paths, Basic and bearer
   authentication, both file-secret variants, missing/conflicting configuration,
   problem-details mapping, update-union conversion, wait/timeout behaviour,
   connector retrieval and secret redaction.
 * A FastMCP client lists the tools and invokes at least one read tool through
   the protocol against a local fake HTTP broker.
 * The skill's documented tool names are checked against the registered tools.
 * The integration check performs the offer workflow against a mock-profile
   broker: submit, inspect the offer set, set the offer phase to `ACCEPTED`,
   wait for a terminal phase and retrieve available connector output.
 * The project is complete when the tests, protocol check, wheel build and the
   documented MCP client configuration work, and the README and skill describe
   the real tool contracts.

## Future extensions

The client, configuration and error modules are intended to be a supported
library surface for other projects. Request builders are optional future work
within this project; low-level schema-derived constructors could be promoted to
`Calycopis-openapi` wrappers, while higher-level template or interactive
builders remain with the tools/workflow layer.

Multi-broker comparison and selection are intended for a separate project, for
example `Calycopis-broker-selection-tools`, with its own MCP server and skill.
It would depend on this project's library layer and the generated client. If
multi-broker comparison is prototyped earlier, it should be a separate entry
point and skill with a clear split point, not a change to the standard tool set.
These extensions do not change the initial scope.

## Risks and open items

 * The generated client pin is a pre-release version. A client bump may change
   generated model names or API signatures; it needs its own reviewed change
   and test run.
 * The new skill takes the `calycopis-broker` name used by the demo skill. The
   demo is out of scope; installations must not enable both skills with the same
   name.
 * A live-broker integration suite is not available in CI initially. The
   documented integration procedure and its result are part of the first
   delivery.
 * A broker may be unavailable or a session may still be processing; the tools
   map these to bounded errors, but the skill tells the agent when to retry
   reads and when not to retry writes.
 * Publishing requires the Nexus credentials in the new repository. Until they
   are configured, the wheel can be built and tested but not published.

## Status

status: implemented
details: Implemented in `Calycopis-broker-tools`; the canonical target [plan](https://github.com/uksrc/Calycopis-broker-tools/blob/main/agents/plans/20261229-01-create-the-calycopis-broker-tools-mcp-server-and-skill-a585eae2.plan.md) records the full implementation. The implementation commit is [`336d3cf`](https://github.com/uksrc/Calycopis-broker-tools/commit/336d3cf); it was merged in [`d071ada`](https://github.com/uksrc/Calycopis-broker-tools/commit/d071ada) via [PR #1](https://github.com/uksrc/Calycopis-broker-tools/pull/1), and the plan-status update was merged via [PR #2](https://github.com/uksrc/Calycopis-broker-tools/pull/2). Unit, protocol and live broker checks passed, the Actions secrets were confirmed, and the [publish job](https://github.com/uksrc/Calycopis-broker-tools/actions/runs/52473639530/job/162331523589) published [`calycopis_broker_tools-0.1.0.dev0-py3-none-any.whl`](https://repo.dev.uksrc.org/repository/localpypi/packages/calycopis-broker-tools/0.1.0.dev0/calycopis_broker_tools-0.1.0.dev0-py3-none-any.whl). The generated-client issue remains open as [uksrc/Calycopis-openapi#51](https://github.com/uksrc/Calycopis-openapi/issues/51).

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
