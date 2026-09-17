import { useState } from "react";
import { api } from "@/lib/api";

export default function DataTools() {
  const [itemName, setItemName] = useState("");
  const [pageNo, setPageNo] = useState(1);
  const [numOfRows, setNumOfRows] = useState(10);
  const [batchSize, setBatchSize] = useState(10);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  const [imported, setImported] = useState(null);
  const [batch, setBatch] = useState(null);
  async function run(event, task) {
    event.preventDefault(); if (busy) return;
    setBusy(task); setError("");
    try {
      if (task === "import") { setImported(null); setImported(await api.importDrugs({ itemName: itemName.trim() || null, pageNo: Number(pageNo), numOfRows: Number(numOfRows) })); }
      else { setBatch(null); setBatch(await api.embedDrugBatch(Number(batchSize))); }
    } catch (error) { setError(error.message); }
    finally { setBusy(""); }
  }
  return <section className="data-tools"><p>식약처 자료를 서버에 저장하고 검색 자료를 준비합니다. 버튼을 누를 때 지정한 범위만 한 번 실행합니다.</p>
    <div className="dash-ask-layout">
      <form className="workspace-section" onSubmit={event => run(event, "import")}><h2>의약품 데이터 적재</h2>
        <label>제품명 필터<input value={itemName} maxLength={200} onChange={event => setItemName(event.target.value)} placeholder="비우면 전체 제품 대상" /></label>
        <label>페이지<input type="number" min={1} max={99999} required value={pageNo} onChange={event => setPageNo(event.target.value)} /></label>
        <label>한 번에 가져올 제품 수<input type="number" min={1} max={100} required value={numOfRows} onChange={event => setNumOfRows(event.target.value)} /></label>
        <button className="dash-primary" disabled={!!busy}>{busy === "import" ? "적재 중…" : "이 페이지 적재"}</button>
        {imported && <div role="status"><p>전체 {imported.totalCount}개 중 {imported.fetchedCount}개 조회 · {imported.savedCount}개 저장</p>{imported.hasNext && <button type="button" onClick={() => setPageNo(imported.pageNo + 1)}>다음 페이지 설정</button>}</div>}
      </form>
      <form className="workspace-section" onSubmit={event => run(event, "batch")}><h2>검색 자료 배치 준비</h2>
        <label>한 번에 준비할 제품 수<input type="number" min={1} max={100} required value={batchSize} onChange={event => setBatchSize(event.target.value)} /></label>
        <button className="dash-primary" disabled={!!busy}>{busy === "batch" ? "준비 중…" : "다음 배치 실행"}</button>
        {batch && <div role="status"><p>{batch.embeddedCount}개 완료 · {batch.skippedCount}개 건너뜀 · 남은 제품 {batch.remainingCount}개</p><p>{batch.chunkCount}개 원문 조각 · {batch.model}</p>{batch.hasNext && <p>남은 제품은 다음 배치를 실행해 준비할 수 있습니다.</p>}</div>}
      </form>
    </div>
    {!!busy && <p role="status">서버에서 작업을 처리하고 있습니다.</p>}{error && <p className="registration-error" role="alert">{error}</p>}
  </section>;
}
