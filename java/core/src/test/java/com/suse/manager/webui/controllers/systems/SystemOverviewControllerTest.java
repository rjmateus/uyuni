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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.redhat.rhn.domain.errata.Errata;
import com.redhat.rhn.domain.errata.ErrataFactory;
import com.redhat.rhn.domain.errata.ErrataFactoryTest;
import com.redhat.rhn.domain.org.Org;
import com.redhat.rhn.domain.org.OrgFactory;
import com.redhat.rhn.domain.rhnpackage.Package;
import com.redhat.rhn.domain.rhnpackage.PackageTest;
import com.redhat.rhn.domain.server.MinionServer;
import com.redhat.rhn.domain.server.MinionServerFactoryTest;
import com.redhat.rhn.domain.server.Server;
import com.redhat.rhn.domain.server.ServerConstants;
import com.redhat.rhn.domain.server.ServerFactoryTest;
import com.redhat.rhn.domain.user.UserFactory;
import com.redhat.rhn.manager.errata.cache.ErrataCacheManager;
import com.redhat.rhn.manager.system.entitling.SystemEntitlementManager;
import com.redhat.rhn.manager.system.entitling.SystemEntitler;
import com.redhat.rhn.manager.system.entitling.SystemUnentitler;
import com.redhat.rhn.testing.TestUtils;

import com.suse.manager.webui.controllers.BaseControllerTestCase;
import com.suse.manager.webui.services.TestSaltApi;
import com.suse.manager.webui.services.iface.SaltApi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.apache.struts.Globals;
import org.apache.struts.action.ActionErrors;
import org.apache.struts.action.ActionMessage;
import org.apache.struts.action.ActionMessages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.Map;

import spark.ModelAndView;
import spark.Request;

public class SystemOverviewControllerTest extends BaseControllerTestCase {

    private static final String VIEW_URL = "/manager/systems/details/overview";
    private static final String API_URL = "/manager/api/systems/details/overview";

    private final SaltApi saltApi = new TestSaltApi();
    private final SystemEntitlementManager systemEntitlementManager = new SystemEntitlementManager(
            new SystemUnentitler(saltApi), new SystemEntitler(saltApi));

    private SystemOverviewController controller;
    private Server server;

    @BeforeEach
    public void setUp() throws Exception {
        controller = new SystemOverviewController(new SystemOverviewService());
        server = ServerFactoryTest.createTestServer(user, true, ServerConstants.getServerGroupTypeEnterpriseEntitled());
    }

    private static JsonObject parse(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    private ModelAndView show(Server target) {
        Request request = getRequestWithCsrfAndParams(VIEW_URL, Map.of("sid", String.valueOf(target.getId())));
        return controller.show(request, response, user, target);
    }

    private JsonObject overviewOf(Server target) {
        return parse((String) ((Map<?, ?>) show(target).getModel()).get("overview"));
    }

    private JsonObject post(String body) throws Exception {
        return parse(controller.update(getPostRequestWithCsrfAndBody(API_URL, body), response, user));
    }

    private JsonObject post(Long sid, String operation) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("sid", sid);
        body.addProperty("operation", operation);
        return post(body.toString());
    }

    @Test
    public void testShow() {
        ModelAndView view = show(server);

        assertEquals("controllers/systems/templates/system-overview.jade", view.getViewName());
        Map<?, ?> model = (Map<?, ?>) view.getModel();
        assertEquals("[]", model.get("messages"));
        JsonObject overview = parse((String) model.get("overview"));
        assertEquals(server.getId(), overview.get("sid").getAsLong());
        assertEquals(server.getName(), overview.get("name").getAsString());
        assertFalse(overview.get("paygByosWithoutScc").getAsBoolean());
        assertFalse(overview.getAsJsonObject("info").get("proxy").getAsBoolean());
        assertEquals(22, overview.getAsJsonObject("info").get("sshPort").getAsInt());
        assertTrue(overview.getAsJsonObject("info").get("lock").isJsonNull());
        assertTrue(overview.getAsJsonObject("properties").get("location").isJsonNull());
        assertNotNull(overview.get("channels"));
    }

    @Test
    public void testSystemStatusNoErrata() {
        JsonObject status = overviewOf(server).getAsJsonObject("status");

        assertEquals(0, status.get("criticalErrataCount").getAsInt());
        assertEquals(0, status.get("nonCriticalErrataCount").getAsInt());
        assertEquals(0, status.get("upgradablePackagesCount").getAsInt());
        assertFalse(status.get("unentitled").getAsBoolean());
    }

