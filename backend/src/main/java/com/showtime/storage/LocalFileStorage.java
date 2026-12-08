package com.showtime.storage;

import com.showtime.common.ApiException;
import com.showtime.config.AppProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class LocalFileStorage implements FileStorage {

    private static final long MAX_BYTES = 2L * 1024 * 1024;
    /** Only names we generated ourselves are ever read or deleted, which rules out path traversal. */
    private static final Pattern SAFE_NAME = Pattern.compile("[a-f0-9-]{36}\\.(png|jpg|webp)");

    private final Path root;

    public LocalFileStorage(AppProperties props) throws IOException {
        this.root = Path.of(props.storage().dir()).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    @Override
    public String saveImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Choose an image to upload");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("The image must be 2 MB or smaller");
        }
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(12);
            String ext = detectExtension(head);       // trust the bytes, not the file name or content type
            if (ext == null) {
                throw ApiException.badRequest("Upload a PNG, JPEG or WebP image");
            }
            String name = UUID.randomUUID() + "." + ext;
            try (InputStream again = file.getInputStream()) {
                Files.copy(again, root.resolve(name));
            }
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Resource load(String filename) {
        if (!SAFE_NAME.matcher(filename).matches()) {
            throw ApiException.notFound("Image not found");
        }
        Path path = root.resolve(filename).normalize();
        if (!path.startsWith(root) || !Files.isReadable(path)) {
            throw ApiException.notFound("Image not found");
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String filename) {
        if (filename == null || !SAFE_NAME.matcher(filename).matches()) {
            return;
        }
        try {
            Files.deleteIfExists(root.resolve(filename).normalize());
        } catch (IOException ignored) {
            // an orphaned file is harmless
        }
    }

    private static String detectExtension(byte[] b) {
        if (b.length >= 4 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }
}
