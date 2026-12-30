plugins { `java-library` }

repositories { mavenCentral() }

configurations.all {
    resolutionStrategy.dependencySubstitution {
        substitute(module("commons-logging:commons-logging"))
            .using(module("org.slf4j:jcl-over-slf4j:1.7.36"))
    }
}

dependencies {
    implementation(project(":lib"))
    implementation("org.apache.httpcomponents:httpclient:4.5.14")
    implementation("io.github.trysac:does-not-exist:1.0")
}
