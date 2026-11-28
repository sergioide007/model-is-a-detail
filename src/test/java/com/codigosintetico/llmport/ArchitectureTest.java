package com.codigosintetico.llmport;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.codigosintetico.llmport", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule ARC_1_DOMAIN_KNOWS_ONLY_DOMAIN_AND_THE_JDK = classes()
            .that().resideInAPackage("..domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("..domain..", "java..");

    @ArchTest
    static final ArchRule ARC_2_APPLICATION_KNOWS_NO_FRAMEWORK = classes()
            .that().resideInAPackage("..application..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("..domain..", "..application..", "java..");

    @ArchTest
    static final ArchRule ARC_3_TRANSFER_REPOSITORY_IS_PRIVATE_TO_ITS_MODULE = repositoryIsPrivateTo("transfer");

    @ArchTest
    static final ArchRule ARC_3_ACCOUNT_REPOSITORY_IS_PRIVATE_TO_ITS_MODULE = repositoryIsPrivateTo("account");

    @ArchTest
    static final ArchRule ARC_3_USAGE_REPOSITORY_IS_PRIVATE_TO_ITS_MODULE = repositoryIsPrivateTo("usage");

    @ArchTest
    static final ArchRule ARC_3_SCREENING_REPOSITORY_IS_PRIVATE_TO_ITS_MODULE = repositoryIsPrivateTo("screening");

    @ArchTest
    static final ArchRule ARC_4_CONTROLLERS_TALK_TO_SERVICES_ONLY = noClasses()
            .that().haveSimpleNameEndingWith("Controller")
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository")
            .orShould().dependOnClassesThat().resideInAPackage("..llm..");

    @ArchTest
    static final ArchRule ARC_5_ONLY_THE_LLM_MODULE_KNOWS_VENDORS = noClasses()
            .that().resideOutsideOfPackage("..llm..")
            .should().dependOnClassesThat().resideInAPackage("..llm.infrastructure..");

    @ArchTest
    static final ArchRule ARC_6_MODULES_HAVE_NO_CYCLES = slices()
            .matching("com.codigosintetico.llmport.(*)..").should().beFreeOfCycles();

    private static ArchRule repositoryIsPrivateTo(String module) {
        return noClasses()
                .that().resideOutsideOfPackage(".." + module + "..")
                .should().dependOnClassesThat(
                        com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage(".." + module + "..")
                                .and(com.tngtech.archunit.core.domain.JavaClass.Predicates
                                        .simpleNameEndingWith("Repository")));
    }
}
