package com.example.transcription.dto;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import com.example.transcription.entity.Transcript;

/**
 * API view of a saved transcript, exposing a safe playback URL instead of internal storage paths.
 */
public record TranscriptResponse(Long id, String text, Instant createdAt, String audioUrl, List<String> audioUrls) {

    public static TranscriptResponse from(Transcript transcript) {
        String baseUrl = "/api/transcripts/" + transcript.getId() + "/audio";
        int recordingCount = transcript.getRecordings().size();
        List<String> audioUrls = IntStream.range(0, recordingCount)
                .mapToObj(index -> index == 0 ? baseUrl : baseUrl + "/" + index)
                .toList();
        return new TranscriptResponse(
                transcript.getId(),
                transcript.getText(),
                transcript.getCreatedAt(),
                audioUrls.isEmpty() ? null : audioUrls.getFirst(),
                audioUrls);
    }
}
