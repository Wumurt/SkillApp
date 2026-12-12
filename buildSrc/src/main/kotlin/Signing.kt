@Suppress("unused")
object Signing {
    val keyPath = System.getenv("SKILLAPP_KEYSTORE")
        ?: "${System.getProperty("user.home")}/keystores/skillapp-wumurt-release.jks"
    const val keyAlias = "skillapp"
    val storePassword = System.getenv("SKILLAPP_STORE_PASSWORD")
    val keyPassword = System.getenv("SKILLAPP_KEY_PASSWORD")
}
