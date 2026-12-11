-- SPDX-FileCopyrightText: 2026 SUSE LLC
--
-- SPDX-License-Identifier: GPL-2.0-only

-- Replace the Struts endpoints of the Account Deactivation page with the Spark ones
INSERT INTO access.endpoint (class_method, endpoint, http_method, scope, auth_required)
    SELECT '', '/manager/account/account-deactivation', 'GET', 'W', True
    WHERE NOT EXISTS (SELECT 1 FROM access.endpoint WHERE endpoint = '/manager/account/account-deactivation' AND http_method = 'GET');
INSERT INTO access.endpoint (class_method, endpoint, http_method, scope, auth_required)
    SELECT '', '/manager/api/account/account-deactivation', 'POST', 'W', True
    WHERE NOT EXISTS (SELECT 1 FROM access.endpoint WHERE endpoint = '/manager/api/account/account-deactivation' AND http_method = 'POST');

INSERT INTO access.endpointNamespace (namespace_id, endpoint_id)
    SELECT ns.id, ep.id FROM access.namespace ns, access.endpoint ep
    WHERE ns.namespace = 'home.account.deactivate' AND ns.access_mode = 'W'
    AND ep.endpoint = '/manager/account/account-deactivation' AND ep.http_method = 'GET'
    ON CONFLICT DO NOTHING;
INSERT INTO access.endpointNamespace (namespace_id, endpoint_id)
    SELECT ns.id, ep.id FROM access.namespace ns, access.endpoint ep
    WHERE ns.namespace = 'home.account.deactivate' AND ns.access_mode = 'W'
    AND ep.endpoint = '/manager/api/account/account-deactivation' AND ep.http_method = 'POST'
    ON CONFLICT DO NOTHING;

DELETE FROM access.endpoint
    WHERE endpoint IN ('/account/AccountDeactivation.do', '/account/AccountDeactivationSubmit.do',
                       '/account/AccountDeactivationConfirm.do')
    AND scope = 'W';