    @Test
    public void testSystemStatusWithErrata() throws Exception {
        Errata errata = ErrataFactoryTest.createTestErrata(user.getOrg().getId());
        errata.setAdvisoryType(ErrataFactory.ERRATA_TYPE_SECURITY);
        Org org = user.getOrg();
        Package pack = PackageTest.createTestPackage(org);
        UserFactory.save(user);
        OrgFactory.save(org);
        assertEquals(1, ErrataCacheManager.insertNeededErrataCache(server.getId(), errata.getId(), pack.getId()));

        JsonObject status = overviewOf(server).getAsJsonObject("status");

        assertEquals(1, status.get("criticalErrataCount").getAsInt());
    }

    @Test
    public void testSystemInactive() {
        server.getServerInfo().setCheckin(new Date(1));
        server = TestUtils.saveAndFlush(server);

        assertTrue(overviewOf(server).getAsJsonObject("status").get("inactive").getAsBoolean());
    }

    @Test
    public void testSystemUnentitled() {
        systemEntitlementManager.removeAllServerEntitlements(server);

        assertTrue(overviewOf(server).getAsJsonObject("status").get("unentitled").getAsBoolean());
    }

    @Test
    public void testLivePatchVersion() throws Exception {
        MinionServer minion = MinionServerFactoryTest.createTestMinionServer(user);
        minion.setKernelLiveVersion("kgraft_patch_2_1_1");
        minion = TestUtils.saveAndFlush(minion);

        JsonObject info = overviewOf(minion).getAsJsonObject("info");

        assertEquals("kgraft_patch_2_1_1", info.get("kernelLiveVersion").getAsString());
    }

    @Test
    public void testShowStrutsMessages() {
        Request request = getRequestWithCsrfAndParams(VIEW_URL, Map.of("sid", String.valueOf(server.getId())));
        ActionMessages messages = new ActionMessages();
        messages.add(ActionMessages.GLOBAL_MESSAGE, new ActionMessage("system.sdc.addtossm"));
        ActionErrors errors = new ActionErrors();
        errors.add(ActionMessages.GLOBAL_MESSAGE, new ActionMessage("system.sdc.removefromssm"));
        request.session().attribute(Globals.MESSAGE_KEY, messages);
        request.session().attribute(Globals.ERROR_KEY, errors);

        ModelAndView view = controller.show(request, response, user, server);

        var shown = JsonParser.parseString((String) ((Map<?, ?>) view.getModel()).get("messages")).getAsJsonArray();
        assertEquals(2, shown.size());
        assertFalse(shown.get(0).getAsJsonObject().get("error").getAsBoolean());
        assertEquals("System added to the System Set Manager.", shown.get(0).getAsJsonObject().get("text")
                .getAsString());
        assertTrue(shown.get(1).getAsJsonObject().get("error").getAsBoolean());
        assertNull(request.session().attribute(Globals.MESSAGE_KEY));
        assertNull(request.session().attribute(Globals.ERROR_KEY));
    }

    @Test
    public void testLockAndUnlock() throws Exception {
        JsonObject locked = post(server.getId(), "lock");

        assertTrue(locked.get("success").getAsBoolean());
        assertTrue(locked.getAsJsonObject("data").get("changed").getAsBoolean());
        assertNotNull(server.getLock());
        assertEquals(user.getLogin(), locked.getAsJsonObject("data").getAsJsonObject("overview")
                .getAsJsonObject("info").getAsJsonObject("lock").get("locker").getAsString());

        JsonObject lockedAgain = post(server.getId(), "lock");
        assertFalse(lockedAgain.getAsJsonObject("data").get("changed").getAsBoolean());

        JsonObject unlocked = post(server.getId(), "unlock");
        assertTrue(unlocked.getAsJsonObject("data").get("changed").getAsBoolean());
        assertNull(server.getLock());

        JsonObject unlockedAgain = post(server.getId(), "unlock");
        assertFalse(unlockedAgain.getAsJsonObject("data").get("changed").getAsBoolean());
    }

    @Test
    public void testPingWithoutPushClient() throws Exception {
        JsonObject result = post(server.getId(), "ping");

        assertFalse(result.get("success").getAsBoolean());
        assertEquals(403, response.status());
    }

    @Test
    public void testAppletNotAvailable() throws Exception {
        JsonObject result = post(server.getId(), "applet");

        assertFalse(result.get("success").getAsBoolean());
        assertEquals(403, response.status());
    }

    @Test
    public void testInvalidBody() throws Exception {
        assertFalse(post("not json").get("success").getAsBoolean());
        assertEquals(400, response.status());

        assertFalse(post("{\"sid\": 1}").get("success").getAsBoolean());
        assertEquals(400, response.status());

        assertFalse(post(server.getId(), "reboot").get("success").getAsBoolean());
        assertEquals(400, response.status());
    }

    @Test
    public void testUnknownSystem() throws Exception {
        JsonObject result = post(-1L, "lock");

        assertFalse(result.get("success").getAsBoolean());
        assertEquals(404, response.status());
    }
}
