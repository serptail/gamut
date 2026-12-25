package com.gamut.core.sync

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders
import io.ktor.http.encodedPath

private const val MISSING_SESSION = "No user session for a request that needs one"

internal fun sessionGuard(anonKey: String) =
    createClientPlugin("SessionGuard") {
        onRequest { request, _ ->
            val path = request.url.encodedPath
            val needsUser =
                (path.contains("/rest/v1/") && !path.endsWith("/rpc/ping")) || path.contains("/functions/v1/")
            if (needsUser && request.headers[HttpHeaders.Authorization] == "Bearer $anonKey") {
                throw IllegalStateException(MISSING_SESSION)
            }
        }
    }

/** supabase-kt rewraps the exception and drops the cause, so only the message survives. */
internal fun Throwable.isMissingSession(depth: Int = 0): Boolean {
    if (depth > 6) return false
    if (message.orEmpty().contains(MISSING_SESSION)) return true
    return cause?.isMissingSession(depth + 1) == true || suppressed.any { it.isMissingSession(depth + 1) }
}
