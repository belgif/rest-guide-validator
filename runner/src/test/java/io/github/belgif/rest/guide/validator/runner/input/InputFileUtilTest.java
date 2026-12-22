package io.github.belgif.rest.guide.validator.runner.input;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class InputFileUtilTest {

    private static final String OPENAPI = """
            {
              "openapi": "3.0.0",
              "info": {"title": "Test API", "version": "1.0.0"},
              "paths": {}
            }
            """;

    @Test
    void expandsSingleAndRecursiveWildcards(@TempDir Path directory) throws IOException {
        File direct = writeOpenApi(directory.resolve("api1.yaml"));
        File nested = writeOpenApi(Files.createDirectories(directory.resolve("nested").resolve("deep")).resolve("api2.yaml"));
        File yml = writeOpenApi(directory.resolve("config.yml"));
        File json = writeOpenApi(directory.resolve("config.json"));
        File longer = writeOpenApi(directory.resolve("api12.yaml"));
        Files.createFile(directory.resolve("config.txt"));
        Files.createDirectory(directory.resolve("folder.yaml"));

        assertEquals(List.of(direct), InputFileUtil.expandInputFiles(List.of(glob(directory, "api?.yaml"))));
        assertEquals(List.of(direct, longer, nested), InputFileUtil.expandInputFiles(List.of(glob(directory, "**/api*.yaml"))));
        assertEquals(List.of(direct, longer, json, yml), InputFileUtil.expandInputFiles(List.of(glob(directory, "*"))));
        assertEquals(List.of(directory.toFile()), InputFileUtil.expandInputFiles(List.of(directory.toFile())));
    }

    @Test
    void keepsLiteralDirectoryNamesInPatterns(@TempDir Path directory) throws IOException {
        var prefix = Files.createDirectory(directory.resolve("[workspace]"));
        var nested = Files.createDirectories(prefix.resolve("nested").resolve("[apis]"));
        var api = writeOpenApi(nested.resolve("api[1].yaml"));
        var api2 = writeOpenApi(nested.resolve("api[2].yaml"));
        var otherFolder = Files.createDirectories(prefix.resolve("other").resolve("[not-apis]"));
        var api3 = writeOpenApi(otherFolder.resolve("api[3].yaml"));

        assertEquals(List.of(api), InputFileUtil.expandInputFiles(List.of(glob(prefix, "*/[apis]/*[1].yaml"))));
        assertEquals(List.of(api, api2, api3), InputFileUtil.expandInputFiles(List.of(glob(prefix, "*/[*apis]/*.yaml"))));
    }

    @Test
    void skipsGlobMatchesWithUnsupportedExtensions(@TempDir Path directory) throws IOException {
        writeOpenApi(directory.resolve("unsupported.txt"));
        assertEquals(List.of(), InputFileUtil.expandInputFiles(List.of(glob(directory, "*.txt"))));
    }

    @Test
    void returnsEmptyForPatternsWithNoMatches(@TempDir Path directory) {
        assertEquals(List.of(), InputFileUtil.expandInputFiles(List.of(glob(directory, "*[.yaml"))));
        assertEquals(List.of(), InputFileUtil.expandInputFiles(List.of(glob(directory, "missing/**/*.yaml"))));
    }

    @Test
    void doesNotFollowDirectorySymlinks(@TempDir Path directory, @TempDir Path external) throws IOException {
        File direct = writeOpenApi(directory.resolve("api.yaml"));
        writeOpenApi(external.resolve("linked.yaml"));
        try {
            Files.createSymbolicLink(directory.resolve("linked"), external);
        } catch (IOException | UnsupportedOperationException e) {
            assumeTrue(false, () -> "Cannot create a directory symlink: " + e);
        }
        assertEquals(List.of(direct), InputFileUtil.expandInputFiles(List.of(glob(directory, "**/*.yaml"))));
    }

    private static File glob(Path prefix, String pattern) {
        return new File(prefix.toString() + "/" + pattern);
    }

    private static File writeOpenApi(Path path) throws IOException {
        return Files.writeString(path, OPENAPI).toFile();
    }

    @Test
    void testJsonAndYamlFilesFromList() {
        File yamlFile1 = new File("myFirstYamlFile.yaml");
        File jsonFile1 = new File("myFirstJsonFile.json");
        File yamlFile2 = new File("mySecondYamlFile.yaml");
        File jsonFile2 = new File("mySecondJsonFile.json");
        File otherFile = new File("myOtherFile.other");
        List<File> files = new ArrayList<>();
        files.add(yamlFile1);
        files.add(jsonFile1);
        files.add(yamlFile2);
        files.add(jsonFile2);
        files.add(otherFile);

        List<File> filesToProcess = InputFileUtil.getJsonAndYamlFiles(files);
        assertTrue(filesToProcess.contains(yamlFile1.getAbsoluteFile()));
        assertTrue(filesToProcess.contains(yamlFile2.getAbsoluteFile()));
        assertTrue(filesToProcess.contains(jsonFile1.getAbsoluteFile()));
        assertTrue(filesToProcess.contains(jsonFile2.getAbsoluteFile()));
        assertFalse(filesToProcess.contains(otherFile.getAbsoluteFile()));
    }

    @Test
    void testJsonAndYamlFilesFromDirectory() throws IOException {
        Path directory = Files.createTempDirectory("tmp");
        Path yamlFile1 = Files.createFile(directory.resolve("myFirstYamlFile.yaml"));
        Path jsonFile1 = Files.createFile(directory.resolve("myFirstJsonFile.json"));
        Path yamlFile2 = Files.createFile(directory.resolve("mySecondYamlFile.yaml"));
        Path jsonFile2 = Files.createFile(directory.resolve("mySecondJsonFile.json"));
        Path otherFile = Files.createFile(directory.resolve("myOtherFile.other"));

        List<File> filesToProcess = InputFileUtil.getJsonAndYamlFiles(directory.toFile());
        assertTrue(filesToProcess.contains(yamlFile1.toFile().getAbsoluteFile()));
        assertTrue(filesToProcess.contains(yamlFile2.toFile().getAbsoluteFile()));
        assertTrue(filesToProcess.contains(jsonFile1.toFile().getAbsoluteFile()));
        assertTrue(filesToProcess.contains(jsonFile2.toFile().getAbsoluteFile()));
        assertFalse(filesToProcess.contains(otherFile.toFile().getAbsoluteFile()));
    }

}