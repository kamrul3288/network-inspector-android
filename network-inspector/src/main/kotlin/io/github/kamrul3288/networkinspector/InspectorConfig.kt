package io.github.kamrul3288.networkinspector

/**
 * Options for [NetworkInspector.interceptor]. Build one with [Builder]; [DEFAULT] is what you get without.
 *
 * ```
 * val config = InspectorConfig.Builder()
 *     .redactHeaders("X-Session")
 *     .maxBodyBytes(512 * 1024)
 *     .build()
 * ```
 *
 * There is one inspector per process: the configuration of the most recently created interceptor applies.
 */
public class InspectorConfig private constructor(builder: Builder) {

    /** Request and response bodies are stored up to this many bytes; the rest is marked truncated. */
    public val maxBodyBytes: Long = builder.maxBodyBytes

    /** Older calls are dropped once more than this many are recorded. */
    public val maxTransactions: Int = builder.maxTransactions

    /** Header names (case-insensitive) masked in Share and in "Copy as cURL (redacted)". */
    public val redactedHeaders: Set<String> = builder.redactedHeaders.toSet()

    /**
     * Words that mask a JSON or form field in Share and redacted cURL when the field's name contains one
     * (case-insensitive): "token" masks accessToken and refresh_token.
     */
    public val redactedBodyKeys: Set<String> = builder.redactedBodyKeys.toSet()

    public class Builder {
        internal var maxBodyBytes: Long = 256L * 1024
        internal var maxTransactions: Int = 500
        internal val redactedHeaders: MutableSet<String> = DEFAULT_HEADERS.toMutableSet()
        internal val redactedBodyKeys: MutableSet<String> = DEFAULT_BODY_KEYS.toMutableSet()

        public fun maxBodyBytes(bytes: Long): Builder = apply {
            require(bytes > 0) { "maxBodyBytes must be positive" }
            maxBodyBytes = bytes
        }

        public fun maxTransactions(count: Int): Builder = apply {
            require(count > 0) { "maxTransactions must be positive" }
            maxTransactions = count
        }

        /** Adds header names to mask (the defaults stay: Authorization, Cookie, Set-Cookie, …). */
        public fun redactHeaders(vararg names: String): Builder = apply { redactedHeaders += names }

        /** Adds body-field words to mask (the defaults stay: password, token, secret, …). */
        public fun redactBodyKeys(vararg words: String): Builder = apply { redactedBodyKeys += words }

        /** Removes every default and added redaction rule, for headers and bodies. */
        public fun clearRedactions(): Builder = apply {
            redactedHeaders.clear()
            redactedBodyKeys.clear()
        }

        public fun build(): InspectorConfig = InspectorConfig(this)
    }

    public companion object {
        // Declared before DEFAULT: companion properties initialise in order, and Builder reads these.
        private val DEFAULT_HEADERS = setOf(
            "Authorization", "Proxy-Authorization", "Cookie", "Set-Cookie", "X-Api-Key", "X-Auth-Token",
        )
        private val DEFAULT_BODY_KEYS = setOf("password", "passwd", "token", "secret")

        @JvmField
        public val DEFAULT: InspectorConfig = Builder().build()
    }
}
