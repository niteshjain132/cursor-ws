package com.nitesh.cmod.repository;

import com.nitesh.cmod.domain.SplitFileEntity;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SplitFileRepository extends JpaRepository<SplitFileEntity, String> {

  @Query(
      """
      SELECT s FROM SplitFileEntity s
      WHERE (:reportId IS NULL OR :reportId = '' OR LOWER(s.reportId) = LOWER(:reportId))
        AND (:firmId IS NULL OR :firmId = '' OR s.firmId = :firmId)
        AND (:exchange IS NULL OR :exchange = '' OR LOWER(s.exchange) = LOWER(:exchange))
        AND (:sourceFormat IS NULL OR :sourceFormat = '' OR UPPER(s.sourceFormat) = UPPER(:sourceFormat))
        AND (:businessDate IS NULL OR s.businessDate = :businessDate)
      ORDER BY s.createdAt DESC
      """)
  List<SplitFileEntity> search(
      @Param("reportId") String reportId,
      @Param("firmId") String firmId,
      @Param("exchange") String exchange,
      @Param("sourceFormat") String sourceFormat,
      @Param("businessDate") LocalDate businessDate);
}
