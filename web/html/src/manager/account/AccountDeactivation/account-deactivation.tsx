/*
 * SPDX-FileCopyrightText: 2026 SUSE LLC
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */

import { useState } from "react";

import withPageWrapper from "components/general/with-page-wrapper";
import { Panel } from "components/panels/Panel";
import { TopPanel } from "components/panels/TopPanel";
import { AsyncButton, Button } from "components/buttons";
import { clearToastr, MessagesContainer } from "components/toastr/toastr";

import Network from "utils/network";

const ENDPOINT = "/rhn/manager/api/account/account-deactivation";
const LOGOUT_URL = "/rhn/Logout.do";
const HELP_URL = "reference/home/user-account-account-deactivation.html";

type Props = {
  productName: string;
};

const AccountDeactivation = ({ productName }: Props) => {
  const [confirming, setConfirming] = useState(false);
  const strong = (text: React.ReactNode) => <strong>{text}</strong>;

  const deactivate = () => {
    // Do not keep the messages of a previous attempt next to the new ones
    clearToastr();
    return Network.post(ENDPOINT)
      .then(() => {
        window.location.href = LOGOUT_URL;
      })
      .catch((error) => {
        // The old flow went back to the first step after an error
        setConfirming(false);
        Network.showResponseErrorToastr(error);
      });
  };

  return (
    <TopPanel
      title={confirming ? t("Are you sure you want to deactivate your account?") : t("Account Deactivation")}
      icon="fa-user"
      helpUrl={HELP_URL}
    >
      <MessagesContainer />
      <Panel headingLevel="h3">
        {confirming ? (
          <>
            <p>
              {t(
                "You will be logged out immediately after pressing the 'Deactivate Account' button below, and <strong>will be unable to log back in</strong>.",
                { strong }
              )}
            </p>
            <AsyncButton id="deactivate" className="btn-danger" text={t("Deactivate Account")} action={deactivate} />
          </>
        ) : (
          <>
            <p>
              {t(
                "You may deactivate your {productName} account below. <strong>This will remove your ability to log into {productName}.</strong>",
                { productName, strong }
              )}
            </p>
            <Button
              id="deactivate"
              className="btn-danger"
              text={t("Deactivate Account")}
              handler={() => setConfirming(true)}
            />
          </>
        )}
      </Panel>
    </TopPanel>
  );
};

export default withPageWrapper(AccountDeactivation);
