package org.scholarstride.scholarsprout.content.pack;

/** The two files of a released pack (content or media), exactly as downloaded: manifest.json and its data file. */
public record PackFiles(byte[] manifest, byte[] content) {
}
