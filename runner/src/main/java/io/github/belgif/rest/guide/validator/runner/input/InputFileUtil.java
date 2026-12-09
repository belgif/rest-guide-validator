package io.github.belgif.rest.guide.validator.runner.input;

import io.github.belgif.rest.guide.validator.core.util.JsonNodeUtil;
import lombok.extern.slf4j.Slf4j;
import org.codehaus.plexus.util.MatchPattern;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

@Slf4j
public class InputFileUtil {

    private InputFileUtil() {
    }

    public static List<File> getJsonAndYamlFiles(File directory) {
        return getJsonAndYamlFiles(List.of(Objects.requireNonNull(directory.listFiles())));
    }

    public static List<File> getJsonAndYamlFiles(List<File> fileList) {
        return fileList.stream().filter(file -> isSupportedFileName(file.getName())).map(File::getAbsoluteFile).toList();
    }

    public static List<File> expandInputFiles(List<File> inputs) {
        List<File> expanded = new ArrayList<>();
        for (File input : inputs) {
            String entry = input.getPath().replace(File.separatorChar, '/');
            int firstWildcard = firstWildcard(entry);
            if (firstWildcard < 0 || input.exists()) {
                expanded.add(input);
            } else {
                List<File> candidates = expandGlob(input, entry, firstWildcard);
                expanded.addAll(filterOpenApiFiles(candidates));
            }
        }
        return expanded.stream().map(f -> f.getAbsoluteFile().toPath().normalize().toFile()).toList();
    }

    private static List<File> expandGlob(File input, String entry, int firstWildcard) {
        int patternStart = entry.lastIndexOf('/', firstWildcard) + 1;
        if (patternStart == 0 && File.separatorChar == '\\' && entry.length() >= 2 && entry.charAt(1) == ':') {
            patternStart = 2;
        }
        String relativePattern = entry.substring(patternStart);
        var segments = List.of(relativePattern.split("/"));
        int maxDepth = segments.contains("**") ? Integer.MAX_VALUE : segments.size();
        var pattern = MatchPattern.fromString("%ant[" + relativePattern.replace('/', File.separatorChar) + "]");
        boolean caseSensitive = File.separatorChar != '\\';

        Path root = Path.of(entry.substring(0, patternStart)).toAbsolutePath();
        List<File> matches = new ArrayList<>();
        try {
            if (isGlobRootDirectory(root)) {
                Files.walkFileTree(root, Set.of(), maxDepth, new SimpleFileVisitor<>() {
                    @Override
                    public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                        return dir.equals(root) || pattern.matchPatternStart(root.relativize(dir).toString(), caseSensitive)
                                ? FileVisitResult.CONTINUE : FileVisitResult.SKIP_SUBTREE;
                    }

                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                        if (attrs.isRegularFile() && pattern.matchPath(root.relativize(file).toString(), caseSensitive)) {
                            matches.add(file.toFile());
                        }
                        return FileVisitResult.CONTINUE;
                    }
                });
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not expand input pattern: " + input, e);
        }
        matches.sort(Comparator.comparing(file -> file.toPath().normalize()));
        return matches;
    }

    private static boolean isGlobRootDirectory(Path root) throws IOException {
        try {
            return Files.readAttributes(root, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).isDirectory();
        } catch (NoSuchFileException e) {
            return false;
        }
    }

    private static int firstWildcard(String entry) {
        for (int i = 0; i < entry.length(); i++) {
            if (entry.charAt(i) == '*' || entry.charAt(i) == '?') {
                return i;
            }
        }
        return -1;
    }

    private static boolean isSupportedFileName(String name) {
        return name.endsWith(".yml") || name.endsWith(".yaml") || name.endsWith(".json");
    }

    private static List<File> filterOpenApiFiles(List<File> files) {
        List<File> openApiFiles = new ArrayList<>();
        for (File file : files) {
            if (isOpenApiFile(file)) {
                openApiFiles.add(file);
            } else {
                log.info("Skipping file {} because it is not an OpenAPI document.", file.getAbsolutePath());
            }
        }
        return openApiFiles;
    }

    private static boolean isOpenApiFile(File file) {
        if (!file.isFile() || !isSupportedFileName(file.getName())) {
            return false;
        }
        return JsonNodeUtil.hasOpenApiMarker(JsonNodeUtil.parseJsonNode(file, file.getName().endsWith(".yaml") || file.getName().endsWith(".yml")));
    }
}
