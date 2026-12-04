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

import com.redhat.rhn.GlobalInstanceHolder;
import com.redhat.rhn.common.localization.LocalizationService;
import com.redhat.rhn.domain.action.Action;
import com.redhat.rhn.domain.action.ActionBuilder;
import com.redhat.rhn.domain.action.ActionFactory;
import com.redhat.rhn.domain.action.ActionTypeEnum;
import com.redhat.rhn.domain.action.server.ServerActionFactory;
import com.redhat.rhn.domain.entitlement.Entitlement;
import com.redhat.rhn.domain.product.SUSEProductFactory;
import com.redhat.rhn.domain.server.InstalledProduct;
import com.redhat.rhn.domain.server.MinionServer;
import com.redhat.rhn.domain.server.PushClient;
import com.redhat.rhn.domain.server.Server;
import com.redhat.rhn.domain.server.ServerLock;
import com.redhat.rhn.domain.user.User;
import com.redhat.rhn.domain.user.UserServerPreferenceId;
import com.redhat.rhn.frontend.servlets.SystemDetailsMessageFilter;
import com.redhat.rhn.manager.acl.AclManager;
import com.redhat.rhn.manager.rhnpackage.PackageManager;
import com.redhat.rhn.manager.system.SystemManager;
import com.redhat.rhn.manager.user.UserManager;

import com.suse.cloud.CloudPaygManager;

import org.apache.struts.Globals;
import org.apache.struts.action.ActionMessage;
import org.apache.struts.action.ActionMessages;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Reads and changes the data of the System Overview page, like the former Struts SystemOverviewAction
 */
public class SystemOverviewService {

    private static final String ACL_MIXINS = "com.redhat.rhn.common.security.acl.SystemAclHandler";
    private static final String ACL_MANAGEMENT = "system_has_management_entitlement()";
    private static final String ACL_MANAGEMENT_OR_SALT =
            "system_has_management_entitlement() or system_has_salt_entitlement()";
    private static final String ACL_NOT_FOREIGN_PROXY = "not system_is_proxy() or not system_has_foreign_entitlement()";
    private static final String ACL_OSA = "client_capable(osad.ping); system_feature(ftr_osa_bus)";
    private static final String ACL_APPLET = "system_feature(ftr_satellite_applet); " +
            "client_capable(rhn_applet.use_satellite)";
    private static final String[] SERVER_PREFERENCES = {
            UserServerPreferenceId.INCLUDE_IN_DAILY_SUMMARY,
            UserServerPreferenceId.RECEIVE_NOTIFICATIONS};
    private static final int DEFAULT_SSH_PORT = 22;

    /**
     * A message left by a Struts action that redirected to the page
     * @param error true if the message is an error
     * @param text the localized text, it can contain the links and the emphasis of the message
     */
    public record Message(boolean error, String text) { }

    private final CloudPaygManager paygManager;

    /**
     * Default constructor
     */
    public SystemOverviewService() {
        this(GlobalInstanceHolder.PAYG_MANAGER);
    }

    /**
     * Constructor
     * @param paygManagerIn the PAYG manager
     */
    public SystemOverviewService(CloudPaygManager paygManagerIn) {
        paygManager = paygManagerIn;
    }

    /**
     * Get the data shown on the System Overview page
     * @param user the user
     * @param server the system
     * @return the data to show
     */
    public SystemOverviewJson getOverview(User user, Server server) {
        boolean showStatusPanel = hasAcl(user, server, ACL_NOT_FOREIGN_PROXY);
        boolean managementOrSalt = hasAcl(user, server, ACL_MANAGEMENT_OR_SALT);

        return new SystemOverviewJson(
                server.getId(),
                server.getName(),
                showStatusPanel ? getStatus(user, server, managementOrSalt) : null,
                getInfo(user, server, showStatusPanel, managementOrSalt),
                managementOrSalt ? getChannels(server) : null,
                getEvents(user, server, managementOrSalt),
                getProperties(user, server),
                isPaygByosWithoutScc(server));
    }

    /**
     * Collect the messages that the page has to show: the ones that the Struts actions saved in the session before
     * redirecting to the page, which are shown once, and the system alerts that the SystemDetailsMessageFilter
     * adds to the request, like for the former page
     * @param request the request
     * @param server the system
     * @return the localized messages
     */
    public List<Message> popStrutsMessages(HttpServletRequest request, Server server) {
        new SystemDetailsMessageFilter().processSystemMessages(request, server);

        List<Message> messages = new ArrayList<>();
        HttpSession session = request.getSession();
        addMessages(messages, session.getAttribute(Globals.MESSAGE_KEY), false);
        addMessages(messages, session.getAttribute(Globals.ERROR_KEY), true);
        addMessages(messages, request.getAttribute(Globals.ERROR_KEY), true);
        session.removeAttribute(Globals.MESSAGE_KEY);
        session.removeAttribute(Globals.ERROR_KEY);
        return messages;
    }

