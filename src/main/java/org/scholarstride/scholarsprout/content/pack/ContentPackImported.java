package org.scholarstride.scholarsprout.content.pack;

/** Published after a pack import commits, so caches built from content can refresh. */
public record ContentPackImported(String tag) {
}
