/*
 * SPDX-FileCopyrightText: 2026 SUSE LLC
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */

import SpaRenderer from "core/spa/spa-renderer";

import SystemOverview from "./system-overview";
import { PageMessage, SystemOverviewData } from "./system-overview.types";

export const renderer = (id: string, overview: SystemOverviewData, messages: PageMessage[]) => {
  SpaRenderer.renderNavigationReact(
    <SystemOverview overview={overview} messages={messages} />,
    document.getElementById(id)
  );
};
