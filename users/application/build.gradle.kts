plugins {
    `java-library`
}

dependencies {
    implementation(project(":users-domain"))
    testImplementation("org.mockito:mockito-core")
}