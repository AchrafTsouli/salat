plugins { kotlin("jvm") }
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.batoulapps.adhan:adhan:1.2.1")
    testImplementation(kotlin("test"))
}
