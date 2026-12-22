# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/). Raising a compatibility floor (minSdk, Kotlin level, stdlib,
OkHttp API) is always called out.

## [Unreleased]

## [0.1.0] - 2026-12-22

First release.

### Added
- `NetworkInspector.interceptor(context[, config])`: an OkHttp application interceptor that records each call.
- `NetworkInspector.open(context)`, a launcher shortcut and a silent summary notification to open the inspector.
- List screen with search, failed-only filter and clear; detail screen with Overview / Request / Response tabs,
  headers tables, collapsible JSON tree, form tables, dark mode.
- Copy as cURL (plain and redacted), Share (redacted), Copy response body. Headers, fields and query parameters named
  like a token, secret, password or API key are masked by default.
- `InspectorConfig`: body size limit, session size limit, redaction rules for headers, body fields and URL query
  parameters.
- Screen name per call (AndroidX Fragment when present, otherwise the Activity).
- `network-inspector-no-op` with the same public API.

### Compatibility
- minSdk 23 · OkHttp 4.12+ and 5.x · Kotlin consumers 2.2+ (language/API 2.3, stdlib 2.3.21) · Java 17 bytecode.
