import { afterEach, describe, expect, it, vi } from "vitest";
import { mkdtempSync, rmSync, readFileSync } from "node:fs";
import { tmpdir } from "node:os";
import path from "node:path";
import { AuthStore, DuplicateEmailError, SESSION_MS } from "./store";

const stores: AuthStore[] = [];
const dirs: string[] = [];
const makeStore = (filename = ":memory:") => { const store = new AuthStore(filename); stores.push(store); return store; };
afterEach(() => { stores.splice(0).forEach(s => s.close()); dirs.splice(0).forEach(d => rmSync(d, { recursive: true, force: true })); vi.restoreAllMocks(); });
describe("email accounts", () => {
  it("stores a hash, returns only public data, and verifies passwords", async () => {
    const dir = mkdtempSync(path.join(tmpdir(), "medicray-auth-")); dirs.push(dir);
    const file = path.join(dir, "auth.sqlite");
    const store = makeStore(file);
    const user = await store.register("test@example.com", "my-test-password");
    expect(user).not.toHaveProperty("password_hash");
    expect(await store.login("test@example.com", "wrong-password")).toBeNull();
    expect(await store.login("missing@example.com", "my-test-password")).toBeNull();
    expect((await store.login("test@example.com", "my-test-password"))?.id).toBe(user.id);
    expect(readFileSync(file).includes(Buffer.from("my-test-password"))).toBe(false);
    expect(readFileSync(`${file}-wal`).includes(Buffer.from("my-test-password"))).toBe(false);
    const second = makeStore(file);
    expect((await second.login("test@example.com", "my-test-password"))?.id).toBe(user.id);
  });
  it("rejects duplicate accounts even with concurrent registration", async () => {
    const store = makeStore();
    const results = await Promise.allSettled([store.register("test@example.com", "password123"), store.register("test@example.com", "password123")]);
    expect(results.filter(r => r.status === "fulfilled")).toHaveLength(1);
    expect(results.find(r => r.status === "rejected")).toMatchObject({ reason: expect.any(DuplicateEmailError) });
  });
  it("rejects invalid, expired, and revoked sessions", async () => {
    const store = makeStore();
    const user = await store.register("test@example.com", "password123");
    const token = store.createSession(user.id);
    expect(store.getUser(token)?.id).toBe(user.id);
    expect(store.getUser("forged")).toBeNull();
    store.revokeSession(token);
    expect(store.getUser(token)).toBeNull();
    const expiring = store.createSession(user.id);
    vi.spyOn(Date, "now").mockReturnValue(Date.now() + SESSION_MS + 1);
    expect(store.getUser(expiring)).toBeNull();
  });
});
