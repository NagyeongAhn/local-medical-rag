import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { appRouter } from "../routers";
import * as storage from "./store";
import type { TrpcContext } from "../_core/context";
import { COOKIE_NAME } from "../../shared/const";
import { createContext } from "../_core/context";

let store: storage.AuthStore;
beforeEach(() => { store = new storage.AuthStore(":memory:"); vi.spyOn(storage, "getAuthStore").mockReturnValue(store); });
afterEach(() => { store.close(); vi.restoreAllMocks(); });
function context(cookie = "", ip = "127.0.0.1") {
  const cookieFn = vi.fn();
  const ctx = { user: null, req: { protocol: "http", ip, headers: { cookie, host: "localhost:3000", origin: "http://localhost:3000" } }, res: { cookie: cookieFn, clearCookie: vi.fn() } } as unknown as TrpcContext;
  return { ctx, caller: appRouter.createCaller(ctx), cookieFn };
}
const credentials = { email: "person@example.com", password: "password123" };
describe("email authentication API", () => {
  it("normalizes signup, authenticates its cookie, rejects duplicates and revokes logout", async () => {
    const { caller, cookieFn } = context();
    const user = await caller.auth.register({ ...credentials, email: " Person@Example.COM " });
    expect(user.email).toBe(credentials.email);
    expect(user).not.toHaveProperty("password_hash");
    const [name, token, options] = cookieFn.mock.calls[0];
    expect(name).toBe(COOKIE_NAME);
    expect(options).toMatchObject({ httpOnly: true, sameSite: "lax", secure: false, maxAge: storage.SESSION_MS });
    const signedIn = context(`${COOKIE_NAME}=${token}`);
    const authenticated = await createContext({ req: signedIn.ctx.req, res: signedIn.ctx.res, info: {} } as Parameters<typeof createContext>[0]);
    expect(authenticated.user?.id).toBe(user.id);
    await expect(caller.auth.register(credentials)).rejects.toMatchObject({ code: "CONFLICT" });
    await signedIn.caller.auth.logout();
    expect(store.getUser(token)).toBeNull();
  });
  it("logs in with valid credentials and returns a generic error otherwise", async () => {
    await store.register(credentials.email, credentials.password);
    const { caller, cookieFn } = context();
    await expect(caller.auth.login({ ...credentials, password: "incorrect" })).rejects.toMatchObject({ code: "UNAUTHORIZED" });
    await expect(caller.auth.login({ ...credentials, email: "unknown@example.com" })).rejects.toMatchObject({ code: "UNAUTHORIZED" });
    expect((await caller.auth.login(credentials)).email).toBe(credentials.email);
    expect(store.getUser(cookieFn.mock.calls[0][1])?.email).toBe(credentials.email);
  });
  it("validates input and blocks cross-origin mutations", async () => {
    const { caller, ctx } = context();
    await expect(caller.auth.register({ ...credentials, password: "short" })).rejects.toMatchObject({ code: "BAD_REQUEST" });
    await expect(caller.auth.register({ ...credentials, email: "invalid" })).rejects.toMatchObject({ code: "BAD_REQUEST" });
    ctx.req.headers.origin = "https://another.example";
    await expect(caller.auth.register(credentials)).rejects.toMatchObject({ code: "FORBIDDEN" });
  });
  it("limits repeated attempts before hashing more passwords", async () => {
    const { caller } = context("", "rate-limit-test");
    for (let i = 0; i < 20; i++) await expect(caller.auth.login({ ...credentials, password: "short" })).rejects.toMatchObject({ code: "BAD_REQUEST" });
    await expect(caller.auth.login(credentials)).rejects.toMatchObject({ code: "TOO_MANY_REQUESTS" });
  });
});
