package io.github.kamrul3288.networkinspector.sample

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.kamrul3288.networkinspector.NetworkInspector
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

/** Fires a variety of calls at httpbin.org so every inspector feature has something to show. */
class MainActivity : Activity() {

    private val client by lazy {
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("Authorization", "Bearer sample-token").build())
            }
            // Last, so the inspector records the final headers.
            .addInterceptor(NetworkInspector.interceptor(this))
            .build()
    }

    /** Another httpbin-like server: adb shell am start -n <package>/.MainActivity --es base http://10.0.2.2:8080 */
    private val base by lazy { intent.getStringExtra("base") ?: "https://httpbin.org" }

    private lateinit var log: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            fitsSystemWindows = true
        }
        fun button(label: String, action: () -> Unit) = column.addView(
            Button(this).apply {
                text = label
                setOnClickListener { action() }
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )

        button("Open Network Inspector") { NetworkInspector.open(this) }
        button("Fire every sample call") { all() }
        button("GET JSON") { get("$base/json") }
        button("POST JSON (with password)") { postJson() }
        button("POST form (refresh token)") { postForm() }
        button("404 Not Found") { get("$base/status/404") }
        button("500 Server Error") { get("$base/status/500") }
        button("gzip response") { get("$base/gzip") }
        button("Image (binary)") { get("$base/image/png") }
        button("Slow (2 s)") { get("$base/delay/2") }
        button("Unknown host (fails)") { get("https://does-not-exist.invalid/") }

        log = TextView(this).apply { setPadding(0, 24, 0, 0) }
        column.addView(log)
        setContentView(ScrollView(this).apply { addView(column) })
    }

    private fun all() {
        get("$base/json")
        postJson()
        postForm()
        get("$base/status/404")
        get("$base/status/500")
        get("$base/gzip")
        get("$base/image/png")
        get("$base/get?page=1&status=open")
        get("https://does-not-exist.invalid/")
    }

    private fun get(url: String) = enqueue(Request.Builder().url(url).build())

    private fun postJson() = enqueue(
        Request.Builder()
            .url("$base/post")
            .post(
                """{"phone":"01700000000","password":"hunter2","trip":{"from":"ঢাকা","to":"চট্টগ্রাম","seats":[1,2]}}"""
                    .toRequestBody("application/json; charset=utf-8".toMediaType()),
            )
            .build(),
    )

    private fun postForm() = enqueue(
        Request.Builder()
            .url("$base/post")
            .post(FormBody.Builder().add("refreshToken", "abc.def.ghi").add("lang", "bn").build())
            .build(),
    )

    private fun enqueue(request: Request) {
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = show("${request.method} ${request.url.encodedPath} → ${e.javaClass.simpleName}")
            override fun onResponse(call: Call, response: Response) {
                response.use { show("${request.method} ${request.url.encodedPath} → ${it.code}") }
            }
        })
    }

    private fun show(line: String) = runOnUiThread { log.append(line + "\n") }
}
