package com.showtime.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/** Port for storing uploads. Swap the local-disk adapter for S3 or similar without touching callers. */
public interface FileStorage {

    /** Validates and stores an image, returns the stored file name. */
    String saveImage(MultipartFile file);

    Resource load(String filename);

    void delete(String filename);
}
