package com.example.transcription.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.transcription.dto.CreateTranscriptRequest;
import com.example.transcription.entity.Transcript;
import com.example.transcription.service.TranscriptService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

import com.example.transcription.dto.UpdateTranscriptRequest;
import org.springframework.web.bind.annotation.DeleteMapping;

@RestController
@RequestMapping("/api/transcripts")
public class TranscriptController {

    private final TranscriptService transcriptService;

    public TranscriptController(TranscriptService transcriptService) {
        this.transcriptService = transcriptService;
    }

    @PostMapping
    public ResponseEntity<Transcript> createTranscript(
            @RequestBody CreateTranscriptRequest request) {

        if (request.text() == null || request.text().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Transcript text must not be blank");
        }

        Transcript savedTranscript =
                transcriptService.createTranscript(request.text());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(savedTranscript);
    }

    @GetMapping
    public List<Transcript> getAllTranscripts() {
        return transcriptService.getAllTranscripts();
    }
    @PutMapping("/{id}")
public Transcript updateTranscript(
        @PathVariable("id") Long id,
        @RequestBody UpdateTranscriptRequest request) {

    if (request.text() == null || request.text().isBlank()) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Transcript text must not be blank");
    }

    return transcriptService.updateTranscript(id, request.text());
}
@DeleteMapping("/{id}")
public ResponseEntity<Void> deleteTranscript(
        @PathVariable("id") Long id) {

    transcriptService.deleteTranscript(id);

    return ResponseEntity.noContent().build();
}
}
