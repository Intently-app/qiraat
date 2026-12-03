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
     (watch); iOS gets `versionCode` as its build number.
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

All secrets go in the repository's **`release` environment** (Settings → Environments → `release`), so only
the release workflow can read them. Restrict the environment's deployment tags to `v*`.

### Android

| Secret | Value |
|---|---|
| `QIRAAT_UPLOAD_KEYSTORE_BASE64` | `base64 -i qiraat-upload.jks` (the Play **upload** key, not the app signing key) |
| `QIRAAT_UPLOAD_STORE_PASSWORD` | keystore password |
| `QIRAAT_UPLOAD_KEY_ALIAS` | key alias (e.g. `upload`) |
| `QIRAAT_UPLOAD_KEY_PASSWORD` | key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | the JSON key of a Google Cloud service account invited in Play Console (Users and permissions) with *Release apps to testing tracks* on Qira'at. Add *Release to production* only if you want CI to promote later. |

Play needs the first bundle uploaded by hand in Play Console before the API accepts uploads. While the app
has never been published, Play only accepts draft releases: set the repository variable
`PLAY_RELEASE_STATUS` to `draft` until the first release is live, then delete it. The watch bundle needs the
Wear OS form factor added under Release → Advanced settings → Form factors.

### iOS

| Secret | Value |
|---|---|
| `ASC_KEY_ID` | the key ID from App Store Connect → Users and Access → Integrations → App Store Connect API |
| `ASC_ISSUER_ID` | the Issuer ID shown above that list |
| `ASC_KEY_P8_BASE64` | `base64 -i AuthKey_<ASC_KEY_ID>.p8` |

The key needs the **Admin** role: Xcode's automatic signing uses it to create the distribution certificate
and profile on the runner. The app record (bundle ID `dev.sadakat.qandeel.ios`, team `WS74Z7T525`) must exist
in App Store Connect before the first upload. `Info.plist` declares `ITSAppUsesNonExemptEncryption = false`
(the app only uses HTTPS), so builds don't wait on the export-compliance question.

Optional repository variables: `IOS_RUNNER` (JSON runner labels, e.g. `["self-hosted","macOS"]`; default
`macos-26`) and `XCODE_VERSION` (e.g. `26.1`; default: the newest stable Xcode on the runner).

### Releasing iOS from your Mac

```bash
ASC_KEY_ID=… ASC_ISSUER_ID=… ASC_KEY_PATH=~/keys/AuthKey_….p8 scripts/release-ios.sh
UPLOAD=0 ASC_KEY_ID=… ASC_ISSUER_ID=… ASC_KEY_PATH=… scripts/release-ios.sh   # .ipa in build/ios/export, no upload
```
