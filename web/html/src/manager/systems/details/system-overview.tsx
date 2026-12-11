/*
 * SPDX-FileCopyrightText: 2026 SUSE LLC
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */

import { ReactNode, useEffect, useState } from "react";

import { FromNow, HumanDateTime } from "components/datetime";
import withPageWrapper from "components/general/with-page-wrapper";
import { IconTag } from "components/icontag";
import { Panel } from "components/panels/Panel";
import { MessagesContainer, showErrorToastr, showSuccessToastr } from "components/toastr/toastr";

import { productName } from "core/user-preferences";

import { stringToReact } from "utils";
import Network from "utils/network";

import {
  OperationResult,
  PageMessage,
  SystemEvents,
  SystemInfo,
  SystemOperation,
  SystemOverviewData,
  SystemProperties,
  SystemStatus,
} from "./system-overview.types";

const ENDPOINT = "/rhn/manager/api/systems/details/overview";

type Props = {
  overview: SystemOverviewData;
  messages: PageMessage[];
};

type RowProps = {
  label: string;
  children?: ReactNode;
};

const Row = ({ label, children }: RowProps) => (
  <tr>
    <td>{label}</td>
    <td>{children}</td>
  </tr>
);

type TablePanelProps = {
  title: string;
  editUrl?: string;
  editTitle?: string;
  children: ReactNode;
};

// The panels of the old page that list rows directly in a table, without a panel body
const TablePanel = ({ title, editUrl, editTitle, children }: TablePanelProps) => (
  <div className="panel panel-default">
    <div className="panel-heading">
      <h4>
        {title}
        {editUrl && (
          <a href={editUrl} title={editTitle} role="button" className="js-spa btn btn-tertiary pull-right">
            <IconTag type="item-edit" />
          </a>
        )}
      </h4>
    </div>
    <table className="table">
      <tbody>{children}</tbody>
    </table>
  </div>
);

const unknown = () => t("unknown");

const sidUrl = (page: string, sid: number) => `/rhn/systems/details/${page}.do?sid=${sid}`;

const StatusPanel = ({ status, sid }: { status: SystemStatus; sid: number }) => {
  const strong = (text: ReactNode) => <strong>{text}</strong>;
  const rebootLink = (text: ReactNode) => <a href={sidUrl("RebootSystem", sid)}>{text}</a>;

  const updates = () => {
    const critical = status.criticalErrataCount > 0;
    return (
      <>
        <IconTag type={critical ? "system-crit" : "system-warn"} />
        &nbsp; {t("Software Updates Available")} &nbsp;&nbsp;
        {critical && (
          <>
            {t("<strong><link>Critical: </link></strong> {count}", {
              strong,
              link: (text: ReactNode) => (
                <a href={`${sidUrl("ErrataList", sid)}&type=${encodeURIComponent(status.securityAdvisoryType)}`}>
                  {text}
                </a>
              ),
              count: status.criticalErrataCount,
            })}
            &nbsp;&nbsp;
          </>
        )}
        {status.nonCriticalErrataCount > 0 && (
          <>
            {t("<strong><link>Non-Critical: </link></strong> {count}", {
              strong,
              link: (text: ReactNode) => (
                <a href={`${sidUrl("ErrataList", sid)}&type=${encodeURIComponent(status.nonCriticalType)}`}>{text}</a>
              ),
              count: status.nonCriticalErrataCount,
            })}
            &nbsp;&nbsp;
          </>
        )}
        {status.upgradablePackagesCount > 0 &&
          t("<strong><link>Packages: </link></strong> {count}", {
            strong,
            link: (text: ReactNode) => <a href={sidUrl("packages/UpgradableList", sid)}>{text}</a>,
            count: status.upgradablePackagesCount,
          })}
      </>
    );
  };

  const reboot = () => (
    <div className="systeminfo">
      <div className="systeminfo-full">
        <IconTag type="system-reboot" />
        {status.rebootActionId !== null ? (
          <>
            {t("System reboot scheduled")}{" "}
            {t("(<link>System Reboot Action</link>)", {
              link: (text: ReactNode) => (
                <a href={`${sidUrl("history/Event", sid)}&aid=${status.rebootActionId}`}>{text}</a>
              ),
            })}
          </>
        ) : (
          <>
            {t("The system requires a reboot")} {t("(<link>Schedule System Reboot</link>)", { link: rebootLink })}
          </>
        )}
      </div>
    </div>
  );

  const state = () => {
    if (status.unentitled) {
      return (
        <>
          <IconTag type="system-unentitled" />{" "}
          {t("<strong>System not assigned to a system type</strong> (<link>add it here</link>)", {
            strong,
            link: (text: ReactNode) => <a href={sidUrl("Edit", sid)}>{text}</a>,
          })}
        </>
      );
    }
    if (!status.showUpdates) {
      return null;
    }
    const hasUpdates =
      status.criticalErrataCount + status.nonCriticalErrataCount + status.upgradablePackagesCount > 0;
    return (
      <>
        {status.inactive ? (
          <>
            <IconTag type="system-unknown" />{" "}
            {t("<strong>System not checking in with {productName}</strong>", { strong, productName })}
          </>
        ) : hasUpdates ? (
          updates()
        ) : (
          <>
            <IconTag type="system-ok" /> {t("<strong>System is up to date</strong>", { strong })}
          </>
        )}
        {status.rebootRequired && reboot()}
      </>
    );
  };

  return (
    <Panel headingLevel="h4" title={t("System Status")}>
      {state()}
    </Panel>
  );
};

