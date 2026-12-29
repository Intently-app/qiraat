"""Tests gate.sh against a throwaway git repository and a stand-in for gh, and checks.sh against stand-ins for the build
tools: nothing reaches GitHub.

    python3 -m unittest scripts/local-ci/test_gate.py
"""

import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent

# Answers gate.sh's questions from pr.json and writes down everything it asks for.
FAKE_GH = '''#!/usr/bin/env python3
import json, os, sys
room, args = os.environ["ROOM"], sys.argv[1:]
line = "auto-merge off" if "--disable-auto" in args else " ".join(args)
with open(room + "/calls", "a") as calls:
    calls.write(line.replace("\\n", " ") + "\\n")
pr = json.load(open(room + "/pr.json"))
# "_offline" holds how often a call that contains the text still fails, how, and what changes meanwhile.
for text, (times, error, *changes) in pr.get("_offline", {}).items():
    if text in line and times:
        pr["_offline"][text][0] -= 1
        for change in changes:
            pr.update(change)
        json.dump(pr, open(room + "/pr.json", "w"))
        sys.exit(error)
if line == "auto-merge off":
    sys.exit(pr.get("_auto_merge_stays"))
elif args[:2] == ["api", "user"]:
    print(pr["_login"])
elif "/files" in line:
    asked = dict(part.split("=") for part in line.split("?")[1].split("&"))
    size, page = int(asked["per_page"]), int(asked["page"])
    print(pr.get("_odd_page") if page == 2 and "_odd_page" in pr else json.dumps(pr["_files"][size * (page - 1):size * page]))
elif args[:2] == ["pr", "merge"]:
    if pr.get("_never_merges"):
        sys.exit(0)
    other = pr.get("_merged_elsewhere")
    pr.update(state="MERGED", headRefOid=other or pr["headRefOid"], mergeCommit={"oid": "c0ffee" + "0" * 34})
    json.dump(pr, open(room + "/pr.json", "w"))
    sys.exit(1 if other else 0)
elif args[:2] == ["run", "list"]:
    print(pr.get("_odd_runs", json.dumps(pr["_runs"])))
elif args[:2] == ["pr", "view"]:
    print(json.dumps(pr))
elif args[:2] == ["issue", "view"]:
    print(pr.get("_issue", "OPEN"))
'''

# The real git, but each line in `git-offline` makes one fetch fail. While `git-gone` is there, all do.
FAKE_GIT = """#!/bin/bash
if [[ " $* " == *" fetch "* ]] && [ -s "$ROOM/git-offline" ]; then
    [ -e "$ROOM/git-gone" ] || sed -i.bak 1d "$ROOM/git-offline"
    echo "fatal: unable to access: Could not resolve host: github.com" >&2
    exit 128
fi
exec {git} "$@"
"""

# Stands in for checks.sh. The file `during` is what happens on GitHub while the checks run.
CHECKS = '''#!/bin/bash
mkdir -p "$LOCAL_CI_LOG_DIR"
test -f "$1/feature.txt" && test -f "$1/newer.txt" || { echo "not the head merged with main"; exit 1; }
if [ -f "$ROOM/during" ]; then bash "$ROOM/during"; fi
if [ -f "$1/broken.txt" ]; then printf 'FAIL\\tQuality gate\\t61\\t-\\n' > "$LOCAL_CI_LOG_DIR/results.tsv"; exit 1; fi
printf 'PASS\\tQuality gate\\t61\\t-\\n' > "$LOCAL_CI_LOG_DIR/results.tsv"
'''


