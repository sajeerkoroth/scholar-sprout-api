package org.scholarstride.scholarsprout.content.pack;

import java.util.Optional;
import java.util.UUID;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** ADMIN only (see SecurityConfig: /api/v1/admin/**). Contract: importContentPack, getContentPackImport. */
@RestController
@RequestMapping("/api/v1/admin/content-packs")
class ContentPackController {

    private final ContentPackImports imports;

    ContentPackController(ContentPackImports imports) {
        this.imports = imports;
    }

    @PostMapping("/{tag}/import")
    ResponseEntity<ContentPackImport> importPack(@PathVariable String tag) {
        if (!ContentPackImporter.TAG.matcher(tag).matches()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not a content pack tag");
        }
        try {
            ContentPackImports.Start start = imports.start(tag);
            return ResponseEntity.status(start.accepted() ? HttpStatus.ACCEPTED : HttpStatus.CONFLICT)
                .body(start.current());
        } catch (TaskRejectedException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The API is shutting down", e);
        }
    }

    @GetMapping("/imports/{importId}")
    ContentPackImport status(@PathVariable String importId) {
        return find(importId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown import; import the tag again"));
    }

    /** An id that is no UUID is as unknown as any other. */
    private Optional<ContentPackImport> find(String importId) {
        try {
            return imports.find(UUID.fromString(importId));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
