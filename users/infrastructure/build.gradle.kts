import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import io.github.smartdoc.gradle.task.DocBaseTask

plugins {
    `java-library`
    id("com.github.shalousun.smart-doc")
}

val mapstructVersion = "1.6.3"

dependencies {
    implementation(platform("software.amazon.awssdk:bom:2.61.4"))
    implementation("software.amazon.awssdk:s3") {
        exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
        exclude(group = "software.amazon.awssdk", module = "apache5-client")
    }
    implementation("software.amazon.awssdk:url-connection-client")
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

val apiDocConfig = rootProject.file("bootstrap/src/main/resources/smart-doc.json")
val resolvedApiDocConfig = layout.buildDirectory.file("smart-doc/config.json")
val prepareApiDocConfig = tasks.register("prepareApiDocConfig") {
    val repositoryRoot = rootProject.projectDir
    inputs.file(apiDocConfig)
    inputs.property("repositoryRoot", repositoryRoot.absolutePath)
    outputs.file(resolvedApiDocConfig)
    doLast {
        @Suppress("UNCHECKED_CAST")
        val config = JsonSlurper().parse(apiDocConfig) as MutableMap<String, Any>
        config["sourceCodePaths"] = (config["sourceCodePaths"] as List<*>).map { source ->
            val path = (source as Map<*, *>)["path"] as String
            mapOf("path" to repositoryRoot.resolve(path).absolutePath)
        }
        val file = resolvedApiDocConfig.get().asFile
        file.parentFile.mkdirs()
        file.writeText(JsonOutput.toJson(config))
    }
}

smartdoc {
    configFile = resolvedApiDocConfig.get().asFile
}

tasks.withType<DocBaseTask>().configureEach {
    dependsOn(prepareApiDocConfig)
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
        fun problemResponse(description: String, schema: Map<*, *> = problemSchema) = mapOf(
            "description" to description,
            "content" to mapOf("application/problem+json" to mapOf("schema" to schema))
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

        fun imageResource(path: String) {
            val binary = mapOf("type" to "string", "format" to "binary")
            val location = mapOf("Location" to mapOf("schema" to mapOf("type" to "string", "format" to "uri-reference")))
            for (method in listOf("get", "put")) {
                @Suppress("UNCHECKED_CAST")
                val operation = (paths[path] as Map<*, *>)[method] as MutableMap<String, Any>
                operation["security"] = listOf(mapOf("bearerAuth" to emptyList<String>()))
                val errors = mutableMapOf(
                    "401" to mapOf("description" to "Требуется действительный JWT"),
                    "403" to mapOf("description" to "Нет доступа к изображению владельца"),
                    "404" to problemResponse("Владелец или изображение отсутствует"),
                    "503" to problemResponse("Недоступен бакет или не удалось прочитать либо сохранить ссылку")
                )
                if ("{teamId}" in path) {
                    operation["parameters"] = listOf(mapOf(
                        "in" to "path", "name" to "teamId", "required" to true,
                        "schema" to mapOf("type" to "integer", "format" to "int64", "minimum" to 1)
                    ))
                    errors["400"] = mapOf("description" to "Требуется положительный teamId")
                }
                if (method == "get") {
                    operation["responses"] = errors + mapOf(
                        "200" to mapOf("description" to "Исходные байты", "content" to
                            listOf("image/png", "image/jpeg").associateWith { mapOf("schema" to binary) }),
                        "307" to mapOf("description" to "Ранее сохранённая ссылка", "headers" to location)
                    )
                } else {
                    val file = binary + ("description" to "PNG или JPEG, до 1 МиБ и 4 194 304 пикселей")
                    val form = mapOf("type" to "object", "required" to listOf("file"), "properties" to mapOf("file" to file))
                    operation["requestBody"] = mapOf("required" to true, "content" to
                        mapOf("multipart/form-data" to mapOf("schema" to form)))
                    operation["responses"] = errors + mapOf(
                        "204" to mapOf("description" to "Изображение сохранено", "headers" to location),
                        "400" to problemResponse("Файл отсутствует или пуст"),
                        "413" to mapOf("description" to "Превышен лимит байтов или пикселей"),
                        "415" to mapOf("description" to "Требуется multipart с изображением PNG или JPEG")
                    )
                }
            }
        }
        imageResource("/api/v1/auth/me/avatar")
        imageResource("/api/v1/teams/{teamId}/logo")

        val roleApplications = "/api/v1/users/role-applications"
        val roleApplicationErrors = mapOf(
            "400" to "Некорректный запрос",
            "403" to "Недостаточно прав для рассмотрения заявки",
            "404" to "Заявка, учётная запись или команда не найдена",
            "409" to "Конфликт заявки или назначенной роли"
        )
        @Suppress("UNCHECKED_CAST")
        fun media(container: Map<*, *>) =
            (container["content"] as Map<*, *>)["application/json"] as MutableMap<String, Any>

        @Suppress("UNCHECKED_CAST")
        fun definition(reference: Map<*, *>): MutableMap<String, Any> {
            val name = (reference["\$ref"] as String).substringAfterLast('/')
            return schemas[name] as MutableMap<String, Any>
        }

        @Suppress("UNCHECKED_CAST")
        fun model(reference: Map<*, *>) = definition(reference)["properties"] as MutableMap<String, Any>

        fun stringEnum(vararg values: String) = mapOf("type" to "string", "enum" to values.toList())

        fun roleApplicationOperation(
            path: String, method: String, successCode: String, vararg errors: String
        ): MutableMap<String, Any> {
            @Suppress("UNCHECKED_CAST")
            val operation = (paths[path] as Map<*, *>)[method] as MutableMap<String, Any>
            operation["security"] = listOf(mapOf("bearerAuth" to emptyList<String>()))
            if (method == "post") {
                @Suppress("UNCHECKED_CAST")
                val body = operation["requestBody"] as MutableMap<String, Any>
                body["required"] = true
                media(body).remove("examples")
            }
            @Suppress("UNCHECKED_CAST")
            val responses = operation["responses"] as MutableMap<String, Any>
            @Suppress("UNCHECKED_CAST")
            val success = responses.getValue("200") as MutableMap<String, Any>
            useJsonContent(success)
            media(success).remove("examples")
            if (successCode == "201") {
                responses.remove("200")
                success["description"] = "Заявка принята и ожидает рассмотрения"
                responses[successCode] = success
            }
            responses["401"] = mapOf("description" to "Требуется действительный JWT")
            errors.forEach { code -> responses[code] = problemResponse(roleApplicationErrors.getValue(code)) }
            return operation
        }
        val submission = roleApplicationOperation(roleApplications, "post", "201", "400", "404", "409")
        roleApplicationOperation("$roleApplications/mine", "get", "200")
        roleApplicationOperation("$roleApplications/pending", "get", "200", "403")
        val decision = roleApplicationOperation(
            "$roleApplications/{applicationId}/decision", "post", "200", "400", "403", "404", "409"
        )

        val requestFields = model(media(submission["requestBody"] as Map<*, *>)["schema"] as Map<*, *>)
        val requestRoles = stringEnum("ROLE_PLAYER", "ROLE_COACH", "ROLE_REFEREE")
        val handedness = stringEnum("LEFT", "RIGHT", "BOTH")
        val idSchema = mapOf("type" to "integer", "format" to "int64")
        requestFields["role"] = requestRoles
        model(requestFields["player"] as Map<*, *>)["handedness"] = handedness

        val submitSuccess = (submission["responses"] as Map<*, *>)["201"] as Map<*, *>
        val resultFields = model(media(submitSuccess)["schema"] as Map<*, *>)
        resultFields["id"] = idSchema
        resultFields["applicantId"] = idSchema
        resultFields["role"] = requestRoles
        resultFields["status"] = stringEnum("PENDING", "APPROVED", "REJECTED")
        val submittedProfile = model(resultFields["profile"] as Map<*, *>)
        submittedProfile["handedness"] = handedness
        submittedProfile["activeSince"] = mapOf("type" to "string", "format" to "date")
        submittedProfile["teamId"] = idSchema

        @Suppress("UNCHECKED_CAST")
        val decisionId = (decision["parameters"] as List<*>).single() as MutableMap<String, Any>
        decisionId["schema"] = idSchema

        @Suppress("UNCHECKED_CAST")
        val tournament = (paths["/api/v1/tournaments"] as Map<*, *>)["post"] as MutableMap<String, Any>
        tournament["security"] = listOf(mapOf("bearerAuth" to emptyList<String>()))
        @Suppress("UNCHECKED_CAST")
        val tournamentBody = tournament["requestBody"] as MutableMap<String, Any>
        tournamentBody["required"] = true
        media(tournamentBody).remove("examples")
        val tournamentRequest = media(tournamentBody)["schema"] as Map<*, *>
        val format = stringEnum("CHAMPIONSHIP", "CUP", "CUP_WITH_GROUP_STAGE")
        val positiveInteger = mapOf("type" to "integer", "format" to "int32", "minimum" to 1)
        fun tournamentFields(fields: MutableMap<String, Any>) {
            fields["title"] = mapOf("type" to "string", "minLength" to 1, "description" to "Название турнира")
            fields["format"] = format
            fields["playersPerTeam"] = positiveInteger
            fields["plannedTeamCount"] = positiveInteger
            fields["description"] = mapOf("type" to listOf("string", "null"))
            fields["startDate"] = mapOf("type" to listOf("string", "null"), "format" to "date")
            fields["groupCount"] = positiveInteger + ("type" to listOf("integer", "null"))
        }
        tournamentFields(model(tournamentRequest))
        definition(tournamentRequest).putAll(mapOf(
            "if" to mapOf("properties" to mapOf("format" to mapOf("const" to "CUP_WITH_GROUP_STAGE"))),
            "then" to mapOf("required" to listOf("groupCount"), "properties" to mapOf("groupCount" to positiveInteger)),
            "else" to mapOf("properties" to mapOf("groupCount" to mapOf("type" to "null")))
        ))

        @Suppress("UNCHECKED_CAST")
        val tournamentResponses = tournament["responses"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val tournamentSuccess = tournamentResponses.remove("200") as MutableMap<String, Any>
        tournamentSuccess["description"] = "Турнир создан"
        useJsonContent(tournamentSuccess)
        media(tournamentSuccess).remove("examples")
        val tournamentResponse = media(tournamentSuccess)["schema"] as Map<*, *>
        val tournamentResult = model(tournamentResponse)
        tournamentFields(tournamentResult)
        tournamentResult["id"] = idSchema
        definition(tournamentResponse)["required"] = listOf("id", "title", "playersPerTeam", "plannedTeamCount", "format")
        tournamentResponses["201"] = tournamentSuccess
        tournamentResponses["400"] = problemResponse("Некорректные параметры турнира")
        tournamentResponses["401"] = mapOf(
            "description" to "Требуется действительный JWT",
            "headers" to mapOf("WWW-Authenticate" to mapOf("schema" to mapOf("type" to "string")))
        )
        tournamentResponses["403"] = problemResponse(
            "Требуется ROLE_ORGANIZER. При отсутствии профиля ответ содержит код ORGANIZER_PROFILE_NOT_FOUND"
        )

        val teamsPath = "/api/v1/tournaments/{tournamentId}/teams"
        fun teamsOperation(path: String, method: String, description: String): MutableMap<String, Any> {
            @Suppress("UNCHECKED_CAST")
            val operation = (paths[path] as Map<*, *>)[method] as MutableMap<String, Any>
            operation["security"] = listOf(mapOf("bearerAuth" to emptyList<String>()))
            operation.remove("requestBody")
            @Suppress("UNCHECKED_CAST")
            val parameters = operation["parameters"] as List<MutableMap<String, Any>>
            parameters.forEach { parameter ->
                parameter["schema"] = idSchema + ("minimum" to 1)
                parameter["example"] = 1
            }

            @Suppress("UNCHECKED_CAST")
            val responses = operation["responses"] as MutableMap<String, Any>
            @Suppress("UNCHECKED_CAST")
            val success = responses.getValue("200") as MutableMap<String, Any>
            useJsonContent(success)
            success["description"] = description
            media(success).remove("examples")
            responses["400"] = problemResponse("Некорректный идентификатор в пути")
            responses["401"] = tournamentResponses.getValue("401")
            responses["403"] = problemResponse("Требуется ROLE_ORGANIZER и профиль организатора турнира")
            responses["404"] = problemResponse(when (method) {
                "put" -> "Турнир или команда отсутствуют"
                "delete" -> "Турнир отсутствует или команда не входит в его состав"
                else -> "Турнир отсутствует"
            })
            if (method != "get") {
                responses["409"] = problemResponse("Турнир начался или жеребьёвка уже утверждена")
            }
            @Suppress("UNCHECKED_CAST")
            return media(success)["schema"] as MutableMap<String, Any>
        }

        val selectionSchema = teamsOperation(teamsPath, "get", "Состав турнира и доступные команды")
        val rosterSchema = teamsOperation("$teamsPath/{teamId}", "put", "Текущий состав турнира")
        val removalSchema = teamsOperation("$teamsPath/{teamId}", "delete", "Обновлённый состав турнира")
        val teamSchema = rosterSchema["items"] as Map<*, *>
        model(teamSchema)["id"] = idSchema
        definition(teamSchema)["required"] = listOf("id", "title")
        removalSchema["items"] = teamSchema
        val selectionFields = listOf("participants", "availableTeams")
        definition(selectionSchema)["required"] = selectionFields
        val selectionProperties = model(selectionSchema)
        selectionFields.forEach { name ->
            @Suppress("UNCHECKED_CAST")
            val field = selectionProperties[name] as MutableMap<String, Any>
            field["items"] = teamSchema
        }

        val teamApplicationsPath = "/api/v1/tournaments/{tournamentId}/team-applications"
        @Suppress("UNCHECKED_CAST")
        val submitApplication = (paths[teamApplicationsPath] as Map<*, *>)["post"] as MutableMap<String, Any>
        submitApplication["security"] = listOf(mapOf("bearerAuth" to emptyList<String>()))
        val positiveId = idSchema + ("minimum" to 1)
        @Suppress("UNCHECKED_CAST")
        val applicationParameters = submitApplication["parameters"] as List<MutableMap<String, Any>>
        applicationParameters.single()["schema"] = positiveId
        applicationParameters.single()["example"] = 1

        @Suppress("UNCHECKED_CAST")
        val applicationBody = submitApplication["requestBody"] as MutableMap<String, Any>
        applicationBody["required"] = true
        media(applicationBody).remove("examples")
        val applicationRequest = media(applicationBody)["schema"] as Map<*, *>
        definition(applicationRequest)["required"] = listOf("teamId")
        model(applicationRequest)["teamId"] = positiveId

        @Suppress("UNCHECKED_CAST")
        val applicationResponses = submitApplication["responses"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val applicationSuccess = applicationResponses.getValue("200") as MutableMap<String, Any>
        applicationSuccess["description"] = "Заявка зарегистрирована. При повторе возвращается та же заявка"
        useJsonContent(applicationSuccess)
        media(applicationSuccess).remove("examples")
        val applicationResult = media(applicationSuccess)["schema"] as Map<*, *>
        val applicationFields = listOf("id", "tournamentId", "teamId")
        definition(applicationResult)["required"] = applicationFields
        applicationFields.forEach { model(applicationResult)[it] = positiveId }
        applicationResponses["400"] = problemResponse("Некорректный путь или тело запроса")
        applicationResponses["401"] = tournamentResponses.getValue("401")
        applicationResponses["403"] = problemResponse(
            "Требуется ROLE_COACH. При отсутствии связи с командой ответ содержит TEAM_APPLICATION_FORBIDDEN"
        )
        applicationResponses["404"] = problemResponse("Турнир отсутствует")

        fun teamOperation(
            path: String, method: String, successCode: String, description: String,
            forbidden: String, vararg errors: Pair<String, String>, hasBody: Boolean = method == "post",
            dateTimeExamples: Map<String, String> = emptyMap()
        ): Map<*, *>? {
            @Suppress("UNCHECKED_CAST")
            val operation = (paths[path] as Map<*, *>)[method] as MutableMap<String, Any>
            operation["security"] = listOf(mapOf("bearerAuth" to emptyList<String>()))
            if (!hasBody) {
                operation.remove("requestBody")
            }
            val pathParameters = Regex("""\{([^}]+)}""").findAll(path).map { match ->
                val name = match.groupValues[1]
                val timestamp = dateTimeExamples[name]
                mapOf(
                    "name" to name, "in" to "path", "required" to true,
                    "schema" to if (timestamp != null) mapOf("type" to "string", "format" to "date-time") else positiveId,
                    "example" to (timestamp ?: 1)
                )
            }.toList()
            operation["parameters"] = pathParameters
            @Suppress("UNCHECKED_CAST")
            val responses = operation["responses"] as MutableMap<String, Any>
            @Suppress("UNCHECKED_CAST")
            val generated = (responses.remove("200") ?: responses.getValue(successCode)) as MutableMap<String, Any>
            responses["400"] = problemResponse("Некорректный путь или тело запроса")
            responses["401"] = tournamentResponses.getValue("401")
            responses["403"] = problemResponse(forbidden)
            errors.forEach { (status, message) -> responses[status] = problemResponse(message) }
            if (successCode == "204") {
                responses[successCode] = mapOf("description" to description)
                return null
            }
            useJsonContent(generated)
            generated["description"] = description
            media(generated).remove("examples")
            responses[successCode] = generated
            return media(generated)["schema"] as Map<*, *>
        }

        val teamCatalog = "/api/v1/teams"
        val organizerRequired = "Требуется ROLE_ORGANIZER и профиль организатора"
        val createdTeam = requireNotNull(teamOperation(teamCatalog, "post", "201", "Команда создана", organizerRequired))
        model(createdTeam)["id"] = positiveId
        definition(createdTeam)["required"] = listOf("id", "title")
        @Suppress("UNCHECKED_CAST")
        val createTeam = (paths[teamCatalog] as Map<*, *>)["post"] as Map<*, *>
        @Suppress("UNCHECKED_CAST")
        val createTeamBody = createTeam["requestBody"] as MutableMap<String, Any>
        createTeamBody["required"] = true
        media(createTeamBody).remove("examples")
        val teamRequest = media(createTeamBody)["schema"] as Map<*, *>
        definition(teamRequest)["required"] = listOf("title")
        model(teamRequest).putAll(mapOf(
            "title" to mapOf("type" to "string", "minLength" to 1, "maxLength" to 255),
            "description" to mapOf("type" to listOf("string", "null"), "maxLength" to 255),
            "logoLink" to mapOf("type" to listOf("string", "null"), "maxLength" to 255)
        ))
        teamOperation(
            "$teamCatalog/{teamId}/coaches/{coachUserId}", "put", "204",
            "Связь тренера с командой подтверждена", organizerRequired,
            "404" to "Команда или профиль тренера отсутствуют"
        )

        val teamRoster = "$teamCatalog/{teamId}/roster"
        val coachRequired = "Требуется ROLE_COACH и подтверждённая связь с командой"
        val coachRoster = requireNotNull(teamOperation(
            teamRoster, "get", "200", "Состав команды и доступные футболисты", coachRequired,
            "404" to "Команда отсутствует"
        ))
        teamOperation(
            "$teamRoster/{playerId}", "put", "200", "Текущий состав команды", coachRequired,
            "404" to "Команда или футболист отсутствуют"
        )
        teamOperation(
            "$teamRoster/{playerId}", "delete", "200", "Текущий состав команды", coachRequired,
            "404" to "Команда отсутствует"
        )
        definition(coachRoster)["required"] = listOf("team", "players", "availablePlayers")
        val playerResponse = (model(coachRoster)["players"] as Map<*, *>)["items"] as Map<*, *>
        definition(playerResponse)["required"] = listOf("id", "displayName")
        model(playerResponse)["id"] = positiveId

        val confirmedRoster = requireNotNull(teamOperation(
            "$teamsPath/{teamId}/roster", "put", "200", "Утверждённый состав команды", coachRequired,
            "404" to "Команда отсутствует или не участвует в турнире",
            "409" to "Футболистов в составе меньше установленного минимума"
        ))
        val snapshotFields = model(confirmedRoster)
        snapshotFields["tournamentId"] = positiveId
        snapshotFields["teamId"] = positiveId
        snapshotFields["playerIds"] = mapOf("type" to "array", "items" to positiveId, "minItems" to 1)
        definition(confirmedRoster)["required"] = listOf("tournamentId", "teamId", "playerIds")

        val drawPath = "/api/v1/tournaments/{tournamentId}/draw"
        val drawMissing = "404" to "Турнир или жеребьёвка отсутствуют"
        val drawResponse = requireNotNull(teamOperation(
            drawPath, "post", "200", "Черновик жеребьёвки или корзины для подтверждения", organizerRequired,
            "404" to "Турнир отсутствует", "409" to "Недостаточно команд для жеребьёвки"
        ))
        teamOperation(drawPath, "get", "200", "Последнее состояние жеребьёвки", organizerRequired, drawMissing)
        teamOperation(
            "$drawPath/{drawId}/pots", "put", "200", "Распределение команд по подтверждённым корзинам",
            organizerRequired, drawMissing, "409" to "Корзины отсутствуют или черновик устарел"
        )
        teamOperation(
            "$drawPath/{drawId}/confirmation", "put", "200", "Утверждённый результат жеребьёвки",
            organizerRequired, drawMissing, "409" to "Черновик устарел или корзины ещё не подтверждены"
        )
        val redrawPath = "$drawPath/{drawId}/redraw"
        teamOperation(
            redrawPath, "post", "200", "Новая версия жеребьёвки", organizerRequired, drawMissing,
            "409" to "Черновик устарел, уже утверждён или участников недостаточно"
        )
        listOf(drawPath, redrawPath).forEach { path ->
            val startDraw = (paths[path] as Map<*, *>)["post"] as Map<*, *>
            @Suppress("UNCHECKED_CAST")
            val startDrawBody = startDraw["requestBody"] as MutableMap<String, Any>
            startDrawBody["required"] = false
            media(startDrawBody).remove("examples")
            val drawRequest = media(startDrawBody)["schema"] as Map<*, *>
            definition(drawRequest).remove("required")
            model(drawRequest)["ratings"] = mapOf(
                "type" to listOf("object", "null"),
                "propertyNames" to mapOf("pattern" to "^[1-9][0-9]*$"),
                "additionalProperties" to mapOf("type" to "integer", "format" to "int32"),
                "description" to "Рейтинги всех участников для жеребьёвки с корзинами"
            )
        }

        val drawFields = model(drawResponse)
        val layout = drawFields.getValue("layout") as Map<*, *>
        val teamIds = mapOf("type" to "array", "items" to positiveId)
        val groups = mapOf("type" to "array", "items" to teamIds)
        drawFields["id"] = positiveId
        drawFields["tournamentId"] = positiveId
        drawFields["phase"] = stringEnum("POTS_READY", "DRAFT", "CONFIRMED")
        drawFields["pots"] = groups
        drawFields["layout"] = mapOf("anyOf" to listOf(layout, mapOf("type" to "null")))
        definition(drawResponse)["required"] = listOf("id", "tournamentId", "phase", "pots", "layout")
        model(layout).putAll(mapOf(
            "format" to format,
            "seedOrder" to teamIds,
            "cupSlots" to mapOf("type" to "array", "items" to (teamIds + mapOf("minItems" to 1, "maxItems" to 2)),
                "description" to "Слоты первого раунда. Один ID означает пропуск раунда."),
            "groups" to groups
        ))
        definition(layout)["required"] = listOf("format", "seedOrder", "cupSlots", "groups")

        val stadiumsPath = "/api/v1/tournaments/{tournamentId}/stadiums"
        val stadiumPath = "$stadiumsPath/{stadiumId}"
        val windowsPath = "$stadiumPath/windows"
        val missingTournament = "404" to "Турнир отсутствует"
        val missingStadium = "404" to "Турнир отсутствует или стадион к нему не привязан"
        val stadiumOwnerRequired = "Требуется ROLE_ORGANIZER, владение турниром и площадкой"
        val stadiumResponse = requireNotNull(teamOperation(
            stadiumsPath, "post", "200", "Привязанный стадион с окнами турнира",
            organizerRequired, missingTournament
        ))
        teamOperation(stadiumsPath, "get", "200", "Стадионы и окна турнира", organizerRequired, missingTournament)
        teamOperation(
            windowsPath, "post", "200", "Стадион с пополненным списком окон",
            organizerRequired, missingStadium
        )
        teamOperation(
            stadiumPath, "put", "200", "Стадион с обновлёнными реквизитами",
            stadiumOwnerRequired, missingStadium, "409" to "Стадион с такими реквизитами уже существует",
            hasBody = true
        )

        @Suppress("UNCHECKED_CAST")
        fun requiredRequestSchema(path: String, method: String): Map<*, *> {
            val operation = (paths[path] as Map<*, *>)[method] as Map<*, *>
            val body = operation["requestBody"] as MutableMap<String, Any>
            body["required"] = true
            media(body).remove("examples")
            return media(body).getValue("schema") as Map<*, *>
        }

        val stadiumText = mapOf("type" to "string", "minLength" to 1, "maxLength" to 255)
        val stadiumCapacity = mapOf("type" to listOf("integer", "null"), "format" to "int32", "minimum" to 0)
        val stadiumDetails = listOf("title", "city", "address")
        val createStadium = requiredRequestSchema(stadiumsPath, "post")
        val updateStadium = requiredRequestSchema(stadiumPath, "put")
        listOf(createStadium, updateStadium, stadiumResponse).forEach { schema ->
            stadiumDetails.forEach { field -> model(schema)[field] = stadiumText }
            model(schema)["capacity"] = stadiumCapacity
            definition(schema)["required"] = stadiumDetails
        }

        val windowRequest = requiredRequestSchema(windowsPath, "post")
        val savedWindow = "$windowsPath/{originalStart}/{originalEnd}"
        val matchConflict = mapOf(
            "type" to "object", "required" to listOf("status", "detail", "matchId"),
            "properties" to mapOf(
                "status" to mapOf("type" to "integer", "const" to 409),
                "detail" to mapOf("type" to "string", "const" to "PUBLISHED_MATCH_OUTSIDE_WINDOW"),
                "matchId" to positiveId
            )
        )
        for (method in listOf("put", "delete")) {
            teamOperation(savedWindow, method, "200", "Стадион с актуальными окнами",
                "Требуется организатор — владелец турнира", "404" to "Турнир или исходное окно отсутствует",
                hasBody = method == "put", dateTimeExamples = mapOf(
                    "originalStart" to "2030-05-01T09:00:00Z", "originalEnd" to "2030-05-01T10:00:00Z"
                ))
            val operation = (paths[savedWindow] as Map<*, *>)[method] as Map<*, *>
            @Suppress("UNCHECKED_CAST")
            val responses = operation["responses"] as MutableMap<String, Any>
            responses["409"] = problemResponse("Опубликованный матч потерял бы покрытие", matchConflict)
        }
        requiredRequestSchema(savedWindow, "put")
        val windowResponse = (model(stadiumResponse)["windows"] as Map<*, *>)["items"] as Map<*, *>
        listOf(windowRequest, windowResponse).forEach { schema ->
            model(schema)["start"] = mapOf(
                "type" to "string", "format" to "date-time", "description" to "Включённая граница окна"
            )
            model(schema)["end"] = mapOf(
                "type" to "string", "format" to "date-time", "description" to "Исключённая граница окна"
            )
            definition(schema)["required"] = listOf("start", "end")
        }
        model(createStadium)["windows"] = mapOf("type" to listOf("array", "null"), "items" to windowRequest)
        model(stadiumResponse)["stadiumId"] = positiveId
        definition(stadiumResponse)["required"] = stadiumDetails + listOf("stadiumId", "windows")

        val schedulePath = "/api/v1/tournaments/{tournamentId}/schedule"
        val scheduleResult = requireNotNull(teamOperation(
            schedulePath, "post", "200", "Сохранённые матчи с командами, временем и стадионом",
            "Требуется ROLE_ORGANIZER и владение турниром", missingTournament,
            "409" to ("SCHEDULE_DRAW_REQUIRED без жеребьёвки, SCHEDULE_CONFLICT при нехватке времени " +
                "или SCHEDULE_SEARCH_LIMIT при исчерпании бюджета поиска")
        ))
        teamOperation(
            schedulePath, "get", "200", "Актуальное расписание. До генерации список пуст",
            "Требуется владелец турнира или игрок либо тренер команды турнира", missingTournament
        )

        val scheduleRequest = requiredRequestSchema(schedulePath, "post")
        definition(scheduleRequest)["required"] = listOf("durationMinutes")
        model(scheduleRequest)["durationMinutes"] = mapOf(
            "type" to "integer", "format" to "int32", "minimum" to 1,
            "description" to "Продолжительность матча в минутах"
        )

        fun describeScheduledMatch(matchSchema: Map<*, *>) {
            val fields = model(matchSchema)
            listOf("firstTeam", "secondTeam").forEach { field ->
                val scheduledTeam = fields.getValue(field) as Map<*, *>
                definition(scheduledTeam)["required"] = listOf("id", "title")
                model(scheduledTeam)["id"] = positiveId
            }
            val scheduledStadium = fields.getValue("stadium") as Map<*, *>
            definition(scheduledStadium)["required"] = listOf("id", "title", "city", "address")
            model(scheduledStadium)["id"] = positiveId
            fields["id"] = positiveId
            fields["start"] = mapOf("type" to "string", "format" to "date-time", "description" to "Начало в UTC")
            fields["end"] = mapOf("type" to "string", "format" to "date-time", "description" to "Окончание в UTC")
            definition(matchSchema)["required"] = listOf("id", "firstTeam", "secondTeam", "stadium", "start", "end")
        }
        describeScheduledMatch(scheduleResult["items"] as Map<*, *>)

        @Suppress("UNCHECKED_CAST")
        val upcoming = (paths["/api/v1/matches/upcoming"] as Map<*, *>)["get"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val teamList = (paths[teamCatalog] as Map<*, *>)["get"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val playerList = (paths["/api/v1/players"] as Map<*, *>)["get"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val tournamentCatalog = (paths["/api/v1/tournaments"] as Map<*, *>)["get"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val myTournaments = (paths["/api/v1/tournaments/mine"] as Map<*, *>)["get"] as MutableMap<String, Any>
        val pageParameters = mapOf(
            "query" to mapOf("type" to "string"),
            "page" to mapOf("type" to "integer", "format" to "int32", "minimum" to 0, "default" to 0),
            "size" to mapOf("type" to "integer", "format" to "int32", "minimum" to 1, "maximum" to 100, "default" to 20)
        )
        listOf(upcoming, teamList, playerList, tournamentCatalog, myTournaments).forEach { operation ->
            operation["security"] = listOf(mapOf("bearerAuth" to emptyList<String>()))
            (operation["parameters"] as List<*>).forEach { parameter ->
                @Suppress("UNCHECKED_CAST")
                val queryParameter = parameter as MutableMap<String, Any>
                queryParameter["required"] = false
                queryParameter["schema"] = pageParameters.getValue(queryParameter["name"] as String)
            }
        }
        @Suppress("UNCHECKED_CAST")
        val upcomingResponses = upcoming["responses"] as MutableMap<String, Any>
        upcomingResponses["400"] = mapOf(
            "description" to "Некорректные page или size либо смещение превышает 2147483647"
        )
        upcomingResponses["401"] = mapOf("description" to "Требуется действительный JWT любой роли")
        @Suppress("UNCHECKED_CAST")
        val upcomingSuccess = upcomingResponses.getValue("200") as MutableMap<String, Any>
        upcomingSuccess["description"] = "Страница ближайших матчей. Для пустой страницы items содержит []."
        useJsonContent(upcomingSuccess)
        val upcomingMedia = media(upcomingSuccess)
        upcomingMedia.remove("examples")
        val upcomingPage = upcomingMedia["schema"] as Map<*, *>
        val nonNegativeInteger = mapOf("type" to "integer", "format" to "int32", "minimum" to 0)
        fun describePage(schema: Map<*, *>) = model(schema).apply {
            definition(schema)["required"] = listOf("items", "page", "size", "totalElements", "totalPages")
            this["page"] = nonNegativeInteger
            this["size"] = mapOf("type" to "integer", "format" to "int32", "minimum" to 1, "maximum" to 100)
            this["totalElements"] = mapOf("type" to "integer", "format" to "int64", "minimum" to 0)
            this["totalPages"] = nonNegativeInteger
        }

        @Suppress("UNCHECKED_CAST")
        val teamListResponses = teamList["responses"] as MutableMap<String, Any>
        listOf("400", "401").forEach { teamListResponses[it] = upcomingResponses.getValue(it) }
        @Suppress("UNCHECKED_CAST")
        val teamListSuccess = teamListResponses.getValue("200") as MutableMap<String, Any>
        teamListSuccess["description"] = "Страница каталога команд. Для пустой страницы items содержит []."
        useJsonContent(teamListSuccess)
        val teamListMedia = media(teamListSuccess)
        teamListMedia.remove("examples")
        val teamPage = describePage(teamListMedia["schema"] as Map<*, *>)
        val teamItems = (teamPage["items"] as Map<*, *>)["items"] as Map<*, *>
        definition(teamItems)["required"] = listOf("id", "title", "logoLink")
        model(teamItems)["id"] = positiveId
        model(teamItems)["logoLink"] = mapOf("type" to listOf("string", "null"))

        @Suppress("UNCHECKED_CAST")
        val myTeams = (paths["/api/v1/teams/mine"] as Map<*, *>)["get"] as MutableMap<String, Any>
        myTeams["security"] = teamList.getValue("security")
        @Suppress("UNCHECKED_CAST")
        val myTeamResponses = myTeams["responses"] as MutableMap<String, Any>
        myTeamResponses["401"] = upcomingResponses.getValue("401")
        @Suppress("UNCHECKED_CAST")
        val myTeamSuccess = myTeamResponses.getValue("200") as MutableMap<String, Any>
        useJsonContent(myTeamSuccess)
        val myTeamMedia = media(myTeamSuccess)
        myTeamMedia.remove("examples")
        val myTeamSchema = (myTeamMedia["schema"] as Map<*, *>)["items"] as Map<*, *>
        definition(myTeamSchema)["required"] = listOf("id", "title", "logoLink", "roles")
        model(myTeamSchema)["id"] = positiveId
        model(myTeamSchema)["logoLink"] = mapOf("type" to listOf("string", "null"))
        model(myTeamSchema)["roles"] = mapOf(
            "type" to "array", "items" to stringEnum("ROLE_PLAYER", "ROLE_COACH"),
            "minItems" to 1, "uniqueItems" to true
        )

        @Suppress("UNCHECKED_CAST")
        val myTournamentResponses = myTournaments["responses"] as MutableMap<String, Any>
        listOf("400", "401").forEach { myTournamentResponses[it] = upcomingResponses.getValue(it) }
        @Suppress("UNCHECKED_CAST")
        val myTournamentSuccess = myTournamentResponses.getValue("200") as MutableMap<String, Any>
        useJsonContent(myTournamentSuccess)
        val myTournamentMedia = media(myTournamentSuccess)
        myTournamentMedia.remove("examples")
        val myTournamentPage = describePage(myTournamentMedia["schema"] as Map<*, *>)
        val myTournamentItem = (myTournamentPage["items"] as Map<*, *>)["items"] as Map<*, *>
        definition(myTournamentItem)["required"] = listOf("id", "title", "format", "startDate")
        model(myTournamentItem)["id"] = positiveId
        model(myTournamentItem)["format"] = format
        model(myTournamentItem)["startDate"] = mapOf("type" to listOf("string", "null"), "format" to "date")

        @Suppress("UNCHECKED_CAST")
        val catalogResponses = tournamentCatalog["responses"] as MutableMap<String, Any>
        listOf("400", "401").forEach { catalogResponses[it] = upcomingResponses.getValue(it) }
        @Suppress("UNCHECKED_CAST")
        val catalogSuccess = catalogResponses.getValue("200") as MutableMap<String, Any>
        catalogSuccess["description"] = "Страница общего каталога турниров. Для пустой страницы items содержит []."
        useJsonContent(catalogSuccess)
        val catalogMedia = media(catalogSuccess)
        catalogMedia.remove("examples")
        val catalogPage = describePage(catalogMedia["schema"] as Map<*, *>)
        val catalogItem = (catalogPage["items"] as Map<*, *>)["items"] as Map<*, *>
        val catalogFields = model(catalogItem)
        catalogFields.keys.toList().forEach { field -> catalogFields[field] = tournamentResult.getValue(field) }
        catalogFields["id"] = positiveId
        definition(catalogItem)["required"] = listOf("id", "title", "format", "playersPerTeam", "plannedTeamCount")

        @Suppress("UNCHECKED_CAST")
        val playerListResponses = playerList["responses"] as MutableMap<String, Any>
        listOf("400", "401").forEach { playerListResponses[it] = upcomingResponses.getValue(it) }
        @Suppress("UNCHECKED_CAST")
        val playerListSuccess = playerListResponses.getValue("200") as MutableMap<String, Any>
        playerListSuccess["description"] = "Страница каталога игроков. Для пустой страницы items содержит []."
        useJsonContent(playerListSuccess)
        val playerListMedia = media(playerListSuccess)
        playerListMedia.remove("examples")
        val playerPage = describePage(playerListMedia["schema"] as Map<*, *>)
        val playerItems = (playerPage["items"] as Map<*, *>)["items"] as Map<*, *>
        definition(playerItems)["required"] = listOf("playerId", "displayName", "avatarLink")
        model(playerItems)["playerId"] = positiveId + mapOf("description" to "Идентификатор профиля игрока")
        model(playerItems)["avatarLink"] = mapOf("type" to listOf("string", "null"))

        val playerStatisticsPath = paths["/api/v1/statistics/players/{playerId}"] as Map<*, *>
        @Suppress("UNCHECKED_CAST")
        val playerStatistics = playerStatisticsPath["get"] as MutableMap<String, Any>
        val playerProfileId = positiveId + mapOf("description" to "Идентификатор профиля игрока")
        playerStatistics["security"] = playerList.getValue("security")
        playerStatistics["parameters"] = listOf(mapOf(
            "name" to "playerId", "in" to "path", "required" to true,
            "schema" to playerProfileId, "example" to 42
        ))
        @Suppress("UNCHECKED_CAST")
        val playerStatisticsResponses = playerStatistics.getValue("responses") as MutableMap<String, Any>
        playerStatisticsResponses["400"] = mapOf("description" to "Некорректный playerId")
        playerStatisticsResponses["401"] = playerListResponses.getValue("401")
        playerStatisticsResponses["404"] = mapOf("description" to "Профиль игрока отсутствует")
        @Suppress("UNCHECKED_CAST")
        val playerStatisticsSuccess = playerStatisticsResponses.getValue("200") as MutableMap<String, Any>
        playerStatisticsSuccess["description"] = "Количество голов в завершённых матчах с подтверждённым счётом"
        useJsonContent(playerStatisticsSuccess)
        val playerStatisticsMedia = media(playerStatisticsSuccess)
        playerStatisticsMedia.remove("examples")
        val playerStatisticsSchema = playerStatisticsMedia.getValue("schema") as Map<*, *>
        definition(playerStatisticsSchema)["required"] = listOf("playerId", "goals")
        val playerStatisticsFields = model(playerStatisticsSchema)
        playerStatisticsFields["playerId"] = playerProfileId
        playerStatisticsFields["goals"] = mapOf("type" to "integer", "format" to "int64", "minimum" to 0)
        playerStatisticsMedia["example"] = mapOf("playerId" to 42, "goals" to 3)

        val upcomingPageFields = describePage(upcomingPage)
        val upcomingItems = (upcomingPageFields["items"] as Map<*, *>)["items"] as Map<*, *>
        val upcomingFields = model(upcomingItems)
        definition(upcomingItems)["required"] = listOf(
            "id", "tournament", "firstTeam", "secondTeam", "stadium", "refereeId", "start", "end"
        )
        val refereeProfileId = positiveId + mapOf(
            "format" to "int32", "description" to "Идентификатор профиля судьи (referees.referee_id)"
        )
        upcomingFields["refereeId"] = refereeProfileId + mapOf(
            "type" to listOf("integer", "null"), "description" to "ID профиля судьи или null до назначения"
        )
        upcomingFields["id"] = positiveId
        listOf("tournament", "firstTeam", "secondTeam", "stadium").forEach { field ->
            val reference = upcomingFields.getValue(field) as Map<*, *>
            definition(reference)["required"] = listOf("id", "title")
            model(reference)["id"] = positiveId
        }
        upcomingFields["start"] = mapOf("type" to "string", "format" to "date-time", "description" to "Начало в UTC")
        upcomingFields["end"] = mapOf("type" to "string", "format" to "date-time", "description" to "Окончание в UTC")

        val scoreFields = listOf("firstTeamScore", "secondTeamScore")
        val matchScore = upcomingFields.getValue("score") as Map<*, *>
        definition(matchScore)["required"] = scoreFields
        scoreFields.forEach { model(matchScore)[it] = nonNegativeInteger }

        @Suppress("UNCHECKED_CAST")
        val results = (paths["/api/v1/matches/results"] as Map<*, *>)["get"] as MutableMap<String, Any>
        results["security"] = upcoming.getValue("security")
        results["parameters"] = upcoming.getValue("parameters")
        @Suppress("UNCHECKED_CAST")
        val resultsResponses = results["responses"] as MutableMap<String, Any>
        listOf("400", "401").forEach { resultsResponses[it] = upcomingResponses.getValue(it) }
        @Suppress("UNCHECKED_CAST")
        val resultsSuccess = resultsResponses.getValue("200") as MutableMap<String, Any>
        resultsSuccess["description"] = "Страница подтверждённых результатов, от свежих к старым."
        useJsonContent(resultsSuccess)
        val resultsMedia = media(resultsSuccess)
        resultsMedia.remove("examples")
        resultsMedia["schema"] = mapOf("allOf" to listOf(
            upcomingPage,
            mapOf("properties" to mapOf("items" to mapOf(
                "items" to mapOf("required" to listOf("score"))
            )))
        ))

        @Suppress("UNCHECKED_CAST")
        val pendingResults = (paths["/api/v1/matches/pending-results"] as Map<*, *>)["get"] as MutableMap<String, Any>
        pendingResults["security"] = results.getValue("security")
        pendingResults["parameters"] = results.getValue("parameters")
        @Suppress("UNCHECKED_CAST")
        val pendingResponses = pendingResults["responses"] as MutableMap<String, Any>
        pendingResponses["400"] = resultsResponses.getValue("400")
        pendingResponses["401"] = mapOf("description" to "Требуется действительный JWT")
        pendingResponses["403"] = mapOf("description" to "Требуется роль организатора или судьи")
        @Suppress("UNCHECKED_CAST")
        val pendingSuccess = pendingResponses.getValue("200") as MutableMap<String, Any>
        pendingSuccess["description"] = "Страница доступных завершённых матчей без подтверждённого счёта."
        useJsonContent(pendingSuccess)
        val pendingMedia = media(pendingSuccess)
        pendingMedia.remove("examples")
        pendingMedia["schema"] = upcomingPage

        fun itemOperation(
            path: String,
            description: String,
            notFound: String,
            invalidIdentifiers: String = "matchId должен быть положительным целым числом формата int64"
        ): MutableMap<String, Any> {
            @Suppress("UNCHECKED_CAST")
            val operation = (paths[path] as Map<*, *>)["get"] as MutableMap<String, Any>
            operation["security"] = upcoming.getValue("security")
            @Suppress("UNCHECKED_CAST")
            val generatedParameters = operation["parameters"] as List<Map<String, Any>>
            val examples = mapOf("matchId" to 42, "eventId" to 8137, "teamId" to 7)
            // Smart-doc пропускает параметры, если имя в @PathVariable задано константой.
            operation["parameters"] = Regex("""\{([^}]+)}""").findAll(path).map { match ->
                val name = match.groupValues[1]
                val generated = generatedParameters.find { it["name"] == name }.orEmpty()
                generated + mapOf(
                    "name" to name, "in" to "path", "required" to true,
                    "schema" to positiveId, "example" to examples.getValue(name)
                )
            }.toList()
            @Suppress("UNCHECKED_CAST")
            val responses = operation["responses"] as MutableMap<String, Any>
            responses["400"] = mapOf("description" to invalidIdentifiers)
            responses["401"] = upcomingResponses.getValue("401")
            responses["404"] = mapOf("description" to notFound)
            @Suppress("UNCHECKED_CAST")
            val success = responses.getValue("200") as MutableMap<String, Any>
            success["description"] = description
            useJsonContent(success)
            return media(success)
        }

        val teamStatisticsMedia = itemOperation(
            "/api/v1/statistics/teams/{teamId}", "Статистика по завершённым матчам с подтверждённым исходом",
            "Команда отсутствует", "teamId должен быть положительным целым числом формата int64"
        )
        teamStatisticsMedia.remove("examples")
        val teamStatistics = teamStatisticsMedia.getValue("schema") as Map<*, *>
        definition(teamStatistics)["required"] = listOf("teamId", "played", "wins", "winPercent")
        val teamStatisticsFields = model(teamStatistics)
        teamStatisticsFields["teamId"] = positiveId
        val nonNegativeLong = mapOf("type" to "integer", "format" to "int64", "minimum" to 0)
        listOf("played", "wins").forEach { teamStatisticsFields[it] = nonNegativeLong }
        teamStatisticsFields["winPercent"] = mapOf(
            "type" to listOf("number", "null"), "minimum" to 0, "maximum" to 100,
            "description" to "Процент побед, округлённый до двух знаков, или null, если сыгранных матчей нет"
        )
        teamStatisticsMedia["examples"] = mapOf(
            "played" to mapOf("summary" to "Команда сыграла три матча", "value" to
                mapOf("teamId" to 7, "played" to 3, "wins" to 2, "winPercent" to 66.67)),
            "empty" to mapOf("summary" to "Сыгранных матчей нет", "value" to
                mapOf("teamId" to 7, "played" to 0, "wins" to 0, "winPercent" to null))
        )

        val matchDetailsMedia = itemOperation(
            "/api/v1/matches/{matchId}", "Карточка матча. Завершённый матч с подтверждённым счётом содержит score.",
            "Опубликованный матч отсутствует"
        )
        matchDetailsMedia.remove("examples")
        matchDetailsMedia["schema"] = upcomingItems

        val matchEventsPath = "/api/v1/matches/{matchId}/events"
        val matchEventMedia = itemOperation(
            matchEventsPath,
            "События в порядке идентификаторов. Для матча без событий возвращается [].",
            "Опубликованный матч с таким идентификатором отсутствует"
        )
        val singleMatchEventMedia = itemOperation(
            "$matchEventsPath/{eventId}",
            "Событие указанного матча",
            "Опубликованный матч или событие отсутствует либо событие принадлежит другому матчу",
            "matchId и eventId должны быть положительными целыми числами формата int64"
        )
        val matchEventList = matchEventMedia["schema"] as Map<*, *>
        val matchEventItem = matchEventList["items"] as Map<*, *>
        definition(matchEventItem)["required"] = listOf("id", "playerId", "type", "description")
        val matchEventFields = model(matchEventItem)
        matchEventFields["id"] = positiveId + ("description" to "Глобальный идентификатор события")
        matchEventFields["playerId"] = positiveId + mapOf(
            "type" to listOf("integer", "null"), "description" to "Идентификатор игрока или null"
        )
        val goalEvent = mapOf(
            "id" to 8137, "playerId" to 18, "type" to "GOAL", "description" to "Гол на 12-й минуте"
        )
        matchEventMedia["examples"] = mapOf(
            "goal" to mapOf("summary" to "Матч с одним голом", "value" to listOf(goalEvent)),
            "empty" to mapOf("summary" to "У матча ещё нет событий", "value" to emptyList<Any>())
        )
        singleMatchEventMedia.remove("examples")
        singleMatchEventMedia["example"] = goalEvent

        val eventPath = "$matchEventsPath/{eventId}"
        val editorRequired = "Требуется владелец турнира или назначенный судья с соответствующей ролью"
        val invalidEvent = "400" to ("Некорректный путь или тело запроса, GOAL_PLAYER_REQUIRED без автора гола, " +
            "PLAYER_NOT_IN_MATCH_ROSTER для игрока вне состава матча")
        val eventNotFound = "404" to "Матч или его событие отсутствует"
        val eventNotStarted = "409" to "MATCH_NOT_STARTED. Матч ещё не начался"
        teamOperation(
            matchEventsPath, "post", "201", "Событие создано", editorRequired, invalidEvent, eventNotFound, eventNotStarted
        )
        teamOperation(
            eventPath, "patch", "200", "Событие изменено", editorRequired,
            invalidEvent, eventNotFound, eventNotStarted, hasBody = true
        )
        teamOperation(eventPath, "delete", "204", "Событие удалено", editorRequired, eventNotFound, eventNotStarted)
        val goalType = mapOf("required" to listOf("type"), "properties" to mapOf("type" to mapOf("const" to "GOAL")))
        listOf(matchEventsPath to "post", eventPath to "patch").forEach { (path, method) ->
            requiredRequestSchema(path, method)
            val operation = (paths[path] as Map<*, *>)[method] as Map<*, *>
            val body = operation["requestBody"] as Map<*, *>
            val required = if (method == "post") {
                mapOf("required" to listOf("type", "description"))
            } else {
                mapOf("minProperties" to 1)
            }
            val goalPlayerRequired = if (method == "post") mapOf("required" to listOf("playerId")) else emptyMap()
            media(body)["schema"] = mapOf(
                "type" to "object",
                "properties" to matchEventFields.filterKeys { it != "id" },
                "if" to goalType,
                "then" to (mapOf("properties" to mapOf("playerId" to positiveId)) + goalPlayerRequired)
            ) + required
        }

        val matchRefereePath = "/api/v1/matches/{matchId}/referee"
        teamOperation(
            matchRefereePath, "put", "204", "Судья назначен", "Требуется владелец турнира с ROLE_ORGANIZER",
            "404" to "MATCH_NOT_FOUND или REFEREE_NOT_FOUND — отсутствует матч или профиль судьи",
            "409" to "REFEREE_ROLE_REQUIRED — у владельца профиля нет ROLE_REFEREE", hasBody = true
        )
        val refereeRequest = requiredRequestSchema(matchRefereePath, "put")
        definition(refereeRequest)["required"] = listOf("refereeId")
        model(refereeRequest)["refereeId"] = refereeProfileId

        val matchResultPath = "/api/v1/matches/{matchId}/result"
        teamOperation(
            matchResultPath, "put", "204", "Итоговый счёт и исход подтверждены", editorRequired,
            "400" to ("Некорректный счёт или неизвестный либо пропущенный result. " +
                "MATCH_SCORE_OUTCOME_MISMATCH, если исход не соответствует счёту"),
            "404" to "Опубликованный матч отсутствует",
            "409" to ("MATCH_NOT_ENDED до окончания матча, MATCH_RESULT_SCORE_MISMATCH при расхождении " +
                "с голами или MATCH_GOAL_TEAM_UNRESOLVED, если команда гола не определена"),
            hasBody = true
        )
        val resultRequest = requiredRequestSchema(matchResultPath, "put")
        definition(resultRequest).putAll(mapOf(
            "required" to scoreFields + "result",
            "example" to mapOf("firstTeamScore" to 0, "secondTeamScore" to 0, "result" to "DRAW_REGULATION")
        ))
        scoreFields.forEach { model(resultRequest)[it] = nonNegativeInteger }

        val draftsPath = "$schedulePath/drafts"
        val movePath = "$draftsPath/{draftId}/matches/{matchId}"
        val publicationPath = "$draftsPath/{draftId}/publication"
        val draftOwner = "Требуется ROLE_ORGANIZER и владение турниром"
        val missingDraft = "404" to "Турнир или черновик отсутствует"
        val draftConflict = "409" to ("Черновик устарел, матч выходит за окно, " +
            "занят стадион или одна из команд")
        val draftResponses = listOf(
            teamOperation(
                draftsPath, "post", "200", "Новый черновик расписания", draftOwner,
                missingTournament, "409" to "Нет подтверждённой жеребьёвки или не найдено размещение"
            ),
            teamOperation(draftsPath, "get", "200", "Текущий черновик", draftOwner, missingDraft),
            teamOperation(
                movePath, "put", "200", "Черновик с перенесённым матчем", draftOwner,
                "404" to "Турнир, черновик, матч или стадион отсутствует", draftConflict, hasBody = true
            )
        )
        draftResponses.filterNotNull().forEach { draftSchema ->
            definition(draftSchema)["required"] = listOf("id", "matches")
            val fields = model(draftSchema)
            fields["id"] = positiveId
            describeScheduledMatch((fields["matches"] as Map<*, *>)["items"] as Map<*, *>)
        }
        val publishedDraft = requireNotNull(teamOperation(
            publicationPath, "put", "200", "Опубликованные матчи", draftOwner, missingDraft, draftConflict
        ))
        describeScheduledMatch(publishedDraft["items"] as Map<*, *>)

        val draftRequest = requiredRequestSchema(draftsPath, "post")
        definition(draftRequest)["required"] = listOf("durationMinutes")
        model(draftRequest)["durationMinutes"] = model(scheduleRequest).getValue("durationMinutes")

        val moveRequest = requiredRequestSchema(movePath, "put")
        definition(moveRequest)["required"] = listOf("stadiumId", "start")
        model(moveRequest)["stadiumId"] = positiveId
        model(moveRequest)["start"] = mapOf(
            "type" to "string", "format" to "date-time",
            "description" to "Дата и время начала с явным часовым сдвигом"
        )

        @Suppress("UNCHECKED_CAST")
        val securityComponents = components as MutableMap<String, Any>
        securityComponents["securitySchemes"] = mapOf("bearerAuth" to mapOf(
            "type" to "http", "scheme" to "bearer", "bearerFormat" to "JWT"
        ))
        file.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(document), true) + "\n")
    }
}
