package com.example.claimsdesk.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

/**
 * A conversation's working directory: a copy of the policy wording and of one claim's files, and nothing else. It
 * decides what is given to the agent; GAPS.md records what Claude Code was observed to do outside it.
 */
final class WorkingDirectory {

    static final String POLICY_WORDING = "policy/homeguard-policy-wording.md";

    private WorkingDirectory() {}

    static Path prepare(Path directory, Path domainDir, String claimNumber) {
        Path claimDir = domainDir.resolve("claims").resolve(claimNumber);
        if (!Files.isDirectory(claimDir)) {
            throw new IllegalArgumentException("No files for claim " + claimNumber);
        }
        try {
            Files.createDirectories(directory);
            Path wording = domainDir.resolve(POLICY_WORDING);
            Files.copy(wording, directory.resolve(wording.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            try (Stream<Path> files = Files.list(claimDir)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    Files.copy(file, directory.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            return directory.toAbsolutePath().normalize();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot prepare " + directory, e);
        }
    }
}
