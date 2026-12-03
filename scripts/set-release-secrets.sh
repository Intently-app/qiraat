#!/usr/bin/env bash
# Loads the release secrets into the GitHub "release" environment of Intently-app/qiraat from files on this
# Mac, so no value is typed, printed or kept in shell history. Re-run it to rotate a key. See docs/RELEASING.md.
#
#   scripts/set-release-secrets.sh                # Android and iOS
#   scripts/set-release-secrets.sh android|ios    # one platform
#
# Reads:
#   keystore.properties                 storeFile, storePassword, keyAlias, keyPassword (the Play upload key)
#   PLAY_JSON (default: the newest ~/Downloads/think-fast-62678-*.json whose client_email is qiraat-release@…)
#   ASC_KEY_ID (default VT7D328V64), ASC_ISSUER_ID, and ~/.appstoreconnect/private_keys/AuthKey_<ASC_KEY_ID>.p8
set -euo pipefail

cd "$(dirname "$0")/.."
REPO=Intently-app/qiraat
ENVIRONMENT=release
WHAT="${1:-all}"

put() { # name, value on stdin
	gh secret set "$1" --repo "$REPO" --env "$ENVIRONMENT" >/dev/null
	echo "set $1"
}
prop() { sed -n "s/^$1=//p" keystore.properties | head -1; }

if [ "$WHAT" = all ] || [ "$WHAT" = android ]; then
	[ -f keystore.properties ] || { echo "error: keystore.properties not found (see keystore.properties.example)" >&2; exit 1; }
	store="$(prop storeFile)"
	[ -f "$store" ] || { echo "error: storeFile $store does not exist" >&2; exit 1; }
	base64 -i "$store" | tr -d '\n' | put QIRAAT_UPLOAD_KEYSTORE_BASE64
	prop storePassword | tr -d '\n' | put QIRAAT_UPLOAD_STORE_PASSWORD
	prop keyAlias | tr -d '\n' | put QIRAAT_UPLOAD_KEY_ALIAS
	prop keyPassword | tr -d '\n' | put QIRAAT_UPLOAD_KEY_PASSWORD

	json="${PLAY_JSON:-}"
	if [ -z "$json" ]; then
		while IFS= read -r f; do
			if python3 -c 'import json,sys; sys.exit(0 if json.load(open(sys.argv[1])).get("client_email","").startswith("qiraat-release@") else 1)' "$f"; then
				json="$f"; break
			fi
		done < <(find "$HOME/Downloads" -maxdepth 1 -name 'think-fast-62678-*.json' -print0 2>/dev/null | xargs -0 ls -t 2>/dev/null)
	fi
	if [ -n "$json" ] && [ -f "$json" ]; then
		put PLAY_SERVICE_ACCOUNT_JSON < "$json"
		echo "  from $json: delete that file once the release works (Google keeps no copy, so keep one in your password manager if you want a backup)"
	else
		echo "skipped PLAY_SERVICE_ACCOUNT_JSON: create a JSON key for qiraat-release (Cloud console, project Think Fast) or set PLAY_JSON=/path/key.json" >&2
	fi
fi

if [ "$WHAT" = all ] || [ "$WHAT" = ios ]; then
	key_id="${ASC_KEY_ID:-VT7D328V64}"
	issuer="${ASC_ISSUER_ID:-563c5b73-f4ac-4004-ad91-241bf12fb081}"
	p8="${ASC_KEY_PATH:-$HOME/.appstoreconnect/private_keys/AuthKey_$key_id.p8}"
	[ -f "$p8" ] || { echo "error: $p8 not found" >&2; exit 1; }
	printf '%s' "$key_id" | put ASC_KEY_ID
	printf '%s' "$issuer" | put ASC_ISSUER_ID
	base64 -i "$p8" | tr -d '\n' | put ASC_KEY_P8_BASE64
fi

gh secret list --repo "$REPO" --env "$ENVIRONMENT"
