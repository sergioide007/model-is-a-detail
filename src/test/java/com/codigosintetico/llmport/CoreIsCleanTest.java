package com.codigosintetico.llmport;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.codigosintetico.llmport", importOptions = ImportOption.DoNotIncludeTests.class)
class CoreIsCleanTest {

    @ArchTest
    static final ArchRule DOMAIN_MUST_NOT_DEPEND_ON_INFRASTRUCTURE_OR_FRAMEWORKS = classes()
            .that().resideInAPackage("com.codigosintetico.llmport..domain..")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage("com.codigosintetico.llmport..domain..", "java..");

    @ArchTest
    static final ArchRule APPLICATION_MUST_NOT_DEPEND_ON_INFRASTRUCTURE_OR_FRAMEWORKS = classes()
            .that().resideInAPackage("com.codigosintetico.llmport..application..")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage(
                    "com.codigosintetico.llmport..domain..",
                    "com.codigosintetico.llmport..application..",
                    "java..");

    @ArchTest
    static final ArchRule CORE_MUST_NOT_IMPORT_INFRASTRUCTURE_OR_SDKS = noClasses()
            .that().resideInAnyPackage("..domain..", "..application..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(
                    "..infrastructure..",
                    "org.springframework..",
                    "tools.jackson..",
                    "com.fasterxml.jackson..",
                    "reactor..");
}
