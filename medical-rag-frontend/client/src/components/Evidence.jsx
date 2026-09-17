import { Fragment } from "react";

export const evidenceLabels = {
  GENERAL_INFORMATION: ["의약품 정보 안내", "질문과 관련된 식약처 의약품 자료를 바탕으로 답변했습니다."],
  CONFLICT_FOUND: ["충돌 근거 확인", "기록과 의약품 자료에서 충돌 근거가 확인되었습니다. 의료진 또는 약사와 확인하세요."],
  NO_CONFLICT_FOUND_IN_PROVIDED_DATA: ["제공 자료에서 충돌 근거를 찾지 못함", "복용해도 안전하다는 뜻이 아닙니다. 제공된 자료 범위의 비교 결과입니다."],
  INSUFFICIENT_INFORMATION: ["판단 정보 부족", "기록 또는 의약품 자료가 부족합니다. 추가 정보와 전문가 확인이 필요합니다."],
};

export function isAnswerAbstained(answer) {
  return answer?.answerDecision === "ABSTAIN" || answer?.evidenceSufficiency === "INSUFFICIENT" || answer?.answerGenerated === false;
}

export function AbstentionNotice({ answer, compact = false }) {
  const missing = answer?.missingEvidence ?? [];
  return <div className={compact ? "ask-abstention-panel ask-abstention-panel--compact" : "ask-abstention-message"} role="status">
    <span>근거 충분성</span>
    <strong>{answer?.evidenceSufficiency === "UNDETERMINED" ? "근거 판정 실패로 답변을 보류했습니다" : "답변을 보류했습니다"}</strong>
    <p>{answer?.abstentionReason ?? "현재 검색된 자료만으로는 질문에 답할 수 없습니다."}</p>
    {!!missing.length && <div className="ask-missing-evidence"><b>추가로 필요한 정보</b><ul>{missing.map(item => <li key={item}>{item}</li>)}</ul></div>}
  </div>;
}

const assessmentLabels = {
  questionType: {
    GENERAL: ["일반 의약품 질문", "neutral"],
    PERSONALIZED: ["개인 맞춤 질문", "present"],
  },
  evidenceSufficiency: {
    FULL: ["정보 있음", "present"],
    PARTIAL: ["일부 정보 있음", "partial"],
    INSUFFICIENT: ["근거 부족", "missing"],
    UNDETERMINED: ["판정 실패", "missing"],
  },
  profileSufficiency: {
    SUFFICIENT: ["정보 있음", "present"],
    INSUFFICIENT: ["추가 확인 필요", "missing"],
    NOT_REQUIRED: ["확인 불필요", "neutral"],
  },
  answerDecision: {
    ANSWER: ["답변 제공", "present"],
    LIMITED_ANSWER: ["확인된 내용만 답변", "partial"],
    ABSTAIN: ["답변 보류", "missing"],
  },
};

export function assessmentRows(answer = {}) {
  const rows = [
    ["질문 유형", assessmentLabels.questionType[answer.questionType]],
    ["의약품 근거", assessmentLabels.evidenceSufficiency[answer.evidenceSufficiency]],
    ["개인 건강정보", assessmentLabels.profileSufficiency[answer.profileSufficiency]],
    ["답변 결정", assessmentLabels.answerDecision[answer.answerDecision]],
  ];
  return rows.filter(([label, value]) => value && !(answer.questionType === "GENERAL" && label === "개인 건강정보"));
}

function FactList({ title, items, tone }) {
  if (!items?.length) return null;
  return <div className={`evidence-fact-group ${tone}`}><b>{title}</b><ul>{items.map(item => <li key={item}>{item}</li>)}</ul></div>;
}

export function EvidenceAssessment({ answer }) {
  const rows = assessmentRows(answer);
  if (!rows.length) return null;
  return <section className="evidence-assessment" aria-label="근거 비교 결과">
    <span className="evidence-assessment-eyebrow">근거 비교 결과</span>
    <div className="evidence-assessment-rows">{rows.map(([label, [value, tone]]) =>
      <div className="evidence-assessment-row" key={label}><span>{label}</span><strong className={tone}>{value}</strong></div>)}</div>
    <FactList title="확인된 의약품 정보" items={answer?.supportedDocumentFacts} tone="present" />
    <FactList title="확인된 개인 건강정보" items={answer?.providedProfileFacts} tone="present" />
    <FactList title="부족한 의약품 정보" items={answer?.missingDocumentFacts} tone="missing" />
    <FactList title="추가로 확인이 필요한 건강정보" items={answer?.missingProfileFacts} tone="missing" />
  </section>;
}

export function tokenizeCitations(answer = "") {
  const tokens = answer.split(/(\[\[[^\]|\r\n]+\|[SMD]\d+\]\]|\[[SMD]\d+\])/g).filter(Boolean).map(part => {
    const inlineMatch = part.match(/^\[\[([^\]|\r\n]+)\|([SMD]\d+)\]\]$/);
    if (inlineMatch) return { type: "citation", sourceId: inlineMatch[2], label: inlineMatch[1] };
    const match = part.match(/^\[([SMD]\d+)]$/);
    return match ? { type: "legacyCitation", sourceId: match[1] } : { type: "text", value: part };
  });
  return tokens.reduce((items, token) => {
    const previous = items.at(-1);
    if (token.type === "legacyCitation" && previous?.type === "citationGroup") previous.sourceIds.push(token.sourceId);
    else if (token.type === "legacyCitation") items.push({ type: "citationGroup", sourceIds: [token.sourceId] });
    else items.push(token);
    return items;
  }, []);
}

