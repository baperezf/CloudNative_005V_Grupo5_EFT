import { useState } from 'react';

const ESTADO_INICIAL = {
    nombre: '',
    email: '',
    rol: 'USUARIO',
    activo: true,
};

function crearEstadoFormulario(usuario) {
    if (!usuario) {
        return { ...ESTADO_INICIAL };
    }

    return {
        nombre: usuario.nombre ?? '',
        email: usuario.email ?? '',
        rol: usuario.rol ?? 'USUARIO',
        activo: Boolean(usuario.activo),
    };
}

export default function UsuarioForm({
    usuarioEditando,
    onGuardar,
    onCancelar,
    cargando,
    deshabilitado = false,
}) {
    const [form, setForm] = useState(() => crearEstadoFormulario(usuarioEditando));

    function handleChange(e) {
        const { name, value, type, checked } = e.target;
        setForm((prev) => ({
            ...prev,
            [name]: type === 'checkbox' ? checked : value,
        }));
    }

    function handleSubmit(e) {
        e.preventDefault();
        if (cargando || deshabilitado) {
            return;
        }
        onGuardar(form, usuarioEditando?.id ?? null);
        if (!usuarioEditando) {
            setForm(ESTADO_INICIAL);
        }
    }

    return (
        <form onSubmit={handleSubmit} style={{ marginBottom: '1.5rem', display: 'grid', gap: '0.75rem', maxWidth: '420px' }}>
            <h2>{usuarioEditando ? `Editar Usuario #${usuarioEditando.id}` : 'Nuevo Usuario'}</h2>

            <label>
                Nombre
                <input
                    type="text"
                    name="nombre"
                    value={form.nombre}
                    onChange={handleChange}
                    required
                    disabled={deshabilitado || cargando}
                    style={{ display: 'block', width: '100%', padding: '0.4rem' }}
                />
            </label>

            <label>
                Email
                <input
                    type="email"
                    name="email"
                    value={form.email}
                    onChange={handleChange}
                    required
                    disabled={deshabilitado || cargando}
                    style={{ display: 'block', width: '100%', padding: '0.4rem' }}
                />
            </label>

            <label>
                Rol
                <select
                    name="rol"
                    value={form.rol}
                    onChange={handleChange}
                    disabled={deshabilitado || cargando}
                    style={{ display: 'block', width: '100%', padding: '0.4rem' }}
                >
                    <option value="USUARIO">USUARIO</option>
                    <option value="ADMIN">ADMIN</option>
                </select>
            </label>

            <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                <input
                    type="checkbox"
                    name="activo"
                    checked={form.activo}
                    onChange={handleChange}
                    disabled={deshabilitado || cargando}
                />
                Activo
            </label>

            <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button type="submit" disabled={deshabilitado || cargando}>
                    {cargando ? 'Guardando...' : usuarioEditando ? 'Actualizar' : 'Crear'}
                </button>

                {usuarioEditando && (
                    <button
                        type="button"
                        onClick={onCancelar}
                        disabled={deshabilitado || cargando}
                    >
                        Cancelar
                    </button>
                )}
            </div>
        </form>
    );
}