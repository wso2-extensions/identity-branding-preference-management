/*
 * Copyright (c) 2024-2025, WSO2 LLC. (http://www.wso2.com).
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.carbon.identity.branding.preference.resolver;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang.StringUtils;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.wso2.carbon.base.CarbonBaseConstants;
import org.wso2.carbon.context.PrivilegedCarbonContext;
import org.wso2.carbon.context.internal.OSGiDataHolder;
import org.wso2.carbon.identity.branding.preference.management.core.UIBrandingPreferenceResolver;
import org.wso2.carbon.identity.branding.preference.management.core.dao.CustomContentPersistentDAO;
import org.wso2.carbon.identity.branding.preference.management.core.dao.impl.CustomContentPersistentFactory;
import org.wso2.carbon.identity.branding.preference.management.core.exception.BrandingPreferenceMgtClientException;
import org.wso2.carbon.identity.branding.preference.management.core.exception.BrandingPreferenceMgtException;
import org.wso2.carbon.identity.branding.preference.management.core.exception.BrandingPreferenceMgtServerException;
import org.wso2.carbon.identity.branding.preference.management.core.internal.BrandingPreferenceManagerComponentDataHolder;
import org.wso2.carbon.identity.branding.preference.management.core.model.BrandingPreference;
import org.wso2.carbon.identity.branding.preference.management.core.model.CustomText;
import org.wso2.carbon.identity.branding.preference.resolver.cache.BrandedAppCache;
import org.wso2.carbon.identity.branding.preference.resolver.cache.BrandedAppCacheEntry;
import org.wso2.carbon.identity.branding.preference.resolver.cache.BrandedAppCacheKey;
import org.wso2.carbon.identity.branding.preference.resolver.cache.BrandedOrgCache;
import org.wso2.carbon.identity.branding.preference.resolver.cache.TextCustomizedAppCache;
import org.wso2.carbon.identity.branding.preference.resolver.cache.TextCustomizedAppCacheEntry;
import org.wso2.carbon.identity.branding.preference.resolver.cache.TextCustomizedAppCacheKey;
import org.wso2.carbon.identity.branding.preference.resolver.cache.TextCustomizedOrgCache;
import org.wso2.carbon.identity.branding.preference.resolver.internal.BrandingResolverComponentDataHolder;
import org.wso2.carbon.identity.common.testng.realm.InMemoryRealmService;
import org.wso2.carbon.identity.configuration.mgt.core.ConfigurationManager;
import org.wso2.carbon.identity.configuration.mgt.core.exception.ConfigurationManagementException;
import org.wso2.carbon.identity.configuration.mgt.core.model.ResourceFile;
import org.wso2.carbon.identity.core.util.IdentityDatabaseUtil;
import org.wso2.carbon.identity.core.util.IdentityTenantUtil;
import org.wso2.carbon.identity.event.event.Event;
import org.wso2.carbon.identity.event.services.IdentityEventService;
import org.wso2.carbon.identity.organization.management.application.OrgApplicationManager;
import org.wso2.carbon.identity.organization.management.service.OrganizationManager;
import org.wso2.carbon.identity.organization.management.service.exception.OrganizationManagementException;
import org.wso2.carbon.identity.organization.management.service.exception.OrganizationManagementServerException;
import org.wso2.carbon.identity.organization.management.service.model.BasicOrganization;
import org.wso2.carbon.identity.organization.management.service.util.Utils;
import org.wso2.carbon.user.api.TenantManager;
import org.wso2.carbon.user.api.UserRealmService;
import org.wso2.carbon.user.core.UserStoreException;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Paths;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.expectThrows;
import static org.wso2.carbon.base.MultitenantConstants.SUPER_TENANT_DOMAIN_NAME;
import static org.wso2.carbon.base.MultitenantConstants.SUPER_TENANT_ID;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.APPLICATION_BRANDING_RESOURCE_TYPE;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.APPLICATION_TYPE;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.BRANDING_RESOURCE_TYPE;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.CUSTOM_TEXT_RESOURCE_TYPE;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.CUSTOM_TYPE;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.DEFAULT_LOCALE;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.ORGANIZATION_TYPE;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.RESOURCE_NAME_SEPARATOR;
import static org.wso2.carbon.identity.branding.preference.management.core.constant.BrandingPreferenceMgtConstants.RESOURCE_NOT_EXISTS_ERROR_CODE;

/**
 * Unit tests for UIBrandingPreferenceResolverImpl.
 */
public class UIBrandingPreferenceResolverImplTest {

    @Mock
    private OrganizationManager organizationManager;
    @Mock
    private IdentityEventService identityEventService;
    @Mock
    private ConfigurationManager configurationManager;
    @Mock
    private OrgApplicationManager orgApplicationManager;
    @Mock
    private BrandedOrgCache brandedOrgCache;
    @Mock
    private BrandedAppCache brandedAppCache;
    @Mock
    private TextCustomizedOrgCache textCustomizedOrgCache;
    @Mock
    private TextCustomizedAppCache textCustomizedAppCache;
    @Mock
    private CustomContentPersistentDAO customContentPersistentDAO;
    @Mock
    private Connection connection;

    private MockedStatic<CustomContentPersistentFactory> mockedCustomContentPersistentFactory;
    private MockedStatic<IdentityDatabaseUtil> mockedIdentityDatabaseUtil;

    private UIBrandingPreferenceResolver brandingPreferenceResolver;

    private static final String ROOT_APP_ID = "fa9b9ac5-a429-49e2-9c51-4259c7ebe45e";
    private static final String ROOT_ORG_ID = "72b81cba-51c7-4dc1-91be-b267e177c17a";
    private static final String ROOT_TENANT_DOMAIN = "root-organization";
    private static final int ROOT_TENANT_ID = 1;
    private static final String PARENT_APP_ID = "1e2ef3df-e670-4339-9833-9df41dda7c96";
    private static final String PARENT_ORG_ID = "93d996f9-a5ba-4275-a52b-adaad9eba869";
    private static final int PARENT_TENANT_ID = 2;
    private static final String CHILD_APP_ID = "42ef1d92-add6-449b-8a3c-fc308d2a4eac";
    private static final String CHILD_ORG_ID = "30b701c6-e309-4241-b047-0c299c45d1a0";
    private static final int CHILD_TENANT_ID = 3;
    private static final String LOGIN_SCREEN = "login";

    @BeforeMethod
    public void setUp() throws Exception {

        openMocks(this);
        setCarbonHome();

        mockedCustomContentPersistentFactory = mockStatic(CustomContentPersistentFactory.class);
        mockedCustomContentPersistentFactory.when(CustomContentPersistentFactory::getCustomContentPersistentDAO)
                .thenReturn(customContentPersistentDAO);

        mockedIdentityDatabaseUtil = mockStatic(IdentityDatabaseUtil.class);
        DataSource dataSource = mock(DataSource.class);
        mockedIdentityDatabaseUtil.when(IdentityDatabaseUtil::getDataSource).thenReturn(dataSource);
        when(dataSource.getConnection()).thenReturn(connection);

        BrandingResolverComponentDataHolder.getInstance().setConfigurationManager(configurationManager);
        BrandingResolverComponentDataHolder.getInstance().setOrganizationManager(organizationManager);
        BrandingResolverComponentDataHolder.getInstance().setOrgApplicationManager(orgApplicationManager);

        BrandingPreferenceManagerComponentDataHolder.getInstance().setIdentityEventService(identityEventService);
        doNothing().when(identityEventService).handleEvent(any(Event.class));

        brandingPreferenceResolver =
                new UIBrandingPreferenceResolverImpl(brandedOrgCache, brandedAppCache, textCustomizedOrgCache,
                        textCustomizedAppCache);
    }

