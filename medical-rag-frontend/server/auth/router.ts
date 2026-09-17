import { TRPCError } from "@trpc/server";
import { z } from "zod";
import { parse } from "cookie";
import { COOKIE_NAME } from "../../shared/const";
import { publicProcedure, router } from "../_core/trpc";
import { getSessionCookieOptions } from "../_core/cookies";
import { DuplicateEmailError, getAuthStore, SESSION_MS } from "./store";

const credentials = z.object({
  email: z.string().trim().toLowerCase().email("올바른 이메일 주소를 입력해 주세요.").max(254),
  password: z.string().min(8, "비밀번호는 8자 이상 입력해 주세요.").max(128, "비밀번호는 128자 이하로 입력해 주세요."),
});
const attempts = new Map<string, { count: number; until: number }>();
const authMutation = publicProcedure.use(({ ctx, next }) => {
  const origin = ctx.req.headers.origin;
  if (origin) {
    let host: string;
    try { host = new URL(origin).host; } catch { throw new TRPCError({ code: "FORBIDDEN" }); }
    if (host !== ctx.req.headers.host) throw new TRPCError({ code: "FORBIDDEN" });
  }
  return next();
});
const limitedMutation = authMutation.use(({ ctx, next }) => {
  const now = Date.now();
  for (const [key, value] of attempts) if (value.until <= now) attempts.delete(key);
  const key = ctx.req.ip || ctx.req.socket?.remoteAddress || "local";
  const entry = attempts.get(key) ?? { count: 0, until: now + 15 * 60 * 1000 };
  if (entry.count >= 20) throw new TRPCError({ code: "TOO_MANY_REQUESTS", message: "시도 횟수가 많아요. 15분 후 다시 시도해 주세요." });
  entry.count++;
  attempts.set(key, entry);
  return next();
});

export const authRouter = router({
  me: publicProcedure.query(({ ctx }) => ctx.user),
  register: limitedMutation.input(credentials).mutation(async ({ input, ctx }) => {
    try {
      const store = getAuthStore();
      const user = await store.register(input.email, input.password);
      store.revokeSession(parse(ctx.req.headers.cookie || "")[COOKIE_NAME]);
      ctx.res.cookie(COOKIE_NAME, store.createSession(user.id), { ...getSessionCookieOptions(ctx.req), maxAge: SESSION_MS });
      return user;
    } catch (error) {
      if (error instanceof DuplicateEmailError) throw new TRPCError({ code: "CONFLICT", message: "이미 가입된 이메일이에요. 로그인해 주세요." });
      throw error;
    }
  }),
  login: limitedMutation.input(credentials).mutation(async ({ input, ctx }) => {
    const store = getAuthStore();
    const user = await store.login(input.email, input.password);
    if (!user) throw new TRPCError({ code: "UNAUTHORIZED", message: "이메일 또는 비밀번호가 올바르지 않아요." });
    store.revokeSession(parse(ctx.req.headers.cookie || "")[COOKIE_NAME]);
    ctx.res.cookie(COOKIE_NAME, store.createSession(user.id), { ...getSessionCookieOptions(ctx.req), maxAge: SESSION_MS });
    return user;
  }),
  logout: authMutation.mutation(({ ctx }) => {
    const token = parse(ctx.req.headers.cookie || "")[COOKIE_NAME];
    if (token) getAuthStore().revokeSession(token);
    ctx.res.clearCookie(COOKIE_NAME, { ...getSessionCookieOptions(ctx.req), maxAge: -1 });
    return { success: true } as const;
  }),
});
