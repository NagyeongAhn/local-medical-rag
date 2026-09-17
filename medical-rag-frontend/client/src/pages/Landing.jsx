import { useEffect, useRef, useState } from "react";
import { ArrowRight, FileCheck2, FileText, MessageCircle, Search, ShieldCheck } from "lucide-react";
import { Link, useLocation } from "wouter";

const phrases = [
  "이 약, 먹어도 될지 물어보세요.",
  "함께 먹어도 될지 확인해보세요.",
  "복용 전 주의사항을 알아보세요.",
];

function useTypewriter() {
  const [text, setText] = useState(phrases[0]);
  useEffect(() => {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    let phrase = 0, index = phrases[0].length, deleting = false, timer;
    const tick = () => {
      const current = phrases[phrase];
      if (!deleting && index === current.length) { deleting = true; timer = setTimeout(tick, 2000); return; }
      if (deleting && index === 0) { deleting = false; phrase = (phrase + 1) % phrases.length; timer = setTimeout(tick, 300); return; }
      index += deleting ? -1 : 1; setText(phrases[phrase].slice(0, index));
      timer = setTimeout(tick, deleting ? 45 : 90);
    };
    timer = setTimeout(tick, 2000); return () => clearTimeout(timer);
  }, []);
  return text;
}

export default function Landing() {
  const typing = useTypewriter();
  const [question, setQuestion] = useState("");
  const [sending, setSending] = useState(false);
  const [serviceVisible, setServiceVisible] = useState(false);
  const serviceRef = useRef(null);
  const [, navigate] = useLocation();
  const ask = event => {
    event.preventDefault();
    const clean = question.trim();
    if (!clean || sending) return;
    setSending(true);
    window.setTimeout(() => navigate(`/signup?q=${encodeURIComponent(clean)}`), 460);
  };
  useEffect(() => {
    const section = serviceRef.current;
    if (!section) return;
    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) { setServiceVisible(true); observer.disconnect(); }
    }, { threshold: 0.15 });
    observer.observe(section);
    return () => observer.disconnect();
  }, []);
  return <div className="med-page med-page--minimal">
    <header className="med-header">
      <Link href="/" className="med-logo">medicray<span>YOUR RECORDS. YOUR UNDERSTANDING.</span></Link>
      <div className="med-header-actions"><Link href="/login" className="med-link-button">로그인</Link><Link href="/signup" className="med-primary small">시작하기</Link></div>
    </header>
    <main>
      <section className="med-hero">
        <h1><span className="med-static-line">내 의료기록을 바탕으로</span><span className="med-type-line">{typing}<i aria-hidden="true" /></span></h1>
        <form className="med-search-card" onSubmit={ask}>
          <div className="med-search-row"><div className="med-input-glass"><Search size={22} /><input aria-label="약물에 관해 궁금한 질문" value={question} onChange={e => setQuestion(e.target.value)} placeholder="예: 감기약과 지금 먹는 혈압약을 같이 먹어도 될까요?" />{question.trim() && <button type="submit" className={`med-input-submit${sending ? " is-sending" : ""}`} aria-label="질문 확인하기" disabled={sending}><ArrowRight size={20} /></button>}</div></div>
        </form>
        <p className="med-caution"><ShieldCheck size={14} /> 처방 변경이나 복용 결정 전에는 의료진 또는 약사와 확인하세요.</p>
      </section>
      <section ref={serviceRef} id="service" className={`med-feature-section reveal-section${serviceVisible ? " is-visible" : ""}`}>
        <div className="med-section-intro"><h2>먹어도 될지 고민될 때,<br />내 기록부터 확인합니다.</h2></div>
        <div id="how" className="med-feature-grid"><Feature number="01" icon={<FileText />} title="진료기록을 등록하세요" body="진단서와 처방전을 등록하면 현재 질환과 복용약을 확인할 수 있어요." /><Feature number="02" icon={<MessageCircle />} title="먹으려는 약을 물어보세요" body="약 이름을 입력하면 현재 기록과 함께 복용해도 되는지 관련 근거를 찾아요." /><Feature number="03" icon={<FileCheck2 />} title="주의사항을 확인하세요" body="상호작용과 주의사항, 참고한 기록의 위치를 답변과 함께 확인하세요." /></div>
      </section>
    </main>
    <footer className="med-footer"><div className="med-logo light">medicray<span>의료기록을 이해하는 나만의 공간</span></div><p>Medicray는 의료진의 진료를 대신하지 않습니다.<br />중요한 결정은 전문가와 상의하세요.</p></footer>
  </div>;
}

function Feature({ number, icon, title, body }) { return <article className="med-feature"><div><span>{number}</span>{icon}</div><h3>{title}</h3><p>{body}</p></article>; }
