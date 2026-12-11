package com.jarvis.app.network

import com.jarvis.app.auth.AuthRepository
import dagger.Lazy
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adds `Authorization: Bearer <access_token>` to every request that does not
 * target the public auth endpoints (/auth/register, /auth/login, /auth/refresh).
 *
 * On a 401 response the interceptor attempts a single token refresh and retries
 * the request once. If the refresh also fails the user is logged out.
 *
 * Uses dagger.Lazy to break the circular dependency:
 *   AuthInterceptor → OkHttpClient → Retrofit → JarvisApi → AuthRepository → AuthInterceptor
 */
@Singleton
class AuthInterceptor @Inject constructor(
    private val authRepositoryProvider: Lazy<AuthRepository>
) : Interceptor {

    private val authRepository: AuthRepository get() = authRepositoryProvider.get()

    private val publicPaths = setOf(
        "api/v1/auth/register",
        "api/v1/auth/login",
        "api/v1/auth/refresh"
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath.trimStart('/')

        // Skip auth header for public endpoints.
        if (publicPaths.any { path.startsWith(it) }) {
            return chain.proceed(request)
        }

        val token = authRepository.accessToken
        val authedRequest = if (token != null) {
            request.newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            request
        }

        val response = chain.proceed(authedRequest)

        // On 401, try refreshing once then retry.
        if (response.code == 401 && token != null) {
            response.close()
            val refreshResult = runBlocking { authRepository.refresh() }
            if (refreshResult.isSuccess) {
                val newToken = authRepository.accessToken ?: return chain.proceed(request)
                val retried = request.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
                return chain.proceed(retried)
            }
            // Refresh failed — session cleared inside authRepository.refresh().
        }

        return response
    }
}
