import { DurableObject } from "cloudflare:workers";

export interface Env {
  ROOMS: DurableObjectNamespace<RoomHub>;
}

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Upgrade",
};

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);

    if (url.pathname === "/" || url.pathname === "/health") {
      return new Response(
        JSON.stringify({
          ok: true,
          service: "previa-app-relay",
          websocket: "GET /room/<CODE>?role=host|client",
        }),
        {
          status: 200,
          headers: { "Content-Type": "application/json", ...CORS_HEADERS },
        }
      );
    }

    const match = url.pathname.match(/^\/room\/([A-Za-z0-9]{3,12})$/);
    if (!match) {
      return new Response(JSON.stringify({ error: "Ruta no válida" }), {
        status: 404,
        headers: { "Content-Type": "application/json", ...CORS_HEADERS },
      });
    }

    const roomCode = match[1].toUpperCase();
    const id = env.ROOMS.idFromName(roomCode);
    const stub = env.ROOMS.get(id);
    return stub.fetch(request);
  },
};

export class RoomHub extends DurableObject<Env> {
  async fetch(request: Request): Promise<Response> {
    const upgradeHeader = request.headers.get("Upgrade");
    if (!upgradeHeader || upgradeHeader.toLowerCase() !== "websocket") {
      return new Response("Se requiere conexión WebSocket", { status: 426 });
    }

    const url = new URL(request.url);
    const role = (url.searchParams.get("role") || "client").toLowerCase();
    const roomCode = url.pathname.split("/").pop()?.toUpperCase() || "";

    const pair = new WebSocketPair();
    const [clientSocket, serverSocket] = Object.values(pair);

    if (role === "host") {
      // Si había un host anterior colgado, cerrarlo limpiamente
      for (const oldHost of this.ctx.getWebSockets("role:host")) {
        try {
          oldHost.close(1000, "Host replaced");
        } catch {
          // ignore
        }
      }

      this.ctx.acceptWebSocket(serverSocket, ["role:host", `room:${roomCode}`]);
      this.safeSend(serverSocket, {
        type: "_RELAY_HOST_READY",
        roomCode,
      });
    } else {
      const hosts = this.ctx.getWebSockets("role:host");
      if (hosts.length === 0) {
        // Aceptar brevemente para enviar error claro al cliente y cerrar
        serverSocket.accept();
        this.safeSend(serverSocket, {
          type: "_RELAY_ERROR",
          reason: `La sala ${roomCode} no existe o el anfitrión ya la cerró.`,
        });
        try {
          serverSocket.close(4004, "Room not found");
        } catch {
          // ignore
        }
        return new Response(null, { status: 101, webSocket: clientSocket });
      }

      const clientId = "on-" + crypto.randomUUID().slice(0, 6);
      this.ctx.acceptWebSocket(serverSocket, ["role:client", `cid:${clientId}`, `room:${roomCode}`]);

      this.safeSend(serverSocket, {
        type: "_RELAY_CONNECTED",
        clientId,
        roomCode,
      });

      for (const hostWs of hosts) {
        this.safeSend(hostWs, {
          type: "_RELAY_CLIENT_CONNECTED",
          clientId,
        });
      }
    }

    return new Response(null, { status: 101, webSocket: clientSocket });
  }

  async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    const raw = typeof message === "string" ? message : new TextDecoder().decode(message);
    if (!raw.trim()) return;

    let data: Record<string, unknown>;
    try {
      data = JSON.parse(raw);
    } catch {
      return;
    }

    if (data.type === "PING") {
      this.safeSend(ws, { type: "PONG" });
      return;
    }

    const tags = this.ctx.getTags(ws);
    const isHost = tags.includes("role:host");

    if (isHost) {
      const msgType = String(data.type || "");
      if (msgType === "_RELAY_BROADCAST") {
        const payload = data.payload;
        if (payload == null) return;
        const encoded = typeof payload === "string" ? payload : JSON.stringify(payload);
        for (const clientWs of this.ctx.getWebSockets("role:client")) {
          this.safeSendRaw(clientWs, encoded);
        }
      } else if (msgType === "_RELAY_TO_CLIENT") {
        const targetId = String(data.clientId || "");
        const payload = data.payload;
        if (!targetId || payload == null) return;
        const encoded = typeof payload === "string" ? payload : JSON.stringify(payload);
        for (const clientWs of this.ctx.getWebSockets(`cid:${targetId}`)) {
          this.safeSendRaw(clientWs, encoded);
        }
      } else if (msgType === "_RELAY_KICK_CLIENT") {
        const targetId = String(data.clientId || "");
        if (!targetId) return;
        for (const clientWs of this.ctx.getWebSockets(`cid:${targetId}`)) {
          try {
            clientWs.close(4001, "Kicked by host");
          } catch {
            // ignore
          }
        }
      }
      return;
    }

    // Mensaje desde un cliente hacia el host
    const cidTag = tags.find((t) => t.startsWith("cid:"));
    const clientId = cidTag ? cidTag.slice(4) : "";
    if (!clientId) return;

    const hosts = this.ctx.getWebSockets("role:host");
    if (hosts.length === 0) {
      this.safeSend(ws, {
        type: "_RELAY_HOST_CLOSED",
        reason: "El anfitrión se desconectó.",
      });
      try {
        ws.close(1000, "Host disconnected");
      } catch {
        // ignore
      }
      return;
    }

    const envelope = JSON.stringify({
      type: "_RELAY_FROM_CLIENT",
      clientId,
      payload: data,
    });
    for (const hostWs of hosts) {
      this.safeSendRaw(hostWs, envelope);
    }
  }

  async webSocketClose(ws: WebSocket): Promise<void> {
    this.handleDisconnect(ws);
  }

  async webSocketError(ws: WebSocket): Promise<void> {
    this.handleDisconnect(ws);
  }

  private handleDisconnect(ws: WebSocket): void {
    const tags = this.ctx.getTags(ws);
    if (tags.includes("role:host")) {
      // Solo cerrar clientes si no quedó otro host activo
      const remainingHosts = this.ctx.getWebSockets("role:host").filter((h) => h !== ws);
      if (remainingHosts.length === 0) {
        for (const clientWs of this.ctx.getWebSockets("role:client")) {
          this.safeSend(clientWs, {
            type: "_RELAY_HOST_CLOSED",
            reason: "El anfitrión cerró la sala.",
          });
          try {
            clientWs.close(1000, "Host closed room");
          } catch {
            // ignore
          }
        }
      }
      return;
    }

    const cidTag = tags.find((t) => t.startsWith("cid:"));
    const clientId = cidTag ? cidTag.slice(4) : "";
    if (!clientId) return;

    for (const hostWs of this.ctx.getWebSockets("role:host")) {
      this.safeSend(hostWs, {
        type: "_RELAY_CLIENT_DISCONNECTED",
        clientId,
      });
    }
  }

  private safeSend(ws: WebSocket, obj: unknown): void {
    this.safeSendRaw(ws, JSON.stringify(obj));
  }

  private safeSendRaw(ws: WebSocket, raw: string): void {
    try {
      ws.send(raw);
    } catch {
      // socket already closed
    }
  }
}
