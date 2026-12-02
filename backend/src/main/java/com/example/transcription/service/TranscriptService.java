package com.example.transcription.service;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.springframework.core.io.Resource;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.example.transcription.entity.Transcript;
import com.example.transcription.entity.Transcript.Recording;
import com.example.transcription.repository.TranscriptRepository;
import com.example.transcription.service.AudioStorageService.StoredAudio;

@Service
public class TranscriptService {

    private final TranscriptRepository transcriptRepository;
    private final AudioStorageService audioStorageService;
    private final TransactionTemplate transactions;

    public TranscriptService(
            TranscriptRepository transcriptRepository,
            AudioStorageService audioStorageService,
            TransactionTemplate transactions) {
        this.transcriptRepository = transcriptRepository;
        this.audioStorageService = audioStorageService;
        this.transactions = transactions;
    }

    public Transcript createTranscript(String text) {
        return createTranscript(text, List.of());
    }

    public Transcript createTranscript(String text, List<MultipartFile> audio) {
        return saveWithAudio(() -> new Transcript(text), audio);
    }

    private Transcript saveWithAudio(Supplier<Transcript> loadTranscript, List<MultipartFile> audio) {
        List<StoredAudio> uploaded = new ArrayList<>();
        try {
            for (MultipartFile file : audio) {
                uploaded.add(audioStorageService.store(file));
            }
            return transactions.execute(status -> {
                Transcript transcript = loadTranscript.get();
                for (StoredAudio recording : uploaded) {
                    transcript.attachAudio(recording.filename(), recording.mimeType(), recording.sizeBytes());
                }
                return transcriptRepository.save(transcript);
            });
        } catch (RuntimeException ex) {
            uploaded.forEach(recording -> audioStorageService.deleteIfExists(recording.filename()));
            throw ex;
        }
    }

    public List<Transcript> getAllTranscripts() {
        return transcriptRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    public AudioPayload getAudio(Long id, int index) {
        Transcript transcript = transcriptRepository.findById(id)
                .orElseThrow(this::transcriptNotFound);
        List<Recording> recordings = transcript.getRecordings();
        if (index < 0 || index >= recordings.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Audio recording not found");
        }

        Recording recording = recordings.get(index);
        Resource resource = audioStorageService.loadAsResource(recording.filename());
        MediaType mediaType = recording.mimeType() != null
                ? MediaType.parseMediaType(recording.mimeType())
                : MediaType.parseMediaType("audio/webm");
        return new AudioPayload(resource, mediaType);
    }

    public Transcript updateTranscript(Long id, String text, List<MultipartFile> audio) {
        return saveWithAudio(() -> {
            Transcript transcript = lockTranscript(id);
            transcript.setText(text);
            return transcript;
        }, audio);
    }

    public void deleteTranscript(Long id) {
        List<Recording> recordings = transactions.execute(status -> {
            Transcript transcript = lockTranscript(id);
            transcriptRepository.delete(transcript);
            return transcript.getRecordings();
        });
        recordings.forEach(recording -> audioStorageService.deleteIfExists(recording.filename()));
    }

    private Transcript lockTranscript(Long id) {
        return transcriptRepository.findForUpdate(id).orElseThrow(this::transcriptNotFound);
    }

    private ResponseStatusException transcriptNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Transcript not found");
    }

    public record AudioPayload(Resource resource, MediaType mediaType) {
    }
}