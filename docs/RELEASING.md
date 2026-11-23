# Releasing

Releases are automated with GitHub Actions. Pushing a version tag builds one signed bundle and publishes it twice: to Google Play **internal testing** and to a GitHub Release.

## Release checklist

1. Make sure `main` is green (the **Android CI** workflow).
2. Bump `appVersionCode` (and the version name if needed) in `app/build.gradle.kts`. The code must be higher than every build already uploaded to Play.
3. Write release notes (see the `kidovid-release-notes` skill).
4. Commit and push to `main`.
5. Tag the commit as `v<versionCode>` and push the tag:

   ```bash
   git tag v21
   git push origin v21
   ```

The tag name **must** match the version code, otherwise the GitHub Release job fails on purpose.

## What runs on a tag

| Workflow | File | Result |
|---|---|---|
| Deploy to Google Play | `deploy-google-play.yml` | Builds and signs `prodRelease`, uploads the `.aab` and `mapping.txt` to the **internal** track. |
| GitHub Release | `release.yml` | Builds signed APK and AAB, creates a GitHub Release with generated notes and the files attached. |

Both reuse the secrets in the GitHub environment `google-play`.

## Manual deploy

Run **Deploy to Google Play** from the Actions tab (workflow dispatch). Choose the track, `internal` or `closed` (mapped to Google Play's `alpha`), and the status, `completed` or `draft`. The workflow never publishes to production or open testing.

## Required secrets

Create a GitHub environment named `google-play` with:

- `ANDROID_KEYSTORE_BASE64`: the upload keystore encoded as Base64.
- `ANDROID_KEYSTORE_PASSWORD`: the keystore password.
- `ANDROID_KEY_ALIAS`: the upload-key alias.
- `ANDROID_KEY_PASSWORD`: the upload-key password.
- `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`: the full service-account JSON key.

On Windows PowerShell, encode the keystore with:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload-keystore.jks"))
```

Set a secret from a file without printing it:

```bash
gh secret set GOOGLE_PLAY_SERVICE_ACCOUNT_JSON --env google-play < key.json
```

## One-time Google Play setup

1. Create a Google Cloud project, enable the **Google Play Android Developer API**, and create a service account with a JSON key.
2. In Play Console, open **Users and permissions**, invite the service account email, and grant it access to the app with **Release apps to testing tracks** only.
3. The app must already exist in Play Console, and the first release usually has to be uploaded by hand.

## Promoting to production

The pipeline only reaches internal testing. To release to everyone, promote the release in Play Console (Testing → Internal testing → Promote release → Production) and add the release notes.

## Troubleshooting

- **`Unexpected token ... is not valid JSON` at upload:** `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` does not contain the key file contents. Set it again from the downloaded `.json` file.
- **Version code already used:** bump `appVersionCode` and tag a new version. A pushed tag is never reused.
- **"No debug symbols" warning in Play Console:** harmless. The only native library comes from AndroidX and ships without symbols.
- **Permission errors right after inviting the service account:** wait a while and rerun the failed job.
