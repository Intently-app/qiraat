# Contributing to Qira'at

Thanks for helping. A few rules keep `main` always releasable:

1. **Every change starts with an issue** in [Intently-app/tracker](https://github.com/Intently-app/tracker/issues)
   (mention "Qira'at" in the title). Issues are turned off in this repo.
2. **Every change reaches `main` through a pull request.** Direct pushes are refused. Branch names:
   `feat/<issue>-<slug>`, `fix/…`, `chore/…`.
3. **The PR names its issue:** `Closes Intently-app/tracker#<n>`, or `Part of …` if work remains. The
   `PR check` fails without it. Housekeeping without an issue gets the label `chore`.
4. **Checks must pass:** `quality` (`./gradlew qualityGate`, the release bundles), `ios` (the iOS app
   builds) and `pr-check`. Run `./gradlew qualityGate` locally first, and install the git hooks once with
   `scripts/install-git-hooks.sh`.
5. **Merging:** the owner adds `auto:merge`, and GitHub squash-merges when everything is green. The PR's
   title and description become the commit on `main`, so write them for the history. Changes to
   `.github/` are always merged by hand.

Security problems: please report them privately through
[Security → Report a vulnerability](https://github.com/Intently-app/qiraat/security/advisories/new), not in
a public issue.

AI agents follow [AGENTS.md](AGENTS.md).
