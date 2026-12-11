/*
 * SPDX-FileCopyrightText: 2026 SUSE LLC
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */

import { Utils } from "utils/functions";
import Network from "utils/network";
import { click, render, screen, waitFor } from "utils/test-utils";

import AccountDeactivation from "./account-deactivation";

// Create the promise on call, so a rejection is not unhandled before the component uses it
const mockPost = (result: () => Promise<any>) =>
  jest.spyOn(Network, "post").mockImplementation(() => Utils.cancelable(result()));

describe("Account deactivation", () => {
  const originalLocation = window.location;

  beforeEach(() => {
    Object.defineProperty(window, "location", { value: { href: "" }, writable: true });
  });

  afterEach(() => {
    Object.defineProperty(window, "location", { value: originalLocation, writable: true });
    jest.restoreAllMocks();
  });

  test("renders the first step", () => {
    render(<AccountDeactivation productName="Uyuni" />);

    expect(screen.getByText("Account Deactivation")).not.toBeNull();
    expect(screen.getByText(/You may deactivate your Uyuni account below\./)).not.toBeNull();
    expect(screen.getByText("This will remove your ability to log into Uyuni.").tagName).toBe("STRONG");
    expect(screen.getByRole("button", { name: "Deactivate Account" })).not.toBeNull();
  });

  test("asks for confirmation without posting", async () => {
    const post = mockPost(() => Promise.resolve({ success: true }));
    render(<AccountDeactivation productName="Uyuni" />);

    await click(screen.getByRole("button", { name: "Deactivate Account" }));

    expect(screen.getByText("Are you sure you want to deactivate your account?")).not.toBeNull();
    expect(screen.getByText("will be unable to log back in").tagName).toBe("STRONG");
    expect(screen.getByRole("button", { name: "Deactivate Account" })).not.toBeNull();
    expect(post).not.toHaveBeenCalled();
  });

  test("posts the confirmation and logs out", async () => {
    const post = mockPost(() => Promise.resolve({ success: true }));
    render(<AccountDeactivation productName="Uyuni" />);

    await click(screen.getByRole("button", { name: "Deactivate Account" }));
    await click(screen.getByRole("button", { name: "Deactivate Account" }));

    await waitFor(() => expect(post).toHaveBeenCalled());
    expect(post.mock.calls[0][0]).toBe("/rhn/manager/api/account/account-deactivation");
    await waitFor(() => expect(window.location.href).toBe("/rhn/Logout.do"));
  });

  test("shows the error and goes back to the first step", async () => {
    mockPost(() => Promise.reject(new Error("last org admin")));
    const showError = jest.spyOn(Network, "showResponseErrorToastr").mockImplementation(() => {});
    render(<AccountDeactivation productName="Uyuni" />);

    await click(screen.getByRole("button", { name: "Deactivate Account" }));
    await click(screen.getByRole("button", { name: "Deactivate Account" }));

    await waitFor(() => expect(showError).toHaveBeenCalled());
    await waitFor(() => expect(screen.getByText("Account Deactivation")).not.toBeNull());
    expect(window.location.href).toBe("");
  });
});
