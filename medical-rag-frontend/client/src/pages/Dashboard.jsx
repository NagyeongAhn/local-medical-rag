import { useEffect, useRef, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import MedicationWorkspace from "@/components/MedicationWorkspace";
import DocumentRegistration from "@/components/DocumentRegistration";
import { useAuth } from "@/_core/hooks/useAuth";
import { api } from "@/lib/api";
import { ArrowRight, ChevronDown, LogOut, Menu, Plus, Search, ShieldCheck, X } from "lucide-react";

const dateLabel = value => new Date(value).toLocaleString("ko-KR");
export default function Dashboard() {
  const { user, logout } = useAuth();
  const queryClient = useQueryClient();
  const [documentBusy, setDocumentBusy] = useState(false);
  const [documentError, setDocumentError] = useState("");
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [view, setView] = useState("documents");
  const documentsQuery = useQuery({ queryKey: ["documents", user.id], queryFn: api.documents });
  const documents = documentsQuery.data ?? [];
  const [selectedId, setSelectedId] = useState(null);
  const [documentSearch, setDocumentSearch] = useState("");
  const [accountOpen, setAccountOpen] = useState(false);
  const accountRef = useRef(null);
  useEffect(() => {
    if (!accountOpen) return;
    const closeOutside = event => { if (!accountRef.current?.contains(event.target)) setAccountOpen(false); };
    const closeOnEscape = event => {
      if (event.key === "Escape") {
        setAccountOpen(false);
        accountRef.current?.querySelector(".dash-account")?.focus();
      }
    };
    document.addEventListener("pointerdown", closeOutside);
    document.addEventListener("keydown", closeOnEscape);
    return () => {
      document.removeEventListener("pointerdown", closeOutside);
      document.removeEventListener("keydown", closeOnEscape);
    };
  }, [accountOpen]);
  const [menuOpen, setMenuOpen] = useState(false);
  const [registrationOpen, setRegistrationOpen] = useState(false);
  const selected = documents.find(doc => doc.id === selectedId) ?? documents[0];
  const visibleDocuments = documents.filter(doc => doc.originalFilename.toLowerCase().includes(documentSearch.trim().toLowerCase()));

  async function addFile({ file }) {
    const document = await api.upload(file);
    await documentsQuery.refetch();
    setSelectedId(document.id);
    try {
      await api.embedDocument(document.id);
      toast.success("문서 저장과 임베딩을 완료했습니다.");
    } catch (error) {
      toast.error("문서는 저장됐지만 임베딩을 완료하지 못했습니다. " + error.message);
    }
    setRegistrationOpen(false);
  }
  async function manageDocument(task) {
    const target = task === "delete" ? deleteTarget : selected;
    if (!target || documentBusy) return;
    setDocumentBusy(true); setDocumentError("");
    try {
      if (task === "delete") {
        await api.deleteDocument(target.id);
        queryClient.setQueryData(["documents", user.id], items => (items ?? []).filter(doc => doc.id !== target.id));
        if (selectedId === target.id) setSelectedId(null);
        setDeleteTarget(null);
        toast.success("문서를 삭제했습니다.");
      } else {
        const result = await api.embedDocument(target.id);
        toast.success(`${target.originalFilename}: ${result.chunkCount}개 원문 검색 자료를 준비했습니다.`);
      }
      await documentsQuery.refetch();
    } catch (error) { setDocumentError(error.message); }
    finally { setDocumentBusy(false); }
  }
  async function signOut() {
    try { await logout(); }
    catch { toast.error("서버 로그아웃을 완료하지 못했습니다. 이 브라우저의 로그인 정보는 삭제했습니다."); }
  }
  function documentButtons() {
    return visibleDocuments.map(doc => <button key={doc.id} aria-pressed={selected?.id === doc.id} className={selected?.id === doc.id ? "dash-doc active" : "dash-doc"} onClick={() => { setSelectedId(doc.id); setDeleteTarget(null); setDocumentError(""); }}>
      <div><strong>{doc.originalFilename}</strong><span>{dateLabel(doc.createdAt)} · {doc.pageCount}쪽</span></div>
    </button>);
  }
  return <div className={`dashboard-blue dash-page dash-page--minimal${view === "ask" ? " dash-page--ask" : ""}`}>
    <header className="dash-topbar">
      <a href="/" className="dash-logo">medicray</a>
      <nav className="dash-tabs">
        <button className={view === "documents" ? "active" : ""} onClick={() => setView("documents")}>내 의료문서</button>
        <button className={view === "ask" ? "active" : ""} onClick={() => setView("ask")}>AI 질문하기</button>
      </nav>
      <div className="dash-account-wrap" ref={accountRef}>
        <button className="dash-mobile-menu" onClick={() => setMenuOpen(v => !v)} aria-label="메뉴"><Menu size={19} /></button>
        <button className="dash-account" aria-expanded={accountOpen} aria-controls="dash-account-menu" onClick={() => setAccountOpen(v => !v)}>내 계정<ChevronDown size={14} /></button>
        {accountOpen && <div className="dash-account-menu" id="dash-account-menu"><span title={user.email}>{user.email}</span><button onClick={signOut}><LogOut size={15} />로그아웃</button></div>}
      </div>
      {menuOpen && <div className="dash-mobile-popover"><button onClick={() => { setView("documents"); setMenuOpen(false); }}>내 의료문서</button><button onClick={() => { setView("ask"); setMenuOpen(false); }}>AI 질문하기</button><button onClick={signOut}>로그아웃</button><button onClick={() => setMenuOpen(false)} aria-label="닫기"><X size={16} /></button></div>}
    </header>
    <main className="dash-workspace">
      {documentsQuery.isLoading && <p role="status">문서 목록을 불러오는 중입니다.</p>}
      {documentsQuery.error && <div role="alert"><p>{documentsQuery.error.message}</p><button className="dash-quiet" onClick={() => documentsQuery.refetch()}>다시 불러오기</button></div>}
      {view === "documents" ? <>
        <div className="dash-page-title"><div><h1>내 의료문서</h1><p>기록을 모으고, 필요한 순간에 다시 찾아보세요.</p></div><button className="dash-primary" onClick={() => setRegistrationOpen(true)}><Plus size={16} />문서 업로드</button></div>
        <div className="dash-document-layout">
          <section className="dash-document-list">
            <div className="dash-list-tools"><label><Search size={17} /><input aria-label="문서 검색" value={documentSearch} onChange={e => setDocumentSearch(e.target.value)} placeholder="문서 이름으로 검색" /></label></div>
            <h2>전체 문서 <span>{documents.length}</span></h2>
            {documentButtons()}
            {!documentsQuery.isLoading && !visibleDocuments.length && <p className="dash-search-empty">{documents.length ? "검색 결과가 없습니다." : "등록된 문서가 없습니다. PDF를 업로드해 주세요."}</p>}
          </section>
          <aside className="dash-preview glass-panel">
            <span>문서 정보</span>{selected ? <strong>{selected.originalFilename}</strong> : <p className="document-selection-hint">문서를 선택해 주세요.</p>}
            {selected && <div className="dash-preview-paper"><h3>PDF 문서</h3><dl><div><dt>등록 일시</dt><dd>{dateLabel(selected.createdAt)}</dd></div><div><dt>페이지 수</dt><dd>{selected.pageCount}쪽</dd></div><div><dt>파일 크기</dt><dd>{(selected.fileSize / 1024 / 1024).toFixed(2)}MB</dd></div></dl></div>}
            <button className="dash-primary wide" disabled={!selected} onClick={() => setView("ask")}>이 문서로 질문하기<ArrowRight size={16} /></button>
            {selected && <div className="document-actions">
              <button className="dash-quiet" disabled={documentBusy} onClick={() => manageDocument("embed")}>{documentBusy ? "처리 중…" : "검색 자료 준비·재시도"}</button>
              <button className="document-delete" disabled={documentBusy} onClick={() => { setDeleteTarget(selected); setDocumentError(""); }}>문서 삭제</button>
            </div>}
            {deleteTarget && <div className="document-delete-confirm" role="group" aria-label="문서 삭제 확인"><p>{deleteTarget.originalFilename}을 삭제할까요? 삭제한 문서는 복구할 수 없습니다.</p><button disabled={documentBusy} onClick={() => setDeleteTarget(null)}>취소</button><button disabled={documentBusy} onClick={() => manageDocument("delete")}>삭제하기</button></div>}
            {documentError && <p role="alert" className="registration-error">{documentError}</p>}

          </aside>
        </div>
      </> : <>
        <section className="dash-ask-shell">
          <MedicationWorkspace documents={documents} selected={selected} onSelect={setSelectedId} userId={user.id} />
        </section>
      </>}
      <footer className="dash-footer"><ShieldCheck size={14} />Medicray의 답변은 참고 정보입니다. 복용 결정 전 의료진 또는 약사와 확인하세요.</footer>
    </main>
    {registrationOpen && <DocumentRegistration onClose={() => setRegistrationOpen(false)} onComplete={addFile} />}
  </div>;
}
