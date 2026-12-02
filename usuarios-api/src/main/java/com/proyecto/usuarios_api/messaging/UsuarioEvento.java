package com.proyecto.usuarios_api.messaging;

import com.proyecto.usuarios_api.model.Usuario;

import java.time.Instant;

public record UsuarioEvento(
        Long id,
        String nombre,
        String email,
        String rol,
        Boolean activo,
        TipoEvento tipoEvento,
        Instant timestamp) {

    public static UsuarioEvento desde(Usuario usuario, TipoEvento tipoEvento) {
        return new UsuarioEvento(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol(),
                usuario.getActivo(),
                tipoEvento,
                Instant.now());
    }

    public enum TipoEvento {
        CREATED,
        UPDATED,
        DELETED
    }
}
