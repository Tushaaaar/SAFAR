export const PERSONA_DEFINITIONS = {
  TOURIST: {
    persona: 'TOURIST',
    theme: 'TOURIST',
    workspaceTitle: 'Meghalaya Highland Sovereign Travel Pass',
    workspaceSubtitle: 'Escrow-Protected Stays, Monitored Corridor Cabs & 1-Tap Police Safety Shield',
    homeRoute: '/tourist/explore',
    defaultVerifyAction: null,
    allowedListingCategories: [],
    allowedRoutes: [
      { to: '/tourist/explore', label: 'Highland Pass & Marketplace', badge: 'ESCROW' },
    ],
  },
  BOOTH: {
    persona: 'BOOTH',
    theme: 'BOOTH',
    workspaceTitle: 'Border & Airport Digital ID Kiosk',
    workspaceSubtitle: 'AES-256-GCM Encrypted KYC Intake · Blind-Index Deduplication · Blockchain Outbox',
    homeRoute: '/safety/booth',
    defaultVerifyAction: null,
    allowedListingCategories: [],
    allowedRoutes: [
      { to: '/safety/booth', label: 'Digital Pass Intake & Registry', badge: 'KIOSK' },
    ],
  },
  POLICE: {
    persona: 'POLICE',
    theme: 'POLICE',
    workspaceTitle: 'Meghalaya Police Tactical & State Revenue Command',
    workspaceSubtitle: 'Real-Time STOMP Dispatch · Voice Coercion Shield · Blockchain Tamper & Escrow Ledger',
    homeRoute: '/safety/map',
    defaultVerifyAction: null,
    allowedListingCategories: [],
    allowedRoutes: [
      { to: '/safety/map', label: 'Tactical Command Map', badge: 'LIVE' },
      { to: '/safety/incidents', label: 'Incident Dossiers & Geofences', badge: null },
      { to: '/safety/audit', label: 'On-Chain Tamper & AI Score', badge: 'P16' },
      { to: '/safety/revenue', label: 'State Escrow & Revenue Ledger', badge: 'INR' },
    ],
  },
  HOTEL: {
    persona: 'HOTEL',
    theme: 'HOTEL',
    workspaceTitle: 'Heritage Homestay Reception Desk',
    workspaceSubtitle: 'Zero-PII Guest Check-In · Statutory FRRO Form III · Homestay & Guided Tour Escrow',
    homeRoute: '/operator/verify',
    defaultVerifyAction: 'HOTEL_CHECKIN',
    allowedListingCategories: ['HOTEL', 'TOUR'],
    allowedRoutes: [
      { to: '/operator/verify', label: 'Guest QR Check-In', badge: 'ZERO-PII' },
      { to: '/operator/listings', label: 'Stays & Guided Tours', badge: null },
      { to: '/operator/payouts', label: 'Escrow Settlements', badge: null },
    ],
  },
  CAB: {
    persona: 'CAB',
    theme: 'CAB',
    workspaceTitle: 'Corridor Safe Cab Dispatch Console',
    workspaceSubtitle: 'PostGIS Route Assignment · Passenger Boarding QR · Hill Corridor Telemetry & Fleet Escrow',
    homeRoute: '/operator/trips',
    defaultVerifyAction: 'CAB_BOARDING',
    allowedListingCategories: ['CAB'],
    allowedRoutes: [
      { to: '/operator/trips', label: 'Corridor Dispatch & GPS', badge: 'POSTGIS' },
      { to: '/operator/verify', label: 'Passenger Boarding QR', badge: null },
      { to: '/operator/listings', label: 'Cab Route Tariffs', badge: null },
      { to: '/operator/payouts', label: 'Fleet Escrow Payouts', badge: null },
    ],
  },
  BIKE: {
    persona: 'BIKE',
    theme: 'BIKE',
    workspaceTitle: 'Adventure Bike Dual-Factor Rental Desk',
    workspaceSubtitle: '2-Step Anti-Fraud Handover: Zero-PII QR Check + 6-Digit Tourist Inspection OTP',
    homeRoute: '/operator/verify',
    defaultVerifyAction: 'BIKE_RENTAL',
    allowedListingCategories: ['BIKE'],
    allowedRoutes: [
      { to: '/operator/verify', label: '2-Step QR + OTP Handover', badge: '6-DIGIT OTP' },
      { to: '/operator/listings', label: 'Rental Fleet Tariffs', badge: null },
      { to: '/operator/payouts', label: 'Rental Escrow Payouts', badge: null },
    ],
  },
};

export function resolvePersonaKey(user) {
  if (!user || !user.role) return 'PUBLIC';
  const role = String(user.role).toUpperCase();
  const sub = user.subRole ? String(user.subRole).toUpperCase() : '';

  if (role === 'TOURIST') return 'TOURIST';
  if (role === 'SAFETY') return sub === 'BOOTH' ? 'BOOTH' : 'POLICE';
  if (role === 'OPERATOR') {
    if (sub === 'CAB') return 'CAB';
    if (sub === 'BIKE') return 'BIKE';
    return 'HOTEL';
  }
  return 'PUBLIC';
}

export function resolveHomeRouteForUser(user) {
  const key = resolvePersonaKey(user);
  return PERSONA_DEFINITIONS[key]?.homeRoute || '/login';
}

export function getFallbackWorkspaceForUser(user) {
  const key = resolvePersonaKey(user);
  const def = PERSONA_DEFINITIONS[key];
  if (!def) return null;
  return {
    ...def,
    organization: null,
    metrics: {},
  };
}

export function isPersonaAllowedOnRoute(user, pathname = '') {
  const key = resolvePersonaKey(user);
  if (key === 'PUBLIC') return pathname === '/login';
  if (key === 'TOURIST') return pathname.startsWith('/tourist/');
  if (key === 'BOOTH') return pathname.startsWith('/safety/booth');
  if (key === 'POLICE') {
    return (
      pathname.startsWith('/safety/map') ||
      pathname.startsWith('/safety/incidents') ||
      pathname.startsWith('/safety/audit') ||
      pathname.startsWith('/safety/revenue')
    );
  }
  if (key === 'HOTEL') {
    return (
      pathname.startsWith('/operator/verify') ||
      pathname.startsWith('/operator/form3/') ||
      pathname.startsWith('/operator/listings') ||
      pathname.startsWith('/operator/payouts')
    );
  }
  if (key === 'CAB') {
    return (
      pathname.startsWith('/operator/trips') ||
      pathname.startsWith('/operator/verify') ||
      pathname.startsWith('/operator/listings') ||
      pathname.startsWith('/operator/payouts')
    );
  }
  if (key === 'BIKE') {
    return (
      pathname.startsWith('/operator/verify') ||
      pathname.startsWith('/operator/listings') ||
      pathname.startsWith('/operator/payouts')
    );
  }
  return false;
}
