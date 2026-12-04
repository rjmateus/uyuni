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

import static com.suse.manager.webui.utils.SparkApplicationHelper.json;
import static com.suse.manager.webui.utils.SparkApplicationHelper.withCsrfToken;
import static com.suse.manager.webui.utils.SparkApplicationHelper.withUser;
import static com.suse.manager.webui.utils.SparkApplicationHelper.withUserPreferences;
import static spark.Spark.get;
import static spark.Spark.post;

import com.redhat.rhn.common.conf.ConfigDefaults;
import com.redhat.rhn.domain.user.User;

import com.suse.manager.webui.utils.gson.ResultJson;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import org.apache.http.HttpStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import spark.ModelAndView;
import spark.Request;
import spark.Response;
import spark.template.jade.JadeTemplateEngine;

/**
 * Spark controller for the Account Deactivation page of the logged-in user
 */
public class AccountDeactivationController {

    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    private final AccountDeactivationService service;

    /**
     * Constructor
     * @param serviceIn the account deactivation service
     */
    public AccountDeactivationController(AccountDeactivationService serviceIn) {
        service = serviceIn;
    }

    /**
     * Initialize the routes of the Account Deactivation page
     * @param jade the template engine
     */
    public void initRoutes(JadeTemplateEngine jade) {
        get("/manager/account/account-deactivation",
                withUserPreferences(withCsrfToken(withUser(this::show))), jade);
        post("/manager/api/account/account-deactivation", withUser(this::deactivate));
    }

    /**
     * Show the Account Deactivation page
     * @param request the request
     * @param response the response
     * @param user the logged-in user
     * @return the page
     */
    public ModelAndView show(Request request, Response response, User user) {
        Map<String, Object> data = new HashMap<>();
        data.put("productName", GSON.toJson(ConfigDefaults.get().getProductName()));
        return new ModelAndView(data, "controllers/account/templates/account-deactivation.jade");
    }

    /**
     * Deactivate the account of the logged-in user
     * @param request the request
     * @param response the response
     * @param user the logged-in user
     * @return the success result or the error messages
     */
    public String deactivate(Request request, Response response, User user) {
        List<String> errors = service.deactivate(user);
        if (!errors.isEmpty()) {
            return json(GSON, response, HttpStatus.SC_BAD_REQUEST, ResultJson.error(errors), new TypeToken<>() { });
        }
        return json(GSON, response, ResultJson.success(), new TypeToken<ResultJson<Object>>() { });
    }
}
