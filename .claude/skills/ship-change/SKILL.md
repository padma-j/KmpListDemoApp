---
name: ship-change
description: Make a described change on a feature branch, test it, open a pull request to main and watch CI. Run only when the user types /ship-change.
disable-model-invocation: true
argument-hint: <description of the change>
---

# Ship a change

The change to make: **$ARGUMENTS**

If no description was given, ask for one and stop.

Follow these steps in order. Where a step says to wait, end your turn and do not continue until the user says OK.

## 1. Confirm the change

- Restate the change in your own words.
- List the files you expect to create or modify, with one line on why for each.
- Wait for the user's OK. If they correct the scope, restate it and wait again.

## 2. Branch

- Run `git status -sb` to see the current branch.
- **On `main`:** build the branch name `feature/` + 2–4 lowercase words from the change description, joined with hyphens (for example `feature/show-price-in-list`). Tell the user the name, then run `git pull --ff-only` and `git switch -c <name>`.
- **On another branch:** say which branch you are on and ask whether to work there or to start a new `feature/` branch from `main`. Wait for the answer.
- If there are uncommitted changes that are not part of this change, list them and leave them out of every commit.

## 3. Make the change

- Follow the rules in `CLAUDE.md`. In particular, shared code goes in `shared/src/commonMain`; use `androidMain`/`iosMain` only for platform APIs; the platform app modules stay thin entry points.
- Do not change library versions or Gradle files unless the change needs it; if it does, say so in the step 6 summary.
- If the change makes something "needed later", add it to `## Needed Later` in `CLAUDE.md`.

## 4. Tests

- Add or update unit tests that cover the change.
- Code in `commonMain` gets tests in `shared/src/commonTest` (kotlin.test). Android-only code gets JUnit tests in `shared/src/androidHostTest`.

## 5. Verify

- Run the shared unit tests and the Android debug build with the commands in `CLAUDE.md`:
  `./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug`
- If something fails: fix it, then tell the user the error and what you changed to fix it. Run the command again.
- After two failed fix attempts, stop and ask the user how to proceed.

## 6. Review

- Show `git diff --stat` and a short summary of the changes, then a proposed commit message (a short summary line, a blank line, then a body explaining what and why).
- Wait for the user's OK. If they ask for changes, make them, rerun step 5, and show the review again.

## 7. Commit, push, open the pull request

- Stage only the files for this change, by name. Never use `git add -A` or `git add .`.
- Commit with the approved message, ending with the attribution line the system provides.
- Push the branch with `git push -u origin <branch>`.
- Open a pull request to `main` with `gh pr create --base main`. The body has a summary, the files changed, and how it was tested.

## 8. Watch CI

- Find the run for the pull request with `gh run list --branch <branch> --event pull_request --limit 1`. That run has both the Android and iOS jobs; the push run has only Android.
- Watch it with `gh run watch <run-id> --exit-status`. The iOS job takes about 10 minutes, so run the watch in the background.
- Report each job as passed or failed, with the pull request link.
- If a job fails, show the failing step and the error from `gh run view <run-id> --log-failed`, and ask before fixing it.
- Do not merge the pull request; the user reviews and merges.

## Rules

- Never push to `main` directly or commit on `main`.
- Never skip, disable or delete tests to make them pass, and never weaken an assertion to hide a failure.
- Never commit secrets: API keys, tokens, passwords, keystores, `local.properties`, `.env` files. Check the staged files before each commit.
- Never commit `prompts.md`.
