package org.opentmf.api.client.rest.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Verifies that the REST module does not accidentally depend on reactive-specific classes.
 */
class RestArchitectureTest {

  private final JavaClasses classes = new ClassFileImporter()
      .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
      .importPackages("org.opentmf.api.client.rest");

  /** WebFlux, Reactor and the reactive opentmf client: the REST module reaches none of them. */
  @ParameterizedTest
  @ValueSource(strings = {
      "org.springframework.web.reactive..", "reactor..", "org.opentmf.client.reactive.."})
  void restModule_shouldNotDependOnReactivePackage(String reactivePackage) {
    ArchRule rule = ArchRuleDefinition.noClasses()
        .should().dependOnClassesThat()
        .resideInAnyPackage(reactivePackage);
    rule.check(classes);
  }

  @Test
  void restModule_shouldNotDependOnReactiveTokenService() {
    ArchRule rule = ArchRuleDefinition.noClasses()
        .should().dependOnClassesThat()
        .haveFullyQualifiedName("org.opentmf.client.reactive.service.api.TokenService");
    rule.check(classes);
  }
}
