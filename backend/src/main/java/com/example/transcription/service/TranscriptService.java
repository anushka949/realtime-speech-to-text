package com.example.transcription.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.transcription.entity.Transcript;
import com.example.transcription.repository.TranscriptRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TranscriptService {

    private final TranscriptRepository transcriptRepository;

    public TranscriptService(TranscriptRepository transcriptRepository) {
        this.transcriptRepository = transcriptRepository;
    }

    public Transcript createTranscript(String text) {
        Transcript transcript = new Transcript(text);
        return transcriptRepository.save(transcript);
    }

    public List<Transcript> getAllTranscripts() {
        return transcriptRepository.findAll();
    }
    @Transactional
  public Transcript updateTranscript(Long id, String text) {

    Transcript transcript = transcriptRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Transcript not found"));

    transcript.setText(text);

    return transcriptRepository.save(transcript);
}
@Transactional
public void deleteTranscript(Long id) {

    Transcript transcript = transcriptRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Transcript not found"));

    transcriptRepository.delete(transcript);
}
}