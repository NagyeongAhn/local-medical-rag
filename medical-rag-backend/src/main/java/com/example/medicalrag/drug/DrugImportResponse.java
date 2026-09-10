package com.example.medicalrag.drug;

public record DrugImportResponse(int pageNo, int numOfRows, long totalCount,
                                 int fetchedCount, int savedCount, boolean hasNext) {
}
