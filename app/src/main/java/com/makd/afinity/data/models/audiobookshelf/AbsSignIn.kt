package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

private const val PASSWORD_METHOD = "local"
private const val OPENID_METHOD = "openid"
private val HIDDEN_ANCHOR = Regex("<a\\b[^>]*\\bname\\s*=[^>]*>\\s*</a>", RegexOption.IGNORE_CASE)

@Serializable
data class AbsSignInSettings(
    @SerialName("authLoginCustomMessage") private val customMessage: String? = null,
    @SerialName("authActiveAuthMethods")
    private val methods: List<String> = listOf(PASSWORD_METHOD),
    @SerialName("authOpenIDIssuerURL") val issuerUrl: String? = null,
    @SerialName("authOpenIDAuthorizationURL") val authorizeUrl: String? = null,
    @SerialName("authOpenIDTokenURL") val tokenUrl: String? = null,
    @SerialName("authOpenIDUserInfoURL") val userInfoUrl: String? = null,
    @SerialName("authOpenIDJwksURL") val jwksUrl: String? = null,
    @SerialName("authOpenIDLogoutURL") val logoutUrl: String? = null,
    @SerialName("authOpenIDClientID") val clientId: String? = null,
    @SerialName("authOpenIDClientSecret")
    @Serializable(with = IsPresentSerializer::class)
    val hasClientSecret: Boolean = false,
    @SerialName("authOpenIDTokenSigningAlgorithm") val signingAlgorithm: String? = null,
    @SerialName("authOpenIDMobileRedirectURIs") val mobileRedirects: List<String> = emptyList(),
    @SerialName("authOpenIDSubfolderForRedirectURLs") val redirectSubfolder: String? = null,
    @SerialName("authOpenIDButtonText") val buttonText: String? = null,
    @SerialName("authOpenIDMatchExistingBy") val matchExistingBy: String? = null,
    @SerialName("authOpenIDAutoLaunch") val launchesAutomatically: Boolean = false,
    @SerialName("authOpenIDAutoRegister") val registersAutomatically: Boolean = false,
    @SerialName("authOpenIDGroupClaim") val groupClaim: String? = null,
    @SerialName("authOpenIDAdvancedPermsClaim") val permissionsClaim: String? = null,
) {
    val allowsPassword: Boolean
        get() = PASSWORD_METHOD in methods

    val allowsOpenId: Boolean
        get() = OPENID_METHOD in methods

    val message: String
        get() = customMessage.orEmpty().replace(HIDDEN_ANCHOR, "").trim()

    fun methodsWith(allowsPassword: Boolean): List<String> =
        if (allowsPassword) (methods + PASSWORD_METHOD).distinct() else methods - PASSWORD_METHOD

    fun customMessageWith(message: String): String? {
        val hidden = HIDDEN_ANCHOR.findAll(customMessage.orEmpty()).joinToString("") { it.value }
        return (message + hidden).ifEmpty { null }
    }

    override fun toString(): String = "AbsSignInSettings(methods=$methods)"
}

@Serializable
data class AbsServerStatus(@SerialName("authMethods") val methods: List<String> = emptyList()) {
    val allowsPassword: Boolean
        get() = methods.isEmpty() || PASSWORD_METHOD in methods
}

internal object IsPresentSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.makd.afinity.IsPresent", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Boolean = decoder.decodeString().isNotEmpty()

    override fun serialize(encoder: Encoder, value: Boolean) = encoder.encodeString("")
}
