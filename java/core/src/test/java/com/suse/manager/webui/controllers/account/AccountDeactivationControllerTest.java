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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.redhat.rhn.common.conf.ConfigDefaults;
import com.redhat.rhn.common.localization.LocalizationService;
import com.redhat.rhn.domain.role.RoleFactory;
import com.redhat.rhn.testing.UserTestUtils;

import com.suse.manager.webui.controllers.BaseControllerTestCase;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import spark.ModelAndView;

public class AccountDeactivationControllerTest extends BaseControllerTestCase {

    private static final String VIEW_URL = "/manager/account/account-deactivation";
    private static final String API_URL = "/manager/api/account/account-deactivation";

    private AccountDeactivationController controller;

    @BeforeEach
    public void setUp() {
        controller = new AccountDeactivationController(new AccountDeactivationService());
    }

    private JsonObject deactivate() throws Exception {
        return JsonParser.parseString(controller.deactivate(getPostRequestWithCsrfAndBody(API_URL, "{}"),
                response, user)).getAsJsonObject();
    }

    @Test
    public void testShow() {
        ModelAndView view = controller.show(getRequestWithCsrf(VIEW_URL), response, user);

        assertEquals("controllers/account/templates/account-deactivation.jade", view.getViewName());
        String productName = JsonParser.parseString((String) ((Map<?, ?>) view.getModel()).get("productName"))
                .getAsString();
        assertEquals(ConfigDefaults.get().getProductName(), productName);
    }

    @Test
    public void testDeactivate() throws Exception {
        UserTestUtils.createUser("second-admin", user.getOrg().getId()).addPermanentRole(RoleFactory.ORG_ADMIN);

        JsonObject result = deactivate();

        assertTrue(result.get("success").getAsBoolean());
        assertTrue(user.isDisabled());
    }

    @Test
    public void testDeactivateLastOrgAdmin() throws Exception {

        JsonObject result = deactivate();

        assertFalse(result.get("success").getAsBoolean());
        assertEquals(400, response.status());
        assertEquals(LocalizationService.getInstance().getMessage("userdisable.error.onlyuser"),
                result.getAsJsonArray("messages").get(0).getAsString());
        assertFalse(user.isDisabled());
    }
}
