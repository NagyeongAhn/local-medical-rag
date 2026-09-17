import { useState } from "react";
import { useAuth } from "@/_core/hooks/useAuth";
import { ArrowLeft, Eye, EyeOff, ShieldCheck } from "lucide-react";
import { Link, useLocation } from "wouter";

export default function Login({ register = false }) {
  const [name, setName] = useState("");
  const [email, setEmail] = useState(""); const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState(""); const [showPassword, setShowPassword] = useState(false); const [error, setError] = useState("");
  const [, navigate] = useLocation(); const { login } = useAuth();
  const [pending, setPending] = useState(false);
  async function submit(event) {
    event.preventDefault(); if (pending) return; setError("");
    if (register && !name.trim()) { setError("이름을 입력해 주세요."); return; }
    if (register && password !== confirmation) { setError("비밀번호가 일치하지 않아요. 다시 확인해 주세요."); return; }
    if (new TextEncoder().encode(password).length > 72) { setError("비밀번호는 72바이트 이하로 입력해 주세요. 한글은 한 글자당 3바이트입니다."); return; }
    setPending(true);
    try { await login({ email, password, ...(register ? { name: name.trim() } : {}) }, register); setPassword(""); setConfirmation(""); navigate("/dashboard"); }
    catch (err) { setError(err.message || "요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요."); }
    finally { setPending(false); }
  }
  return <main className={`auth-shell auth-shell--minimal${register ? " auth-shell--register" : ""}`}>
    <section className="auth-form-side"><form className="auth-form" onSubmit={submit} aria-busy={pending}>
      <Link href="/" className="auth-back"><ArrowLeft size={16} /> 홈으로</Link>
      <h2>{register ? "회원가입" : "로그인"}</h2><p>{register ? "의료기록을 확인할 계정을 만들어 주세요." : "의료기록을 이어서 확인하세요."}</p>
      {register && <AuthField label="이름" type="text" value={name} onChange={setName} placeholder="이름을 입력해 주세요" autoComplete="name" maxLength={100} disabled={pending} />}
      <AuthField label="이메일" type="email" value={email} onChange={setEmail} placeholder="name@example.com" autoComplete="email" disabled={pending} />
      <AuthField label="비밀번호" type={showPassword ? "text" : "password"} value={password} onChange={setPassword} placeholder={register ? "비밀번호를 만들어 주세요" : "비밀번호를 입력하세요"} autoComplete={register ? "new-password" : "current-password"} disabled={pending} action={<button type="button" onClick={() => setShowPassword(v => !v)} aria-label={showPassword ? "비밀번호 숨기기" : "비밀번호 보기"}>{showPassword ? <EyeOff /> : <Eye />}</button>} help={register ? "8자 이상, 영문 기준 최대 72자로 입력해 주세요." : ""} />
      {register && <AuthField label="비밀번호 확인" type={showPassword ? "text" : "password"} value={confirmation} onChange={setConfirmation} placeholder="비밀번호를 다시 입력해 주세요" autoComplete="new-password" disabled={pending} />}
      {error && <div className="auth-error" role="alert">{error}</div>}
      <button className="auth-submit" disabled={pending}>{pending ? "처리 중…" : register ? "가입하고 시작하기" : "로그인"}</button>
      {register && <p className="auth-auto"><ShieldCheck size={14} /> 가입이 완료되면 자동으로 로그인됩니다.</p>}
      <p className="auth-switch">{register ? "이미 계정이 있으신가요?" : "아직 계정이 없으신가요?"} <Link href={register ? "/login" : "/signup"}>{register ? "로그인" : "회원가입"}</Link></p>
      <div className="auth-note">Medicray는 의료진의 진료를 대신하지 않아요.<br />중요한 내용은 원문과 함께 확인해 주세요.</div>
    </form></section>
  </main>;
}

function AuthField({ label, value, onChange, action, help, ...props }) { const password = ["new-password", "current-password"].includes(props.autoComplete); return <label className="auth-field"><span>{label}</span><div><input value={value} onChange={e => onChange(e.target.value)} required minLength={password ? 8 : undefined} maxLength={password ? 72 : 254} {...props} />{action}</div>{help && <small>{help}</small>}</label>; }
