#!/bin/bash
# Checks a pull request on this Mac and merges it when everything passes, without GitHub's machines.
#
#   scripts/local-ci/gate.sh <pr> [--dry-run]
#
# Refuses, before building anything, a PR that is from a fork, is a draft, doesn't target main, has no
# `auto:merge` label, names no issue (unless labelled `chore`), changes .github/, or has no PASS from the verifier
# for its head: a comment by the owner's account that starts "Verifier: PASS for <full sha>". Every PR needs one.
# Then it tests the head merged with main in a throwaway worktree, comments the results, applies the same rules
# again to the PR as it is by then, sets the `local-ci` status that main's ruleset asks for, squash-merges that
# exact head and closes the issues it names.
#
# This script and checks.sh must be main's own: a PR can't bring weaker ones.
#
# It also says when GitHub's own check on main is red or missing. That never stops the gate, but a release needs it.
#
# --dry-run: runs the rules and the checks, prints what it would do, changes nothing on GitHub.
# Exit: 0 merged (or would), 1 a check failed, 2 refused.
set -euo pipefail

REPO=Intently-app/qiraat
OWNER=Fa-d
HERE=$(cd "$(dirname "$0")" && pwd)
CHECKOUT=$(git -C "$HERE" rev-parse --show-toplevel)
die() { echo "gate: $*" >&2; exit 2; }

# Runs a command that talks to GitHub, and tries it again while GitHub can't be reached: ten minutes of checks
# shouldn't be lost to a moment without a connection. Any other failure, such as a refusal, is final. OFF is 1 when
# it gave up without a connection (not seen from inside "$(...)").
WAITS=${LOCAL_CI_WAITS-5 15 30 60}
OFFLINE='time(d )?.?out|connection (reset|refused)|no such host|could not resolve host|network is unreachable|failed to connect|error connecting to|unexpected EOF|: EOF|HTTP 5[0-9][0-9]|returned error: 5[0-9][0-9]|deadline exceeded|no route to host|network is down|SSL_ERROR_SYSCALL|something went wrong while executing your query'
OFF=0
net() {
  local out err rc wait
  OFF=0
  err=$(mktemp "${TMP:-${TMPDIR:-/tmp}}/qiraat-gate-err.XXXXXX")
  for wait in $WAITS last; do
    rc=0
    out=$("$@" 2>"$err") || rc=$?
    if [ "$rc" = 0 ]; then break; fi
    if grep -qiE "$OFFLINE" "$err"; then OFF=1; else OFF=0; fi
    if [ "$wait" = last ] || [ "$OFF" = 0 ]; then
      cat "$err" >&2
      break
    fi
    echo "gate: can't reach GitHub, trying again in $wait s" >&2
    sleep "$wait"
  done
  rm -f "$err"
  printf '%s\n' "$out"
  return "$rc"
}

PR=${1:-}
case "$PR" in '' | *[!0-9]*) die "usage: gate.sh <pr number> [--dry-run]" ;; esac
case "${2:-}" in '') DRY=0 ;; --dry-run) DRY=1 ;; *) die "unknown option $2" ;; esac
for tool in gh jq git perl; do command -v "$tool" >/dev/null || die "$tool is not installed"; done
[ "$(net gh api user --jq .login)" = "$OWNER" ] || die "gh is not signed in as $OWNER (gh auth switch -u $OWNER)"

# ------------------------------------------------------------------------------------------------ the rules
get() { jq -r "$1" <<<"$J"; }
has_label() { jq -e --arg l "$1" 'any(.labels[]; .name == $l)' <<<"$J" >/dev/null; }
refs() { # keywords -> "owner/repo N" lines; a bare #N is this repo's
  grep -oiE "(^|[^A-Za-z])($1)[[:space:]]+(Intently-app/[A-Za-z0-9._-]+)?#[0-9]+" <<<"$TEXT" |
    sed -E 's/^.*[[:space:]]//; s|^#|'"$REPO"'#|; s/#/ /' | sort -u || true
}

