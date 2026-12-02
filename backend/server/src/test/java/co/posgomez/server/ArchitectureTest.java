package co.posgomez.server;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Hexagonal architecture rules (ADR-002) checked on every `mvn verify`. If someone makes the domain depend on
 * Spring or on the database, this test fails.
 */
@AnalyzeClasses(packages = "co.posgomez", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainIsPlainJava = noClasses().that().resideInAPackage("co.posgomez.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "org.hibernate..", "com.fasterxml..", "tools.jackson..",
                    "co.posgomez.application..", "co.posgomez.persistence..", "co.posgomez.api..",
                    "co.posgomez.server..", "co.posgomez.local..")
            .because("the domain is tested without frameworks and shared by the cloud and the station");

    @ArchTest
    static final ArchRule applicationDoesNotKnowAdapters = noClasses().that().resideInAPackage("co.posgomez.application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta.persistence..", "org.hibernate..",
                    "co.posgomez.persistence..", "co.posgomez.api..", "co.posgomez.server..", "co.posgomez.local..")
            .because("use cases only talk to ports; adapters implement them");

    @ArchTest
    static final ArchRule persistenceDoesNotKnowTheWeb = noClasses().that().resideInAPackage("co.posgomez.persistence..")
            .should().dependOnClassesThat().resideInAnyPackage("co.posgomez.api..", "co.posgomez.server..")
            .because("persistence does not depend on the web layer");

    @ArchTest
    static final ArchRule domainHasNoCycles = slices().matching("co.posgomez.domain.(*)..").should().beFreeOfCycles();
}
