package io.github.belgif.rest.guide.validator.rules.oas;

import io.github.belgif.rest.guide.validator.rules.AbstractOasRuleTest;
import org.junit.jupiter.api.Test;

public class TypeShouldBeDeclaredTest extends AbstractOasRuleTest {

    @Test
    void testValidOpenapi() {
        assertNoViolations(callRules("openapi.yaml"));
    }

    @Test
    void testInvalidOpenapi() {
        assertErrorCount(2, callRules("invalidOpenapi.yaml"));
    }

}
