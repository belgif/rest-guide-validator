package io.github.belgif.rest.guide.validator.runner.output;

import io.github.belgif.rest.guide.validator.core.Line;
import io.github.belgif.rest.guide.validator.core.ViolationLevel;
import io.github.belgif.rest.guide.validator.core.ViolationReport;
import io.github.belgif.rest.guide.validator.runner.output.junit.Error;
import io.github.belgif.rest.guide.validator.runner.output.junit.Failure;
import io.github.belgif.rest.guide.validator.runner.output.junit.Testcase;
import io.github.belgif.rest.guide.validator.runner.output.junit.Testsuite;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.fail;

class JUnitOutputWriterTest {
    @Test
    void writeEmpty() {
        try {
            var outputProcessor = new JUnitOutputProcessor(OutputGroupBy.RULE, Files.createTempDirectory("tmp").toFile());
            outputProcessor.write(new Testsuite(), null);
        } catch (IOException e) {
            fail(e);
        }
    }

    @Test
    void write() {
        Testsuite testsuite = Testsuite.builder()
                .name("io.github.belgif.rest.guide.validator.OpenApiValidator")
                .build();

        Testcase testcase = Testcase.builder()
                .classname("io.github.belgif.rest.guide.validator.OpenApiValidator")
                .name("testOk")
                .time("1")
                .build();
        testsuite.addTestcase(testcase);

        testcase = Testcase.builder()
                .classname("io.github.belgif.rest.guide.validator.OpenApiValidator")
                .name("testFail")
                .time("2")
                .failure(new Failure("org.opentest4j.AssertionFailedError:", null, "message"))
                .build();
        testsuite.addTestcase(testcase);

        testcase = Testcase.builder()
                .classname("io.github.belgif.rest.guide.validator.OpenApiValidator")
                .name("testError")
                .time("3")
                .error(new Error("java.RuntimeException", null, "message"))
                .build();
        testsuite.addTestcase(testcase);

        try {
            var outputProcessor = new JUnitOutputProcessor(OutputGroupBy.RULE, Files.createTempDirectory("tmp").toFile());
            outputProcessor.write(testsuite, null);
        } catch (IOException e) {
            fail(e);
        }
    }

    @Test
    void process() {
        try {
            var outputProcessor = new JUnitOutputProcessor(OutputGroupBy.RULE, Files.createTempDirectory("tmp").toFile());
            outputProcessor.process(getViolationAggregator());
        } catch (IOException e) {
            fail(e);
        }
    }

    private ViolationReport getViolationAggregator() throws IOException {
        var openApiViolationAggregator = new ViolationReport();
        openApiViolationAggregator.addViolation("Rule-test", "The rume message", null, new Line(new File(""), 155), ViolationLevel.REQUIRED, "/myPointer");

        return openApiViolationAggregator;
    }

}