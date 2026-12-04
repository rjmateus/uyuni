/*
 * SPDX-FileCopyrightText: 2026 SUSE LLC
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */

import SpaRenderer from "core/spa/spa-renderer";

import AccountDeactivation from "./account-deactivation";

export const renderer = (id: string, productName: string) => {
  SpaRenderer.renderNavigationReact(<AccountDeactivation productName={productName} />, document.getElementById(id));
};
