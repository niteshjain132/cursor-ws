package com.nitesh.cmod.repository;

import com.nitesh.cmod.domain.IngestJobEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngestJobRepository extends JpaRepository<IngestJobEntity, String> {}
