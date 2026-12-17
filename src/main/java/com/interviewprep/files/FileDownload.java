package com.interviewprep.files;

import java.io.InputStream;

/** An open stream to a stored file plus what the response needs to describe it. The caller closes the stream. */
public record FileDownload(String originalName, String contentType, long size, InputStream content) {
}
