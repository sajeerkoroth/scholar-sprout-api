package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/** The default dev setting is a relative folder; binding it must not fail (it did once, stopping the API). */
class ContentPropertiesTest {

    @Test
    void bindsRelativeLocalDir() {
        var source = new MapConfigurationPropertySource(Map.of(
                "scholarsprout.content.source", "local",
                "scholarsprout.content.local-dir", "../scholar-sprout-content/dist/packs"));
        ContentProperties props = new Binder(source).bind("scholarsprout.content", ContentProperties.class).get();
        assertThat(props.localDir()).isEqualTo("../scholar-sprout-content/dist/packs");
    }
}
