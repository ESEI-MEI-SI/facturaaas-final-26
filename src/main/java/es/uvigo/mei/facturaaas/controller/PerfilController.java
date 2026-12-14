package es.uvigo.mei.facturaaas.controller;

import es.uvigo.mei.facturaaas.dto.PerfilUpdateDTO;
import es.uvigo.mei.facturaaas.dto.UsuarioDTO;
import es.uvigo.mei.facturaaas.service.UsuarioService;
import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/perfil")
@PreAuthorize("hasRole('USUARIO')")
@RequiredArgsConstructor
public class PerfilController {
    private final UsuarioService usuarioService;

    @GetMapping
    public ResponseEntity<UsuarioDTO> obtener(Principal principal) {
        return ResponseEntity.ok(usuarioService.obtenerPorLogin(principal.getName()));
    }

    @PutMapping
    public ResponseEntity<UsuarioDTO> actualizar(Principal principal, @Valid @RequestBody PerfilUpdateDTO dto) {
        return ResponseEntity.ok(usuarioService.actualizarPerfil(principal.getName(), dto));
    }
}
