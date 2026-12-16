package org.scholarstride.scholarsprout.content.pack;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Reads {@code <dir>/<tag>/manifest.json} and the data file ({@code content.json} or {@code media.json}): development and tests. */
public final class LocalDirectoryPackSource implements PackSource {

    private final Path dir;
    private final String dataFile;

    public LocalDirectoryPackSource(Path dir) {
        this(dir, "content.json");
    }

    public LocalDirectoryPackSource(Path dir, String dataFile) {
        this.dir = dir;
        this.dataFile = dataFile;
    }

    @Override
    public Optional<PackFiles> fetch(String tag) {
        Path packDir = dir.resolve(tag).normalize();
        if (!packDir.startsWith(dir.normalize())) {
            return Optional.empty();
        }
        Path manifest = packDir.resolve("manifest.json");
        Path content = packDir.resolve(dataFile);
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
