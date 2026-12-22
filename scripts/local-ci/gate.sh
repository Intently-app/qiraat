#!/bin/bash
# Checks a pull request on this Mac and merges it when everything passes, without GitHub's machines.
#
#   scripts/local-ci/gate.sh <pr> [--dry-run]
#
# Refuses, before building anything, a PR that is from a fork, is a draft, doesn't target main, has no
# `auto:merge` label, names no issue (unless labelled `chore`), changes .github/, or closes an issue without the
# verifier's PASS for its head: a comment by the owner's account that starts "Verifier: PASS for <full sha>".
# Then it tests the head merged with main in a throwaway worktree (checks.sh), comments the results, sets the
# `local-ci` status that main's ruleset asks for, squash-merges that exact head and closes the issues it names.
#
# --dry-run: runs the rules and the checks, prints what it would do, changes nothing on GitHub.
# Exit: 0 merged (or would), 1 a check failed, 2 refused.
set -euo pipefail

REPO=Intently-app/qiraat
OWNER=Fa-d
HERE=$(cd "$(dirname "$0")" && pwd)
CHECKOUT=$(git -C "$HERE" rev-parse --show-toplevel)
die() { echo "gate: $*" >&2; exit 2; }

PR=${1:-}
case "$PR" in '' | *[!0-9]*) die "usage: gate.sh <pr number> [--dry-run]" ;; esac
case "${2:-}" in '') DRY=0 ;; --dry-run) DRY=1 ;; *) die "unknown option $2" ;; esac
for tool in gh jq git perl; do command -v "$tool" >/dev/null || die "$tool is not installed"; done
[ "$(gh api user --jq .login)" = "$OWNER" ] || die "gh is not signed in as $OWNER (gh auth switch -u $OWNER)"

# ------------------------------------------------------------------------------------------------ the rules
J=$(gh pr view "$PR" -R "$REPO" --json state,isDraft,isCrossRepository,baseRefName,headRefOid,headRefName,labels,body,title,url,comments,files,changedFiles)
get() { jq -r "$1" <<<"$J"; }
HEAD=$(get .headRefOid)
URL=$(get .url)
echo "== #$PR $(get .title)"

[ "$(get .state)" = OPEN ] || die "the PR is $(get .state)"
[ "$(get .isCrossRepository)" = false ] || die "the PR is from a fork: its code must not run here"
[ "$(get .isDraft)" = false ] || die "the PR is a draft"
[ "$(get .baseRefName)" = main ] || die "the PR targets $(get .baseRefName), not main"
has_label() { jq -e --arg l "$1" 'any(.labels[]; .name == $l)' <<<"$J" >/dev/null; }
has_label auto:merge || die "no auto:merge label"
# Asked for separately: `files` above stops at 100.
FILES=$(gh api --paginate "repos/$REPO/pulls/$PR/files" --jq '.[] | .filename, (.previous_filename // empty)')
if grep -q '^\.github/' <<<"$FILES"; then die "the PR changes .github/: the owner merges it by hand"; fi

# The issues it names, read as close-issues.yml reads them: "does not close #3" closes nothing.
TEXT=$(get .body | perl -CSD -Mutf8 -pe 's/(?:\b(?:not|never|no\s+longer)|n[\x{27}\x{2019}]t)\s+(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s+[A-Za-z0-9._\/-]*#\d+//gi')
refs() { # keywords -> "owner/repo N" lines; a bare #N is this repo's
  grep -oiE "(^|[^A-Za-z])($1)[[:space:]]+(Intently-app/[A-Za-z0-9._-]+)?#[0-9]+" <<<"$TEXT" |
    sed -E 's/^.*[[:space:]]//; s|^#|'"$REPO"'#|; s/#/ /' | sort -u || true
}
CLOSES=$(refs 'close[sd]?|fix(e[sd])?|resolve[sd]?')
NAMES=$(refs 'part of|refs?')
[ -n "$CLOSES$NAMES" ] || has_label chore || die "the PR names no issue (Closes #n, or the label chore)"

