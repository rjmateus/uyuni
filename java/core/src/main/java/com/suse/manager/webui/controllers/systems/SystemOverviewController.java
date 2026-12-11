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

import static com.suse.manager.webui.utils.SparkApplicationHelper.json;
import static com.suse.manager.webui.utils.SparkApplicationHelper.withCsrfToken;
import static com.suse.manager.webui.utils.SparkApplicationHelper.withDocsLocale;
import static com.suse.manager.webui.utils.SparkApplicationHelper.withUser;
import static com.suse.manager.webui.utils.SparkApplicationHelper.withUserAndServer;
import static com.suse.manager.webui.utils.SparkApplicationHelper.withUserPreferences;
import static spark.Spark.get;
import static spark.Spark.post;

import com.redhat.rhn.common.hibernate.LookupException;
import com.redhat.rhn.domain.server.Server;
import com.redhat.rhn.domain.user.User;
import com.redhat.rhn.manager.system.SystemManager;

import com.suse.manager.webui.controllers.ECMAScriptDateAdapter;
import com.suse.manager.webui.utils.gson.ResultJson;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import org.apache.http.HttpStatus;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import spark.ModelAndView;
import spark.Request;
import spark.Response;
import spark.template.jade.JadeTemplateEngine;

/**
 * Spark controller for the Overview tab of the system details
 */
public class SystemOverviewController {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(Date.class, new ECMAScriptDateAdapter())
            .serializeNulls()
            .create();

    /**
     * The result of an operation run from the page
     * @param overview the refreshed data of the page
     * @param changed false if the operation was not needed, for example locking a locked system
     * @param actionId the id of the scheduled action, if the operation scheduled one
     */
    public record UpdateResult(SystemOverviewJson overview, boolean changed, Long actionId) { }

    private final SystemOverviewService service;

    /**
     * Constructor
     * @param serviceIn the system overview service
     */
    public SystemOverviewController(SystemOverviewService serviceIn) {
        service = serviceIn;
    }

    /**
     * Initialize the routes of the system overview page
     * @param jade the template engine
     */
    public void initRoutes(JadeTemplateEngine jade) {
        get("/manager/systems/details/overview",
                withUserPreferences(withCsrfToken(withDocsLocale(withUserAndServer(this::show)))), jade);
        post("/manager/api/systems/details/overview", withUser(this::update));
    }

    /**
     * Show the system overview page, the header and the tabs are added by the route wrapper
     * @param request the request, the system id is the query parameter "sid"
     * @param response the response
     * @param user the logged-in user
     * @param server the system
     * @return the page
     */
    public ModelAndView show(Request request, Response response, User user, Server server) {
        Map<String, Object> data = new HashMap<>();
        data.put("overview", GSON.toJson(service.getOverview(user, server)));
        data.put("messages", GSON.toJson(service.popStrutsMessages(request.raw(), server)));
        return new ModelAndView(data, "controllers/systems/templates/system-overview.jade");
    }

    /**
     * Run an operation on a system: lock, unlock, ping or activate the applet
     * @param request the request, the body is a {@link SystemOverviewRequest}
     * @param response the response
     * @param user the logged-in user
     * @return the refreshed data of the page or the error messages
     */
    public String update(Request request, Response response, User user) {
        SystemOverviewRequest body;
        try {
            body = GSON.fromJson(request.body(), SystemOverviewRequest.class);
        }
        catch (JsonParseException e) {
            body = null;
        }
        if (body == null || !body.isValid()) {
            return error(response, HttpStatus.SC_BAD_REQUEST, "Invalid request body");
        }

        Server server;
        try {
            server = SystemManager.lookupByIdAndUser(body.getSid(), user);
        }
        catch (LookupException e) {
            return error(response, HttpStatus.SC_NOT_FOUND, "System not found");
        }
        if (!service.canRun(user, server, body.getOperation())) {
            return error(response, HttpStatus.SC_FORBIDDEN, "You are not allowed to do this on the system");
        }

        boolean changed = true;
        Long actionId = null;
        switch (body.getOperation()) {
            case LOCK -> changed = service.lock(user, server);
            case UNLOCK -> changed = service.unlock(user, server);
            case PING -> service.ping(server);
            case APPLET -> actionId = service.activateApplet(user, server);
            default -> throw new IllegalStateException("Unknown operation " + body.getOperation());
        }

        UpdateResult result = new UpdateResult(service.getOverview(user, server), changed, actionId);
        return json(GSON, response, ResultJson.success(result), new TypeToken<ResultJson<UpdateResult>>() { });
    }

    private static String error(Response response, int status, String message) {
        return json(GSON, response, status, ResultJson.error(List.of(message)), new TypeToken<>() { });
    }
}
