import assert from 'node:assert/strict';
import { test } from 'node:test';
import { createApiClient } from '../src/apiClientCore.js';

test('sends the Bearer token with every CRUD request', async () => {
    const requests = [];
    const token = 'eyJhbGciOiJSUzI1NiJ9.test-token';
    const apiFetch = createApiClient({
        baseUrl: 'http://localhost:8080',
        getAccessToken: async () => token,
        fetchImplementation: async (url, options) => {
            requests.push({ url, options });
            return { ok: true, status: 204 };
        },
    });

    await apiFetch('/api/v1/usuarios');
    await apiFetch('/api/v1/usuarios', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ nombre: 'Ana' }),
    });
    await apiFetch('/api/v1/usuarios/7', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ nombre: 'Ana' }),
    });
    await apiFetch('/api/v1/usuarios/7', { method: 'DELETE' });

    assert.deepEqual(
        requests.map(({ options }) => options.headers.get('Authorization')),
        Array(4).fill(`Bearer ${token}`),
    );
    assert.deepEqual(
        requests.map(({ options }) => options.method ?? 'GET'),
        ['GET', 'POST', 'PUT', 'DELETE'],
    );
    assert.deepEqual(
        requests.map(({ url }) => url),
        [
            'http://localhost:8080/api/v1/usuarios',
            'http://localhost:8080/api/v1/usuarios',
            'http://localhost:8080/api/v1/usuarios/7',
            'http://localhost:8080/api/v1/usuarios/7',
        ],
    );
});
