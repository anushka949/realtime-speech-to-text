package com.example.transcription.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "transcripts")
public class Transcript {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "audio_filename", length = 255)
    private String audioFilename;

    @Column(name = "audio_mime_type", length = 100)
    private String audioMimeType;

    @Column(name = "audio_size_bytes")
    private Long audioSizeBytes;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "transcript_additional_recordings", joinColumns = @JoinColumn(name = "transcript_id"))
    @OrderColumn(name = "recording_order")
    private List<Recording> additionalRecordings = new ArrayList<>();

    protected Transcript() {
    }

    public Transcript(String text) {
        this.text = text;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getText() {
        return text;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getAudioFilename() {
        return audioFilename;
    }

    public String getAudioMimeType() {
        return audioMimeType;
    }

    public Long getAudioSizeBytes() {
        return audioSizeBytes;
    }

    public void setText(String text) {
        this.text = text;
    }

    public void attachAudio(String audioFilename, String audioMimeType, Long audioSizeBytes) {
        if (this.audioFilename == null) {
            this.audioFilename = audioFilename;
            this.audioMimeType = audioMimeType;
            this.audioSizeBytes = audioSizeBytes;
        } else {
            additionalRecordings.add(new Recording(audioFilename, audioMimeType, audioSizeBytes));
        }
    }

    public List<Recording> getRecordings() {
        if (audioFilename == null) return List.of();

        List<Recording> recordings = new ArrayList<>();
        recordings.add(new Recording(audioFilename, audioMimeType, audioSizeBytes));
        recordings.addAll(additionalRecordings);
        return recordings;
    }

    @Embeddable
    public record Recording(
            @Column(name = "audio_filename", length = 255) String filename,
            @Column(name = "audio_mime_type", length = 100) String mimeType,
            @Column(name = "audio_size_bytes") Long sizeBytes) {
    }
}