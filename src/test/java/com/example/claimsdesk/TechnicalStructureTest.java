package com.example.claimsdesk;

import static com.tngtech.archunit.base.DescribedPredicate.alwaysTrue;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * The Spring Boot app's layers: the adapters (configuration, web, security, mail) over the shared core and agent, which
 * know nothing of them. {@code CoreIsFrameworkFreeTest} checks the core and the agent themselves.
 */
@AnalyzeClasses(packagesOf = ClaimsdeskApp.class, importOptions = DoNotIncludeTests.class)
class TechnicalStructureTest {

    // prettier-ignore
    @ArchTest
    static final ArchRule respectsTechnicalArchitectureLayers = layeredArchitecture()
        .consideringAllDependencies()
        .layer("Config").definedBy("com.example.claimsdesk.config..")
        .layer("Web").definedBy("com.example.claimsdesk.web..")
        .optionalLayer("Service").definedBy("com.example.claimsdesk.service..")
        .layer("Security").definedBy("com.example.claimsdesk.security..")
        .layer("Core").definedBy("com.example.claimsdesk.core..")
        .layer("Agent").definedBy("com.example.claimsdesk.agent..")

        .whereLayer("Config").mayNotBeAccessedByAnyLayer()
        .whereLayer("Web").mayOnlyBeAccessedByLayers("Config")
        .whereLayer("Service").mayOnlyBeAccessedByLayers("Web", "Config")
        .whereLayer("Security").mayOnlyBeAccessedByLayers("Config", "Service", "Web")
        .whereLayer("Core").mayOnlyBeAccessedByLayers("Config", "Service", "Security", "Web")
        .whereLayer("Agent").mayOnlyBeAccessedByLayers("Core", "Config", "Service", "Security", "Web")

        .ignoreDependency(belongToAnyOf(ClaimsdeskApp.class), alwaysTrue())
        .ignoreDependency(alwaysTrue(), belongToAnyOf(
            com.example.claimsdesk.config.ApplicationProperties.class
        ));
}
