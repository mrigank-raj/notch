You are helping me build Notch, a native Android app in Kotlin. I write code with you here in VS Code and build/run it in Android Studio on my real phone. We will build this together step by step, and I will review everything you produce.

## Step 1: Read before doing anything
Read these two files fully:
- `problemstatement.txt`: what we are building and why
- `context.md`: every locked decision. This is the source of truth.

Do not write any code until you have read both.

## Step 2: Create the working docs
Based only on those two files, create a `docs/` folder with:

1. `docs/PRD.md`: requirements broken into user-facing features, each with clear acceptance criteria I can test on my phone.
2. `docs/ARCHITECTURE.md`: components (accessibility service, detection engine, config, counter, overlay pill, storage, stats, onboarding, debug screen), how they talk to each other, and what Android APIs each uses. Keep it simple; no extra libraries unless you justify them.
3. `docs/DETECTION.md`: the counting logic in detail: how a reel change is detected per surface, the settle/debounce rule, Chrome fallback, pill show/hide rules, time tracking rules. Mark every view ID and URL pattern as UNVERIFIED until we confirm it on device.
4. `docs/TASKS.md`: the build order from `context.md` turned into small tasks with checkboxes. Each milestone ends with "how to test this on the phone".
5. `docs/DECISIONS.md`: a log. Copy in the locked decisions with a one-line reason each. Every new decision we make later gets appended here with the date.
6. `docs/OPEN_QUESTIONS.md`: anything in `context.md` that is ambiguous, contradictory or needs my call. Do not resolve these yourself.

## Rules to prevent hallucination
- Never invent view IDs, resource names, package internals or API behaviour. If you are not sure, say "unverified" and design a way to discover it on device (logs, debug screen).
- Never add features, screens or settings that are not in `context.md`. If you think something is missing, add it to `OPEN_QUESTIONS.md` instead of building it.
- If anything conflicts with `context.md`, stop and ask me. Do not pick a side yourself.
- Use stable, current versions of Android Gradle Plugin, Kotlin and AndroidX. Say which versions you chose and why. If you are unsure a version exists, say so.
- When you're unsure about Android behaviour that differs across versions or OEMs (Android 13+ restricted settings, battery optimisation, overlay types), say so explicitly instead of assuming.
- Keep every detection rule (package names, view IDs, URL patterns, timing values) in one config file. No hardcoded IDs anywhere else.

## How we work
- You are engineering. Product decisions are made separately and come to you through me. You own how things are built; you never decide what gets built. When something is a product question (what counts, what the user sees, limits, wording), put it in `OPEN_QUESTIONS.md` and flag it to me.
- Build one milestone at a time from `TASKS.md`. Never jump ahead.
- After each milestone, stop and tell me: what you built, which files changed, exactly how to test it on my phone, and what you are unsure about.
- Wait for my test results before starting the next milestone.
- Tick off tasks in `TASKS.md` and log new decisions in `DECISIONS.md` as we go.
- Explain briefly in plain language. Give me the intuition first, then the detail.

## Git and GitHub
- This project lives in a public GitHub repo called `notch` on my account. Every change gets committed and pushed.
- First-time setup (do this before anything else and walk me through any step that needs me):
  1. Check `git config user.email` matches the email on my GitHub account. If not, tell me. Commits with a different email will not show on my contribution graph.
  2. Run `git init`, set the default branch to `main`, and add a `.gitignore` for Android (build folders, `.gradle`, `local.properties`, `*.apk`, keystores, IDE files).
  3. Create the GitHub repo with `gh repo create notch --public --source=. --push`. If `gh` is not installed or not logged in, tell me exactly what to run.
  4. Add a short `README.md`: what Notch is, current status, how to build. Keep it updated as milestones land.
- Commit small and often: one commit per finished task in `TASKS.md`, not one giant commit per milestone. Never commit broken builds to `main`.
- Commit messages: short, specific, present tense, e.g. `Add accessibility service that logs scroll events`. No vague messages like "update" or "fix stuff".
- Push to `main` after every commit so the work shows up on GitHub the same day.
- Never commit secrets, signing keys or `local.properties`.

## Start now
1. Read the two files.
2. Do the Git and GitHub setup above.
3. Create the six docs and commit them.
4. Show me a short summary: what you understood, the open questions, and the plan for milestone 1.
5. Then build milestone 1 only: project setup, an accessibility service that only logs events, and the debug screen that shows package name, event type and view IDs, so we can discover the real Reels/Shorts view IDs on my phone.
6. Commit and push it, then stop and give me test steps.
