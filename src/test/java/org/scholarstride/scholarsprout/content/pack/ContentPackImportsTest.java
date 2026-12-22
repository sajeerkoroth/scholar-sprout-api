package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackException.Code;
import org.scholarstride.scholarsprout.content.pack.ContentPackImport.Failure;
import org.scholarstride.scholarsprout.content.pack.ContentPackImport.Status;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskRejectedException;

/** Download failures, the bounded history and shutdown, without a database. The "GitHub" is a server on this machine. */
class ContentPackImportsTest {

    static final String TAG = "content-v1.0.0";
    static final String TOKEN = "test-token-value";

    @Test
    void aRefusedTokenAndAGitHubErrorSayWhatToDo() throws IOException {
        assertThat(failureWhenGitHubAnswers(401).reason()).contains("401", "SCHOLARSPROUT_CONTENT_GITHUB_TOKEN");
        assertThat(failureWhenGitHubAnswers(403).reason()).contains("403", "SCHOLARSPROUT_CONTENT_GITHUB_TOKEN");
        assertThat(failureWhenGitHubAnswers(502).reason()).contains("502", "Try again later");
    }

    @Test
    void anUnreachableGitHubIsASourceError() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closedPort = socket.getLocalPort();
        }
        assertThat(failure(github("http://127.0.0.1:" + closedPort, TOKEN)).reason()).contains("could not be reached");
    }

    @Test
    void aMissingTokenIsNamed() {
        assertThat(failure(github("http://127.0.0.1:1", "")).reason())
            .contains("SCHOLARSPROUT_CONTENT_GITHUB_TOKEN is not set");
    }

    @Test
    void unreadableFilesAreASourceErrorWithoutTheirPath() {
        assertThat(failure(_ -> {
            throw new UncheckedIOException(new IOException("/secret/path"));
        }).reason()).doesNotContain("/secret");
    }

    @Test
    void onlyTheLastFewImportsAreKept() {
        ContentPackImporter importer = mock(ContentPackImporter.class);
        when(importer.importPack(anyString())).thenThrow(ContentPackException.notFound(TAG));
        ContentPackImports imports = new ContentPackImports(importer, new SyncTaskExecutor(), Clock.systemUTC());
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i <= ContentPackImports.KEPT; i++) {
            ids.add(imports.start(TAG).current().id());
        }
        assertThat(imports.find(ids.getFirst())).isEmpty();
        assertThat(ids.subList(1, ids.size())).allSatisfy(id -> assertThat(imports.find(id)).isPresent());
    }

    @Test
    void anImportRefusedAtShutdownDoesNotCountAsRunning() {
        ContentPackImports imports = new ContentPackImports(mock(ContentPackImporter.class), _ -> {
            throw new TaskRejectedException("shutting down");
        }, Clock.systemUTC());
        for (int i = 0; i < 2; i++) { // the second would answer "still running" if the first had been kept
            assertThatThrownBy(() -> imports.start(TAG)).isInstanceOf(TaskRejectedException.class);
        }
    }

    private static Failure failureWhenGitHubAnswers(int status) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        server.start();
        try {
            return failure(github("http://127.0.0.1:" + server.getAddress().getPort(), TOKEN));
        } finally {
            server.stop(0);
        }
    }

    private static PackSource github(String api, String token) {
        return new ContentPackConfig().packSource(
            new ContentProperties("github", null, "owner/content", token, api, null, null));
    }

    /** Runs an import on this thread; fetching the pack fails before the importer needs anything else. */
    private static Failure failure(PackSource source) {
        ContentPackImports imports = new ContentPackImports(
            new ContentPackImporter(source, null, null, null, null, null), new SyncTaskExecutor(), Clock.systemUTC());
        ContentPackImport ended = imports.find(imports.start(TAG).current().id()).orElseThrow();
        assertThat(ended.status()).isEqualTo(Status.FAILED);
        assertThat(ended.finishedAt()).isNotNull();
        assertThat(ended.error().code()).isEqualTo(Code.SOURCE_ERROR);
        assertThat(ended.error().reason()).doesNotContain(TOKEN, "http", "127.0.0.1", "Exception");
        return ended.error();
    }
}
