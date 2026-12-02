export default function UsuarioTabla({
    usuarios,
    onEditar,
    onEliminar,
    cargando,
    deshabilitado = false,
}) {
    if (!usuarios || usuarios.length === 0) {
        return (
            <p aria-live="polite">
                {cargando ? 'Cargando usuarios...' : 'No hay usuarios registrados para mostrar.'}
            </p>
        );
    }

    return (
        <table border="1" cellPadding="8" cellSpacing="0" style={{ width: '100%', borderCollapse: 'collapse' }}>
            <thead>
                <tr>
                    <th>ID</th>
                    <th>Nombre</th>
                    <th>Email</th>
                    <th>Rol</th>
                    <th>Estado</th>
                    <th>Acciones</th>
                </tr>
            </thead>
            <tbody>
                {usuarios.map((u) => (
                    <tr key={u.id}>
                        <td>{u.id}</td>
                        <td>{u.nombre}</td>
                        <td>{u.email}</td>
                        <td>{u.rol}</td>
                        <td>{u.activo ? 'Activo' : 'Inactivo'}</td>
                        <td style={{ display: 'flex', gap: '0.4rem' }}>
                            <button
                                type="button"
                                onClick={() => onEditar(u)}
                                disabled={cargando || deshabilitado}
                            >
                                Editar
                            </button>
                            <button
                                type="button"
                                onClick={() => onEliminar(u.id)}
                                disabled={cargando || deshabilitado}
                            >
                                Eliminar
                            </button>
                        </td>
                    </tr>
                ))}
            </tbody>
        </table>
    );
}