plugins {
    `java-library`
}

dependencies {
    api(project(":tournaments-domain"))
    testImplementation("org.mockito:mockito-core")
}
