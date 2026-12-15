package com.aitaskmanager.unit;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Verifies clean architecture inward dependency rules across backend layers.
 */
class ArchitectureBoundaryTest {

    private static final Path MAIN_JAVA = Path.of("src/main/java/com/aitaskmanager");

    @Test
    void domainLayerDoesNotDependOnFrameworksOrAdapters() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA.resolve("domain"),
                List.of(
                        "org.springframework.",
                        "jakarta.persistence.",
                        "jakarta.servlet.",
                        "com.aitaskmanager.adapters.",
                        "com.aitaskmanager.bootstrap.",
                        "com.aitaskmanager.application."));
        assertThat(violations).isEmpty();
    }

    @Test
    void applicationLayerDoesNotDependOnAdaptersOrBootstrap() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA.resolve("application"),
                List.of(
                        "jakarta.persistence.",
                        "jakarta.servlet.",
                        "com.aitaskmanager.adapters.",
                        "com.aitaskmanager.bootstrap."));
        assertThat(violations).isEmpty();
    }

    private List<String> findForbiddenImports(Path root, List<String> forbiddenPrefixes) throws IOException {
        if (!Files.exists(root)) {
            return List.of();
        }
        List<String> violations = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path file : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                for (String line : Files.readAllLines(file)) {
                    String trimmed = line.trim();
                    if (trimmed.startsWith("import ")) {
                        String imported = trimmed.substring("import ".length());
                        for (String prefix : forbiddenPrefixes) {
                            if (imported.startsWith(prefix)) {
                                violations.add(file + ": " + trimmed);
                            }
                        }
                    }
                }
            }
        }
        return violations;
    }
}
