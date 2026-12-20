# Contributing

Thanks for helping. Bugs, ideas and pull requests are welcome.

## Build and test

```bash
./gradlew check                                                   # lint, unit tests, public API check
./gradlew :network-inspector:testDebugUnitTest -PokhttpTestVersion=5.5.1   # the same tests on OkHttp 5
./gradlew :sample:installDebug                                    # sample app (debug = real inspector)
./gradlew :sample:installQa                                       # shrunk (R8) build with the real inspector
```

Tests are JVM tests (JUnit 4 + Robolectric + MockWebServer); no device is needed.

## Rules that keep the library safe to drop into any app

- **No new runtime dependencies.** The AAR depends on the Kotlin stdlib only. Use framework APIs; anything
  optional must be `compileOnly` and guarded at runtime (see `tracking/FragmentTracking.kt`).
- **Compatibility floors are deliberate.** `okhttpCompile`, `kotlinApi`, `kotlinStdlib`, `fragmentCompile`
  and `android-min-sdk` in `gradle/libs.versions.toml` are pushed onto every consumer. Raise them only on
  purpose, with a CHANGELOG entry and a version bump. The toolchain (AGP, Gradle, Kotlin compiler) should
  stay on the latest release.
- **Public API**: only the root package `io.github.kamrul3288.networkinspector` is public; everything else is
  `internal`. `./gradlew apiCheck` fails when the API changes — if the change is intended, run
  `./gradlew apiDump`, commit the `.api` files, and make the same change to `network-inspector-no-op`
  (the check also requires both artifacts to expose the same API).
- **Resources** must start with `ni_` (enforced by `resourcePrefix`), so they never clash with an app's.
- **Never break the host's call**: anything the interceptor does besides `chain.proceed` must be wrapped so a
  recording failure cannot fail or alter the request.

## Pull requests

Keep them focused, add or update tests, and describe user-visible changes in `CHANGELOG.md` under
*Unreleased*. Commits follow Conventional Commits (`feat:`, `fix:`, `docs:`, `build:`, `test:`, `refactor:`).
