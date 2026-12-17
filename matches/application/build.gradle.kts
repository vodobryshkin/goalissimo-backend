plugins {
    `java-library`
}

dependencies {
    api(project(":matches-domain"))
    testImplementation("org.mockito:mockito-core")
}
