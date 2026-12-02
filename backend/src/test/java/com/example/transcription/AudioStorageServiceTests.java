package com.example.transcription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.example.transcription.dto.TranscriptResponse;
import com.example.transcription.entity.Transcript;
import com.example.transcription.service.AudioStorageService;
import com.example.transcription.service.AudioStorageService.StoredAudio;

class AudioStorageServiceTests {

    @TempDir
    Path tempDir;

    @Test
    void storesLoadsAndDeletesAudioFile() throws Exception {
        AudioStorageService storage = new AudioStorageService(tempDir.toString());
        byte[] bytes = new byte[] { 1, 2, 3, 4 };
        MockMultipartFile file = new MockMultipartFile(
                "audio",
                "recording.webm",
                "audio/webm;codecs=opus",
                bytes);

        StoredAudio stored = storage.store(file);

        assertThat(stored.filename()).endsWith(".webm");
        assertThat(stored.mimeType()).isEqualTo("audio/webm");
        assertThat(stored.sizeBytes()).isEqualTo(bytes.length);
        assertThat(Files.exists(tempDir.resolve(stored.filename()))).isTrue();

        Resource resource = storage.loadAsResource(stored.filename());
        assertThat(resource.exists()).isTrue();
        assertThat(resource.getContentAsByteArray()).isEqualTo(bytes);

        storage.deleteIfExists(stored.filename());
        assertThat(Files.exists(tempDir.resolve(stored.filename()))).isFalse();
    }

    @Test
    void rejectsNonAudioFiles() {
        AudioStorageService storage = new AudioStorageService(tempDir.toString());
        MockMultipartFile badFile = new MockMultipartFile(
                "audio",
                "notes.txt",
                "text/plain",
                "hello".getBytes());

        assertThatThrownBy(() -> storage.store(badFile))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void transcriptResponseIncludesAudioUrlOnlyWhenPresent() {
        Transcript withAudio = new Transcript("Hello");
        withAudio.attachAudio("clip.webm", "audio/webm", 42L);
        Transcript withoutAudio = new Transcript("Text only");

        TranscriptResponse audioDto = TranscriptResponse.from(withAudio);
        TranscriptResponse textDto = TranscriptResponse.from(withoutAudio);

        assertThat(audioDto.audioUrl()).isEqualTo("/api/transcripts/null/audio");
        assertThat(textDto.audioUrl()).isNull();
    }
}
