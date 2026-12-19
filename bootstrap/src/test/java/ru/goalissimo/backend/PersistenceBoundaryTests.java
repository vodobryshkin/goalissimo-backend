package ru.goalissimo.backend;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JdbcLoginAccountAdapter;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JdbcUserSessionAdapter;

class PersistenceBoundaryTests {

    @Test
    void reserves_spring_jdbc_for_login_and_sessions() {
        var production = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("ru.goalissimo.backend");

        noClasses().that().doNotHaveFullyQualifiedName(JdbcLoginAccountAdapter.class.getName())
                .and().doNotHaveFullyQualifiedName(JdbcUserSessionAdapter.class.getName())
                .should().dependOnClassesThat().resideInAPackage("org.springframework.jdbc..")
                .check(production);
    }
}
