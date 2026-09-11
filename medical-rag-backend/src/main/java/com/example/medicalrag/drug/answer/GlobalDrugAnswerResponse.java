package com.example.medicalrag.drug.answer;

import java.util.List;

public record GlobalDrugAnswerResponse(String question, String answer,
                                       List<DrugAnswerSource> sources) {}
