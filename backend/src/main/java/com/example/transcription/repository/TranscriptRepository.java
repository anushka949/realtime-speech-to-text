package com.example.transcription.repository;

import java.util.Optional;

import com.example.transcription.entity.Transcript;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TranscriptRepository
        extends JpaRepository<Transcript, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Transcript t where t.id = :id")
    Optional<Transcript> findForUpdate(@Param("id") Long id);
}
