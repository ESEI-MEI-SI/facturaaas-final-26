package es.uvigo.mei.facturaaas.controller;

import es.uvigo.mei.facturaaas.dto.DatosFacturacionDTO;
import es.uvigo.mei.facturaaas.service.DatosFacturacionService;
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
@RequestMapping("/api/datos-facturacion")
@PreAuthorize("hasRole('USUARIO')")
@RequiredArgsConstructor
public class DatosFacturacionController {
    private final DatosFacturacionService datosFacturacionService;

    @GetMapping
    public ResponseEntity<DatosFacturacionDTO> obtener(Principal principal) {
        return ResponseEntity.of(datosFacturacionService.obtener(principal.getName()));
    }

    @PutMapping
    public ResponseEntity<DatosFacturacionDTO> guardar(Principal principal, @Valid @RequestBody DatosFacturacionDTO dto) {
        return ResponseEntity.ok(datosFacturacionService.guardar(principal.getName(), dto));
    }
}
