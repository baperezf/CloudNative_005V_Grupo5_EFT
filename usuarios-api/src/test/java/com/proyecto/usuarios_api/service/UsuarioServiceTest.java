package com.proyecto.usuarios_api.service;

import com.proyecto.usuarios_api.messaging.UsuarioEvento;
import com.proyecto.usuarios_api.messaging.UsuarioEventoPublisher;
import com.proyecto.usuarios_api.model.Usuario;
import com.proyecto.usuarios_api.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {
    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private UsuarioEventoPublisher usuarioEventoPublisher;

    private UsuarioService usuarioService;

    @BeforeEach
    void setUp() {
        usuarioService = new UsuarioService(usuarioRepository, usuarioEventoPublisher);
    }

    @Test
    void crearPublicaEventoConElUsuarioGuardado() {
        Usuario guardado = new Usuario(12L, "Ana", "ana@example.com", "ADMIN", true);
        when(usuarioRepository.save(any(Usuario.class))).thenReturn(guardado);

        Usuario resultado = usuarioService.crear(new Usuario(null, "Ana", "ana@example.com", "ADMIN", null));

        assertEquals(guardado, resultado);
        var orden = inOrder(usuarioRepository, usuarioEventoPublisher);
        orden.verify(usuarioRepository).save(any(Usuario.class));
        orden.verify(usuarioEventoPublisher).publicar(any(UsuarioEvento.class));
        UsuarioEvento evento = capturarEventoPublicado();
        assertEquals(12L, evento.id());
        assertEquals(UsuarioEvento.TipoEvento.CREATED, evento.tipoEvento());
        assertNotNull(evento.timestamp());
    }

    @Test
    void propagaElFalloDePublicacionDespuesDeGuardar() {
        when(usuarioRepository.save(any(Usuario.class)))
                .thenReturn(new Usuario(12L, "Ana", "ana@example.com", "ADMIN", true));
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "broker no disponible"))
                .when(usuarioEventoPublisher)
                .publicar(any(UsuarioEvento.class));

        assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.crear(new Usuario(null, "Ana", "ana@example.com", "ADMIN", null)));
        verify(usuarioRepository).save(any(Usuario.class));
    }

    @Test
    void actualizarPublicaEventoActualizado() {
        Usuario existente = new Usuario(12L, "Ana", "ana@example.com", "ADMIN", true);
        when(usuarioRepository.findById(12L)).thenReturn(Optional.of(existente));
        when(usuarioRepository.save(existente)).thenReturn(existente);

        usuarioService.actualizar(
                12L,
                new Usuario(null, "Ana María", "ana@example.com", "USER", true));

        UsuarioEvento evento = capturarEventoPublicado();
        assertEquals("Ana María", evento.nombre());
        assertEquals("USER", evento.rol());
        assertEquals(UsuarioEvento.TipoEvento.UPDATED, evento.tipoEvento());
    }

    @Test
    void eliminarPublicaEventoConLosDatosDelUsuarioEliminado() {
        Usuario existente = new Usuario(12L, "Ana", "ana@example.com", "ADMIN", true);
        when(usuarioRepository.findById(12L)).thenReturn(Optional.of(existente));

        usuarioService.eliminar(12L);

        verify(usuarioRepository).delete(existente);
        UsuarioEvento evento = capturarEventoPublicado();
        assertEquals(12L, evento.id());
        assertEquals(UsuarioEvento.TipoEvento.DELETED, evento.tipoEvento());
    }

    private UsuarioEvento capturarEventoPublicado() {
        ArgumentCaptor<UsuarioEvento> captor = ArgumentCaptor.forClass(UsuarioEvento.class);
        verify(usuarioEventoPublisher).publicar(captor.capture());
        return captor.getValue();
    }
}
