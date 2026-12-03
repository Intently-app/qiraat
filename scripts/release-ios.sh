#!/usr/bin/env bash
# Archives the iOS app in Release and uploads it to App Store Connect (TestFlight).
# The same script runs locally and in .github/workflows/release.yml. See docs/RELEASING.md.
#
# Version: qiraat.versionName -> CFBundleShortVersionString, qiraat.versionCode -> CFBundleVersion,
# both read from gradle.properties, the one version source for Android and iOS.
#
# Signing: automatic, through an App Store Connect API key (Xcode creates or downloads the
# distribution certificate and profile itself). Needs:
#   ASC_KEY_ID      the key's ID
#   ASC_ISSUER_ID   the issuer ID shown above the keys list in App Store Connect
#   ASC_KEY_PATH    path to AuthKey_<ASC_KEY_ID>.p8
# Optional: UPLOAD=0 exports an .ipa into build/ios/export instead of uploading.
set -euo pipefail

cd "$(dirname "$0")/.."

for name in ASC_KEY_ID ASC_ISSUER_ID ASC_KEY_PATH; do
	if [ -z "${!name:-}" ]; then
		echo "error: $name is not set (see docs/RELEASING.md)" >&2
		exit 1
	fi
done
[ -f "$ASC_KEY_PATH" ] || { echo "error: ASC_KEY_PATH $ASC_KEY_PATH does not exist" >&2; exit 1; }

prop() { sed -n "s/^$1=//p" gradle.properties | tr -d '[:space:]'; }
VERSION_NAME="$(prop 'qiraat\.versionName')"
VERSION_CODE="$(prop 'qiraat\.versionCode')"
[ -n "$VERSION_NAME" ] && [ -n "$VERSION_CODE" ] || { echo "error: version not found in gradle.properties" >&2; exit 1; }

TEAM_ID="$(sed -n 's/.*DEVELOPMENT_TEAM = \([A-Z0-9]*\);.*/\1/p' iosApp/Qiraat.xcodeproj/project.pbxproj | head -1)"
OUT=build/ios
ARCHIVE="$OUT/Qiraat.xcarchive"
UPLOAD="${UPLOAD:-1}"
rm -rf "$OUT" && mkdir -p "$OUT"

AUTH=(
	-allowProvisioningUpdates
	-authenticationKeyPath "$ASC_KEY_PATH"
	-authenticationKeyID "$ASC_KEY_ID"
	-authenticationKeyIssuerID "$ASC_ISSUER_ID"
)

echo "Archiving Qira'at $VERSION_NAME ($VERSION_CODE) for team $TEAM_ID"
xcodebuild archive \
	-project iosApp/Qiraat.xcodeproj \
	-scheme Qiraat \
	-configuration Release \
	-destination 'generic/platform=iOS' \
	-archivePath "$ARCHIVE" \
	MARKETING_VERSION="$VERSION_NAME" \
	CURRENT_PROJECT_VERSION="$VERSION_CODE" \
	"${AUTH[@]}" >"$OUT/archive.log" 2>&1 || {
	grep -E 'error:' "$OUT/archive.log" | head -40 >&2
	echo "error: archive failed, full log in $OUT/archive.log" >&2
	exit 1
}
grep -E '^\*\* ' "$OUT/archive.log" || true

DESTINATION=upload
[ "$UPLOAD" = 1 ] || DESTINATION="export"
cat > "$OUT/ExportOptions.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
	<key>method</key>
	<string>app-store-connect</string>
	<key>destination</key>
	<string>$DESTINATION</string>
	<key>signingStyle</key>
	<string>automatic</string>
	<key>teamID</key>
	<string>$TEAM_ID</string>
	<key>manageAppVersionAndBuildNumber</key>
	<false/>
	<key>uploadSymbols</key>
	<true/>
</dict>
</plist>
PLIST

echo "Exporting ($DESTINATION)"
xcodebuild -exportArchive \
	-archivePath "$ARCHIVE" \
	-exportOptionsPlist "$OUT/ExportOptions.plist" \
	-exportPath "$OUT/export" \
	"${AUTH[@]}" >"$OUT/export.log" 2>&1 || {
	grep -E 'error' "$OUT/export.log" | head -40 >&2
	echo "error: export failed, full log in $OUT/export.log" >&2
	exit 1
}
grep -E '^\*\* |Upload succeeded|Uploaded' "$OUT/export.log" || true

if [ "$UPLOAD" = 1 ]; then
	echo "Uploaded Qira'at $VERSION_NAME ($VERSION_CODE). It shows in TestFlight once Apple finishes processing."
else
	echo "Exported to $OUT/export"
fi
