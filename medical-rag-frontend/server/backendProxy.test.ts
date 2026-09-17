import express from "express";
import http from "node:http";
import type { AddressInfo } from "node:net";
import { afterEach, describe, expect, it } from "vitest";
import { registerBackendProxy } from "./backendProxy";

const servers: http.Server[] = [];
async function listen(server: http.Server) {
  servers.push(server);
  await new Promise<void>(resolve => server.listen(0, "127.0.0.1", resolve));
  return "http://127.0.0.1:" + (server.address() as AddressInfo).port;
}
afterEach(async () => {
  await Promise.all(servers.splice(0).map(server => new Promise<void>(resolve => {
    server.closeAllConnections();
    server.close(() => resolve());
  })));
});
describe("Spring API streaming proxy", () => {
  it("forwards multipart, Authorization and query parameters unchanged", async () => {
    let received: { url?: string; authorization?: string; cookie?: string; contentType?: string; body?: string } = {};
    const backend = await listen(http.createServer((req, res) => {
      const chunks: Buffer[] = [];
      req.on("data", data => chunks.push(data));
      req.on("end", () => {
        received = { url: req.url, authorization: req.headers.authorization, cookie: req.headers.cookie, contentType: req.headers["content-type"], body: Buffer.concat(chunks).toString() };
        res.writeHead(201, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ id: "actual-document-id" }));
      });
    }));
    const app = express(); registerBackendProxy(app, backend);
    const frontend = await listen(http.createServer(app));
    const body = "--boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"test.pdf\"\r\n\r\n%PDF-binary\r\n--boundary--";
    const response = await fetch(frontend + "/api/backend/documents?test=1", {
      method: "POST", headers: { Authorization: "Bearer opaque-token", Cookie: "legacy=ignored", "Content-Type": "multipart/form-data; boundary=boundary" }, body,
    });
    expect(response.status).toBe(201);
    expect(await response.json()).toEqual({ id: "actual-document-id" });
    expect(received).toEqual({ url: "/api/documents?test=1", authorization: "Bearer opaque-token", cookie: undefined, contentType: "multipart/form-data; boundary=boundary", body });
  });
  it("preserves backend errors and an empty logout response", async () => {
    const backend = await listen(http.createServer((req, res) => {
      if (req.url === "/api/auth/logout") { res.writeHead(204); res.end(); return; }
      res.writeHead(401, { "Content-Type": "application/json" });
      res.end(JSON.stringify({ code: "INVALID_TOKEN" }));
    }));
    const app = express(); registerBackendProxy(app, backend);
    const frontend = await listen(http.createServer(app));
    const response = await fetch(frontend + "/api/backend/auth/me");
    expect(response.status).toBe(401);
    expect(await response.json()).toEqual({ code: "INVALID_TOKEN" });
    const logout = await fetch(frontend + "/api/backend/auth/logout", { method: "POST" });
    expect(logout.status).toBe(204);
    expect(await logout.text()).toBe("");
  });
});
