import { InteractionRequiredAuthError } from '@azure/msal-browser';
import { apiScopes, msalInstance, popupRedirectUri } from './authConfig';
import { createApiClient } from './apiClientCore';

async function acquireApiAccessToken() {
    const accounts = msalInstance.getAllAccounts();
    const account = msalInstance.getActiveAccount() ?? accounts[0];

    if (!account) {
        throw new Error('Inicia sesión con Microsoft Entra ID antes de llamar a la API.');
    }

    if (!msalInstance.getActiveAccount()) {
        msalInstance.setActiveAccount(account);
    }

    try {
        const result = await msalInstance.acquireTokenSilent({
            ...apiScopes,
            account,
        });
        return result.accessToken;
    } catch (error) {
        if (!(error instanceof InteractionRequiredAuthError)) {
            throw error;
        }

        const result = await msalInstance.acquireTokenPopup({
            ...apiScopes,
            account,
            redirectUri: popupRedirectUri,
        });
        if (result.account) {
            msalInstance.setActiveAccount(result.account);
        }
        return result.accessToken;
    }
}

const apiBaseUrl = import.meta.env.VITE_API_BASE_URL;

export const apiFetch = createApiClient({
    baseUrl: apiBaseUrl,
    getAccessToken: acquireApiAccessToken,
    fetchImplementation: (...args) => fetch(...args),
});
