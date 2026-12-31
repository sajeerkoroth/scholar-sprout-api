package org.scholarstride.scholarsprout.topic;

import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.Subject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** STUDENT only (SecurityConfig). Contract: findMyTopics, getMyTopic (docs#190). */
@RestController
@RequestMapping("/api/v1/me")
class TopicController {

    static final int LONGEST_QUERY = 60;

    private final Topics topics;

    TopicController(Topics topics) {
        this.topics = topics;
    }

    @GetMapping("/subjects/{subject}/topics")
    Topics.TopicList find(@AuthenticationPrincipal Jwt jwt, @PathVariable Subject subject,
                          @RequestParam(required = false) String q) {
        if (q != null && q.length() > LONGEST_QUERY) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "q is longer than " + LONGEST_QUERY);
        }
        return topics.find(jwt.getSubject(), subject.name(), q);
    }

    @GetMapping("/topics/{skillCode}")
    Topics.Topic topic(@AuthenticationPrincipal Jwt jwt, @PathVariable String skillCode) {
        return topics.topic(jwt.getSubject(), skillCode);
    }
}
