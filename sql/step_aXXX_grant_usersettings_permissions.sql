-- OP-1601: the REST API now checks the usersettings permissions. Groups created by the hospital may not have them:
-- without this step their users could no longer read or save their own settings. usersettings.delete is not granted.
INSERT INTO OH_GROUPPERMISSION (GP_UG_ID_A, GP_P_ID_A, GP_ACTIVE)
	SELECT UG_ID_A, P_ID_A, 1
	FROM OH_USERGROUP
		CROSS JOIN OH_PERMISSIONS
	WHERE P_NAME IN ('usersettings.create', 'usersettings.read', 'usersettings.update')
		AND NOT EXISTS (SELECT 1 FROM OH_GROUPPERMISSION WHERE GP_UG_ID_A = UG_ID_A AND GP_P_ID_A = P_ID_A);
