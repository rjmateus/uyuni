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

import java.util.Date;
import java.util.List;

/**
 * The data shown on the System Overview page
 *
 * @param sid the system id
 * @param name the system name
 * @param status the data of the System Status panel, null if the panel is hidden
 * @param info the data of the System Info panel
 * @param channels the subscribed channels, null if the panel is hidden
 * @param events the data of the System Events panel
 * @param properties the data of the System Properties panel
 * @param paygByosWithoutScc true if the system cannot be managed because it is BYOS and no SCC credentials are set
 */
public record SystemOverviewJson(
        long sid,
        String name,
        Status status,
        Info info,
        Channels channels,
        Events events,
        Properties properties,
        boolean paygByosWithoutScc) {

    /**
     * The software status of the system
     * @param unentitled true if the system has no system type
     * @param inactive true if the system is not checking in
     * @param criticalErrataCount the number of critical patches
     * @param nonCriticalErrataCount the number of non-critical patches
     * @param upgradablePackagesCount the number of upgradable packages
     * @param securityAdvisoryType the localized errata type used to filter the critical patches list
     * @param nonCriticalType the localized errata type used to filter the non-critical patches list
     * @param showUpdates true if the update status is shown (management or salt entitlement)
     * @param rebootRequired true if the system requires a reboot
     * @param rebootActionId the id of the scheduled reboot action, null if no reboot is scheduled
     */
    public record Status(
            boolean unentitled,
            boolean inactive,
            int criticalErrataCount,
            int nonCriticalErrataCount,
            int upgradablePackagesCount,
            String securityAdvisoryType,
            String nonCriticalType,
            boolean showUpdates,
            boolean rebootRequired,
            Long rebootActionId) { }

    /**
     * A system or a host linked from the page
     * @param id the id
     * @param name the name
     */
    public record Link(long id, String name) { }

    /**
     * The virtualization data of a guest
     * @param type the virtualization type
     * @param host the host system, null if unknown
     * @param uuid the UUID, null if unknown
     */
    public record Virtualization(String type, Link host, String uuid) { }

    /**
     * The lock of a system
     * @param locker the login of the user who locked the system
     * @param reason the reason of the lock
     */
    public record Lock(String locker, String reason) { }

    /**
     * The System Info panel
     * @param hostname the decoded hostname, null if unknown
     * @param proxy true if the system is a proxy
     * @param sshPort the SSH port of the proxy
     * @param showNetwork true if the network, minion and kernel rows are shown
     * @param ipAddress the IPv4 address, null if unknown
     * @param ip6Address the IPv6 address, null if unknown
     * @param minionId the minion id, empty if the system is not a minion
     * @param virtualization the virtualization data, null if the system is not a virtual guest
     * @param runningKernel the running kernel, null if unknown
     * @param livePatchingAvailable true if the CLM live patching filter can be created
     * @param kernelLiveVersion the live patch version, null if there is none
     * @param payg true if the system is pay-as-you-go
     * @param installedProducts the friendly names of the base and addon products, null if unknown
     * @param showProducts true if the installed products are shown (management or salt entitlement)
     * @param showLock true if the lock status is shown (management entitlement)
     * @param lock the lock, null if the system is not locked
     */
    public record Info(
            String hostname,
            boolean proxy,
            int sshPort,
            boolean showNetwork,
            String ipAddress,
            String ip6Address,
            String minionId,
            Virtualization virtualization,
            String runningKernel,
            boolean livePatchingAvailable,
            String kernelLiveVersion,
            boolean payg,
            List<String> installedProducts,
            boolean showProducts,
            boolean showLock,
            Lock lock) { }

    /**
     * The channels of the system
     * @param base the base channel, null if there is none
     * @param children the child channels
     */
    public record Channels(Link base, List<Link> children) { }

    /**
     * The OSA push client of the system
     * @param state the name of the state
     * @param lastMessageTime the time of the last message, null if unknown
     * @param lastPingTime the time of the last ping, null if never pinged
     */
    public record PushClient(String state, Date lastMessageTime, Date lastPingTime) { }

    /**
     * The System Events panel
     * @param lastCheckin the last check in
     * @param created the registration time
     * @param showCreated true if the registration time is shown (management or salt entitlement)
     * @param lastBoot the last boot, null if unknown
     * @param canScheduleReboot true if the reboot link is shown
     * @param showOsa true if the OSA status is shown
     * @param pushClient the OSA push client, null if unknown
     * @param showApplet true if the applet row is shown
     * @param appletActivated true if the applet is activated
     */
    public record Events(
            Date lastCheckin,
            Date created,
            boolean showCreated,
            Date lastBoot,
            boolean canScheduleReboot,
            boolean showOsa,
            PushClient pushClient,
            boolean showApplet,
            boolean appletActivated) { }

    /**
     * The location of a system
     * @param room the room
     * @param rack the rack
     * @param building the building
     * @param address1 the first address line
     * @param address2 the second address line
     * @param city the city
     * @param state the state
     * @param country the country
     */
    public record Location(
            String room,
            String rack,
            String building,
            String address1,
            String address2,
            String city,
            String state,
            String country) { }

    /**
     * The System Properties panel
     * @param entitlements the labels of the system types, base types first
     * @param showNotifications true if the notifications row is shown (management entitlement)
     * @param notifications the localized notification settings
     * @param showErrataUpdate true if the contact method and auto patch update rows are shown
     * @param contactMethod the name of the contact method
     * @param autoUpdate true if the system is patched automatically
     * @param maintenanceSchedule the maintenance schedule, null if there is none
     * @param descriptionLines the lines of the description, split at the literal backslash-n
     *        sequences stored by the clients
     * @param location the location, null if empty
     */
    public record Properties(
            List<String> entitlements,
            boolean showNotifications,
            List<String> notifications,
            boolean showErrataUpdate,
            String contactMethod,
            boolean autoUpdate,
            Link maintenanceSchedule,
            List<String> descriptionLines,
            Location location) { }
}
