package org.scholarstride.scholarsprout.content.pack;

import java.util.Optional;

/**
 * Fetches a media pack (manifest.json + media.json) by release tag. A separate type from {@link PackSource}
 * so the two sources cannot be swapped by injection.
 */
public interface MediaPackSource {

    Optional<PackFiles> fetch(String tag);
}
