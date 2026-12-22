package org.scholarstride.scholarsprout.content.catalog;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Any signed-in user (SecurityConfig: /api/** authenticated); no child data. Contract: listChapters. */
@RestController
@RequestMapping("/api/v1/chapters")
class ChapterController {

    private final ChapterCatalog chapters;

    ChapterController(ChapterCatalog chapters) {
        this.chapters = chapters;
    }

    @GetMapping
    List<ChapterCatalog.Chapter> list(@RequestParam @Min(0) @Max(12) int grade,
                                      @RequestParam ChapterCatalog.Subject subject) {
        return chapters.forGrade(grade, subject);
    }
}
