/*
 * SPDX-FileCopyrightText: 2026 SUSE LLC
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */

import { showErrorToastr, showSuccessToastr } from "components/toastr/toastr";

import { Utils } from "utils/functions";
import Network from "utils/network";
import { click, render, screen, waitFor } from "utils/test-utils";

import SystemOverview from "./system-overview";
import { SystemOverviewData } from "./system-overview.types";

jest.mock("components/toastr/toastr", () => ({
  ...jest.requireActual("components/toastr/toastr"),
  showSuccessToastr: jest.fn(),
  showErrorToastr: jest.fn(),
}));

const overview = (changes: Partial<SystemOverviewData> = {}): SystemOverviewData => ({
  sid: 1000010000,
  name: "sles-minion",
  status: {
    unentitled: false,
    inactive: false,
    criticalErrataCount: 2,
    nonCriticalErrataCount: 1,
    upgradablePackagesCount: 5,
    securityAdvisoryType: "Security Advisory",
    nonCriticalType: "Non-Critical",
    showUpdates: true,
    rebootRequired: false,
    rebootActionId: null,
  },
  info: {
    hostname: "sles-minion.example.org",
    proxy: false,
    sshPort: 22,
    showNetwork: true,
    ipAddress: "192.168.1.10",
    ip6Address: null,
    minionId: "sles-minion.example.org",
    virtualization: null,
    runningKernel: "6.4.0",
    livePatchingAvailable: false,
    kernelLiveVersion: null,
    payg: false,
    installedProducts: ["SUSE Linux Enterprise Server 15 SP6"],
    showProducts: true,
    showLock: true,
    lock: null,
  },
  channels: {
    base: { id: 1, name: "base-channel" },
    children: [{ id: 2, name: "child-channel" }],
  },
  events: {
    lastCheckin: "2026-12-01T10:00:00.000Z",
    created: "2026-11-01T10:00:00.000Z",
    showCreated: true,
    lastBoot: "2026-11-30T10:00:00.000Z",
    canScheduleReboot: true,
    showOsa: false,
    pushClient: null,
    showApplet: false,
    appletActivated: false,
  },
  properties: {
    entitlements: ["Foreign", "Salt"],
    showNotifications: true,
    notifications: ["Daily Summary"],
    showErrataUpdate: true,
    contactMethod: "Default",
    autoUpdate: true,
    maintenanceSchedule: { id: 7, name: "weekend" },
    descriptionLines: ["first line", "second line"],
    location: null,
  },
  paygByosWithoutScc: false,
  ...changes,
});

// Create the promise on call, so a rejection is not unhandled before the component uses it
const mockPost = (result: () => Promise<any>) =>
  jest.spyOn(Network, "post").mockImplementation(() => Utils.cancelable(result()));

const mockOperation = (data: SystemOverviewData, changed = true, actionId: number | null = null) =>
  mockPost(() => Promise.resolve({ success: true, data: { overview: data, changed, actionId } }));

