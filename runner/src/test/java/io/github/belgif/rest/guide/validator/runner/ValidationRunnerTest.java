package io.github.belgif.rest.guide.validator.runner;

import io.github.belgif.rest.guide.validator.runner.output.OutputType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ValidationRunnerTest {

    private static final String DEFINITIONS = """
                openapi: 3.0.0
                x-reusable-definitions-only: true
                info:
                  title: Common schemas
                  version: v1
                paths: {}
                components:
                  schemas:
                    Pet:
                      type: object
                """;

    @Test
    void validatesNestedFilesOnlyWhenRecursivelySelected(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("good.yaml"), DEFINITIONS);
        Files.writeString(Files.createDirectory(directory.resolve("nested")).resolve("bad.yaml"),
                DEFINITIONS.replace("Pet:", "bad_name:"));

        var runner = ValidationRunner.builder().groupBy("rule").outputTypes(List.of(OutputType.NONE));
        assertTrue(runner.files(List.of(directory.toFile())).build().executeRules());
        assertFalse(runner.files(List.of(new File(directory.toFile(), "**/*.yaml"))).build().executeRules());
        assertThrows(FileNotFoundException.class, () -> runner.files(List.of(new File(directory.toFile(), "hoempapa/*.yaml"))).build().executeRules());
        assertFalse(runner.files(List.of(new File(directory.toFile(), "hoempapa/*.yaml"), new File(directory.toFile(), "**/*.yaml"))).build().executeRules());
    }

    @Test
    void skipsUnrelatedGlobMatchesButStillValidatesLaterApisAndLiteralInputs(@TempDir Path directory) throws IOException {
        var config = Files.writeString(directory.resolve("config.yaml"), "service:\n  name: example\n").toFile();
        Files.writeString(Files.createDirectory(directory.resolve("nested")).resolve("api.yaml"),
                DEFINITIONS.replace("Pet:", "bad_name:"));
        var glob = new File(directory.toFile(), "**/*.yaml");

        assertFalse(run(glob));
        var literalFailure = assertThrows(RuntimeException.class, () -> run(config));
        assertTrue(literalFailure.getMessage().contains(config.getAbsolutePath()), literalFailure::getMessage);
        assertEquals(literalFailure.getMessage(), assertThrows(RuntimeException.class, () -> run(glob, config)).getMessage());
        assertEquals(literalFailure.getMessage(), assertThrows(RuntimeException.class, () -> run(directory.toFile())).getMessage());

        var missing = directory.resolve("missing.yaml").toFile();
        assertEquals("File not found: " + missing.getAbsolutePath(),
                assertThrows(FileNotFoundException.class, () -> run(missing)).getMessage());
    }

    @Test
    void reportsNoFilesWhenAllGlobMatchesAreSkipped(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("config.yaml"), "service: example\n");
        assertEquals("No files found to validate. Please check the provided file paths.",
                assertThrows(FileNotFoundException.class, () -> run(new File(directory.toFile(), "*.yaml"))).getMessage());
    }

    @Test
    void surfacesMalformedGlobMatches(@TempDir Path directory) throws IOException {
        var malformed = Files.writeString(directory.resolve("api.json"), "{\"openapi\":").toFile();
        var exception = assertThrows(RuntimeException.class, () -> run(new File(directory.toFile(), "*.json")));
        assertTrue(exception.getMessage().contains("Unable to read openapi file"));
        assertTrue(exception.getMessage().contains(malformed.getAbsolutePath()));
        assertInstanceOf(IOException.class, exception.getCause());
    }

    @Test
    void validatesUnsupportedVersionsFromGlobsAsItDoesLiteralInputs(@TempDir Path directory) throws IOException {
        var unsupported = Files.writeString(directory.resolve("api.yaml"),
                DEFINITIONS.replace("3.0.0", "'3.1.0'")).toFile();
        assertFalse(run(unsupported));
        assertFalse(run(new File(directory.toFile(), "*.yaml")));
    }

    private static boolean run(File... files) throws FileNotFoundException {
        return ValidationRunner.builder().groupBy("rule").outputTypes(List.of(OutputType.NONE))
                .files(List.of(files)).build().executeRules();
    }

    @Test
    void testListOptionsOutputDir() throws IOException {
        File file = Files.createTempFile("tmp", "tmp").toFile();
        List<File> files = new ArrayList<>();
        files.add(file);
        List<OutputType> outputTypes = new ArrayList<>();
        outputTypes.add(OutputType.CONSOLE);
        ValidationRunner runner = new ValidationRunner(files, null, outputTypes, null, null, null);
        assertFalse(runner.listOptions().contains("OutputDir"));
    }

}
