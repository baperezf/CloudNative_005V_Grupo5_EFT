import { BrowserCacheLocation, PublicClientApplication } from '@azure/msal-browser';

const {
    VITE_ENTRA_CLIENT_ID,
    VITE_ENTRA_TENANT_ID,
    VITE_ENTRA_REDIRECT_URI,
    VITE_ENTRA_POPUP_REDIRECT_URI,
    VITE_API_SCOPE,
} = import.meta.env;

const requiredSettings = {
    VITE_ENTRA_CLIENT_ID,
    VITE_ENTRA_TENANT_ID,
    VITE_ENTRA_REDIRECT_URI,
    VITE_ENTRA_POPUP_REDIRECT_URI,
    VITE_API_SCOPE,
};

const missingSettings = Object.entries(requiredSettings)
    .filter(([, value]) => !value)
    .map(([name]) => name);

if (missingSettings.length > 0) {
    throw new Error(`Missing MSAL environment settings: ${missingSettings.join(', ')}`);
}

export const msalConfig = {
    auth: {
        clientId: VITE_ENTRA_CLIENT_ID,
        authority: `https://login.microsoftonline.com/${VITE_ENTRA_TENANT_ID}`,
        redirectUri: VITE_ENTRA_REDIRECT_URI,
    },
    cache: {
        cacheLocation: BrowserCacheLocation.SessionStorage,
    },
};

export const apiScopes = {
    scopes: [VITE_API_SCOPE],
};

export const popupRedirectUri = VITE_ENTRA_POPUP_REDIRECT_URI;

export const loginRequest = {
    scopes: apiScopes.scopes,
    redirectUri: popupRedirectUri,
};

export const msalInstance = new PublicClientApplication(msalConfig);
