package io.github.belgif.rest.guide.validator.runner.output;

import io.github.belgif.rest.guide.validator.core.Line;
import io.github.belgif.rest.guide.validator.core.ViolationLevel;
import io.github.belgif.rest.guide.validator.core.ViolationReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JUnitOutputProcessorTest {

    @Test
    void duplicateFilenamesAreHandledInOutputFilesTest(@TempDir Path directory) throws IOException {
        var report = new ViolationReport();
        var sources = directory.resolve("specs");
        var first = sources.resolve("a").resolve("common.yaml").toFile();
        var second = sources.resolve("b").resolve("common.yaml").toFile();
        var unique = directory.resolve("unique.yaml").toFile();
        for (var source : new File[]{first, second, unique}) {
            report.addViolation("rule", "Description", null, new Line(source, 1), ViolationLevel.REQUIRED, "/info");
        }

        new JUnitOutputProcessor(OutputGroupBy.FILE, directory.toFile()).process(report);

        try (var files = Files.list(directory)) {
            var reports = files.toList();
            assertEquals(3, reports.size());
            assertTrue(reports.contains(directory.resolve("TEST-unique.yaml.xml")));
            assertTrue(Files.readString(directory.resolve("TEST-a-common.yaml.xml"))
                    .contains("name=\"" + first.getAbsolutePath() + "\""));
            assertTrue(Files.readString(directory.resolve("TEST-b-common.yaml.xml"))
                    .contains("name=\"" + second.getAbsolutePath() + "\""));
        }
    }

    @Test
    void collidingOutputFileNamesAreHandledTest(@TempDir Path directory) throws IOException {
        var report = new ViolationReport();
        var first = directory.resolve("a-b").resolve("common.yaml").toFile();
        var second = directory.resolve("a").resolve("b").resolve("common.yaml").toFile();
        var unique = directory.resolve("a-b-common.yaml").toFile();
        for (var source : new File[]{first, second, unique}) {
            report.addViolation("rule", "Description", null, new Line(source, 1), ViolationLevel.REQUIRED, "/info");
        }

        new JUnitOutputProcessor(OutputGroupBy.FILE, directory.toFile()).process(report);

        try (var files = Files.list(directory)) {
            var reports = files.toList();
            assertEquals(3, reports.size());
            assertTrue(Files.readString(directory.resolve("TEST-a-b-common.yaml.xml"))
                    .contains("name=\"" + unique.getName() + "\""));
            var xml = Files.readString(directory.resolve("TEST-a-b-common.yaml-2.xml"))
                    + Files.readString(directory.resolve("TEST-a-b-common.yaml-3.xml"));
            assertTrue(xml.contains("name=\"" + first.getAbsolutePath() + "\""));
            assertTrue(xml.contains("name=\"" + second.getAbsolutePath() + "\""));
        }
    }

    @Test
    void filenamesDifferingOnlyByCaseProduceSeparateReports(@TempDir Path directory) throws IOException {
        var report = new ViolationReport();
        var lower = directory.resolve("a").resolve("api.yaml").toFile();
        var upper = directory.resolve("a").resolve("API.yaml").toFile();
        report.addViolation("rule", "Lowercase file", null, new Line(lower, 1), ViolationLevel.REQUIRED, "/lowercase");
        report.addViolation("rule", "Uppercase file", null, new Line(upper, 1), ViolationLevel.REQUIRED, "/uppercase");

        new JUnitOutputProcessor(OutputGroupBy.FILE, directory.toFile()).process(report);

        List<String> filenames;
        try (var files = Files.list(directory)) {
            filenames = files.map(path -> path.getFileName().toString()).toList();
        }
        assertEquals(2, filenames.size(), filenames.toString());
        var lowerReport = filenames.contains("TEST-api.yaml.xml") ? "TEST-api.yaml.xml" : "TEST-api.yaml-2.xml";
        var upperReport = lowerReport.equals("TEST-api.yaml.xml") ? "TEST-API.yaml-2.xml" : "TEST-API.yaml.xml";
        assertTrue(filenames.containsAll(List.of(lowerReport, upperReport)), filenames.toString());

        var lowerXml = Files.readString(directory.resolve(lowerReport));
        var upperXml = Files.readString(directory.resolve(upperReport));
        assertTrue(lowerXml.contains("name=\"api.yaml\""));
        assertTrue(lowerXml.contains("#/lowercase"));
        assertFalse(lowerXml.contains("#/uppercase"));
        assertTrue(upperXml.contains("name=\"API.yaml\""));
        assertTrue(upperXml.contains("#/uppercase"));
        assertFalse(upperXml.contains("#/lowercase"));
    }

    @Test
    void processByRule(@TempDir Path directory) throws IOException {
        var report = new ViolationReport();
        var line = new Line(new File("api.yaml"), 1);
        report.addViolation("rule", "First description", null, line, ViolationLevel.REQUIRED, "/first");
        report.addViolation("rule", "Second description", null, line, ViolationLevel.REQUIRED, "/second");

        new JUnitOutputProcessor(OutputGroupBy.RULE, directory.toFile()).process(report);

        var output = directory.resolve("TEST-rule.xml");
        try (var files = Files.list(directory)) {
            assertEquals(List.of(output), files.toList());
        }
        var xml = Files.readString(output);
        assertTrue(xml.contains("name=\"rule\""));
        assertEquals(2, xml.split("<testcase ", -1).length - 1);
        assertTrue(xml.contains("First description\""));
        assertTrue(xml.contains("Second description\""));
    }

    @Test
    void processByFile() throws IOException {
        var processor = new JUnitOutputProcessor(OutputGroupBy.FILE, Files.createTempDirectory(Paths.get("target"), "tmpDirPrefix").toFile());
        try {
            processor.process(getViolationAggregator());
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    private ViolationReport getViolationAggregator() {
        var openApiViolationAggregator = new ViolationReport();
        var file = new File("");
        openApiViolationAggregator.addViolation("Rule-test", "The rule message", null, new Line(file, 155), ViolationLevel.REQUIRED, "/MyPointer");
        openApiViolationAggregator.addViolation("Rule-test", "The rule message", null, new Line(file, 170), ViolationLevel.REQUIRED, "/MyPointer");
        openApiViolationAggregator.addViolation("Rule-test", "The rule message", null, new Line(file, 180), ViolationLevel.REQUIRED, "/MyPointer");

        return openApiViolationAggregator;
    }

}