describe("System overview", () => {
  afterEach(() => {
    jest.restoreAllMocks();
    jest.clearAllMocks();
  });

  test("renders the status with the update links", () => {
    render(<SystemOverview overview={overview()} messages={[]} />);

    expect(screen.getByText("System Status")).not.toBeNull();
    expect(screen.getByText("Critical:").closest("a")?.getAttribute("href")).toBe(
      "/rhn/systems/details/ErrataList.do?sid=1000010000&type=Security%20Advisory"
    );
    expect(screen.getByText("Non-Critical:").closest("a")?.getAttribute("href")).toContain("type=Non-Critical");
    expect(screen.getByText("Packages:").closest("a")?.getAttribute("href")).toBe(
      "/rhn/systems/details/packages/UpgradableList.do?sid=1000010000"
    );
  });

  test("shows the system as up to date and hides the status panel for a foreign proxy", () => {
    const { rerender } = render(
      <SystemOverview
        overview={overview({
          status: {
            ...overview().status!,
            criticalErrataCount: 0,
            nonCriticalErrataCount: 0,
            upgradablePackagesCount: 0,
          },
        })}
        messages={[]}
      />
    );
    expect(screen.getByText("System is up to date")).not.toBeNull();

    rerender(<SystemOverview overview={overview({ status: null })} messages={[]} />);
    expect(screen.queryByText("System Status")).toBeNull();
  });

  test("shows the unentitled and inactive states", () => {
    const { rerender } = render(
      <SystemOverview overview={overview({ status: { ...overview().status!, unentitled: true } })} messages={[]} />
    );
    expect(screen.getByText("System not assigned to a system type")).not.toBeNull();
    expect(screen.getByText("add it here").getAttribute("href")).toBe("/rhn/systems/details/Edit.do?sid=1000010000");

    rerender(
      <SystemOverview overview={overview({ status: { ...overview().status!, inactive: true } })} messages={[]} />
    );
    expect(screen.getByText(/System not checking in with/)).not.toBeNull();
  });

  test("shows the reboot links", () => {
    const { rerender } = render(
      <SystemOverview overview={overview({ status: { ...overview().status!, rebootRequired: true } })} messages={[]} />
    );
    expect(screen.getByText("The system requires a reboot")).not.toBeNull();

    rerender(
      <SystemOverview
        overview={overview({ status: { ...overview().status!, rebootRequired: true, rebootActionId: 55 } })}
        messages={[]}
      />
    );
    expect(screen.getByText("System reboot scheduled")).not.toBeNull();
    expect(screen.getByText("System Reboot Action").getAttribute("href")).toBe(
      "/rhn/systems/details/history/Event.do?sid=1000010000&aid=55"
    );
  });

  test("renders the system info, channels and properties", () => {
    render(<SystemOverview overview={overview()} messages={[]} />);

    expect(screen.getByText("sles-minion.example.org", { selector: "td" })).not.toBeNull();
    expect(screen.getByText("192.168.1.10")).not.toBeNull();
    expect(screen.getByText("IPv6 Address:").nextElementSibling?.textContent).toBe("unknown");
    expect(screen.getByText("SUSE Linux Enterprise Server 15 SP6")).not.toBeNull();
    expect(screen.getByText("base-channel").getAttribute("href")).toBe("/rhn/manager/channels/details?cid=1");
    expect(screen.getByText("child-channel")).not.toBeNull();
    expect(screen.getByText("weekend").getAttribute("href")).toBe(
      "/rhn/manager/schedule/maintenance/schedules#/details/7"
    );
    expect(screen.getByText("Auto Patch Update:").nextElementSibling?.textContent).toBe("Yes");
    expect(screen.getByText("Location:").nextElementSibling?.textContent).toBe("(none)");
    expect(screen.getByText("first line")).not.toBeNull();
  });

  test("hides the rows that need an entitlement or a proxy", () => {
    const data = overview();
    render(
      <SystemOverview
        overview={overview({
          channels: null,
          info: { ...data.info, showNetwork: false, showProducts: false, minionId: "" },
          events: { ...data.events, showCreated: false },
          properties: { ...data.properties, showNotifications: false, showErrataUpdate: false },
        })}
        messages={[]}
      />
    );

    expect(screen.queryByText("IP Address:")).toBeNull();
    expect(screen.queryByText("Installed Products:")).toBeNull();
    expect(screen.queryByText("Subscribed Channels")).toBeNull();
    expect(screen.queryByText("Registered:")).toBeNull();
    expect(screen.queryByText("Notifications:")).toBeNull();
    expect(screen.queryByText("Contact Method:")).toBeNull();
    expect(screen.queryByText("SSH Port:")).toBeNull();
  });

  test("shows the virtualization rows of a guest", () => {
    const data = overview();
    render(
      <SystemOverview
        overview={overview({
          info: {
            ...data.info,
            virtualization: { type: "KVM", host: { id: 99, name: "kvm-host" }, uuid: "abc" },
          },
        })}
        messages={[]}
      />
    );

    expect(screen.getByText("KVM")).not.toBeNull();
    expect(screen.getByText("kvm-host").getAttribute("href")).toBe("/rhn/manager/systems/details/overview?sid=99");
    expect(screen.getByText("abc")).not.toBeNull();
  });

  test("shows the Struts messages as toastrs", () => {
    render(
      <SystemOverview
        overview={overview()}
        messages={[
          { error: false, text: "System added to the System Set Manager." },
          { error: true, text: "Something <strong>failed</strong>" },
        ]}
      />
    );

    expect(showSuccessToastr).toHaveBeenCalledTimes(1);
    expect(showErrorToastr).toHaveBeenCalledTimes(1);
  });

  test("shows the PAYG error", () => {
    render(<SystemOverview overview={overview({ paygByosWithoutScc: true })} messages={[]} />);

    expect(showErrorToastr).toHaveBeenCalledTimes(1);
  });

  test("locks the system and refreshes the page data", async () => {
    const locked = overview();
    locked.info = { ...locked.info, lock: { locker: "admin", reason: "Manually locked" } };
    const post = mockOperation(locked, true, null);
    render(<SystemOverview overview={overview()} messages={[]} />);

    await click(screen.getByText("Lock system"));

    await waitFor(() => expect(post).toHaveBeenCalled());
    expect(post.mock.calls[0][0]).toBe("/rhn/manager/api/systems/details/overview");
    expect(post.mock.calls[0][1]).toEqual({ sid: 1000010000, operation: "lock" });
    await waitFor(() => expect(screen.getByText("Unlock system")).not.toBeNull());
    expect(showSuccessToastr).toHaveBeenCalledTimes(1);
  });

  test("does not show a message when the lock state did not change", async () => {
    mockOperation(overview(), false, null);
    render(<SystemOverview overview={overview()} messages={[]} />);

    await click(screen.getByText("Lock system"));

    await waitFor(() => expect(screen.getByText("Lock system")).not.toBeNull());
    expect(showSuccessToastr).not.toHaveBeenCalled();
  });

  test("unlocks a locked system", async () => {
    const locked = overview();
    locked.info = { ...locked.info, lock: { locker: "admin", reason: "Manually locked" } };
    const post = mockOperation(overview(), true, null);
    render(<SystemOverview overview={locked} messages={[]} />);

    expect(screen.getByText(/admin: Manually locked/)).not.toBeNull();
    await click(screen.getByText("Unlock system"));

    await waitFor(() => expect(post.mock.calls[0][1]).toEqual({ sid: 1000010000, operation: "unlock" }));
  });

  test("pings the system and activates the applet", async () => {
    const data = overview();
    const withOsa = overview({
      events: {
        ...data.events,
        showOsa: true,
        pushClient: { state: "online", lastMessageTime: null, lastPingTime: null },
        showApplet: true,
      },
    });
    const post = mockOperation(withOsa, true, 12);
    render(<SystemOverview overview={withOsa} messages={[]} />);

    await click(screen.getByText("Ping System"));
    await waitFor(() => expect(post).toHaveBeenCalledTimes(1));
    expect(post.mock.calls[0][1]).toEqual({ sid: 1000010000, operation: "ping" });

    await click(screen.getByText(/^Activate rhn-applet/));
    await waitFor(() => expect(post).toHaveBeenCalledTimes(2));
    expect(post.mock.calls[1][1]).toEqual({ sid: 1000010000, operation: "applet" });
  });

  test("shows the error of a failed operation", async () => {
    mockPost(() => Promise.reject(new Error("forbidden")));
    const showError = jest.spyOn(Network, "showResponseErrorToastr").mockImplementation(() => {});
    render(<SystemOverview overview={overview()} messages={[]} />);

    await click(screen.getByText("Lock system"));

    await waitFor(() => expect(showError).toHaveBeenCalled());
    expect(showSuccessToastr).not.toHaveBeenCalled();
  });
});
