package com.pitahmzalendo.kejafy.upload.exception;

/** A request the caller can fix: wrong type, too big, not allowed for their role. */
public class UploadException extends RuntimeException {
    public UploadException(String message) {
        super(message);
    }
}
