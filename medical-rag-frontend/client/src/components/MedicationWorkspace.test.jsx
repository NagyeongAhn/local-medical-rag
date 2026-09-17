import { describe, expect, it } from "vitest";
import { buildCombinedQuestion, isGreetingQuestion, isWorkspaceReady } from "./MedicationWorkspace";

describe("medication workspace question routing", () => {
  it("handles a simple greeting without sending the previous medical question to RAG", () => {
    expect(isGreetingQuestion("안녕")).toBe(true);
    expect(isGreetingQuestion("안녕하세요! ")).toBe(true);
    expect(isGreetingQuestion("이 약을 먹어도 되나요?")).toBe(false);
  });
});

describe("medication workspace modes", () => {
  const drug = { itemSeq: "123", itemName: "테스트약" };
  const selected = { id: "document-id" };

  it("allows a general drug question without a medical document", () => {
    expect(isWorkspaceReady("GENERAL_DRUG", null, drug)).toBe(true);
    expect(buildCombinedQuestion({ mode:"GENERAL_DRUG", selected:null, drug, question:"사용법", previousQuestion:undefined })).toEqual({
      mode:"GENERAL_DRUG", itemSeq:"123", question:"사용법", documentTopK:3, drugTopK:10, previousQuestion:undefined,
    });
  });

  it("requires and sends a document only for personalized comparison", () => {
    expect(isWorkspaceReady("PERSONALIZED_SAFETY", null, drug)).toBe(false);
    expect(isWorkspaceReady("PERSONALIZED_SAFETY", selected, drug)).toBe(true);
    expect(buildCombinedQuestion({ mode:"PERSONALIZED_SAFETY", selected, drug, question:"먹어도 돼?", previousQuestion:"주의사항" })).toMatchObject({
      mode:"PERSONALIZED_SAFETY", documentId:"document-id", itemSeq:"123", previousQuestion:"주의사항",
    });
  });
});
