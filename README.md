# Network Inspector for Android

See every HTTP call your app makes, on the device: a searchable list, full request and response headers,
bodies as a collapsible, colour-coded JSON tree, "Copy as cURL", and a redacted report to share with your
backend team.

- **One line to add**: an OkHttp `Interceptor`. Works with Retrofit, Ktor (OkHttp engine), Coil, or plain OkHttp.
- **Nothing to set up**: no `Application` code; the screens, notification and launcher shortcut come with it.
- **Starts clean**: calls live in the inspector's own small database, deleted on every cold start.
- **Stays out of your build**: no AndroidX, Room, Material or coroutines dependency — only the Kotlin stdlib.
- **Out of your release**: a `network-inspector-no-op` artifact with the same API for the builds you ship.

<p align="center">
  <img src="docs/images/list.png" width="24%" alt="List of recorded calls with status, path, duration, size and screen">
  <img src="docs/images/request.png" width="24%" alt="Request tab: URL, query parameters, headers and JSON body">
  <img src="docs/images/response.png" width="24%" alt="Response tab: status and a colour-coded, collapsible JSON tree">
  <img src="docs/images/dark.png" width="24%" alt="The same response in dark mode">
</p>
<p align="center"><em>Every call · the request · the response · dark mode (demo data)</em></p>