    @AfterMethod
    public void tearDown() {

        mockedCustomContentPersistentFactory.close();
        mockedIdentityDatabaseUtil.close();
    }

    @Test
    public void testResolveAppBrandingFromCurrentAppBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName = CHILD_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "51356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-app-branding-preference.json";

            mockBrandingPreferenceRetrieval(resourceName, resourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getName(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(), getPreferenceFromFile(resourceFileName));
        }
    }

    @Test
    public void testResolveAppBrandingFromCurrentOrgBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName =
                    String.valueOf(CHILD_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "61356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-org-branding-preference.json";

            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(), getPreferenceFromFile(resourceFileName));
        }
    }

    @Test
    public void testResolveAppBrandingFromParentAppBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName = PARENT_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "71356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-parent-app-branding-preference.json";

            mockAncestorOrgIdAndAppIdRetrieval();

            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            mockBrandingPreferenceRetrieval(resourceName, resourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getName(), PARENT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), PARENT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), PARENT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(),
                    getPreferenceFromFile("sample-parent-app-branding-preference-without-display-name.json"));
        }
    }

    @Test
    public void testResolveAppBrandingFromParentOrgBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            String resourceName =
                    String.valueOf(PARENT_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "81356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-parent-org-branding-preference.json";

            mockAncestorOrgIdAndAppIdRetrieval();

            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getName(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(),
                    getPreferenceFromFile("sample-parent-org-branding-preference-without-display-name.json"));
        }
    }

    @Test
    public void testResolveAppBrandingFromRootAppBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            String resourceName = ROOT_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "91356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-root-app-branding-preference.json";

            mockAncestorOrgIdAndAppIdRetrieval();

            when(organizationManager.resolveTenantDomain(ROOT_ORG_ID)).thenReturn(ROOT_TENANT_DOMAIN);
            when(organizationManager.getOrganizationDepthInHierarchy(ROOT_ORG_ID)).thenReturn(0);

            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            mockBrandingPreferenceRetrieval(resourceName, resourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getName(), ROOT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), ROOT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), ROOT_TENANT_DOMAIN);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), ROOT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(),
                    getPreferenceFromFile("sample-root-app-branding-preference-without-display-name.json"));
        }
    }

    @Test
    public void testResolveAppBrandingFromRootOrgBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            String resourceName =
                    String.valueOf(ROOT_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "11356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-root-org-branding-preference.json";

            mockAncestorOrgIdAndAppIdRetrieval();

            when(organizationManager.resolveTenantDomain(ROOT_ORG_ID)).thenReturn(ROOT_TENANT_DOMAIN);
            when(organizationManager.getOrganizationDepthInHierarchy(ROOT_ORG_ID)).thenReturn(0);

            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getName(), ROOT_TENANT_DOMAIN);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), ROOT_TENANT_DOMAIN);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), ROOT_TENANT_DOMAIN);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(),
                    getPreferenceFromFile("sample-root-org-branding-preference-without-display-name.json"));
        }
    }

    @Test
    public void testResolveAppBrandingRestrictedToPublishedWithPublishedCurrentAppBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName = CHILD_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "51356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-app-branding-preference.json";

            mockBrandingPreferenceRetrieval(resourceName, resourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, true);

            Assert.assertEquals(resolvedBrandingPreference.getName(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(), getPreferenceFromFile(resourceFileName));
        }
    }

    @Test
    public void testResolveAppBrandingRestrictedToPublishedWithUnpublishedCurrentAppBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName = CHILD_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "51356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-app-unpublished-branding-preference.json";

            mockBrandingPreferenceRetrieval(resourceName, resourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    resourceFileName);

            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                BrandingPreference resolvedBrandingPreference =
                        brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE,
                                true);

            });
        }
    }

    @Test
    public void testResolveAppBrandingWithUnpublishedCurrentAppBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName = CHILD_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "51356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-app-unpublished-branding-preference.json";

            mockBrandingPreferenceRetrieval(resourceName, resourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            /* Even the current app branding is unpublished, resolver should return it
              since restrictToPublished param is set to false. */
            Assert.assertEquals(resolvedBrandingPreference.getName(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), CHILD_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(), getPreferenceFromFile(resourceFileName));
        }
    }

    @Test
    public void testResolveAppBrandingRestrictedToPublishedWithPublishedCurrentOrgBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String appResourceName = CHILD_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String appResourceId = "51356f5e-e10b-49f2-87a6-f7f48e164374";
            String appResourceFileName = "sample-child-app-unpublished-branding-preference.json";

            // Mock unpublished current app branding.
            mockBrandingPreferenceRetrieval(appResourceName, appResourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    appResourceFileName);

            String orgResourceName =
                    String.valueOf(CHILD_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String orgResourceId = "61356f5e-e10b-49f2-87a6-f7f48e164374";
            String orgResourceFileName = "sample-child-org-branding-preference.json";

            // Mock published current org branding.
            mockBrandingPreferenceRetrieval(orgResourceName, orgResourceId, BRANDING_RESOURCE_TYPE,
                    orgResourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, true);

            // Resolver should return published org branding since restrictToPublished param is set to true.
            Assert.assertEquals(resolvedBrandingPreference.getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(), getPreferenceFromFile(orgResourceFileName));
        }
    }

    @Test
    public void testResolveAppBrandingRestrictedToPublishedWithNoPublishedBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            String resourceName =
                    String.valueOf(ROOT_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "11356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-root-org-unpublished-branding-preference.json";

            mockAncestorOrgIdAndAppIdRetrieval();

            when(organizationManager.resolveTenantDomain(ROOT_ORG_ID)).thenReturn(ROOT_TENANT_DOMAIN);
            when(organizationManager.getOrganizationDepthInHierarchy(ROOT_ORG_ID)).thenReturn(0);

            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                BrandingPreference resolvedBrandingPreference =
                        brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE,
                                true);
            });
        }
    }

    @Test
    public void testResolveAppBrandingWhenNoBrandingAvailable() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            mockAncestorOrgIdAndAppIdRetrieval();

            when(organizationManager.resolveTenantDomain(ROOT_ORG_ID)).thenReturn(ROOT_TENANT_DOMAIN);
            when(organizationManager.getOrganizationDepthInHierarchy(ROOT_ORG_ID)).thenReturn(0);

            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                BrandingPreference resolvedBrandingPreference =
                        brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE,
                                false);
            });
        }
    }

    @Test
    public void testResolveAppBrandingFromCacheWithAppLevelBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName = PARENT_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "12356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-parent-app-branding-preference.json";

            BrandedAppCacheEntry brandedAppCacheEntry =
                    new BrandedAppCacheEntry(PARENT_ORG_ID, PARENT_APP_ID, APPLICATION_TYPE);
            when(brandedAppCache.getValueFromCache(any(BrandedAppCacheKey.class), eq(CHILD_ORG_ID))).thenReturn(
                    brandedAppCacheEntry);
            mockBrandingPreferenceRetrieval(resourceName, resourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getName(), PARENT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), PARENT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), APPLICATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), PARENT_APP_ID);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(),
                    getPreferenceFromFile("sample-parent-app-branding-preference-without-display-name.json"));
        }
    }

    @Test
    public void testResolveAppBrandingFromCacheWithOrgLevelBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName =
                    String.valueOf(PARENT_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "13356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-parent-org-branding-preference.json";

            BrandedAppCacheEntry brandedAppCacheEntry =
                    new BrandedAppCacheEntry(PARENT_ORG_ID, null, ORGANIZATION_TYPE);
            when(brandedAppCache.getValueFromCache(any(BrandedAppCacheKey.class), eq(CHILD_ORG_ID))).thenReturn(
                    brandedAppCacheEntry);
            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getName(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(),
                    getPreferenceFromFile("sample-parent-org-branding-preference-without-display-name.json"));
        }
    }

    @Test
    public void testResolveOrgBrandingRestrictedToPublishedWithPublishedCurrentOrgBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName =
                    String.valueOf(CHILD_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "61356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-org-branding-preference.json";

            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(ORGANIZATION_TYPE, CHILD_ORG_ID, DEFAULT_LOCALE, true);

            Assert.assertEquals(resolvedBrandingPreference.getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(), getPreferenceFromFile(resourceFileName));
        }
    }

    @Test
    public void testResolveOrgBrandingRestrictedToPublishedWithUnpublishedCurrentOrgBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName =
                    String.valueOf(CHILD_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "61356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-org-unpublished-branding-preference.json";

            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                BrandingPreference resolvedBrandingPreference =
                        brandingPreferenceResolver.resolveBranding(ORGANIZATION_TYPE, CHILD_ORG_ID, DEFAULT_LOCALE,
                                true);
            });
        }
    }

    @Test
    public void testResolveOrgBrandingWithUnpublishedCurrentOrgBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName =
                    String.valueOf(CHILD_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "61356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-org-unpublished-branding-preference.json";

            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(ORGANIZATION_TYPE, CHILD_ORG_ID, DEFAULT_LOCALE, false);

            /* Even the current org branding is unpublished, resolver should return it
              since restrictToPublished param is set to false. */
            Assert.assertEquals(resolvedBrandingPreference.getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(), getPreferenceFromFile(resourceFileName));
        }
    }

    @Test
    public void testResolveOrgBrandingRestrictedToPublishedWithPublishedParentOrgBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            // Mock unpublished current org branding.
            String currentOrgResourceName =
                    String.valueOf(CHILD_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String currentOrgResourceId = "61356f5e-e10b-49f2-87a6-f7f48e164374";
            String currentOrgResourceFileName = "sample-child-org-unpublished-branding-preference.json";

            mockBrandingPreferenceRetrieval(currentOrgResourceName,
                    currentOrgResourceId, BRANDING_RESOURCE_TYPE, currentOrgResourceFileName);

            mockAncestorOrgIdAndAppIdRetrieval();

            // Mock published parent org branding.
            String parentOrdResourceName =
                    String.valueOf(PARENT_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String parentOrdResourceId = "81356f5e-e10b-49f2-87a6-f7f48e164374";
            String parentOrdResourceFileName = "sample-parent-org-branding-preference.json";

            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            mockBrandingPreferenceRetrieval(parentOrdResourceName, parentOrdResourceId, BRANDING_RESOURCE_TYPE,
                    parentOrdResourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(ORGANIZATION_TYPE, CHILD_ORG_ID, DEFAULT_LOCALE, true);

            // Resolver should return published parent org branding since restrictToPublished param is set to true.
            Assert.assertEquals(resolvedBrandingPreference.getName(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getName(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), PARENT_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(),
                    getPreferenceFromFile("sample-parent-org-branding-preference-without-display-name.json"));
        }
    }

    @Test
    public void testResolveOrgBrandingRestrictedToPublishedWithNoPublishedBranding() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            String resourceName =
                    String.valueOf(ROOT_TENANT_ID).toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "11356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-root-org-unpublished-branding-preference.json";

            mockAncestorOrgIdAndAppIdRetrieval();

            when(organizationManager.resolveTenantDomain(ROOT_ORG_ID)).thenReturn(ROOT_TENANT_DOMAIN);
            when(organizationManager.getOrganizationDepthInHierarchy(ROOT_ORG_ID)).thenReturn(0);

            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                BrandingPreference resolvedBrandingPreference =
                        brandingPreferenceResolver.resolveBranding(ORGANIZATION_TYPE, CHILD_ORG_ID, DEFAULT_LOCALE,
                                true);
            });
        }
    }

    @Test(description = "Test transaction errors while getting branding preference.")
    public void testTransactionErrorsWhileGettingBrandingPreference() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceName = CHILD_APP_ID.toLowerCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "51356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-app-branding-preference.json";

            // Test when resource files are not available.
            ResourceFile resourceFile = mock(ResourceFile.class);
            when(resourceFile.getId()).thenReturn(null);
            when(configurationManager.getFiles(APPLICATION_BRANDING_RESOURCE_TYPE, resourceName)).thenReturn(
                    new ArrayList<ResourceFile>() {{
                        add(resourceFile);
                    }});
            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);
            });
            when(resourceFile.getId()).thenReturn("file-id");
            when(configurationManager.getFileById(APPLICATION_BRANDING_RESOURCE_TYPE, resourceName, "file-id"))
                    .thenReturn(null);
            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);
            });

            // Test failure when getting custom content.
            mockBrandingPreferenceRetrieval(resourceName, resourceId, APPLICATION_BRANDING_RESOURCE_TYPE,
                    resourceFileName);
            doThrow(BrandingPreferenceMgtServerException.class).when(customContentPersistentDAO)
                    .getCustomContent(anyString(), anyString());
            assertThrows(BrandingPreferenceMgtServerException.class,
                    () -> brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID,
                            DEFAULT_LOCALE, false));

            // Test the IOException when building the preference.
            try (MockedStatic<IOUtils> mockedIOUtils = mockStatic(IOUtils.class)) {
                mockedIOUtils.when(() -> IOUtils.toString(any(InputStream.class), any(Charset.class)))
                        .thenThrow(IOException.class);
                assertThrows(BrandingPreferenceMgtServerException.class, () -> {
                    brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);
                });
            }

            // Test failure when getting files from config store.
            doThrow(ConfigurationManagementException.class).when(configurationManager)
                    .getFiles(APPLICATION_BRANDING_RESOURCE_TYPE, resourceName);
            assertThrows(BrandingPreferenceMgtServerException.class, () -> {
                brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);
            });
            doThrow(new ConfigurationManagementException("error", RESOURCE_NOT_EXISTS_ERROR_CODE)).when(
                    configurationManager).getFiles(APPLICATION_BRANDING_RESOURCE_TYPE, resourceName);
            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);
            });
            doThrow(RuntimeException.class).when(configurationManager)
                    .getFiles(APPLICATION_BRANDING_RESOURCE_TYPE, resourceName);
            assertThrows(BrandingPreferenceMgtClientException.class, () -> {
                brandingPreferenceResolver.resolveBranding(APPLICATION_TYPE, CHILD_APP_ID, DEFAULT_LOCALE, false);
            });
        }
    }
                         
    @Test(description = "Test resolveBranding uses accessing org as the effective org when accessing org ID is set.")
    public void testResolveBrandingUsesAccessingOrgIdAsEffectiveOrg() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(ROOT_TENANT_DOMAIN, ROOT_TENANT_ID, ROOT_ORG_ID);
            PrivilegedCarbonContext.getThreadLocalCarbonContext().setAccessingOrganizationId(CHILD_ORG_ID);

            when(organizationManager.resolveTenantDomain(CHILD_ORG_ID)).thenReturn(CHILD_ORG_ID);

            String resourceName = String.valueOf(CHILD_TENANT_ID) + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE;
            String resourceId = "61356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-org-branding-preference.json";
            mockBrandingPreferenceRetrieval(resourceName, resourceId, BRANDING_RESOURCE_TYPE, resourceFileName);

            BrandingPreference resolvedBrandingPreference =
                    brandingPreferenceResolver.resolveBranding(ORGANIZATION_TYPE, CHILD_ORG_ID, DEFAULT_LOCALE, false);

            Assert.assertEquals(resolvedBrandingPreference.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedBrandingPreference.getResolvedFrom().getApplication(), null);
            Assert.assertEquals(resolvedBrandingPreference.getPreference(), getPreferenceFromFile(resourceFileName));
        }
    }

    @Test(description = "Test resolveBranding throws server exception when accessing org's tenant resolution fails.")
    public void testResolveBrandingThrowsServerExceptionWhenAccessingOrgTenantResolutionFails() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(ROOT_TENANT_DOMAIN, ROOT_TENANT_ID, ROOT_ORG_ID);
            PrivilegedCarbonContext.getThreadLocalCarbonContext().setAccessingOrganizationId(CHILD_ORG_ID);

            when(organizationManager.resolveTenantDomain(CHILD_ORG_ID))
                    .thenThrow(new OrganizationManagementException("error"));

            assertThrows(BrandingPreferenceMgtServerException.class, () ->
                    brandingPreferenceResolver.resolveBranding(ORGANIZATION_TYPE, CHILD_ORG_ID, DEFAULT_LOCALE,
                            false));
        }
    }

    @Test(description = "Test resolveCustomText throws server exception when accessing org's tenant resolution fails.")
    public void testResolveCustomTextThrowsServerExceptionWhenAccessingOrgTenantResolutionFails() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(ROOT_TENANT_DOMAIN, ROOT_TENANT_ID, ROOT_ORG_ID);
            PrivilegedCarbonContext.getThreadLocalCarbonContext().setAccessingOrganizationId(CHILD_ORG_ID);

            when(organizationManager.resolveTenantDomain(CHILD_ORG_ID))
                    .thenThrow(new OrganizationManagementException("error"));

            assertThrows(BrandingPreferenceMgtServerException.class, () ->
                    brandingPreferenceResolver.resolveCustomText(ORGANIZATION_TYPE, CHILD_ORG_ID, "LOGIN",
                            DEFAULT_LOCALE));
        }
    }

    @Test(description = "Test resolveCustomText uses accessing org as the effective org when accessing org ID is set.")
    public void testResolveCustomTextUsesAccessingOrgIdAsEffectiveOrg() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(ROOT_TENANT_DOMAIN, ROOT_TENANT_ID, ROOT_ORG_ID);
            PrivilegedCarbonContext.getThreadLocalCarbonContext().setAccessingOrganizationId(CHILD_ORG_ID);

            when(organizationManager.resolveTenantDomain(CHILD_ORG_ID)).thenReturn(CHILD_ORG_ID);

            String screen = "LOGIN";
            String resourceName = screen + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE.toLowerCase();
            String resourceId = "71356f5e-e10b-49f2-87a6-f7f48e164374";
            String resourceFileName = "sample-child-org-custom-text.json";
            mockBrandingPreferenceRetrieval(resourceName, resourceId, CUSTOM_TEXT_RESOURCE_TYPE, resourceFileName);

            CustomText resolvedCustomText =
                    brandingPreferenceResolver.resolveCustomText(ORGANIZATION_TYPE, CHILD_ORG_ID, screen,
                            DEFAULT_LOCALE);

            Assert.assertEquals(resolvedCustomText.getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedCustomText.getLocale(), DEFAULT_LOCALE);
            Assert.assertEquals(resolvedCustomText.getScreen(), screen);
            Assert.assertEquals(resolvedCustomText.getResolvedFrom().getType(), ORGANIZATION_TYPE);
            Assert.assertEquals(resolvedCustomText.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertEquals(resolvedCustomText.getResolvedFrom().getApplication(), null);
        }
    }

    @Test
    public void testResolveCustomTextThrowsServerExceptionWhenOrgIdResolutionFails() throws Exception {

        String tenantDomain = CHILD_ORG_ID;
        String name = "orgName";
        String screen = "LOGIN";

        try (MockedStatic<PrivilegedCarbonContext> mockedContext = mockStatic(PrivilegedCarbonContext.class)) {
            PrivilegedCarbonContext context = mock(PrivilegedCarbonContext.class);
            mockedContext.when(PrivilegedCarbonContext::getThreadLocalCarbonContext).thenReturn(context);
            when(context.getOrganizationId()).thenReturn("");
            when(context.getTenantDomain()).thenReturn(tenantDomain);

            when(organizationManager.resolveOrganizationId(tenantDomain))
                    .thenThrow(new OrganizationManagementException("error"));

            UIBrandingPreferenceResolverImpl resolver =
                    new UIBrandingPreferenceResolverImpl(brandedOrgCache, brandedAppCache, textCustomizedOrgCache);

            assertThrows(BrandingPreferenceMgtException.class, () -> {
                resolver.resolveCustomText(ORGANIZATION_TYPE, name, screen, DEFAULT_LOCALE);
            });
        }
    }

    @Test
    public void testResolveAppCustomTextFromCurrentAppCustomText() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceFileName = "sample-child-app-custom-text.json";
            mockBrandingPreferenceRetrieval(getAppCustomTextResourceName(CHILD_APP_ID),
                    "a1356f5e-e10b-49f2-87a6-f7f48e164374", APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE, resourceFileName);
            // Org custom text is also available, but the app custom text should take precedence.
            mockBrandingPreferenceRetrieval(getOrgCustomTextResourceName(), "a2356f5e-e10b-49f2-87a6-f7f48e164374",
                    CUSTOM_TEXT_RESOURCE_TYPE, "sample-child-org-custom-text.json");

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, APPLICATION_TYPE, CHILD_ORG_ID, CHILD_APP_ID,
                    resourceFileName);
            verify(textCustomizedAppCache).addToCacheOnRead(any(TextCustomizedAppCacheKey.class),
                    any(TextCustomizedAppCacheEntry.class), eq(CHILD_ORG_ID));
        }
    }

    @Test
    public void testResolveAppCustomTextFromCurrentOrgCustomText() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            String resourceFileName = "sample-child-org-custom-text.json";
            mockBrandingPreferenceRetrieval(getOrgCustomTextResourceName(), "b1356f5e-e10b-49f2-87a6-f7f48e164374",
                    CUSTOM_TEXT_RESOURCE_TYPE, resourceFileName);

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, ORGANIZATION_TYPE, CHILD_ORG_ID, null, resourceFileName);
        }
    }

    @Test
    public void testResolveAppCustomTextFromParentAppCustomText() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgIdAndAppIdRetrieval();
            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            String resourceFileName = "sample-parent-app-custom-text.json";
            mockBrandingPreferenceRetrieval(getAppCustomTextResourceName(PARENT_APP_ID),
                    "c1356f5e-e10b-49f2-87a6-f7f48e164374", APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE, resourceFileName);

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, APPLICATION_TYPE, PARENT_ORG_ID, PARENT_APP_ID,
                    resourceFileName);
        }
    }

    @Test
    public void testResolveAppCustomTextFromParentOrgCustomText() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgIdAndAppIdRetrieval();
            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);

            String resourceFileName = "sample-parent-org-custom-text.json";
            mockBrandingPreferenceRetrieval(getOrgCustomTextResourceName(), "d1356f5e-e10b-49f2-87a6-f7f48e164374",
                    CUSTOM_TEXT_RESOURCE_TYPE, resourceFileName);
            // The org custom text is only available in the parent org.
            when(configurationManager.getFiles(CUSTOM_TEXT_RESOURCE_TYPE, getOrgCustomTextResourceName()))
                    .thenAnswer(invocation -> PARENT_ORG_ID.equals(PrivilegedCarbonContext
                            .getThreadLocalCarbonContext().getTenantDomain()) ?
                            getResourceFiles(getOrgCustomTextResourceName(), "d1356f5e-e10b-49f2-87a6-f7f48e164374",
                                    CUSTOM_TEXT_RESOURCE_TYPE) : new ArrayList<>());

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, ORGANIZATION_TYPE, PARENT_ORG_ID, null, resourceFileName);
        }
    }

    @Test
    public void testResolveAppCustomTextWhenNoCustomTextAvailable() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgIdAndAppIdRetrieval();
            when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
            when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);
            when(organizationManager.resolveTenantDomain(ROOT_ORG_ID)).thenReturn(ROOT_TENANT_DOMAIN);
            when(organizationManager.getOrganizationDepthInHierarchy(ROOT_ORG_ID)).thenReturn(0);

            assertThrows(BrandingPreferenceMgtClientException.class, () -> brandingPreferenceResolver
                    .resolveCustomText(APPLICATION_TYPE, CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE));
            // The miss is cached to avoid resolving the hierarchy again.
            verify(textCustomizedAppCache).addToCacheOnRead(any(TextCustomizedAppCacheKey.class),
                    any(TextCustomizedAppCacheEntry.class), eq(CHILD_ORG_ID));
        }
    }

    @Test
    public void testResolveAppCustomTextFromCache() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            when(textCustomizedAppCache.getValueFromCache(any(TextCustomizedAppCacheKey.class), eq(CHILD_ORG_ID)))
                    .thenReturn(new TextCustomizedAppCacheEntry(PARENT_ORG_ID, PARENT_APP_ID, APPLICATION_TYPE));
            String resourceFileName = "sample-parent-app-custom-text.json";
            mockBrandingPreferenceRetrieval(getAppCustomTextResourceName(PARENT_APP_ID),
                    "e1356f5e-e10b-49f2-87a6-f7f48e164374", APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE, resourceFileName);

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, APPLICATION_TYPE, PARENT_ORG_ID, PARENT_APP_ID,
                    resourceFileName);
            // The hierarchy is not traversed when the resolved source is available in the cache.
            verify(organizationManager, never()).getAncestorOrganizationIds(anyString());
        }
    }

    @Test
    public void testResolveAppCustomTextWithoutApplicationId() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            assertThrows(BrandingPreferenceMgtClientException.class, () -> brandingPreferenceResolver
                    .resolveCustomText(APPLICATION_TYPE, " ", LOGIN_SCREEN, DEFAULT_LOCALE));
        }
    }

    @Test
    public void testClearCustomTextResolverCacheHierarchyClearsAppCustomTextCache() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            brandingPreferenceResolver.clearCustomTextResolverCacheHierarchy(CHILD_ORG_ID, LOGIN_SCREEN,
                    DEFAULT_LOCALE);

            verify(textCustomizedAppCache).clear(CHILD_ORG_ID);
        }
    }

    @Test
    public void testClearAppCustomTextResolverCacheHierarchyClearsOnlyAppCustomTextCache() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(PARENT_ORG_ID, PARENT_TENANT_ID, PARENT_ORG_ID);
            BasicOrganization childOrganization = new BasicOrganization();
            childOrganization.setId(CHILD_ORG_ID);
            childOrganization.setCreated("2026-01-01T00:00:00Z");
            when(organizationManager.getOrganizations(anyInt(), any(), any(), any(), any(), anyBoolean()))
                    .thenReturn(Collections.singletonList(childOrganization))
                    .thenReturn(Collections.emptyList());
            when(organizationManager.resolveTenantDomain(CHILD_ORG_ID)).thenReturn(CHILD_ORG_ID);

            brandingPreferenceResolver.clearAppCustomTextResolverCacheHierarchy(PARENT_ORG_ID);

            verify(textCustomizedAppCache).clear(PARENT_ORG_ID);
            // Child organizations are cleared asynchronously.
            verify(textCustomizedAppCache, timeout(5000)).clear(CHILD_ORG_ID);
            verify(textCustomizedOrgCache, never()).clear(anyString());
            verify(textCustomizedOrgCache, never()).clearCacheEntry(any(), anyString());
        }
    }

    @Test
    public void testResolveAppCustomTextFromRootAppCustomText() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();

            String resourceFileName = "sample-parent-app-custom-text.json";
            mockCustomTextInTenants(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE, getAppCustomTextResourceName(ROOT_APP_ID),
                    Collections.singletonMap(ROOT_TENANT_DOMAIN, resourceFileName));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, APPLICATION_TYPE, ROOT_TENANT_DOMAIN, ROOT_APP_ID,
                    resourceFileName);
        }
    }

    @Test
    public void testResolveAppCustomTextFromRootOrgCustomText() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();

            String resourceFileName = "sample-parent-org-custom-text.json";
            mockCustomTextInTenants(CUSTOM_TEXT_RESOURCE_TYPE, getOrgCustomTextResourceName(),
                    Collections.singletonMap(ROOT_TENANT_DOMAIN, resourceFileName));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, ORGANIZATION_TYPE, ROOT_TENANT_DOMAIN, null,
                    resourceFileName);
        }
    }

    @Test
    public void testResolveAppCustomTextPrefersSharedAppOverOrgInSameAncestor() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();

            String resourceFileName = "sample-parent-app-custom-text.json";
            mockCustomTextInTenants(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE,
                    getAppCustomTextResourceName(PARENT_APP_ID),
                    Collections.singletonMap(PARENT_ORG_ID, resourceFileName));
            mockCustomTextInTenants(CUSTOM_TEXT_RESOURCE_TYPE, getOrgCustomTextResourceName(),
                    Collections.singletonMap(PARENT_ORG_ID, "sample-parent-org-custom-text.json"));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, APPLICATION_TYPE, PARENT_ORG_ID, PARENT_APP_ID,
                    resourceFileName);
        }
    }

    @Test
    public void testResolveAppCustomTextPrefersCurrentOrgOverAncestorApp() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();

            String resourceFileName = "sample-child-org-custom-text.json";
            mockCustomTextInTenants(CUSTOM_TEXT_RESOURCE_TYPE, getOrgCustomTextResourceName(),
                    Collections.singletonMap(CHILD_ORG_ID, resourceFileName));
            mockCustomTextInTenants(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE,
                    getAppCustomTextResourceName(PARENT_APP_ID),
                    Collections.singletonMap(PARENT_ORG_ID, "sample-parent-app-custom-text.json"));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            // The custom text of the current organization takes precedence over the ancestor applications.
            assertResolvedCustomText(resolvedCustomText, ORGANIZATION_TYPE, CHILD_ORG_ID, null, resourceFileName);
            verify(organizationManager, never()).getAncestorOrganizationIds(anyString());
        }
    }

    @Test
    public void testResolveAppCustomTextSkipsAncestorWhereAppIsNotShared() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();
            // The application is not shared with the parent organization.
            Map<String, String> ancestorAppIds = new HashMap<>();
            ancestorAppIds.put(CHILD_ORG_ID, CHILD_APP_ID);
            ancestorAppIds.put(ROOT_ORG_ID, ROOT_APP_ID);
            when(orgApplicationManager.getAncestorAppIds(CHILD_APP_ID, CHILD_ORG_ID)).thenReturn(ancestorAppIds);

            String resourceFileName = "sample-parent-app-custom-text.json";
            mockCustomTextInTenants(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE, getAppCustomTextResourceName(ROOT_APP_ID),
                    Collections.singletonMap(ROOT_TENANT_DOMAIN, resourceFileName));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, APPLICATION_TYPE, ROOT_TENANT_DOMAIN, ROOT_APP_ID,
                    resourceFileName);
            // The parent organization custom text is still checked even though the app is not shared with it.
            verify(configurationManager, never()).getFiles(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE,
                    getAppCustomTextResourceName(PARENT_APP_ID));
        }
    }

    @Test
    public void testResolveAppCustomTextWhenAncestorAppIdsAreNotAvailable() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();
            when(orgApplicationManager.getAncestorAppIds(CHILD_APP_ID, CHILD_ORG_ID)).thenReturn(null);

            String resourceFileName = "sample-parent-org-custom-text.json";
            mockCustomTextInTenants(CUSTOM_TEXT_RESOURCE_TYPE, getOrgCustomTextResourceName(),
                    Collections.singletonMap(PARENT_ORG_ID, resourceFileName));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, ORGANIZATION_TYPE, PARENT_ORG_ID, null, resourceFileName);
        }
    }

    @Test
    public void testResolveAppCustomTextStopsAtSubOrgStartLevel() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class);
             MockedStatic<Utils> mockedUtils = mockStatic(Utils.class, CALLS_REAL_METHODS)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();
            // Sub organizations start from level 2. Hence the root organization at depth 0 is not considered.
            mockedUtils.when(Utils::getSubOrgStartLevel).thenReturn(2);

            mockCustomTextInTenants(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE, getAppCustomTextResourceName(ROOT_APP_ID),
                    Collections.singletonMap(ROOT_TENANT_DOMAIN, "sample-parent-app-custom-text.json"));

            assertThrows(BrandingPreferenceMgtClientException.class, () -> brandingPreferenceResolver
                    .resolveCustomText(APPLICATION_TYPE, CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE));
            verify(organizationManager, never()).resolveTenantDomain(ROOT_ORG_ID);
        }
    }

    @Test
    public void testResolveAppCustomTextIncludesAncestorAtSubOrgStartLevel() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class);
             MockedStatic<Utils> mockedUtils = mockStatic(Utils.class, CALLS_REAL_METHODS)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();
            // Sub organizations start from level 2. Hence the parent organization at depth 1 is the root organization.
            mockedUtils.when(Utils::getSubOrgStartLevel).thenReturn(2);

            String resourceFileName = "sample-parent-app-custom-text.json";
            mockCustomTextInTenants(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE,
                    getAppCustomTextResourceName(PARENT_APP_ID),
                    Collections.singletonMap(PARENT_ORG_ID, resourceFileName));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, APPLICATION_TYPE, PARENT_ORG_ID, PARENT_APP_ID,
                    resourceFileName);
        }
    }

    @Test
    public void testResolveAppCustomTextCachesResolvedSource() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockAncestorOrgHierarchy();
            mockCustomTextInTenants(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE,
                    getAppCustomTextResourceName(PARENT_APP_ID),
                    Collections.singletonMap(PARENT_ORG_ID, "sample-parent-app-custom-text.json"));

            brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE, CHILD_APP_ID, LOGIN_SCREEN,
                    DEFAULT_LOCALE);

            ArgumentCaptor<TextCustomizedAppCacheKey> keyCaptor =
                    ArgumentCaptor.forClass(TextCustomizedAppCacheKey.class);
            ArgumentCaptor<TextCustomizedAppCacheEntry> entryCaptor =
                    ArgumentCaptor.forClass(TextCustomizedAppCacheEntry.class);
            verify(textCustomizedAppCache).addToCacheOnRead(keyCaptor.capture(), entryCaptor.capture(),
                    eq(CHILD_ORG_ID));
            // The cache is keyed by the requested app and the resolved source is the shared app in the parent org.
            Assert.assertEquals(keyCaptor.getValue(), new TextCustomizedAppCacheKey(CHILD_APP_ID,
                    getOrgCustomTextResourceName()));
            Assert.assertEquals(entryCaptor.getValue().getCustomTextResolvedTenant(), PARENT_ORG_ID);
            Assert.assertEquals(entryCaptor.getValue().getCustomTextResolvedAppId(), PARENT_APP_ID);
            Assert.assertEquals(entryCaptor.getValue().getResolvedCustomTextType(), APPLICATION_TYPE);
        }
    }

    @Test
    public void testResolveAppCustomTextFromCacheWithOrgSource() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            when(textCustomizedAppCache.getValueFromCache(any(TextCustomizedAppCacheKey.class), eq(CHILD_ORG_ID)))
                    .thenReturn(new TextCustomizedAppCacheEntry(PARENT_ORG_ID, null, ORGANIZATION_TYPE));
            String resourceFileName = "sample-parent-org-custom-text.json";
            mockCustomTextInTenants(CUSTOM_TEXT_RESOURCE_TYPE, getOrgCustomTextResourceName(),
                    Collections.singletonMap(PARENT_ORG_ID, resourceFileName));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE,
                    CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE);

            assertResolvedCustomText(resolvedCustomText, ORGANIZATION_TYPE, PARENT_ORG_ID, null, resourceFileName);
            verify(organizationManager, never()).getAncestorOrganizationIds(anyString());
            verify(textCustomizedAppCache, never()).addToCacheOnRead(any(), any(), anyString());
        }
    }

    @Test
    public void testResolveAppCustomTextFromCacheWhenCachedSourceIsMissing() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);

            when(textCustomizedAppCache.getValueFromCache(any(TextCustomizedAppCacheKey.class), eq(CHILD_ORG_ID)))
                    .thenReturn(new TextCustomizedAppCacheEntry(CHILD_ORG_ID, CHILD_APP_ID, APPLICATION_TYPE));

            // A cached miss returns not found without traversing the hierarchy again.
            assertThrows(BrandingPreferenceMgtClientException.class, () -> brandingPreferenceResolver
                    .resolveCustomText(APPLICATION_TYPE, CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE));
            verify(organizationManager, never()).getAncestorOrganizationIds(anyString());
        }
    }

    @Test
    public void testResolveAppCustomTextInRootOrganization() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(SUPER_TENANT_DOMAIN_NAME, SUPER_TENANT_ID, ROOT_ORG_ID);

            assertThrows(BrandingPreferenceMgtClientException.class, () -> brandingPreferenceResolver
                    .resolveCustomText(APPLICATION_TYPE, ROOT_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE));
            // The root organization has no ancestors to resolve from, and the miss is cached.
            verify(organizationManager, never()).getAncestorOrganizationIds(anyString());
            verify(textCustomizedAppCache).addToCacheOnRead(any(TextCustomizedAppCacheKey.class),
                    any(TextCustomizedAppCacheEntry.class), eq(SUPER_TENANT_DOMAIN_NAME));
        }
    }

    @Test
    public void testResolveAppCustomTextWhenOrganizationHasNoAncestors() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            when(organizationManager.getAncestorOrganizationIds(CHILD_ORG_ID))
                    .thenReturn(Collections.singletonList(CHILD_ORG_ID));

            assertThrows(BrandingPreferenceMgtClientException.class, () -> brandingPreferenceResolver
                    .resolveCustomText(APPLICATION_TYPE, CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE));
            verify(orgApplicationManager, never()).getAncestorAppIds(anyString(), anyString());
        }
    }

    @Test
    public void testResolveAppCustomTextThrowsServerExceptionWhenAncestorLookupFails() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            OrganizationManagementServerException cause = new OrganizationManagementServerException("error", "error");
            when(organizationManager.getAncestorOrganizationIds(CHILD_ORG_ID)).thenThrow(cause);

            BrandingPreferenceMgtServerException exception = expectThrows(BrandingPreferenceMgtServerException.class,
                    () -> brandingPreferenceResolver.resolveCustomText(APPLICATION_TYPE, CHILD_APP_ID, LOGIN_SCREEN,
                            DEFAULT_LOCALE));
            // The root cause is kept in the server exception.
            Assert.assertSame(exception.getCause(), cause);
            verify(textCustomizedAppCache, never()).addToCacheOnRead(any(), any(), anyString());
        }
    }

    @Test
    public void testResolveAppCustomTextThrowsServerExceptionWhenConfigStoreFails() throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            when(configurationManager.getFiles(APPLICATION_CUSTOM_TEXT_RESOURCE_TYPE,
                    getAppCustomTextResourceName(CHILD_APP_ID)))
                    .thenThrow(new ConfigurationManagementException("error", "CONFIGM_00001"));

            assertThrows(BrandingPreferenceMgtServerException.class, () -> brandingPreferenceResolver
                    .resolveCustomText(APPLICATION_TYPE, CHILD_APP_ID, LOGIN_SCREEN, DEFAULT_LOCALE));
            verify(textCustomizedAppCache, never()).addToCacheOnRead(any(), any(), anyString());
        }
    }

    @DataProvider(name = "orgCustomTextTypeDataProvider")
    public Object[][] orgCustomTextTypeDataProvider() {

        return new Object[][]{
                {ORGANIZATION_TYPE},
                {CUSTOM_TYPE}
        };
    }

    @Test(dataProvider = "orgCustomTextTypeDataProvider")
    public void testResolveOrgCustomTextKeepsRequestedTypeAsResolvedType(String type) throws Exception {

        try (MockedStatic<OSGiDataHolder> mockedOSGiDataHolder = mockStatic(OSGiDataHolder.class)) {
            mockOSGiDataHolder(mockedOSGiDataHolder);
            setCarbonContextForTenant(CHILD_ORG_ID, CHILD_TENANT_ID, CHILD_ORG_ID);
            mockCustomTextInTenants(CUSTOM_TEXT_RESOURCE_TYPE, getOrgCustomTextResourceName(),
                    Collections.singletonMap(CHILD_ORG_ID, "sample-child-org-custom-text.json"));

            CustomText resolvedCustomText = brandingPreferenceResolver.resolveCustomText(type, CHILD_ORG_ID,
                    LOGIN_SCREEN, DEFAULT_LOCALE);

            Assert.assertEquals(resolvedCustomText.getType(), type);
            Assert.assertEquals(resolvedCustomText.getResolvedFrom().getType(), type);
            Assert.assertEquals(resolvedCustomText.getResolvedFrom().getOrganization(), CHILD_ORG_ID);
            Assert.assertNull(resolvedCustomText.getResolvedFrom().getApplication());
        }
    }

    private void assertResolvedCustomText(CustomText resolvedCustomText, String resolvedType,
                                          String resolvedOrganization, String resolvedApplication,
                                          String resourceFileName) throws IOException {

        Assert.assertEquals(resolvedCustomText.getType(), APPLICATION_TYPE);
        Assert.assertEquals(resolvedCustomText.getName(), CHILD_APP_ID);
        Assert.assertEquals(resolvedCustomText.getScreen(), LOGIN_SCREEN);
        Assert.assertEquals(resolvedCustomText.getLocale(), DEFAULT_LOCALE);
        Assert.assertEquals(resolvedCustomText.getResolvedFrom().getType(), resolvedType);
        Assert.assertEquals(resolvedCustomText.getResolvedFrom().getOrganization(), resolvedOrganization);
        Assert.assertEquals(resolvedCustomText.getResolvedFrom().getApplication(), resolvedApplication);
        Assert.assertEquals(resolvedCustomText.getPreference(), getPreferenceFromFile(resourceFileName));
    }

    private String getAppCustomTextResourceName(String appId) {

        return appId.toLowerCase() + RESOURCE_NAME_SEPARATOR + getOrgCustomTextResourceName();
    }

    private String getOrgCustomTextResourceName() {

        return LOGIN_SCREEN.toUpperCase() + RESOURCE_NAME_SEPARATOR + DEFAULT_LOCALE.toLowerCase();
    }

    private void mockOSGiDataHolder(MockedStatic<OSGiDataHolder> mockedOSGiDataHolder)
            throws Exception {

        TenantManager tenantManager = mock(TenantManager.class);
        when(tenantManager.getTenantId(ROOT_TENANT_DOMAIN)).thenReturn(ROOT_TENANT_ID);
        when(tenantManager.getTenantId(PARENT_ORG_ID)).thenReturn(PARENT_TENANT_ID);
        when(tenantManager.getTenantId(CHILD_ORG_ID)).thenReturn(CHILD_TENANT_ID);

        UserRealmService userRealmService = mock(UserRealmService.class);
        when(userRealmService.getTenantManager()).thenReturn(tenantManager);

        OSGiDataHolder dataHolder = mock(OSGiDataHolder.class);
        when(dataHolder.getUserRealmService()).thenReturn(userRealmService);
        mockedOSGiDataHolder.when(OSGiDataHolder::getInstance).thenReturn(dataHolder);
    }

    private void mockBrandingPreferenceRetrieval(String resourceName, String resourceId, String resourceType,
                                                 String resourceFileName)
            throws ConfigurationManagementException, IOException {

        List<ResourceFile> resourceFiles =
                getResourceFiles(resourceName, resourceId, resourceType);
        when(configurationManager.getFiles(resourceType, resourceName)).thenReturn(resourceFiles);

        File sampleResourceFile = new File(getSamplesPath(resourceFileName));
        InputStream inputStream = FileUtils.openInputStream(sampleResourceFile);
        when(configurationManager.getFileById(resourceType, resourceName, resourceId)).thenReturn(inputStream);
    }

    private void mockAncestorOrgIdAndAppIdRetrieval() throws OrganizationManagementException {

        List<String> ancestorOrganizationIds = new ArrayList<>();
        ancestorOrganizationIds.add(CHILD_ORG_ID);
        ancestorOrganizationIds.add(PARENT_ORG_ID);
        ancestorOrganizationIds.add(ROOT_ORG_ID);
        when(organizationManager.getAncestorOrganizationIds(CHILD_ORG_ID)).thenReturn(
                ancestorOrganizationIds);

        Map<String, String> ancestorAppIds = new HashMap<>();
        ancestorAppIds.put(CHILD_ORG_ID, CHILD_APP_ID);
        ancestorAppIds.put(PARENT_ORG_ID, PARENT_APP_ID);
        ancestorAppIds.put(ROOT_ORG_ID, ROOT_APP_ID);
        when(orgApplicationManager.getAncestorAppIds(CHILD_APP_ID, CHILD_ORG_ID)).thenReturn(ancestorAppIds);
    }

    private void setCarbonContextForTenant(String tenantDomain, int tenantId, String organizationId)
            throws UserStoreException {

        PrivilegedCarbonContext.startTenantFlow();
        PrivilegedCarbonContext.getThreadLocalCarbonContext().setTenantDomain(tenantDomain);
        PrivilegedCarbonContext.getThreadLocalCarbonContext().setTenantId(tenantId);
        PrivilegedCarbonContext.getThreadLocalCarbonContext().setOrganizationId(organizationId);
        InMemoryRealmService testSessionRealmService = new InMemoryRealmService(tenantId);
        IdentityTenantUtil.setRealmService(testSessionRealmService);
    }

    private void setCarbonHome() {

        String carbonHome = Paths.get(System.getProperty("user.dir"), "target", "test-classes", "repository").
                toString();
        System.setProperty(CarbonBaseConstants.CARBON_HOME, carbonHome);
        System.setProperty(CarbonBaseConstants.CARBON_CONFIG_DIR_PATH, Paths.get(carbonHome, "conf").toString());
    }

    private Object getPreferenceFromFile(String filename) throws IOException {

        File sampleResourceFile = new File(getSamplesPath(filename));
        InputStream fileStream = FileUtils.openInputStream(sampleResourceFile);
        String preferencesJSON = convertInputStreamToString(fileStream);
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(preferencesJSON, Object.class);
    }

    private String getSamplesPath(String sampleName) {

        if (StringUtils.isNotBlank(sampleName)) {
            return Paths.get(System.getProperty("user.dir"), "src", "test", "resources", "samples",
                    sampleName).toString();
        }
        throw new IllegalArgumentException("Sample name cannot be empty.");
    }

    private String convertInputStreamToString(InputStream inputStream) throws IOException {

        StringBuilder stringBuilder = new StringBuilder();
        String line;

        try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(inputStream))) {
            while ((line = bufferedReader.readLine()) != null) {
                stringBuilder.append(line);
            }
        }

        return stringBuilder.toString();
    }

    /**
     * Mock the child, parent and root organization hierarchy with the application shared to all of them.
     */
    private void mockAncestorOrgHierarchy() throws OrganizationManagementException {

        mockAncestorOrgIdAndAppIdRetrieval();
        when(organizationManager.resolveTenantDomain(PARENT_ORG_ID)).thenReturn(PARENT_ORG_ID);
        when(organizationManager.getOrganizationDepthInHierarchy(PARENT_ORG_ID)).thenReturn(1);
        when(organizationManager.resolveTenantDomain(ROOT_ORG_ID)).thenReturn(ROOT_TENANT_DOMAIN);
        when(organizationManager.getOrganizationDepthInHierarchy(ROOT_ORG_ID)).thenReturn(0);
    }

    /**
     * Mock a custom text resource that is only available in the given tenant domains.
     *
     * @param resourceType      Resource type of the custom text.
     * @param resourceName      Resource name of the custom text.
     * @param tenantToResource  Map of the tenant domains that have the resource to the sample file of the resource.
     */
    private void mockCustomTextInTenants(String resourceType, String resourceName,
                                         Map<String, String> tenantToResource)
            throws ConfigurationManagementException {

        when(configurationManager.getFiles(resourceType, resourceName)).thenAnswer(invocation -> {
            String tenantDomain = PrivilegedCarbonContext.getThreadLocalCarbonContext().getTenantDomain();
            return tenantToResource.containsKey(tenantDomain) ?
                    getResourceFiles(resourceName, tenantDomain + "-" + resourceName, resourceType) :
                    new ArrayList<>();
        });
        when(configurationManager.getFileById(eq(resourceType), eq(resourceName), anyString()))
                .thenAnswer(invocation -> {
                    String tenantDomain = PrivilegedCarbonContext.getThreadLocalCarbonContext().getTenantDomain();
                    return FileUtils.openInputStream(new File(getSamplesPath(tenantToResource.get(tenantDomain))));
                });
    }

    private static List<ResourceFile> getResourceFiles(String resourceName, String resourceId, String resourceType) {

        List<ResourceFile> resourceFiles = new ArrayList<>();
        ResourceFile resourceFile = new ResourceFile();
        resourceFile.setName(resourceName);
        resourceFile.setId(resourceId);
        resourceFile.setPath("/resource/" + resourceType + "/" + resourceName + "/file/" + resourceId);
        resourceFiles.add(resourceFile);
        return resourceFiles;
    }
}
