package com.example.medicalrag.drug.answer;

import java.util.List;

public record DrugAnswerResponse(String itemSeq, String question, String answer,
                                 List<DrugAnswerSource> sources) {}
