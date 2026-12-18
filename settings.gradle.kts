rootProject.name = "backend"

include(
    "bootstrap",
    "middleware",
    "users-domain",
    "users-application",
    "users-infrastructure",
    "tournaments-domain",
    "tournaments-application",
    "tournaments-infrastructure",
    "matches-domain",
    "matches-application",
    "matches-infrastructure"
)

project(":users-domain").projectDir =
    file("users/domain")

project(":users-application").projectDir =
    file("users/application")

project(":users-infrastructure").projectDir =
    file("users/infrastructure")

project(":tournaments-domain").projectDir =
    file("tournaments/domain")

project(":tournaments-application").projectDir =
    file("tournaments/application")

project(":tournaments-infrastructure").projectDir =
    file("tournaments/infrastructure")

project(":matches-domain").projectDir =
    file("matches/domain")

project(":matches-application").projectDir =
    file("matches/application")

project(":matches-infrastructure").projectDir =
    file("matches/infrastructure")
