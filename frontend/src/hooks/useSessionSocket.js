import { useEffect, useState } from "react";
import { Client } from "@stomp/stompjs";
import { getAccessToken } from "../api/client";

export function useSessionSocket(sessionId, enabled, onEvent) {
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    if (!enabled || !sessionId) return;
    const token = getAccessToken();
    if (!token) return;

    const proto = window.location.protocol === "https:" ? "wss:" : "ws:";
    const explicitWs = import.meta.env.VITE_WS_URL?.trim().replace(/\/+$/, "");
    const brokerURL = explicitWs || `${proto}//${window.location.host}/ws`;

    const client = new Client({
      brokerURL,
      connectHeaders: {
        Authorization: `Bearer ${token}`
      },
      reconnectDelay: 5000,
      onConnect: () => {
        setConnected(true);
        client.subscribe(`/topic/sessions/${sessionId}`, (message) => {
          try {
            const payload = JSON.parse(message.body);
            onEvent(payload);
          } catch {
            // ignore malformed frame
          }
        });
      },
      onDisconnect: () => setConnected(false),
      onStompError: () => setConnected(false)
    });

    client.activate();
    return () => {
      setConnected(false);
      client.deactivate();
    };
  }, [sessionId, enabled, onEvent]);

  return connected;
}
