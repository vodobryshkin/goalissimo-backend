package ru.goalissimo.backend;

import static com.tngtech.archunit.core.domain.Dependency.Predicates.dependency;
import static com.tngtech.archunit.core.domain.Dependency.Predicates.dependencyTarget;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.conditions.ArchConditions.onlyHaveDependenciesWhere;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JdbcLoginAccountAdapter;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JdbcUserSessionAdapter;

class PersistenceBoundaryTests {

    @Test
    void reserves_spring_jdbc_for_login_and_sessions() {
        var production = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("ru.goalissimo.backend");

        var routingProxy = dependency(ReplicatedDatabaseConfiguration.class, LazyConnectionDataSourceProxy.class);
        classes().that().doNotHaveFullyQualifiedName(JdbcLoginAccountAdapter.class.getName())
                .and().doNotHaveFullyQualifiedName(JdbcUserSessionAdapter.class.getName())
                .should(onlyHaveDependenciesWhere(dependencyTarget(resideOutsideOfPackage("org.springframework.jdbc.."))
                        .or(routingProxy)))
                .check(production);
    }
}