class GateTest(unittest.TestCase):
    def setUp(self):
        self.locked = False
        self.output = ""
        self.room = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.room)
        self.repo = self.room / "repo"
        self.git("init", "-q", "--bare", str(self.room / "origin.git"), cwd=self.room)
        self.git("init", "-q", "-b", "main", str(self.repo), cwd=self.room)
        self.git("remote", "add", "origin", str(self.room / "origin.git"))
        scripts = self.repo / "scripts" / "local-ci"
        scripts.mkdir(parents=True)
        shutil.copy(HERE / "gate.sh", scripts)
        (scripts / "checks.sh").write_text(CHECKS)
        self.commit("first")
        self.git("checkout", "-q", "-b", "work")
        (self.repo / "feature.txt").write_text("new")
        self.head = self.commit("feature")
        self.git("checkout", "-q", "main")
        (self.repo / "newer.txt").write_text("main moved on")
        self.main = self.commit("newer")
        self.git("push", "-q", "origin", "main", "work:refs/pull/7/head")
        binaries = self.room / "bin"
        binaries.mkdir()
        (binaries / "gh").write_text(FAKE_GH)
        (binaries / "gh").chmod(0o755)
        (binaries / "git").write_text(FAKE_GIT.format(git=shutil.which("git")))
        (binaries / "git").chmod(0o755)
        self.pr = {
            "_login": "Fa-d",
            "_runs": [self.run_on(self.main)],
            "_files": [{"filename": "app/A.kt"}, {"filename": "app/B.kt"}],
            "changedFiles": 2,
            "state": "OPEN",
            "isDraft": False,
            "isCrossRepository": False,
            "baseRefName": "main",
            "headRefOid": self.head,
            "labels": [{"name": "auto:merge"}],
            "body": "Closes #5\nCloses Intently-app/tracker#6\nDoes not close #8\nPart of #9",
            "title": "A change",
            "url": "https://example.test/pull/7",
            "comments": [self.comment(f"Verifier: PASS for {self.head}\n\nAll good.")],
        }

    def git(self, *args, cwd=None):
        identity = ["-c", "user.name=t", "-c", "user.email=t@localhost", "-c", "core.hooksPath=/dev/null"]
        done = subprocess.run(["git", *identity, *args], cwd=cwd or self.repo, check=True, capture_output=True, text=True)
        return done.stdout.strip()

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-q", "-m", message)
        return self.git("rev-parse", "HEAD")

    def push_head(self, name, text="theirs"):
        """Adds the file [name] to the PR, with a PASS for the new head."""
        self.git("checkout", "-q", "work")
        (self.repo / name).write_text(text)
        self.head = self.commit(name)
        self.git("checkout", "-q", "main")
        self.git("push", "-q", "-f", "origin", "work:refs/pull/7/head")
        self.pr["headRefOid"] = self.head
        self.pr["comments"] = [self.comment(f"Verifier: PASS for {self.head}")]

    @staticmethod
    def run_on(sha, conclusion="success", status="completed", event="push"):
        """GitHub's own check of a commit on main."""
        return {"headSha": sha, "event": event, "status": status, "conclusion": conclusion, "url": f"https://example.test/{conclusion}"}

    @staticmethod
    def comment(body, author="Fa-d"):
        return {"author": {"login": author}, "body": body}

    def during_checks(self, **changes):
        """The PR as it is once the checks are done."""
        (self.room / "later.json").write_text(json.dumps({**self.pr, **changes}))
        (self.room / "during").write_text('cp "$ROOM/later.json" "$ROOM/pr.json"')

    def gate(self, *options):
        (self.room / "pr.json").write_text(json.dumps(self.pr))
        (self.room / "calls").unlink(missing_ok=True)
        temporary = self.room / "tmp"
        temporary.mkdir(exist_ok=True)
        env = {**os.environ, "ROOM": str(self.room), "TMPDIR": str(temporary), "LOCAL_CI_WAITS": "0 0", "PATH": f"{self.room / 'bin'}:{os.environ['PATH']}"}
        script = self.repo / "scripts" / "local-ci" / "gate.sh"
        done = subprocess.run(["bash", str(script), "7", *options], env=env, capture_output=True, text=True)
        self.output = done.stdout + done.stderr
        self.calls = (self.room / "calls").read_text().splitlines()
        # Whatever happened, no worktree, lock, ref or error file stays behind.
        self.assertEqual([], list(temporary.glob("qiraat-gate-err.*")))
        self.assertEqual(1, len(self.git("worktree", "list").splitlines()), self.output)
        self.assertEqual(self.locked, (self.repo / ".git" / "local-ci.lock").exists())
        self.assertEqual("", self.git("for-each-ref", "refs/local-ci"))
        return done.returncode

    def asked(self, start):
        return [call for call in self.calls if call.startswith(start)]

    def states(self):
        return [c.split("state=")[1].split()[0] for c in self.asked("api repos/Intently-app/qiraat/statuses")]

    def assert_refused(self, reason):
        self.assertEqual(2, self.gate())
        self.assertIn(reason, self.output)
        self.assertEqual([], self.asked("pr merge") + self.asked("pr comment") + self.asked("issue close"))
        self.assertEqual([], self.states())

    def assert_refused_after_the_checks(self, reason):
        self.assertEqual(2, self.gate())
        self.assertIn(reason, self.output)
        self.assertEqual([], self.asked("pr merge") + self.asked("issue close"))
        self.assertEqual(["pending", "error"], self.states())

    def test_merges_the_verified_head_and_closes_its_issues(self):
        self.assertEqual(0, self.gate())
        self.assertIn(f"--match-head-commit {self.head}", self.asked("pr merge")[0])
        self.assertEqual(["issue close 5", "issue close 6"], [c[:13] for c in self.asked("issue close")])
        self.assertEqual(["pending", "success"], self.states())

    def test_githubs_auto_merge_is_off_before_the_checks_count(self):
        self.assertEqual(0, self.gate())
        off = self.calls.index("auto-merge off")
        success = next(i for i, call in enumerate(self.calls) if "state=success" in call)
        self.assertLess(off, success)

    def test_an_auto_merge_that_stays_on_stops_nothing(self):
        self.pr["_auto_merge_stays"] = "GraphQL: Can't disable auto-merge for this pull request"
        self.assertEqual(0, self.gate())
        self.assertEqual(1, len(self.asked("auto-merge off")))
        self.assertEqual(1, len(self.asked("pr merge")))

    def test_a_failing_check_blocks_the_merge(self):
        self.push_head("broken.txt")
        self.assertEqual(1, self.gate())
        self.assertEqual([], self.asked("pr merge") + self.asked("issue close"))
        self.assertEqual(["pending", "failure"], self.states())
        self.assertEqual(1, len(self.asked("pr comment")))

    def test_a_green_check_of_github_on_main_is_not_worth_a_note(self):
        self.pr["_runs"] = [self.run_on(self.main, None, "in_progress"), self.run_on("0" * 40, "cancelled"), self.run_on("1" * 40)]
        self.assertEqual(0, self.gate())
        self.assertNotIn("NOTE", self.output)
        self.assertEqual(0, self.gate("--dry-run"))
        self.assertNotIn("a release needs it", self.output)

    def test_a_red_check_of_github_on_main_is_noted_and_stops_nothing(self):
        self.pr["_runs"] = [self.run_on(self.main, None, "in_progress"), self.run_on("0" * 40, "failure"), self.run_on("1" * 40)]
        self.assertEqual(0, self.gate())
        self.assertIn("NOTE  GitHub's check on main is red: https://example.test/failure\n", self.output)
        self.assertNotIn("no check for main", self.output)
        # The comment, which a dry run prints, says it too.
        self.assertEqual(0, self.gate("--dry-run"))
        self.assertIn("a release needs it green:\nGitHub's check on main is red: https://example.test/failure\n", self.output)

    def test_a_commit_on_main_that_github_never_checked_is_noted(self):
        self.pr["_runs"] = [self.run_on(self.main, event="pull_request"), self.run_on("0" * 40, "failure")]
        self.assertEqual(0, self.gate())
        self.assertIn("NOTE  GitHub's check on main is red", self.output)
        self.assertIn(f"NOTE  GitHub has no check for main's newest commit, {self.main[:7]}.\n", self.output)

    def test_a_cancelled_check_of_mains_newest_commit_is_none(self):
        self.pr["_runs"] = [self.run_on(self.main, "cancelled"), self.run_on("0" * 40)]
        self.assertEqual(0, self.gate())
        self.assertIn(f"NOTE  GitHub has no check for main's newest commit, {self.main[:7]}.\n", self.output)

    def test_an_odd_answer_about_githubs_check_stops_nothing(self):
        for answer in ("", "null", '{"message": "Not Found"}', "<html>", '[{"headSha": "0', "[1, 2]"):
            with self.subTest(answer):
                self.pr["_odd_runs"] = answer
                self.assertEqual(0, self.gate("--dry-run"))
                self.assertIn("NOTE  GitHub's check on main couldn't be read.\n", self.output)

    def test_githubs_check_on_main_that_cant_be_read_is_noted(self):
        self.pr["_offline"] = {"run list": [9, "HTTP 502: Bad Gateway"]}
        self.assertEqual(0, self.gate())
        self.assertIn("NOTE  GitHub's check on main couldn't be read.\n", self.output)
        self.assertEqual(1, len(self.asked("run list")))

    def test_a_dry_run_changes_nothing(self):
        self.assertEqual(0, self.gate("--dry-run"))
        writes = self.asked("pr merge") + self.asked("pr comment") + self.asked("issue close") + self.asked("auto-merge off")
        self.assertEqual([], writes + self.states())
        self.assertNotIn("local-ci=error", self.output)

    def test_a_conflict_with_main_is_refused(self):
        self.push_head("newer.txt")
        self.assertEqual(2, self.gate())
        self.assertIn("conflicts with main", self.output)
        self.assertEqual([], self.asked("pr merge"))

    def test_without_the_label(self):
        self.pr["labels"] = []
        self.assert_refused("no auto:merge label")

    def test_from_a_fork(self):
        self.pr["isCrossRepository"] = True
        self.assert_refused("from a fork")

    def test_a_draft(self):
        self.pr["isDraft"] = True
        self.assert_refused("a draft")

    def test_changes_to_workflows(self):
        self.pr["_files"][1] = {"filename": ".github/workflows/ci.yml"}
        self.assert_refused("changes .github/")

    def test_a_workflow_moved_away(self):
        self.pr["_files"][1] = {"filename": "old/ci.yml", "previous_filename": ".github/workflows/ci.yml"}
        self.assert_refused("changes .github/")

    def test_a_file_list_that_is_cut_short(self):
        self.pr["changedFiles"] = 3001
        self.assert_refused("didn't list every changed file")

    def test_without_an_issue(self):
        self.pr["body"] = "Does not close #8"
        self.assert_refused("names no issue")

    def test_without_a_verdict(self):
        self.pr["comments"] = []
        self.assert_refused("is: none")

    def test_no_kind_of_pull_request_goes_without_a_verdict(self):
        self.pr["comments"] = []
        for body, label in (("Part of #9", None), ("Closes: #5, refs #9", None), ("Tidy up", "chore")):
            with self.subTest(body):
                self.pr["body"] = body
                self.pr["labels"] = [{"name": "auto:merge"}] + ([{"name": label}] if label else [])
                self.assert_refused("is: none")

    def test_a_verdict_further_down_a_comment(self):
        self.pr["comments"] = [self.comment(f"I would write\nVerifier: PASS for {self.head}")]
        self.assert_refused("is: none")

    def test_a_verdict_for_an_older_head(self):
        self.pr["comments"] = [self.comment(f"Verifier: PASS for {'0' * 40}")]
        self.assert_refused("is: none")

    def test_a_verdict_from_somebody_else(self):
        self.pr["comments"] = [self.comment(f"Verifier: PASS for {self.head}", author="stranger")]
        self.assert_refused("is: none")

    def test_the_newest_verdict_counts(self):
        self.pr["comments"].append(self.comment(f"Verifier: FAIL for {self.head}"))
        self.assert_refused("is: FAIL")

    def test_a_closed_pull_request(self):
        self.pr["state"] = "CLOSED"
        self.assert_refused("is CLOSED")

    def test_another_target_than_main(self):
        self.pr["baseRefName"] = "release"
        self.assert_refused("targets release")

    def test_a_head_that_moved_before_the_checks(self):
        self.pr["headRefOid"] = "1" * 40
        self.pr["comments"] = [self.comment(f"Verifier: PASS for {'1' * 40}")]
        self.assert_refused("changed just now")

    def test_a_failed_verdict_during_the_checks(self):
        self.during_checks(comments=[*self.pr["comments"], self.comment(f"Verifier: FAIL for {self.head}")])
        self.assert_refused_after_the_checks("is: FAIL")

    def test_the_label_taken_off_during_the_checks(self):
        self.during_checks(labels=[])
        self.assert_refused_after_the_checks("no auto:merge label")

    def test_a_new_verified_head_during_the_checks(self):
        self.during_checks(headRefOid="2" * 40, comments=[self.comment(f"Verifier: PASS for {'2' * 40}")])
        self.assert_refused_after_the_checks("moved on")

    def test_main_moving_on_during_the_checks(self):
        (self.room / "during").write_text(
            f"cd {self.repo} && git push -q --force {self.room / 'origin.git'} work:main"
        )
        self.assert_refused_after_the_checks("main moved on")

    def test_a_merge_at_another_head_closes_nothing(self):
        self.pr["_merged_elsewhere"] = "3" * 40
        self.assertEqual(2, self.gate())
        self.assertIn("isn't merged at", self.output)
        self.assertEqual([], self.asked("issue close"))

    def test_a_merge_that_github_doesnt_make(self):
        self.pr["_never_merges"] = True
        self.assertEqual(2, self.gate())
        self.assertIn("isn't merged at", self.output)
        self.assertEqual([], self.asked("issue close"))
        self.assertEqual(["pending", "success", "error"], self.states())

    def test_stopped_during_the_checks(self):
        (self.room / "during").write_text(f"kill -TERM $(cat {self.repo}/.git/local-ci.lock/pid)")
        self.assertEqual(130, self.gate())
        self.assertEqual([], self.asked("pr merge") + self.asked("issue close"))
        self.assertEqual(["pending", "error"], self.states())

    def test_an_issue_that_is_already_closed(self):
        self.pr["_issue"] = "CLOSED"
        self.assertEqual(0, self.gate())
        self.assertEqual([], self.asked("issue close"))

    def test_a_moment_without_a_connection(self):
        self.pr["_offline"] = {
            "state=success": [2, "net/http: TLS handshake timeout"],
            "pr comment": [1, "error connecting to api.github.com"],
            "pr merge": [1, "HTTP 502: Bad Gateway"],
        }
        self.assertEqual(0, self.gate())
        self.assertIn("trying again", self.output)
        self.assertEqual(2, len(self.asked("issue close")))

    def test_every_call_is_tried_again(self):
        timeout = "net/http: TLS handshake timeout"
        calls = ("api user", "/files", "--json state,isDraft", "state=pending", "mergeCommit", "issue view", "issue close")
        self.pr["_offline"] = {call: [1, timeout] for call in calls}
        (self.room / "git-offline").write_text("before the checks\n")
        (self.room / "during").write_text('echo "after them" > "$ROOM/git-offline"')
        self.assertEqual(0, self.gate())
        self.assertEqual("", (self.room / "git-offline").read_text())
        self.assertIn("trying again", self.output)
        self.assertEqual(3, len(self.asked("issue close")))

    def test_a_failed_verdict_while_the_result_is_tried_again(self):
        failed = {"comments": [*self.pr["comments"], self.comment(f"Verifier: FAIL for {self.head}")]}
        self.pr["_offline"] = {"state=success": [1, "HTTP 503", failed]}
        self.assertEqual(2, self.gate())
        self.assertIn("is: FAIL", self.output)
        self.assertEqual([], self.asked("pr merge"))
        self.assertEqual(["pending", "success", "error"], self.states())

    def test_the_label_taken_off_while_the_merge_is_tried_again(self):
        self.pr["_offline"] = {"pr merge": [1, "HTTP 503", {"labels": []}]}
        self.assertEqual(2, self.gate())
        self.assertIn("no auto:merge label", self.output)
        self.assertEqual(1, len(self.asked("pr merge")))
        self.assertEqual("error", self.states()[-1])

    def test_main_that_cant_be_read_after_the_checks(self):
        (self.room / "during").write_text('touch "$ROOM/git-gone"; echo offline > "$ROOM/git-offline"')
        self.assertNotEqual(0, self.gate())
        self.assertEqual([], self.asked("pr merge") + self.asked("issue close"))
        self.assertEqual(["pending", "error"], self.states())

    def merged(self):
        return {"state": "MERGED", "mergeCommit": {"oid": "c0ffee" + "0" * 34}}

    def test_merged_by_hand_during_the_checks(self):
        self.during_checks(**self.merged())
        self.assert_refused_after_the_checks("is MERGED")

    def test_a_result_that_arrived_without_its_answer(self):
        self.pr["_offline"] = {"state=success": [1, "HTTP 502", self.merged()]}
        self.assertEqual(0, self.gate())
        self.assertEqual(2, len(self.asked("issue close")))
        self.assertEqual(["pending", "success"], self.states())

    def test_a_merge_that_worked_without_its_answer(self):
        self.pr["_offline"] = {"pr merge": [1, "HTTP 502", self.merged()]}
        self.assertEqual(0, self.gate())
        self.assertEqual(1, len(self.asked("pr merge")))
        self.assertEqual(2, len(self.asked("issue close")))
        self.assertEqual(["pending", "success"], self.states())

    def test_a_merged_pull_request_that_cant_be_read_at_once(self):
        self.pr["_offline"] = {"--json state,mergeCommit": [4, "HTTP 502"]}
        self.assertEqual(0, self.gate())
        self.assertEqual(2, len(self.asked("issue close")))

    def test_an_issue_that_cant_be_read(self):
        self.pr["_offline"] = {"issue view": [1, "GraphQL: Resource not accessible"]}
        self.assertEqual(2, self.gate())
        self.assertIn("merged, but", self.output)

    def test_a_refused_result_is_not_tried_again(self):
        self.pr["_offline"] = {"state=success": [1, "HTTP 403: Resource not accessible"]}
        self.assertEqual(2, self.gate())
        self.assertEqual(["pending", "success", "error"], self.states())

    def test_a_failure_that_cant_be_reported(self):
        self.push_head("broken.txt")
        self.pr["_offline"] = {"state=failure": [9, "HTTP 502"]}
        self.assertNotEqual(0, self.gate())
        self.assertEqual("error", self.states()[-1])

    def test_a_verdict_given_while_the_files_are_read(self):
        failed = {"comments": [*self.pr["comments"], self.comment(f"Verifier: FAIL for {self.head}")]}
        self.pr["_offline"] = {"/files": [1, "HTTP 502", failed]}
        self.assert_refused("is: FAIL")

    def many_files(self, count):
        self.pr["_files"] = [{"filename": f"app/{n}.kt"} for n in range(count)]
        self.pr["changedFiles"] = count

    def test_a_long_list_of_files(self):
        """Only the page that didn't come is asked for again. A last page that is full is no trouble."""
        self.many_files(90)
        self.pr["_offline"] = {"&page=2": [1, "read: connection reset by peer"]}
        self.assertEqual(0, self.gate("--dry-run"))
        pages = [call.split("&page=")[1].split()[0] for call in self.asked("api repos/Intently-app/qiraat/pulls/7/files")]
        self.assertEqual(["1", "2", "2", "3", "4"], pages[:5])

    def test_a_workflow_far_down_a_long_list(self):
        self.many_files(65)
        self.pr["_files"][64] = {"filename": "old/ci.yml", "previous_filename": ".github/workflows/ci.yml"}
        self.assert_refused("changes .github/")

    def test_a_page_that_is_no_list_of_names(self):
        for page in ('{"a": {}, "b": {}}', '[{}, {}]', '[{"filename": "a"}, {"filename": 3}]', '["a", "b"]', "null", ""):
            with self.subTest(page):
                self.many_files(32)
                self.pr["_odd_page"] = page
                self.assertNotEqual(0, self.gate())
                self.assertEqual([], self.asked("pr merge") + self.states())

    def test_a_page_that_never_comes(self):
        self.many_files(65)
        self.pr["_offline"] = {"&page=3": [9, "HTTP 502"]}
        self.assertNotEqual(0, self.gate())
        self.assertEqual([], self.asked("pr merge") + self.states())

    def test_stopped_without_a_connection(self):
        """Once stopped, it tells GitHub once and doesn't wait."""
        self.pr["_offline"] = {"state=error": [9, "HTTP 502"]}
        (self.room / "during").write_text(f"kill -TERM $(cat {self.repo}/.git/local-ci.lock/pid)")
        self.assertEqual(130, self.gate())
        self.assertEqual(["pending", "error"], self.states())

    def test_a_connection_that_stays_away(self):
        self.pr["_offline"] = {"state=success": [9, "dial tcp: lookup api.github.com: no such host"]}
        self.assertNotEqual(0, self.gate())
        self.assertEqual([], self.asked("pr merge") + self.asked("issue close"))
        self.assertEqual(["pending", "success", "success", "success", "error"], self.states())

    def test_a_refusal_is_not_tried_again(self):
        self.pr["_offline"] = {"pr comment": [1, "GraphQL: Resource not accessible"]}
        self.assertNotEqual(0, self.gate())
        self.assertIn("Resource not accessible", self.output)
        self.assertEqual(1, len(self.asked("pr comment")))
        self.assertEqual([], self.asked("pr merge"))

    def test_a_pull_request_cant_bring_its_own_checks(self):
        self.push_head("broken.txt")
        self.push_head("scripts/local-ci/checks.sh", "exit 0\n")
        self.assertEqual(1, self.gate())
        self.assertEqual([], self.asked("pr merge"))

    def test_only_mains_own_gate_merges(self):
        with (self.repo / "scripts" / "local-ci" / "gate.sh").open("a") as gate:
            gate.write("# changed\n")
        self.assert_refused("isn't main's")

    def test_one_gate_at_a_time(self):
        lock = self.repo / ".git" / "local-ci.lock"
        lock.mkdir()
        self.locked = True
        (lock / "pid").write_text(str(os.getpid()))
        self.assert_refused("another gate is running")
        (lock / "pid").write_text("999999")
        self.assert_refused("stopped without cleaning up")

    def test_the_wrong_github_account(self):
        self.pr["_login"] = "stranger"
        self.assert_refused("not signed in as Fa-d")


