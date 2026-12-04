/*
 * SPDX-FileCopyrightText: 2026 SUSE LLC
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */

export type SystemLink = {
  id: number;
  name: string;
};

export type SystemStatus = {
  unentitled: boolean;
  inactive: boolean;
  criticalErrataCount: number;
  nonCriticalErrataCount: number;
  upgradablePackagesCount: number;
  securityAdvisoryType: string;
  nonCriticalType: string;
  showUpdates: boolean;
  rebootRequired: boolean;
  rebootActionId: number | null;
};

export type SystemVirtualization = {
  type: string;
  host: SystemLink | null;
  uuid: string | null;
};

export type SystemInfo = {
  hostname: string | null;
  proxy: boolean;
  sshPort: number;
  showNetwork: boolean;
  ipAddress: string | null;
  ip6Address: string | null;
  minionId: string;
  virtualization: SystemVirtualization | null;
  runningKernel: string | null;
  livePatchingAvailable: boolean;
  kernelLiveVersion: string | null;
  payg: boolean;
  installedProducts: string[] | null;
  showProducts: boolean;
  showLock: boolean;
  lock: { locker: string; reason: string } | null;
};

export type SystemChannels = {
  base: SystemLink | null;
  children: SystemLink[];
};

export type SystemPushClient = {
  state: string;
  lastMessageTime: string | null;
  lastPingTime: string | null;
};

export type SystemEvents = {
  lastCheckin: string | null;
  created: string | null;
  showCreated: boolean;
  lastBoot: string | null;
  canScheduleReboot: boolean;
  showOsa: boolean;
  pushClient: SystemPushClient | null;
  showApplet: boolean;
  appletActivated: boolean;
};

export type SystemLocation = {
  room: string | null;
  rack: string | null;
  building: string | null;
  address1: string | null;
  address2: string | null;
  city: string | null;
  state: string | null;
  country: string | null;
};

export type SystemProperties = {
  entitlements: string[];
  showNotifications: boolean;
  notifications: string[];
  showErrataUpdate: boolean;
  contactMethod: string | null;
  autoUpdate: boolean;
  maintenanceSchedule: SystemLink | null;
  descriptionLines: string[];
  location: SystemLocation | null;
};

export type SystemOverviewData = {
  sid: number;
  name: string;
  status: SystemStatus | null;
  info: SystemInfo;
  channels: SystemChannels | null;
  events: SystemEvents;
  properties: SystemProperties;
  paygByosWithoutScc: boolean;
};

/** A message left by a Struts action that redirected to the page */
export type PageMessage = {
  error: boolean;
  text: string;
};

export type SystemOperation = "lock" | "unlock" | "ping" | "applet";

export type OperationResult = {
  overview: SystemOverviewData;
  changed: boolean;
  actionId: number | null;
};