type InfoPanelProps = {
  info: SystemInfo;
  sid: number;
  name: string;
  onOperation: (operation: SystemOperation) => void;
};

const InfoPanel = ({ info, sid, name, onOperation }: InfoPanelProps) => {
  const command = (operation: SystemOperation) => (text: ReactNode) => (
    <a
      href="#"
      onClick={(event) => {
        event.preventDefault();
        onOperation(operation);
      }}
    >
      {text}
    </a>
  );

  const clmFilterUrl =
    "/rhn/manager/contentmanagement/filters?openFilterId=-1&openTemplate=LivePatchingSystem" +
    `&systemId=${sid}&systemName=${encodeURIComponent(name)}` +
    `&kernelName=${encodeURIComponent(info.runningKernel ?? "")}`;

  return (
    <TablePanel title={t("System Info")}>
      <Row label={t("Hostname:")}>{info.hostname ?? unknown()}</Row>
      {info.proxy && <Row label={t("SSH Port:")}>{info.sshPort}</Row>}
      {info.showNetwork && (
        <>
          <Row label={t("IP Address:")}>{info.ipAddress ?? unknown()}</Row>
          <Row label={t("IPv6 Address:")}>{info.ip6Address ?? unknown()}</Row>
          {info.minionId !== "" && <Row label={t("Minion Id:")}>{info.minionId}</Row>}
          {info.virtualization && (
            <>
              <Row label={t("Virtualization:")}>{info.virtualization.type}</Row>
              <Row label={t("Virtualization Host:")}>
                {info.virtualization.host ? (
                  <a href={`/rhn/manager/systems/details/overview?sid=${info.virtualization.host.id}`}>
                    {info.virtualization.host.name}
                  </a>
                ) : (
                  unknown()
                )}
              </Row>
              <Row label={t("UUID:")}>{info.virtualization.uuid ?? unknown()}</Row>
            </>
          )}
          <Row label={t("Kernel:")}>
            {info.runningKernel === null ? (
              unknown()
            ) : (
              <>
                {info.runningKernel}
                {info.livePatchingAvailable && (
                  <a href={clmFilterUrl}>
                    (
                    {t("Create live patching filters for <abbr>CLM</abbr>", {
                      abbr: (text: ReactNode) => <abbr title="Content Lifecycle Management">{text}</abbr>,
                    })}
                    )
                  </a>
                )}
              </>
            )}
            {info.kernelLiveVersion && (
              <>
                <br />
                {t("<strong>Live patch:</strong> {version}", {
                  strong: (text: ReactNode) => <strong>{text}</strong>,
                  version: info.kernelLiveVersion,
                })}
              </>
            )}
          </Row>
        </>
      )}
      {info.payg && (
        <Row label={t("Pay-as-you-go:")}>
          <IconTag type="system-ok" title={t("This is a Pay-as-you-go server")} />
        </Row>
      )}
      <Row label={t("{productName} System ID:", { productName })}>{sid}</Row>
      {info.showProducts && (
        <Row label={t("Installed Products:")}>
          {info.installedProducts === null ? (
            unknown()
          ) : (
            <ul className="list-group">
              {info.installedProducts.map((product) => (
                <li key={product} className="list-group-item">
                  {product}
                </li>
              ))}
            </ul>
          )}
        </Row>
      )}
      {info.showProducts && info.showLock && (
        <Row label={t("Lock Status:")}>
          {info.lock ? (
            <>
              <IconTag type="system-locked" />{" "}
              {t("System has been <strong>locked</strong> by {login}: {reason}", {
                strong: (text: ReactNode) => <strong>{text}</strong>,
                login: info.lock.locker,
                reason: info.lock.reason,
              })}
              <br />
              {t("(<link>Unlock system</link>)", { link: command("unlock") })}
            </>
          ) : (
            <>
              <IconTag type="system-physical" />{" "}
              {t("System is <strong>unlocked</strong>", { strong: (text: ReactNode) => <strong>{text}</strong> })}
              <br />
              {t("(<link>Lock system</link>)", { link: command("lock") })}
            </>
          )}
        </Row>
      )}
    </TablePanel>
  );
};

