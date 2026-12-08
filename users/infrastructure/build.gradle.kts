import groovy.json.JsonOutput
import groovy.json.JsonSlurper

plugins {
    `java-library`
    id("com.github.shalousun.smart-doc")
}

val mapstructVersion = "1.6.3"

dependencies {
    implementation(project(":middleware"))

    implementation(project(":users-domain"))
    implementation(project(":users-application"))

    implementation("org.mapstruct:mapstruct:$mapstructVersion")
    annotationProcessor("org.mapstruct:mapstruct-processor:$mapstructVersion")
    annotationProcessor("org.projectlombok:lombok-mapstruct-binding:0.2.0")

    implementation(
        "org.springframework.boot:spring-boot-starter-webmvc"
    )
    implementation(
        "org.springframework.boot:spring-boot-starter-jdbc"
    )
    implementation(
        "org.springframework.boot:spring-boot-starter-data-jpa"
    )
    implementation(
        "org.springframework.boot:spring-boot-starter-validation"
    )
    implementation(
        "org.springframework.boot:spring-boot-starter-liquibase"
    )
    implementation("org.springframework.security:spring-security-crypto")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")

    runtimeOnly("org.bouncycastle:bcprov-jdk18on:1.87")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation(
        "org.springframework.boot:spring-boot-starter-test"
    )
    testImplementation(
        "org.springframework.security:spring-security-test"
    )
}

smartdoc {
    configFile = rootProject.file(
        "bootstrap/src/main/resources/smart-doc.json"
    )
}

tasks.named("build") {
    dependsOn("smartDocOpenApi")
}


