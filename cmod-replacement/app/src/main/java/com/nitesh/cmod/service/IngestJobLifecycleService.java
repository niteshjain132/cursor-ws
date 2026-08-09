package com.nitesh.cmod.service;

import com.nitesh.cmod.domain.IngestJobEntity;
import com.nitesh.cmod.repository.IngestJobRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IngestJobLifecycleService {

  private final IngestJobRepository ingestJobRepository;

  public IngestJobLifecycleService(IngestJobRepository ingestJobRepository) {
    this.ingestJobRepository = ingestJobRepository;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public IngestJobEntity start(
      String jobId, String reportId, String sourceFileName, Long sourceBytes) {
    IngestJobEntity job = new IngestJobEntity();
    job.setId(jobId);
    job.setReportId(reportId);
    job.setSourceFileName(sourceFileName);
    job.setStatus(IngestJobEntity.Status.RUNNING);
    job.setSplitCount(0);
    job.setStartedAt(Instant.now());
    job.setSourceBytes(sourceBytes);
    return ingestJobRepository.saveAndFlush(job);
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void complete(String jobId, int splitCount, String message) {
    ingestJobRepository
        .findById(jobId)
        .ifPresent(
            job -> {
              job.setStatus(IngestJobEntity.Status.COMPLETED);
              job.setSplitCount(splitCount);
              job.setMessage(message);
              job.setFinishedAt(Instant.now());
              ingestJobRepository.saveAndFlush(job);
            });
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void fail(String jobId, String message) {
    ingestJobRepository
        .findById(jobId)
        .ifPresent(
            job -> {
              job.setStatus(IngestJobEntity.Status.FAILED);
              job.setMessage(message);
              job.setFinishedAt(Instant.now());
              ingestJobRepository.saveAndFlush(job);
            });
  }

  @Transactional(readOnly = true)
  public IngestJobEntity require(String jobId) {
    return ingestJobRepository
        .findById(jobId)
        .orElseThrow(() -> new IllegalStateException("Job not found: " + jobId));
  }
}
