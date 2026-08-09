package com.nitesh.cmod.repository;

import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.domain.ReportConfigId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportConfigRepository extends JpaRepository<ReportConfigEntity, ReportConfigId> {

  List<ReportConfigEntity> findByIdReportIdIgnoreCase(String reportId);

  Optional<ReportConfigEntity> findByIdReportIdIgnoreCaseAndIdFormatIgnoreCase(
      String reportId, String format);
}
