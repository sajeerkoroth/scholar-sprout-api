package org.scholarstride.scholarsprout.content.pack;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.scholarstride.scholarsprout.content.pack.ContentPackException.Code;
import org.scholarstride.scholarsprout.content.pack.ContentPackImport.Failure;
import org.scholarstride.scholarsprout.content.pack.ContentPackImport.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Runs content pack imports in the background, one at a time (docs#48: they outlast Cloudflare's request limit).
 * The status lives in memory: production runs one API container, and importing a tag again after a restart is safe.
 * The import opens its own transaction and never looks at the caller, so its thread needs no request context.
 */
@Service
class ContentPackImports {

    private static final Logger log = LoggerFactory.getLogger(ContentPackImports.class);
    static final int KEPT = 10;

    /** @param accepted false when nothing was started because {@code current} is still running */
    record Start(boolean accepted, ContentPackImport current) {
    }

    private final ContentPackImporter importer;
    private final TaskExecutor executor;
    private final Clock clock;
    /** Oldest first, guarded by this. Only the newest can be running, so dropping the oldest never loses that one. */
    private final Map<UUID, ContentPackImport> imports = new LinkedHashMap<>();

    ContentPackImports(ContentPackImporter importer,
                       @Qualifier("contentPackImportExecutor") TaskExecutor executor, Clock clock) {
        this.importer = importer;
        this.executor = executor;
        this.clock = clock;
    }

    /** @throws TaskRejectedException when the API is shutting down */
    synchronized Start start(String tag) {
        Optional<ContentPackImport> running = imports.values().stream()
            .filter(i -> i.status() == Status.RUNNING).findFirst();
        if (running.isPresent()) {
            return new Start(false, running.get());
        }
        ContentPackImport started = ContentPackImport.started(tag, clock.instant());
        imports.put(started.id(), started);
        try {
            executor.execute(() -> run(started));
        } catch (TaskRejectedException e) {
            imports.remove(started.id());
            throw e;
        }
        if (imports.size() > KEPT) {
            imports.remove(imports.keySet().iterator().next());
        }
        return new Start(true, started);
    }

    synchronized Optional<ContentPackImport> find(UUID id) {
        return Optional.ofNullable(imports.get(id));
    }

    private synchronized void finish(ContentPackImport ended) {
        imports.replace(ended.id(), ended);
    }

    private void run(ContentPackImport started) {
        try {
            ImportResult result = importer.importPack(started.tag());
            finish(started.done(result, clock.instant()));
        } catch (Throwable t) { // an Error too: a status left on RUNNING would block every later import
            Failure failure = failure(t);
            finish(started.failed(failure, clock.instant()));
            if (failure.code() == Code.INTERNAL_ERROR) {
                log.error("Import {} of {} failed", started.id(), started.tag(), t);
            } else {
                log.warn("Import {} of {} failed: {} ({})", started.id(), started.tag(), failure.reason(), failure.code());
            }
        }
    }

    /** Own words for everything but our own exceptions: other messages can hold URLs or database details. */
    private static Failure failure(Throwable t) {
        return switch (t) {
            case ContentPackException e -> new Failure(e.code(), e.getMessage());
            case RestClientResponseException e -> new Failure(Code.SOURCE_ERROR, refused(e.getStatusCode().value()));
            case RestClientException _ -> new Failure(Code.SOURCE_ERROR,
                "GitHub could not be reached or did not send the whole pack. Try again later");
            case UncheckedIOException _ -> new Failure(Code.SOURCE_ERROR, "The pack's files could not be read");
            default -> new Failure(Code.INTERNAL_ERROR,
                "Unexpected error. The API log has the details under this import id");
        };
    }

    private static String refused(int status) {
        String answered = "GitHub answered " + status + " to the download. ";
        return status == 401 || status == 403
            ? answered + "Check that SCHOLARSPROUT_CONTENT_GITHUB_TOKEN is valid and may read the content and media repos"
            : answered + "Try again later";
    }
}
