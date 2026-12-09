package io.github.belgif.rest.guide.validator.core;

import io.github.belgif.rest.guide.validator.core.parser.Parser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViolationReportTest {

    @Test
    void aggregatesExactDuplicatesWithoutCombiningDistinctFilesWithTheSameBasename() {
        var first = new File("a", "common.yaml").getAbsoluteFile();
        var second = new File("b", "common.yaml").getAbsoluteFile();
        var report1 = new ViolationReport();
        var report2 = new ViolationReport();
        report1.addViolation("[rule]", "Description", null, new Line(first, 1), ViolationLevel.REQUIRED, "/info");
        report2.addViolation("[rule]", "Description", null, new Line(new File(first.getPath()), 1), ViolationLevel.REQUIRED, "/info");
        report2.addViolation("[rule]", "Description", null, new Line(second, 1), ViolationLevel.REQUIRED, "/info");

        var findings = new ViolationReport(List.of(report1, report2)).getViolations();
        assertEquals(2, findings.size());
        assertEquals(Set.of(first, second), findings.stream().map(v -> v.getLineNumber().getFile()).collect(Collectors.toSet()));
    }

    @Test
    void keepsAnIgnoredMarkerForEachExcludedSourceWithTheSameBasename(@TempDir Path directory) throws IOException {
        var root = Files.writeString(directory.resolve("openapi.yaml"), """
                openapi: 3.0.0
                info:
                  title: Root
                  version: v1
                paths: {}
                components:
                  schemas:
                    First:
                      $ref: 'a/common.yaml#/components/schemas/First'
                    Second:
                      $ref: 'b/common.yaml#/components/schemas/Second'
                """);
        String definitions = """
                openapi: 3.0.0
                info:
                  title: Common
                  version: v1
                paths: {}
                components:
                  schemas:
                    %s:
                      type: object
                """;
        var first = Files.writeString(Files.createDirectory(directory.resolve("a")).resolve("common.yaml"), definitions.formatted("First"));
        var second = Files.writeString(Files.createDirectory(directory.resolve("b")).resolve("common.yaml"), definitions.formatted("Second"));
        var report = new ViolationReport();
        report.setExcludedFiles(List.of("**common.yaml"));
        var result = new Parser(root.toFile()).parse(report);

        result.getSchemas().stream().filter(definition -> definition.getOpenApiFile().getName().equals("common.yaml"))
                .forEach(definition -> report.addViolation("[rule]", "Description", definition, ViolationLevel.REQUIRED));

        assertEquals(2, report.getIgnoredViolations().size());
        assertEquals(Set.of(first.toFile(), second.toFile()), report.getIgnoredViolations().stream()
                .map(v -> v.getLineNumber().getFile()).collect(Collectors.toSet()));
    }

    @Test
    void violationsWithNonRecursiveIgnoredFilesTest() {
        List<String> excludedFiles = new ArrayList<>();
        excludedFiles.add("schemas/*");

        var oas = new ViolationReport();
        oas.setExcludedFiles(excludedFiles);
        var file = new File(getClass().getResource("../rules/referencedFiles/openapi.yaml").getFile());
        var parserResult = new Parser(file).parse(oas);

        var defIgnored = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/EmployerClasses")).findAny();
        assertTrue(defIgnored.isPresent());
        var defIncluded = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/Problem")).findAny();
        assertTrue(defIncluded.isPresent());

        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", defIgnored.get(), ViolationLevel.REQUIRED);
        oas.addViolation("[rule-name]", "This violation should be included", "reason", defIncluded.get(), ViolationLevel.REQUIRED);

        var ignoredViolations = oas.getIgnoredViolations();
        var includedViolations = oas.getActionableViolations();

        assertEquals(1, ignoredViolations.size());
        assertEquals(1, includedViolations.size());

        assertEquals("employer.yaml", ignoredViolations.get(0).getLineNumber().getFileName());
        assertEquals("problem-v1.yaml", includedViolations.get(0).getLineNumber().getFileName());
    }

    @Test
    void violationsWithRecursiveIgnoredFilesTest() {
        List<String> excludedFiles = new ArrayList<>();
        excludedFiles.add("schemas/**");

        var oas = new ViolationReport();
        oas.setExcludedFiles(excludedFiles);
        var file = new File(getClass().getResource("../rules/referencedFiles/openapi.yaml").getFile());
        var parserResult = new Parser(file).parse(oas);

        var employerSchema = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/EmployerClasses")).findAny();
        assertTrue(employerSchema.isPresent());
        var problemSchema = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/Problem")).findAny();
        assertTrue(problemSchema.isPresent());

        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", employerSchema.get(), ViolationLevel.REQUIRED);
        oas.addViolation("[rule-name]", "This violation should be ignored", "reason",problemSchema.get(), ViolationLevel.REQUIRED);

        var ignoredViolations = oas.getIgnoredViolations();
        var includedViolations = oas.getActionableViolations();

        assertEquals(2, ignoredViolations.size());
        assertEquals(0, includedViolations.size());

        assertEquals("employer.yaml", ignoredViolations.get(0).getLineNumber().getFileName());
        assertEquals("problem-v1.yaml", ignoredViolations.get(1).getLineNumber().getFileName());
    }

    @Test
    void violationsWithIgnoredFilesWildcardTest() {
        List<String> excludedFiles = new ArrayList<>();
        excludedFiles.add("**.yaml");

        var oas = new ViolationReport();
        oas.setExcludedFiles(excludedFiles);
        var file = new File(getClass().getResource("../rules/referencedFiles/openapi.yaml").getFile());
        var parserResult = new Parser(file).parse(oas);

        var employerSchema = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/EmployerClasses")).findAny();
        assertTrue(employerSchema.isPresent());
        var logoSchema = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/LogoMetaData")).findAny();
        assertTrue(logoSchema.isPresent());
        var logoPath = parserResult.getPathDefinitions().stream().filter(path -> path.getJsonPointer().toString().equals("/paths/~1logos")).findAny();
        assertTrue(logoPath.isPresent());

        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", employerSchema.get(), ViolationLevel.REQUIRED);
        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", logoSchema.get(), ViolationLevel.REQUIRED);
        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", logoPath.get(), ViolationLevel.REQUIRED);

        var ignoredViolations = oas.getIgnoredViolations();
        var includedViolations = oas.getActionableViolations();

        assertEquals(3, ignoredViolations.size());
        assertEquals(0, includedViolations.size());

        assertEquals("employer.yaml", ignoredViolations.get(0).getLineNumber().getFileName());
        assertEquals("logo.yaml", ignoredViolations.get(1).getLineNumber().getFileName());
        assertEquals("openapi.yaml", ignoredViolations.get(2).getLineNumber().getFileName());

    }

    @Test
    void violationsWithTwoIgnoredFilesTest() {
        List<String> excludedFiles = new ArrayList<>();
        excludedFiles.add("../logo.yaml");
        excludedFiles.add("schemas/belgif/**");

        var oas = new ViolationReport();
        oas.setExcludedFiles(excludedFiles);
        var file = new File(getClass().getResource("../rules/referencedFiles/openapi.yaml").getFile());
        var parserResult = new Parser(file).parse(oas);

        var logoSchema = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/LogoMetaData")).findAny();
        assertTrue(logoSchema.isPresent());
        var problemSchema = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/Problem")).findAny();
        assertTrue(problemSchema.isPresent());

        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", logoSchema.get(), ViolationLevel.REQUIRED);
        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", problemSchema.get(), ViolationLevel.REQUIRED);

        var ignoredViolations = oas.getIgnoredViolations();
        var includedViolations = oas.getActionableViolations();

        assertEquals(2, ignoredViolations.size());
        assertEquals(0, includedViolations.size());

        assertEquals("logo.yaml", ignoredViolations.get(0).getLineNumber().getFileName());
        assertEquals("problem-v1.yaml", ignoredViolations.get(1).getLineNumber().getFileName());
    }

    @Test
    void multipleViolationsInOneIgnoredFileOnlyHaveOneViolationInOutputTest() {
        List<String> excludedFiles = new ArrayList<>();
        excludedFiles.add("../logo.yaml");

        var oas = new ViolationReport();
        oas.setExcludedFiles(excludedFiles);
        var file = new File(getClass().getResource("../rules/referencedFiles/openapi.yaml").getFile());
        var parserResult = new Parser(file).parse(oas);

        var logoMetaSchema = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/LogoMetaData")).findAny();
        assertTrue(logoMetaSchema.isPresent());
        var logoSchema = parserResult.getSchemas().stream().filter(schema -> schema.getJsonPointer().toString().equals("/components/schemas/LogoMetaData")).findAny();
        assertTrue(logoSchema.isPresent());

        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", logoMetaSchema.get(), ViolationLevel.REQUIRED);
        oas.addViolation("[rule-name]", "This violation should be ignored", "reason", logoSchema.get(), ViolationLevel.REQUIRED);

        assertEquals(0, oas.getActionableViolations().size());
        assertEquals(1, oas.getIgnoredViolations().size());
    }

}
