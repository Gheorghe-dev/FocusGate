## Summary

<!-- Briefly describe what this PR changes and why. -->

## Type of Change

- [ ] `feat`: New feature
- [ ] `fix`: Bug fix
- [ ] `docs`: Documentation update
- [ ] `refactor`: Code refactoring (no behavior change)
- [ ] `test`: Adding or updating tests
- [ ] `build` / `chore`: Build system, CI, or maintenance

## Verification

- [ ] `./gradlew :app:testDebugUnitTest` passed
- [ ] `./gradlew :app:compileDebugAndroidTestKotlin` passed
- [ ] `./gradlew :app:assembleDebug` passed
- [ ] `./gradlew :app:lintRelease` reported 0 errors
- [ ] `./gradlew :app:connectedDebugAndroidTest` passed (if device/emulator available; note if not run)

## Privacy & Architecture Checklist

- [ ] No `INTERNET` permission or `QUERY_ALL_PACKAGES` added
- [ ] No browsing history or sensitive user data persisted
- [ ] `domain/` contains no `android.*` imports
- [ ] Room schema changes include a `Migration`, exported JSON schema, and migration test (if applicable)
- [ ] Updated `docs/API_CONTRACT.md`, `docs/VERIFICATION.md`, and `docs/TESTING.md` as needed
- [ ] Detector verification status follows the honest rule (never marked `FULLY_VERIFIED` without live-device testing)
- [ ] No secrets, keystores, `local.properties`, or `dist/` artifacts included
