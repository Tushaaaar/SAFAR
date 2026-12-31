import { Client } from '@stomp/stompjs';
import { readAuthToken } from './axiosClient';

export const SAFETY_ALERTS_TOPIC = '/topic/safety/alerts';

export function resolveWsBrokerUrl() {
  if (import.meta.env.VITE_WS_URL) {
    return String(import.meta.env.VITE_WS_URL).replace(/^http/, 'ws');
  }
  if (import.meta.env.VITE_API_BASE_URL) {
    return `${String(import.meta.env.VITE_API_BASE_URL).replace(/\/$/, '').replace(/^http/, 'ws')}/ws`;
  }
  if (typeof window !== 'undefined' && window.location) {
    const wsProto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${wsProto}//${window.location.host}/ws`;
  }
  return 'ws://localhost/ws';
}

export function createSafetyStompClient({ onAlert, onStatusChange } = {}) {
  const token = readAuthToken();
  const hasJwt = token && token !== 'cookie-session';
  const client = new Client({
    brokerURL: resolveWsBrokerUrl(),
    reconnectDelay: 3000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    connectHeaders: hasJwt ? { Authorization: `Bearer ${token}` } : {},
    onConnect: () => {
      onStatusChange?.('LIVE');
      client.subscribe(SAFETY_ALERTS_TOPIC, (message) => {
        try {
          const parsed = JSON.parse(message.body);
          onAlert?.(parsed);
        } catch {
          // Ignore malformed frame
        }
      });
    },
    onStompError: () => {
      onStatusChange?.('RECONNECTING');
    },
    onWebSocketClose: () => {
      onStatusChange?.('RECONNECTING');
    },
  });

  client.activate();
  return client;
}
