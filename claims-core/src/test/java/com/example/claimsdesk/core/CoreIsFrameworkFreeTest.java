package com.example.claimsdesk.core;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameter;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The rule that makes "same code, three frameworks" true: the shared core ({@code claims-core/}) and the agent
 * ({@code claims-agent/}) are plain Java. They use Java, the ACP SDK (and the Reactor types of its API), Agent Client's ACP
 * route layer (plain Java too), Jakarta Persistence and Bean Validation, SLF4J,
 * Jackson's annotations and JSpecify, and nothing from Spring, Quarkus, Micronaut, Jakarta CDI or inject, servlets or
 * JAX-RS; they carry no dependency-injection or framework annotation. Each application wires them in its own
 * configuration. This test is compiled into every application's build, so each one checks it.
 */
class CoreIsFrameworkFreeTest {

    private static final String[] SHARED = { "com.example.claimsdesk.core..", "com.example.claimsdesk.agent.." };

    /** Packages the shared code may not use. */
    private static final String[] FORBIDDEN = {
        "org.springframework..",
        "io.quarkus..",
        "io.micronaut..",
        "jakarta.inject..",
        "javax.inject..",
        "jakarta.enterprise..",
        "javax.enterprise..",
        "jakarta.servlet..",
        "javax.servlet..",
        "jakarta.ws.rs..",
        "javax.ws.rs..",
        "jakarta.transaction..",
        "javax.transaction..",
        "jakarta.annotation..",
        "javax.annotation..",
        "jakarta.ejb..",
        "org.eclipse.microprofile..",
        "io.smallrye..",
        "io.vertx..",
        "tech.jhipster..",
        "org.hibernate..",
        "org.mapstruct..",
        "org.apache.commons..",
    };

    /** Everything the shared code may use. */
    private static final String[] ALLOWED = {
        "java..",
        "com.example.claimsdesk.core..",
        "com.example.claimsdesk.agent..",
        "com.agentclientprotocol..",
        // Agent Client's ACP route layer: which agent CLI, by which route
        "io.github.markpollack.agents.client.acp..",
        // the ACP SDK's own API returns Reactor types
        "reactor.core..",
        "jakarta.persistence..",
        "jakarta.validation..",
        "org.slf4j..",
        "com.fasterxml.jackson.annotation..",
        "org.jspecify..",
    };

    /** Annotations that wire or manage objects, by simple name, from whichever framework. */
    private static final Set<String> DI_ANNOTATIONS = Set.of(
        "Inject",
        "Autowired",
        "Value",
        "Named",
        "Qualifier",
        "Singleton",
        "ApplicationScoped",
        "RequestScoped",
        "SessionScoped",
        "Dependent",
        "Prototype",
        "Context",
        "Factory",
        "Bean",
        "Produces",
        "Component",
        "Service",
        "Repository",
        "Controller",
        "RestController",
        "Configuration",
        "ConfigurationProperties",
        "ConfigProperty",
        "Transactional",
        "PostConstruct",
        "PreDestroy",
        "Scheduled",
        "EventListener",
        "Path",
        "Introspected",
        "Serdeable"
    );

    private static final JavaClasses SHARED_CLASSES = new ClassFileImporter()
        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
        .importPackages("com.example.claimsdesk.core", "com.example.claimsdesk.agent");

    @Test
    void sharedCodeImportsNoFramework() {
        noClasses().that().resideInAnyPackage(SHARED).should().dependOnClassesThat().resideInAnyPackage(FORBIDDEN).check(SHARED_CLASSES);
    }

    @Test
    void sharedCodeUsesOnlyJavaTheAcpSdkAndJakartaStandards() {
        classes().that().resideInAnyPackage(SHARED).should().onlyDependOnClassesThat().resideInAnyPackage(ALLOWED).check(SHARED_CLASSES);
    }

    @Test
    void sharedCodeCarriesNoDependencyInjectionOrFrameworkAnnotation() {
        classes().that().resideInAnyPackage(SHARED).should(carryNoDiAnnotation()).check(SHARED_CLASSES);
    }

    @Test
    void theSharedCodeIsThere() {
        assertThat(SHARED_CLASSES.stream().map(JavaClass::getPackageName)).contains(
            "com.example.claimsdesk.core.conversation",
            "com.example.claimsdesk.core.domain",
            "com.example.claimsdesk.agent"
        );
    }

    /** Every source file under claims-core/ and claims-agent/ is in the packages the rules above check. */
    @Test
    void everySharedSourceIsInACheckedPackage() {
        List<String> outside = new ArrayList<>();
        for (String folder : List.of("claims-core", "claims-agent")) {
            Path sources = shared(folder).resolve("src/main/java");
            try (Stream<Path> files = Files.walk(sources)) {
                files
                    .filter(file -> file.toString().endsWith(".java"))
                    .forEach(file -> {
                        String pkg = sources.relativize(file.getParent()).toString().replace('/', '.').replace('\\', '.');
                        if (!pkg.startsWith("com.example.claimsdesk.core") && !pkg.startsWith("com.example.claimsdesk.agent")) {
                            outside.add(file.toString());
                        }
                    });
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        assertThat(outside).isEmpty();
    }

    /** The shared folder, from the Spring Boot build (the project root) or a port's ({@code quarkus/}, {@code micronaut/}). */
    private static Path shared(String folder) {
        Path here = Path.of(folder);
        return Files.isDirectory(here) ? here : Path.of("..").resolve(folder);
    }

    private static ArchCondition<JavaClass> carryNoDiAnnotation() {
        return new ArchCondition<>("carry no dependency-injection or framework annotation") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                List<JavaAnnotation<?>> annotations = new ArrayList<>(javaClass.getAnnotations());
                javaClass.getMembers().forEach(member -> annotations.addAll(member.getAnnotations()));
                for (JavaMethod method : javaClass.getMethods()) {
                    for (JavaParameter parameter : method.getParameters()) {
                        annotations.addAll(parameter.getAnnotations());
                    }
                }
                javaClass.getConstructors().forEach(c -> c.getParameters().forEach(p -> annotations.addAll(p.getAnnotations())));
                for (JavaAnnotation<?> annotation : annotations) {
                    String name = annotation.getRawType().getName();
                    String simple = annotation.getRawType().getSimpleName();
                    boolean acpOrStandard =
                        name.startsWith("com.agentclientprotocol.") ||
                        name.startsWith("jakarta.persistence.") ||
                        name.startsWith("jakarta.validation.");
                    if (!acpOrStandard && DI_ANNOTATIONS.contains(simple)) {
                        events.add(SimpleConditionEvent.violated(javaClass, javaClass.getName() + " carries @" + name));
                    }
                }
            }
        };
    }
}
