import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { AbstentionNotice, AnswerWithCitations, assessmentRows, evidenceLines, isAnswerAbstained, parseAnswerLine, readableFilename, tokenizeCitations } from "./Evidence";

describe("answer citations", () => {
  it("turns only valid source tags into links and preserves answer text", () => {
    expect(tokenizeCitations("환자 기록 [M1][M2]과 약 정보 [D1]입니다.")).toEqual([
      { type: "text", value: "환자 기록 " },
      { type: "citationGroup", sourceIds: ["M1", "M2"] },
      { type: "text", value: "과 약 정보 " },
      { type: "citationGroup", sourceIds: ["D1"] },
      { type: "text", value: "입니다." },
    ]);
  });

  it("does not convert ordinary brackets into citations", () => {
    expect(tokenizeCitations("[주의] 내용 [근거 없음]")).toEqual([
      { type: "text", value: "[주의] 내용 [근거 없음]" },
    ]);
  });

  it("uses the cited phrase itself as the link label", () => {
    expect(tokenizeCitations("환자는 [[고혈압 병력|M1]]이 있습니다.")).toEqual([
      { type: "text", value: "환자는 " },
      { type: "citation", sourceId: "M1", label: "고혈압 병력" },
      { type: "text", value: "이 있습니다." },
    ]);
  });

  it("hides a redundant citation label appended after a complete answer sentence", () => {
    const html = renderToStaticMarkup(createElement(AnswerWithCitations, {
      answer: "1일 3회 복용합니다. [[복용법|D1]]", hideCitations: true,
    }));
    expect(html).toContain("1일 3회 복용합니다.");
    expect(html).not.toContain("복용법");
  });

  it("recognizes plain and lightly formatted answer section headings", () => {
    expect(parseAnswerLine("확인 결과")).toEqual({ type: "heading", value: "확인 결과" });
    expect(parseAnswerLine("**환자 기록**")).toEqual({ type: "heading", value: "환자 기록" });
    expect(parseAnswerLine("의약품 정보:")).toEqual({ type: "heading", value: "의약품 정보" });
    expect(parseAnswerLine("- 고혈압 병력이 있습니다. [M1]")).toEqual({
      type: "line", value: "- 고혈압 병력이 있습니다. [M1]",
    });
  });

  it("formats source metadata without changing its original lines", () => {
    expect(readableFilename("virtual_medical_record.pdf")).toBe("virtual medical record.pdf");
    expect(evidenceLines(" 첫 줄 \n\n 둘째 줄  ")).toEqual(["첫 줄", "둘째 줄"]);
  });

  it("recognizes a response stopped by the evidence gate", () => {
    expect(isAnswerAbstained({ answerDecision: "ABSTAIN", evidenceSufficiency: "INSUFFICIENT", answerGenerated: false })).toBe(true);
    expect(isAnswerAbstained({ answerDecision: "ANSWER", evidenceSufficiency: "FULL", answerGenerated: true })).toBe(false);
  });

  it("turns internal evidence states into user-friendly comparison labels", () => {
    expect(assessmentRows({ questionType:"PERSONALIZED", evidenceSufficiency:"PARTIAL",
      profileSufficiency:"INSUFFICIENT", answerDecision:"ABSTAIN" })).toEqual([
      ["질문 유형", ["개인 맞춤 질문", "present"]],
      ["의약품 근거", ["일부 정보 있음", "partial"]],
      ["개인 건강정보", ["추가 확인 필요", "missing"]],
      ["답변 결정", ["답변 보류", "missing"]],
    ]);
  });

  it("hides the unnecessary personal-health row for a general drug question", () => {
    expect(assessmentRows({ questionType:"GENERAL", evidenceSufficiency:"FULL",
      profileSufficiency:"NOT_REQUIRED", answerDecision:"ANSWER" })).toEqual([
      ["질문 유형", ["일반 의약품 질문", "neutral"]],
      ["의약품 근거", ["정보 있음", "present"]],
      ["답변 결정", ["답변 제공", "present"]],
    ]);
  });
});

 it("distinguishes a failed assessment from missing drug evidence", () => {
    expect(assessmentRows({ evidenceSufficiency: "UNDETERMINED" })).toEqual([
      ["의약품 근거", ["판정 실패", "missing"]],
    ]);
    expect(assessmentRows({ evidenceSufficiency: "INSUFFICIENT" })).toEqual([
      ["의약품 근거", ["근거 부족", "missing"]],
    ]);
 });

it("does not describe a validation failure as missing evidence", () => {
  const html = renderToStaticMarkup(createElement(AbstentionNotice, { answer: {
    evidenceSufficiency: "UNDETERMINED", answerDecision: "ABSTAIN",
    abstentionReason: "JSON 검증에 실패했습니다.",
  } }));
  expect(html).toContain("근거 판정 실패로 답변을 보류했습니다");
  expect(html).not.toContain("근거 부족으로");
  expect(html).toContain("JSON 검증에 실패했습니다.");
});
