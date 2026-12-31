// Defaults to false in production builds (vite build / AWS Amplify / Docker) and true in local vite dev unless overridden.
export const DEMO_MODE =
  String(import.meta.env.VITE_DEMO_MODE ?? (import.meta.env.DEV ? 'true' : 'false')).toLowerCase() === 'true';
