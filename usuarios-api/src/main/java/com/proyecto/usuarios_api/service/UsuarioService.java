package com.proyecto.usuarios_api.service;

import com.proyecto.usuarios_api.model.Usuario;
import com.proyecto.usuarios_api.messaging.UsuarioEvento;
import com.proyecto.usuarios_api.messaging.UsuarioEventoPublisher;
import com.proyecto.usuarios_api.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service 
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;
    private final UsuarioEventoPublisher usuarioEventoPublisher;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            UsuarioEventoPublisher usuarioEventoPublisher) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioEventoPublisher = usuarioEventoPublisher;
    }

    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll();
    }

    public Usuario buscarPorId(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuario no encontrado con id " + id));
    }

    public Usuario crear(Usuario usuario) {
        usuario.setId(null);
        if (usuario.getActivo() == null) {
            usuario.setActivo(true);
        }
        Usuario creado = usuarioRepository.save(usuario);
        usuarioEventoPublisher.publicar(UsuarioEvento.desde(creado, UsuarioEvento.TipoEvento.CREATED));
        return creado;
    }

    public Usuario actualizar(Long id, Usuario datosActualizados) {
        Usuario existente = buscarPorId(id);
        existente.setNombre(datosActualizados.getNombre());
        existente.setEmail(datosActualizados.getEmail());
        existente.setRol(datosActualizados.getRol());
        if (datosActualizados.getActivo() != null) {
            existente.setActivo(datosActualizados.getActivo());
        }
        Usuario actualizado = usuarioRepository.save(existente);
        usuarioEventoPublisher.publicar(UsuarioEvento.desde(actualizado, UsuarioEvento.TipoEvento.UPDATED));
        return actualizado;
    }

    public void eliminar(Long id) {
        Usuario existente = buscarPorId(id);
        usuarioRepository.delete(existente);
        usuarioEventoPublisher.publicar(UsuarioEvento.desde(existente, UsuarioEvento.TipoEvento.DELETED));
    }
}
