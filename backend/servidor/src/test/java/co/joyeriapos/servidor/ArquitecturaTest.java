package co.joyeriapos.servidor;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Reglas de la arquitectura hexagonal (ADR-002) verificadas en cada `mvn verify`. Si alguien hace que el
 * dominio dependa de Spring o de la base de datos, esta prueba falla.
 */
@AnalyzeClasses(packages = "co.joyeriapos", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule dominioEsJavaPuro = noClasses().that().resideInAPackage("co.joyeriapos.dominio..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "org.hibernate..", "com.fasterxml..", "tools.jackson..",
                    "co.joyeriapos.aplicacion..", "co.joyeriapos.persistencia..", "co.joyeriapos.api..",
                    "co.joyeriapos.servidor..", "co.joyeriapos.local..")
            .because("el dominio se prueba sin frameworks y se comparte entre la nube y la caja");

    @ArchTest
    static final ArchRule aplicacionNoConoceAdaptadores = noClasses().that().resideInAPackage("co.joyeriapos.aplicacion..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta.persistence..", "org.hibernate..",
                    "co.joyeriapos.persistencia..", "co.joyeriapos.api..", "co.joyeriapos.servidor..",
                    "co.joyeriapos.local..")
            .because("los casos de uso solo hablan con puertos; los adaptadores los implementan");

    @ArchTest
    static final ArchRule adaptadoresNoSeConocenEntreSi = noClasses().that().resideInAPackage("co.joyeriapos.persistencia..")
            .should().dependOnClassesThat().resideInAnyPackage("co.joyeriapos.api..", "co.joyeriapos.servidor..")
            .because("la persistencia no depende de la capa web");

    @ArchTest
    static final ArchRule elDominioNoTieneCiclos = slices().matching("co.joyeriapos.dominio.(*)..")
            .should().beFreeOfCycles();
}
