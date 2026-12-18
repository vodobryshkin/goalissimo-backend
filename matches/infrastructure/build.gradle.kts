plugins {
    `java-library`
}

dependencies {
    implementation(project(":matches-application"))
    implementation(project(":tournaments-infrastructure"))
    implementation(project(":users-infrastructure"))

    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
}
