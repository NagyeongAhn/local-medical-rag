package com.example.medicalrag.drug;

import java.util.List;

public record DrugSearchResponse(int pageNo, int numOfRows, long totalCount, List<DrugInfo> items) {
}