    private static void addMessages(List<Message> messages, Object saved, boolean error) {
        if (saved instanceof ActionMessages actionMessages) {
            LocalizationService ls = LocalizationService.getInstance();
            Iterator<ActionMessage> iterator = actionMessages.get();
            while (iterator.hasNext()) {
                ActionMessage message = iterator.next();
                messages.add(new Message(error, ls.getMessage(message.getKey(), message.getValues())));
            }
        }
    }

    private SystemOverviewJson.Status getStatus(User user, Server server, boolean managementOrSalt) {
        long sid = server.getId();
        LocalizationService ls = LocalizationService.getInstance();
        Action rebootAction = ServerActionFactory.isRebootScheduled(sid);
        return new SystemOverviewJson.Status(
                server.getEntitlements().isEmpty(),
                server.isInactive(),
                SystemManager.countCriticalErrataForSystem(user, sid),
                SystemManager.countNoncriticalErrataForSystem(user, sid),
                PackageManager.countUpgradable(sid),
                ls.getMessage("errata.create.securityadvisory"),
                ls.getMessage("errata.updates.noncritical"),
                managementOrSalt,
                SystemManager.requiresReboot(user, sid),
                rebootAction == null ? null : rebootAction.getId());
    }

    private SystemOverviewJson.Info getInfo(User user, Server server, boolean showNetwork,
                                            boolean managementOrSalt) {
        boolean proxy = hasAcl(user, server, "system_is_proxy()");
        boolean management = hasAcl(user, server, ACL_MANAGEMENT);
        ServerLock lock = server.getLock();
        Integer sshPort = proxy && server.getProxyInfo() != null ? server.getProxyInfo().getSshPort() : null;

        return new SystemOverviewJson.Info(
                server.getHostname() == null ? null : server.getDecodedHostname(),
                proxy,
                sshPort == null ? DEFAULT_SSH_PORT : sshPort,
                showNetwork,
                server.getIpAddress(),
                server.getIp6Address(),
                server.getMinionId(),
                getVirtualization(server),
                server.getRunningKernel(),
                isLivePatchingAvailable(server),
                server.asMinionServer().map(MinionServer::getKernelLiveVersion).orElse(null),
                hasAcl(user, server, "system_is_payg()"),
                server.getInstalledProductSet().map(set -> {
                    List<String> products = new ArrayList<>();
                    products.add(set.getBaseProduct().getFriendlyName());
                    set.getAddonProducts().forEach(addon -> products.add(addon.getFriendlyName()));
                    return products;
                }).orElse(null),
                managementOrSalt,
                management,
                lock == null ? null : new SystemOverviewJson.Lock(lock.getLocker().getLogin(), lock.getReason()));
    }

    private static SystemOverviewJson.Virtualization getVirtualization(Server server) {
        if (!server.isVirtualGuest()) {
            return null;
        }
        Server host = server.getVirtualInstance().getHostSystem();
        return new SystemOverviewJson.Virtualization(
                server.getVirtualInstance().getType().getName(),
                host == null ? null : new SystemOverviewJson.Link(host.getId(), host.getName()),
                server.getVirtualInstance().getUuid());
    }

    // Live patching is available when the base product is a live patch supported one
    private static boolean isLivePatchingAvailable(Server server) {
        return server.getInstalledProducts().stream()
                .filter(InstalledProduct::isBaseproduct)
                .map(InstalledProduct::getSUSEProduct)
                .filter(Objects::nonNull)
                .findFirst()
                .map(p -> SUSEProductFactory.getLivePatchSupportedProducts().anyMatch(p::equals))
                .orElse(false);
    }

    private SystemOverviewJson.Channels getChannels(Server server) {
        SystemOverviewJson.Link base = null;
        List<SystemOverviewJson.Link> children = new ArrayList<>();
        for (Map<String, Object> channel : SystemManager.systemChannelSubscriptions(server.getId())) {
            SystemOverviewJson.Link link = new SystemOverviewJson.Link((Long) channel.get("id"),
                    (String) channel.get("name"));
            if (server.getBaseChannel() != null && channel.get("id").equals(server.getBaseChannel().getId())) {
                base = link;
            }
            else {
                children.add(link);
            }
        }
        // The channels are only listed when the system has a base channel
        return server.getBaseChannel() == null ? new SystemOverviewJson.Channels(null, List.of()) :
                new SystemOverviewJson.Channels(base, children);
    }

    private SystemOverviewJson.Events getEvents(User user, Server server, boolean managementOrSalt) {
        PushClient push = server.getPushClient();
        return new SystemOverviewJson.Events(
                server.getLastCheckin(),
                server.getCreated(),
                managementOrSalt,
                server.getLastBootAsDate(),
                hasAcl(user, server, "system_feature(ftr_reboot)"),
                hasAcl(user, server, ACL_OSA),
                push == null ? null : new SystemOverviewJson.PushClient(push.getState().getName(),
                        push.getLastMessageTime(), push.getLastPingTime()),
                hasAcl(user, server, ACL_APPLET),
                server.getServerUuid() != null);
    }

