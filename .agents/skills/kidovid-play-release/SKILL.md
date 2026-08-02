---
name: kidovid-play-release
description: Prepare, validate, or deploy KidoVid Android App Bundles to Google Play internal testing or closed testing through GitHub Actions. Use for version bumps, signing configuration, Play service-account setup, deployment workflow changes, release troubleshooting, or an explicitly requested testing-track upload. Never deploy or expand the workflow to open testing or production.
---

# KidoVid Play Release

Ship a signed `prodRelease` bundle only to the repository's allowed Google Play testing tracks.

## Enforce the release boundary

- Allow only `internal` and `closed` user-facing targets. The workflow maps `closed` to Google Play's `alpha` track.
- Never add or select `beta`, open testing, production, rollout, or production promotion.
- Require an explicit user request before dispatching a workflow or otherwise uploading to Google Play. Preparing or reviewing code does not authorize a deployment.
- Never print, decode for inspection, commit, or echo secret values. Refer only to secret names.

## Prepare the release

1. Inspect the worktree, `app/build.gradle.kts`, `.github/workflows/deploy-google-play.yml`, and recent version history. Preserve unrelated changes.
2. Confirm `applicationId` remains `com.kidovid.offlinevideoplayer` for `prod` and that the release uses the `prodRelease` bundle.
3. For a new Play upload, choose a `versionCode` greater than every previously uploaded artifact and update the project version name consistently. If the highest Play version is unknown, ask for it rather than guessing.
4. Confirm the GitHub `google-play` environment contains these secret names:
   - `ANDROID_KEYSTORE_BASE64`
   - `ANDROID_KEYSTORE_PASSWORD`
   - `ANDROID_KEY_ALIAS`
   - `ANDROID_KEY_PASSWORD`
   - `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`
5. Keep signing values environment-driven. The service account must be invited in Play Console and have release access only to the intended app and testing tracks.

## Validate the workflow

- Keep `workflow_dispatch` choices constrained to `internal` and `closed` and retain the explicit allow-list mapping.
- Keep minimal GitHub token permissions, deployment concurrency, secret presence checks, and a pinned upload action.
- Build and test before upload with `testDevDebugUnitTest bundleProdRelease`. Include the mapping file for the minified release.
- Verify the AAB path, package name, selected status, and track mapping before any dispatch.
- Do not work around missing secrets by placing credentials in Gradle properties, workflow YAML, artifacts, logs, or repository files.

## Deploy and report

1. If the user explicitly requests deployment, confirm the requested target is `internal` or `closed` and dispatch the existing workflow with the requested `completed` or `draft` status.
2. Monitor the run through build, signing, and upload. Diagnose failures from logs while redacting secret-derived content.
3. Report the version code and name, target track, release status, workflow run URL or identifier, and final result.
4. If Play rejects the bundle, stop and report the exact non-secret error. Do not switch tracks or weaken safeguards as a workaround.
5. Commit or push preparation changes only when the user asks.