if [ -n "$CLOSES" ]; then
  # The newest verdict for this head counts. Anyone can comment on a public repo: only the owner's account does.
  VERDICT=$(jq -r --arg who "$OWNER" --arg sha "$HEAD" '
    [.comments[] | select(.author.login == $who) | .body
      | capture("^Verifier: (?<v>PASS|FAIL) for (?<s>[0-9a-f]{40})") | select(.s == $sha) | .v] | last // "none"' <<<"$J")
  [ "$VERDICT" = PASS ] || die "the verifier's verdict for ${HEAD:0:7} is: $VERDICT"
fi
echo "Rules: ok. Closes: ${CLOSES:-nothing}"

# ----------------------------------------------------------------------------------------------- the checks
# One gate at a time, whichever checkout it is started from: two full builds don't fit in this Mac's memory.
LOCK=$(git -C "$CHECKOUT" rev-parse --path-format=absolute --git-common-dir)/local-ci.lock
if ! mkdir "$LOCK" 2>/dev/null; then
  OTHER=$(cat "$LOCK/pid" 2>/dev/null || echo)
  if [ -n "$OTHER" ] && kill -0 "$OTHER" 2>/dev/null; then die "another gate is running (process $OTHER)"; fi
  die "a gate stopped without cleaning up: check git worktree list, then remove $LOCK"
fi
echo $$ > "$LOCK/pid"
TMP=$(mktemp -d "${TMPDIR:-/tmp}/qiraat-gate-$PR.XXXXXX")
cleanup() {
  git -C "$CHECKOUT" worktree remove --force "$TMP/wt" >/dev/null 2>&1 || true
  git -C "$CHECKOUT" update-ref -d "refs/local-ci/$PR" >/dev/null 2>&1 || true
  rm -rf "$TMP" "$LOCK"
}
trap cleanup EXIT
trap 'exit 130' INT TERM HUP
FREE=$(($(df -Pk "$TMP" | awk 'NR == 2 { print $4 }') / 1048576))
[ "$FREE" -ge 10 ] || die "only $FREE GB free on the disk; the builds need about 10"

git -C "$CHECKOUT" fetch -q origin main "+refs/pull/$PR/head:refs/local-ci/$PR"
[ "$(git -C "$CHECKOUT" rev-parse "refs/local-ci/$PR")" = "$HEAD" ] || die "the PR changed just now; run this again"
BASE=$(git -C "$CHECKOUT" rev-parse origin/main)
git -C "$CHECKOUT" worktree add -q --detach "$TMP/wt" "$BASE"
git -C "$TMP/wt" -c user.name=local-ci -c user.email=local-ci@localhost -c core.hooksPath=/dev/null \
  merge -q --no-ff -m "Test merge of #$PR" "$HEAD" >/dev/null 2>&1 || die "conflicts with main: rebase the branch"

say() { if [ "$DRY" = 1 ]; then echo "DRY RUN, would: $*"; fi; }
status() { # state description
  if [ "$DRY" = 1 ]; then say "set local-ci=$1 on ${HEAD:0:7}"; return; fi
  gh api "repos/$REPO/statuses/$HEAD" -f state="$1" -f context=local-ci -f description="$2" >/dev/null
}
status pending "Running on the owner's Mac"
RC=0
LOCAL_CI_LOG_DIR="$TMP/logs" bash "$TMP/wt/scripts/local-ci/checks.sh" "$TMP/wt" | tee "$TMP/out" || RC=$?

if [ "$RC" = 0 ]; then WORD=passed; else WORD=failed; fi
{
  # shellcheck disable=SC2016 # the backticks are Markdown
  printf '### Local checks: %s\n\n`%s` merged with main `%s`, on the owner'"'"'s Mac.\n\n' "$WORD" "$HEAD" "${BASE:0:7}"
  printf '| Step | Result | Time |\n|---|---|---|\n'
  awk -F'\t' '{ printf "| %s | %s | %dm %02ds |\n", $2, $1, $3 / 60, $3 % 60 }' "$TMP/logs/results.tsv" 2>/dev/null || true
} > "$TMP/comment.md"
if [ "$RC" != 0 ]; then
  KEEP=$(mktemp -d "${TMPDIR:-/tmp}/qiraat-gate-$PR-logs.XXXXXX")
  cp -R "$TMP/logs/." "$KEEP/" 2>/dev/null || true
  # Screenshot differences and test reports, which the worktree takes with it.
  (cd "$TMP/wt" && find . -path '*/build/outputs/roborazzi/*' -o -path '*/build/reports/tests/*' -type f) 2>/dev/null |
    (cd "$TMP/wt" && cpio -pdm "$KEEP") 2>/dev/null || true
  echo "Logs and reports: $KEEP"
fi
if [ "$DRY" = 1 ]; then say "comment:"; cat "$TMP/comment.md"; else gh pr comment "$PR" -R "$REPO" --body-file "$TMP/comment.md" >/dev/null; fi
if [ "$RC" != 0 ]; then status failure "A check failed on the owner's Mac"; exit 1; fi
status success "Every check passed on the owner's Mac"

# ------------------------------------------------------------------------------------------------ the merge
if [ "$DRY" = 1 ]; then say "squash-merge ${HEAD:0:7} and close: ${CLOSES:-nothing}"; exit 0; fi
cd "$TMP" # so that gh never touches the local checkout's branches
# GitHub's own auto-merge, switched on by the label, may have acted on the status first: the check below decides.
gh pr merge "$PR" -R "$REPO" --squash --delete-branch --match-head-commit "$HEAD" || true
SHA=""
for _ in 1 2 3 4 5; do
  SHA=$(gh pr view "$PR" -R "$REPO" --json state,mergeCommit --jq 'select(.state == "MERGED") | .mergeCommit.oid')
  [ -n "$SHA" ] && break
  sleep 2
done
[ -n "$SHA" ] || die "GitHub didn't merge it: see $URL"
echo "Merged as ${SHA:0:7}"
while read -r r n; do
  [ -n "$r" ] || continue
  [ "$(gh issue view "$n" -R "$r" --json state --jq .state)" = OPEN ] || continue
  gh issue close "$n" -R "$r" --comment "Verified: merged in $URL as ${SHA:0:7}. The local checks and the verifier passed on ${HEAD:0:7}; both reports are on the PR."
done <<<"$CLOSES"
