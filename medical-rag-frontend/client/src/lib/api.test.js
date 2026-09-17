import { beforeEach, afterEach, describe, expect, it, vi } from "vitest";
import { api, readSession, saveSession } from "./api";

beforeEach(() => {
  const store = new Map();
  vi.stubGlobal("sessionStorage", { getItem: key => store.get(key) ?? null, setItem: (key, value) => store.set(key, value), removeItem: key => store.delete(key) });
  vi.stubGlobal("window", { dispatchEvent: vi.fn() });
  vi.stubGlobal("fetch", vi.fn());
});
afterEach(() => vi.unstubAllGlobals());
describe("Spring backend API contracts", () => {
  it("searches stored products without invoking the external product API", async () => {
    fetch.mockResolvedValue(new Response(JSON.stringify({ items: [], totalCount: 0 })));
    await api.storedDrugs("제품명", 2);
    const url = new URL(fetch.mock.calls[0][0], "http://localhost");
    expect(url.pathname).toBe("/api/backend/drugs/stored");
    expect(url.searchParams.get("itemName")).toBe("제품명");
    expect(url.searchParams.get("pageNo")).toBe("2");
    expect(fetch).toHaveBeenCalledTimes(1);
  });
  it("sends the combined question contract and preserves evidence status", async () => {
    const body = { mode: "PERSONALIZED_SAFETY", documentId: "document-uuid", itemSeq: "123456", question: "주의사항", documentTopK: 3, drugTopK: 7 };
    const result = { ...body, questionType: "PERSONALIZED", evidenceSufficiency: "INSUFFICIENT",
      profileSufficiency: "INSUFFICIENT", evidenceConflict: false, answerDecision: "ABSTAIN", answerGenerated: false, evidenceStatus: null,
      answer: null, abstentionReason: "환자 정보가 부족합니다.", missingEvidence: ["환자 정보"], sources: [] };
    fetch.mockResolvedValue(new Response(JSON.stringify(result)));
    expect(await api.askCombined(body)).toEqual(result);
    expect(fetch.mock.calls[0][0]).toBe("/api/backend/rag/questions");
    expect(JSON.parse(fetch.mock.calls[0][1].body)).toEqual(body);
  });
  it("encodes product search and selects the global drug search endpoint", async () => {
    fetch.mockResolvedValue(new Response(JSON.stringify([])));
    await api.drugs("감기약 & 정", 2);
    const url = new URL(fetch.mock.calls[0][0], "http://localhost");
    expect(url.searchParams.get("itemName")).toBe("감기약 & 정");
    expect(url.searchParams.get("pageNo")).toBe("2");
    await api.searchDrugs(null, "상호작용");
    expect(fetch.mock.calls[1][0]).toBe("/api/backend/drugs/search");
  });
  it("handles deletion 204 and uses exact import and batch bodies", async () => {
    fetch.mockResolvedValueOnce(new Response(null, { status: 204 }));
    expect(await api.deleteDocument("doc")).toBeNull();
    expect(fetch.mock.calls[0][1].method).toBe("DELETE");
    fetch.mockResolvedValue(new Response(JSON.stringify({})));
    await api.importDrugs({ itemSeq: "123", pageNo: 1, numOfRows: 1 });
    await api.embedDrugBatch(10);
    expect(JSON.parse(fetch.mock.calls[1][1].body)).toEqual({ itemSeq: "123", pageNo: 1, numOfRows: 1 });
    expect(fetch.mock.calls[2][0]).toBe("/api/backend/drugs/embeddings/batch");
    expect(JSON.parse(fetch.mock.calls[2][1].body)).toEqual({ batchSize: 10 });
  });
  it("uses Bearer authorization without legacy cookies", async () => {
    saveSession({ accessToken: "token" });
    fetch.mockResolvedValue(new Response(JSON.stringify([])));
    await api.documents();
    expect(fetch).toHaveBeenCalledWith("/api/backend/documents", expect.objectContaining({
      credentials: "omit", headers: { Authorization: "Bearer token" },
    }));
  });
  it("sends the PDF as multipart without overriding its boundary", async () => {
    fetch.mockResolvedValue(new Response(JSON.stringify({ id: "doc" }), { status: 201 }));
    const file = new File(["%PDF-test"], "record.pdf", { type: "application/pdf" });
    await api.upload(file);
    const [path, options] = fetch.mock.calls[0];
    expect(path).toBe("/api/backend/documents");
    expect(options.body.get("file").name).toBe("record.pdf");
    expect(options.headers).not.toHaveProperty("Content-Type");
  });
  it("clears the session and emits an expiry event for 401", async () => {
    saveSession({ accessToken: "expired" });
    fetch.mockResolvedValue(new Response(JSON.stringify({ code: "INVALID_TOKEN", message: "토큰 만료" }), { status: 401 }));
    await expect(api.me()).rejects.toMatchObject({ status: 401, code: "INVALID_TOKEN" });
    expect(readSession()).toBeNull();
    expect(window.dispatchEvent.mock.calls[0][0].type).toBe("medicray:unauthorized");
  });
  it("accepts logout 204", async () => {
    fetch.mockResolvedValue(new Response(null, { status: 204 }));
    expect(await api.logout()).toBeNull();
  });
});
