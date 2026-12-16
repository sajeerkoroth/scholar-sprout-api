package org.scholarstride.scholarsprout.content.pack;

/** The two files of a released content pack, exactly as downloaded. */
public record PackFiles(byte[] manifest, byte[] content) {
}
