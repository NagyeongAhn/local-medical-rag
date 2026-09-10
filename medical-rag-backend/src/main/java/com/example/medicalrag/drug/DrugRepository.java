package com.example.medicalrag.drug;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DrugRepository extends JpaRepository<Drug, String> {
    // 품목기준코드가 같으면 갱신합니다. 동시에 같은 품목을 저장해도 중복되지 않습니다.
    @Modifying
    @Query(value = """
            INSERT INTO drug (
                item_seq, item_name, entp_name, efficacy, use_method, warning, precautions, interactions, side_effects, storage_method, source_open_date, source_update_date, image_url, source_url, source_payload, created_at, fetched_at
            ) VALUES (
                :#{#drug.itemSeq}, :#{#drug.itemName}, :#{#drug.entpName}, :#{#drug.efficacy}, :#{#drug.useMethod}, :#{#drug.warning}, :#{#drug.precautions}, :#{#drug.interactions}, :#{#drug.sideEffects}, :#{#drug.storageMethod}, :#{#drug.sourceOpenDate}, :#{#drug.sourceUpdateDate}, :#{#drug.imageUrl}, :#{#drug.sourceUrl}, :#{#drug.sourcePayload}, :#{#drug.createdAt}, :#{#drug.fetchedAt}
            )
            ON CONFLICT (item_seq) DO UPDATE SET
                item_name = EXCLUDED.item_name,
                entp_name = EXCLUDED.entp_name,
                efficacy = EXCLUDED.efficacy,
                use_method = EXCLUDED.use_method,
                warning = EXCLUDED.warning,
                precautions = EXCLUDED.precautions,
                interactions = EXCLUDED.interactions,
                side_effects = EXCLUDED.side_effects,
                storage_method = EXCLUDED.storage_method,
                source_open_date = EXCLUDED.source_open_date,
                source_update_date = EXCLUDED.source_update_date,
                image_url = EXCLUDED.image_url,
                source_url = EXCLUDED.source_url,
                source_payload = EXCLUDED.source_payload,
                fetched_at = EXCLUDED.fetched_at
            """, nativeQuery = true)
    int upsert(@Param("drug") Drug drug);
}
