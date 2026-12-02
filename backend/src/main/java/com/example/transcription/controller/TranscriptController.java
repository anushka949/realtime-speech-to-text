package com.example.transcription.controller;

import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.example.transcription.dto.CreateTranscriptRequest;
import com.example.transcription.dto.TranscriptResponse;
import com.example.transcription.dto.UpdateTranscriptRequest;
import com.example.transcription.entity.Transcript;
import com.example.transcription.service.TranscriptService;
import com.example.transcription.service.TranscriptService.AudioPayload;

@RestController
@RequestMapping("/api/transcripts")
public class TranscriptController {

    private final TranscriptService transcriptService;

    public TranscriptController(TranscriptService transcriptService) {
        this.transcriptService = transcriptService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TranscriptResponse> createTranscriptJson(
            @RequestBody CreateTranscriptRequest request) {
        return saveTranscript(request.text(), List.of());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TranscriptResponse> createTranscriptMultipart(
            @RequestPart("text") String text,
            @RequestPart(value = "audio", required = false) List<MultipartFile> audio) {
        return saveTranscript(text, audio == null ? List.of() : audio);
    }

    @GetMapping
    public List<TranscriptResponse> getAllTranscripts() {
        return transcriptService.getAllTranscripts().stream()
                .map(TranscriptResponse::from)
                .toList();
    }

    @GetMapping("/{id}/audio")
    public ResponseEntity<Resource> getTranscriptAudio(@PathVariable("id") Long id) {
        return getRecording(id, 0);
    }

    @GetMapping("/{id}/audio/{index}")
    public ResponseEntity<Resource> getRecording(@PathVariable("id") Long id, @PathVariable("index") int index) {
        AudioPayload payload = transcriptService.getAudio(id, index);
        return ResponseEntity.ok()
                .contentType(payload.mediaType())
                .body(payload.resource());
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public TranscriptResponse updateTranscript(
            @PathVariable("id") Long id,
            @RequestBody UpdateTranscriptRequest request) {
        validateText(request.text());
        return TranscriptResponse.from(transcriptService.updateTranscript(id, request.text(), List.of()));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TranscriptResponse updateTranscriptMultipart(
            @PathVariable("id") Long id,
            @RequestPart("text") String text,
            @RequestPart(value = "audio", required = false) List<MultipartFile> audio) {
        validateText(text);
        return TranscriptResponse.from(transcriptService.updateTranscript(id, text, audio == null ? List.of() : audio));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTranscript(@PathVariable("id") Long id) {
        transcriptService.deleteTranscript(id);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<TranscriptResponse> saveTranscript(String text, List<MultipartFile> audio) {
        validateText(text);
        Transcript savedTranscript = transcriptService.createTranscript(text, audio);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(TranscriptResponse.from(savedTranscript));
    }

    private void validateText(String text) {
        if (text == null || text.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Transcript text must not be blank");
        }
    }
}