    private SystemOverviewJson.Properties getProperties(User user, Server server) {
        LocalizationService ls = LocalizationService.getInstance();
        List<String> entitlements = server.getEntitlements().stream()
                .sorted(SystemOverviewService::compareEntitlements)
                .map(Entitlement::getHumanReadableLabel)
                .toList();
        boolean showNotifications = hasAcl(user, server, ACL_MANAGEMENT);
        List<String> notifications = new ArrayList<>();
        if (showNotifications && !entitlements.isEmpty()) {
            findUserServerPreferences(user, server).forEach(key -> notifications.add(ls.getMessage(key)));
        }
        String description = server.getDescription();

        return new SystemOverviewJson.Properties(
                entitlements,
                showNotifications,
                notifications,
                hasAcl(user, server, "system_feature(ftr_errata_updates)"),
                server.getContactMethod() == null ? null : server.getContactMethod().getName(),
                "Y".equals(server.getAutoUpdate()),
                server.getMaintenanceScheduleOpt()
                        .map(schedule -> new SystemOverviewJson.Link(schedule.getId(), schedule.getName()))
                        .orElse(null),
                description == null ? List.of() : List.of(description.split("\\\\n", -1)),
                getLocation(server));
    }

    private static SystemOverviewJson.Location getLocation(Server server) {
        if (server.getLocation() == null || server.getLocation().isEmpty()) {
            return null;
        }
        return new SystemOverviewJson.Location(
                server.getLocation().getRoom(),
                server.getLocation().getRack(),
                server.getLocation().getBuilding(),
                server.getLocation().getAddress1(),
                server.getLocation().getAddress2(),
                server.getLocation().getCity(),
                server.getLocation().getState(),
                server.getLocation().getCountry());
    }

    private static int compareEntitlements(Entitlement e1, Entitlement e2) {
        if (e1.isBase() == e2.isBase()) {
            return e1.getHumanReadableLabel().compareTo(e2.getHumanReadableLabel());
        }
        return e1.isBase() ? -1 : 1;
    }

    private static List<String> findUserServerPreferences(User user, Server server) {
        List<String> preferences = new ArrayList<>();
        if (user.getEmailNotify() == 0) {
            preferences.add("sdc.details.overview.notifications.disabled");
            return preferences;
        }
        for (String preference : SERVER_PREFERENCES) {
            if (UserManager.lookupUserServerPreferenceValue(user, server, preference)) {
                preferences.add(preference);
            }
        }
        return preferences;
    }

    // SUMA cannot manage BYOS instances if it is PAYG and no SCC credentials are set
    private boolean isPaygByosWithoutScc(Server server) {
        if (!paygManager.isPaygInstance()) {
            return false;
        }
        paygManager.checkRefreshCache(true);
        return server.isDeniedOnPayg() && !paygManager.hasSCCCredentials();
    }

    /**
     * Check if the controls of an operation are available to the user, as they were shown on the former page
     * @param user the user
     * @param server the system
     * @param operation the operation
     * @return true if the operation can be run
     */
    public boolean canRun(User user, Server server, SystemOverviewRequest.Operation operation) {
        return switch (operation) {
            case LOCK, UNLOCK -> hasAcl(user, server, ACL_MANAGEMENT);
            case PING -> server.getPushClient() != null && hasAcl(user, server, ACL_OSA);
            case APPLET -> hasAcl(user, server, ACL_APPLET);
        };
    }

    /**
     * Lock a system
     * @param user the user
     * @param server the system
     * @return true if the system was locked, false if it already was
     */
    public boolean lock(User user, Server server) {
        if (server.getLock() != null) {
            return false;
        }
        SystemManager.lockServer(user, server,
                LocalizationService.getInstance().getMessage("sdc.details.overview.lock.reason"));
        return true;
    }

    /**
     * Unlock a system
     * @param user the user
     * @param server the system
     * @return true if the system was unlocked, false if it was not locked
     */
    public boolean unlock(User user, Server server) {
        if (server.getLock() == null) {
            return false;
        }
        SystemManager.unlockServer(user, server);
        return true;
    }

    /**
     * Ping a system using OSA
     * @param server the system, it needs a push client
     */
    public void ping(Server server) {
        server.getPushClient().setLastPingTime(new Date(System.currentTimeMillis()));
        server.getPushClient().setNextActionTime(null);
        SystemManager.storeServer(server);
    }

    /**
     * Schedule the activation of the applet on a system
     * @param user the user
     * @param server the system
     * @return the id of the scheduled action
     */
    public Long activateApplet(User user, Server server) {
        Action action = new ActionBuilder()
                .ofType(ActionTypeEnum.TYPE_RHN_APPLET_USE_SATELLITE)
                .withSchedulerUser(user)
                .build();
        ServerActionFactory.createAddServerAction(server, action);
        ActionFactory.save(action);
        return action.getId();
    }

    private static boolean hasAcl(User user, Server server, String acl) {
        Map<String, Object> context = new HashMap<>();
        context.put("sid", server.getId());
        return AclManager.hasAcl(acl, user, ACL_MIXINS, context);
    }
}