# The names of the PR's files, as one JSON array. A renamed file has both of its names.
# GitHub sends every changed line with them, so a page can be large: each is asked for, and tried again, on its own.
changed_files() {
  local size=30 page=1 got all='[]'
  while :; do
    # Anything but a list of names stops here: the rule on .github/ must never read past what it can't.
    got=$(net gh api "repos/$REPO/pulls/$PR/files?per_page=$size&page=$page" | jq -e '
      if type == "array" and all(.[]; (.filename | type) == "string" and (.previous_filename | type | IN("string", "null")))
      then map({filename, previous_filename}) else error("not a list of files") end') || return 1
    all=$(jq -s 'add' <<<"$all$got") || return 1
    if [ "$(jq length <<<"$got")" != "$size" ]; then break; fi
    page=$((page + 1))
  done
  printf '%s\n' "$all"
}

# Reads the PR as it is now and refuses it if any rule is broken. Sets J, HEAD and CLOSES.
read_rules() {
  local files names verdict
  # The PR itself is read last: a verdict given while the rest is tried again must count.
  files=$(changed_files)
  J=$(net gh pr view "$PR" -R "$REPO" --json state,isDraft,isCrossRepository,baseRefName,headRefOid,labels,body,title,url,comments,changedFiles)
  HEAD=$(get .headRefOid)
  [ "$(get .state)" = OPEN ] || die "the PR is $(get .state)"
  [ "$(get .isCrossRepository)" = false ] || die "the PR is from a fork: its code must not run here"
  [ "$(get .isDraft)" = false ] || die "the PR is a draft"
  [ "$(get .baseRefName)" = main ] || die "the PR targets $(get .baseRefName), not main"
  has_label auto:merge || die "no auto:merge label"

  [ "$(jq length <<<"$files")" = "$(get .changedFiles)" ] || die "GitHub didn't list every changed file: merge it by hand"
  if jq -e 'any(.[]; [.filename, .previous_filename // ""] | any(startswith(".github/")))' <<<"$files" >/dev/null; then
    die "the PR changes .github/: the owner merges it by hand"
  fi

  # The issues it names, read as close-issues.yml reads them: "does not close #3" closes nothing.
  TEXT=$(get .body | perl -CSD -Mutf8 -pe 's/(?:\b(?:not|never|no\s+longer)|n[\x{27}\x{2019}]t)\s+(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s+[A-Za-z0-9._\/-]*#\d+//gi')
  CLOSES=$(refs 'close[sd]?|fix(e[sd])?|resolve[sd]?')
  names=$(refs 'part of|refs?')
  [ -n "$CLOSES$names" ] || has_label chore || die "the PR names no issue (Closes #n, or the label chore)"

  # The newest verdict for this head counts. Anyone can comment on a public repo: only the owner's account does.
  verdict=$(jq -r --arg who "$OWNER" --arg sha "$HEAD" '
    [.comments[] | select(.author.login == $who) | .body
      | capture("^Verifier: (?<v>PASS|FAIL) for (?<s>[0-9a-f]{40})") | select(.s == $sha) | .v] | last // "none"' <<<"$J")
  [ "$verdict" = PASS ] || die "the verifier's verdict for ${HEAD:0:7} is: $verdict"
}
read_rules
URL=$(get .url)
echo "== #$PR $(get .title)"
echo "Rules: ok. Closes: ${CLOSES:-nothing}"
TESTED=$HEAD

# ----------------------------------------------------------------------------------------------- the checks
say() { if [ "$DRY" = 1 ]; then echo "DRY RUN, would: $*"; fi; }
status() { # state description
  if [ "$DRY" = 1 ]; then say "set local-ci=$1 on ${TESTED:0:7}"; return; fi
  net gh api "repos/$REPO/statuses/$TESTED" -f state="$1" -f context=local-ci -f description="$2" >/dev/null
}

# One gate at a time, whichever checkout it is started from: two full builds don't fit in this Mac's memory.
LOCK=$(git -C "$CHECKOUT" rev-parse --path-format=absolute --git-common-dir)/local-ci.lock
if ! mkdir "$LOCK" 2>/dev/null; then
  OTHER=$(cat "$LOCK/pid" 2>/dev/null || echo)
  if [ -n "$OTHER" ] && kill -0 "$OTHER" 2>/dev/null; then die "another gate is running (process $OTHER)"; fi
  die "a gate stopped without cleaning up: check git worktree list, then remove $LOCK"
fi
echo $$ > "$LOCK/pid"
TMP=""
UNSETTLED=0
cleanup() {
  cd "$CHECKOUT" || true
  # What is on this Mac goes first: telling GitHub can take a while without a connection.
  [ -z "$TMP" ] || git -C "$CHECKOUT" worktree remove --force "$TMP/wt" >/dev/null 2>&1 || true
  git -C "$CHECKOUT" update-ref -d "refs/local-ci/$PR" >/dev/null 2>&1 || true
  rm -rf "$LOCK" ${TMP:+"$TMP"}
  TMP=""
  # A run that stops before the merge must not leave "running" on the PR, nor a "success" that GitHub's own
  # auto-merge could act on later.
  if [ "$UNSETTLED" = 1 ]; then status error "The run on the owner's Mac stopped" || true; fi
}
trap cleanup EXIT
trap 'WAITS=; exit 130' INT TERM HUP
TMP=$(mktemp -d "${TMPDIR:-/tmp}/qiraat-gate-$PR.XXXXXX")
FREE=$(($(df -Pk "$TMP" | awk 'NR == 2 { print $4 }') / 1048576))
[ "$FREE" -ge 10 ] || die "only $FREE GB free on the disk; the builds need about 10"

net git -C "$CHECKOUT" fetch -q origin main "+refs/pull/$PR/head:refs/local-ci/$PR"
[ "$(git -C "$CHECKOUT" rev-parse "refs/local-ci/$PR")" = "$TESTED" ] || die "the PR changed just now; run this again"
BASE=$(git -C "$CHECKOUT" rev-parse origin/main)
git -C "$CHECKOUT" show "$BASE:scripts/local-ci/gate.sh" 2>/dev/null | cmp -s - "$0" ||
  die "this gate.sh isn't main's: run it from an up-to-date main"
git -C "$CHECKOUT" show "$BASE:scripts/local-ci/checks.sh" > "$TMP/checks.sh"
git -C "$CHECKOUT" worktree add -q --detach "$TMP/wt" "$BASE"
git -C "$TMP/wt" -c user.name=local-ci -c user.email=local-ci@localhost -c core.hooksPath=/dev/null \
  merge -q --no-ff -m "Test merge of #$PR" "$TESTED" >/dev/null 2>&1 || die "conflicts with main: rebase the branch"

# GitHub checks main by itself after each merge. That says nothing about this PR, so it never stops the gate, but
# somebody has to notice. A run that was cancelled doesn't count, nor one of a fork's branch that is called main.
github_on_main() {
  local runs
  runs=$(WAITS='' net gh run list -R "$REPO" --workflow ci.yml --branch main --limit 20 \
    --json headSha,event,status,conclusion,url 2>/dev/null) || runs=
  jq -rn --arg base "$BASE" '
    input | map(select(.event != "pull_request" and .conclusion != "cancelled"))
    | (map(select(.status == "completed")) | first) as $last
    | (if $last and $last.conclusion != "success" then "GitHub\u0027s check on main is red: \($last.url)" else empty end),
      (if any(.headSha == $base) then empty else "GitHub has no check for main\u0027s newest commit, \($base[0:7])." end)
  ' <<<"$runs" 2>/dev/null || echo "GitHub's check on main couldn't be read."
}
NOTES=$(github_on_main)
[ -z "$NOTES" ] || printf 'NOTE  %s\n' "${NOTES//$'\n'/$'\n'NOTE  }"

UNSETTLED=1
status pending "Running on the owner's Mac"
RC=0
LOCAL_CI_LOG_DIR="$TMP/logs" bash "$TMP/checks.sh" "$TMP/wt" | tee "$TMP/out" || RC=$?

if [ "$RC" = 0 ]; then WORD=passed; else WORD=failed; fi
{
  # shellcheck disable=SC2016 # the backticks are Markdown
  printf '### Local checks: %s\n\n`%s` merged with main `%s`, on the owner'"'"'s Mac.\n\n' "$WORD" "$TESTED" "${BASE:0:7}"
  printf '| Step | Result | Time |\n|---|---|---|\n'
  awk -F'\t' '{ printf "| %s | %s | %dm %02ds |\n", $2, $1, $3 / 60, $3 % 60 }' "$TMP/logs/results.tsv" 2>/dev/null || true
  [ -z "$NOTES" ] || printf '\nNot about this pull request, but a release needs it green:\n%s\n' "$NOTES"
} > "$TMP/comment.md"
if [ "$RC" != 0 ]; then
  # Its real path: cpio refuses to write through a link, and /var is one on a Mac.
  KEEP=$(cd "$(mktemp -d "${TMPDIR:-/tmp}/qiraat-gate-$PR-logs.XXXXXX")" && pwd -P)
  cp -R "$TMP/logs/." "$KEEP/" 2>/dev/null || true
  # Screenshot differences and test reports, which the worktree takes with it.
  (cd "$TMP/wt" && find . -path '*/build/outputs/roborazzi/*' -o -path '*/build/reports/tests/*' -type f) 2>/dev/null |
    (cd "$TMP/wt" && cpio -pdm "$KEEP") 2>/dev/null || true
  echo "Logs and reports: $KEEP"
fi
if [ "$DRY" = 1 ]; then say "comment:"; cat "$TMP/comment.md"; else net gh pr comment "$PR" -R "$REPO" --body-file "$TMP/comment.md" >/dev/null; fi
if [ "$RC" != 0 ]; then
  status failure "A check failed on the owner's Mac"
  UNSETTLED=0
  exit 1
fi

# The checks took minutes, and so may a lost connection: what was true before may not be now.
still_good() {
  net git -C "$CHECKOUT" fetch -q origin main
  [ "$(git -C "$CHECKOUT" rev-parse origin/main)" = "$BASE" ] || die "main moved on during the checks: run this again"
  read_rules
  [ "$HEAD" = "$TESTED" ] || die "the PR moved on to ${HEAD:0:7} during the checks; ${TESTED:0:7} was tested"
  printf '%s' "$CLOSES" > "$TMP/closes"
}
merged_sha() { # the commit on main, if the PR is merged at the head that was tested
  net gh pr view "$PR" -R "$REPO" --json state,mergeCommit,headRefOid |
    jq -r --arg head "$TESTED" 'select(.state == "MERGED" and .headRefOid == $head) | .mergeCommit.oid'
}

# Reads the rules again and ends the run if one is broken. But if the PR is merged at the tested head already, sets
# MERGED: an earlier try may have worked without its answer arriving. Before the first try (REPORTED is 0) somebody
# else merged it, which this run can't vouch for. The subshell is there because a broken rule
# exits. Never call this in an "if" or with "||": bash would ignore set -e all the way down.
MERGED=0
REPORTED=0
good_to_merge() {
  local rc
  set +e
  (set -e; still_good)
  rc=$?
  set -e
  if [ "$rc" = 0 ]; then return 0; fi
  if [ "$REPORTED" = 0 ] || [ -z "$(merged_sha)" ]; then exit "$rc"; fi
  MERGED=1
}
again() {
  echo "gate: can't reach GitHub, trying again in $1 s" >&2
  sleep "$1"
}

# The label switches GitHub's own auto-merge on, which would merge at the "success" below, often before this script
# does. GitHub starts no check on main for a merge it makes itself, and a release needs that check: so off with it.
# Where that doesn't work, all goes on as if it had, and the next gate notes the missing check.
if [ "$DRY" = 1 ]; then say "switch GitHub's auto-merge off"; else
  net gh pr merge "$PR" -R "$REPO" --disable-auto >/dev/null 2>&1 || true
fi

# From "success" on, GitHub's own auto-merge may still merge. So each try reads the rules first.
printf '%s' "$CLOSES" > "$TMP/closes"
for WAIT in $WAITS last; do
  good_to_merge
  if [ "$MERGED" = 1 ]; then break; fi
  REPORTED=1
  if WAITS='' status success "Every check passed on the owner's Mac"; then break; fi
  if [ "$WAIT" = last ] || [ "$OFF" = 0 ]; then die "couldn't report the result to GitHub"; fi
  again "$WAIT"
done
CLOSES=$(cat "$TMP/closes")

# ------------------------------------------------------------------------------------------------ the merge
if [ "$DRY" = 1 ]; then
  UNSETTLED=0
  say "squash-merge ${TESTED:0:7} and close: ${CLOSES:-nothing}"
  exit 0
fi
cd "$TMP" # so that gh never touches the local checkout's branches
# The command may fail because auto-merge was first: what counts is that the PR is merged at the tested head.
for WAIT in $WAITS last; do
  if WAITS='' net gh pr merge "$PR" -R "$REPO" --squash --delete-branch --match-head-commit "$TESTED"; then break; fi
  if [ "$WAIT" = last ] || [ "$OFF" = 0 ]; then break; fi
  again "$WAIT"
  good_to_merge
  if [ "$MERGED" = 1 ]; then break; fi
done
SHA=""
for _ in 1 2 3 4 5; do
  SHA=$(merged_sha) || SHA=""
  [ -n "$SHA" ] && break
  sleep 2
done
[ -n "$SHA" ] || die "the PR isn't merged at ${TESTED:0:7}: see $URL"
UNSETTLED=0
echo "Merged as ${SHA:0:7}"
while read -r r n; do
  [ -n "$r" ] || continue
  STATE=$(net gh issue view "$n" -R "$r" --json state --jq .state) || die "merged, but $r#$n couldn't be read: close it"
  [ "$STATE" = OPEN ] || continue
  net gh issue close "$n" -R "$r" --comment "Verified: merged in $URL as ${SHA:0:7}. The local checks and the verifier passed on ${TESTED:0:7}; both reports are on the PR."
done <<<"$CLOSES"
