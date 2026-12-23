import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { TOKEN_STORAGE_KEY, USER_STORAGE_KEY } from './axiosClient.js';

export const WS_STATUS = Object.freeze({
  CONNECTING: 'CONNECTING',
  LIVE: 'LIVE',
  RECONNECTING: 'RECONNECTING',
  DISCONNECTED: 'DISCONNECTED',
});

export const TOPIC_INCIDENTS = '/topic/incidents';
export const TOPIC_ALERTS = '/topic/alerts';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/+$/, '');
const WS_ENDPOINT = `${API_BASE_URL}/ws`;

let stompClient = null;
let currentStatus = WS_STATUS.DISCONNECTED;
let manualDisconnect = false;
let disconnectTimer = null;
let activeSubscriptions = [];

const incidentListeners = new Set();
const alertListeners = new Set();
const statusListeners = new Set();
const errorListeners = new Set();
let subscriberCount = 0;

function readAuthToken() {
  const direct = localStorage.getItem(TOKEN_STORAGE_KEY);
  if (direct) return direct;
  try {
    const storedUser = JSON.parse(localStorage.getItem(USER_STORAGE_KEY) || 'null');
    return storedUser?.token || null;
  } catch {
    return null;
  }
}

function setStatus(nextStatus) {
  if (currentStatus === nextStatus) return;
  currentStatus = nextStatus;
  statusListeners.forEach((listener) => {
    try {
      listener(nextStatus);
    } catch {
      // Isolate listener errors
    }
  });
}

function clearSubscriptions() {
  activeSubscriptions.forEach((sub) => {
    try {
      sub.unsubscribe();
    } catch {
      // Ignore already-closed subscriptions
    }
  });
  activeSubscriptions = [];
}

function parseFrameBody(frame) {
  try {
    return JSON.parse(frame.body);
  } catch {
    return { raw: frame.body };
  }
}

function emitError(message) {
  errorListeners.forEach((listener) => {
    try {
      listener(message);
    } catch {
      // Isolate listener errors
    }
  });
}

function ensureClient() {
  if (stompClient) {
    return stompClient;
  }

  const token = readAuthToken();
  const client = new Client({
    webSocketFactory: () => new SockJS(WS_ENDPOINT),
    connectHeaders: token ? { Authorization: `Bearer ${token}` } : {},
    reconnectDelay: 4000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    onConnect: () => {
      clearSubscriptions();
      setStatus(WS_STATUS.LIVE);

      const incidentSub = client.subscribe(TOPIC_INCIDENTS, (frame) => {
        const payload = parseFrameBody(frame);
        incidentListeners.forEach((listener) => {
          try {
            listener(payload);
          } catch {
            // Isolate listener errors
          }
        });
      });

      const alertSub = client.subscribe(TOPIC_ALERTS, (frame) => {
        const payload = parseFrameBody(frame);
        alertListeners.forEach((listener) => {
          try {
            listener(payload);
          } catch {
            // Isolate listener errors
          }
        });
      });

      activeSubscriptions = [incidentSub, alertSub];
    },
    onStompError: (frame) => {
      emitError(frame?.headers?.message || 'STOMP broker error');
      if (!manualDisconnect) {
        setStatus(WS_STATUS.RECONNECTING);
      }
    },
    onWebSocketError: () => {
      emitError('WebSocket connection error');
      if (!manualDisconnect) {
        setStatus(WS_STATUS.RECONNECTING);
      }
    },
    onWebSocketClose: () => {
      clearSubscriptions();
      if (manualDisconnect) {
        setStatus(WS_STATUS.DISCONNECTED);
      } else {
        setStatus(WS_STATUS.RECONNECTING);
      }
    },
    onDisconnect: () => {
      clearSubscriptions();
      if (manualDisconnect) {
        setStatus(WS_STATUS.DISCONNECTED);
      }
    },
  });

  stompClient = client;
  return client;
}

export function connectWs() {
  if (disconnectTimer) {
    clearTimeout(disconnectTimer);
    disconnectTimer = null;
  }

  manualDisconnect = false;
  const client = ensureClient();

  if (client.active) {
    if (client.connected) {
      setStatus(WS_STATUS.LIVE);
    }
    return;
  }

  setStatus(WS_STATUS.CONNECTING);
  client.activate();
}

export function disconnectWs() {
  if (disconnectTimer) {
    clearTimeout(disconnectTimer);
    disconnectTimer = null;
  }

  manualDisconnect = true;
  clearSubscriptions();

  if (stompClient) {
    const clientToStop = stompClient;
    stompClient = null;
    try {
      clientToStop.deactivate();
    } catch {
      // Ignore deactivation errors
    }
  }
  setStatus(WS_STATUS.DISCONNECTED);
}

export function getWsStatus() {
  return currentStatus;
}

/**
 * Registers callbacks for STOMP incidents, alerts, status changes, and errors.
 * Automatically connects on first subscriber and disconnects cleanly when all
 * subscribers unmount (debounced slightly to survive React StrictMode remounts).
 */
export function subscribeWs({ onIncident, onAlert, onStatusChange, onError } = {}) {
  subscriberCount += 1;

  if (onIncident) incidentListeners.add(onIncident);
  if (onAlert) alertListeners.add(onAlert);
  if (onStatusChange) {
    statusListeners.add(onStatusChange);
    onStatusChange(currentStatus);
  }
  if (onError) errorListeners.add(onError);

  connectWs();

  return () => {
    if (onIncident) incidentListeners.delete(onIncident);
    if (onAlert) alertListeners.delete(onAlert);
    if (onStatusChange) statusListeners.delete(onStatusChange);
    if (onError) errorListeners.delete(onError);

    subscriberCount = Math.max(0, subscriberCount - 1);
    if (subscriberCount === 0) {
      disconnectTimer = setTimeout(() => {
        if (subscriberCount === 0) {
          disconnectWs();
        }
      }, 150);
    }
  };
}
