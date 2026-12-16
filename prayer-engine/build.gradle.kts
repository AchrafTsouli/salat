plugins { kotlin("jvm") }
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.batoulapps.adhan:adhan2:0.0.5")
    testImplementation(kotlin("test"))
}


