# Module release operations

[Agent release console](https://github.com/Tyr-Development/Tyr-Progression/issues/24) (local issue 24, native issue ID 6815737036). This is the one canonical local operating procedure. Shared contract: [module dispatch](https://github.com/Tyr-Development/Tyr-Development-Standards/blob/main/docs/module-dispatch.md) and [module releases](https://github.com/Tyr-Development/Tyr-Development-Standards/blob/main/docs/module-releases.md).

When the owner asks to prepare/stage a release, the responsible agent performs the engineering mechanics: resolve current main, committed `mod_version`, the newest exact-main push or trusted workflow-dispatch run (require success; never fall back from a newer failure) of `module-ci.yml`, standing distribution clearance and actual rights delta, release enablement, main-only `tyr-release`, immutable releases and unused version. Existing approved distribution scope carries forward; unresolved new rights require owner decision. Do not ask the owner to relay CI or click Actions when the console is available.

Post one authenticated owner-context comment to this console:

```text
/tyr stage <40-hex-main-SHA> <version> <main-CI-run-ID>
```

The stage command verifies the actual issue/owner/comment, exact source and CI, unique request receipt and downstream run; it can build a draft only, never publish. An explicit owner stage request is required; installing this infrastructure is not an unsolicited release request. `/tyr check <SHA> <version> <run-ID>` supplies read-only diagnosis when useful. Do not replay uncertain writes or rerun a stage job: reconcile the actual matching run, version and receipt first. Direct owner UI/gh dispatch is fallback, not the normal agent route.

Follow the exact downstream `Tyr release stage <SHA> <comment-ID>` run through completion. Independently verify the draft/tag/source/tree, JAR, `release-manifest.json`, `SHA256SUMS` and actual asset digests; give the owner the draft URL and single Publish action. Publication after ordinary stage remains manual. Verify the published immutable versioned artifact before any consumer dependency handoff. No automatic version bump or gameplay/pack build.

Module CI source/evidence pin `36e5713e7b2de10575a1bc8d4064c3e01ddba1be`; shared release and bridge wrapper pin `4f2a7005d9355e1c9454a782ab583351a95b3b01` (trusted inner tooling `892dfec1a206f4591fc9a7d128b14e87705f00e9`); trusted release evidence verifies the complete full main lane and does not accept lightweight receipts. Preserve native mod ID, Gradle version, exact product dependency locks and required contexts. The caller grants only job-local bridge actions/contents write and issues read; default token remains read-only. No PAT or cross-repository secret. Settings readbacks belong in [repository settings](repository-settings.md). Release source changes do not authorize runtime acceptance or destructive ref cleanup.

## One authorization for a development release

[Standards #63](https://github.com/Tyr-Development/Tyr-Development-Standards/issues/63) permits an additional mode on console #24 only after reviewed shared integration and local adoption. Verify the protected main branch, immutable releases, main-only environment, approved workflow pins and release enablement. Confirm repository ID 1479767572 and compare the exact candidate with [standing clearance #10](https://github.com/Tyr-Development/Tyr-Progression/issues/10) and the reviewed 0.1.4-dev notice baseline. Record the source and art rights delta in the existing ledger. Stop on new or unclear rights. Do not use this route for a stable release, a draft-only request or a used version.

On an explicit owner request covering publication of this development release, resolve the unused committed version and newest successful full main CI run and attempt. Verify the authorized content is included. The release writer may issue the single command on the owner's behalf without a second Publish click.

```text
/tyr publish-dev <40-hex-main-SHA> <X.Y.Z-dev> <main-CI-run-ID> <attempt> rights-unchanged
```

Follow the matched first-attempt run through its separate public verification job. The draft creation, one publication and fresh download verification all use the same grant. Editing or deleting the command or closing the console revokes a pending grant before final authorization. The 30-minute window applies through publication. Never replay uncertain dispatch, build or publication. Use [read-only recovery](https://github.com/Tyr-Development/Tyr-Development-Standards/blob/main/docs/module-releases.md#single-authorization-for-development-prereleases-63) if interrupted. Record the immutable release URL, source and tree, CI and release runs, exact JAR hash, rights evidence and remaining gameplay checks. No implicit TMM pin update or pack build authority follows.
