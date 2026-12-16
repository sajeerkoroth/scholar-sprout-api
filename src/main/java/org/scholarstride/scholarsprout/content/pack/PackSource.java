package org.scholarstride.scholarsprout.content.pack;

import java.util.Optional;

/** Fetches a content pack's files by release tag. Empty when the tag has no pack. */
public interface PackSource {

    Optional<PackFiles> fetch(String tag);
}
