import { useEffect, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { ArrowRight } from "lucide-react";
import { api } from "@/lib/api";
import {
  AbstentionNotice,
  AnswerWithCitations,
  EvidenceAssessment,
  evidenceLabels,
  EvidenceSources,
  isAnswerAbstained,
} from "./Evidence";

export const QUESTION_MODES = {
  GENERAL_DRUG: {
    label: "의약품 정보",
    description: "식약처 의약품 근거만 검색합니다.",
  },
  PERSONALIZED_SAFETY: {
    label: "내 건강정보와 비교",
    description: "의료문서와 의약품 근거를 비교합니다.",
  },
};

export function isGreetingQuestion(value = "") {
  return /^(안녕(?:하세요|하십니까)?|반가워(?:요)?|하이|hello)[!.?\s]*$/i.test(value.trim());
}

export function isWorkspaceReady(mode, selected, drug) {
  return !!drug && (mode === "GENERAL_DRUG" || !!selected);
}

export function buildCombinedQuestion({ mode, selected, drug, question, previousQuestion }) {
  return {
    mode,
    ...(mode === "PERSONALIZED_SAFETY" ? { documentId: selected?.id } : {}),
    itemSeq: drug.itemSeq,
    question,
    documentTopK: 3,
    drugTopK: mode === "GENERAL_DRUG" ? 10 : 7,
    previousQuestion,
  };
}

function conversationalResponse(question, mode) {
  const personalized = mode === "PERSONALIZED_SAFETY";
  return {
    question,
    questionType: personalized ? "PERSONALIZED" : "GENERAL",
    evidenceSufficiency: null,
    profileSufficiency: personalized ? null : "NOT_REQUIRED",
    evidenceConflict: false,
    answerDecision: "CONVERSATIONAL",
    answerGenerated: true,
    evidenceStatus: null,
    answer: personalized
      ? "안녕하세요. 선택한 의료문서와 의약품을 비교해 궁금한 점을 확인해 드릴게요."
      : "안녕하세요. 선택한 의약품의 사용법, 효능, 주의사항이나 보관법을 물어보세요.",
    abstentionReason: null,
    missingEvidence: [],
    sources: [],
  };
}

export default function MedicationWorkspace({ documents, selected, onSelect, userId }) {
  const [mode, setMode] = useState("GENERAL_DRUG");
  const [name, setName] = useState("");
  const [search, setSearch] = useState("");
  const [drug, setDrug] = useState(null);
  const [question, setQuestion] = useState("");
  const [answer, setAnswer] = useState(null);
  const [turns, setTurns] = useState([]);
  const [activeTurnIndex, setActiveTurnIndex] = useState(null);
  const storageKey = `medicray-chat-sessions:${userId}`;
  const [sessions, setSessions] = useState(() => {
    try { return JSON.parse(localStorage.getItem(storageKey) || "[]"); }
    catch { return []; }
  });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const timer = setTimeout(() => setSearch(name.trim()), 300);
    return () => clearTimeout(timer);
  }, [name]);

  const results = useQuery({
    queryKey: ["stored-drug-products", search],
    queryFn: () => api.storedDrugs(search, 1),
    enabled: !!search,
  });

  const ready = isWorkspaceReady(mode, selected, drug);
  const latestStatus = evidenceLabels[answer?.evidenceStatus];
  const latestAbstained = isAnswerAbstained(answer);
  const latestConversational = answer?.answerDecision === "CONVERSATIONAL";
  const personalized = mode === "PERSONALIZED_SAFETY";

  function resetConversation() {
    setAnswer(null);
    setTurns([]);
    setActiveTurnIndex(null);
    setQuestion("");
    setError("");
  }

  function changeMode(nextMode) {
    if (nextMode === mode) return;
    setMode(nextMode);
    resetConversation();
  }

  async function ask(event) {
    event.preventDefault();
    const clean = question.trim();
    if (!clean || !ready || busy) return;
    setBusy(true);
    setError("");
    try {
      const response = isGreetingQuestion(clean)
        ? conversationalResponse(clean, mode)
        : await api.askCombined(buildCombinedQuestion({
            mode,
            selected,
            drug,
            question: clean,
            previousQuestion: turns.at(-1)?.question,
          }));
      const currentDocument = personalized ? selected : null;
      const item = { question: clean, answer: response, document: currentDocument, drug, mode };
      const nextTurns = [...turns, item].slice(-30);
      setAnswer(response);
      setTurns(nextTurns);
      setActiveTurnIndex(nextTurns.length - 1);
      setSessions(items => {
        const session = {
          id: `${mode}:${currentDocument?.id ?? "drug-only"}:${drug.itemSeq}`,
          mode,
          documentId: currentDocument?.id ?? null,
          documentName: currentDocument?.originalFilename ?? null,
          drug,
          turns: nextTurns,
          updatedAt: new Date().toISOString(),
        };
        return [session, ...items.filter(old => old.id !== session.id)].slice(0, 20);
      });
      setQuestion("");
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => {
    try { localStorage.setItem(storageKey, JSON.stringify(sessions)); }
    catch { /* 저장 공간이 부족해도 현재 대화는 계속합니다. */ }
  }, [sessions, storageKey]);

  function restore(session) {
    const sessionMode = session.mode ?? "PERSONALIZED_SAFETY";
    if (sessionMode === "PERSONALIZED_SAFETY") {
      const document = documents.find(item => item.id === session.documentId);
      if (!document) return;
      onSelect(document.id);
    }
    setMode(sessionMode);
    setDrug(session.drug);
    setName(session.drug.itemName);
    setTurns(session.turns);
    setActiveTurnIndex(session.turns.length - 1);
    setAnswer(session.turns.at(-1)?.answer ?? null);
    setError("");
  }

  function selectTurn(turn, index) {
    setActiveTurnIndex(index);
    setAnswer(turn.answer);
  }

  const contextLabel = drug
    ? personalized
      ? `${selected?.originalFilename ?? "의료문서 미선택"} · ${drug.itemName}`
      : drug.itemName
    : personalized
      ? "의료문서와 의약품을 선택해 주세요"
      : "의약품을 선택해 주세요";

  return <div className="ask-app">
    <header className="ask-app-bar">
      <div className="ask-app-title">
        <strong>AI 질문</strong>
        <div className="ask-mode-tabs" role="tablist" aria-label="질문 방식">
          {Object.entries(QUESTION_MODES).map(([value, info]) =>
            <button key={value} type="button" role="tab" aria-selected={mode === value}
              className={mode === value ? "active" : ""} onClick={() => changeMode(value)}>
              {info.label}
            </button>)}
        </div>
      </div>
      <span>{contextLabel}</span>
    </header>

    <div className="ask-app-grid">
      <aside className="ask-sidebar"><section><h2>질문 준비</h2>
        <p className="ask-mode-help">{QUESTION_MODES[mode].description}</p>
        {personalized && <label>의료문서
          <select value={selected?.id ?? ""} onChange={event => { onSelect(event.target.value); resetConversation(); }} disabled={!documents.length}>
            {!documents.length && <option value="">문서를 먼저 등록해 주세요</option>}
            {documents.map(document => <option key={document.id} value={document.id}>{document.originalFilename}</option>)}
          </select>
        </label>}
        <label>의약품<div className="ask-drug-search">
          <input value={name} onChange={event => { setName(event.target.value); setDrug(null); resetConversation(); }} placeholder="제품명 검색"/>
          <span>{results.isFetching ? "검색 중" : "검색"}</span>
        </div></label>
        {!drug && search === name.trim() && !!results.data?.items?.length && <div className="ask-drug-results">
          {results.data.items.map(item => <button key={item.itemSeq} onClick={() => { setDrug(item); setName(item.itemName); resetConversation(); }}>
            <strong>{item.itemName}</strong><span>{item.entpName}</span>
          </button>)}
        </div>}
        {!drug && search && !results.isFetching && results.data && !results.data.items?.length && <p className="ask-help">저장된 의약품을 찾지 못했어요.</p>}
        {results.error && <p role="alert" className="registration-error">{results.error.message}</p>}
        {drug && <div className="ask-selected-drug"><strong>{drug.itemName}</strong><span>{drug.entpName}</span><button onClick={() => { setDrug(null); resetConversation(); }}>변경</button></div>}
      </section>
      <section className="ask-history"><h2>질문 기록</h2>
        {sessions.length ? sessions.map(session => <button key={session.id} onClick={() => restore(session)}>
          <strong>{QUESTION_MODES[session.mode]?.label ?? session.documentName ?? "내 건강정보와 비교"}</strong>
          <span>{session.drug.itemName}</span><small>{session.turns.at(-1)?.question}</small>
        </button>) : <p>아직 질문이 없어요.</p>}
      </section></aside>

      <main className="ask-conversation"><div className="ask-messages" aria-live="polite">
        {!turns.length && !busy && <div className="ask-welcome">
          <h2>{personalized ? "내 건강정보와 의약품을 비교해 보세요." : "의약품 정보를 물어보세요."}</h2>
          <p>{personalized ? "의료문서와 식약처 의약품 근거가 모두 충분할 때 답변합니다." : "식약처 자료에서 사용법, 효능, 주의사항과 보관법을 확인합니다."}</p>
        </div>}
        {turns.map((turn, index) => <div className={`ask-turn${activeTurnIndex === index ? " active" : ""}`} key={`${turn.question}-${index}`}>
          <button type="button" className="ask-user-message" aria-pressed={activeTurnIndex === index} onClick={() => selectTurn(turn, index)}>{turn.question}</button>
          <div className="ask-ai-message">{isAnswerAbstained(turn.answer)
            ? <AbstentionNotice answer={turn.answer}/>
            : <AnswerWithCitations answer={turn.answer.answer} hideCitations/>}</div>
        </div>)}
        {busy && <div role="status" className="ask-loading" aria-label="답변을 준비하고 있어요"><span className="ask-loading-dots" aria-hidden="true"><i/><i/><i/></span><span className="ask-loading-lines" aria-hidden="true"><i/><i/><i/></span></div>}
        {error && <p role="alert" className="registration-error">{error}</p>}
      </div>
      <form className="ask-composer" onSubmit={ask}>
        <input value={question} maxLength={1000} disabled={!ready || busy} onChange={event => setQuestion(event.target.value)}
          placeholder={ready ? personalized ? "내 건강정보와 비교할 내용을 물어보세요" : "의약품의 사용법, 효능이나 주의사항을 물어보세요" : personalized ? "의료문서와 의약품을 먼저 선택해 주세요" : "의약품을 먼저 선택해 주세요"}/>
        {question.trim() && <button disabled={!ready || busy} aria-label="질문 보내기"><ArrowRight size={20}/></button>}
      </form></main>

      <aside className="ask-evidence">
        {answer && !latestConversational && <EvidenceAssessment answer={answer}/>}
        {!latestAbstained && answer && latestStatus ? <div className={`ask-decision-panel ${answer.evidenceStatus.toLowerCase()}`}><span>판단 결과</span><small>{answer.question}</small><strong>{latestStatus[0]}</strong><p>{latestStatus[1]}</p></div> : null}
        <h2>{answer ? latestConversational ? "이용 안내" : latestAbstained ? "근거 충분성 결과" : "판단 근거" : "이 답변의 근거"}</h2>
        {answer && !latestAbstained && !latestConversational
          ? <EvidenceSources sources={answer.sources ?? []}/>
          : <div className="ask-evidence-empty"><p>{latestConversational
              ? personalized ? "건강정보와 의약품을 비교하는 질문을 입력해 주세요." : "의약품 정보 질문을 입력해 주세요."
              : latestAbstained ? "답변이 보류되었습니다. 위의 근거 비교 결과를 확인해 주세요."
              : "답변이 생성되면 판단 결과와 참고한 근거가 표시됩니다."}</p></div>}
      </aside>
    </div>
  </div>;
}