type EventsPanelProps = {
  events: SystemEvents;
  sid: number;
  onOperation: (operation: SystemOperation) => void;
};

const EventsPanel = ({ events, sid, onOperation }: EventsPanelProps) => {
  const command = (operation: SystemOperation) => (text: ReactNode) => (
    <a
      href="#"
      onClick={(event) => {
        event.preventDefault();
        onOperation(operation);
      }}
    >
      {text}
    </a>
  );

  return (
    <TablePanel title={t("System Events")}>
      <Row label={t("Checked In:")}>
        <HumanDateTime value={events.lastCheckin ?? undefined} />
      </Row>
      {events.showCreated && (
        <Row label={t("Registered:")}>
          <HumanDateTime value={events.created ?? undefined} />
        </Row>
      )}
      <Row label={t("Last Booted:")}>
        <FromNow value={events.lastBoot ?? undefined} />
        <br />
        {events.canScheduleReboot &&
          t("(<link>Schedule System Reboot</link>)", {
            link: (text: ReactNode) => <a href={sidUrl("RebootSystem", sid)}>{text}</a>,
          })}
      </Row>
      {events.showOsa && (
        <Row label={t("OSA Status:")}>
          {events.pushClient ? (
            <>
              {t("{state} as of ", { state: events.pushClient.state })}
              {events.pushClient.lastMessageTime ? (
                <HumanDateTime value={events.pushClient.lastMessageTime} />
              ) : (
                unknown()
              )}
              <br />
              {events.pushClient.lastPingTime && (
                <>
                  {t("Last pinged:")} <HumanDateTime value={events.pushClient.lastPingTime} />
                  <br />
                </>
              )}
              {command("ping")(t("Ping System"))}
            </>
          ) : (
            unknown()
          )}
        </Row>
      )}
      {events.showApplet && (
        <Row label={t("{productName} Applet:", { productName })}>
          {events.appletActivated ? t("Activated") : t("Not Activated")}
          <br />
          {command("applet")(
            events.appletActivated
              ? t("Reactivate rhn-applet for {productName} usage.", { productName })
              : t("Activate rhn-applet for {productName} usage.", { productName })
          )}
        </Row>
      )}
    </TablePanel>
  );
};

type PropertiesPanelProps = {
  properties: SystemProperties;
  sid: number;
  name: string;
  unentitled: boolean;
};

const PropertiesPanel = ({ properties, sid, name, unentitled }: PropertiesPanelProps) => {
  const none = t("(none)");
  const location = properties.location;

  return (
    <TablePanel
      title={t("System Properties")}
      editUrl={sidUrl("Edit", sid)}
      editTitle={t("Edit System Properties")}
    >
      <Row label={t("System Types:")}>
        {unentitled
          ? none
          : properties.entitlements.map((entitlement) => <span key={entitlement}> [{entitlement}]</span>)}
      </Row>
      {properties.showNotifications && (
        <Row label={t("Notifications:")}>
          {unentitled
            ? none
            : properties.notifications.map((notification) => (
                <span key={notification}>
                  {notification}
                  <br />
                </span>
              ))}
        </Row>
      )}
      {properties.showErrataUpdate && (
        <>
          <Row label={t("Contact Method:")}>{properties.contactMethod}</Row>
          <Row label={t("Auto Patch Update:")}>{properties.autoUpdate ? t("Yes") : t("No")}</Row>
        </>
      )}
      <Row label={t("Maintenance Schedule:")}>
        {properties.maintenanceSchedule ? (
          <a
            href={`/rhn/manager/schedule/maintenance/schedules#/details/${properties.maintenanceSchedule.id}`}
            target="_blank"
            rel="noopener noreferrer"
          >
            {properties.maintenanceSchedule.name}
          </a>
        ) : (
          none
        )}
      </Row>
      <Row label={t("System Name:")}>{name}</Row>
      <Row label={t("Description:")}>
        {properties.descriptionLines.map((line, index) => (
          <span key={index}>
            {index > 0 && <br />}
            {line}
          </span>
        ))}
      </Row>
      <Row label={t("Location:")}>
        {location === null ? (
          none
        ) : (
          <>
            {t("Room")}: {location.room}
            <br />
            {t("Rack")}: {location.rack}
            <br />
            {t("Building")}: {location.building}
            <br />
            {location.address1}
            <br />
            {location.address2}
            <br />
            {location.city} {location.state} {location.country}
          </>
        )}
      </Row>
    </TablePanel>
  );
};

