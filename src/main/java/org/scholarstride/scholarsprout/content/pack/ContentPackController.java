package org.scholarstride.scholarsprout.content.pack;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ADMIN only (see SecurityConfig: /api/v1/admin/**). Contract: importContentPack. */
@RestController
@RequestMapping("/api/v1/admin/content-packs")
class ContentPackController {

    private final ContentPackImporter importer;

    ContentPackController(ContentPackImporter importer) {
        this.importer = importer;
    }

    @PostMapping("/{tag}/import")
    ImportResult importPack(@PathVariable String tag) {
        return importer.importPack(tag);
    }
}
