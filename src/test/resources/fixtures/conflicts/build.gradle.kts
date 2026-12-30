plugins { `java-library` }

repositories { mavenCentral() }

dependencies {
    api("org.apache.commons:commons-text:1.10.0")
    implementation("org.apache.commons:commons-lang3:3.9")
    implementation("ch.qos.logback:logback-classic:1.2.11")
    implementation("org.slf4j:slf4j-api:1.7.30")
    runtimeOnly("org.slf4j:jul-to-slf4j:1.7.+")
}
