package com.example.medicalrag.drug.embedding;

public enum DrugSection {
    EFFICACY("효능", "efficacy"),
    USE_METHOD("사용법", "use_method"),
    WARNING("경고", "warning"),
    PRECAUTIONS("주의사항", "precautions"),
    INTERACTIONS("상호작용", "interactions"),
    SIDE_EFFECTS("부작용", "side_effects"),
    STORAGE("보관법", "storage_method");
    public final String label;
    public final String column;
    DrugSection(String label, String column) { this.label = label; this.column = column; }
}
