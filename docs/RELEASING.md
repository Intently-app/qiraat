# Releasing Qira'at

CI ([`ci.yml`](../.github/workflows/ci.yml)) checks every pull request and every merge to `main`: the
`quality` job (tests, screenshots, lint, coverage, debug and R8 release builds of phone and watch) and the
`ios` job (the app built for the simulator). Releases are the CD half,
[`release.yml`](../.github/workflows/release.yml), started by a tag:

| Job | What it does |
|---|---|
| Verify the tag | The tag is `v<qiraat.versionName>`, the commit is on `main`, and CI's `quality` and `ios` checks passed on it (they are not run again). |
| Play (phone + Wear OS) | Builds `:app` and `:wear` release bundles signed with the upload key, checks they are signed, and uploads the phone bundle to the `internal` track and the watch bundle to `wear:internal`, each with its R8 mapping. The bundles and mappings are kept as a run artifact for 90 days. |
| TestFlight | Runs [`scripts/release-ios.sh`](../scripts/release-ios.sh): archives the app in Release (the Xcode build phase links the Release Kotlin framework), signs it automatically with the App Store Connect API key and uploads it. |

Promoting a build (internal → closed/open testing → production, TestFlight → App Store review) is done by
hand in Play Console and App Store Connect.

## Cutting a release

1. In a PR, bump the version in `gradle.properties`, then merge it:
   - `qiraat.versionCode`: +1 for every upload. Play gets `versionCode × 10` (phone) and `versionCode × 10 + 1`
     (watch); iOS gets `versionCode` as its build number. `1` (Play 10 and 11) was uploaded by hand, so the
     first CI release is `2` or higher.
   - `qiraat.versionName`: the version people see, e.g. `1.0.1`. It is iOS's `CFBundleShortVersionString` too.
2. Once CI on `main` is green, tag that commit and push the tag:
   ```bash
   git switch main && git pull
   git tag v1.0.1 && git push origin v1.0.1
   ```
3. Watch the run under Actions → Release. If one store fails (the other has uploaded), fix the cause and use
   **Run workflow** on the same tag with only that platform. A version code can be uploaded only once per
   store: if the upload itself went through, bump `versionCode` and tag a new version instead.

## One-time setup (owner)

All secrets go in the repository's **`release` environment** (Settings → Environments → `release`, which only
`v*` tags can deploy to), so only the release workflow can read them. Load them all from files on your Mac
with `scripts/set-release-secrets.sh` (no value is typed or printed); run it again to rotate a key.

### Android

| Secret | Value |
|---|---|
| `QIRAAT_UPLOAD_KEYSTORE_BASE64` | `base64 -i qiraat-upload.jks` (the Play **upload** key, not the app signing key) |
| `QIRAAT_UPLOAD_STORE_PASSWORD` | keystore password |
| `QIRAAT_UPLOAD_KEY_ALIAS` | key alias (e.g. `upload`) |
| `QIRAAT_UPLOAD_KEY_PASSWORD` | key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | a JSON key of `qiraat-release@think-fast-62678.iam.gserviceaccount.com` (Google Cloud project *Think Fast* → IAM → Service accounts → Keys → Add key → JSON). |

`qiraat-release` exists only for this workflow: it has no Google Cloud roles, and in Play Console (developer
account *Intentment*, Users and permissions) it can only *release to testing tracks* of Qira'at
(`dev.sadakat.qandeel`), so a leaked key cannot touch the other apps or production. It is separate from
Respite's `respite-release` on purpose. Rotate it by adding a new key, updating the secret, then deleting the
old key.

The app already has releases on Play's testing tracks (phone 10 and watch 11 on internal and closed testing,
with the Wear OS form factor), so CI uploads are accepted as *completed* releases. `PLAY_RELEASE_STATUS`
(repository variable) can be set to `draft` to make CI only stage releases for review in Play Console.

If Play refuses an upload with "Changes cannot be sent for review automatically" (after a rejection, for example), set
the repository variable `PLAY_REVIEW_BY_HAND` to `true` and run the release again. The upload then waits in Play Console,
under *Publishing overview*, until you send it for review. Remove the variable afterwards: Play refuses the flag when it
isn't needed. A tag runs the workflow as it was at that tag, so this helps from the next tag on.

### iOS

| Secret | Value |
|---|---|
| `ASC_KEY_ID` | the key ID from App Store Connect → Users and Access → Integrations → App Store Connect API |
| `ASC_ISSUER_ID` | the Issuer ID shown above that list |
| `ASC_KEY_P8_BASE64` | `base64 -i AuthKey_<ASC_KEY_ID>.p8` |

The key needs the **Admin** role: Xcode's automatic signing uses it to create the distribution certificate
and profile on the runner. The team's Admin key *Pawse releases* (`VT7D328V64`, also used by Respite) is the
default in `scripts/set-release-secrets.sh`; App Store Connect keys are team-wide, so a separate key would only
make revoking easier. The app record (bundle ID `dev.sadakat.qandeel.ios`, team `WS74Z7T525`) must exist
in App Store Connect before the first upload. `Info.plist` declares `ITSAppUsesNonExemptEncryption = false`
(the app only uses HTTPS), so builds don't wait on the export-compliance question.

Optional repository variables: `IOS_RUNNER` (JSON runner labels, e.g. `["self-hosted","macOS"]`; default
`macos-26`) and `XCODE_VERSION` (e.g. `26.1`; default: the newest stable Xcode on the runner).

### Releasing iOS from your Mac

```bash
ASC_KEY_ID=… ASC_ISSUER_ID=… ASC_KEY_PATH=~/keys/AuthKey_….p8 scripts/release-ios.sh
UPLOAD=0 ASC_KEY_ID=… ASC_ISSUER_ID=… ASC_KEY_PATH=… scripts/release-ios.sh   # .ipa in build/ios/export, no upload
```
