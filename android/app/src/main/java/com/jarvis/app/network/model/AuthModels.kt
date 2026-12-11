package com.jarvis.app.network.model

import com.google.gson.annotations.SerializedName

data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class TokenPair(
    @SerializedName("access_token")  val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("expires_in")    val expiresIn: Int  // seconds
)

data class RefreshTokenRequest(
    @SerializedName("refresh_token") val refreshToken: String
)

data class LogoutRequest(
    @SerializedName("refresh_token") val refreshToken: String
)

data class AuthUser(
    val id: String,
    val name: String,
    val email: String?
)

data class RegisterResponse(
    val user: AuthUser
)

data class LoginResponse(
    val user: AuthUser,
    val tokens: TokenPair
)

data class RefreshResponse(
    val tokens: TokenPair
)
