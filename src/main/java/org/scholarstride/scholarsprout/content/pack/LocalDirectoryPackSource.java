package org.scholarstride.scholarsprout.content.pack;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Reads {@code <dir>/<tag>/manifest.json} and {@code content.json}: development and tests. */
public final class LocalDirectoryPackSource implements PackSource {

    private final Path dir;

    public LocalDirectoryPackSource(Path dir) {
        this.dir = dir;
    }

    @Override
    public Optional<PackFiles> fetch(String tag) {
        Path packDir = dir.resolve(tag).normalize();
        if (!packDir.startsWith(dir.normalize())) {
            return Optional.empty();
        }
        Path manifest = packDir.resolve("manifest.json");
        Path content = packDir.resolve("content.json");
        if (!Files.isRegularFile(manifest) || !Files.isRegularFile(content)) {
            return Optional.empty();
        }
        try {
            return Optional.of(new PackFiles(Files.readAllBytes(manifest), Files.readAllBytes(content)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
