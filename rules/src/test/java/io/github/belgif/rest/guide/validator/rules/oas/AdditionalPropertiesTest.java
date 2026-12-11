package io.github.belgif.rest.guide.validator.rules.oas;

import io.github.belgif.rest.guide.validator.rules.AbstractOasRuleTest;
import org.junit.jupiter.api.Test;

public class AdditionalPropertiesTest extends AbstractOasRuleTest {

    @Test
    void testValidOpenApi() {
        assertNoViolations(callRules("openapi.yaml"));
    }

    @Test
    void testViolatingOpenApi() {
        assertErrorCount(1, callRules("violatingOpenapi.yaml"));
    }

}