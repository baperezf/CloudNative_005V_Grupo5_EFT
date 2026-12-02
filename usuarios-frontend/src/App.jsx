import { useCallback, useEffect, useRef, useState } from 'react';
import { InteractionStatus } from '@azure/msal-browser';
import { useIsAuthenticated, useMsal } from '@azure/msal-react';
import UsuarioForm from './components/UsuarioForm';
import UsuarioTabla from './components/UsuarioTabla';
import {
  createUsuario,
  deleteUsuario,
  getUsuarios,
  updateUsuario,
} from './services/UsuariosService';
import { loginRequest, popupRedirectUri } from './authConfig';

function getErrorMessage(error) {
  return error instanceof Error ? error.message : 'Ocurrió un error inesperado.';
}

export default function App() {
  const { accounts, inProgress, instance } = useMsal();
  const isAuthenticated = useIsAuthenticated();
  const account = instance.getActiveAccount() ?? accounts[0] ?? null;
  const [usuarios, setUsuarios] = useState([]);
  const [usuarioEditando, setUsuarioEditando] = useState(null);
  const [cargandoUsuarios, setCargandoUsuarios] = useState(false);
  const [guardando, setGuardando] = useState(false);
  const [autenticando, setAutenticando] = useState(false);
  const [mensaje, setMensaje] = useState('');
  const [error, setError] = useState('');
  const usuariosCargadosPara = useRef(null);

  const cargarUsuarios = useCallback(async () => {
    if (!isAuthenticated || !instance.getActiveAccount()) {
      return;
    }

    setCargandoUsuarios(true);
    setError('');
    try {
      const data = await getUsuarios();
      setUsuarios(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(getErrorMessage(err));
      setUsuarios([]);
    } finally {
      setCargandoUsuarios(false);
    }
  }, [instance, isAuthenticated]);

  useEffect(() => {
    if (!isAuthenticated) {
      usuariosCargadosPara.current = null;
      return;
    }

    if (inProgress !== InteractionStatus.None || !account) {
      return;
    }

    const currentAccount = instance.getActiveAccount();
    if (!currentAccount || currentAccount.homeAccountId !== account.homeAccountId) {
      instance.setActiveAccount(account);
    }

    const activeAccount = instance.getActiveAccount();
    if (!activeAccount || activeAccount.homeAccountId !== account.homeAccountId) {
      return;
    }

    if (usuariosCargadosPara.current === activeAccount.homeAccountId) {
      return;
    }

    usuariosCargadosPara.current = activeAccount.homeAccountId;
    void cargarUsuarios();
  }, [account, cargarUsuarios, inProgress, instance, isAuthenticated]);

  async function handleLogin() {
    setAutenticando(true);
    setError('');
    setMensaje('');
    try {
      const result = await instance.loginPopup(loginRequest);
      if (!result.account) {
        throw new Error('Microsoft Entra ID no devolvió una cuenta autenticada.');
      }
      instance.setActiveAccount(result.account);
      setMensaje(`Sesión iniciada: ${result.account.name || result.account.username}`);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setAutenticando(false);
    }
  }

  async function handleLogout() {
    setAutenticando(true);
    setError('');
    setMensaje('');
    try {
      await instance.logoutPopup({
        account,
        postLogoutRedirectUri: popupRedirectUri,
      });
      instance.setActiveAccount(null);
      setUsuarios([]);
      setUsuarioEditando(null);
      setMensaje('Sesión cerrada.');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setAutenticando(false);
    }
  }

  async function handleGuardar(datosUsuario, idEditando) {
    if (!isAuthenticated || !instance.getActiveAccount()) {
      setError('Inicia sesión con Microsoft Entra ID antes de guardar usuarios.');
      return;
    }

    setGuardando(true);
    setError('');
    setMensaje('');
    try {
      if (idEditando) {
        await updateUsuario(idEditando, datosUsuario);
        setMensaje(`Usuario #${idEditando} actualizado.`);
        setUsuarioEditando(null);
      } else {
        await createUsuario(datosUsuario);
        setMensaje('Usuario creado correctamente.');
      }
      await cargarUsuarios();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setGuardando(false);
    }
  }

  async function handleEliminar(id) {
    if (!isAuthenticated || !instance.getActiveAccount()) {
      setError('Inicia sesión con Microsoft Entra ID antes de eliminar usuarios.');
      return;
    }

    setGuardando(true);
    setError('');
    setMensaje('');
    try {
      await deleteUsuario(id);
      setMensaje(`Usuario #${id} eliminado.`);
      if (usuarioEditando?.id === id) {
        setUsuarioEditando(null);
      }
      await cargarUsuarios();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setGuardando(false);
    }
  }

  const bloqueado = cargandoUsuarios || guardando || autenticando || inProgress !== InteractionStatus.None;
  const crudDeshabilitado = bloqueado || !isAuthenticated || !account;
  const usuariosVisibles = isAuthenticated ? usuarios : [];
  const usuarioEditandoVisible = isAuthenticated ? usuarioEditando : null;

  return (
    <main style={{ fontFamily: 'sans-serif', maxWidth: '900px', margin: '2rem auto', padding: '0 1rem' }}>
      <h1>Gestión de Usuarios</h1>

      <section style={{ marginBottom: '1.5rem', padding: '1rem', border: '1px solid #ccc' }}>
        {isAuthenticated && account ? (
          <div>
            <p>Sesión de Entra ID: <strong>{account.name || account.username}</strong></p>
            <button type="button" onClick={handleLogout} disabled={bloqueado}>
              Cerrar sesión
            </button>
            <button
              type="button"
              onClick={() => void cargarUsuarios()}
              disabled={bloqueado}
              style={{ marginLeft: '0.5rem' }}
            >
              Cargar / actualizar usuarios
            </button>
          </div>
        ) : (
          <button
            type="button"
            onClick={handleLogin}
            disabled={bloqueado}
          >
            {inProgress === InteractionStatus.Startup
              ? 'Cargando autenticación...'
              : autenticando || inProgress === InteractionStatus.Login
                ? 'Iniciando sesión...'
                : 'Iniciar sesión con Entra ID'}
          </button>
        )}
      </section>

      {mensaje && <p role="status" style={{ color: 'green' }}>{mensaje}</p>}
      {error && <p role="alert" style={{ color: 'crimson' }}>{error}</p>}

      <UsuarioForm
        key={usuarioEditandoVisible?.id ?? 'nuevo'}
        usuarioEditando={usuarioEditandoVisible}
        onGuardar={handleGuardar}
        onCancelar={() => setUsuarioEditando(null)}
        cargando={guardando}
        deshabilitado={crudDeshabilitado}
      />

      {isAuthenticated && account ? (
        error ? null : (
          <UsuarioTabla
            usuarios={usuariosVisibles}
            onEditar={(u) => setUsuarioEditando(u)}
            onEliminar={handleEliminar}
            cargando={cargandoUsuarios}
            deshabilitado={crudDeshabilitado}
          />
        )
      ) : (
        <p>Inicia sesión con Entra ID para consultar y gestionar usuarios.</p>
      )}
    </main>
  );
}
