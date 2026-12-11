/*
 * Copyright (c) 2026 SUSE LLC
 *
 * This software is licensed to you under the GNU General Public License,
 * version 2 (GPLv2). There is NO WARRANTY for this software, express or
 * implied, including the implied warranties of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. You should have received a copy of GPLv2
 * along with this software; if not, see
 * http://www.gnu.org/licenses/old-licenses/gpl-2.0.txt.
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */
package com.suse.manager.webui.controllers.systems;

import com.google.gson.annotations.SerializedName;

/**
 * The body of the requests that change the state of a system from the System Overview page
 */
public class SystemOverviewRequest {

    /** The operations available on the page */
    public enum Operation {
        @SerializedName("lock")
        LOCK,
        @SerializedName("unlock")
        UNLOCK,
        @SerializedName("ping")
        PING,
        @SerializedName("applet")
        APPLET
    }

    private Long sid;
    private Operation operation;

    /**
     * @return the id of the system
     */
    public Long getSid() {
        return sid;
    }

    /**
     * @return the operation to run
     */
    public Operation getOperation() {
        return operation;
    }

    /**
     * @return true if the body has all the required fields
     */
    public boolean isValid() {
        return sid != null && operation != null;
    }
}
