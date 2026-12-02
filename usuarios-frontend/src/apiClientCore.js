export function createApiClient({
    baseUrl,
    getAccessToken,
    fetchImplementation = (...args) => fetch(...args),
}) {
    return async function apiFetch(path, options = {}) {
        if (!baseUrl) {
            throw new Error('VITE_API_BASE_URL no está configurado.');
        }

        const accessToken = await getAccessToken();
        const headers = new Headers(options.headers);
        headers.set('Authorization', `Bearer ${accessToken}`);

        const normalizedBaseUrl = baseUrl.replace(/\/+$/, '');
        return fetchImplementation(`${normalizedBaseUrl}${path}`, {
            ...options,
            headers,
        });
    };
}
