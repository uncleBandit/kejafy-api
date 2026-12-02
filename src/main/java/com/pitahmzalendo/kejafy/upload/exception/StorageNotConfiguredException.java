package com.pitahmzalendo.kejafy.upload.exception;

/** The server has no STORAGE_* settings yet, so uploads are switched off. */
public class StorageNotConfiguredException extends RuntimeException {
    public StorageNotConfiguredException() {
        super("File uploads aren't set up on this server yet.");
    }
}