# Stands in for Gradle and for Xcode, which starts Gradle too: writes down what each was asked and with what options.
FAKE_BUILD = """#!/bin/bash
echo "$(basename "$0") $1 $GRADLE_OPTS" >> "$ROOM/builds"
"""


@unittest.skipUnless(sys.platform == "darwin", "checks.sh runs on a Mac only")
class ChecksTest(unittest.TestCase):
    def test_no_other_project_can_stop_its_gradle(self):
        with tempfile.TemporaryDirectory() as folder:
            room = Path(folder)
            scripts = room / "scripts" / "local-ci"
            scripts.mkdir(parents=True)
            (scripts / "test_gate.py").write_text("import unittest\nclass Test(unittest.TestCase):\n    def test(self): pass\n")
            for build in (room / "gradlew", room / "xcodebuild", scripts / "ios-player-tests.sh"):
                build.write_text(FAKE_BUILD)
                build.chmod(0o755)
            env = dict(os.environ, ROOM=folder, PATH=f"{folder}:{os.environ['PATH']}", LOCAL_CI_LOG_DIR=folder + "/logs")
            env.pop("GRADLE_OPTS", None)
            subprocess.run([HERE / "checks.sh", folder], env=env, capture_output=True)
            builds = (room / "builds").read_text().splitlines()
        self.assertEqual(["gradlew"] * 4 + ["xcodebuild", "ios-player-tests.sh"], [build.split()[0] for build in builds])
        for build in builds:
            self.assertIn(f" -Dorg.gradle.daemon.registry.base={Path.home()}/.gradle/daemon-qiraat-checks ", build + " ")
            self.assertIn(" -Dorg.gradle.daemon.idletimeout=", build)


if __name__ == "__main__":
    unittest.main()
