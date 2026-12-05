package com.starsleap.townmarket;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class AtomicFiles {
    private AtomicFiles() {
    }

    static void writeString(Path file, String content, boolean keepBackup) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, content, StandardCharsets.UTF_8);
        try {
            if (keepBackup && Files.isRegularFile(file)) {
                try {
                    Files.copy(
                            file,
                            file.resolveSibling(file.getFileName() + ".bak"),
                            StandardCopyOption.REPLACE_EXISTING
                    );
                } catch (IOException backupException) {
                    TownMarketMod.LOGGER.warn(
                            "Could not refresh backup for {}", file, backupException
                    );
                }
            }
            try {
                Files.move(
                        temporary,
                        file,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            Files.deleteIfExists(temporary);
            throw exception;
        }
    }
}