**Read the story:** [See Every API Call Your Android App Makes, Right on the Phone](https://medium.com/@kamrulhasan3288/see-every-api-call-your-android-app-makes-right-on-the-phone-98728d4d3a09)
(Medium, 4 min), on why it exists and what building it taught me.

| | |
|---|---|
| Artifacts | `io.github.kamrul3288:network-inspector` · `io.github.kamrul3288:network-inspector-no-op` |
| Android | minSdk 23. Checked on Android 6 (with its original 2015 WebView) and Android 17. |
| OkHttp | 4.12+ and 5.x (your app's own OkHttp is used) |
| Kotlin (if your app uses Kotlin) | 2.2 or newer. Java apps work too. |

> **It records secrets.** Auth headers, tokens and full bodies are stored on the device in plain text.
> Add the real artifact only to debug/dev builds, and use `network-inspector-no-op` for everything you ship.

## Open the inspector

<img src="docs/images/open.png" width="260" align="right" alt="Long-press menu of an app icon with the Network Inspector entry">

Your app gets no new button or screen. Open the inspector in any of these ways:

1. **Long-press your app's icon** in the launcher and tap **Network Inspector**. Drag that entry onto the home screen
   to keep it as an icon of its own (Android 7.1+).
2. **Tap the notification.** A silent "Network Inspector: 8 calls · 3 failed" appears once your app makes a call, if
   the app may post notifications.
3. **From your own code**, for example a debug menu: `NetworkInspector.open(context)`. On Android 6 and 7.0, which
   have no launcher shortcuts, use this or the notification.

<br clear="right">

## What you get

- **List** — method, path, status colour, duration, size, host, and the screen (Fragment or Activity) that made
  the call. Search by path, host, status, method or screen; "Failed only" filter; Clear.
- **Detail** — Overview / Request / Response tabs: URL with query parameters, headers as a table, bodies as a
  JSON tree (tap to fold, Expand all / Collapse all), form bodies as a table, binary and multipart bodies
  described instead of stored. Dark mode.
- **Share** — "Copy as cURL" to replay a call, "Copy as cURL (redacted)" and "Share (redacted)" with
  credentials masked, "Copy response body".
- **Token refresh visibility** — a call OkHttp retried after a `401` shows the code it followed up on.

## Install

The library is on Maven Central. Most projects already have `mavenCentral()` in their repositories; use `0.1.0` as
`<version>` below.

Pick the setup that matches your app.

### 1. App with build flavors (e.g. `dev` / `prod`)

The inspector exists only in the flavor you test with; the other flavor has nothing.

```kotlin
// app/build.gradle.kts
dependencies {
    "devImplementation"("io.github.kamrul3288:network-inspector:<version>")
}
```

Put the code that adds the interceptor in that flavor's source set (`app/src/dev/...`), for example a Hilt
module that contributes it to a set your network module reads:

```kotlin
// core/network: declare a (possibly empty) set and add its interceptors last
@Qualifier annotation class DebugInterceptor

@Module @InstallIn(SingletonComponent::class)
interface DebugInterceptorsModule {
    @Multibinds @DebugInterceptor fun debugInterceptors(): Set<Interceptor>
}

// ...in your OkHttpClient provider:
debugInterceptors.forEach { builder.addInterceptor(it) }

// app/src/dev/kotlin/.../DevToolsModule.kt — exists only in the dev flavor
@Module @InstallIn(SingletonComponent::class)
object DevToolsModule {
    @Provides @IntoSet @DebugInterceptor
    fun networkInspector(@ApplicationContext context: Context): Interceptor = NetworkInspector.interceptor(context)
}
```

### 2. App without flavors (single- or multi-module)

Use the real artifact in debug and the no-op in release, in the module that builds your `OkHttpClient`:

```kotlin
dependencies {
    debugImplementation("io.github.kamrul3288:network-inspector:<version>")
    releaseImplementation("io.github.kamrul3288:network-inspector-no-op:<version>")
}
```

```kotlin
val client = OkHttpClient.Builder()
    .addInterceptor(authInterceptor)
    .addInterceptor(NetworkInspector.interceptor(context)) // last: sees the final headers
    .build()
```

In a multi-module app this goes in the module that owns the client (e.g. `:core:network`); library modules
have `debug`/`release` build types too. Custom build types (say `qa`) need their own line —
`"qaImplementation"(...)` — or `matchingFallbacks`.

### Koin, manual DI, Compose

It is a plain `Interceptor`, so it fits any DI. Koin: `single { OkHttpClient.Builder().addInterceptor(NetworkInspector.interceptor(androidContext())).build() }`.
The inspector's screens are their own Activities, so it works the same in Compose and View apps.

### Ktor

```kotlin
HttpClient(OkHttp) {
    engine { addInterceptor(NetworkInspector.interceptor(context)) }
}
```

Only OkHttp is supported: calls made through `HttpURLConnection` or other Ktor engines are not recorded.

### Java

```java
OkHttpClient client = new OkHttpClient.Builder()
        .addInterceptor(NetworkInspector.interceptor(context))
        .build();
```

## Configure

```kotlin
val config = InspectorConfig.Builder()
    .maxBodyBytes(512 * 1024)        // stored per body; default 256 KB
    .maxTransactions(1_000)          // kept per session; default 500
    .redactHeaders("X-Session-Id")   // added to Authorization, Cookie, Set-Cookie, X-Api-Key, …
    .redactKeys("pin")               // any field, query parameter or header whose name contains it; adds to password, token, secret, api-key
    .build()

NetworkInspector.interceptor(context, config)
```

There is one inspector per process; the configuration of the most recently created interceptor applies.
Redaction affects what leaves the device (Share, redacted cURL); the screens always show everything.

**Turn off the extras** by overriding resources in your app (e.g. `src/debug/res/values/bools.xml`):

```xml
<resources>
    <bool name="ni_show_notification">false</bool>
    <bool name="ni_show_shortcut">false</bool>
</resources>
```

The notification needs your app's notification permission (Android 13+); without it, it is silently skipped.

## How it behaves

- Calls are written by the interceptor on OkHttp's threads; the screens read on a background thread.
- A call appears as soon as it starts ("…") and updates when the response or failure arrives. Timeouts and
  offline errors are recorded, and the original exception still reaches your code.
- Response bodies are read with `peekBody`, so your code still receives the full body.
- Bodies larger than `maxBodyBytes` are stored truncated; images, other binary bodies and multipart uploads are
  described (type and size), not stored.
- The database file is deleted the first time the inspector opens it in a new process, i.e. on every cold
  start. The inspector's screens run in their own task and never touch your back stack.
- In a non-debuggable build the inspector logs a warning once: that is your reminder to use the no-op there.

## Compatibility policy

Everything this library pushes onto your app is kept as low as possible, and raising any of it is a
deliberate change called out in the [changelog](CHANGELOG.md): minSdk (23), the published Kotlin
language/API level (2.3, readable by Kotlin 2.2+), the Kotlin stdlib it declares (2.3.21) and the OkHttp API it
compiles against (4.12). The library itself is built with the latest toolchain. The public API is checked on
every change (`./gradlew apiCheck`); `network-inspector` and `network-inspector-no-op` always expose the same API.

## Contributing

Issues and pull requests are welcome — see [CONTRIBUTING.md](CONTRIBUTING.md). Security reports:
[SECURITY.md](SECURITY.md).

## License

```
Copyright 2026 Kamrul Hasan

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
