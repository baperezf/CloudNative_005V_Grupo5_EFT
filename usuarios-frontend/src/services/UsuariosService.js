import { apiFetch } from '../apiClient';

const API_PATH = '/api/v1/usuarios';

export async function getUsuarios() {
    const res = await apiFetch(API_PATH);
    if (!res.ok) {
        throw new Error(`Error al listar usuarios (${res.status})`);
    }
    return res.json();
}

export async function createUsuario(usuario) {
    const res = await apiFetch(API_PATH, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(usuario),
    });
    if (!res.ok) {
        throw new Error(`Error al crear usuario (${res.status})`);
    }
    return res.json();
}

export async function updateUsuario(id, usuario) {
    const res = await apiFetch(`${API_PATH}/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(usuario),
    });
    if (!res.ok) {
        throw new Error(`Error al actualizar usuario (${res.status})`);
    }
    return res.json();
}

export async function deleteUsuario(id) {
    const res = await apiFetch(`${API_PATH}/${id}`, {
        method: 'DELETE',
    });
    if (!res.ok) {
        throw new Error(`Error al eliminar usuario (${res.status})`);
    }
}