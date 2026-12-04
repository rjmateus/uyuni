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

package com.suse.manager.webui.controllers.account;

import com.redhat.rhn.common.localization.LocalizationService;
import com.redhat.rhn.common.security.user.StateChangeException;
import com.redhat.rhn.domain.user.User;
import com.redhat.rhn.manager.user.UserManager;

import java.util.List;

/**
 * Business logic of the Account Deactivation page
 */
public class AccountDeactivationService {

    /**
     * Deactivate the account of the given user
     * @param user the logged-in user, who deactivates their own account
     * @return the localized error messages, empty if the account was deactivated
     */
    public List<String> deactivate(User user) {
        try {
            UserManager.disableUser(user, user);
            return List.of();
        }
        catch (StateChangeException e) {
            return List.of(LocalizationService.getInstance().getMessage(e.getMessage()));
        }
    }
}
