plugins { `java-library` }

repositories { mavenCentral() }

dependencyLocking { lockAllConfigurations() }

dependencies {
    implementation(platform("com.fasterxml.jackson:jackson-bom:2.15.2"))
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("com.google.code.gson:gson") {
        version { strictly("[2.8, 2.9[") }
        because("the wire format changed in 2.9")
    }
    constraints { implementation("org.slf4j:slf4j-api:1.7.36") }
    runtimeOnly("org.slf4j:slf4j-simple:1.7.30")
}
