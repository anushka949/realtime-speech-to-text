package com.example.transcription.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Stores and retrieves recorded transcript audio files on the local filesystem.
 */
@Service
public class AudioStorageService {

    private static final Map<String, String> EXTENSIONS_BY_MIME = Map.of(
            "audio/webm", ".webm",
            "audio/ogg", ".ogg",
            "audio/wav", ".wav",
            "audio/x-wav", ".wav",
            "audio/mp4", ".mp4",
            "audio/mpeg", ".mp3");

    private final Path storageDir;

    public AudioStorageService(@Value("${app.audio.storage-dir:uploads/audio}") String storageDir) {
        this.storageDir = Path.of(storageDir).toAbsolutePath().normalize();
    }

    /**
     * Validates and saves an uploaded audio file with a generated UUID filename.
     */
    public StoredAudio store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audio file must not be empty");
        }

        String mimeType = normalizeMimeType(file.getContentType());
        if (!mimeType.startsWith("audio/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported audio content type");
        }

        String extension = EXTENSIONS_BY_MIME.getOrDefault(mimeType, ".webm");
        String filename = UUID.randomUUID() + extension;
        Path destination = resolveSafePath(filename);

        try {
            Files.createDirectories(storageDir);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            return new StoredAudio(filename, mimeType, file.getSize());
        } catch (IOException ex) {
            deleteIfExists(filename);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store audio file", ex);
        }
    }

    /**
     * Loads a previously stored audio file as a streamable Resource.
     */
    public Resource loadAsResource(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Audio recording not found");
        }

        Path filePath = resolveSafePath(filename);
        if (!Files.exists(filePath) || !Files.isReadable(filePath)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Audio recording not found");
        }
        return new FileSystemResource(filePath);
    }

    /**
     * Removes an audio file from storage if present; ignores missing files.
     */
    public void deleteIfExists(String filename) {
        if (filename == null || filename.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolveSafePath(filename));
        } catch (IOException ignored) {
            // Avoid failing transcript deletion if cleanup encounters an I/O issue.
        }
    }

    private Path resolveSafePath(String filename) {
        Path resolved = storageDir.resolve(filename).normalize();
        if (!resolved.startsWith(storageDir)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid audio filename");
        }
        return resolved;
    }

    private String normalizeMimeType(String rawContentType) {
        if (rawContentType == null || rawContentType.isBlank()) {
            return "audio/webm";
        }
        int semicolon = rawContentType.indexOf(';');
        String base = semicolon >= 0 ? rawContentType.substring(0, semicolon) : rawContentType;
        return base.trim().toLowerCase(Locale.ROOT);
    }

    public record StoredAudio(String filename, String mimeType, long sizeBytes) {
    }
}
