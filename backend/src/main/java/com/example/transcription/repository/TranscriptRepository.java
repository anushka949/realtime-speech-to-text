package com.example.transcription.repository;

import com.example.transcription.entity.Transcript;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TranscriptRepository
        extends JpaRepository<Transcript, Long> {
}
