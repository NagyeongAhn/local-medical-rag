import { createRequire } from "node:module";
// Load the native module directly; older test runners do not recognize node:sqlite.
const { DatabaseSync } = createRequire(import.meta.url)("node:sqlite") as typeof import("node:sqlite");
import { mkdirSync } from "node:fs";
import path from "node:path";
import { randomBytes, scrypt, timingSafeEqual, createHash } from "node:crypto";
import type { User } from "../../drizzle/schema";

export const SESSION_MS = 7 * 24 * 60 * 60 * 1000;
const hashToken = (token: string) => createHash("sha256").update(token).digest("hex");
const derive = (password: string, salt: string) => new Promise<Buffer>((resolve, reject) => {
  scrypt(password, salt, 64, { N: 32768, r: 8, p: 1, maxmem: 64 * 1024 * 1024 }, (error, key) => {
    if (error) reject(error); else resolve(key);
  });
});
type Account = { id: number; email: string; password_hash: string; created_at: number };
export class DuplicateEmailError extends Error {}

// A persistent local account store; no external OAuth or database service required.
export class AuthStore {
  private db: InstanceType<typeof DatabaseSync>;
  constructor(filename: string) {
    if (filename !== ":memory:") mkdirSync(path.dirname(filename), { recursive: true, mode: 0o700 });
    this.db = new DatabaseSync(filename);
    this.db.exec(`
      PRAGMA journal_mode = WAL;
      PRAGMA foreign_keys = ON;
      PRAGMA busy_timeout = 5000;
      CREATE TABLE IF NOT EXISTS accounts (
        id INTEGER PRIMARY KEY, email TEXT NOT NULL UNIQUE,
        password_hash TEXT NOT NULL, created_at INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS sessions (
        token_hash TEXT PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
        expires_at INTEGER NOT NULL
      );
    `);
  }
  private publicUser(row: Account): User {
    return { id: row.id, openId: `email:${row.id}`, email: row.email,
      name: row.email.split("@")[0], loginMethod: "email", role: "user",
      createdAt: new Date(row.created_at), updatedAt: new Date(row.created_at), lastSignedIn: new Date() };
  }
  async register(email: string, password: string) {
    const salt = randomBytes(16).toString("hex");
    const hash = `${salt}:${(await derive(password, salt)).toString("hex")}`;
    try {
      const result = this.db.prepare("INSERT INTO accounts (email, password_hash, created_at) VALUES (?, ?, ?)")
        .run(email, hash, Date.now());
      return this.publicUser(this.db.prepare("SELECT * FROM accounts WHERE id = ?").get(result.lastInsertRowid) as Account);
    } catch (error) {
      if (this.db.prepare("SELECT id FROM accounts WHERE email = ?").get(email)) throw new DuplicateEmailError();
      throw error;
    }
  }
  async login(email: string, password: string) {
    const row = this.db.prepare("SELECT * FROM accounts WHERE email = ?").get(email) as Account | undefined;
    // Hash even for unknown accounts to avoid an immediate timing distinction.
    const [salt, expected] = row?.password_hash.split(":") ?? ["0".repeat(32), "0".repeat(128)];
    const actual = await derive(password, salt);
    if (!timingSafeEqual(actual, Buffer.from(expected, "hex")) || !row) return null;
    return this.publicUser(row);
  }
  createSession(userId: number) {
    this.db.prepare("DELETE FROM sessions WHERE expires_at <= ?").run(Date.now());
    const token = randomBytes(32).toString("hex");
    this.db.prepare("INSERT INTO sessions VALUES (?, ?, ?)").run(hashToken(token), userId, Date.now() + SESSION_MS);
    return token;
  }
  getUser(token?: string) {
    if (!token || !/^[a-f0-9]{64}$/.test(token)) return null;
    const row = this.db.prepare(`SELECT accounts.* FROM accounts JOIN sessions ON accounts.id = sessions.user_id
      WHERE sessions.token_hash = ? AND sessions.expires_at > ?`).get(hashToken(token), Date.now()) as Account | undefined;
    return row ? this.publicUser(row) : null;
  }
  revokeSession(token?: string) {
    if (token) this.db.prepare("DELETE FROM sessions WHERE token_hash = ?").run(hashToken(token));
  }
  close() { this.db.close(); }
}
let store: AuthStore | undefined;
export function getAuthStore() {
  return store ??= new AuthStore(process.env.AUTH_DB_PATH || path.resolve(".data/auth.sqlite"));
}
