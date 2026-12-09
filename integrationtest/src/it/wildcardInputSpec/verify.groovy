import groovy.json.JsonSlurper

String log = new File(basedir, "build.log").text

assert log.contains("OpenApi validation summary")
assert ! log.contains("[ERROR]")
assert log.count("#/components/schemas/shared_bad") == 1

def report = new JsonSlurper().parse(new File(basedir, "target/wildcards.json"))
def rootFindings = report.violations["openapi.yaml"]?.occurrences?.findAll { it.ruleId == "[oas-comp]" }
assert rootFindings*.pointer == ["#/components/schemas/root_bad"]

def roots = ["inputs/api.yaml", "inputs/nested/api.yaml"].collect { new File(basedir, it).absolutePath }
roots.each { path ->
    def findings = report.violations[path].occurrences.findAll { it.ruleId == "[oas-comp]" }
    assert findings.size() == 1
    assert findings[0].fileName == path
    assert findings[0].pointer == "#/components/schemas/local_bad"
}
def shared = report.violations["shared.yaml"].occurrences.findAll { it.ruleId == "[oas-comp]" }
assert shared.size() == 1
assert shared[0].pointer == "#/components/schemas/shared_bad"
