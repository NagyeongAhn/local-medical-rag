package com.example.medicalrag.drug;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.OffsetDateTime;

@Getter
@Entity
@Table(name = "drug")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Drug {
    @Id
    @Column(name = "item_seq", length = 20, nullable = false)
    private String itemSeq;

    @Column(name = "item_name", columnDefinition = "TEXT", nullable = false)
    private String itemName;

    @Column(name = "entp_name", columnDefinition = "TEXT")
    private String entpName;

    @Column(name = "efficacy", columnDefinition = "TEXT")
    private String efficacy;

    @Column(name = "use_method", columnDefinition = "TEXT")
    private String useMethod;

    @Column(name = "warning", columnDefinition = "TEXT")
    private String warning;

    @Column(name = "precautions", columnDefinition = "TEXT")
    private String precautions;

    @Column(name = "interactions", columnDefinition = "TEXT")
    private String interactions;

    @Column(name = "side_effects", columnDefinition = "TEXT")
    private String sideEffects;

    @Column(name = "storage_method", columnDefinition = "TEXT")
    private String storageMethod;

    @Column(name = "source_open_date", columnDefinition = "TEXT")
    private String sourceOpenDate;

    @Column(name = "source_update_date", columnDefinition = "TEXT")
    private String sourceUpdateDate;

    @Column(name = "image_url", columnDefinition = "TEXT")
    private String imageUrl;

    @Column(name = "source_url", columnDefinition = "TEXT", nullable = false)
    private String sourceUrl;

    @Column(name = "source_payload", columnDefinition = "TEXT", nullable = false)
    private String sourcePayload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "fetched_at", nullable = false)
    private OffsetDateTime fetchedAt;

    public Drug(DrugInfo info, String sourcePayload, OffsetDateTime fetchedAt) {
        this.itemSeq = info.itemSeq();
        this.itemName = info.itemName();
        this.entpName = info.entpName();
        this.efficacy = info.efcyQesitm();
        this.useMethod = info.useMethodQesitm();
        this.warning = info.atpnWarnQesitm();
        this.precautions = info.atpnQesitm();
        this.interactions = info.intrcQesitm();
        this.sideEffects = info.seQesitm();
        this.storageMethod = info.depositMethodQesitm();
        this.sourceOpenDate = info.openDe();
        this.sourceUpdateDate = info.updateDe();
        this.imageUrl = info.itemImage();
        this.sourceUrl = "https://www.data.go.kr/data/15075057/openapi.do";
        this.sourcePayload = sourcePayload;
        this.createdAt = fetchedAt;
        this.fetchedAt = fetchedAt;
    }
}