const SystemOverview = ({ overview: initialOverview, messages }: Props) => {
  const [overview, setOverview] = useState(initialOverview);
  const { sid, name, status, info, channels, events, properties } = overview;

  useEffect(() => {
    messages.forEach((message) =>
      message.error ? showErrorToastr(stringToReact(message.text)) : showSuccessToastr(stringToReact(message.text))
    );
    if (initialOverview.paygByosWithoutScc) {
      showErrorToastr(
        t(
          "{productName} is not able to manage this instance since it is Bring-your-own-subscription and no SCC credentials are set. To amend this situation, please add SCC credentials <link>here</link>.",
          {
            productName,
            link: (text: ReactNode) => <a href="/rhn/admin/setup/MirrorCredentials.do">{text}</a>,
          }
        ),
        { autoHide: false }
      );
    }
  }, []);

  const showResult = (operation: SystemOperation, result: OperationResult) => {
    if (!result.changed) {
      return;
    }
    const strong = (text: ReactNode) => <strong>{text}</strong>;
    switch (operation) {
      case "lock":
        showSuccessToastr(<span>{t("<strong>{name}</strong> has been locked", { name, strong })}</span>);
        break;
      case "unlock":
        showSuccessToastr(<span>{t("<strong>{name}</strong> has been unlocked", { name, strong })}</span>);
        break;
      case "ping":
        showSuccessToastr(
          <span>
            {t("<strong>{name}</strong> has been pinged. OSA Status will be updated within the next minute.", {
              name,
              strong,
            })}
          </span>
        );
        break;
      case "applet":
        showSuccessToastr(
          <span>
            {t("RHN Applet {productName} activation <link>scheduled</link>", {
              productName,
              link: (text: ReactNode) => (
                <a href={`${sidUrl("history/Event", sid)}&aid=${result.actionId}`}>{text}</a>
              ),
            })}
          </span>
        );
        break;
    }
  };

  const runOperation = (operation: SystemOperation) =>
    Network.post(ENDPOINT, { sid, operation })
      .then((response) => {
        const result: OperationResult = response.data;
        setOverview(result.overview);
        showResult(operation, result);
      })
      .catch(Network.showResponseErrorToastr);

  return (
    <>
      <MessagesContainer />
      {status && <StatusPanel status={status} sid={sid} />}
      <div className="row">
        <div className="col-md-6">
          <InfoPanel info={info} sid={sid} name={name} onOperation={runOperation} />
          {channels && (
            <Panel
              headingLevel="h4"
              title={t("Subscribed Channels")}
              buttons={
                <a
                  href={sidUrl("SystemChannels", sid)}
                  title={t("Edit Subscribed Channels")}
                  role="button"
                  className="js-spa btn btn-tertiary pull-right"
                >
                  <IconTag type="item-edit" />
                </a>
              }
            >
              {channels.base && (
                <>
                  <h4>{t("Base Channel")}</h4>
                  <ul className="channel-list">
                    <li>
                      <a href={`/rhn/manager/channels/details?cid=${channels.base.id}`}>{channels.base.name}</a>
                    </li>
                  </ul>
                  <h4>{t("Child Channels")}</h4>
                  <ul className="channel-list">
                    {channels.children.map((channel) => (
                      <li key={channel.id} className="child-channel">
                        <a href={`/rhn/manager/channels/details?cid=${channel.id}`}>{channel.name}</a>
                      </li>
                    ))}
                  </ul>
                </>
              )}
            </Panel>
          )}
        </div>
        <div className="col-md-6">
          <EventsPanel events={events} sid={sid} onOperation={runOperation} />
          <PropertiesPanel
            properties={properties}
            sid={sid}
            name={name}
            unentitled={properties.entitlements.length === 0}
          />
        </div>
      </div>
    </>
  );
};

export default withPageWrapper(SystemOverview);
