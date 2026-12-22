String log = new File(basedir, "build.log").text

log.contains("alsoNotOpenApi.yml")
log.contains("notOpenApi.yaml")
log.contains("notOpenapi.json")
