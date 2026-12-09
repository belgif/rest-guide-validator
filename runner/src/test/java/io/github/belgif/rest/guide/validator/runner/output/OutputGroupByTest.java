package io.github.belgif.rest.guide.validator.runner.output;

import io.github.belgif.rest.guide.validator.core.Line;
import io.github.belgif.rest.guide.validator.core.Violation;
import io.github.belgif.rest.guide.validator.core.ViolationLevel;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OutputGroupByTest {

    @Test
    void testRuleOutputDistinguishesDoubleFileNames() {
        File first = new File("a", "common.yaml").getAbsoluteFile();
        File second = new File("b", "common.yaml").getAbsoluteFile();
        File unique = new File("a", "unique.yaml").getAbsoluteFile();
        var findings = List.of(
                new Violation("rule1", "Description", ViolationLevel.REQUIRED, new Line(first, 1), "/info"),
                new Violation("rule2", "Description", ViolationLevel.REQUIRED, new Line(second, 1), "/info"),
                new Violation("rule1", "Description", ViolationLevel.REQUIRED, new Line(unique, 1), "/info"),
                new Violation("rule2", "Description", ViolationLevel.REQUIRED, new Line(unique, 2), "/info"));

        OutputGroupBy.RULE.groupViolations(findings);

        assertTrue(findings.get(0).getReportMessage().contains(first.getAbsolutePath()));
        assertTrue(findings.get(1).getReportMessage().contains(second.getAbsolutePath()));
        for (var finding : findings.subList(2, 4)) {
            assertTrue(finding.getReportMessage().contains(unique.getName()));
            assertFalse(finding.getReportMessage().contains(unique.getAbsolutePath()));
        }
    }

    @Test
    void groupByRuleTest() {
        OutputGroupBy outputGroupBy = OutputGroupBy.RULE;
        Map<String, List<Violation>> groupedViolations = outputGroupBy.groupViolations(getViolationCollection());

        // Assert all rules are in separate groups
        assertEquals(8, groupedViolations.size());

        List<String> keyList = new ArrayList<>(groupedViolations.keySet());
        // Assert correct order
        assertTrue(keyList.get(0).contains("rule1"));
        assertTrue(keyList.get(1).contains("rule1"));
        assertTrue(keyList.get(2).contains("rule2"));
        assertTrue(keyList.get(3).contains("rule3"));
        assertTrue(keyList.get(4).contains("rule5"));
        assertTrue(keyList.get(5).contains("rule4"));
        assertTrue(keyList.get(6).contains("rule5"));
        assertTrue(keyList.get(7).contains("rule1"));
        assertTrue(keyList.get(7).contains("ignored"));
    }

    @Test
    void groupByRuleSubGroupsHaveCorrectOrderTest() {
        OutputGroupBy outputGroupBy = OutputGroupBy.RULE;
        Map<String, List<Violation>> groupedViolations = outputGroupBy.groupViolations(getViolationCollection());
        List<String> keyList = new ArrayList<>(groupedViolations.keySet());
        assertEquals("file2", groupedViolations.get(keyList.get(0)).get(1).getLineNumber().getFileName());
    }

    @Test
    void groupByRuleGroupMessagesAreSetCorrectlyTest() {
        OutputGroupBy outputGroupBy = OutputGroupBy.RULE;
        Map<String, List<Violation>> groupedViolations = outputGroupBy.groupViolations(getViolationCollection());
        List<String> keyList = new ArrayList<>(groupedViolations.keySet());

        assertEquals("[REQUIRED]     rule1        description",keyList.get(0));
        assertEquals("[REQUIRED]     rule1        nope",keyList.get(1));
        assertTrue(keyList.get(keyList.size()-1).contains("IGNORED"));
    }

    @Test
    void groupByRuleViolationReportMessagesAreSetCorrectlyTest() {
        OutputGroupBy outputGroupBy = OutputGroupBy.RULE;
        Map<String, List<Violation>> groupedViolations = outputGroupBy.groupViolations(getViolationCollection());
        List<String> keyList = new ArrayList<>(groupedViolations.keySet());

        assertTrue(keyList.get(0).contains("description"));
        assertTrue(keyList.get(keyList.size()-1).contains("ignored"));
        List<Violation> violations = groupedViolations.get(keyList.get(0));
        assertTrue(violations.get(0).getReportMessage().contains("first message"));
        assertFalse(violations.get(0).getReportMessage().contains("null"));
    }

    @Test
    void groupByFileTest() {
        OutputGroupBy outputGroupBy = OutputGroupBy.FILE;
        Map<String, List<Violation>> groupedViolations = outputGroupBy.groupViolations(getViolationCollection());

        // Assert groups are made correctly and in the correct order
        assertEquals(2, groupedViolations.size());

        List<String> keyList = new ArrayList<>(groupedViolations.keySet());
        assertTrue(keyList.get(0).contains("file1"));
        assertTrue(keyList.get(1).contains("file2"));

        // Assert correct amount of violations in each group
        List<Violation> file1 = groupedViolations.get(keyList.get(0));
        List<Violation> file2 = groupedViolations.get(keyList.get(1));
        assertEquals(6, file1.size());
        assertEquals(4, file2.size());
    }

    @Test
    void groupByFileGroupOrderTest() {
        OutputGroupBy outputGroupBy = OutputGroupBy.FILE;
        Map<String, List<Violation>> groupedViolations = outputGroupBy.groupViolations(getViolationCollection());

        List<String> keyList = new ArrayList<>(groupedViolations.keySet());

        List<Violation> file1 = groupedViolations.get(keyList.get(0));
        List<Violation> file2 = groupedViolations.get(keyList.get(1));

        assertEquals(ViolationLevel.REQUIRED, file1.get(0).getLevel());
        assertEquals(ViolationLevel.IGNORED, file1.get(file1.size()-1).getLevel());
        assertEquals(ViolationLevel.REQUIRED, file2.get(0).getLevel());
        assertEquals(ViolationLevel.RECOMMENDED, file2.get(file2.size()-1).getLevel());
    }

    private List<Violation> getViolationCollection() {
        List<Violation> violations = new ArrayList<>();
        File file1 = new File("file1");
        File file2 = new File("file2");
        Violation fileOneMandatoryOne = new Violation("rule1", "description", "first message", ViolationLevel.REQUIRED, new Line(file1, 1), "pointer/to");
        Violation fileOneMandatoryTwo = new Violation("rule2", "description", ViolationLevel.REQUIRED, new Line(file1, 100), "pointer/to");
        Violation fileTwoMandatoryTwo = new Violation("rule2", "description", ViolationLevel.REQUIRED, new Line(file2, 1), "pointer/to");
        Violation fileOneMandatoryThree = new Violation("rule3", "description", ViolationLevel.REQUIRED, new Line(file1, 101), "pointer/to");
        Violation fileOneIgnoredOne = new Violation("rule1", "ignored: this is ignored", ViolationLevel.IGNORED, new Line(file1, 50), "pointer/to");
        Violation fileTwoMandatoryOne = new Violation("rule1", "description", ViolationLevel.REQUIRED, new Line(file2, 20), "pointer/to");
        Violation fileTwoMandatoryOneDifferentMessage = new Violation("rule1", "nope", ViolationLevel.REQUIRED, new Line(file2, 12), "pointer/to");
        Violation fileTwoRecommended = new Violation("rule4", "recommended description", ViolationLevel.RECOMMENDED, new Line(file2, 19), "pointer/to");
        Violation fileOneMandatoryFive = new Violation("rule5", "description of rule5", "This MUST be fixed", ViolationLevel.REQUIRED, new Line(file1, 20), "pointer/to/mandatory");
        Violation fileOneRecommendedFive = new Violation("rule5", "description of rule5", "This SHOULD be fixed", ViolationLevel.RECOMMENDED, new Line(file1, 26), "pointer/to/recommended");

        violations.add(fileTwoRecommended);
        violations.add(fileTwoMandatoryOne);
        violations.add(fileOneMandatoryOne);
        violations.add(fileOneIgnoredOne);
        violations.add(fileOneMandatoryTwo);
        violations.add(fileTwoMandatoryTwo);
        violations.add(fileOneMandatoryThree);
        violations.add(fileTwoMandatoryOneDifferentMessage);

        violations.add(fileOneMandatoryFive);
        violations.add(fileOneRecommendedFive);

        return violations;
    }

}
