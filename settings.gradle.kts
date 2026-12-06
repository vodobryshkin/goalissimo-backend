rootProject.name = "backend"

include(
    "bootstrap",
    "middleware",
    "users-domain",
    "users-application",
    "users-infrastructure",
    "tournaments-domain"
)

project(":users-domain").projectDir =
    file("users/domain")

project(":users-application").projectDir =
    file("users/application")

project(":users-infrastructure").projectDir =
    file("users/infrastructure")

project(":tournaments-domain").projectDir =
    file("tournaments/domain")
