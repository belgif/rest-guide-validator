package io.github.belgif.rest.guide.validator.cli;

import io.github.belgif.rest.guide.validator.cli.util.VersionProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class BelgifRestGuideCliTest {

    @Test
    void testStatusCode1WhenNoArgumentsAreGiven() {
        BelgifRestGuideCli cli = new BelgifRestGuideCli();
        CommandLine cmd = new CommandLine(cli);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));
        int exitCode = cmd.execute();
        assertEquals(1, exitCode);
    }

    @Test
    void testHelp() {
        BelgifRestGuideCli cli = new BelgifRestGuideCli();
        CommandLine cmd = new CommandLine(cli);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));
        int exitCode = cmd.execute("--help");
        assertEquals(0, exitCode);
        assertTrue(sw.toString().contains("Options:"));
        assertTrue(sw.toString().contains("'**/*.yaml'"));
        assertFalse(sw.toString().contains("postInstall"));
    }

    @Test
    void testVersion() {
        BelgifRestGuideCli cli = new BelgifRestGuideCli();
        CommandLine cmd = new CommandLine(cli);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));
        int exitCode = cmd.execute("--version");
        assertEquals(0, exitCode);
        String version = VersionProvider.getValidatorVersion();
        assertTrue(sw.toString().contains(version));
    }

    @Test
    void testFailingOpenApiHasStatusCode11() throws URISyntaxException {
        var resourceUrl = getClass().getResource("nested/failingOpenapi.yaml");
        Path path = Paths.get(resourceUrl.toURI());
        BelgifRestGuideCli cli = new BelgifRestGuideCli();
        CommandLine cmd = new CommandLine(cli);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));
        int exitCode = cmd.execute(path.toString());
        assertEquals(11, exitCode);
    }

    @Test
    void testPassingOpenApiHasStatusCode0() throws URISyntaxException {
        var resourceUrl = getClass().getResource("passingOpenapi.yaml");
        Path path = Paths.get(resourceUrl.toURI());
        BelgifRestGuideCli cli = new BelgifRestGuideCli();
        CommandLine cmd = new CommandLine(cli);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));
        int exitCode = cmd.execute(path.toString());
        assertEquals(0, exitCode);
    }

    @Test
    void testLiteralDotAsInputFile(@TempDir Path directory) throws URISyntaxException, IOException {
        var spec = getClass().getResource("nested/failingOpenapi.yaml");
        Files.copy(Path.of(spec.toURI()), directory.resolve("openapi.yaml"));
        BelgifRestGuideCli cli = new BelgifRestGuideCli();
        CommandLine cmd = new CommandLine(cli);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));
        String path = directory.resolve(".").toString();
        int exitCode = cmd.execute(path);
        assertEquals(11, exitCode);
    }

    @Test
    void testInvalidOutputTypeCode0() throws URISyntaxException {
        var resourceUrl = getClass().getResource("passingOpenapi.yaml");
        Path path = Paths.get(resourceUrl.toURI());
        BelgifRestGuideCli cli = new BelgifRestGuideCli();
        CommandLine cmd = new CommandLine(cli);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));
        int exitCode = cmd.execute(path.toString(), "--outputType=invalid");
        assertEquals(0, exitCode);
    }

    @Test
    void testLoggerOutputTypeNotSupportedInCliVersionCode0() throws URISyntaxException {
        var resourceUrl = getClass().getResource("passingOpenapi.yaml");
        Path path = Paths.get(resourceUrl.toURI());
        BelgifRestGuideCli cli = new BelgifRestGuideCli();
        CommandLine cmd = new CommandLine(cli);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));
        int exitCode = cmd.execute(path.toString(), "--outputType=logger");
        assertEquals(0, exitCode);
    }

    @Test
    void testShallowGlobDoesNotSelectNestedFailingSpec() throws URISyntaxException {
        CommandLine cmd = new CommandLine(new BelgifRestGuideCli());
        int exitCode = cmd.execute("--outputType=none", getPrefix() + "*.yaml");
        assertEquals(0, exitCode);
    }

    @Test
    void testRecursiveGlobSelectsNestedFailingSpec() throws URISyntaxException {
        CommandLine cmd = new CommandLine(new BelgifRestGuideCli());
        int exitCode = cmd.execute("--outputType=none", getPrefix() + "**/*.yaml");
        assertEquals(11, exitCode);
    }

    @Test
    void testUnmatchedGlobAloneIsAnInputError() throws URISyntaxException {
        CommandLine cmd = new CommandLine(new BelgifRestGuideCli());
        int exitCode = cmd.execute("--outputType=none", getPrefix() + "missing*.yaml");
        assertEquals(1, exitCode);
    }

    @Test
    void testUnmatchedGlobDoesNotPreventValidationOfMatchingGlob() throws URISyntaxException {
        CommandLine cmd = new CommandLine(new BelgifRestGuideCli());
        String prefix = getPrefix();
        int exitCode = cmd.execute("--outputType=none", prefix + "missing*.yaml", prefix + "*.yaml");
        assertEquals(0, exitCode);
    }

    @Test
    void testMissingLiteralIsAnInputErrorEvenWithMatchingGlob() throws URISyntaxException {
        CommandLine cmd = new CommandLine(new BelgifRestGuideCli());
        String prefix = getPrefix();
        int exitCode = cmd.execute("--outputType=none", prefix + "missing.yaml", prefix + "*.yaml");
        assertEquals(1, exitCode);
    }

    private String getPrefix() throws URISyntaxException {
        var resourceUrl = getClass().getResource("passingOpenapi.yaml");
        return Paths.get(resourceUrl.toURI()).getParent() + File.separator;
    }
}