export function parseAnswerLine(line) {
  const value = line.trim();
  const plain = value.replace(/^\*\*(.+)\*\*$/, "$1").replace(/:$/, "").trim();
  return ["확인 결과", "환자 기록", "의약품 정보", "추가 확인"].includes(plain)
    ? { type: "heading", value: plain }
    : { type: value ? "line" : "blank", value: line };
}

const genericCitationLabel = /^(?:복용법|사용법|용법|용량|효능|효과|주의사항|보관법|근거|의약품 정보|환자 기록)$/;

export function isRedundantHiddenCitation(tokens, index) {
  const token = tokens[index];
  const previous = tokens[index - 1];
  return token?.type === "citation" && genericCitationLabel.test(token.label?.trim() ?? "")
    && previous?.type === "text" && /[.!?。]\s*$/.test(previous.value);
}

export function AnswerWithCitations({ answer, hideCitations = false }) {
  function showSource(sourceId) {
    const details = document.getElementById(`evidence-source-${sourceId}`);
    if (!details) return;
    details.open = true;
    details.scrollIntoView({ behavior: "smooth", block: "center" });
    details.querySelector("summary")?.focus({ preventScroll: true });
  }
  function showSources(sourceIds) {
    sourceIds.forEach(sourceId => {
      const details = document.getElementById(`evidence-source-${sourceId}`);
      if (details) details.open = true;
    });
    showSource(sourceIds[0]);
  }
  function renderLine(line, lineIndex) {
    const parsed = parseAnswerLine(line);
    if (parsed.type === "heading") return <strong className="answer-section-title" key={lineIndex}>{parsed.value}</strong>;
    if (parsed.type === "blank") return <span className="answer-blank-line" aria-hidden="true" key={lineIndex} />;
    const tokens = tokenizeCitations(line);
    return <span className="answer-line" key={lineIndex}>{tokens.map((part, index) => {
      if (part.type === "text") return <Fragment key={index}>{part.value}</Fragment>;
      if (hideCitations && (part.type === "citationGroup" || isRedundantHiddenCitation(tokens, index))) return null;
      if (hideCitations) return <Fragment key={index}>{part.label}</Fragment>;
      if (part.type === "citationGroup") return <button key={`legacy-${index}`} type="button" className="citation-link citation-link--legacy"
        aria-label={`근거 ${part.sourceIds.join(", ")} 보기`} title="근거 보기"
        onClick={() => showSources(part.sourceIds)}>근거</button>;
      return <button key={`${part.sourceId}-${index}`} type="button" className="citation-link"
        aria-label={`근거 ${part.sourceId} 보기`} title={`근거 ${part.sourceId} 보기`}
        onClick={() => showSource(part.sourceId)}>{part.label ?? part.sourceId}</button>;
    })}</span>;
  }
  return <div className="answer-with-citations">{String(answer ?? "").split(/\r?\n/).map(renderLine)}</div>;
}

export function evidenceLines(content = "") {
  return String(content).split(/\r?\n/).map(line => line.trim()).filter(Boolean);
}

export function readableFilename(value = "") {
  return String(value).replace(/_/g, " ");
}

export function EvidenceSources({ sources = [], chunks = false }) {
  return <>{!!sources.length && <div className="dash-sources"><strong>{chunks ? "검색된 원문" : "참고한 자료"}</strong>{sources.map((source, index) => {
    const title = source.originalFilename ? readableFilename(source.originalFilename) : source.itemName;
    const description = source.originalFilename ? `${source.pageNumber}쪽` : source.sectionLabel ?? "식약처 자료";
    const displayedEvidence = !chunks && source.evidenceExcerpt ? source.evidenceExcerpt : source.content;
    return <details id={source.sourceId ? `evidence-source-${source.sourceId}` : undefined} key={source.sourceId ?? `${source.chunkId}-${index}`}>
      <summary><span className="evidence-summary-title"><span>{title}</span></span><span className="evidence-summary-meta">{description}</span></summary>
      <div className="evidence-source-body">
        {!source.originalFilename && <p className="evidence-meta">{source.entpName}<br />품목코드 {source.itemSeq}{source.sourceUpdateDate && <><br />자료 갱신 {source.sourceUpdateDate}</>}</p>}
        <div className="evidence-excerpt" aria-label={chunks ? "검색된 원문" : "근거"}><span className="evidence-original-label">{chunks ? "검색된 원문" : "근거"}</span>{evidenceLines(displayedEvidence).map((line, lineIndex) => <p key={lineIndex}>{line}</p>)}</div>
      </div>
    </details>;
  })}</div>}{chunks && !sources.length && <p>관련 원문을 찾지 못했습니다. 검색어를 바꿔 주세요.</p>}</>;
}

export default function Evidence({ answer, chunks }) {
  const abstained = isAnswerAbstained(answer);
  const status = evidenceLabels[answer?.evidenceStatus];
  const sources = chunks ?? answer?.sources ?? [];
  return <div className="evidence-content">
    {answer && <EvidenceAssessment answer={answer} />}
    {abstained && <AbstentionNotice answer={answer} />}
    {status && <div className="evidence-status" role="status"><strong>{status[0]}</strong><p>{status[1]}</p></div>}
    {!abstained && answer?.answer && <div className="evidence-answer"><AnswerWithCitations answer={answer.answer} /></div>}
    <EvidenceSources sources={sources} chunks={!!chunks} />
  </div>;
}