// Smart-doc 4.0.0 всегда помечает успешный ответ статусом 200.
tasks.named("smartDocOpenApi") {
    val specFile = layout.buildDirectory.file("docs/openapi/openapi.json")
    doLast {
        val file = specFile.get().asFile
        val document = JsonSlurper().parse(file) as Map<*, *>
        val paths = document["paths"] as Map<*, *>
        val registration = paths["/api/v1/users/register"] as Map<*, *>
        val post = registration["post"] as Map<*, *>
        @Suppress("UNCHECKED_CAST")
        val requestBody = post["requestBody"] as MutableMap<String, Any>
        requestBody["required"] = true
        val requestContent = requestBody["content"] as Map<*, *>
        val requestMedia = requestContent["application/json"] as Map<*, *>
        val requestRef = requestMedia["schema"] as Map<*, *>
        val components = document["components"] as Map<*, *>
        val schemas = components["schemas"] as Map<*, *>
        val schemaName = (requestRef["\$ref"] as String).substringAfterLast('/')
        @Suppress("UNCHECKED_CAST")
        val requestSchema = schemas[schemaName] as MutableMap<String, Any>
        val commonProfileFields = listOf("requestedRole", "fullName", "email", "gender")
        val roleProfiles = mapOf(
            "PLAYER" to "player",
            "COACH" to "coach",
            "REFEREE" to "referee",
            "ORGANIZER" to "organizer"
        )
        val profileFields = roleProfiles.values
        fun forbidFields(fields: Collection<String>) =
            mapOf("anyOf" to fields.map { mapOf("required" to listOf(it)) })

        val basicRequest = mapOf("not" to forbidFields(commonProfileFields + profileFields))
        val roleRequests = roleProfiles.map { (role, profileField) ->
            mapOf(
                "required" to commonProfileFields + profileField,
                "properties" to mapOf("requestedRole" to mapOf("const" to role)),
                "not" to forbidFields(profileFields - profileField)
            )
        }
        requestSchema["oneOf"] = listOf(basicRequest) + roleRequests
        @Suppress("UNCHECKED_CAST")
        val responses = post["responses"] as MutableMap<String, Any>
        val success = (responses.remove("200") ?: responses.getValue("201")) as Map<*, *>
        val successContent = success["content"] as Map<*, *>
        responses["201"] = mapOf(
            "description" to "Учётная запись создана",
            "content" to mapOf("application/json" to successContent.values.single())
        )

        val problemSchema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "status" to mapOf("type" to "integer"),
                "detail" to mapOf("type" to "string")
            )
        )
        fun problemResponse(description: String) = mapOf(
            "description" to description,
            "content" to mapOf("application/problem+json" to mapOf("schema" to problemSchema))
        )
        mapOf(
            "400" to "Некорректный запрос",
            "404" to "Выбранная команда не найдена",
            "409" to "Логин или e-mail уже занят"
        )
            .forEach { (status, description) ->
                responses[status] = problemResponse(description)
            }

        fun useJsonContent(response: MutableMap<String, Any>) {
            val content = response["content"] as Map<*, *>
            response["content"] = mapOf("application/json" to content.values.single())
        }

        @Suppress("UNCHECKED_CAST")
        val login = (paths["/api/v1/auth/login"] as Map<*, *>)["post"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val loginRequest = login["requestBody"] as MutableMap<String, Any>
        loginRequest["required"] = true
        @Suppress("UNCHECKED_CAST")
        val loginResponses = login["responses"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val loginSuccess = loginResponses.getValue("200") as MutableMap<String, Any>
        useJsonContent(loginSuccess)
        val tokenHeaders = mapOf(
            "Authorization" to mapOf(
                "description" to "Bearer-токен доступа с ролями пользователя, действует 5 минут по умолчанию",
                "schema" to mapOf("type" to "string")
            ),
            "X-Refresh-Token" to mapOf(
                "description" to "Секрет обновления. Срок сеанса составляет 7 дней с момента входа.",
                "schema" to mapOf("type" to "string")
            ),
            "Cache-Control" to mapOf("schema" to mapOf("type" to "string", "const" to "no-store"))
        )
        loginSuccess["headers"] = tokenHeaders
        loginResponses["400"] = problemResponse("Некорректный запрос")
        loginResponses["401"] = problemResponse("Неверный логин или пароль")

        fun sessionOperation(path: String): MutableMap<String, Any> {
            @Suppress("UNCHECKED_CAST")
            val operation = (paths[path] as Map<*, *>)["post"] as MutableMap<String, Any>
            @Suppress("UNCHECKED_CAST")
            val body = operation["requestBody"] as MutableMap<String, Any>
            body["required"] = true
            @Suppress("UNCHECKED_CAST")
            val responses = operation["responses"] as MutableMap<String, Any>
            responses["400"] = problemResponse("Некорректный запрос")
            responses["401"] = problemResponse("Сеанс или секрет обновления недействителен")
            return responses
        }

        val refreshResponses = sessionOperation("/api/v1/auth/refresh")
        @Suppress("UNCHECKED_CAST")
        val refreshSuccess = refreshResponses.getValue("200") as MutableMap<String, Any>
        useJsonContent(refreshSuccess)
        refreshSuccess["headers"] = tokenHeaders

        val logoutResponses = sessionOperation("/api/v1/auth/logout")
        logoutResponses.remove("200")
        logoutResponses["204"] = mapOf(
            "description" to "Сеанс завершён. Выданный access JWT действует до истечения своего срока."
        )

        @Suppress("UNCHECKED_CAST")
        val me = (paths["/api/v1/auth/me"] as Map<*, *>)["get"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val meResponses = me["responses"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val meSuccess = meResponses.getValue("200") as MutableMap<String, Any>
        useJsonContent(meSuccess)
        meResponses["401"] = mapOf("description" to "Требуется действительный JWT")
        meResponses["403"] = mapOf("description" to "Требуется базовая роль")
        me["security"] = listOf(mapOf("bearerAuth" to emptyList<String>()))
        @Suppress("UNCHECKED_CAST")
        val securityComponents = components as MutableMap<String, Any>
        securityComponents["securitySchemes"] = mapOf("bearerAuth" to mapOf(
            "type" to "http", "scheme" to "bearer", "bearerFormat" to "JWT"
        ))
        file.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(document), true) + "\n")
    }
}
