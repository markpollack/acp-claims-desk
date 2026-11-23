package com.example.claimsdesk.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

/**
 * A conversation's working directory: a copy of the policy wording, of the claim's policy schedule and of the
 * claim's files, and nothing else. They are the agent's inputs. The one file the agent may write, with a person's
 * permission, is {@link #DRAFT}. It decides what is given to the agent; GAPS.md records what Claude Code was
 * observed to do outside it.
 */
public final class WorkingDirectory {

    /** The decision draft: the only write the application lets anyone allow. */
    public static final String DRAFT = "decision-draft.md";

    static final String POLICY_WORDING = "policy/homeguard-policy-wording.md";
    static final String SCHEDULE = "policy-schedule.md";

    private WorkingDirectory() {}

    static Path prepare(Path directory, Path domainDir, String claimNumber, String policyNumber) {
        Path claimDir = domainDir.resolve("claims").resolve(claimNumber);
        Path schedule = domainDir.resolve("policy/schedules").resolve(policyNumber + ".md");
        if (!Files.isDirectory(claimDir) || !Files.isRegularFile(schedule)) {
            throw new IllegalArgumentException("No files for claim " + claimNumber + " on policy " + policyNumber);
        }
        try {
            Files.createDirectories(directory);
            Path wording = domainDir.resolve(POLICY_WORDING);
            Files.copy(wording, directory.resolve(wording.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(schedule, directory.resolve(SCHEDULE), StandardCopyOption.REPLACE_EXISTING);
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
