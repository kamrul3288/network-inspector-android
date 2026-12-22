# Releasing

Artifacts go to Maven Central through the Sonatype Central Portal, using
[gradle-maven-publish-plugin](https://github.com/vanniktech/gradle-maven-publish-plugin).

## One-time setup (maintainer)

1. Sign in to <https://central.sonatype.com> with GitHub; the namespace `io.github.kamrul3288` must be verified.
2. Generate a **user token** (Account → Generate User Token).
3. Have a GPG key whose public key is on a keyserver (e.g. `keyserver.ubuntu.com`).
4. Local publishing reads these Gradle properties from `~/.gradle/gradle.properties` (never from this repo):
   `mavenCentralUsername`, `mavenCentralPassword` (the token), and either `signing.keyId`, `signing.password`,
   `signing.secretKeyRingFile`, or `signingInMemoryKey`, `signingInMemoryKeyId`, `signingInMemoryKeyPassword`.
5. For the release workflow, add these GitHub repository secrets:
   `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY` (ASCII-armored private key),
   `SIGNING_KEY_ID`, `SIGNING_KEY_PASSWORD`.

## Snapshots

While `VERSION_NAME` ends in `-SNAPSHOT`, `./gradlew publishToMavenCentral --no-configuration-cache` publishes both
artifacts to `https://central.sonatype.com/repository/maven-snapshots/`. Run it from a commit that is pushed and
green in CI. Snapshots can be replaced by publishing again, are not searchable on Maven Central, and are removed by
Sonatype after about 90 days. Snapshots must be enabled for the namespace in the Central Portal.

## Each release

1. Set `VERSION_NAME` in `gradle.properties` (no `-SNAPSHOT`) and move the *Unreleased* notes in
   `CHANGELOG.md` under the new version.
2. `./gradlew check` and `./gradlew :network-inspector:testDebugUnitTest -PokhttpTestVersion=5.5.1`.
3. Commit, push, and wait for CI to pass on that commit.
4. `./gradlew publishAndReleaseToMavenCentral --no-configuration-cache`. Maven Central releases are permanent: a
   published version can never be changed or removed, only followed by a new one.
5. Tag it: `git tag v<version> && git push origin v<version>`.
6. Bump `VERSION_NAME` to the next `-SNAPSHOT`.

Instead of step 4, the *Release* workflow can publish from GitHub: tag first, then run it by hand on that tag. It
needs the repository secrets above.
