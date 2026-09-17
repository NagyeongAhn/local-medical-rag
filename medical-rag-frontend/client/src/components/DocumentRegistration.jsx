import { useEffect, useRef, useState } from "react";
import { ArrowLeft, X } from "lucide-react";

export default function DocumentRegistration({ onClose, onComplete }) {
  const [file, setFile] = useState(null);
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);
  const dialogRef = useRef(null);
  const previousFocus = useRef(document.activeElement);
  useEffect(() => {
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    dialogRef.current?.querySelector("input")?.focus();
    return () => { document.body.style.overflow = previousOverflow; previousFocus.current?.focus(); };
  }, []);
  function selectFile(nextFile) {
    if (!nextFile) return;
    if (!nextFile.name.toLowerCase().endsWith(".pdf") || (nextFile.type && nextFile.type !== "application/pdf")) { setError("PDF 파일을 선택해 주세요."); return; }
    if (!nextFile.size || nextFile.size > 10 * 1024 * 1024) { setError("내용이 있는 10MB 이하의 파일을 선택해 주세요."); return; }
    setFile(nextFile); setError("");
  }
  async function submit(event) {
    event.preventDefault();
    if (pending) return;
    if (!file) { setError("등록할 파일을 선택해 주세요."); return; }
    setPending(true); setError("");
    try { await onComplete({ file }); }
    catch (err) { setError(err.message || "문서를 등록하지 못했습니다."); }
    finally { setPending(false); }
  }
  function keyboard(event) {
    if (event.key === "Escape" && !pending) onClose();
    if (event.key !== "Tab") return;
    const elements = [...dialogRef.current.querySelectorAll("button, input")].filter(element => !element.disabled);
    if (!elements.length) { event.preventDefault(); return; }
    const first = elements[0], last = elements[elements.length - 1];
    if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
    if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
  }
  return <div className="registration-backdrop" onKeyDown={keyboard}>
    <section className="registration-dialog" ref={dialogRef} role="dialog" aria-modal="true" aria-labelledby="registration-title" aria-busy={pending}>
      <div className="registration-top"><button type="button" disabled={pending} onClick={onClose} aria-label="등록 취소"><ArrowLeft size={20} /></button><span>의료문서 등록</span><button type="button" disabled={pending} onClick={onClose} aria-label="닫기"><X size={20} /></button></div>
      <form onSubmit={submit}>
        <div className="registration-stage"><h2 id="registration-title">어떤 문서를 등록할까요?</h2>
          <p>진단서, 처방전 등 텍스트가 포함된 PDF 문서를 선택하세요.</p>
          <label className="registration-file"><input type="file" disabled={pending} accept="application/pdf,.pdf" onChange={event => selectFile(event.target.files?.[0])} /><strong>{file ? file.name : "PDF 파일 선택"}</strong><span>{file ? (file.size / 1024 / 1024).toFixed(1) + "MB · 눌러서 변경" : "최대 10MB"}</span></label>
          {pending && <p role="status">문서를 저장하고 질문에 사용할 준비를 하고 있습니다. 잠시 기다려 주세요.</p>}
          {error && <p className="registration-error" role="alert">{error}</p>}
        </div>
        <button className="registration-next" disabled={pending} type="submit">{pending ? "등록 중…" : "등록하기"}</button>
      </form>
    </section>
  </div>;
}
