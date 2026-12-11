# Releasing

Releases are automated with GitHub Actions. Pushing a version tag builds one signed bundle and publishes it twice: to Google Play **internal testing** and to a GitHub Release.

## Release checklist

1. Make sure `main` is green (the **Android CI** workflow, which also builds the release variant).
2. Write the release notes in `distribution/whatsnew/` (`whatsnew-en-US`, `whatsnew-es-419`, `whatsnew-uk`, `whatsnew-ru-RU`, 500 characters each). See the `kidovid-release-notes` skill. Rename the `Coming next` section in `CHANGELOG.md` to the new version and date. After the tag builds, paste that section into the GitHub Release (`gh release edit v<number> --notes-file <file>`).
3. Commit and push to `main`.
4. Tag the commit with the **next build number** and push the tag:

   ```bash
   git tag v21
   git push origin v21
   ```

The tag number becomes the app's `versionCode` (and appears in the version name), so there is nothing to edit in `app/build.gradle.kts`. It must be higher than every build already uploaded to Play. A tag that is not `v<number>` fails the release on purpose.

## What runs on a tag

| Workflow | File | Result |
|---|---|---|
| Deploy to Google Play | `deploy-google-play.yml` | Builds and signs `prodRelease`, uploads the `.aab`, `mapping.txt` and the "What's new" text from `distribution/whatsnew/` to the **internal** track. |
| GitHub Release | `release.yml` | Builds signed APK and AAB, creates a GitHub Release with generated notes and the files attached. |

Both reuse the secrets in the GitHub environment `google-play`.

## Manual deploy

Run **Deploy to Google Play** from the Actions tab (workflow dispatch). A manual run uses the default `versionCode` in `app/build.gradle.kts`, so prefer tags. Choose the track, `internal` or `closed` (mapped to Google Play's `alpha`), and the status, `completed` or `draft`. The workflow never publishes to production or open testing.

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
- **Version code already used:** tag a higher number (for example `v22`). A pushed tag is never reused.
- **"No debug symbols" warning in Play Console:** harmless. The only native library comes from AndroidX and ships without symbols.
- **Permission errors right after inviting the service account:** wait a while and rerun the failed job.
